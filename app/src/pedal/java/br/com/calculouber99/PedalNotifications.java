package br.com.calculouber99;
import android.app.*;
import android.app.job.*;
import android.content.*;
import android.os.*;
import org.json.*;
public final class PedalNotifications extends JobService {
 static final int JOB=9721;
 static String key(String token){return java.util.UUID.nameUUIDFromBytes(token.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();}
 static void enable(Context c,boolean on){
  JobScheduler js=c.getSystemService(JobScheduler.class);
  if(!on){js.cancel(JOB);c.getSystemService(NotificationManager.class).cancel(JOB);return;}
  if(js.getPendingJob(JOB)==null)js.schedule(new JobInfo.Builder(JOB,new ComponentName(c,PedalNotifications.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(15*60*1000L).setPersisted(true).build());
 }
 static void check(Context c,String owner) throws Exception{
  if(owner.isEmpty())return;
  SharedPreferences p=c.getSharedPreferences("pedal_alerts",0);
  if(!p.getBoolean(key(owner),false))return;
  JSONObject o=Account.call("/pedal/community",Account.data("op","notify"),owner);
  long top=o.optLong("latest"),last=p.getLong("cursor"+key(owner),0);
  if(top<=last||!owner.equals(Account.token())||!p.getBoolean(key(owner),false))return;
  NotificationManager nm=c.getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel("teams","Mensagens de equipe",NotificationManager.IMPORTANCE_DEFAULT));
  if(!nm.areNotificationsEnabled())return;
  if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)return;
  PendingIntent open=PendingIntent.getActivity(c,JOB,new Intent(c,MainActivity.class).setAction("teams.open").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE);
  nm.notify(JOB,new Notification.Builder(c,"teams").setSmallIcon(android.R.drawable.ic_dialog_email).setContentTitle("Pedal Brasil").setContentText("Há novas mensagens nos chats da sua equipe.").setAutoCancel(true).setContentIntent(open).build());
  p.edit().putLong("cursor"+key(owner),top).apply();
 }
 public boolean onStartJob(JobParameters params){
  Account.init(this);String owner=Account.token();
  new Thread(()->{try{check(this,owner);}catch(Exception ignored){}finally{jobFinished(params,false);}}).start();return true;
 }
 public boolean onStopJob(JobParameters params){return false;}
}