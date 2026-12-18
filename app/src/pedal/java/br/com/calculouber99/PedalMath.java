package br.com.calculouber99;
final class PedalMath {
 static final int[] KM={100,200,300,400,500};
 static final String[] LEVEL={"Bronze","Prata","Ouro","Platina","Diamante"};
 static int discount(long meters){return (int)Math.min(5,Math.max(0,meters)/100000)*5;}
 static int progress(long meters,int i){return (int)Math.min(100,meters/(KM[i]*10L));}
 static boolean accept(double distance,double seconds,double accuracy,double speed){
  return seconds>0&&seconds<=35&&accuracy>=0&&accuracy<=25&&distance>=Math.max(3,accuracy*.65)&&distance/seconds<=22.23&&(speed<0||speed>=.6);
 }
 static double average(double meters,long ms){return ms<=0?0:meters*3600/ms;}
}