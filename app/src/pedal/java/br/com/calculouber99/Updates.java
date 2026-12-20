package br.com.calculouber99;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.widget.Toast;
import java.net.URL;
import java.net.HttpURLConnection;
import java.io.*;
import org.json.JSONObject;
final class Updates {
 private static final String BASE="https://github.com/TFERRE21/calculouber99/releases/download/";
 private static final String INDEX=BASE+"rotabr-preview-channel/update.json";
 private static boolean running=false;
 private static int offered=0;
 static boolean available(){return true;}
 static String current(MainActivity a){try{return a.getPackageManager().getPackageInfo(a.getPackageName(),0).versionName;}catch(Exception e){return "Desconhecida";}}
 static long versionCode(MainActivity a)throws Exception{return a.getPackageManager().getPackageInfo(a.getPackageName(),0).getLongVersionCode();}
 static boolean trusted(URL u){String h=u.getHost();return "https".equals(u.getProtocol())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)&&("github.com".equalsIgnoreCase(h)||"release-assets.githubusercontent.com".equalsIgnoreCase(h)||"objects.githubusercontent.com".equalsIgnoreCase(h)||"github-releases.githubusercontent.com".equalsIgnoreCase(h));}
 static JSONObject fetch()throws Exception{
  URL u=new URL(INDEX+"?v="+System.currentTimeMillis());
  for(int i=0;i<5;i++){
   if(!trusted(u))throw new IOException("Origem de atualização inválida");
   HttpURLConnection c=(HttpURLConnection)u.openConnection();
   c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(10000);c.setUseCaches(false);
   try{
    int code=c.getResponseCode();
    if(code==301||code==302||code==303||code==307||code==308){String location=c.getHeaderField("Location");if(location==null)throw new IOException("Redirecionamento inválido");u=new URL(u,location);continue;}
    if(code!=200)throw new IOException("Atualização indisponível");
    ByteArrayOutputStream out=new ByteArrayOutputStream();
    try(InputStream in=c.getInputStream()){byte[] b=new byte[2048];int n;while((n=in.read(b))!=-1){if(out.size()+n>16384)throw new IOException("Resposta inválida");out.write(b,0,n);}}
    return new JSONObject(out.toString("UTF-8"));
   }finally{c.disconnect();}
  }
  throw new IOException("Redirecionamentos em excesso");
 }
 static void check(MainActivity a,boolean manual){
  if(!a.foreground||a.isFinishing()||a.isDestroyed())return;
  if(TripService.live){if(manual)Toast.makeText(a,"Pause a atividade antes de atualizar.",Toast.LENGTH_LONG).show();return;}
  if(running){if(manual)Toast.makeText(a,"Já estamos verificando.",Toast.LENGTH_SHORT).show();return;}
  SharedPreferences p=a.getSharedPreferences("updates",0);
  long now=System.currentTimeMillis(),last=p.getLong("lastCheck",0);
  if(!manual&&(a.busy||(!"Meu perfil".equals(a.currentPage)&&!a.currentPage.isEmpty())||(now>=last&&now-last<30*60*1000L)))return;
  running=true;
  if(manual)Toast.makeText(a,"Verificando atualizações...",Toast.LENGTH_SHORT).show();
  new Thread(()->{
   JSONObject result=null;String error=null;
   try{
    JSONObject o=fetch();
    String name=o.getString("versionName"),url=o.getString("url"),hash=o.getString("sha256");
    int code=o.getInt("versionCode");
    if(!a.getPackageName().equals(o.getString("package"))||!"manual-preview".equals(o.getString("channel"))||code<=0||!name.matches("[0-9]+(?:\\.[0-9]+){1,3}")||!hash.matches("[a-f0-9]{64}")||!url.matches(java.util.regex.Pattern.quote(BASE)+"preview-v"+java.util.regex.Pattern.quote(name)+"-build-[0-9]+/RotaBR\\.apk"))throw new IOException("Metadados inválidos");
    if(code>versionCode(a))result=o;
    if(result==null||manual)p.edit().putLong("lastCheck",System.currentTimeMillis()).apply();
   }catch(Exception e){error="Não foi possível consultar atualizações. Tente novamente.";p.edit().putLong("lastCheck",System.currentTimeMillis()-25*60*1000L).apply();}
   final JSONObject update=result;final String failure=error;
   a.runOnUiThread(()->{
    running=false;
    if(!a.foreground||a.isFinishing()||a.isDestroyed()||TripService.live)return;
    if(failure!=null){if(manual)Toast.makeText(a,failure,Toast.LENGTH_LONG).show();return;}
    if(update==null){if(manual)Toast.makeText(a,"Você já está na versão mais recente.",Toast.LENGTH_LONG).show();return;}
    if(!manual&&(a.busy||(!"Meu perfil".equals(a.currentPage)&&!a.currentPage.isEmpty())))return;
    int code=update.optInt("versionCode");
    if(!manual&&offered==code)return;
    offered=code;p.edit().putLong("lastCheck",System.currentTimeMillis()).apply();
    new AlertDialog.Builder(a).setTitle("Nova atualização disponível!")
     .setMessage("Pedal Brasil "+current(a)+" → "+update.optString("versionName")+"\n\nInstale por cima da versão atual, sem desinstalar nem limpar dados. O login protegido e o histórico permanecem no aparelho. O Android solicitará a confirmação da instalação.")
     .setPositiveButton("Atualizar agora",(d,w)->{try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(update.optString("url"))));}catch(Exception e){Toast.makeText(a,"Não foi possível abrir o download.",Toast.LENGTH_LONG).show();}})
     .setNegativeButton("Mais tarde",null).show();
   });
  }).start();
 }
}
