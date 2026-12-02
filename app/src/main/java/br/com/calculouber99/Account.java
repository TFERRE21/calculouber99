package br.com.calculouber99;
import android.content.Context;import android.os.SystemClock;import org.json.JSONObject;import java.net.*;import java.io.*;import java.nio.charset.StandardCharsets;
final class Account {
 static final String BASE="https://rotabr.vps11710.panel.icontainer.work";
 private static volatile String token="";
 private static volatile long validUntil=0;
 static volatile JSONObject profile=new JSONObject();
 static boolean allowed(){return !token.isEmpty()&&SystemClock.elapsedRealtime()<validUntil;}
 static String token(){return token;}
 static void invalidate(){validUntil=0;}
 static void clear(){validUntil=0;token="";profile=new JSONObject();}
 static JSONObject call(String path,JSONObject data)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL(BASE+path).openConnection();
  c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(20000);c.setRequestProperty("Accept","application/json");
  if(!token.isEmpty())c.setRequestProperty("Authorization","Bearer "+token);
  try{
   if(data!=null){c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");try(OutputStream out=c.getOutputStream()){out.write(data.toString().getBytes(StandardCharsets.UTF_8));}}
   int status=c.getResponseCode();if(status==401&&path.equals("/me"))clear();
   InputStream stream=status>=200&&status<300?c.getInputStream():c.getErrorStream();if(stream==null)throw new IOException("Servidor indisponível");
   ByteArrayOutputStream b=new ByteArrayOutputStream();try(InputStream in=stream){byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){if(b.size()+n>65536)throw new IOException("Resposta inválida");b.write(buf,0,n);}}
   JSONObject o=new JSONObject(b.toString("UTF-8"));if(status<200||status>=300)throw new IOException(o.optString("error","Não foi possível concluir. HTTP "+status));return o;
  }finally{c.disconnect();}
 }
 static void acceptToken(JSONObject o)throws Exception{token=o.getString("token");invalidate();}
 static JSONObject refresh()throws Exception{JSONObject o=call("/me",null);profile=o;validUntil=o.optBoolean("allowed",false)?SystemClock.elapsedRealtime()+Math.max(0,Math.min(300000L,o.optLong("access_seconds",0)*1000L)):0;return o;}
 static JSONObject data(String... pairs)throws Exception{JSONObject o=new JSONObject();for(int i=0;i<pairs.length;i+=2)o.put(pairs[i],pairs[i+1]);return o;}
}
