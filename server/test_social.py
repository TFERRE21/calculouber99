import unittest,time,sqlite3,tempfile,os
from unittest.mock import patch

class Social(unittest.TestCase):
 def test_social(self):
    import importlib
    api=importlib.import_module("server.app")
    with tempfile.TemporaryDirectory() as tmp,patch.object(api,"DB",tmp+"/clubs.db"):
        import flask
        from server.community import attach,handle
        app=flask.Flask("test")
        attach(app,api.db,api.user,api.limiter)
        with app.app_context(),api.db() as c:
            t=1703000000
            def call(i,op,paid=False,**kw):
                r=handle(c,i,dict(op=op,**kw),t,paid)
                if type(r)==tuple:return r[1]
                return r.json
            # A verified account can store its own portraits before community setup.
            self.assertEqual(call(5,"portrait")["face"],"")
            self.assertTrue(call(5,"image",field="face",photo="")["ok"])
            self.assertTrue(call(5,"dashboard")["setup"])
            self.assertEqual(call(5,"portrait",uid=1),403)
            call(1,"profile",nick="Teste1",city="Brasília",state="DF",country="BR",visible=True)
            self.assertEqual(call(1,"rank",scope="global")["position"],1)
            self.assertEqual(call(1,"rank",scope="city")["rows"][0]["meters"],0)
            self.assertEqual(call(1,"walk_rank",scope="global")["position"],1)
            self.assertEqual(call(1,"walk_rank",scope="global")["rows"][0]["meters"],0)
            for i,km in [(1,10),(2,20),(3,30),(4,40)]:
                call(i,"profile",nick="Teste"+str(i),city="Brasília" if i<3 else "Goiânia",state="DF" if i<3 else "GO",country="BR",visible=True)
                call(i,"score",rides=[dict(id=t*1000,ms=3600000,m=km*1000)])
            call(1,"walk_score",rides=[dict(mode="walk",id=t*1000,ms=3600000,m=5000)])
            self.assertEqual(call(1,"walk_rank",scope="global")["rows"][0]["meters"],5000)
            self.assertEqual(call(1,"walk_rank",scope="global")["mode"],"walk")
            self.assertEqual(call(1,"rank",scope="global")["total"],4)
            self.assertEqual(call(1,"rank",scope="city")["total"],2)
            self.assertEqual(call(1,"rank",scope="state")["total"],2)
            for scope in ("region","country","global"):self.assertEqual(call(1,"rank",scope=scope)["total"],4)
            self.assertEqual(call(1,"create",title="A"),403)
            self.assertEqual(call(1,"create",title="A",active=True),403)
            call(1,"create",title="A",paid=True)
            self.assertEqual(call(1,"dashboard")["title"],"A")
            call(3,"create",title="B",paid=True)
            a=call(1,"summary")
            self.assertEqual(call(2,"join",code="bad"),403)
            call(2,"join",code=a["invite"])
            self.assertNotIn("invite",call(2,"summary"))
            self.assertEqual(call(2,"edit",title="C"),403)
            self.assertEqual(call(1,"rank",scope="global",teams=True)["rows"][0]["meters"],30000)
            self.assertEqual(call(1,"walk_rank",scope="global",teams=True)["rows"][0]["meters"],5000)
            call(1,"walk_score",rides=[])
            self.assertEqual(call(1,"walk_rank",scope="global")["total"],4)
            self.assertTrue(all(row["meters"]==0 for row in call(1,"walk_rank",scope="global")["rows"]))
            call(1,"send",msg="privado")
            self.assertEqual(call(2,"notify")["latest"],1)
            self.assertEqual(call(3,"chat",other=a["team"]),403)
            call(1,"image",field="shared",shared=True)
            self.assertEqual(call(2,"portrait",uid=1)["nick"],"Teste1")
            self.assertEqual(call(3,"portrait",uid=1),403)
            call(1,"image",field="shared",shared=False)
            self.assertEqual(call(2,"portrait",uid=1),403)
            call(3,"link",code=a["paircode"])
            self.assertEqual(call(3,"chat",other=a["team"])["rows"],[])
            call(3,"send",other=a["team"],msg="parceria")
            b=call(3,"summary")
            self.assertEqual(call(2,"chat",other=b["team"])["rows"][0]["msg"],"parceria")
            call(1,"unlink",other=b["team"])
            self.assertEqual(call(2,"chat",other=b["team"]),403)
            call(1,"remove",uid=2)
            self.assertEqual(call(2,"chat"),403)
            call(4,"profile",nick="Anon",city="Goiânia",state="GO",country="BR",visible=False)
            self.assertEqual(call(1,"rank",scope="global")["total"],3)
