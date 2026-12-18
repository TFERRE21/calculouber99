from datetime import datetime, timezone, timedelta
def period(t):
    return datetime.fromtimestamp(t,timezone(timedelta(hours=-3))).strftime("%Y-%m")
def earned(rides, now):
    if type(rides)!=list or len(rides)>200:raise ValueError()
    total=0
    end=0
    for row in sorted(rides,key=lambda x:x["id"]):
        t,m,ms=row["id"],row["m"],row["ms"]
        if not all(type(x)==int for x in (t,m,ms)):raise ValueError()
        if not 0<ms<=86400000 or not 0<m<=600000 or t>now*1000+60000 or period(t/1000)!=period(now) or t-ms<end or m*3600/ms>80:raise ValueError()
        total+=m
        end=t
    return min(15,total//100000*5)
