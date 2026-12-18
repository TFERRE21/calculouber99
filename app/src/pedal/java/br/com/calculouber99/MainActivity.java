package br.com.calculouber99;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.graphics.*;
import android.net.Uri;
import android.widget.*;
import android.view.*;
import java.util.*;
import java.io.*;
import java.time.*;
import org.json.*;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.*;
import org.osmdroid.util.*;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
public class MainActivity extends Activity {
 final int dark=0xff072f31,green=0xff087861,lime=0xffaff34c,white=Color.WHITE,gray=0xff516d69;
 String currentPage="",selected="",photoRide="",exportRide="";
 boolean busy,foreground;
 LinearLayout body,nav;
 SharedPreferences prefs;
 Handler timer=new Handler(Looper.getMainLooper());
 MapView map;
 TextView metrics,status;
 ArrayList<Polyline> lines=new ArrayList<>();
 int drawn,kmMark;
 boolean follow; Marker movingPin;
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 String fmt(String f,Object... a){return String.format(new Locale("pt","BR"),f,a);}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 android.graphics.drawable.GradientDrawable bg(int color,int r){
  android.graphics.drawable.GradientDrawable b=new android.graphics.drawable.GradientDrawable();b.setColor(color);b.setCornerRadius(dp(r));return b;
 }
 LinearLayout box(LinearLayout parent,int color,int pad){
  LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);c.setPadding(dp(pad),dp(pad),dp(pad),dp(pad));c.setBackground(bg(color,20));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(10);parent.addView(c,lp);return c;
 }
 TextView text(LinearLayout p,String s,int size,int color){
  TextView t=new TextView(this);t.setText(s);t.setTextColor(color);t.setTextSize(size);t.setPadding(0,dp(4),0,dp(4));
  if(size>=18)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));p.addView(t,-1,-2);return t;
 }
 void info(String s){text(body,s,14,gray);}
 void btn(LinearLayout p,String s,int color,Runnable action){
  TextView t=text(p,s,16,color==lime?dark:white);t.setGravity(Gravity.CENTER);t.setTypeface(Typeface.DEFAULT_BOLD);t.setBackground(bg(color,15));t.setMinHeight(dp(50));t.setPadding(dp(8),dp(8),dp(8),dp(8));t.setOnClickListener(v->action.run());((LinearLayout.LayoutParams)t.getLayoutParams()).topMargin=dp(9);
 }
 void button(String s,Runnable a){btn(body,s,green,a);}
 void page(String title,int tab){
  currentPage=title;timer.removeCallbacks(ticker);if(map!=null){map.onPause();map.onDetach();map=null;}
  LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xfff1f5ed);
  root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
  LinearLayout brand=new LinearLayout(this);brand.setGravity(Gravity.CENTER_VERTICAL);brand.setBackgroundColor(dark);brand.setPadding(dp(14),0,dp(14),0);root.addView(brand,-1,dp(58));
  ImageView icon=new ImageView(this);icon.setImageResource(getApplicationInfo().icon);brand.addView(icon,dp(46),dp(46));
  TextView word=text(brand,"  PEDAL BRASIL",19,white);word.setLetterSpacing(.07f);word.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  TextView more=text(brand,"Ajustes",15,lime);more.setLayoutParams(new LinearLayout.LayoutParams(-2,-1));more.setGravity(Gravity.CENTER);more.setOnClickListener(v->settings());
  ScrollView scroll=new ScrollView(this);body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(15),dp(10),dp(15),dp(28));scroll.addView(body);
  root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));nav=new LinearLayout(this);nav.setBackgroundColor(white);root.addView(nav,-1,dp(58));
  String[] names={"Início","Pedalar","Histórico","Plano"};Runnable[] actions={this::home,this::ride,this::history,this::plan};
  for(int i=0;i<4;i++){int k=i;TextView b=text(nav,names[i],14,k==tab?dark:gray);b.setLayoutParams(new LinearLayout.LayoutParams(0,-1,1));b.setGravity(Gravity.CENTER);if(tab==k){b.setTypeface(Typeface.DEFAULT_BOLD);b.setBackground(bg(lime,16));}b.setOnClickListener(v->actions[k].run());}
  if(!unlocked){nav.setVisibility(View.GONE);more.setVisibility(View.GONE);}
  setContentView(root);root.requestApplyInsets();text(body,title,25,dark);
 }
 public void onCreate(Bundle b){
  super.onCreate(b);prefs=getSharedPreferences("pedalBrasil",0);Account.init(this);
  org.osmdroid.config.IConfigurationProvider conf=org.osmdroid.config.Configuration.getInstance();conf.setUserAgentValue("PedalBrasil/4.0 (https://github.com/TFERRE21/calculouber99)");conf.setOsmdroidBasePath(new File(getCacheDir(),"osm"));conf.setOsmdroidTileCache(new File(getCacheDir(),"osm/tiles"));conf.setExpirationExtendedDuration(604800000L);
  if(b!=null){photoRide=b.getString("photo","");exportRide=b.getString("export","");}
  gate();
 }
 public void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("photo",photoRide);b.putString("export",exportRide);}
 public void onNewIntent(Intent i){super.onNewIntent(i);if(unlocked)ride();}
 protected void onPause(){foreground=false;timer.removeCallbacks(ticker);if(map!=null)map.onPause();super.onPause();}
 protected void onResume(){super.onResume();foreground=true;if(map!=null)map.onResume();if("Meu pedal".equals(currentPage)){timer.removeCallbacks(ticker);timer.post(ticker);}Updates.check(this,false);}
 protected void onDestroy(){timer.removeCallbacksAndMessages(null);if(map!=null)map.onDetach();super.onDestroy();}
 public void onBackPressed(){if(!unlocked){if(!busy)super.onBackPressed();return;}if("Visão geral".equals(currentPage))super.onBackPressed();else home();}
 JSONArray rides(){try{return new JSONArray(prefs.getString("rides","[]"));}catch(Exception e){return new JSONArray();}}
 final ZoneId zone=ZoneId.of("America/Sao_Paulo");
 class Challenge {
  long m,week;int days,weekDays;
  HashMap<LocalDate,Long> totals=new HashMap<>();
  LocalDate today=LocalDate.now(zone),monday=today.minusDays(today.getDayOfWeek().getValue()-1);
  Challenge(){
   JSONArray a=rides();
   for(int i=0;i<a.length();i++){
    JSONObject o=a.optJSONObject(i);LocalDate day=Instant.ofEpochMilli(o.optLong("id")).atZone(zone).toLocalDate();
    if(!day.isAfter(today))totals.merge(day,o.optLong("m"),Long::sum);
   }
   for(Map.Entry<LocalDate,Long> e:totals.entrySet()){
    LocalDate day=e.getKey();long distance=e.getValue();
    if(YearMonth.from(day).equals(YearMonth.from(today))){m+=distance;if(distance>=5000)days++;}
    if(!day.isBefore(monday)){week+=distance;if(distance>=5000)weekDays++;}
   }
  }
  int discount(){return PedalMath.discount(m);}
  String next(){
   int i=discount()/5;if(i==5)return "Diamante • R$ 25 de desconto • mensalidade estimada de R$ 5";
   return PedalMath.LEVEL[i]+"   •   Faltam "+fmt("%.2f km",Math.ceil((PedalMath.KM[i]*1000L-m)/10.)/100.);
  }
 }
 void challengeCard(Challenge q){
  LinearLayout panel=box(body,white,16);
  text(panel,q.week>=100000&&q.weekDays>=3?"✓ Semana conquistada":"Desafio semanal",19,dark);
  text(panel,fmt("%.1f / 100 km    •    %d / 3 dias",q.week/1000.,q.weekDays),16,green);
  LinearLayout row=new LinearLayout(this);panel.addView(row,-1,dp(38));
  for(int i=0;i<7;i++){
   LocalDate day=q.monday.plusDays(i);boolean done=q.totals.getOrDefault(day,0L)>=5000;
   TextView dot=text(row,new String[]{"S","T","Q","Q","S","S","D"}[i],14,done?white:dark);dot.setGravity(Gravity.CENTER);
   dot.setBackground(bg(done?green:day.equals(q.today)?lime:0xffeaf2e9,14));
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);lp.setMargins(dp(2),0,dp(2),0);dot.setLayoutParams(lp);
  }
  text(panel,"Segunda a domingo • 5 km no dia contam como dia ativo. A meta semanal é uma conquista sem desconto extra.",13,gray);
  panel.setOnClickListener(v->plan());
 }
 String date(JSONObject o){return android.text.format.DateFormat.format("dd/MM/yyyy  •  HH:mm",o.optLong("id")).toString();}
 void home(){
  page("Visão geral",0);
  Challenge q=new Challenge();long meters=q.m;LinearLayout hero=box(body,dark,19);
  text(hero,"DISTÂNCIA DO MÊS",12,lime);text(hero,fmt("%.2f km",meters/1000.),37,white);
  text(hero,q.days+" dias ativos   •   R$ "+q.discount()+" de desconto estimado",15,lime);
  text(hero,q.next(),15,white);
  ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setProgressTintList(android.content.res.ColorStateList.valueOf(lime));bar.setProgress(PedalMath.progress(meters,4));hero.addView(bar,-1,dp(20));
  btn(hero,TripService.live?"Acompanhar pedal  →":draft()?"Revisar pedal pausado":"Começar a pedalar  →",lime,this::ride);
  challengeCard(q);text(body,"Meus percursos",20,dark);
  JSONArray a=rides();if(a.length()==0)info("Inicie o GPS ao ar livre. Seu primeiro mapa e as fotos aparecerão aqui.");
  for(int i=a.length()-1;i>=Math.max(0,a.length()-3);i--)card(a.optJSONObject(i));
  button("Planejar destino de bicicleta",this::navigate);
  button("Clube Pedal Brasil  •  R$ 30/mês",this::plan);
 }
 void navigate(){
  EditText e=new EditText(this);e.setHint("Endereço ou ponto de referência");new AlertDialog.Builder(this).setTitle("Rota de bicicleta no Google Maps").setView(e).setPositiveButton("Abrir Maps",(d,w)->{if(e.length()>0)web("https://www.google.com/maps/dir/?api=1&travelmode=bicycling&destination="+Uri.encode(e.getText().toString()));}).setNegativeButton("Cancelar",null).show();
 }
 void web(String u){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(u)));}catch(Exception ex){toast("Nenhum aplicativo disponível");}}
 void card(JSONObject o){
  LinearLayout c=box(body,white,16);text(c,date(o),13,gray);
  text(c,fmt("%.2f km    •    %s",o.optLong("m")/1000.,TripService.clock(o.optLong("ms"))),21,dark);
  text(c,fmt("%.1f km/h    •    %d fotos    →",PedalMath.average(o.optLong("m"),o.optLong("ms")),photos(o.optString("id")).length()),15,green);
  c.setOnClickListener(v->detail(o));
 }
 void history(){page("Histórico",2);JSONArray a=rides();if(a.length()==0)info("Nenhum pedal concluído.");for(int i=a.length()-1;i>=0;i--)card(a.optJSONObject(i));}
 boolean draft(){return TripService.data(this).getBoolean("draft",false);}
 void settings(){
  page("Ajustes",-1);info("Pedal Brasil "+Updates.current(this)+" • versão de avaliação");button("Verificar atualização",()->Updates.check(this,true));
  button(prefs.getBoolean("tiles",true)?"Usar só o traçado offline":"Ativar mapa de ruas",()->{prefs.edit().putBoolean("tiles",!prefs.getBoolean("tiles",true)).apply();settings();});
  text(body,"Privacidade",20,dark);info("O GPS só começa com sua autorização. O percurso fica no aparelho. O mapa de ruas consulta o OpenStreetMap para a região visível. Suas fotos continuam na galeria. Compartilhe apenas o que quiser tornar visível. Exportar GPX revela locais e horários.");
  button("Créditos do OpenStreetMap",()->web("https://www.openstreetmap.org/copyright"));
  info("Conta • "+signedEmail);button("Sair da conta",this::logout);
 }
 void start(){if(!unlocked)return;
  if(checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED){
   requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION,android.Manifest.permission.ACCESS_COARSE_LOCATION},51);return;
  }
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED&&!prefs.getBoolean("notif",false)){
   prefs.edit().putBoolean("notif",true).apply();requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},52);return;
  }
  if(!getSystemService(android.location.LocationManager.class).isProviderEnabled("gps")){startActivity(new Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS));return;}
  try{startForegroundService(new Intent(this,TripService.class));}catch(Exception e){toast("Confira a permissão do GPS");}
 }
 public void onRequestPermissionsResult(int code,String[] p,int[] r){
  super.onRequestPermissionsResult(code,p,r);
  if(!"Meu pedal".equals(currentPage))return;
  if(checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED)start();
  else new AlertDialog.Builder(this).setMessage("Autorize localização precisa durante o uso para medir o pedal.").setPositiveButton("Ajustes",(d,w)->startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())))).setNegativeButton("Voltar",null).show();
 }
 boolean wasLive;
 Runnable ticker=new Runnable(){public void run(){
  if(!foreground||!"Meu pedal".equals(currentPage))return;
  if(wasLive!=TripService.live){ride();return;}
  double km=TripService.km(MainActivity.this);long ms=TripService.elapsed(MainActivity.this);
  double speed=wasLive&&SystemClock.elapsedRealtime()-TripService.lastFix<7000?TripService.speed:0;
  metrics.setText(fmt("%.2f km    •    %.1f km/h",km,speed));status.setText(fmt("%s   •   Média %.1f km/h\n%s",TripService.clock(ms),PedalMath.average(km*1000,ms),wasLive?TripService.state():draft()?"Pausado":"GPS pronto"));
  if(wasLive)plot(TripService.points);timer.postDelayed(this,1200);
 }};
 void ride(){
  page("Meu pedal",1);wasLive=TripService.live;LinearLayout c=box(body,dark,14);
  metrics=text(c,"",23,lime);status=text(c,"",15,white);
  if(wasLive)btn(c,"Pausar",lime,()->stopService(new Intent(this,TripService.class)));
  else{
   btn(c,draft()?"Retomar GPS":"Iniciar GPS",lime,this::start);
   if(draft()){button("Concluir e salvar",this::finishRide);button("Descartar medição",()->confirm("Descartar o trajeto em andamento?",()->{clearDraft();home();}));}
  }
  showMap(wasLive?TripService.points:TripService.load(this,"draft"),wasLive);
  if(wasLive)button("Seguir minha posição",()->{follow=true;if(!TripService.points.isEmpty())map.getController().setCenter(point(TripService.points.get(TripService.points.size()-1)));});
  info("O GPS registra seu trajeto inclusive com a tela bloqueada até você pausar. O mapa online consulta a região visível no OpenStreetMap. Pare em local seguro para usar os controles.");
  button("Navegar de bicicleta",this::navigate);timer.post(ticker);
 }

 GeoPoint point(double[] row){return new GeoPoint(row[0],row[1]);}
 void showMap(ArrayList<double[]> rows,boolean moving){
  movingPin=null;drawn=kmMark=0;lines.clear();follow=moving;
  map=new MapView(this);map.setTileSource(TileSourceFactory.MAPNIK);map.setMultiTouchControls(true);map.setUseDataConnection(prefs.getBoolean("tiles",true)&&!rows.isEmpty());
  map.setOnTouchListener((v,e)->{if(e.getAction()==MotionEvent.ACTION_DOWN){follow=false;v.getParent().requestDisallowInterceptTouchEvent(true);}return false;});
  map.getController().setZoom(16.0);map.getController().setCenter(new GeoPoint(-15.79,-47.88));map.setTilesScaledToDpi(true);
  body.addView(map,-1,dp(320));map.setVisibility(rows.isEmpty()?View.GONE:View.VISIBLE);
  text(body,"© OpenStreetMap contributors   ↗",13,green).setOnClickListener(v->web("https://www.openstreetmap.org/copyright"));
  if(foreground)map.onResume();plot(rows);
  if(!moving&&!rows.isEmpty()){
   mark(point(rows.get(rows.size()-1)),"Chegada","F");MapView captured=map;
   ArrayList<GeoPoint> pts=new ArrayList<>();for(double[] r:rows)pts.add(point(r));
   captured.post(()->{if(map==captured){if(pts.size()>1)captured.zoomToBoundingBox(BoundingBox.fromGeoPoints(pts),false,dp(35),17.0,null);else captured.getController().setCenter(pts.get(0));}});
  }
 }
 void mark(GeoPoint position,String title,String name){
  Marker marker=new Marker(map);marker.setPosition(position);marker.setTitle(title);marker.setAnchor(.5f,.5f);
  Bitmap icon=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888);Canvas cv=new Canvas(icon);Paint p=new Paint(3);p.setColor(dark);cv.drawCircle(48,48,45,p);p.setColor(lime);cv.drawCircle(48,48,39,p);p.setColor(dark);p.setTextSize(name.length()>2?32:42);p.setFakeBoldText(true);p.setTextAlign(Paint.Align.CENTER);cv.drawText(name,48,61,p);
  marker.setIcon(new android.graphics.drawable.BitmapDrawable(getResources(),icon));map.getOverlays().add(marker);
 }
 void plot(ArrayList<double[]> rows){
  if(map==null||rows.size()<=drawn)return;
  if(drawn==0){map.setVisibility(View.VISIBLE);map.setUseDataConnection(prefs.getBoolean("tiles",true));map.getController().setCenter(point(rows.get(0)));mark(point(rows.get(0)),"Início","I");}
  while(drawn<rows.size()){
   double[] row=rows.get(drawn++);GeoPoint pt=point(row);
   if(lines.isEmpty()||row[4]>0){Polyline path=new Polyline();path.getOutlinePaint().setColor(0xff006f64);path.getOutlinePaint().setStrokeWidth(dp(5));lines.add(path);map.getOverlays().add(0,path);}
   lines.get(lines.size()-1).addPoint(pt);
   if((int)(row[2]/1000)>kmMark){kmMark=(int)(row[2]/1000);mark(pt,"Km "+kmMark+" • "+TripService.clock((long)row[3]),""+kmMark);}
  }
  if(TripService.live&&rows==TripService.points){if(movingPin==null){movingPin=new Marker(map);movingPin.setTitle("Você está aqui");map.getOverlays().add(movingPin);}movingPin.setPosition(point(rows.get(rows.size()-1)));}if(follow)map.getController().animateTo(point(rows.get(rows.size()-1)));map.invalidate();
 }
 void confirm(String msg,Runnable run){new AlertDialog.Builder(this).setMessage(msg).setPositiveButton("Confirmar",(d,w)->run.run()).setNegativeButton("Cancelar",null).show();}
 void clearDraft(){TripService.track(this,"draft").delete();TripService.data(this).edit().clear().apply();TripService.points.clear();}
 void finishRide(){
  if(TripService.live||!draft())return;
  long id=System.currentTimeMillis(),ms=TripService.elapsed(this);long meters=(long)(TripService.km(this)*1000);
  if(meters<5||ms<1000){toast("Ainda não há distância suficiente. Retome o GPS ao ar livre.");return;}
  File source=TripService.track(this,"draft"),dest=TripService.track(this,""+id);
  try{
   JSONObject o=new JSONObject().put("id",id).put("ms",ms).put("m",meters).put("peak",TripService.data(this).getFloat("peak",0));
   if(!source.renameTo(dest))throw new IOException();
   if(!prefs.edit().putString("rides",rides().put(o).toString()).commit()){dest.renameTo(source);throw new IOException();}
   clearDraft();detail(o);
  }catch(Exception e){toast("Erro ao salvar o pedal. Confira o armazenamento.");}
 }
 JSONArray photos(String id){try{return new JSONArray(prefs.getString("photo"+id,"[]"));}catch(Exception e){return new JSONArray();}}
 void detail(JSONObject o){
  page("Resumo do pedal",2);String id=o.optString("id");selected=id;
  LinearLayout c=box(body,dark,16);text(c,date(o),14,white);
  String report=fmt("%.2f km  •  %s\nMédia %.1f km/h  •  Máx. %.1f km/h",o.optLong("m")/1000.,TripService.clock(o.optLong("ms")),PedalMath.average(o.optLong("m"),o.optLong("ms")),o.optDouble("peak",0));
  text(c,report,18,lime);ArrayList<double[]> rows=TripService.load(this,id);showMap(rows,false);
  button("Parciais por quilômetro",()->{
   StringBuilder b=new StringBuilder();int km=0;long last=0;
   for(double[] row:rows)if((int)(row[2]/1000)>km){km=(int)(row[2]/1000);long ms=(long)row[3];b.append(fmt("Km %d    %s    %.1f km/h\n",km,TripService.clock(ms-last),PedalMath.average(1000,ms-last)));last=ms;}
   new AlertDialog.Builder(this).setTitle("Parciais aproximadas").setMessage(km==0?"Primeiro km ainda incompleto.":b.toString()).setPositiveButton("Fechar",null).show();
  });
  button("Compartilhar resultado",()->share(report,null));button("Exportar rota GPX",()->{exportRide=id;startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/gpx+xml").putExtra(Intent.EXTRA_TITLE,"Pedal-"+id+".gpx"),91);});
  text(body,"Álbum do pedal",21,dark);info("Fotos privadas vinculadas à galeria. Compartilhar o original pode revelar dados de localização da foto.");
  button("Adicionar foto",()->{photoRide=id;startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION),92);});
  JSONArray list=photos(id);
  for(int i=0;i<list.length();i++){
   int index=i;Uri uri=Uri.parse(list.optString(i));ImageView iv=new ImageView(this);iv.setScaleType(ImageView.ScaleType.CENTER_CROP);body.addView(iv,-1,dp(205));
   new Thread(()->{try{Bitmap b=ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),uri),(decoder,im,src)->decoder.setTargetSampleSize(Math.max(1,Math.max(im.getSize().getWidth(),im.getSize().getHeight())/900)));runOnUiThread(()->iv.setImageBitmap(b));}catch(Exception|OutOfMemoryError ignored){}}).start();
   iv.setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"image/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));}catch(Exception e){toast("Foto indisponível");}});
   button("Compartilhar foto",()->share(report,uri));button("Remover do álbum",()->{list.remove(index);prefs.edit().putString("photo"+id,list.toString()).apply();detail(o);});
  }
  button("Excluir pedal",()->confirm("Apagar percurso e referências das fotos? Os arquivos originais serão preservados.",()->{
   JSONArray a=rides();for(int i=0;i<a.length();i++)if(id.equals(a.optJSONObject(i).optString("id"))){a.remove(i);break;}
   prefs.edit().putString("rides",a.toString()).remove("photo"+id).apply();TripService.track(this,id).delete();history();
  }));
 }
 void share(String report,Uri uri){
  Intent i=new Intent(Intent.ACTION_SEND).setType(uri==null?"text/plain":"image/*").putExtra(Intent.EXTRA_TEXT,"Pedal Brasil\n"+report);
  if(uri!=null)i.putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
  startActivity(Intent.createChooser(i,"Compartilhar pedal"));
 }
 protected void onActivityResult(int req,int result,Intent data){
  super.onActivityResult(req,result,data);if(!unlocked||result!=RESULT_OK||data==null||data.getData()==null)return;
  Uri u=data.getData();
  if(req==92){
   try{
    getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);
    JSONArray a=photos(photoRide);if(a.length()>=12){toast("Até 12 fotos por pedal");return;}
    prefs.edit().putString("photo"+photoRide,a.put(u.toString()).toString()).apply();
    JSONArray list=rides();for(int i=0;i<list.length();i++)if(photoRide.equals(list.optJSONObject(i).optString("id")))detail(list.optJSONObject(i));
   }catch(Exception e){toast("Escolha uma foto salva na galeria.");}
  }else if(req==91){
   String rideId=exportRide;
   new Thread(()->{try(Writer out=new OutputStreamWriter(getContentResolver().openOutputStream(u,"wt"),"UTF-8")){
    out.write("<gpx xmlns=\"http://www.topografix.com/GPX/1/1\" creator=\"Pedal Brasil\" version=\"1.1\"><trk><trkseg>");boolean first=true;
    for(double[] r:TripService.load(this,rideId)){if(!first&&r[4]>0)out.write("</trkseg><trkseg>");first=false;out.write("<trkpt lat=\""+r[0]+"\" lon=\""+r[1]+"\"><time>"+Instant.ofEpochMilli((long)r[5])+"</time></trkpt>");}
    out.write("</trkseg></trk></gpx>");out.flush();runOnUiThread(()->toast("GPX exportado"));
   }catch(Exception e){runOnUiThread(()->toast("Não foi possível exportar"));}}).start();
  }
 }

 interface Job{JSONObject run()throws Exception;}
 void request(Job job,java.util.function.Consumer<JSONObject> done){
  if(busy)return;busy=true;toast("Consultando conta…");
  new Thread(()->{try{JSONObject response=job.run();runOnUiThread(()->{busy=false;if(!isDestroyed()&&!isFinishing())done.accept(response);});}
   catch(Exception e){runOnUiThread(()->{busy=false;if(isDestroyed()||isFinishing())return;if(Account.token().isEmpty()&&("Validando acesso".equals(currentPage)||unlocked)){unlocked=false;login(false);}String msg=e.getMessage();toast(msg==null||msg.length()>140?"Serviço do clube indisponível. Nenhuma cobrança confirmada.":msg);});}}).start();
 }
 EditText input(String hint,int type){EditText t=new EditText(this);t.setHint(hint);t.setSingleLine();t.setInputType(type);t.setTextColor(dark);body.addView(t,-1,dp(54));return t;}
 boolean unlocked;
 String signedEmail="";
 void gate(){
  unlocked=false;
  if(Account.token().isEmpty()){login(true);return;}
  page("Validando acesso",-1);info("Confirmando sua conta. Se estiver sem conexão, tente novamente quando a rede voltar.");
  button("Tentar novamente",this::gate);button("Usar outra conta",this::logout);
  request(Account::refresh,r->{
   if(!r.optBoolean("verified")){verify();return;}
   signedEmail=r.optString("email","").trim().toLowerCase(Locale.ROOT);
   if(signedEmail.isEmpty()){logout();return;}
   SharedPreferences owners=getSharedPreferences("pedal_owners",0);
   String key=UUID.nameUUIDFromBytes(signedEmail.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
   String first=owners.getString("original",null);
   if(first==null&&(getSharedPreferences("pedalBrasil",0).contains("rides")||getSharedPreferences("pedal_track",0).getBoolean("draft",false))){
    new AlertDialog.Builder(this).setTitle("Histórico anterior").setMessage("Os pedais locais deste aparelho são seus? Vincular o histórico a "+signedEmail+"?").setCancelable(false)
     .setPositiveButton("Vincular",(d,w)->{owners.edit().putString("original",key).apply();unlock("");})
     .setNegativeButton("Começar vazio",(d,w)->unlock("_"+key)).show();return;
   }
   unlock(key.equals(first)?"":"_"+key);
  });
 }
 void unlock(String scope){
  TripService.scope=scope;prefs=getSharedPreferences("pedalBrasil"+scope,0);
  unlocked=true;
  if(TripService.live||"trip.open".equals(getIntent().getAction()))ride();else home();Updates.check(this,false);
 }
 void logout(){
  if(busy)return;
  if(TripService.live){toast("Pause o GPS antes de sair da conta.");return;}
  String old=Account.token();Account.clear();signedEmail="";photoRide="";exportRide="";selected="";
  unlocked=false;TripService.scope=null;login(false);
  if(!old.isEmpty())new Thread(()->{try{Account.revoke(old);}catch(Exception ignored){}}).start();
 }
 void recover(){
  page("Recuperar senha",-1);EditText email=input("E-mail da conta",33);
  button("Enviar código",()->{String address=email.getText().toString().trim();request(()->Account.call("/recover",Account.data("email",address)),r->toast("Se houver uma conta, confira o e-mail e a pasta de spam."));});
  info("Cole o código de recuperação do e-mail. Ele vale por 30 minutos.");
  EditText code=input("Código de recuperação",145),pw=input("Nova senha • mínimo de 8 caracteres",129);
  button("Salvar senha",()->{String value=code.getText().toString().trim(),pass=pw.getText().toString();
   request(()->Account.call("/reset",Account.data("code",value,"password",pass)),r->{toast("Senha alterada. Entre com a nova senha.");login(false);});
  });
  button("Voltar ao login",()->login(false));
 }
 void login(boolean create){
  page(create?"Crie sua conta":"Entrar no Pedal Brasil",-1);
  if(create){
   LinearLayout intro=box(body,dark,16);
   text(intro,"Pedale mais. Pague menos.",21,lime);
   text(intro,"A cada 100 km no mês, R$ 5 de desconto. Aos 500 km, a próxima mensalidade pode cair de R$ 30 para R$ 5.",15,white);
   info("Cadastro obrigatório. Confirme seu e-mail para liberar o aplicativo. Criar conta não gera cobrança.");
  }
  EditText name=create?input("Nome",1):null,email=input("E-mail",33),password=input("Senha • mínimo de 8 caracteres",129);
  CheckBox terms=new CheckBox(this);
  if(create){terms.setText("Li e aceito os termos");body.addView(terms);button("Ler termos",()->web(Account.BASE+"/terms"));}
  button(create?"Cadastrar e receber código":"Entrar",()->{
   String em=email.getText().toString().trim(),pw=password.getText().toString(),nm=create?name.getText().toString().trim():"";
   if(create&&nm.isEmpty()){name.setError("Informe seu nome");return;}
   if(!android.util.Patterns.EMAIL_ADDRESS.matcher(em).matches()){email.setError("Confira o e-mail");return;}
   if(pw.isEmpty()||(create&&pw.length()<8)){password.setError("Confira sua senha");return;}
   if(create&&!terms.isChecked()){toast("Leia os termos antes de continuar.");return;}
   request(()->{JSONObject b=Account.data("email",em,"password",pw);if(create)b.put("name",nm).put("terms",true);
    JSONObject r=Account.call(create?"/register":"/login",b);Account.acceptToken(r);return r;},r->{if(create||!r.optBoolean("verified"))verify();else gate();});
  });
  button(create?"Já tenho conta • Entrar":"Criar conta",()->{if(!busy)login(!create);});
  if(!create)button("Esqueci a senha",this::recover);
  button("Verificar atualizações",()->Updates.check(this,true));
 }
 void verify(){
  page("Confirme seu e-mail",-1);info("Digite os quatro números enviados ao seu e-mail. O código vale 10 minutos. Confira também o spam.");
  EditText code=input("Código de 4 dígitos",2);
  button("Confirmar e entrar",()->{String value=code.getText().toString().trim();if(!value.matches("[0-9]{4}")){code.setError("Digite os 4 números");return;}request(()->Account.call("/verify",Account.data("code",value)),r->gate());});
  button("Reenviar código",()->request(()->Account.call("/resend-verification",new JSONObject()),r->toast("Confira seu e-mail")));
  button("Trocar conta",this::logout);
 }
 void plan(){
  page("Clube Pedal Brasil",3);Challenge q=new Challenge();long m=q.m;int off=q.discount();
  LinearLayout c=box(body,dark,18);text(c,"PLANO MENSAL   •   R$ 30,00",14,lime);text(c,fmt("R$ %d,00",30-off),34,white);
  text(c,fmt("Estimativa após R$ %d de desconto",off),15,lime);
  text(c,q.next(),15,white);
  info("R$ 5 de desconto por 100 km completos no mês de Brasília. Ao atingir 500 km, o desconto máximo é de R$ 25. Não há mínimo de dias para o desconto.");
  for(int i=0;i<5;i++){
   LinearLayout level=box(body,white,14);
   text(level,(off>i*5?"✓  ":"")+PedalMath.LEVEL[i]+"    •    R$ "+(25-5*i)+",00",19,dark);
   text(level,PedalMath.KM[i]+" km   •   "+PedalMath.progress(m,i)+"%",15,green);
  }
  info("Para solicitar, abra Consultar assinatura e envie os km para validação antes do fim do mês e pelo menos uma hora antes da renovação. Sem acúmulo. O valor estimado não é garantia de crédito.");
  challengeCard(q);
  info("A avaliação do aplicativo está liberada. O plano só é cobrado depois da confirmação no checkout.");
  if(Account.token().isEmpty()){button("Entrar",()->login(false));button("Criar conta",()->login(true));}else button("Consultar assinatura",this::club);
 }
 void payment(String path){request(()->Account.call(path,new JSONObject()),r->{String s=r.optString("url");if(s.startsWith("https://checkout.stripe.com/")||s.startsWith("https://billing.stripe.com/"))web(s);else toast("Checkout indisponível");});}
 void club(){
  request(()->Account.call("/pedal/status",null),r->{
   if(!r.optBoolean("verified")){verify();return;}
   page("Minha assinatura",3);
   if(!r.optBoolean("enabled")){info("O pagamento ainda não foi liberado. Você pode continuar usando a avaliação.");return;}
   if(r.optBoolean("active")){
    text(body,"Plano ativo",21,green);info("Desconto confirmado neste mês: R$ "+r.optInt("discount")+",00");
    button("Enviar km para validação",()->confirm("Enviar distância, duração e data dos pedais deste mês? Fotos e coordenadas permanecem no aparelho.",()->{
     JSONArray a=rides(),items=new JSONArray();for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(YearMonth.from(Instant.ofEpochMilli(o.optLong("id")).atZone(ZoneId.of("America/Sao_Paulo"))).equals(YearMonth.now(ZoneId.of("America/Sao_Paulo"))))items.put(o);}
     request(()->Account.call("/pedal/reward",new JSONObject().put("rides",items)),res->toast("Desconto confirmado: R$ "+res.optInt("discount")+",00"));
    }));
   }else if(!r.optBoolean("existing"))button("Assinar • R$ 30,00/mês",()->payment("/pedal/checkout"));
   else info("Já há um contrato associado a esta conta. Confira antes de contratar.");
   if(r.optBoolean("customer"))button("Gerenciar assinatura",()->payment("/billing/portal"));
   button("Atualizar situação",this::club);
  });
 }
}