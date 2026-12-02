package br.com.calculouber99;
final class Updates {
 static boolean available(){return false;}
 static void check(MainActivity a,boolean manual){}
 static String current(MainActivity a){try{return a.getPackageManager().getPackageInfo(a.getPackageName(),0).versionName;}catch(Exception e){return "Desconhecida";}}
}
