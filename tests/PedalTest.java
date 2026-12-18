package br.com.calculouber99;
public final class PedalTest { public static void main(String[] args){
 assert PedalMath.discount(99999)==0;
 assert PedalMath.discount(100000)==5;
 assert PedalMath.discount(299999)==10;
 assert PedalMath.discount(300000)==15;
 assert PedalMath.discount(9999999)==15;
 assert PedalMath.average(10000,1800000)==20;
 assert !PedalMath.accept(100,1,4,8);
 assert !PedalMath.accept(14,2,5,0);
 assert !PedalMath.accept(50,40,6,1);
 assert !PedalMath.accept(10,3,40,2);
 assert PedalMath.accept(12,2,6,5);
}}