import sqlite3
import tempfile
import unittest
from pathlib import Path
from server.storage import BASE_SCHEMA, inspect, publish_copy, open_existing
class StorageTest(unittest.TestCase):
    def test_consistent_snapshot_and_no_overwrite(self):
        with tempfile.TemporaryDirectory() as d:
            a,b=Path(d)/"source.sqlite3",Path(d)/"backup.sqlite3"
            with sqlite3.connect(a) as c:
                c.executescript(BASE_SCHEMA)
                c.execute("PRAGMA journal_mode=WAL")
                c.execute("INSERT INTO users(email,name,password,created,trial_end) VALUES(?,?,?,?,?)",("test@example.invalid","test","not-real-hash",1,2))
            self.assertEqual(publish_copy(a,b),1)
            self.assertEqual(inspect(b,True),1)
            self.assertEqual(b.stat().st_mode & 0o777,0o600)
            with self.assertRaises(FileExistsError):
                publish_copy(a,b)
    def test_missing_db_is_not_created(self):
        with tempfile.TemporaryDirectory() as d:
            a=Path(d)/"missing.sqlite3"
            with self.assertRaises(sqlite3.OperationalError):
                open_existing(a)
            self.assertFalse(a.exists())
if __name__=="__main__":
    unittest.main()
