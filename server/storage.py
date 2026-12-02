"""Persistent SQLite storage, consistent backups and explicit migration.

Never creates a database on API startup. No customer data in repository or logs.
"""
import argparse
import contextlib
import os
import sqlite3
import stat
import tempfile
import threading
import time
from datetime import datetime, timezone
from pathlib import Path

DATA = Path("/data")
DEFAULT_DB = DATA / "rotabr.sqlite3"
BACKUP_INTERVAL = 3600
BACKUP_RETENTION = 168
BASE_SCHEMA = """
CREATE TABLE users(id INTEGER PRIMARY KEY,email TEXT UNIQUE NOT NULL,name TEXT NOT NULL,password TEXT NOT NULL,created INTEGER NOT NULL,trial_end INTEGER NOT NULL,verified INTEGER DEFAULT 0,customer TEXT UNIQUE);
CREATE TABLE sessions(token TEXT PRIMARY KEY,uid INTEGER REFERENCES users(id),expires INTEGER);
"""

def mounted():
    # mountinfo also detects same-filesystem bind mounts (ismount may not).
    try:
        with open("/proc/self/mountinfo", encoding="utf-8") as f:
            return any(line.split()[4] == "/data" for line in f if len(line.split()) > 4)
    except OSError:
        return os.path.ismount(DATA)

def persistent_location(path):
    p = Path(path)
    return (mounted() and p.is_absolute() and not p.is_symlink()
            and DATA.resolve() in p.resolve().parents
            and p.parent.is_dir() and os.access(p.parent, os.W_OK))

def open_existing(path, readonly=False):
    mode = "ro" if readonly else "rw"
    return sqlite3.connect(Path(path).resolve().as_uri() + "?mode=" + mode,
                           uri=True, timeout=20)

def inspect(path, full=False):
    with contextlib.closing(open_existing(path, True)) as c:
        check = "integrity_check" if full else "quick_check"
        if c.execute("PRAGMA " + check).fetchall() != [("ok",)]:
            raise RuntimeError("Database integrity check failed")
        names = {row[0] for row in c.execute("SELECT name FROM sqlite_master WHERE type='table'")}
        if not {"users", "sessions"}.issubset(names):
            raise RuntimeError("Database is missing required account tables")
        if c.execute("PRAGMA foreign_key_check").fetchone() is not None:
            raise RuntimeError("Database foreign key check failed")
        return c.execute("SELECT COUNT(*) FROM users").fetchone()[0]

def require_database(path):
    p = Path(path)
    if not persistent_location(p):
        raise RuntimeError("Persistent /data volume is missing or not writable. Refusing temporary storage.")
    if not p.is_file():
        raise RuntimeError("Account database missing. Restore existing data or initialize explicitly after confirming no previous database exists.")
    inspect(p)
    os.chmod(p, stat.S_IRUSR | stat.S_IWUSR)
    with contextlib.closing(open_existing(p)) as c:
        if c.execute("PRAGMA journal_mode=WAL").fetchone()[0].lower() != "wal":
            raise RuntimeError("Cannot enable durable SQLite journal")
        c.execute("PRAGMA synchronous=FULL")
    return p

def ready(path):
    return persistent_location(path) and Path(path).is_file()

def fsync_dir(path):
    fd = os.open(str(path), os.O_RDONLY | os.O_DIRECTORY)
    try:
        os.fsync(fd)
    finally:
        os.close(fd)

def publish_copy(source, destination):
    """Use SQLite online backup (including committed WAL transactions). Never overwrite."""
    source, destination = Path(source), Path(destination)
    if destination.exists() or destination.is_symlink():
        raise FileExistsError("Destination already exists; no overwrite performed")
    destination.parent.mkdir(parents=True, exist_ok=True, mode=0o700)
    fd, raw = tempfile.mkstemp(prefix=".rotabr-", suffix=".sqlite3", dir=destination.parent)
    os.close(fd)
    temp = Path(raw)
    try:
        with contextlib.closing(open_existing(source, True)) as src:
            with contextlib.closing(sqlite3.connect(temp, timeout=20)) as dst:
                src.backup(dst, pages=128, sleep=0.05)
                dst.execute("PRAGMA journal_mode=DELETE")
        count = inspect(temp, full=True)
        os.chmod(temp, 0o600)
        with temp.open("rb") as f:
            os.fsync(f.fileno())
        # Atomic publish, without replacing an existing destination.
        os.link(temp, destination)
        fsync_dir(destination.parent)
        return count
    finally:
        temp.unlink(missing_ok=True)

def initialize(destination, confirmed=False):
    if not confirmed:
        raise RuntimeError("Explicit confirmation is required; restore old accounts first")
    dest = Path(destination)
    if not persistent_location(dest):
        raise RuntimeError("Persistent volume is required")
    fd = os.open(str(dest), os.O_CREAT | os.O_EXCL | os.O_WRONLY, 0o600)
    os.close(fd)
    # An explicitly initialized DB has the account schema, never an implicit blank file.
    try:
        with contextlib.closing(open_existing(dest)) as c:
            c.executescript(BASE_SCHEMA)
            c.commit()
        inspect(dest, full=True)
        fsync_dir(dest.parent)
    except Exception:
        # Do not overwrite or remove a database after initialization failure.
        raise RuntimeError("Initialization failed; inspect database before any retry") from None

def backup(path):
    if not ready(path):
        raise RuntimeError("Persistent database unavailable")
    directory = DATA / "backups"
    directory.mkdir(mode=0o700, exist_ok=True)
    if directory.is_symlink() or DATA.resolve() not in directory.resolve().parents:
        raise RuntimeError("Backup directory is invalid")
    os.chmod(directory, 0o700)
    stamp = datetime.now(timezone.utc).strftime("%Y%m%dT%H%M%S%fZ")
    target = directory / ("rotabr-" + stamp + ".sqlite3")
    count = publish_copy(path, target)
    # Rotate only this tool's snapshots and only after a new verified backup.
    snapshots = sorted(directory.glob("rotabr-????????T????????????Z.sqlite3"))
    for old in snapshots[:-BACKUP_RETENTION]:
        if old.is_file() and not old.is_symlink():
            old.unlink()
    return count

_started = False
_lock = threading.Lock()
def start_backup_worker(path, logger):
    global _started
    with _lock:
        if _started:
            return
        _started = True
    def loop():
        while True:
            try:
                backup(path)
                logger.info("RotaBR: verified SQLite snapshot completed")
            except Exception as e:
                logger.error("RotaBR: backup failed (%s)", type(e).__name__)
            time.sleep(BACKUP_INTERVAL)
    threading.Thread(target=loop, name="rotabr-backups", daemon=True).start()

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="cmd", required=True)
    for name in ("snapshot", "migrate"):
        p = sub.add_parser(name)
        p.add_argument("source")
        p.add_argument("destination")
    p = sub.add_parser("init")
    p.add_argument("destination")
    p.add_argument("--confirm-no-existing-data", action="store_true")
    p = sub.add_parser("check")
    p.add_argument("source")
    args = parser.parse_args()
    if args.cmd == "check":
        print("Integrity OK; registered accounts:", inspect(args.source, full=True))
    elif args.cmd == "init":
        initialize(args.destination, args.confirm_no_existing_data)
        print("New database explicitly initialized.")
    else:
        if args.cmd == "migrate" and not persistent_location(args.destination):
            raise RuntimeError("Migration target requires persistent /data")
        print("Consistent copy created; registered accounts:", publish_copy(args.source, args.destination))

if __name__ == "__main__":
    main()
