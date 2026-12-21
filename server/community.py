"""Private cycling groups and opt-in leaderboards. No coordinates or account emails."""
import base64, re, secrets, time, unicodedata, sqlite3
from flask import request, jsonify
from server.pedal_rules import earned, period

def clean(s):
    return " ".join(str(s or "").split())
def key(s):
    return "".join(x for x in unicodedata.normalize("NFD",clean(s).casefold()) if not unicodedata.combining(x))
def required(b,name,limit):
    value=clean(b.get(name))
    if not 1<=len(value)<=limit: raise ValueError()
    return value
def picture(b):
    raw=b.get("photo","")
    if raw:
        data=base64.b64decode(raw,validate=True)
        if not data.startswith(b"\xff\xd8") or not data.endswith(b"\xff\xd9") or len(data)>9500:raise ValueError()
    return raw
def region(uf):
    for label,states in [("Centro-Oeste","GO DF MT MS"),("Sudeste","ES MG RJ SP"),("Sul","PR RS SC"),("Norte","AC AP AM PA RO RR TO"),("Nordeste","AL BA CE MA PB PE PI RN SE")]:
        if uf in states.split():return label
    raise ValueError()

def attach(app,db,user,limiter,can_create=lambda u:False):
    with db() as c:
        c.executescript("""
        CREATE TABLE IF NOT EXISTS portraits(uid INTEGER PRIMARY KEY,face TEXT DEFAULT '',bike TEXT DEFAULT '',shared INTEGER DEFAULT 0);
        CREATE TABLE IF NOT EXISTS clubs(id INTEGER PRIMARY KEY AUTOINCREMENT,owner INTEGER UNIQUE,title TEXT UNIQUE COLLATE NOCASE,bio TEXT,photo TEXT,invite TEXT UNIQUE,paircode TEXT UNIQUE);
        CREATE TABLE IF NOT EXISTS cyclists(uid INTEGER PRIMARY KEY,nick TEXT,city TEXT,state TEXT,region TEXT,country TEXT,visible INTEGER,team INTEGER,seen INTEGER DEFAULT 0,joined INTEGER DEFAULT 0);
        CREATE TABLE IF NOT EXISTS cycling_scores(uid INTEGER,month TEXT,meters INTEGER,PRIMARY KEY(uid,month));
        CREATE TABLE IF NOT EXISTS walking_scores(uid INTEGER,month TEXT,meters INTEGER,PRIMARY KEY(uid,month));
        CREATE TABLE IF NOT EXISTS alliances(a INTEGER,b INTEGER,created INTEGER,PRIMARY KEY(a,b));
        CREATE TABLE IF NOT EXISTS cycling_chat(id INTEGER PRIMARY KEY AUTOINCREMENT,a INTEGER,b INTEGER,author INTEGER,nick TEXT,club TEXT,posted INTEGER,msg TEXT);
        CREATE INDEX IF NOT EXISTS cycling_rooms ON cycling_chat(a,b,id);
        CREATE TABLE IF NOT EXISTS cycling_hide(uid INTEGER,other INTEGER,PRIMARY KEY(uid,other));
        CREATE TABLE IF NOT EXISTS cycling_reports(uid INTEGER,message INTEGER,posted INTEGER,PRIMARY KEY(uid,message));
        """)
    @app.post("/pedal/community")
    @limiter.limit("45 per minute")
    def community():
        payload=request.get_json(silent=True)
        if not isinstance(payload,dict):return jsonify(error="Dados inválidos"),400
        try:
            paid_uid=None
            if payload.get("op")=="create":
                with db() as check:
                    actor=user(check)
                if not actor or not actor["verified"]:return jsonify(error="Confirme sua conta"),401
                if not can_create(actor):return jsonify(error="Criar grupo exige plano Pedal Brasil ativo."),403
                paid_uid=actor["id"]
            with db() as c:
                c.execute("BEGIN IMMEDIATE")
                u=user(c)
                if not u or not u["verified"]:return jsonify(error="Entre e confirme seu e-mail"),401
                return handle(c,u["id"],payload,int(time.time()),paid_uid==u["id"])
        except sqlite3.IntegrityError:return jsonify(error="Este nome já está em uso"),409
        except (TypeError,ValueError,KeyError,OverflowError,OSError):
            return jsonify(error="Confira os campos, a foto e os dados do pedal."),400

