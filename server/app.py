import os, sqlite3, time, secrets, hashlib, hmac, re
from flask import Flask, request, jsonify
from flask_limiter import Limiter
from flask_limiter.util import get_remote_address
from werkzeug.security import generate_password_hash, check_password_hash
import stripe

app=Flask(__name__)
app.config["MAX_CONTENT_LENGTH"]=16384

def persistent_storage_ready():
    # Require a writable, mounted data directory before enabling paid service.
    from pathlib import Path
    p=Path(DB).resolve()
    return Path("/data") in p.parents and os.path.ismount("/data") and os.access(p.parent,os.W_OK)
limiter=Limiter(get_remote_address,app=app,default_limits=["120 per minute"],storage_uri=os.environ.get("RATE_LIMIT_STORAGE","memory://"))
DB=os.environ.get("ROTABR_DB","/data/rotabr.sqlite3")
stripe.api_key=os.environ.get("STRIPE_SECRET_KEY")
def db():
    c=sqlite3.connect(DB,timeout=10)
    c.row_factory=sqlite3.Row
    c.execute("PRAGMA foreign_keys=ON")
    return c
with db() as c:
    c.executescript("""CREATE TABLE IF NOT EXISTS users(id INTEGER PRIMARY KEY,email TEXT UNIQUE NOT NULL,name TEXT NOT NULL,password TEXT NOT NULL,created INTEGER NOT NULL,trial_end INTEGER NOT NULL,verified INTEGER DEFAULT 0,customer TEXT UNIQUE); CREATE TABLE IF NOT EXISTS sessions(token TEXT PRIMARY KEY,uid INTEGER REFERENCES users(id),expires INTEGER); CREATE TABLE IF NOT EXISTS codes(token TEXT PRIMARY KEY,uid INTEGER REFERENCES users(id),purpose TEXT,expires INTEGER); CREATE TABLE IF NOT EXISTS subscriptions(id TEXT PRIMARY KEY,uid INTEGER REFERENCES users(id),status TEXT,period_end INTEGER);""")
with db() as c:
    c.execute("CREATE TABLE IF NOT EXISTS checkout_attempts(uid INTEGER PRIMARY KEY REFERENCES users(id), session_id TEXT, attempt TEXT NOT NULL)")
    c.execute("CREATE TABLE IF NOT EXISTS billing_sync(uid INTEGER PRIMARY KEY REFERENCES users(id), checked INTEGER NOT NULL)")

with db() as c:
    c.execute("CREATE TABLE IF NOT EXISTS verify_challenges(uid INTEGER PRIMARY KEY REFERENCES users(id), hashed TEXT NOT NULL, expires INTEGER NOT NULL, attempts INTEGER NOT NULL, sent INTEGER NOT NULL)")
def sync_customer(uid, customer, force=False):
    if not customer or not stripe.api_key:return False
    with db() as c:
        last=c.execute("SELECT checked FROM billing_sync WHERE uid=?",(uid,)).fetchone()
    if not force and last and time.time()-last["checked"]<60:return True
    price=os.environ["STRIPE_PRICE_ID"]
    seen=[]
    try:
        for sub in stripe.Subscription.list(customer=customer,status="all",limit=100).auto_paging_iter():
            valid=[i for i in sub["items"]["data"] if i["price"]["id"]==price]
            if not valid:continue
            end=max(i.get("current_period_end",sub.get("current_period_end",0)) for i in valid)
            seen.append((sub["id"],uid,sub["status"],end))
    except stripe.StripeError as e:
        app.logger.warning("Pedal Brasil sync failed: %s",type(e).__name__)
        return False
    with db() as c:
        c.execute("BEGIN IMMEDIATE")
        c.execute("UPDATE subscriptions SET status='unconfirmed' WHERE uid=?",(uid,))
        for row in seen:
            c.execute("INSERT INTO subscriptions VALUES(?,?,?,?) ON CONFLICT(id) DO UPDATE SET status=excluded.status,period_end=excluded.period_end WHERE subscriptions.uid=excluded.uid",row)
        c.execute("INSERT INTO billing_sync VALUES(?,?) ON CONFLICT(uid) DO UPDATE SET checked=excluded.checked",(uid,int(time.time())))
    return True

