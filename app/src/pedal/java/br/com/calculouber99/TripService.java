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
 static volatile String scope;
 static long started,base,lastFix;
 static double metres,speed,peak,ascent;
 static int altitudeSamples;
 double altitudeAnchor=Double.NaN;
 static final java.util.ArrayList<double[]> points=new java.util.ArrayList<>();
 static java.io.File track(Context c,String name){return new java.io.File(c.getFilesDir(),"pedal_"+scope+name+".csv");}
 static java.util.ArrayList<double[]> load(Context c,String name){
  java.util.ArrayList<double[]> list=new java.util.ArrayList<>();
  try(java.io.BufferedReader in=new java.io.BufferedReader(new java.io.FileReader(track(c,name)))){
   String line;while((line=in.readLine())!=null){String[] a=line.split(",");if(a.length!=6)continue;try{double[] row=new double[6];for(int i=0;i<6;i++)row[i]=Double.parseDouble(a[i]);list.add(row);}catch(Exception ignored){}}
  }catch(Exception ignored){}return list;
 }
 void add(Location loc,boolean gap){
  double[] row={loc.getLatitude(),loc.getLongitude(),metres,elapsed(this),gap?1:0,System.currentTimeMillis()};
  try(java.io.FileWriter out=new java.io.FileWriter(track(this,"draft"),true)){
   out.write(row[0]+","+row[1]+","+row[2]+","+row[3]+","+row[4]+","+row[5]+"\n");points.add(row);
  }catch(Exception e){signal="Falha ao gravar";pause();}
 }
 static String signal="Buscando satélites";
 static final int NOTIFY=7311;
 Location last;
 LocationManager manager;
 Handler h=new Handler(Looper.getMainLooper());
 static android.content.SharedPreferences data(Context c){return c.getSharedPreferences("pedal_track"+scope,0);}
 static long elapsed(Context c){return live?base+SystemClock.elapsedRealtime()-started:data(c).getLong("ms",0);}
 static double km(Context c){return (live?metres:data(c).getFloat("meters",0))/1000;}
 static double elevation(Context c){return live?(altitudeSamples>=2?ascent:-1):(data(c).getInt("altSamples",0)>=2?data(c).getFloat("ascent",0):-1);}
 static String clock(long ms){long t=ms/1000;return String.format(Locale.ROOT,"%02d:%02d:%02d",t/3600,t/60%60,t%60);}
 static boolean walking(Context c){return "walk".equals(data(c).getString("mode","cycle"));}
 static String state(){return lastFix!=0&&SystemClock.elapsedRealtime()-lastFix>15000?"Sem sinal recente":signal;}
 public IBinder onBind(Intent i){return null;}
 Notification status(){
  PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class).setAction("trip.open").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE);
  PendingIntent pause=PendingIntent.getService(this,1,new Intent(this,TripService.class).setAction("pause"),PendingIntent.FLAG_IMMUTABLE);
  return new Notification.Builder(this,"pedal_track").setSmallIcon(android.R.drawable.ic_menu_mylocation)
    .setContentTitle(String.format(new Locale("pt","BR"),(walking(this)?"Caminhada":"Ciclismo")+"   •   %.2f km",km(this))).setContentText(state())
    .setWhen(System.currentTimeMillis()-elapsed(this)).setUsesChronometer(true).setOngoing(true).setOnlyAlertOnce(true)
    .setContentIntent(open).addAction(new Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this,android.R.drawable.ic_media_pause),"Pausar GPS",pause).build()).build();
 }
 void persist(){data(this).edit().putBoolean("draft",true).putLong("ms",elapsed(this)).putFloat("peak",(float)peak).putFloat("meters",(float)metres).putFloat("ascent",(float)ascent).putInt("altSamples",altitudeSamples).apply();}
 Runnable pulse=new Runnable(){public void run(){
  if(!live)return;
  if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED){pause();return;}
  persist();if(Build.VERSION.SDK_INT<33||checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED)getSystemService(NotificationManager.class).notify(NOTIFY,status());h.postDelayed(this,5000);
 }};
 // Lint 8.7 fails to resolve this service across flavors. CI checks both packaged manifests.
 @android.annotation.SuppressLint("ForegroundServiceType")
 public int onStartCommand(Intent i,int flags,int n){
  if(scope==null||i==null||"pause".equals(i.getAction())){pause();return START_NOT_STICKY;}
  if(live)return START_NOT_STICKY;
  manager=getSystemService(LocationManager.class);
  try{
   if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED||!manager.isProviderEnabled(LocationManager.GPS_PROVIDER))throw new SecurityException();
   NotificationManager nm=getSystemService(NotificationManager.class);
   nm.createNotificationChannel(new NotificationChannel("pedal_track","Percurso em andamento",NotificationManager.IMPORTANCE_LOW));
   points.clear();points.addAll(load(this,"draft"));peak=data(this).getFloat("peak",0);speed=0;base=data(this).getLong("ms",0);metres=data(this).getFloat("meters",0);if(!points.isEmpty()){double[] tail=points.get(points.size()-1);metres=tail[2];base=Math.max(base,(long)tail[3]);}ascent=data(this).getFloat("ascent",0);altitudeSamples=data(this).getInt("altSamples",0);altitudeAnchor=Double.NaN;last=null;lastFix=0;signal="Buscando satélites";started=SystemClock.elapsedRealtime();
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
  if(manager!=null)try{manager.removeUpdates(this);}catch(SecurityException ignored){}stopForeground(STOP_FOREGROUND_REMOVE);
 }
 void pause(){finishTracking();stopSelf();}
 public void onDestroy(){finishTracking();super.onDestroy();}
 public void onTaskRemoved(Intent i){pause();}
 public void onProviderDisabled(String p){last=null;lastFix=0;signal="GPS desligado";pause();}
 public void onProviderEnabled(String p){}
 public void onStatusChanged(String p,int s,Bundle b){}
 void updateElevation(Location l){if(!l.hasAltitude()||!l.hasVerticalAccuracy()||l.getVerticalAccuracyMeters()>12)return;double altitude=l.getAltitude();if(!Double.isFinite(altitude))return;altitudeSamples++;if(Double.isNaN(altitudeAnchor)){altitudeAnchor=altitude;return;}double delta=altitude-altitudeAnchor;if(Math.abs(delta)>=Math.max(5,l.getVerticalAccuracyMeters())){if(delta>0)ascent+=delta;altitudeAnchor=altitude;}}
 public void onLocationChanged(Location l){
  if(!live||l.isFromMockProvider()||!l.hasAccuracy()||l.getAccuracy()>30||SystemClock.elapsedRealtimeNanos()-l.getElapsedRealtimeNanos()>10000000000L)return;
  lastFix=SystemClock.elapsedRealtime();signal="Precisão ±"+Math.round(l.getAccuracy())+" m";
  boolean walk=walking(this);speed=l.hasSpeed()?Math.min(walk?15:80,l.getSpeed()*3.6):0;if(last==null){last=l;altitudeAnchor=Double.NaN;updateElevation(l);add(l,true);return;}
  double dt=(l.getElapsedRealtimeNanos()-last.getElapsedRealtimeNanos())/1e9;
  if(dt<=0)return;
  if(dt>35){last=l;altitudeAnchor=Double.NaN;updateElevation(l);add(l,true);return;}
  float d=last.distanceTo(l);
  if(walk?PedalMath.acceptWalk(d,dt,l.getAccuracy(),l.hasSpeed()?l.getSpeed():-1):PedalMath.accept(d,dt,l.getAccuracy(),l.hasSpeed()?l.getSpeed():-1)){int before=(int)(metres/1000);metres+=d;last=l;updateElevation(l);if(!l.hasSpeed())speed=d/dt*3.6;peak=Math.max(peak,speed);add(l,false);if(live&&before<(int)(metres/1000)){persist();android.widget.Toast.makeText(this,"Km "+(before+1)+" concluído",android.widget.Toast.LENGTH_SHORT).show();}}
 }
}