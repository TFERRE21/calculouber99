package br.com.calculouber99;
final class TripMath {
 static boolean accept(double d,double seconds,double accuracy,double speed){
  return seconds>0&&seconds<=30&&accuracy>=0&&accuracy<=30&&d>=Math.max(4,accuracy*.7)&&d/seconds<=60&&(speed<0||speed>=.8);
 }
 static double net(double revenue,double km,double cost,double extras){return revenue-km*cost-extras;}
}