def digest(t): return hashlib.sha256(t.encode()).hexdigest()
def body(): return request.get_json(silent=True) or {}
SESSION_IDLE_SECONDS=86400*30
SESSION_RENEW_WINDOW=86400*23

def session(c,u):
    t=secrets.token_urlsafe(40)
    c.execute("INSERT INTO sessions VALUES(?,?,?)",(digest(t),u["id"],int(time.time())+SESSION_IDLE_SECONDS))
    return t
def renew_session(c,raw_token,now):
    # Extend only an existing, unexpired session; logout/reset cannot be undone.
    c.execute("UPDATE sessions SET expires=? WHERE token=? AND expires>? AND expires<?",(now+SESSION_IDLE_SECONDS,digest(raw_token),now,now+SESSION_RENEW_WINDOW))

def user(c):
    auth=request.headers.get("Authorization","")
    if not auth.startswith("Bearer "): return None
    return c.execute("SELECT users.* FROM users JOIN sessions ON uid=users.id WHERE token=? AND expires>?",(digest(auth[7:]),int(time.time()))).fetchone()
def access(c,u):
    paid=c.execute("SELECT MAX(period_end) AS paid_end FROM subscriptions WHERE uid=? AND status='active' AND period_end>?",(u["id"],int(time.time()))).fetchone()
    end=max(u["trial_end"],paid["paid_end"] or 0)
    seconds=max(0,end-int(time.time())) if u["verified"] else 0
    return dict(name=u["name"],email=u["email"],verified=bool(u["verified"]),trial_end=u["trial_end"],allowed=seconds>0,access_seconds=seconds,paid_active=bool(u["verified"] and (paid["paid_end"] or 0)>time.time()),paid_until=paid["paid_end"] or 0)
class MailError(Exception):
    pass

