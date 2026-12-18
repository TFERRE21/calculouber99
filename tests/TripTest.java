package br.com.calculouber99;
public class TripTest {public static void main(String[] args){
 assert !TripMath.accept(3,1,7,0);
 assert !TripMath.accept(1000,1,5,10);
 assert !TripMath.accept(50,31,4,9);
 assert !TripMath.accept(30,3,40,9);
 assert !TripMath.accept(15,5,7,0);
 assert TripMath.accept(25,3,5,8);
 assert TripMath.net(45,20,1.25,3)==17;
 assert TripMath.net(10,20,1,1)==-11;
}}