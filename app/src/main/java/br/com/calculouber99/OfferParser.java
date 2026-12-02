package br.com.calculouber99;
import java.util.*;
import java.util.regex.*;
final class OfferParser {
 static final Pattern PRICE=Pattern.compile("r\\$\\s*(\\d+(?:[,.]\\d{2}))(?![\\d,.])",Pattern.CASE_INSENSITIVE);
 static final String N="(\\d+(?:[,.]\\d+)?)";
 static final String SEP="\\s*(?:[·•,;–—-]\\s*)?\\(?\\s*";
 static final Pattern LEGS=Pattern.compile(N+"\\s*min(?:uto[s]?)?"+SEP+N+"\\s*km\\b\\)?|"+N+"\\s*km\\b"+SEP+N+"\\s*min(?:uto[s]?)?\\b\\)?",Pattern.CASE_INSENSITIVE);
 static final class Offer {final double fare,km,minutes;Offer(double f,double k,double m){fare=f;km=k;minutes=m;}}
 static double num(String s){return Double.parseDouble(s.replace(',','.'));}
 static Offer parse(String input){
  if(input==null||input.length()>75000)return null;
  String s=input.toLowerCase(Locale.ROOT).replace('\u00a0',' ');
  if(!(s.contains("aceitar")||s.contains("recusar"))||!(s.contains("viagem")||s.contains("embarque")||s.contains("corrida")))return null;
  Matcher p=PRICE.matcher(s);Set<Double> prices=new HashSet<>();while(p.find())prices.add(num(p.group(1)));
  if(prices.size()!=1)return null;
  Matcher legs=LEGS.matcher(s);double km=0,min=0;int n=0;
  while(legs.find()){if(legs.group(1)!=null){min+=num(legs.group(1));km+=num(legs.group(2));}else{km+=num(legs.group(3));min+=num(legs.group(4));}n++;}
  double fare=prices.iterator().next();
  if(n!=2||fare<=0||km<=0||min<=0||!Double.isFinite(fare+km+min)||km>1000||min>1440)return null;
  return new Offer(fare,km,min);
 }
}