def send_code(c,u,purpose):
    import urllib.request, urllib.error, json, ssl
    key=os.environ.get("RESEND_API_KEY","").strip()
    if not key.startswith("re_"):
        app.logger.error("Pedal Brasil mail: missing or invalid RESEND_API_KEY format")
        raise MailError("Envio de e-mail não configurado corretamente. Contate o suporte.")
    sender=os.environ.get("MAIL_FROM","Pedal Brasil <rotabr@oolivo.com.br>").strip()
    now=int(time.time())
    if purpose=="verificação":
        old=c.execute("SELECT sent FROM verify_challenges WHERE uid=?",(u["id"],)).fetchone()
        if old and now-old["sent"]<60:raise MailError("Aguarde 60 segundos antes de solicitar outro código.")
        token=f"{secrets.randbelow(10000):04d}"
        c.execute("INSERT INTO verify_challenges VALUES(?,?,?,?,?) ON CONFLICT(uid) DO UPDATE SET hashed=excluded.hashed,expires=excluded.expires,attempts=0,sent=excluded.sent",(u["id"],generate_password_hash(token),now+600,0,now))
        c.execute("DELETE FROM codes WHERE uid=? AND purpose=?",(u["id"],purpose))
        subject="Seu código Pedal Brasil"
        message="Seu código de confirmação é "+token+". Válido por 10 minutos. Não compartilhe este código. Se não solicitou, ignore esta mensagem."
    else:
        token=secrets.token_urlsafe(32)
        c.execute("DELETE FROM codes WHERE uid=? AND purpose=?",(u["id"],purpose))
        c.execute("INSERT INTO codes VALUES(?,?,?,?)",(digest(token),u["id"],purpose,now+1800))
        subject="Recuperação de senha Pedal Brasil"
        message="Seu código de recuperação é "+token+". Válido por 30 minutos. Não compartilhe este código."
    payload={"from":sender,"to":[u["email"]],"subject":subject,"text":message,"html":'<div style="font-family:Arial,sans-serif;max-width:480px;margin:auto;padding:24px;color:#17372a"><h2 style="color:#008b43">Pedal Brasil</h2><p>'+subject+'</p><p style="font-size:26px;font-weight:bold;overflow-wrap:anywhere;background:#edf8f0;padding:20px;border-radius:12px">'+token+'</p><p>'+("Válido por 10 minutos." if purpose=="verificação" else "Válido por 30 minutos.")+'</p><p>Não compartilhe este código. Se não solicitou, ignore esta mensagem.</p></div>'}
    req=urllib.request.Request("https://api.resend.com/emails",data=json.dumps(payload).encode(),headers={"Authorization":"Bearer "+key,"Content-Type":"application/json","User-Agent":"Pedal Brasil/2.1"},method="POST")
    try:
        with urllib.request.urlopen(req,timeout=15,context=ssl.create_default_context()) as response:
            result=json.loads(response.read())
            if not result.get("id"):raise MailError("Resposta de envio inválida. Tente novamente.")
        app.logger.info("Pedal Brasil mail: accepted by Resend")
    except urllib.error.HTTPError as e:
        app.logger.error("Pedal Brasil mail: Resend HTTP %s",e.code)
        if e.code in (401,403):raise MailError("Envio de e-mail não autorizado pelo provedor. Contate o suporte.") from None
        if e.code==429:raise MailError("Limite de envio atingido. Tente novamente mais tarde.") from None
        raise MailError("Provedor de e-mail recusou o envio. Contate o suporte.") from None
    except (urllib.error.URLError,TimeoutError,OSError) as e:
        app.logger.error("Pedal Brasil mail: connection failed (%s)",type(e).__name__)
        raise MailError("Não foi possível conectar ao serviço de e-mail. Tente novamente.") from None

@app.get("/")
def index(): return jsonify(service="Pedal Brasil",status="online",health="/health")
@app.get("/health")
def health(): return jsonify(ok=True)
@app.get("/readiness")
def readiness():
    return jsonify(api=True,pedal_enabled=pedal_enabled(),email_configured=bool(os.environ.get("RESEND_API_KEY","").strip().startswith("re_") and os.environ.get("MAIL_FROM")),stripe_configured=bool(os.environ.get("STRIPE_SECRET_KEY") and os.environ.get("STRIPE_PRICE_ID")),webhook_configured=bool(os.environ.get("STRIPE_WEBHOOK_SECRET")),billing_enabled=os.environ.get("ENABLE_EXTERNAL_BILLING")=="true",persistent_path=persistent_storage_ready())
@app.post("/register")
@limiter.limit("5 per hour")
def register():
    b=body(); email=str(b.get("email","")).strip().lower(); name=str(b.get("name","")).strip(); password=str(b.get("password",""))
    if not re.fullmatch(r"[^@\s]+@[^@\s]+\.[^@\s]+",email) or len(email)>254 or not 1<=len(name)<=120 or not 8<=len(password)<=128 or b.get("terms") is not True:return jsonify(error="Dados inválidos"),400
    try:
        with db() as c:
            c.execute("INSERT INTO users(email,name,password,created,trial_end) VALUES(?,?,?,?,0)",(email,name,generate_password_hash(password),int(time.time())))
            u=c.execute("SELECT * FROM users WHERE email=?",(email,)).fetchone()
            send_code(c,u,"verificação")
            return jsonify(token=session(c,u))
    except sqlite3.IntegrityError:return jsonify(error="Não foi possível cadastrar. Tente entrar ou recuperar a senha."),409
    except MailError as e:return jsonify(error=str(e)),503
    except Exception as e:
        app.logger.error("Pedal Brasil account operation failed: %s",type(e).__name__)
        return jsonify(error="Falha interna ao processar a conta. Contate o suporte."),503
