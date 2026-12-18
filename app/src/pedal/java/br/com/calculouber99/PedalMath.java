package br.com.calculouber99;
final class PedalMath {
 static final int[] KM={100,250,400}, DAYS={4,8,12};
 static final String[] LEVEL={"Bronze","Prata","Ouro"};
 static int discount(long meters,int days){for(int i=2;i>=0;i--)if(meters>=KM[i]*1000L&&days>=DAYS[i])return (i+1)*5;return 0;}
 static int progress(long meters,int days,int i){return (int)Math.min(100,Math.min(meters/(KM[i]*10L),days*100/DAYS[i]));}
 static boolean accept(double distance,double seconds,double accuracy,double speed){
  return seconds>0&&seconds<=35&&accuracy>=0&&accuracy<=25&&distance>=Math.max(3,accuracy*.65)&&distance/seconds<=22.23&&(speed<0||speed>=.6);
 }
 static double average(double meters,long ms){return ms<=0?0:meters*3600/ms;}
}