def handle(c,uid,b,now,paid=False):
    def one(sql,*params):return c.execute(sql,params).fetchone()
    def many(sql,*params):return [dict(r) for r in c.execute(sql,params)]
    def fail(s):return jsonify(error=s),403
    act=b.get("op")
    me=one("SELECT * FROM cyclists WHERE uid=?",uid)
    month=period(now)
    if act=="profile":
        nick=required(b,"nick",30)
        country=required(b,"country",2).upper()
        if not re.fullmatch("[A-Z]{2}",country):raise ValueError()
        state=required(b,"state",30).upper()
        area=region(state) if country=="BR" else required(b,"region",40)
        c.execute("""INSERT INTO cyclists(uid,nick,city,state,region,country,visible,seen) VALUES(?,?,?,?,?,?,?,?)
        ON CONFLICT(uid) DO UPDATE SET nick=excluded.nick,city=excluded.city,state=excluded.state,region=excluded.region,country=excluded.country,visible=excluded.visible,seen=excluded.seen""",(uid,nick,required(b,"city",48),state,area,country,int(b.get("visible") is True),now))
        return jsonify(ok=True)
    if act=="portrait":
        target=int(b.get("uid",uid))
        person=one("SELECT nick,team FROM cyclists WHERE uid=?",target)
        pic=one("SELECT face,bike,shared FROM portraits WHERE uid=?",target)
        if target!=uid and (not me or not me["team"] or not person or person["team"]!=me["team"] or not pic or not pic["shared"]):return fail("Perfil privado")
        return jsonify(nick=person["nick"] if person else "Minhas fotos",**(dict(pic) if pic else dict(face="",bike="",shared=0)))
    if act=="image":
        field=b["field"]
        if field not in ("face","bike","shared"):raise ValueError()
        value=int(b.get("shared") is True) if field=="shared" else picture(b)
        c.execute("INSERT OR IGNORE INTO portraits(uid) VALUES(?)",(uid,))
        c.execute("UPDATE portraits SET "+field+"=? WHERE uid=?",(value,uid))
        return jsonify(ok=True)
    if me is None and act=="dashboard":
        pic=one("SELECT face,bike FROM portraits WHERE uid=?",uid)
        return jsonify(setup=True,face=pic["face"] if pic else "",bike=pic["bike"] if pic else "")
    if me is None and act in ("rank","walk_rank") and b.get("scope")=="global":me={"team":None,"visible":0}
    if me is None:return jsonify(setup=True)
    team=me["team"]
    club=one("SELECT * FROM clubs WHERE id=?",team)
    admin=bool(club and club["owner"]==uid)
    if act=="presence":
        c.execute("UPDATE cyclists SET seen=? WHERE uid=?",(now if b.get("online") else 0,uid))
        return jsonify(ok=True)
    if act=="dashboard":
        p=one("SELECT face,bike FROM portraits WHERE uid=?",uid)
        return jsonify(nick=me["nick"],city=me["city"],state=me["state"],title=club["title"] if club else "",face=p["face"] if p else "",bike=p["bike"] if p else "")
    if act=="summary":
        result=dict(me)
        result.update(admin=admin,month=month)
        if club:
            result.update(title=club["title"],bio=club["bio"],photo=club["photo"])
            if admin:result.update(invite=club["invite"],paircode=club["paircode"])
            result["members"]=many("SELECT uid,nick,(SELECT shared FROM portraits WHERE portraits.uid=cyclists.uid) AS shared,seen>? AS online,uid=? AS admin FROM cyclists WHERE team=? ORDER BY online DESC,nick",now-95,club["owner"],team)
            result["links"]=many("SELECT id,title FROM clubs JOIN alliances ON id=CASE WHEN a=? THEN b ELSE a END WHERE a=? OR b=?",team,team,team)
        return jsonify(result)
    if act in ("score","walk_score"):
        if not me["visible"]:return fail("Ative a participação no ranking")
        rows=b["rides"]
        walking=act=="walk_score"
        earned(rows,now,mode="walk" if walking else "cycle")
        meters=sum(r["m"] for r in rows)
        table="walking_scores" if walking else "cycling_scores"
        c.execute("INSERT OR REPLACE INTO "+table+" VALUES(?,?,?)",(uid,month,meters))
        return jsonify(ok=True)
    if act in ("rank","walk_rank"):
        walking=act=="walk_rank"
        table="walking_scores" if walking else "cycling_scores"
        fields={"global":[],"country":["country"],"region":["country","region"],"state":["country","state"],"city":["country","state","city"]}[b["scope"]]
        groups=b.get("teams") is True
        c.create_function("fold",1,key)
        cond="".join(" AND fold(loc."+f+")=?" for f in fields)
        if groups:
            sql="""SELECT t.id AS id,t.title AS name,loc.city,loc.state,loc.country,COALESCE(SUM(s.meters),0) AS meters,COUNT(*) AS riders
            FROM clubs t JOIN cyclists loc ON loc.uid=t.owner JOIN cyclists p ON p.team=t.id """
        else:
            sql="""SELECT p.uid AS id,p.nick AS name,loc.city,loc.state,loc.country,COALESCE(s.meters,0) AS meters,1 AS riders
            FROM cyclists p JOIN cyclists loc ON loc.uid=p.uid """
        sql+=" LEFT JOIN "+table+" s ON s.uid=p.uid AND s.month=? WHERE p.visible=1 AND loc.visible=1 "+cond
        if groups:sql+=" GROUP BY t.id "
        sql+=" ORDER BY meters DESC,id ASC"
        rows=many(sql,month,*[key(me[f]) for f in fields])
        target=team if groups else uid
        pos=next((n for n,x in enumerate(rows,1) if x["id"]==target),0)
        return jsonify(rows=rows[:100],position=pos,total=len(rows),own=rows[pos-1] if pos else None,mode="walk" if walking else "cycle")
    if act=="create":
        if not paid:return fail("Plano ativo necessário")
        if team:return fail("Você já participa de uma equipe")
        cur=c.execute("INSERT INTO clubs(owner,title,bio,photo,invite,paircode) VALUES(?,?,?,?,?,?)",(uid,required(b,"title",44),clean(b.get("bio"))[:240],picture(b),secrets.token_hex(5),secrets.token_hex(6)))
        c.execute("UPDATE cyclists SET team=?,joined=? WHERE uid=?",(cur.lastrowid,now,uid))
        return jsonify(ok=True)
    if act=="join":
        if team:return fail("Saia da equipe anterior primeiro")
        t=one("SELECT id FROM clubs WHERE invite=?",clean(b.get("code")).lower())
        if not t:return fail("Convite inválido")
        if one("SELECT COUNT(*) FROM cyclists WHERE team=?",t["id"])[0]>=100:return fail("Equipe cheia")
        c.execute("UPDATE cyclists SET team=?,joined=? WHERE uid=?",(t["id"],now,uid))
        return jsonify(ok=True)
    if not club:return fail("Entre em uma equipe")
    if act=="leave":
        if admin:return fail("Transfira a administração antes de sair")
        c.execute("UPDATE cyclists SET team=NULL WHERE uid=?",(uid,))
        return jsonify(ok=True)
    if act in ("edit","logo","rotate","remove","transfer","link","unlink","delete"):
        if not admin:return fail("Apenas o administrador")
        if act=="logo":c.execute("UPDATE clubs SET photo=? WHERE id=?",(picture(b),team))
        if act=="edit":
            photo=picture(b) if "photo" in b else club["photo"]
            c.execute("UPDATE clubs SET title=?,bio=?,photo=? WHERE id=?",(required(b,"title",44),clean(b.get("bio"))[:240],photo,team))
        if act=="rotate":c.execute("UPDATE clubs SET invite=?,paircode=? WHERE id=?",(secrets.token_hex(5),secrets.token_hex(6),team))
        if act in ("transfer","remove"):
            other=int(b["uid"])
            if uid==other or not one("SELECT uid FROM cyclists WHERE uid=? AND team=?",other,team):return fail("Participante inválido")
            if act=="transfer":c.execute("UPDATE clubs SET owner=? WHERE id=?",(other,team))
            else:
                c.execute("UPDATE cyclists SET team=NULL WHERE uid=?",(other,))
                c.execute("UPDATE clubs SET invite=? WHERE id=?",(secrets.token_hex(5),team))
        if act=="link":
            other=one("SELECT id FROM clubs WHERE paircode=?",clean(b.get("code")).lower())
            if not other or other[0]==team:return fail("Código de parceria inválido")
            a,z=sorted([team,other[0]])
            c.execute("INSERT OR IGNORE INTO alliances VALUES(?,?,?)",(a,z,now))
            c.execute("UPDATE clubs SET paircode=? WHERE id=?",(secrets.token_hex(6),other[0]))
        if act=="unlink":
            a,z=sorted([team,int(b["other"])])
            c.execute("DELETE FROM alliances WHERE a=? AND b=?",(a,z))
        if act=="delete":
            c.execute("DELETE FROM alliances WHERE a=? OR b=?",(team,team))
            c.execute("UPDATE cyclists SET team=NULL WHERE team=?",(team,))
            c.execute("DELETE FROM clubs WHERE id=?",(team,))
        return jsonify(ok=True)
    if act=="notify":
        latest=one("""SELECT MAX(id) FROM cycling_chat h WHERE (h.a=? OR h.b=?) AND posted>=? AND author!=?
        AND (a=b OR EXISTS(SELECT 1 FROM alliances x WHERE x.a=h.a AND x.b=h.b AND x.created<=h.posted))
        AND author NOT IN (SELECT other FROM cycling_hide WHERE uid=?)""",team,team,me["joined"],uid,uid)
        return jsonify(latest=latest[0] or 0)
    a,z=sorted([team,int(b.get("other",team))])
    since=me["joined"]
    if a!=z:
        link=one("SELECT created FROM alliances WHERE a=? AND b=?",a,z)
        if not link:return fail("Não existe parceria ativa")
        since=max(since,link[0])
    if act=="send":
        msg=required(b,"msg",480)
        c.execute("INSERT INTO cycling_chat(a,b,author,nick,club,posted,msg) VALUES(?,?,?,?,?,?,?)",(a,z,uid,me["nick"],club["title"],now,msg))
    elif act in ("mute","report","erase"):
        item=one("SELECT author FROM cycling_chat WHERE a=? AND b=? AND id=? AND posted>=?",a,z,int(b["id"]),since)
        if not item:return fail("Mensagem indisponível")
        if act=="mute":c.execute("INSERT OR IGNORE INTO cycling_hide VALUES(?,?)",(uid,item[0]))
        if act=="report":c.execute("INSERT OR IGNORE INTO cycling_reports VALUES(?,?,?)",(uid,int(b["id"]),now))
        if act=="erase":
            if not admin and item[0]!=uid:return fail("Sem permissão")
            c.execute("DELETE FROM cycling_chat WHERE id=?",(int(b["id"]),))
        return jsonify(ok=True)
    elif act!="chat":raise ValueError()
    rows=many("""SELECT id,nick,club,posted,msg,author=? AS mine FROM cycling_chat WHERE a=? AND b=? AND posted>=?
    AND author NOT IN (SELECT other FROM cycling_hide WHERE uid=?) ORDER BY id DESC LIMIT 30""",uid,a,z,since,uid)
    return jsonify(rows=rows[::-1])