@app.post("/login")
@limiter.limit("10 per minute")
def login():
    b=body()
    with db() as c:
        u=c.execute("SELECT * FROM users WHERE email=?",(str(b.get("email","")).strip().lower(),)).fetchone()
        if not u or not check_password_hash(u["password"],str(b.get("password",""))):return jsonify(error="Credenciais inválidas"),401
        return jsonify(token=session(c,u),**access(c,u))
@app.post("/verify")
@limiter.limit("10 per minute")
def verify():
    with db() as c:
        c.execute("BEGIN IMMEDIATE")
        u=user(c)
        if not u:return jsonify(error="Entre na conta"),401
        if u["verified"]:return jsonify(ok=True)
        row=c.execute("SELECT * FROM verify_challenges WHERE uid=?",(u["id"],)).fetchone()
        if not row or row["expires"]<=time.time():return jsonify(error="Código vencido. Solicite um novo código de quatro números."),400
        if row["attempts"]>=5:return jsonify(error="Limite de tentativas atingido. Solicite outro código."),429
        code=str(body().get("code","")).strip()
        if not re.fullmatch(r"[0-9]{4}",code) or not check_password_hash(row["hashed"],code):
            c.execute("UPDATE verify_challenges SET attempts=attempts+1 WHERE uid=?",(u["id"],))
            return jsonify(error="Código incorreto."),400
        c.execute("UPDATE users SET verified=1,trial_end=CASE WHEN trial_end=0 THEN ? ELSE trial_end END WHERE id=?",(int(time.time())+5*86400,u["id"]))
        c.execute("DELETE FROM verify_challenges WHERE uid=?",(u["id"],))
        return jsonify(ok=True)
@app.get("/me")
def me():
    with db() as c:
        u=user(c)
        if not u:return jsonify(error="Entre na conta",code="session_invalid"),401
    if u["customer"]:sync_customer(u["id"],u["customer"])
    with db() as c:
        u=user(c)
        if not u:return jsonify(error="Entre na conta",code="session_invalid"),401
        if u["verified"]:renew_session(c,request.headers.get("Authorization","")[7:],int(time.time()))
        return jsonify(**access(c,u),billing_enabled=os.environ.get("ENABLE_EXTERNAL_BILLING")=="true" and persistent_storage_ready())
@app.post("/logout")
def logout():
    with db() as c:c.execute("DELETE FROM sessions WHERE token=?",(digest(request.headers.get("Authorization","")[7:]),))
    return jsonify(ok=True)
@app.get("/terms")
def terms():
    return "Pedal Brasil — avaliação. GPS e referências às fotos são locais. Mapas online consultam a região no OpenStreetMap. Nome, e-mail e senha são usados para cadastro. A pedido, data, distância e duração são enviadas para validar benefícios. Após confirmação na Stripe, a assinatura de R$ 30 é renovada mensalmente até cancelamento no portal. Cadastro e confirmação de e-mail obrigatórios. R$ 5 de desconto por 100 km completos no mês, até R$ 25 a partir de 500 km. Mensalidade mínima de R$ 5. Sem exigência de dias ativos ou acúmulo entre meses. Solicite no mês de Brasília, mais de uma hora antes da renovação. Assinaturas antigas continuam separadas."
@app.post("/resend-verification")
@limiter.limit("3 per hour")
def resend_verification():
    try:
        with db() as c:
            u=user(c)
            if not u or u["verified"]:return jsonify(error="Conta não elegível"),400
            send_code(c,u,"verificação")
        return jsonify(ok=True)
    except Exception:return jsonify(error="Serviço de e-mail indisponível"),503
@app.post("/recover")
@limiter.limit("5 per hour")
def recover():
    try:
        with db() as c:
            u=c.execute("SELECT * FROM users WHERE email=?",(str(body().get("email","")).strip().lower(),)).fetchone()
            if u:send_code(c,u,"recuperação")
    except Exception:pass
    return jsonify(ok=True)
