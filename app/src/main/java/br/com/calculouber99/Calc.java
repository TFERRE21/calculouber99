package br.com.calculouber99;
import android.content.*;import java.util.*;import org.json.*;
final class Calc {
static SharedPreferences prefs(Context c){return c.getSharedPreferences("driver",0);}
static double v(Context c,String k,double d){try{return Double.parseDouble(prefs(c).getString(k,""+d));}catch(Exception e){return d;}}
static double cost(Context c){double direct=v(c,"directCost",0);if(direct>0)return direct;return v(c,"fuel",6)/Math.max(.1,v(c,"eff",12))+v(c,"maint",.2)+v(c,"depr",.15)+v(c,"fixed",500)/Math.max(1,v(c,"monthly",3000));}
static String money(double n){return String.format(new Locale("pt","BR"),"R$ %.2f",n);}
static int metric(Context c,double actual,double goal){if(actual>=goal)return 2;double tolerance=Math.max(0,Math.min(30,v(c,"tolerance",10)))/100;return actual>=0&&actual>=goal*(1-tolerance)?1:0;}
static int rank(Context c,double f,double k,double m){if(f<=0||k<=0||m<=0)return 0;double profit=f-k*cost(c);if(profit<0)return 0;return Math.min(Math.min(metric(c,f/k,v(c,"goalKm",2)),metric(c,f*60/m,v(c,"goalHour",40))),Math.min(metric(c,profit,v(c,"goalProfit",0)),metric(c,100*profit/f,v(c,"goalMargin",0))));}
static String title(int r){return new String[]{"ABAIXO DA META","PRÓXIMA DA META","BOA CORRIDA"}[r];}
static String summary(Context c,double f,double k,double m){return money(f/k)+"/km  •  "+money(f*60/m)+"/h\nCusto "+money(k*cost(c))+" | Lucro "+money(f-k*cost(c));}
static synchronized void save(Context c,String p,double f,double k,double m,boolean done){try{JSONArray a=new JSONArray(prefs(c).getString("history","[]"));JSONObject o=new JSONObject();o.put("p",p);o.put("f",f);o.put("k",k);o.put("m",m);o.put("c",k*cost(c));o.put("done",done);o.put("rank",rank(c,f,k,m));o.put("t",System.currentTimeMillis());if(a.length()>=2000)a.remove(0);a.put(o);prefs(c).edit().putString("history",a.toString()).apply();}catch(Exception e){}}
static synchronized boolean saveTrip(Context c,String p,double f,double k,double m,double extras){try{JSONArray a=new JSONArray(prefs(c).getString("history","[]"));JSONObject o=new JSONObject();o.put("p",p);o.put("f",f);o.put("k",k);o.put("m",m);o.put("c",k*cost(c)+extras);o.put("done",true);o.put("extras",extras);o.put("rank",rank(c,f-extras,k,m));o.put("t",System.currentTimeMillis());if(a.length()>=2000)a.remove(0);a.put(o);return prefs(c).edit().putString("history",a.toString()).commit();}catch(Exception e){return false;}}
}