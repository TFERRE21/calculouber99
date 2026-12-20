package br.com.calculouber99;
public final class PedalTest { public static void main(String[] args){
 for(int i=1;i<=5;i++){
  assert PedalMath.discount(i*100000-1)==5*(i-1);
  assert PedalMath.discount(i*100000)==5*i;
 }
 assert PedalMath.discount(900000)==25;
 assert PedalMath.progress(250000,4)==50;
 assert PedalMath.average(10000,1800000)==20;
 assert !PedalMath.accept(100,1,4,8);
 assert !PedalMath.accept(14,2,5,0);
 assert !PedalMath.accept(50,40,6,1);
 assert !PedalMath.accept(10,3,40,2);
 assert PedalMath.accept(12,2,6,5);
 assert PedalMath.acceptWalk(4,3,4,1.3);
 assert !PedalMath.acceptWalk(20,2,4,10);
 assert PedalMath.steps(1000,100)==1000;
 assert PedalMath.steps(1000,0)==-1;
 assert Math.abs(PedalMath.calories("walk",5000,3600000,70)-266)<0.001;
 assert PedalMath.calories("walk",5000,3600000,0)==-1;
}}