@app.post("/reset")
@limiter.limit("5 per minute")
def reset():
    b=body(); p=str(b.get("password",""))
    if not 8<=len(p)<=128:return jsonify(error="Senha inválida"),400
    with db() as c:
        row=c.execute("SELECT * FROM codes WHERE token=? AND purpose=? AND expires>?",(digest(str(b.get("code",""))),"recuperação",int(time.time()))).fetchone()
        if not row:return jsonify(error="Código inválido"),400
        c.execute("UPDATE users SET password=? WHERE id=?",(generate_password_hash(p),row["uid"]))
        c.execute("DELETE FROM sessions WHERE uid=?",(row["uid"],))
        c.execute("DELETE FROM codes WHERE uid=? AND purpose=?",(row["uid"],"recuperação"))
    return jsonify(ok=True)
@app.post("/checkout")
@limiter.limit("6 per minute")
def checkout():
    if os.environ.get("ENABLE_EXTERNAL_BILLING")!="true" or not stripe.api_key or not persistent_storage_ready():return jsonify(error="Pagamento externo não habilitado ou armazenamento não validado"),503
    with db() as c:
        u=user(c)
        if not u or not u["verified"]:return jsonify(error="Conta verificada necessária"),401
        if u["trial_end"]>time.time():return jsonify(error="Seu período gratuito ainda está ativo. Nenhuma cobrança necessária."),409
        uid=u["id"]
        customer_id=u["customer"]
    try:
        if not customer_id:
            customer=stripe.Customer.create(email=u["email"],metadata={"app":"rotabr","uid":str(uid)},idempotency_key="rotabr-customer-"+str(uid))
            customer_id=customer.id
            with db() as c:c.execute("UPDATE users SET customer=? WHERE id=? AND customer IS NULL",(customer_id,uid))
        if not sync_customer(uid,customer_id,True):return jsonify(error="Não foi possível verificar assinaturas"),503
        with db() as c:
            c.execute("BEGIN IMMEDIATE")
            if c.execute("SELECT 1 FROM subscriptions WHERE uid=? AND status IN ('active','trialing','past_due','unpaid','incomplete','paused')",(uid,)).fetchone():return jsonify(error="Já existe assinatura. Gerencie-a antes de contratar outra."),409
            old=c.execute("SELECT * FROM checkout_attempts WHERE uid=?",(uid,)).fetchone()
            if old and old["session_id"]:
                prior=stripe.checkout.Session.retrieve(old["session_id"])
                if prior.status=="open":return jsonify(url=prior.url)
                if prior.status=="complete":return jsonify(error="Pagamento em confirmação. Atualize seu acesso."),409
            attempt=old["attempt"] if old and not old["session_id"] else secrets.token_hex(24)
            c.execute("INSERT INTO checkout_attempts VALUES(?,NULL,?) ON CONFLICT(uid) DO UPDATE SET session_id=NULL,attempt=excluded.attempt",(uid,attempt))
        root=os.environ["PUBLIC_URL"].rstrip("/")
        checkout=stripe.checkout.Session.create(mode="subscription",customer=customer_id,line_items=[{"price":os.environ["STRIPE_PRICE_ID"],"quantity":1}],payment_method_types=["card"],metadata={"app":"rotabr","uid":str(uid)},subscription_data={"metadata":{"app":"rotabr","uid":str(uid)}},success_url=root+"/payment-return",cancel_url=root+"/payment-return",idempotency_key="rotabr-checkout-"+attempt)
        with db() as c:c.execute("UPDATE checkout_attempts SET session_id=? WHERE uid=? AND attempt=?",(checkout.id,uid,attempt))
        return jsonify(url=checkout.url)
    except stripe.StripeError as e:
        app.logger.warning("Pedal Brasil checkout failed: %s",type(e).__name__)
        return jsonify(error="Não foi possível abrir o pagamento"),502

