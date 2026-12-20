package br.com.calculouber99;
import android.content.Context;import android.os.SystemClock;import org.json.JSONObject;import java.net.*;import java.io.*;import java.nio.charset.StandardCharsets;
final class Account {
 static final String BASE="https://rotabr.vps11710.panel.icontainer.work";
 private static volatile String token="";
 private static android.content.SharedPreferences storage;
 private static final String ALIAS="rotabr_session_v1";
 static synchronized void init(Context context){
  if(storage!=null)return;
  storage=context.getApplicationContext().getSharedPreferences("secure_session",Context.MODE_PRIVATE);
  restore();
 }
 static synchronized boolean hasStoredSession(){return storage!=null&&storage.contains("ciphertext");}
 static synchronized boolean restore(){
  if(!token.isEmpty())return true;
  if(!hasStoredSession())return false;
  // Keystore can temporarily be unavailable after reboot or app replacement.
  // Retain the ciphertext; retry instead of deleting the user's session.
  try{String saved=decrypt(storage.getString("ciphertext",""));if(saved.isEmpty())return false;token=saved;return true;}
  catch(Exception e){return false;}
 }
 private static String decrypt(String value)throws Exception{
  byte[] blob=android.util.Base64.decode(value,android.util.Base64.NO_WRAP);
  if(blob.length<29)throw new IOException("Sessão inválida");
  javax.crypto.Cipher cipher=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
  cipher.init(javax.crypto.Cipher.DECRYPT_MODE,existingKey(),new javax.crypto.spec.GCMParameterSpec(128,java.util.Arrays.copyOfRange(blob,0,12)));
  return new String(cipher.doFinal(java.util.Arrays.copyOfRange(blob,12,blob.length)),StandardCharsets.UTF_8);
 }
 private static javax.crypto.SecretKey existingKey()throws Exception{
  java.security.KeyStore ks=java.security.KeyStore.getInstance("AndroidKeyStore");ks.load(null);
  java.security.Key existing=ks.getKey(ALIAS,null);
  if(!(existing instanceof javax.crypto.SecretKey))throw new IOException("Chave da sessão indisponível");
  return (javax.crypto.SecretKey)existing;
 }
 static synchronized String rememberedEmail(){
  try{if(storage!=null&&storage.contains("email_ciphertext"))return decrypt(storage.getString("email_ciphertext",""));}
  catch(Exception ignored){}
  return "";
 }
 private static javax.crypto.SecretKey key()throws Exception{
  java.security.KeyStore ks=java.security.KeyStore.getInstance("AndroidKeyStore");ks.load(null);
  java.security.Key existing=ks.getKey(ALIAS,null);
  if(existing!=null)return (javax.crypto.SecretKey)existing;
  javax.crypto.KeyGenerator generator=javax.crypto.KeyGenerator.getInstance("AES","AndroidKeyStore");
  generator.init(new android.security.keystore.KeyGenParameterSpec.Builder(ALIAS,android.security.keystore.KeyProperties.PURPOSE_ENCRYPT|android.security.keystore.KeyProperties.PURPOSE_DECRYPT).setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());
  return generator.generateKey();
 }
 private static String encrypt(String value)throws Exception{
  javax.crypto.Cipher cipher=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");cipher.init(javax.crypto.Cipher.ENCRYPT_MODE,key());
  byte[] iv=cipher.getIV(),encrypted=cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
  if(iv.length!=12)throw new IOException("Não foi possível proteger a sessão");
  byte[] blob=new byte[iv.length+encrypted.length];System.arraycopy(iv,0,blob,0,iv.length);System.arraycopy(encrypted,0,blob,iv.length,encrypted.length);
  return android.util.Base64.encodeToString(blob,android.util.Base64.NO_WRAP);
 }
 private static void persist(String value,String email)throws Exception{
  if(storage==null)throw new IOException("Sessão não inicializada");
  android.content.SharedPreferences.Editor edit=storage.edit().putString("ciphertext",encrypt(value));
  if(email!=null&&!email.isEmpty())edit.putString("email_ciphertext",encrypt(email));else edit.remove("email_ciphertext");
  if(!edit.commit())throw new IOException("Não foi possível salvar a sessão");
 }
 private static void rememberEmail(String email){
  if(storage==null||email==null||email.isEmpty()||email.equals(rememberedEmail()))return;
  try{storage.edit().putString("email_ciphertext",encrypt(email)).commit();}catch(Exception ignored){}
 }
 private static volatile long validUntil=0;
 static volatile JSONObject profile=new JSONObject();
 static boolean allowed(){return !token.isEmpty()&&SystemClock.elapsedRealtime()<validUntil;}
 static String token(){return token;}
 static void invalidate(){validUntil=0;}
 static synchronized void clear(){invalidateSession();if(storage!=null)storage.edit().remove("email_ciphertext").commit();}
 private static synchronized void invalidateSession(){validUntil=0;token="";profile=new JSONObject();if(storage!=null)storage.edit().remove("ciphertext").commit();}
 static JSONObject call(String path,JSONObject data)throws Exception{return call(path,data,token);}
 static JSONObject call(String path,JSONObject data,String requestToken)throws Exception{
  if(!requestToken.equals(token))throw new IOException("Sessão alterada");
  HttpURLConnection c=(HttpURLConnection)new URL(BASE+path).openConnection();
  c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(20000);c.setRequestProperty("Accept","application/json");
  if(!requestToken.isEmpty())c.setRequestProperty("Authorization","Bearer "+requestToken);
  try{
   if(data!=null){c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");try(OutputStream out=c.getOutputStream()){out.write(data.toString().getBytes(StandardCharsets.UTF_8));}}
   int status=c.getResponseCode();
   InputStream stream=status>=200&&status<300?c.getInputStream():c.getErrorStream();if(stream==null)throw new IOException("Servidor indisponível");
   ByteArrayOutputStream b=new ByteArrayOutputStream();try(InputStream in=stream){byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){if(b.size()+n>524288)throw new IOException("Resposta inválida");b.write(buf,0,n);}}
   JSONObject o=new JSONObject(b.toString("UTF-8"));if(status==401&&path.equals("/me")&&("session_invalid".equals(o.optString("code"))||"Entre na conta".equals(o.optString("error")))){synchronized(Account.class){if(!requestToken.isEmpty()&&token.equals(requestToken))invalidateSession();}}if(status<200||status>=300)throw new IOException(o.optString("error","Não foi possível concluir. HTTP "+status));return o;
  }finally{c.disconnect();}
 }
 static synchronized void acceptToken(JSONObject o,String email)throws Exception{String next=o.getString("token");if(next.isEmpty())throw new IOException("Sessão inválida");persist(next,email);token=next;invalidate();}
 static JSONObject refresh()throws Exception{String current=token;JSONObject o=call("/me",null);synchronized(Account.class){if(current.isEmpty()||!current.equals(token))throw new IOException("Sessão alterada");profile=o;rememberEmail(o.optString("email"));validUntil=o.optBoolean("allowed",false)?SystemClock.elapsedRealtime()+Math.max(0,Math.min(300000L,o.optLong("access_seconds",0)*1000L)):0;}return o;}
 static void revoke(String old)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL(BASE+"/logout").openConnection();
  c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(15000);c.setRequestMethod("POST");c.setRequestProperty("Authorization","Bearer "+old);try{c.getResponseCode();}finally{c.disconnect();}
 }
 static JSONObject data(String... pairs)throws Exception{JSONObject o=new JSONObject();for(int i=0;i<pairs.length;i+=2)o.put(pairs[i],pairs[i+1]);return o;}
}
