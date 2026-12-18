package br.com.calculouber99;
public final class PedalTest { public static void main(String[] args){
 assert PedalMath.discount(99999,12)==0;
 assert PedalMath.discount(100000,3)==0;
 assert PedalMath.discount(100000,4)==5;
 assert PedalMath.discount(249999,8)==5;
 assert PedalMath.discount(250000,8)==10;
 assert PedalMath.discount(400000,11)==10;
 assert PedalMath.discount(400000,12)==15;
 assert PedalMath.discount(1000000,31)==15;
 assert PedalMath.progress(400000,6,2)==50;
 assert PedalMath.average(10000,1800000)==20;
 assert !PedalMath.accept(100,1,4,8);
 assert !PedalMath.accept(14,2,5,0);
 assert !PedalMath.accept(50,40,6,1);
 assert !PedalMath.accept(10,3,40,2);
 assert PedalMath.accept(12,2,6,5);
}}