@app.post("/billing/portal")
def portal():
    if os.environ.get("ENABLE_EXTERNAL_BILLING")!="true" or not stripe.api_key:return jsonify(error="Pagamento externo não habilitado"),503
    with db() as c:
        u=user(c)
        if not u or not u["verified"] or not u["customer"]:return jsonify(error="Assinatura não localizada"),404
    try:
        portal=stripe.billing_portal.Session.create(customer=u["customer"],return_url=os.environ["PUBLIC_URL"].rstrip("/")+"/payment-return")
        return jsonify(url=portal.url)
    except stripe.StripeError:return jsonify(error="Portal de assinatura indisponível"),503

@app.get("/payment-return")
def payment_return():return "Retorne ao Pedal Brasil e atualize sua assinatura."
@app.post("/stripe/webhook")
def webhook():
    try:event=stripe.Webhook.construct_event(request.get_data(),request.headers.get("Stripe-Signature",""),os.environ["STRIPE_WEBHOOK_SECRET"])
    except Exception:return "",400
    if event["type"] in ("customer.subscription.created","customer.subscription.updated","customer.subscription.deleted"):
        obj=event["data"]["object"]
        with db() as c:
            u=c.execute("SELECT id FROM users WHERE customer=?",(obj["customer"],)).fetchone()
            if u:
                sub=stripe.Subscription.retrieve(obj["id"])
                items=sub["items"]["data"]
                valid=[i for i in items if i["price"]["id"]==os.environ["STRIPE_PRICE_ID"]]
                end=max([i.get("current_period_end",sub.get("current_period_end",0)) for i in valid] or [0])
                c.execute("INSERT INTO subscriptions VALUES(?,?,?,?) ON CONFLICT(id) DO UPDATE SET status=excluded.status,period_end=excluded.period_end",(sub["id"],u["id"],sub["status"] if valid else "invalid",end))
    return "",200
@app.get("/admin/summary")
def admin():
    secret=os.environ.get("ADMIN_TOKEN")
    if not secret or not hmac.compare_digest(request.headers.get("Authorization",""),"Bearer "+secret):return "",401
    with db() as c:
        return jsonify(users=c.execute("SELECT count(*) FROM users").fetchone()[0],trial=c.execute("SELECT count(*) FROM users WHERE verified=1 AND trial_end>?",(int(time.time()),)).fetchone()[0],active=c.execute("SELECT count(DISTINCT uid) FROM subscriptions WHERE status='active' AND period_end>?",(int(time.time()),)).fetchone()[0])

# Pedal Brasil: separate product, never reprice or migrate a driver's subscription.
from datetime import datetime, timezone, timedelta
from server.pedal_rules import earned, period

with db() as c:
    c.executescript("""
    CREATE TABLE IF NOT EXISTS pedal_rewards(uid INTEGER, month TEXT, amount INTEGER, sub TEXT, renewal INTEGER, PRIMARY KEY(uid,month));
    CREATE TABLE IF NOT EXISTS pedal_checkout(uid INTEGER PRIMARY KEY, session_id TEXT, attempt TEXT);
    """)

PEDAL_PRICE=os.getenv("PEDAL_PRICE_ID","price_1Uo5VDCCSBhBJictXDexsQOd")
def pedal_billing_reason():
    if os.getenv("ENABLE_PEDAL")!="true" or os.getenv("ENABLE_EXTERNAL_BILLING")!="true":
        return "A contratação ainda está desativada no servidor."
    if not PEDAL_PRICE or PEDAL_PRICE==os.getenv("STRIPE_PRICE_ID") or not stripe.api_key:
        return "Configuração do pagamento pendente."
    if not persistent_storage_ready():
        return "Armazenamento seguro da conta indisponível."
    if not os.getenv("STRIPE_WEBHOOK_SECRET"):
        return "Confirmação segura de pagamentos não configurada."
    if not os.getenv("PUBLIC_URL","").startswith("https://"):
        return "Endereço seguro do checkout não configurado."
    return ""

