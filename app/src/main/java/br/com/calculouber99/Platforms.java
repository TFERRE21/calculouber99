package br.com.calculouber99;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.CheckBox;
final class Platforms {
 static final String[] KEYS={"uber","99","indrive","ifood","keeta"};
 static final String[] LABELS={"Uber","99 / 99Food","inDrive (experimental)","iFood (experimental)","Keeta (experimental)"};
 static final String[] PACKAGES={"com.ubercab.driver","com.app99.driver","sinet.startup.inDriver","br.com.ifood.driver.app","com.sankuai.sailor.courier"};
 static int index(String pkg){for(int i=0;i<PACKAGES.length;i++)if(PACKAGES[i].equals(pkg))return i;return -1;}
 static boolean selected(Context c,int i){return i>=0&&i<KEYS.length&&Calc.prefs(c).getBoolean(KEYS[i],false);}
 static boolean any(Context c){for(int i=0;i<KEYS.length;i++)if(selected(c,i))return true;return false;}
 static boolean isKey(String k){for(String key:KEYS)if(key.equals(k))return true;return false;}
 static String label(int i,String text){if(i==1)return text.toLowerCase(java.util.Locale.ROOT).contains("99food")?"99Food":"99";return new String[]{"Uber","99","inDrive","iFood","Keeta"}[i];}
 static boolean delivery(int i,String text){return i>=3||(i==1&&text.toLowerCase(java.util.Locale.ROOT).contains("99food"));}
 static void choices(MainActivity a){for(int i=0;i<KEYS.length;i++){final int j=i;CheckBox box=new CheckBox(a);box.setText(LABELS[i]);box.setChecked(selected(a,i));box.setPadding(a.dp(8),a.dp(10),a.dp(8),a.dp(10));box.setOnCheckedChangeListener((v,b)->Calc.prefs(a).edit().putBoolean(KEYS[j],b).apply());a.body.addView(box);}}
 static String summary(Context c){StringBuilder b=new StringBuilder();for(int i=0;i<KEYS.length;i++)if(selected(c,i)){if(b.length()>0)b.append(" • ");b.append(LABELS[i]);}return b.length()==0?"Nenhuma plataforma selecionada":b.toString();}
}