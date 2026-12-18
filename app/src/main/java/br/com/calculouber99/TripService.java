package br.com.calculouber99;
import android.app.*;
import android.content.*;
import android.os.*;
import android.location.*;
import android.Manifest;
import android.content.pm.PackageManager;
import java.util.Locale;

public final class TripService extends Service implements LocationListener {
 static volatile boolean live;
 static long started,base,lastFix;
 static double metres;
 static String signal="Buscando satélites";
 static final int NOTIFY=7311;
 Location last;
 LocationManager manager;
 Handler h=new Handler(Looper.getMainLooper());
 static android.content.SharedPreferences data(Context c){return c.getSharedPreferences("trip_v1",0);}
 static long elapsed(Context c){return live?base+SystemClock.elapsedRealtime()-started:data(c).getLong("ms",0);}
 static double km(Context c){return (live?metres:data(c).getFloat("meters",0))/1000;}
 static String clock(long ms){long t=ms/1000;return String.format(Locale.ROOT,"%02d:%02d:%02d",t/3600,t/60%60,t%60);}
 static String state(){return lastFix!=0&&SystemClock.elapsedRealtime()-lastFix>15000?"Sem sinal recente":signal;}
 public IBinder onBind(Intent i){return null;}
 Notification status(){
  PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class).setAction("trip.open").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE);
  PendingIntent pause=PendingIntent.getService(this,1,new Intent(this,TripService.class).setAction("pause"),PendingIntent.FLAG_IMMUTABLE);
  return new Notification.Builder(this,"trip_v1").setSmallIcon(android.R.drawable.ic_menu_mylocation)
    .setContentTitle(String.format(new Locale("pt","BR"),"RotaBR   •   %.2f km",km(this))).setContentText(state())
    .setWhen(System.currentTimeMillis()-elapsed(this)).setUsesChronometer(true).setOngoing(true).setOnlyAlertOnce(true)
    .setContentIntent(open).addAction(new Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this,android.R.drawable.ic_media_pause),"Pausar GPS",pause).build()).build();
 }
 void persist(){data(this).edit().putBoolean("draft",true).putLong("ms",elapsed(this)).putFloat("meters",(float)metres).apply();}
 Runnable pulse=new Runnable(){public void run(){
  if(!live)return;
  if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED){pause();return;}
  persist();getSystemService(NotificationManager.class).notify(NOTIFY,status());h.postDelayed(this,5000);
 }};
 // Lint 8.7 fails to resolve this service across flavors. CI checks both packaged manifests.
 @android.annotation.SuppressLint("ForegroundServiceType")
 public int onStartCommand(Intent i,int flags,int n){
  if(i==null||"pause".equals(i.getAction())){pause();return START_NOT_STICKY;}
  if(live)return START_NOT_STICKY;
  manager=getSystemService(LocationManager.class);
  try{
   if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED||!manager.isProviderEnabled(LocationManager.GPS_PROVIDER))throw new SecurityException();
   NotificationManager nm=getSystemService(NotificationManager.class);
   nm.createNotificationChannel(new NotificationChannel("trip_v1","Percurso em andamento",NotificationManager.IMPORTANCE_LOW));
   base=data(this).getLong("ms",0);metres=data(this).getFloat("meters",0);last=null;lastFix=0;signal="Buscando satélites";started=SystemClock.elapsedRealtime();
   if(Build.VERSION.SDK_INT>=29)startForeground(NOTIFY,status(),android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
   else startLegacy();live=true;
   manager.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000,0,this);
   pulse.run();
  }catch(RuntimeException e){pause();android.widget.Toast.makeText(this,"Confira o GPS e a permissão de localização precisa.",android.widget.Toast.LENGTH_LONG).show();}
  return START_NOT_STICKY;
 }
 // Android 9 has no service-type argument. The merged manifest is verified in CI.
 @android.annotation.SuppressLint("ForegroundServiceType")
 private void startLegacy(){startForeground(NOTIFY,status());}
 void finishTracking(){
  if(live)persist();live=false;last=null;h.removeCallbacks(pulse);
  if(manager!=null)manager.removeUpdates(this);stopForeground(STOP_FOREGROUND_REMOVE);
 }
 void pause(){finishTracking();stopSelf();}
 public void onDestroy(){finishTracking();super.onDestroy();}
 public void onTaskRemoved(Intent i){pause();}
 public void onProviderDisabled(String p){last=null;lastFix=0;signal="GPS desligado";pause();}
 public void onProviderEnabled(String p){}
 public void onStatusChanged(String p,int s,Bundle b){}
 public void onLocationChanged(Location l){
  if(!live||!l.hasAccuracy()||l.getAccuracy()>30||SystemClock.elapsedRealtimeNanos()-l.getElapsedRealtimeNanos()>10000000000L)return;
  lastFix=SystemClock.elapsedRealtime();signal="Precisão ±"+Math.round(l.getAccuracy())+" m";
  if(last==null){last=l;return;}
  double dt=(l.getElapsedRealtimeNanos()-last.getElapsedRealtimeNanos())/1e9;
  if(dt<=0)return;
  if(dt>30){last=l;return;}
  float d=last.distanceTo(l);
  if(TripMath.accept(d,dt,l.getAccuracy(),l.hasSpeed()?l.getSpeed():-1)){metres+=d;last=l;}
 }
}