def pedal_enabled():
    return not pedal_billing_reason()

def pedal_contracts(customer):
    if not customer:return [],None
    contracts=[s for s in stripe.Subscription.list(customer=customer,status="all",limit=100).auto_paging_iter() if s["status"] not in ("canceled","incomplete_expired") and any(i["price"]["id"]==PEDAL_PRICE for i in s["items"]["data"])]
    valid=next((s for s in contracts if s["status"]=="active" and len(s["items"]["data"])==1 and s["items"]["data"][0]["price"]["id"]==PEDAL_PRICE),None)
    return contracts,valid

@app.get("/pedal/status")
def pedal_status():
    with db() as c:
        u=user(c)
        if not u:return jsonify(error="Entre novamente"),401
        reward=c.execute("SELECT amount FROM pedal_rewards WHERE uid=? AND month=?",(u["id"],period(time.time()))).fetchone()
    if not u["verified"] or not pedal_enabled():return jsonify(verified=bool(u["verified"]),enabled=False,reason=pedal_billing_reason() if u["verified"] else "Confirme seu e-mail.")
    try:
        subs,active=pedal_contracts(u["customer"])
        renewal=(active["items"]["data"][0].get("current_period_end") or active.get("current_period_end") or 0) if active else 0
        return jsonify(verified=True,enabled=True,existing=bool(subs),active=bool(active and renewal>time.time()),customer=bool(u["customer"]),discount=reward[0] if reward else 0,renewal=renewal)
    except stripe.StripeError:return jsonify(error="Não foi possível verificar o plano"),503

@app.get("/pedal/advertisement")
@limiter.limit("30 per minute")
def advertisement():
    # First-party sponsor slots only: no tracking or third-party SDK.
    import json
    from urllib.parse import urlsplit
    placement=request.args.get("placement","")
    if placement not in ("home","ranking","history"):return jsonify(active=False)
    try:
        campaigns=json.loads(os.getenv("PEDAL_ADS_JSON","{}"))
        ad=campaigns.get(placement,{})
        title=str(ad.get("title","")).strip()[:80]
        copy=str(ad.get("body","")).strip()[:200]
        url=str(ad.get("url","")).strip()
        parsed=urlsplit(url)
        if not title or len(url)>1000 or parsed.scheme!="https" or not parsed.hostname or parsed.username is not None or parsed.password is not None or any(ch.isspace() for ch in url):
            return jsonify(active=False)
        return jsonify(active=True,title=title,body=copy,url=url)
    except (TypeError,ValueError,AttributeError):return jsonify(active=False)

