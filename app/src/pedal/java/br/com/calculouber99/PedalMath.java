package br.com.calculouber99;
final class PedalMath {
 static int discount(long meters){return (int)Math.max(0,Math.min(3,meters/100000))*5;}
 static boolean accept(double distance,double seconds,double accuracy,double speed){
  return seconds>0&&seconds<=35&&accuracy>=0&&accuracy<=25&&distance>=Math.max(3,accuracy*.65)&&distance/seconds<=22.23&&(speed<0||speed>=.6);
 }
 static double average(double meters,long ms){return ms<=0?0:meters*3600/ms;}
}