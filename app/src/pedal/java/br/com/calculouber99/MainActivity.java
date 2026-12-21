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
 final int dark=0xff0f2628,green=0xff086f61,lime=0xffc2f86e,white=Color.WHITE,gray=0xff536668;
 final int surface=0xffeef3f2;
 String currentPage="",selected="",photoRide="",exportRide="";
 boolean busy,foreground,billingReturn;
 String activityMode="cycle";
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
  LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);c.setPadding(dp(pad),dp(pad),dp(pad),dp(pad));android.graphics.drawable.GradientDrawable cardBg=bg(color,22);if(color==white)cardBg.setStroke(dp(1),0xffdce6e2);c.setBackground(cardBg);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(12);parent.addView(c,lp);return c;
 }
 TextView text(LinearLayout p,String s,int size,int color){
  TextView t=new TextView(this);t.setText(s);t.setTextColor(color);t.setTextSize(size);t.setPadding(0,dp(4),0,dp(4));
  if(size>=24)t.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD));else if(size>=18)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));p.addView(t,-1,-2);return t;
 }
 void info(String s){text(body,s,14,gray);}
 void btn(LinearLayout p,String s,int color,Runnable action){
  TextView t=text(p,s,16,color==lime?dark:white);t.setGravity(Gravity.CENTER);t.setTypeface(Typeface.DEFAULT_BOLD);android.graphics.drawable.GradientDrawable buttonBg=bg(color,14);t.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x22000000),buttonBg,null));t.setMinHeight(dp(50));t.setPadding(dp(8),dp(8),dp(8),dp(8));t.setOnClickListener(v->action.run());t.setFocusable(true);((LinearLayout.LayoutParams)t.getLayoutParams()).topMargin=dp(9);
 }
 void button(String s,Runnable a){btn(body,s,green,a);}
 void page(String title,int tab){
  currentPage=title;timer.removeCallbacks(ticker);if(map!=null){map.onPause();map.onDetach();map=null;}
  LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(surface);
  root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
  LinearLayout brand=new LinearLayout(this);brand.setGravity(Gravity.CENTER_VERTICAL);brand.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,new int[]{0xff102521,0xff17483d}));brand.setPadding(dp(14),0,dp(14),0);root.addView(brand,-1,dp(62));
  ImageView icon=new ImageView(this);icon.setImageResource(getApplicationInfo().icon);brand.addView(icon,dp(46),dp(46));
  TextView word=text(brand,"  PEDAL BRASIL",19,white);word.setLetterSpacing(.07f);word.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  TextView more=text(brand,"⚙ Ajustes",14,lime);more.setLayoutParams(new LinearLayout.LayoutParams(-2,-1));more.setGravity(Gravity.CENTER);more.setOnClickListener(v->settings());
  ScrollView scroll=new ScrollView(this);body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(16),dp(12),dp(16),dp(32));scroll.addView(body);
  root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));nav=new LinearLayout(this);nav.setBackgroundColor(dark);nav.setPadding(dp(6),dp(5),dp(6),dp(5));root.addView(nav,-1,dp(66));
  String[] names={"◉\nPerfil","▶\nAtividade","▤\nHistórico","★\nRanking","●\nGrupos"};Runnable[] actions={this::home,this::activityMenu,this::history,this::rankStart,this::groups};
  for(int i=0;i<5;i++){int k=i;TextView b=text(nav,names[i],12,k==tab?dark:0xffd5e4e0);b.setLayoutParams(new LinearLayout.LayoutParams(0,-1,1));b.setGravity(Gravity.CENTER);if(tab==k){b.setTypeface(Typeface.DEFAULT_BOLD);b.setTextColor(dark);b.setBackground(bg(lime,18));}b.setContentDescription(names[i].replace('\n',' '));b.setOnClickListener(v->actions[k].run());}
  if(!unlocked){nav.setVisibility(View.GONE);more.setVisibility(View.GONE);}
  getWindow().setStatusBarColor(dark);getWindow().setNavigationBarColor(white);getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);setContentView(root);root.requestApplyInsets();TextView heading=text(body,title,28,dark);heading.setPadding(dp(2),dp(7),dp(2),dp(6));
 }
 public void onCreate(Bundle b){
  super.onCreate(b);prefs=getSharedPreferences("pedalBrasil",0);Account.init(this);
  org.osmdroid.config.IConfigurationProvider conf=org.osmdroid.config.Configuration.getInstance();conf.setUserAgentValue("PedalBrasil/4.0 (https://github.com/TFERRE21/calculouber99)");conf.setOsmdroidBasePath(new File(getCacheDir(),"osm"));conf.setOsmdroidTileCache(new File(getCacheDir(),"osm/tiles"));conf.setExpirationExtendedDuration(604800000L);
  if(b!=null){photoRide=b.getString("photo","");exportRide=b.getString("export","");activityMode=b.getString("activityMode","cycle");}
  gate();
 }
 public void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("photo",photoRide);b.putString("export",exportRide);b.putString("activityMode",activityMode);}
 public void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);if(unlocked){if("teams.open".equals(i.getAction()))groups();else ride();}}
 protected void onPause(){foreground=false;timer.removeCallbacks(heartbeat);if(unlocked&&prefs.getBoolean("community",false))silent(obj("presence","online",false));timer.removeCallbacks(ticker);if(map!=null)map.onPause();super.onPause();}
 protected void onResume(){super.onResume();foreground=true;pulse();if(billingReturn&&"Minha assinatura".equals(currentPage)){billingReturn=false;timer.post(()->{if(foreground&&!busy&&"Minha assinatura".equals(currentPage))club();});}if(map!=null)map.onResume();if(isTrackingPage()){timer.removeCallbacks(ticker);timer.post(ticker);}Updates.check(this,false);}
 protected void onDestroy(){timer.removeCallbacksAndMessages(null);if(map!=null)map.onDetach();queue.shutdown();super.onDestroy();}
 public void onBackPressed(){if(!unlocked){if(!busy)super.onBackPressed();return;}if("Meu perfil".equals(currentPage))super.onBackPressed();else home();}
 JSONArray records(String mode){try{return new JSONArray(prefs.getString("walk".equals(mode)?"walks":"rides","[]"));}catch(Exception e){return new JSONArray();}}
 JSONArray rides(){return records("cycle");}
 String modeOf(JSONObject o){return "walk".equals(o.optString("mode"))?"walk":"cycle";}
 JSONArray allActivities(){JSONArray a=rides(),w=records("walk");for(int i=0;i<w.length();i++)a.put(w.optJSONObject(i));return a;}
 boolean isTrackingPage(){return "Meu pedal".equals(currentPage)||"Minha caminhada".equals(currentPage);}
 boolean walking(){return "walk".equals(activityMode);}
 String label(String mode){return "walk".equals(mode)?"Caminhada":"Ciclismo";}
 void activityMenu(){
  page("Escolher atividade",1);
  if(draft()||TripService.live){button("Retomar "+label(TripService.data(this).getString("mode","cycle")),this::ride);info("Conclua ou descarte a atividade atual antes de iniciar outra.");}
  else{button("🚲 Iniciar ciclismo",()->selectMode("cycle"));button("🚶 Iniciar caminhada",()->selectMode("walk"));}
  button("Configurar estimativas esportivas",this::fitnessSettings);
 }
 void selectMode(String mode){
  if((draft()||TripService.live)&&!mode.equals(TripService.data(this).getString("mode","cycle"))){toast("Finalize a atividade atual primeiro.");ride();return;}
  activityMode=mode;ride();
 }
 void fitnessSettings(){
  page("Estimativas esportivas",-1);
  info("Peso e tamanho do passo são opcionais, ficam neste aparelho e não são publicados no ranking. Calorias e passos são estimativas, não medições clínicas.");
  EditText weight=field("Peso em kg",prefs.getString("fitnessWeight",""));
  weight.setInputType(8194);
  EditText stride=field("Comprimento do passo em cm",prefs.getString("fitnessStride",""));
  stride.setInputType(8194);
  EditText goal=field("Meta pessoal semanal de caminhada (km)",prefs.getString("walkGoal",""));goal.setInputType(8194);
  button("Salvar",()->{try{
   String w=val(weight),s=val(stride),g=val(goal);
   if(!w.isEmpty()&&!PedalMath.validWeight(Double.parseDouble(w.replace(',','.'))))throw new IllegalArgumentException();
   if(!s.isEmpty()&&!PedalMath.validStride(Double.parseDouble(s.replace(',','.'))))throw new IllegalArgumentException();
   if(!g.isEmpty()){double km=Double.parseDouble(g.replace(',','.'));if(!Double.isFinite(km)||km<=0||km>10000)throw new IllegalArgumentException();}
   prefs.edit().putString("fitnessWeight",w).putString("fitnessStride",s).putString("walkGoal",g).apply();home();
  }catch(Exception e){toast("Confira os valores ou deixe os campos vazios.");}});
 }
 double personalValue(String key){try{return Double.parseDouble(prefs.getString(key,"").replace(',','.'));}catch(Exception e){return 0;}}
 String estimates(String mode,long meters,long ms){
  double kcal=PedalMath.calories(mode,meters,ms,personalValue("fitnessWeight"));
  long steps="walk".equals(mode)?PedalMath.steps(meters,personalValue("fitnessStride")):-1;
  return (kcal<0?"Calorias: informe peso":fmt("≈ %.0f kcal",kcal))+("walk".equals(mode)?(steps<0?"  •  Passos: informe tamanho do passo":"  •  ≈ "+steps+" passos"):"");
 }
 String savedEstimates(JSONObject o){
  String mode=modeOf(o);double kcal=o.optDouble("kcal",-1);long steps=o.optLong("steps",-1);
  return (kcal<0?"Calorias não estimadas":fmt("≈ %.0f kcal",kcal))+("walk".equals(mode)?(steps<0?"  •  Passos não estimados":"  •  ≈ "+steps+" passos"):"");
 }
 String pace(long meters,long ms){return meters<=0?"—":fmt("%d:%02d min/km",(ms/meters)/60,(ms/meters)%60);}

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
 void rankStart(){page("Rankings",3);LinearLayout c=box(body,dark,16);text(c,"Competição por distância",22,white);text(c,"Classificações mensais independentes",14,0xffc4ded6);btn(c,"🚲 Ranking de ciclismo",lime,()->ranking(false,4,"cycle"));btn(c,"🚶 Ranking de caminhada",lime,()->ranking(false,4,"walk"));}
 void openProfile(){ask(obj("summary"),this::profileForm);}
 void shortcut(LinearLayout row,String label,Runnable action){
  TextView t=text(row,label,16,dark);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(52),1);lp.setMargins(dp(3),dp(9),dp(3),0);t.setLayoutParams(lp);t.setGravity(Gravity.CENTER);t.setTypeface(Typeface.DEFAULT_BOLD);t.setBackground(bg(lime,15));t.setOnClickListener(v->action.run());
 }
 ImageView profilePic(LinearLayout row,String label,int weight){
  ImageView pic=new ImageView(this);pic.setContentDescription(label);pic.setImageResource(weight==1?android.R.drawable.ic_menu_myplaces:android.R.drawable.ic_menu_camera);pic.setColorFilter(0xffb5f45a);pic.setBackground(bg(0xff24473f,20));pic.setClipToOutline(true);pic.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(104),weight);lp.setMargins(dp(3),0,dp(3),0);row.addView(pic,lp);pic.setOnClickListener(v->choosePortrait(weight==1?"face":"bike"));return pic;
 }
 Bitmap smallPhoto(String raw){
  if(raw.isEmpty())return null;
  byte[] data=android.util.Base64.decode(raw,0);BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(data,0,data.length,o);
  return o.outWidth>512||o.outHeight>512?null:BitmapFactory.decodeByteArray(data,0,data.length);
 }
 void home(){
  page("Meu perfil",0);
  LinearLayout actionHero=box(body,dark,17);android.graphics.drawable.GradientDrawable heroBg=new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{0xff0f2628,0xff146455});heroBg.setCornerRadius(dp(22));actionHero.setBackground(heroBg);
  text(actionHero,"Seu próximo movimento",24,white);text(actionHero,"GPS • atividades e desempenho",14,0xffc4ded6);
  LinearLayout startModes=new LinearLayout(this);actionHero.addView(startModes,-1,-2);shortcut(startModes,"🚲 Ciclismo",()->selectMode("cycle"));shortcut(startModes,"🚶 Caminhada",()->selectMode("walk"));
  LinearLayout dest=body,profile=box(body,dark,14),photos=new LinearLayout(this);profile.addView(photos,-1,-2);
  ImageView face=profilePic(photos,"Adicionar ou trocar foto do ciclista",1),bike=profilePic(photos,"Adicionar ou trocar foto da bicicleta",2);
  android.graphics.drawable.GradientDrawable profileBg=new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{0xff102521,0xff14584a});profileBg.setCornerRadius(dp(22));profile.setBackground(profileBg);
  TextView nick=text(profile,Account.profile.optString("name","Ciclista"),23,white);
  TextView city=text(profile,"Editar meu perfil  ›",14,lime);city.setOnClickListener(v->openProfile());nick.setOnClickListener(v->openProfile());
  TextView group=text(profile,"Meu grupo  ›",16,white);group.setOnClickListener(v->groups());
  btn(profile,"Editar fotos e privacidade",green,()->portraits(0));
  LinearLayout quick=new LinearLayout(this);profile.addView(quick,-1,-2);shortcut(quick,"Foto do perfil",()->choosePortrait("face"));shortcut(quick,"Foto da bike",()->choosePortrait("bike"));
  LinearLayout links=new LinearLayout(this);body.addView(links,-1,-2);shortcut(links,"Ranking",this::rankStart);shortcut(links,"Grupos",this::groups);
  String owner=Account.token();
  new Thread(()->{try{
   JSONObject r=Account.call(SOCIAL,obj("dashboard"),owner);
   Bitmap f=smallPhoto(r.optString("face")),b=smallPhoto(r.optString("bike"));
   runOnUiThread(()->{
    if(isDestroyed()||body!=dest||!unlocked||!owner.equals(Account.token()))return;
    if(f!=null){face.clearColorFilter();face.setScaleType(ImageView.ScaleType.CENTER_CROP);face.setImageBitmap(f);}
    if(b!=null){bike.clearColorFilter();bike.setScaleType(ImageView.ScaleType.CENTER_CROP);bike.setImageBitmap(b);}
    if(r.optBoolean("setup")){city.setText("Completar perfil  ›");group.setText("Conhecer grupos  ›");return;}
    nick.setText(r.optString("nick"));city.setText(r.optString("city")+" • "+r.optString("state")+"    Editar  ›");
    group.setText(r.optString("title").isEmpty()?"Sem grupo • entrar por convite  ›":"Grupo • "+r.optString("title")+"  ›");
   });
  }catch(Exception e){runOnUiThread(()->{if(body==dest)group.setText("Grupo indisponível • tentar novamente  ›");});}}).start();
  
  JSONArray saved=rides();long total=0,best=0,elapsed=0;double high=0;
  for(int i=0;i<saved.length();i++){JSONObject item=saved.optJSONObject(i);if(item==null)continue;long dist=item.optLong("m");total+=dist;best=Math.max(best,dist);elapsed+=item.optLong("ms");high=Math.max(high,item.optDouble("peak",0));}
  LinearLayout stats=box(body,white,15);text(stats,"CICLISMO • DISTÂNCIA TOTAL",12,gray);text(stats,fmt("%.2f km",total/1000.),30,dark);
  text(stats,saved.length()+" pedais   •   "+TripService.clock(elapsed),15,green);
  text(stats,"Recordes pessoais",18,dark);
  text(stats,saved.length()==0?"Salve seu primeiro pedal para registrar seus recordes.":fmt("Maior percurso   %.2f km\nVelocidade máxima   %.1f km/h",best/1000.,high),16,dark);
  
  JSONArray walks=records("walk");long wm=0,wt=0,wb=0,monthly=0,weekly=0;double kcal=0;long steps=0;int measured=0,stepMeasured=0;
  for(int i=0;i<walks.length();i++){JSONObject o=walks.optJSONObject(i);if(o==null)continue;long m=o.optLong("m");wm+=m;wt+=o.optLong("ms");wb=Math.max(wb,m);if(YearMonth.from(Instant.ofEpochMilli(o.optLong("id")).atZone(zone)).equals(YearMonth.now(zone)))monthly+=m;LocalDate day=Instant.ofEpochMilli(o.optLong("id")).atZone(zone).toLocalDate();LocalDate today=LocalDate.now(zone);if(!day.isBefore(today.minusDays(today.getDayOfWeek().getValue()-1))&&!day.isAfter(today))weekly+=m;if(o.optDouble("kcal",-1)>=0){kcal+=o.optDouble("kcal");measured++;}if(o.optLong("steps",-1)>=0){steps+=o.optLong("steps");stepMeasured++;}}
  LinearLayout walkStats=box(body,white,15);text(walkStats,"CAMINHADA • DISTÂNCIA TOTAL",12,gray);text(walkStats,fmt("%.2f km",wm/1000.),30,dark);text(walkStats,walks.length()+" caminhadas • "+TripService.clock(wt),15,green);text(walkStats,fmt("Semana %.2f km • Mês %.2f km\nRecorde %.2f km",weekly/1000.,monthly/1000.,wb/1000.),15,dark);if(measured>0)text(walkStats,fmt("≈ %.0f kcal em %d atividades",kcal,measured),14,gray);if(stepMeasured>0)text(walkStats,"≈ "+steps+" passos em "+stepMeasured+" atividades",14,gray);double goalKm=personalValue("walkGoal");if(goalKm>0){text(walkStats,fmt("Meta semanal %.1f / %.1f km",weekly/1000.,goalKm),14,dark);ProgressBar progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setProgress((int)Math.min(100,weekly/10.0/goalKm));walkStats.addView(progress,-1,dp(12));}btn(walkStats,"Configurar meta e estimativas",green,this::fitnessSettings);btn(walkStats,"Histórico de caminhada",green,()->history("walk"));btn(walkStats,"Ranking de caminhada",green,()->ranking(false,4,"walk"));
  adSlot("home");
  Challenge q=new Challenge();long meters=q.m;LinearLayout hero=box(body,dark,19);
  text(hero,"DISTÂNCIA DO MÊS",12,lime);text(hero,fmt("%.2f km",meters/1000.),37,white);
  text(hero,q.days+" dias ativos   •   R$ "+q.discount()+" de desconto estimado",15,lime);
  text(hero,q.next(),15,white);
  ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setProgressTintList(android.content.res.ColorStateList.valueOf(lime));bar.setProgress(PedalMath.progress(meters,4));hero.addView(bar,-1,dp(20));
  btn(hero,TripService.live?"Acompanhar pedal  →":draft()?"Revisar pedal pausado":"Começar a pedalar  →",lime,()->selectMode("cycle"));
  challengeCard(q);text(body,"Meus percursos",20,dark);
  JSONArray a=rides();if(a.length()==0)info("Inicie o GPS ao ar livre. Seu primeiro mapa e as fotos aparecerão aqui.");
  for(int i=a.length()-1;i>=Math.max(0,a.length()-3);i--)card(a.optJSONObject(i));
  button("Planejar destino de bicicleta",this::navigate);
  LinearLayout planLink=box(body,white,14);text(planLink,"Clube Pedal Brasil",21,dark);text(planLink,"R$ 30/mês • benefícios e descontos por km",14,gray);btn(planLink,"Consultar assinatura",green,this::plan);
 }
 void navigate(){
  EditText e=new EditText(this);e.setHint("Endereço ou ponto de referência");new AlertDialog.Builder(this).setTitle("Rota de bicicleta no Google Maps").setView(e).setPositiveButton("Abrir Maps",(d,w)->{if(e.length()>0)web("https://www.google.com/maps/dir/?api=1&travelmode=bicycling&destination="+Uri.encode(e.getText().toString()));}).setNegativeButton("Cancelar",null).show();
 }
 void web(String u){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(u)));}catch(Exception ex){toast("Nenhum aplicativo disponível");}}
 void card(JSONObject o){
  LinearLayout c=box(body,white,16);text(c,date(o),13,gray);
  text(c,fmt("%.2f km    •    %s",o.optLong("m")/1000.,TripService.clock(o.optLong("ms"))),21,dark);
  text(c,fmt("%.1f km/h    •    %d fotos    →",PedalMath.average(o.optLong("m"),o.optLong("ms")),photos(o.optString("id")).length()),15,green);if("walk".equals(modeOf(o)))text(c,pace(o.optLong("m"),o.optLong("ms"))+" • "+savedEstimates(o),13,gray);
  c.setOnClickListener(v->detail(o));
 }
 void history(){history("cycle");}
 void history(String mode){page("Histórico • "+label(mode),2);LinearLayout tabs=new LinearLayout(this);body.addView(tabs,-1,-2);shortcut(tabs,"Ciclismo",()->history("cycle"));shortcut(tabs,"Caminhada",()->history("walk"));JSONArray a=records(mode);if(a.length()==0)info("Nenhuma atividade concluída nesta modalidade.");for(int i=a.length()-1;i>=0;i--)card(a.optJSONObject(i));adSlot("history");}
 boolean draft(){return TripService.data(this).getBoolean("draft",false);}
 void settings(){
  page("Ajustes",-1);info("Pedal Brasil "+Updates.current(this)+" • versão de avaliação");button("Verificar atualização",()->Updates.check(this,true));button("Peso e comprimento do passo",this::fitnessSettings);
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
  try{if(!draft())TripService.data(this).edit().putString("mode",activityMode).commit();startForegroundService(new Intent(this,TripService.class));}catch(Exception e){toast("Confira a permissão do GPS");}
 }
 public void onRequestPermissionsResult(int code,String[] p,int[] r){
  super.onRequestPermissionsResult(code,p,r);if(code==81){alertsSet(r.length>0&&r[0]==PackageManager.PERMISSION_GRANTED);if(unlocked)groups();return;}
  if(!isTrackingPage())return;
  if(checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED)start();
  else new AlertDialog.Builder(this).setMessage("Autorize localização precisa durante o uso para medir a atividade.").setPositiveButton("Ajustes",(d,w)->startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())))).setNegativeButton("Voltar",null).show();
 }
 boolean wasLive;
 Runnable ticker=new Runnable(){public void run(){
  if(!foreground||!isTrackingPage())return;
  if(wasLive!=TripService.live){ride();return;}
  double km=TripService.km(MainActivity.this);long ms=TripService.elapsed(MainActivity.this);
  double speed=wasLive&&SystemClock.elapsedRealtime()-TripService.lastFix<7000?TripService.speed:0;
  metrics.setText(fmt("%.2f km    •    %.1f km/h",km,speed));status.setText(fmt("%s   •   Média %.1f km/h\n%s",TripService.clock(ms),PedalMath.average(km*1000,ms),wasLive?TripService.state():draft()?"Pausado":"GPS pronto")+"\n"+(walking()?pace((long)(km*1000),ms)+"\n":"")+estimates(activityMode,(long)(km*1000),ms)+(TripService.elevation(MainActivity.this)<0?"":"\nSubida GPS ≈ "+Math.round(TripService.elevation(MainActivity.this))+" m"));
  if(wasLive)plot(TripService.points);timer.postDelayed(this,1200);
 }};
 void ride(){
  if(draft()||TripService.live)activityMode=TripService.data(this).getString("mode","cycle");page(walking()?"Minha caminhada":"Meu pedal",1);wasLive=TripService.live;LinearLayout c=box(body,dark,14);
  metrics=text(c,"",23,lime);status=text(c,"",15,white);
  if(wasLive)btn(c,"Pausar",lime,()->stopService(new Intent(this,TripService.class)));
  else{
   btn(c,draft()?"Retomar GPS":"Iniciar GPS",lime,this::start);
   if(draft()){button("Concluir e salvar",this::finishRide);button("Descartar medição",()->confirm("Descartar o trajeto em andamento?",()->{clearDraft();home();}));}
  }
  showMap(wasLive?TripService.points:TripService.load(this,"draft"),wasLive);
  if(wasLive)button("Seguir minha posição",()->{follow=true;if(!TripService.points.isEmpty())map.getController().setCenter(point(TripService.points.get(TripService.points.size()-1)));});
  info("O GPS registra seu trajeto inclusive com a tela bloqueada até você pausar. O mapa online consulta a região visível no OpenStreetMap. Pare em local seguro para usar os controles.");
  if(!walking())button("Navegar de bicicleta",this::navigate);else button("Planejar caminhada",()->{EditText e=new EditText(this);e.setHint("Destino");new AlertDialog.Builder(this).setTitle("Rota a pé").setView(e).setPositiveButton("Abrir Maps",(d,w)->{if(e.length()>0)web("https://www.google.com/maps/dir/?api=1&travelmode=walking&destination="+Uri.encode(e.getText().toString()));}).setNegativeButton("Cancelar",null).show();});timer.post(ticker);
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
   String mode=TripService.data(this).getString("mode","cycle");JSONObject o=new JSONObject().put("mode",mode).put("id",id).put("ms",ms).put("m",meters).put("peak",TripService.data(this).getFloat("peak",0)).put("ascent",TripService.elevation(this)).put("kcal",PedalMath.calories(mode,meters,ms,personalValue("fitnessWeight"))).put("steps","walk".equals(mode)?PedalMath.steps(meters,personalValue("fitnessStride")):-1);
   if(!source.renameTo(dest))throw new IOException();
   if(!prefs.edit().putString("walk".equals(mode)?"walks":"rides",records(mode).put(o).toString()).commit()){dest.renameTo(source);throw new IOException();}
   clearDraft();syncScore();detail(o);
  }catch(Exception e){toast("Erro ao salvar a atividade. Confira o armazenamento.");}
 }
 JSONArray photos(String id){try{return new JSONArray(prefs.getString("photo"+id,"[]"));}catch(Exception e){return new JSONArray();}}
 void detail(JSONObject o){
  String mode=modeOf(o);page("Resumo • "+label(mode),2);String id=o.optString("id");selected=id;
  LinearLayout c=box(body,dark,16);text(c,date(o),14,white);
  String report=fmt("%.2f km  •  %s\nMédia %.1f km/h  •  Máx. %.1f km/h",o.optLong("m")/1000.,TripService.clock(o.optLong("ms")),PedalMath.average(o.optLong("m"),o.optLong("ms")),o.optDouble("peak",0));
  text(c,report,18,lime);if("walk".equals(mode))text(c,pace(o.optLong("m"),o.optLong("ms")),18,lime);text(c,savedEstimates(o),14,white);if(o.optDouble("ascent",-1)>=0)text(c,fmt("Subida GPS ≈ %.0f m",o.optDouble("ascent")),14,white);ArrayList<double[]> rows=TripService.load(this,id);showMap(rows,false);
  button("Parciais por quilômetro",()->{
   StringBuilder b=new StringBuilder();int km=0;long last=0;
   for(double[] row:rows)if((int)(row[2]/1000)>km){km=(int)(row[2]/1000);long ms=(long)row[3];b.append(fmt("Km %d    %s    %.1f km/h\n",km,TripService.clock(ms-last),PedalMath.average(1000,ms-last)));last=ms;}
   new AlertDialog.Builder(this).setTitle("Parciais aproximadas").setMessage(km==0?"Primeiro km ainda incompleto.":b.toString()).setPositiveButton("Fechar",null).show();
  });
  button("Compartilhar resultado",()->share(label(mode)+"\n"+report+"\n"+savedEstimates(o),null));button("Exportar rota GPX",()->{exportRide=id;startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/gpx+xml").putExtra(Intent.EXTRA_TITLE,label(mode)+"-"+id+".gpx"),91);});
  text(body,"Álbum da atividade",21,dark);info("Fotos privadas vinculadas à galeria. Compartilhar o original pode revelar dados de localização da foto.");
  button("Adicionar foto",()->{photoRide=id;startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION),92);});
  JSONArray list=photos(id);
  for(int i=0;i<list.length();i++){
   int index=i;Uri uri=Uri.parse(list.optString(i));ImageView iv=new ImageView(this);iv.setScaleType(ImageView.ScaleType.CENTER_CROP);body.addView(iv,-1,dp(205));
   new Thread(()->{try{Bitmap b=ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),uri),(decoder,im,src)->decoder.setTargetSampleSize(Math.max(1,Math.max(im.getSize().getWidth(),im.getSize().getHeight())/900)));runOnUiThread(()->iv.setImageBitmap(b));}catch(Exception|OutOfMemoryError ignored){}}).start();
   iv.setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"image/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));}catch(Exception e){toast("Foto indisponível");}});
   button("Compartilhar foto",()->share(report,uri));button("Remover do álbum",()->{list.remove(index);prefs.edit().putString("photo"+id,list.toString()).apply();detail(o);});
  }
  button("Excluir atividade",()->confirm("Apagar percurso e referências das fotos? Os arquivos originais serão preservados.",()->{
   JSONArray a=records(mode);for(int i=0;i<a.length();i++)if(id.equals(a.optJSONObject(i).optString("id"))){a.remove(i);break;}
   prefs.edit().putString("walk".equals(mode)?"walks":"rides",a.toString()).remove("photo"+id).apply();TripService.track(this,id).delete();syncScore();history(mode);
  }));
 }
 void share(String report,Uri uri){
  Intent i=new Intent(Intent.ACTION_SEND).setType(uri==null?"text/plain":"image/*").putExtra(Intent.EXTRA_TEXT,"Pedal Brasil\n"+report);
  if(uri!=null)i.putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
  startActivity(Intent.createChooser(i,"Compartilhar atividade"));
 }
 protected void onActivityResult(int req,int result,Intent data){
  super.onActivityResult(req,result,data);if(req==93){if(result!=RESULT_OK||data==null||data.getData()==null){prefs.edit().remove("photoTarget").remove("photoOwner").apply();return;}photoSelected(data.getData());return;}if(!unlocked||result!=RESULT_OK||data==null||data.getData()==null)return;
  Uri u=data.getData();
  if(req==92){
   try{
    getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);
    JSONArray a=photos(photoRide);if(a.length()>=12){toast("Até 12 fotos por pedal");return;}
    prefs.edit().putString("photo"+photoRide,a.put(u.toString()).toString()).apply();
    JSONArray list=allActivities();for(int i=0;i<list.length();i++)if(photoRide.equals(list.optJSONObject(i).optString("id")))detail(list.optJSONObject(i));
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
  if(busy){toast("Aguarde a operação atual terminar.");return;}busy=true;toast("Consultando conta…");
  new Thread(()->{try{JSONObject response=job.run();runOnUiThread(()->{busy=false;if(!isDestroyed()&&!isFinishing())done.accept(response);});}
   catch(Exception e){runOnUiThread(()->{busy=false;if(isDestroyed()||isFinishing())return;if(Account.token().isEmpty()&&("Validando acesso".equals(currentPage)||unlocked)){unlocked=false;login(false);}String msg=e.getMessage();toast(msg==null||msg.length()>140?"Serviço do clube indisponível. Nenhuma cobrança confirmada.":msg);});}}).start();
 }
 EditText input(String hint,int type){EditText t=new EditText(this);t.setHint(hint);t.setSingleLine();t.setInputType(type);t.setTextColor(dark);body.addView(t,-1,dp(54));return t;}
 boolean unlocked;
 String signedEmail="";
 void gate(){
  unlocked=false;
  if(Account.token().isEmpty()&&!Account.restore()){
   if(Account.hasStoredSession()){page("Recuperando sessão",-1);info("A sessão protegida ainda não pôde ser aberta. Desbloqueie o celular e tente novamente. Não apagaremos automaticamente seu login.");button("Tentar novamente",this::gate);button("Entrar com a senha",()->confirm("Substituir a sessão salva neste aparelho?",this::logout));return;}
   login(Account.rememberedEmail().isEmpty());return;
  }
  page("Validando acesso",-1);info("Confirmando sua conta. Falhas temporárias de conexão não apagam a sessão. Tente novamente quando a rede voltar.");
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
  unlocked=true;pulse();syncScore();PedalNotifications.enable(this,alertsOn());if("teams.open".equals(getIntent().getAction())){groups();return;}
  if(TripService.live||"trip.open".equals(getIntent().getAction()))ride();else home();Updates.check(this,false);
 }
 void logout(){
  if(busy)return;
  if(TripService.live){toast("Pause o GPS antes de sair da conta.");return;}
  alertsSet(false);timer.removeCallbacks(heartbeat);String old=Account.token();Account.clear();signedEmail="";photoRide="";exportRide="";selected="";
  unlocked=false;TripService.scope=null;login(false);
  if(!old.isEmpty())new Thread(()->{try{Account.revoke(old);}catch(Exception ignored){}}).start();
 }
 void recover(){
  page("Recuperar senha",-1);EditText email=input("E-mail da conta",33);email.setText(Account.rememberedEmail());email.setAutofillHints(View.AUTOFILL_HINT_EMAIL_ADDRESS);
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
  if(!create)email.setText(Account.rememberedEmail());email.setAutofillHints(View.AUTOFILL_HINT_EMAIL_ADDRESS,View.AUTOFILL_HINT_USERNAME);password.setAutofillHints(create?"newPassword":View.AUTOFILL_HINT_PASSWORD);password.setSaveEnabled(false);
  if(!create)info("Seu login fica protegido no aparelho. Se a sessão expirar, o e-mail é preenchido novamente.");
  CheckBox terms=new CheckBox(this);
  if(create){terms.setText("Li e aceito os termos");body.addView(terms);button("Ler termos",()->web(Account.BASE+"/terms"));}
  button(create?"Cadastrar e receber código":"Entrar",()->{
   String em=email.getText().toString().trim(),pw=password.getText().toString(),nm=create?name.getText().toString().trim():"";
   if(create&&nm.isEmpty()){name.setError("Informe seu nome");return;}
   if(!android.util.Patterns.EMAIL_ADDRESS.matcher(em).matches()){email.setError("Confira o e-mail");return;}
   if(pw.isEmpty()||(create&&pw.length()<8)){password.setError("Confira sua senha");return;}
   if(create&&!terms.isChecked()){toast("Leia os termos antes de continuar.");return;}
   request(()->{JSONObject b=Account.data("email",em,"password",pw);if(create)b.put("name",nm).put("terms",true);
    JSONObject r=Account.call(create?"/register":"/login",b);Account.acceptToken(r,em);return r;},r->{if(create||!r.optBoolean("verified"))verify();else gate();});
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
 void adSlot(String placement){
  if(!unlocked)return;
  LinearLayout dest=body,slot=box(body,white,12);
  TextView adLabel=text(slot,"PUBLICIDADE",10,gray);adLabel.setLetterSpacing(.1f);text(slot,"Espaço disponível para patrocinadores",14,gray);
  String owner=Account.token();
  new Thread(()->{try{
   JSONObject ad=Account.call("/pedal/advertisement?placement="+placement,null,owner);
   if(!ad.optBoolean("active"))return;
   String title=ad.optString("title"),copy=ad.optString("body"),url=ad.optString("url");Uri uri=Uri.parse(url);
   if(title.isEmpty()||!"https".equals(uri.getScheme())||uri.getHost()==null||uri.getUserInfo()!=null)return;
   runOnUiThread(()->{if(isDestroyed()||body!=dest||!owner.equals(Account.token()))return;slot.removeAllViews();text(slot,"PUBLICIDADE",10,gray);text(slot,title,18,dark);if(!copy.isEmpty())text(slot,copy,14,gray);btn(slot,"Conhecer patrocinador",green,()->confirm("Abrir o site do patrocinador: "+uri.getHost()+"?",()->web(url)));});
  }catch(Exception ignored){}}).start();
 }
 void plan(){
  page("Clube Pedal Brasil",-1);Challenge q=new Challenge();long m=q.m;int off=q.discount();
  LinearLayout c=box(body,dark,18);text(c,"CLUBE • MENSAL",14,lime);text(c,"R$ 30,00/mês",34,white);text(c,fmt("Próxima mensalidade estimada: R$ %d,00",30-off),16,lime);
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
  info("A avaliação está liberada. Assinar é opcional e a cobrança só ocorre após confirmação no checkout. O desconto é estimado até a validação pelo servidor.");
  if(Account.token().isEmpty()){button("Entrar",()->login(false));button("Criar conta",()->login(true));}else button("Ver assinatura e pagar",this::club);
 }
 void payment(String path){request(()->Account.call(path,new JSONObject()),r->{String s=r.optString("url");Uri u=Uri.parse(s);if("https".equals(u.getScheme())&&("checkout.stripe.com".equals(u.getHost())||"billing.stripe.com".equals(u.getHost()))){billingReturn=true;web(s);info("Após pagar ou cancelar no navegador, toque em Atualizar situação. O plano só é liberado após confirmação.");}else toast("Checkout indisponível");});}
 void club(){
  request(()->Account.call("/pedal/status",null),r->{
   if(!r.optBoolean("verified")){verify();return;}
   page("Minha assinatura",-1);
   if(!r.optBoolean("enabled")){LinearLayout state=box(body,white,16);text(state,"Contratação indisponível",22,dark);text(state,"Continue usando as atividades e rankings enquanto o servidor é configurado.",15,gray);String reason=r.optString("reason");if(!reason.isEmpty())info(reason);button("Tentar novamente",this::club);button("Voltar ao perfil",this::home);return;}
   if(r.optBoolean("active")){
    LinearLayout state=box(body,dark,16);text(state,"✓ Plano ativo",22,lime);long renewal=r.optLong("renewal",0);if(renewal>0)text(state,"Renovação: "+Instant.ofEpochSecond(renewal).atZone(zone).toLocalDate().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")),14,white);info("Desconto confirmado neste mês: R$ "+r.optInt("discount")+",00");
    button("Enviar km para validação",()->confirm("Enviar distância, duração e data dos pedais deste mês? Fotos e coordenadas permanecem no aparelho.",()->{
     JSONArray a=rides(),items=new JSONArray();for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(YearMonth.from(Instant.ofEpochMilli(o.optLong("id")).atZone(ZoneId.of("America/Sao_Paulo"))).equals(YearMonth.now(ZoneId.of("America/Sao_Paulo"))))items.put(obj("activity","mode","cycle","id",o.optLong("id"),"m",o.optLong("m"),"ms",o.optLong("ms")));}
     request(()->Account.call("/pedal/reward",new JSONObject().put("rides",items)),res->toast("Desconto confirmado: R$ "+res.optInt("discount")+",00"));
    }));
   }else if(!r.optBoolean("existing"))button("Assinar • R$ 30,00/mês",()->payment("/pedal/checkout"));
   else info("Já há um contrato associado a esta conta. Confira antes de contratar.");
   if(r.optBoolean("customer"))button("Gerenciar assinatura",()->payment("/billing/portal"));
   button("Atualizar situação",this::club);
  });
 }

 static final String SOCIAL="/pedal/community";
 JSONObject obj(String op,Object... fields){
  JSONObject x=new JSONObject();try{x.put("op",op);for(int i=0;i<fields.length;i+=2)x.put((String)fields[i],fields[i+1]);}catch(JSONException e){throw new IllegalArgumentException(e);}return x;
 }
 void ask(JSONObject data,java.util.function.Consumer<JSONObject> done){
  LinearLayout before=body;
  request(()->Account.call(SOCIAL,data),r->{if(unlocked&&before==body){if(r.optBoolean("setup"))profileForm(r);else done.accept(r);}});
 }
 void change(JSONObject data){ask(data,r->groups());}
 SharedPreferences alerts(){return getSharedPreferences("pedal_alerts",0);}
 String alertKey(){return PedalNotifications.key(Account.token());}
 boolean alertsOn(){return alerts().getBoolean(alertKey(),false);}
 void alertsSet(boolean on){alerts().edit().putBoolean(alertKey(),on).apply();PedalNotifications.enable(this,on);}
 final java.util.concurrent.ExecutorService queue=java.util.concurrent.Executors.newSingleThreadExecutor();
 void silent(JSONObject data){
  String owner=Account.token();if(owner.isEmpty()||queue.isShutdown())return;
  queue.execute(()->{try{if(owner.equals(Account.token()))Account.call(SOCIAL,data,owner);}catch(Exception ignored){}});
 }
 Runnable heartbeat=new Runnable(){public void run(){
  if(!foreground||!unlocked||!prefs.getBoolean("community",false))return;
  silent(obj("presence","online",true));timer.postDelayed(this,45000);
 }};
 void pulse(){timer.removeCallbacks(heartbeat);timer.post(heartbeat);}
 JSONObject scoreData(String mode){
  JSONArray list=records(mode),a=new JSONArray();ZoneId zone=ZoneId.of("America/Sao_Paulo");
  for(int i=0;i<list.length();i++){JSONObject o=list.optJSONObject(i);if(o!=null&&o.optLong("m")>0&&YearMonth.now(zone).equals(YearMonth.from(Instant.ofEpochMilli(o.optLong("id")).atZone(zone))))a.put(obj("activity","mode",mode,"id",o.optLong("id"),"m",o.optLong("m"),"ms",o.optLong("ms")));}
  return obj("walk".equals(mode)?"walk_score":"score","rides",a);
 }
 void syncScore(){if(prefs.getBoolean("ranking",false)){silent(scoreData("cycle"));silent(scoreData("walk"));}}
 EditText field(String hint,String value){EditText e=input(hint,1);e.setText(value);return e;}
 String val(EditText e){return e.getText().toString().trim();}
 void profileForm(JSONObject r){profileForm(r,this::groups);}
 void profileForm(JSONObject r,Runnable after){
  page("Perfil do ciclista",4);
  info("Escolha um apelido para as conversas. Sua equipe verá quando estiver online.");
  EditText n=field("Apelido • até 30 letras",r.optString("nick",Account.profile.optString("name",""))),city=field("Cidade",r.optString("city")),uf=field("Estado • UF no Brasil",r.optString("state")),country=field("País • duas letras",r.optString("country","BR")),area=field("Região • automática no Brasil",r.optString("region"));
  CheckBox visible=new CheckBox(this);visible.setText("Participar dos rankings mensais");visible.setChecked(r.optInt("visible")==1);body.addView(visible);
  info("O ranking mostra apelido, cidade, estado, país e km. Enviamos distância, horário e duração deste mês a partir deste aparelho. O trajeto fica privado. Se administrar uma equipe, a cidade dela será a sua.");
  button("Salvar perfil",()->{boolean consent=visible.isChecked();ask(obj("profile","nick",val(n),"city",val(city),"state",val(uf),"country",val(country),"region",val(area),"visible",consent),saved->{prefs.edit().putBoolean("ranking",consent).apply();after.run();});});
  button("Minhas fotos",()->portraits(0));
 }
 void groups(){
  page("Grupos",4);button("Atualizar grupos",this::groups);info("Entre com um convite ou crie um grupo com plano ativo. Para participar, complete seu perfil.");
  ask(obj("summary"),r->{
   prefs.edit().putBoolean("community",true).putBoolean("ranking",r.optInt("visible")==1).apply();pulse();syncScore();
   LinearLayout hero=box(body,dark,16);
   text(hero,r.optString("nick"),23,white);text(hero,r.optString("city")+" • "+r.optString("state")+" • "+r.optString("region"),14,lime);
   btn(hero,"Foto de perfil e bicicleta",lime,()->portraits(0));btn(hero,"Editar perfil",green,()->profileForm(r));
   button("Ranking mensal  •  ciclistas e equipes",()->ranking(false,0));
   int team=r.optInt("team");boolean admin=r.optBoolean("admin");
   if(team==0){
    text(body,"Encontre seu pelotão",21,dark);button("Criar grupo • plano ativo",()->{LinearLayout before=body;request(()->Account.call("/pedal/status",null),p->{if(body!=before)return;if(p.optBoolean("active"))clubForm(r);else new AlertDialog.Builder(this).setTitle("Plano ativo necessário").setMessage(p.optBoolean("enabled")?"A criação de grupos é exclusiva para assinantes. Você pode entrar por convite.":"Novas assinaturas estão indisponíveis. Você pode entrar por convite.").setPositiveButton("Ver plano",(d,w)->plan()).setNegativeButton("Voltar",null).show();});});
    EditText code=input("Código de convite",1);button("Entrar na equipe",()->change(obj("join","code",val(code))));return;
   }
   imageCard(r.optString("photo"),false);
   text(body,r.optString("title"),24,dark);info(r.optString("bio"));
   button("Chat da equipe",()->chat(team,r.optString("title"),admin));
   button(alertsOn()?"Desativar notificações":"Ativar notificações",()->{
    if(!alertsOn()&&Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},81);return;}
    alertsSet(!alertsOn());groups();
   });
   info("Com o app fechado, o Android verifica mensagens periodicamente. A economia de bateria pode atrasar os avisos.");
   JSONArray links=r.optJSONArray("links");
   for(int i=0;i<links.length();i++){
    JSONObject link=links.optJSONObject(i);int id=link.optInt("id");String title=link.optString("title");
    button("Chat com "+title,()->chat(id,title,admin));
    if(admin)btn(body,"Encerrar parceria com "+title,dark,()->confirm("Encerrar esta parceria?",()->change(obj("unlink","other",id))));
   }
   if(admin)button("Administrar equipe e parcerias",()->clubForm(r));
   JSONArray members=r.optJSONArray("members");text(body,"Participantes  •  "+members.length(),21,dark);
   info("Online indica atividade recente. Toque em atualizar para rever a lista.");
   for(int i=0;i<members.length();i++){
    JSONObject p=members.optJSONObject(i);int id=p.optInt("uid");boolean online=p.optInt("online")==1;
    LinearLayout card=box(body,white,12);text(card,p.optString("nick")+(p.optInt("admin")==1?"  •  Admin":""),18,dark);text(card,online?"●  Online":"○  Offline",14,online?green:gray);
    if(p.optInt("shared")==1)btn(card,"Ver fotos",green,()->portraits(id));
    if(admin&&id!=r.optInt("uid"))btn(card,"Gerenciar",dark,()->new AlertDialog.Builder(this).setTitle(p.optString("nick")).setItems(new String[]{"Remover participante","Transferir administração"},(d,w)->confirm("Confirmar alteração para "+p.optString("nick")+"?",()->change(obj(w==0?"remove":"transfer","uid",id)))).show());
   }
   if(!admin)button("Sair da equipe",()->confirm("Sair da equipe?",()->change(obj("leave"))));
  });
 }
 void shareCode(String label,String code){
  info(label+" • "+code);button("Compartilhar "+label,()->startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,"Pedal Brasil • "+label+" • "+code),"Enviar código")));
 }
 void clubForm(JSONObject r){
  page("Minha equipe",4);boolean edit=r.optBoolean("admin");
  EditText title=field("Nome da equipe",r.optString("title")),bio=field("Descrição curta",r.optString("bio"));
  button(edit?"Salvar alterações":"Criar equipe",()->change(obj(edit?"edit":"create","title",val(title),"bio",val(bio))));
  if(!edit){info("Depois de criar, inclua a foto e convide os participantes.");return;}
  photoActions("club",r.optString("photo"),true);
  shareCode("convite de entrada",r.optString("invite"));shareCode("parceria entre equipes",r.optString("paircode"));
  info("Compartilhe a parceria apenas com outro administrador. Cada código de parceria funciona uma vez.");
  EditText code=input("Código da outra equipe",1);button("Conectar equipes",()->change(obj("link","code",val(code))));
  btn(body,"Renovar códigos",dark,()->confirm("Invalidar os dois códigos?",()->change(obj("rotate"))));
  btn(body,"Excluir equipe",dark,()->confirm("Dissolver a equipe e encerrar os chats?",()->change(obj("delete"))));
 }
 void ranking(boolean teams,int scope){ranking(teams,scope,"cycle");}
 void ranking(boolean teams,int scope,String mode){
  String[] keys={"city","state","region","country","global"},labels={"Cidade","Estado","Região","País","Global"};
  page("Ranking • "+label(mode),3);
  LinearLayout filter=box(body,white,12);LinearLayout modes=new LinearLayout(this);filter.addView(modes,-1,-2);shortcut(modes,"Ciclismo",()->ranking(teams,scope,"cycle"));shortcut(modes,"Caminhada",()->ranking(teams,scope,"walk"));
  btn(filter,teams?"Equipes • trocar para individual":"Individual • trocar para equipes",green,()->ranking(!teams,scope,mode));
  btn(filter,"📍 "+labels[scope]+"  ▾",green,()->new AlertDialog.Builder(this).setItems(labels,(d,i)->ranking(teams,i,mode)).show());
  info("Distância mensal • horário de Brasília. Participação voluntária; seu trajeto e fotos continuam privados.");
  LinearLayout dest=body;
  request(()->{
   JSONObject profile=Account.call(SOCIAL,obj("summary"));
   boolean setup=profile.optBoolean("setup"),visible=profile.optInt("visible")==1;
   String warning="";
   if(!setup&&visible){
    try{JSONObject result=Account.call(SOCIAL,scoreData(mode));if(result.optBoolean("setup"))warning="Perfil precisa ser completado.";}
    catch(Exception e){warning="Não foi possível sincronizar os quilômetros; exibindo os últimos dados confirmados.";}
   }
   JSONObject rank;try{rank=Account.call(SOCIAL,obj("walk".equals(mode)?"walk_rank":"rank","scope",setup?"global":keys[scope],"teams",teams));}catch(Exception e){if(!"walk".equals(mode))throw e;rank=new JSONObject();}
   rank.put("profile",profile);rank.put("syncWarning",warning);return rank;
  },r->{
   if(body!=dest)return;
   JSONObject profile=r.optJSONObject("profile");
   if(profile==null)return;
   if(profile.optBoolean("setup")){LinearLayout c=box(body,white,13);text(c,"Entre na classificação",20,dark);text(c,"Complete seu perfil e autorize a participação pública.",14,gray);btn(c,"Completar perfil",green,()->rankProfileForm(profile,teams,scope,mode));return;}
   boolean visible=profile.optInt("visible")==1;prefs.edit().putBoolean("ranking",visible).apply();
   if(!visible){LinearLayout c=box(body,white,13);text(c,"Seu perfil não está no ranking",20,dark);text(c,"Ative a participação para mostrar seu apelido, cidade, estado, país e quilômetros.",14,gray);btn(c,"Participar do ranking",green,()->{try{JSONObject consent=new JSONObject(profile.toString()).put("visible",1);rankProfileForm(consent,teams,scope,mode);}catch(JSONException e){toast("Não foi possível abrir o perfil.");}});}
   else if(teams&&profile.optInt("team")==0){info("Você ainda não participa de uma equipe.");button("Conhecer grupos",this::groups);}
   else if(visible)button("Editar participação",()->rankProfileForm(profile,teams,scope,mode));
   if("walk".equals(mode)&&!"walk".equals(r.optString("mode"))){info("O ranking de caminhada precisa da atualização do servidor.");return;}
   String warning=r.optString("syncWarning");if(!warning.isEmpty())info(warning);
   int pos=r.optInt("position"),total=r.optInt("total");JSONArray rows=r.optJSONArray("rows");
   if(rows==null){info("Ranking indisponível. Tente atualizar.");button("Atualizar",()->ranking(teams,scope,mode));return;}
   LinearLayout lead=box(body,dark,16);text(lead,pos>0?"#"+pos:"—",42,lime);text(lead,pos>0?"Sua posição de "+total+" participante(s)":visible?"Ainda sem posição":"Participação desativada",17,white);
   if(pos==1&&total==1)text(lead,"Você é o primeiro participante nesta classificação.",14,0xffc4ded6);
   JSONObject own=r.optJSONObject("own");if(own!=null&&pos>100)rankRow(own,pos,true,teams);
   if(rows.length()==0)info("Nenhum participante nesta classificação.");
   for(int i=0;i<rows.length();i++){JSONObject p=rows.optJSONObject(i);if(p!=null)rankRow(p,i+1,pos==i+1,teams);}
   button("Atualizar classificação",()->ranking(teams,scope,mode));adSlot("ranking");
  });
 }
 void rankRow(JSONObject p,int pos,boolean own,boolean teams){
  LinearLayout item=box(body,white,12);if(own){android.graphics.drawable.GradientDrawable b=bg(0xffe9f8d5,18);b.setStroke(dp(1),green);item.setBackground(b);}
  LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);item.addView(row,-1,-2);
  TextView rank=text(row,"#"+pos,24,green);rank.setLayoutParams(new LinearLayout.LayoutParams(dp(63),-2));
  LinearLayout details=new LinearLayout(this);details.setOrientation(LinearLayout.VERTICAL);row.addView(details,new LinearLayout.LayoutParams(0,-2,1));text(details,p.optString("name")+(own?" • Você":""),18,dark);text(details,p.optString("city")+" • "+p.optString("state")+" • "+p.optString("country"),12,gray);
  text(item,fmt("%.2f km",p.optLong("meters")/1000.0)+(teams?" • "+p.optInt("riders")+" participante(s)":""),19,green);
 }
 void rankProfileForm(JSONObject r,boolean teams,int scope,String mode){
  profileForm(r,()->ranking(teams,scope,mode));
 }

 void portraits(int id){
  ask(id==0?obj("portrait"):obj("portrait","uid",id),r->{
   page(r.optString("nick"),4);button("Voltar à comunidade",this::groups);
   if(id==0){
    boolean shared=r.optInt("shared")==1;
    info(shared?"As duas fotos estão visíveis para sua equipe atual.":"Somente você vê as fotos no app. Miniaturas ficam no servidor.");
    button(shared?"Tornar privadas":"Mostrar à minha equipe",()->ask(obj("image","field","shared","shared",!shared),x->portraits(0)));
   }
   photoActions("face",r.optString("face"),id==0);photoActions("bike",r.optString("bike"),id==0);
  });
 }
 void imageCard(String data,boolean wide){
  if(data.isEmpty())return;
  try{byte[] raw=android.util.Base64.decode(data,0);BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(raw,0,raw.length,opts);
   if(opts.outWidth>512||opts.outHeight>512)return;
   ImageView iv=new ImageView(this);iv.setImageBitmap(BitmapFactory.decodeByteArray(raw,0,raw.length));iv.setScaleType(ImageView.ScaleType.FIT_CENTER);body.addView(iv,-1,dp(wide?190:132));
  }catch(Exception ignored){}
 }

 void photoActions(String field,String data,boolean edit){
  text(body,field.equals("face")?"Ciclista":field.equals("bike")?"Bicicleta":"Foto da equipe",20,dark);
  if(data.isEmpty())info("Sem foto");else imageCard(data,field.equals("bike"));
  if(!edit)return;
  button(data.isEmpty()?"Adicionar foto":"Trocar foto",()->choosePortrait(field));
  if(!data.isEmpty())btn(body,"Excluir foto",dark,()->confirm("Excluir esta foto?",()->uploadPhoto(field,"")));
 }
 void choosePortrait(String field){
  if(!unlocked||Account.token().isEmpty()){toast("Entre na conta para adicionar fotos.");return;}
  if(busy){toast("Aguarde a operação atual.");return;}
  prefs.edit().putString("photoTarget",field).putString("photoOwner",signedEmail).apply();
  try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),93);}
  catch(ActivityNotFoundException e){prefs.edit().remove("photoTarget").remove("photoOwner").apply();toast("Nenhum seletor de fotos disponível neste aparelho.");}
 }
 void uploadPhoto(String field,String data){
  if(field.equals("club"))change(obj("logo","photo",data));
  else ask(obj("image","field",field,"photo",data),r->{toast(data.isEmpty()?"Foto removida":"Foto salva com sucesso");home();});
 }
 void photoSelected(Uri uri){
  String field=prefs.getString("photoTarget",""),owner=prefs.getString("photoOwner","");
  prefs.edit().remove("photoTarget").remove("photoOwner").apply();
  if(!unlocked||!owner.equals(signedEmail)||Account.token().isEmpty()){toast("Entre novamente e escolha a foto.");return;}
  if(!Arrays.asList("face","bike","club").contains(field))return;
  String token=Account.token();toast("Preparando foto…");
  new Thread(()->{try{
   Bitmap bmp=ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),uri),(d,i,src)->{
    d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);int w=i.getSize().getWidth(),h=i.getSize().getHeight();
    float scale=Math.min(1f,320f/Math.max(w,h));d.setTargetSize(Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale)));
   });
   ByteArrayOutputStream out=new ByteArrayOutputStream();
   while(true){for(int quality=88;quality>=16;quality-=8){out.reset();bmp.compress(Bitmap.CompressFormat.JPEG,quality,out);if(out.size()<=9500)break;}
    if(out.size()>0&&out.size()<=9500)break;
    if(Math.max(bmp.getWidth(),bmp.getHeight())<=80)throw new IOException("Imagem incompatível");
    Bitmap smaller=Bitmap.createScaledBitmap(bmp,Math.max(1,bmp.getWidth()*3/4),Math.max(1,bmp.getHeight()*3/4),true);bmp.recycle();bmp=smaller;
   }
   bmp.recycle();String encoded=android.util.Base64.encodeToString(out.toByteArray(),android.util.Base64.NO_WRAP);
   JSONObject payload=field.equals("club")?obj("logo","photo",encoded):obj("image","field",field,"photo",encoded);
   JSONObject response=Account.call(SOCIAL,payload,token);
   runOnUiThread(()->{if(isDestroyed()||!unlocked||!token.equals(Account.token()))return;if(response.optBoolean("setup")){toast("Complete seu perfil para salvar a foto.");profileForm(response);return;}toast("Foto salva com sucesso");if(field.equals("club"))groups();else home();});
  }catch(Exception e){runOnUiThread(()->{if(!isDestroyed()&&token.equals(Account.token())){String message=e.getMessage();toast(message==null?"Não foi possível salvar a foto. Tente outra imagem.":message);}});}}).start();
 }
 void chat(int other,String title,boolean admin){
  Dialog dialog=new Dialog(this);LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(14),dp(12),dp(14),dp(12));
  text(panel,title,20,dark);text(panel,"Últimas 30 mensagens • segure para opções",13,gray);
  ScrollView sc=new ScrollView(this);LinearLayout feed=new LinearLayout(this);feed.setOrientation(LinearLayout.VERTICAL);sc.addView(feed);panel.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
  EditText input=new EditText(this);input.setHint("Mensagem");input.setMaxLines(3);input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(480)});panel.addView(input);
  String owner=Account.token();
  class Room implements Runnable{
   boolean loading;String previous="";
   public void run(){if(!dialog.isShowing())return;if(foreground&&!loading)load(obj("chat","other",other));timer.postDelayed(this,6500);}
   void load(JSONObject payload){
    if(loading)return;loading=true;boolean sending="send".equals(payload.optString("op"));if(sending)input.setEnabled(false);
    new Thread(()->{
     JSONObject response=null;try{response=Account.call(SOCIAL,payload,owner);}catch(Exception ignored){}
     JSONObject result=response;
     runOnUiThread(()->{
      loading=false;input.setEnabled(true);if(!dialog.isShowing()||isDestroyed()||!unlocked||!owner.equals(Account.token()))return;
      if(result==null){if(sending||previous.isEmpty())toast("Chat indisponível. Tente novamente.");previous="offline";return;}
      if(sending)input.setText("");
      JSONArray rows=result.optJSONArray("rows");if(rows==null){toast("Ação registrada");runOnce();return;}
      if(previous.equals(rows.toString()))return;
      boolean bottom=!sc.canScrollVertically(1);previous=rows.toString();feed.removeAllViews();
      if(rows.length()==0)text(feed,"Comece a conversa",16,gray);
      for(int i=0;i<rows.length();i++){
       JSONObject row=rows.optJSONObject(i);boolean mine=row.optInt("mine")==1;LinearLayout bubble=box(feed,mine?lime:0xffedf3f0,12);
       text(bubble,row.optString("nick")+" • "+row.optString("club")+" • "+android.text.format.DateFormat.format("dd/MM HH:mm",row.optLong("posted")*1000),12,dark);
       text(bubble,row.optString("msg"),16,dark);
       bubble.setOnLongClickListener(v->{
        String[] labels=mine?new String[]{"Excluir"}:admin?new String[]{"Denunciar","Silenciar autor","Excluir"}:new String[]{"Denunciar","Silenciar autor"};
        new AlertDialog.Builder(MainActivity.this).setItems(labels,(d,w)->confirm(labels[w]+"?",()->load(obj(mine||w==2?"erase":w==0?"report":"mute","other",other,"id",row.optLong("id"))))).show();return true;});
      }
      if(bottom||sending)sc.post(()->sc.fullScroll(View.FOCUS_DOWN));
     });
    }).start();
   }
   void runOnce(){load(obj("chat","other",other));}
  }
  Room room=new Room();btn(panel,"Enviar",green,()->{if(room.loading){toast("Aguarde a atualização e toque novamente.");return;}if(!val(input).isEmpty())room.load(obj("send","other",other,"msg",val(input)));});
  btn(panel,"Fechar",dark,dialog::dismiss);dialog.setContentView(panel);dialog.setOnDismissListener(d->timer.removeCallbacks(room));dialog.show();dialog.getWindow().setLayout(-1,-1);dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);room.run();
 }
}