@app.post("/pedal/checkout")
@limiter.limit("5 per minute")
def pedal_checkout():
    if not pedal_enabled():return jsonify(error=pedal_billing_reason()),503
    try:
        with db() as c:
            c.execute("BEGIN IMMEDIATE")
            u=user(c)
            if not u or not u["verified"]:return jsonify(error="Verifique sua conta"),401
            uid=u["id"]
            price=stripe.Price.retrieve(PEDAL_PRICE)
            if not(price.active and price.currency=="brl" and price.unit_amount==3000 and price.recurring and price.recurring.interval=="month" and price.recurring.interval_count==1):
                return jsonify(error="Plano mensal não configurado"),503
            customer=u["customer"] or stripe.Customer.create(email=u["email"],metadata={"app":"pedal","uid":str(uid)},idempotency_key="pedal-user-"+str(uid)).id
            c.execute("UPDATE users SET customer=? WHERE id=?",(customer,uid))
            if pedal_contracts(customer)[0]:return jsonify(error="Já existe um contrato nesta conta"),409
            for prior in stripe.checkout.Session.list(customer=customer,status="open",limit=10).auto_paging_iter():
                if prior.mode=="subscription":
                    if prior.metadata.get("app")=="pedal" and prior.metadata.get("price")==price.id:return jsonify(url=prior.url)
                    return jsonify(error="Há outro checkout em aberto. Aguarde sua expiração."),409
            root=os.environ["PUBLIC_URL"].rstrip("/")
            meta={"app":"pedal","uid":str(uid),"price":price.id}
            old=c.execute("SELECT session_id FROM pedal_checkout WHERE uid=?",(uid,)).fetchone()
            attempt=hashlib.sha256((str(uid)+price.id+(old[0] if old else "first")).encode()).hexdigest()
            session_obj=stripe.checkout.Session.create(mode="subscription",customer=customer,line_items=[{"price":price.id,"quantity":1}],metadata=meta,subscription_data={"metadata":meta},success_url=root+"/payment-return",cancel_url=root+"/payment-return",idempotency_key="pedal-"+attempt)
            c.execute("INSERT OR REPLACE INTO pedal_checkout VALUES(?,?,?)",(uid,session_obj.id,attempt))
            return jsonify(url=session_obj.url)
    except stripe.StripeError:return jsonify(error="Pagamento indisponível"),503

@app.post("/pedal/reward")
@limiter.limit("6 per minute")
def pedal_reward():
    if not pedal_enabled():return jsonify(error="Plano indisponível"),503
    now=time.time()
    month=period(now)
    try:
        amount=earned(body()["rides"],now)
    except (ValueError,TypeError,KeyError,OverflowError,OSError):return jsonify(error="Confira a duração, datas e distâncias"),400
    try:
        with db() as c:
            c.execute("BEGIN IMMEDIATE")
            u=user(c)
            if not u or not u["verified"]:return jsonify(error="Verifique sua conta"),401
            uid=u["id"]
            _,s=pedal_contracts(u["customer"])
            if not s or s.get("cancel_at_period_end"):return jsonify(error="É preciso ter renovação ativa"),409
            renewal=s["items"]["data"][0].get("current_period_end") or s.get("current_period_end")
            if not renewal or renewal<now+3600:return jsonify(error="Renovação em processamento"),409
            old=c.execute("SELECT * FROM pedal_rewards WHERE uid=? AND month=?",(uid,month)).fetchone()
            if old and (old["amount"]>=amount or old["renewal"]!=renewal or old["sub"]!=s.id):return jsonify(discount=old["amount"])
            if not amount:return jsonify(discount=0)
            if (s.get("discounts") or s.get("discount")) and not old:return jsonify(error="Já existe desconto pendente nesta renovação"),409
            code="pedal-%s-%s-%s-%s"%(uid,month,renewal,amount)
            coupon=stripe.Coupon.create(duration="once",currency="brl",amount_off=amount*100,name="Pedal Brasil "+month,max_redemptions=1,idempotency_key=code+"-coupon")
            stripe.Subscription.modify(s.id,discounts=[{"coupon":coupon.id}],proration_behavior="none",idempotency_key=code+"-apply")
            c.execute("INSERT OR REPLACE INTO pedal_rewards VALUES(?,?,?,?,?)",(uid,month,amount,s.id,renewal))
            return jsonify(discount=amount)
    except stripe.StripeError:return jsonify(error="O desconto não foi confirmado. Consulte sua conta."),503

from server.community import attach as attach_community
def club_access(u):
    if not stripe.api_key or not u["customer"] or not PEDAL_PRICE:return False
    try:
        sub=pedal_contracts(u["customer"])[1]
        if not sub:return False
        end=sub["items"]["data"][0].get("current_period_end") or sub.get("current_period_end") or 0
        return end>time.time()
    except stripe.StripeError:return False
attach_community(app,db,user,limiter,club_access)

from server.oolivo_orders import attach_pdf
attach_pdf(app,limiter,"https://rotabr.vps11710.panel.icontainer.work")
