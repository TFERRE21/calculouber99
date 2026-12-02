"""InContainer entry point for the RotaBR API."""
import os

# No application-local fallback: account storage is mandatory.
os.environ.setdefault("ROTABR_DB", "/data/rotabr.sqlite3")
os.umask(0o077)

os.environ.setdefault("PUBLIC_URL", "https://rotabr.vps11710.panel.icontainer.work")
os.environ.setdefault("ENABLE_EXTERNAL_BILLING", "false")
os.environ.setdefault("MAIL_FROM", "RotaBR <rotabr@oolivo.com.br>")
os.environ.setdefault("STRIPE_PRICE_ID", "price_1UiFvGCCSBhBJictdd4UsSuV")

from server.app import app, DB
from server.storage import start_backup_worker

if __name__ == "__main__":
    from gunicorn.app.base import BaseApplication

    class Runner(BaseApplication):
        def load_config(self):
            def worker_ready(worker):
                start_backup_worker(DB, app.logger)
            self.cfg.set("post_worker_init", worker_ready)
            for key, value in {"bind": "0.0.0.0:" + os.environ.get("PORT", "5000"), "workers": 1, "threads": 4, "accesslog": "-"}.items():
                self.cfg.set(key, value)
        def load(self):
            return app

    Runner().run()
