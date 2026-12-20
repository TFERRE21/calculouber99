import os, tempfile, unittest, time
from unittest.mock import patch
from werkzeug.security import generate_password_hash

class Access(unittest.TestCase):
    def test_gate(self):
        with tempfile.TemporaryDirectory() as tmp, patch.dict(os.environ, {"ROTABR_DB":tmp+"/test.sqlite","RATE_LIMIT_STORAGE":"memory://"}):
            import importlib
            api=importlib.import_module("server.app")
            client=api.app.test_client()
            def fake_code(c,u,purpose):
                c.execute("INSERT INTO verify_challenges VALUES(?,?,?,?,?)",(u["id"],generate_password_hash("0123"),int(time.time())+600,0,int(time.time())))
            data=dict(email="pedal@example.invalid",name="Teste",password="test-only-123")
            self.assertEqual(client.get("/me").status_code,401)
            self.assertEqual(client.post("/register",json=data).status_code,400)
            with patch.object(api,"send_code",fake_code):
                reg=client.post("/register",json=dict(data,terms=True))
            self.assertEqual(reg.status_code,200)
            h={"Authorization":"Bearer "+reg.json["token"]}
            self.assertFalse(client.get("/me",headers=h).json["verified"])
            self.assertEqual(client.post("/verify",json={"code":"1111"},headers=h).status_code,400)
            self.assertEqual(client.post("/verify",json={"code":"0123"},headers=h).status_code,200)
            self.assertTrue(client.get("/me",headers=h).json["verified"])
            now=int(time.time())
            with api.db() as c:
                c.execute("UPDATE sessions SET expires=? WHERE token=?",(now+60,api.digest(reg.json["token"])))
            self.assertEqual(client.get("/me",headers=h).status_code,200)
            with api.db() as c:
                self.assertGreaterEqual(c.execute("SELECT expires FROM sessions WHERE token=?",(api.digest(reg.json["token"]),)).fetchone()[0],now+api.SESSION_IDLE_SECONDS)
            client.post("/logout",headers=h)
            self.assertEqual(client.get("/me",headers=h).status_code,401)
            with api.db() as c:
                api.renew_session(c,reg.json["token"],int(time.time()))
                self.assertIsNone(c.execute("SELECT expires FROM sessions WHERE token=?",(api.digest(reg.json["token"]),)).fetchone())
            self.assertTrue(client.post("/login",json=data).json["verified"])
