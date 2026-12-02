"""InContainer entry point for the RotaBR API."""
import os
from pathlib import Path

# Prefer a mounted /data volume. Otherwise use an application-local
# directory for initial smoke testing; configure a persistent volume before production.
if not os.environ.get("ROTABR_DB"):
    data = Path("/data")
    if not data.is_dir() or not os.access(data, os.W_OK):
        data = Path(__file__).resolve().parent / "instance"
        data.mkdir(parents=True, exist_ok=True)
    os.environ["ROTABR_DB"] = str(data / "rotabr.sqlite3")

os.environ.setdefault("PUBLIC_URL", "https://rotabr.vps11710.panel.icontainer.work")
os.environ.setdefault("ENABLE_EXTERNAL_BILLING", "false")
os.environ.setdefault("MAIL_FROM", "RotaBR <rotabr@oolivo.com.br>")
os.environ.setdefault("STRIPE_PRICE_ID", "price_1UiFvGCCSBhBJictdd4UsSuV")

from server.app import app

if __name__ == "__main__":
    from gunicorn.app.base import BaseApplication

    class Runner(BaseApplication):
        def load_config(self):
            for key, value in {"bind": "0.0.0.0:" + os.environ.get("PORT", "5000"), "workers": 1, "threads": 4, "accesslog": "-"}.items():
                self.cfg.set(key, value)
        def load(self):
            return app

    Runner().run()
