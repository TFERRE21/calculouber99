package br.com.calculouber99;
final class PedalMath {
 static final int[] KM={100,200,300,400,500};
 static final String[] LEVEL={"Bronze","Prata","Ouro","Platina","Diamante"};
 static int discount(long meters){return (int)Math.min(5,Math.max(0,meters)/100000)*5;}
 static int progress(long meters,int i){return (int)Math.min(100,meters/(KM[i]*10L));}
 static boolean accept(double distance,double seconds,double accuracy,double speed){
  return seconds>0&&seconds<=35&&accuracy>=0&&accuracy<=25&&distance>=Math.max(3,accuracy*.65)&&distance/seconds<=22.23&&(speed<0||speed>=.6);
 }
 // Estimates only; MET intensity bands from 2024 Adult Compendium of Physical Activities.
 // https://pacompendium.com/
 static boolean validWeight(double w){return Double.isFinite(w)&&w>=20&&w<=400;}
 static boolean validStride(double cm){return Double.isFinite(cm)&&cm>=20&&cm<=200;}
 static long steps(long metres,double cm){return !validStride(cm)||metres<0?-1:Math.round(metres*100.0/cm);}
 static double calories(String mode,long meters,long ms,double weight){
  if(!validWeight(weight)||ms<=0||meters<=0)return -1;
  double speed=average(meters,ms),met;
  if("walk".equals(mode))met=speed<3.2?2.3:speed<4?2.8:speed<4.5?3:speed<5.6?3.8:speed<6.4?4.8:speed<7.2?5.5:speed<8?7:8.5;
  else met=speed<16?4:speed<19.3?6.8:speed<22.5?8:10;
  return met*weight*ms/3600000.0;
 }
 static boolean acceptWalk(double distance,double seconds,double accuracy,double speed){
  return seconds>0&&seconds<=35&&accuracy>=0&&accuracy<=25&&distance>=Math.max(2,accuracy*.65)&&distance/seconds<=15/3.6&&(speed<0||speed>=.3&&speed<=15/3.6);
 }
 static double average(double meters,long ms){return ms<=0?0:meters*3600/ms;}
}