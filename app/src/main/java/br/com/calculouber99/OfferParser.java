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
 static Offer parse(String input){return parse(input,false,false);}
 static Offer parse(String input,boolean delivery,boolean mixed){return parse(input,delivery,mixed,false);}
 static Offer parse99(String input){return parse(input,false,false,true);}
 private static Offer parse(String input,boolean delivery,boolean mixed,boolean ninetyNine){
  if(input==null||input.length()>75000)return null;
  String s=input.toLowerCase(Locale.ROOT).replace('\u00a0',' ');
  boolean explicit=s.contains("aceitar")||s.contains("recusar");
  boolean offer99=ninetyNine&&(s.contains("pgto. no app")||s.contains("pgto no app")||s.contains("pagamento no app"))&&(s.contains("cpf e cartão verif")||s.contains("cpf e cartao verif")||s.contains("por deslocamento incl"))&&Pattern.compile("r\\$\\s*\\d+[,.]\\d{2}\\s*/\\s*km\\b").matcher(s).find();
  if(!explicit&&!offer99)return null;
  if(mixed&&!(s.contains("solicitação de corrida")||s.contains("pedido de corrida")||s.contains("oferta de corrida")))return null;
  if(delivery){if(!(s.contains("entrega")||s.contains("coleta")||s.contains("retirada")||s.contains("rota")))return null;}
  else if(!offer99&&!(s.contains("viagem")||s.contains("embarque")||s.contains("corrida")))return null;
  Matcher p=PRICE.matcher(s);Set<Double> prices=new HashSet<>();Set<Double> rates=new HashSet<>();
  while(p.find()){
   String suffix=s.substring(p.end(),Math.min(s.length(),p.end()+70));
   if(ninetyNine&&suffix.matches("(?s)^\\s*(?:/\\s*km\\b|por\\s+km\\b).*")){rates.add(num(p.group(1)));continue;}
   if(ninetyNine&&suffix.matches("(?s)^\\s*por\\s+deslocamento\\s+incl\\b.*"))continue;
   prices.add(num(p.group(1)));
  }
  if(prices.size()!=1)return null;
  Matcher legs=LEGS.matcher(s);double km=0,min=0;int n=0;
  while(legs.find()){if(legs.group(1)!=null){min+=num(legs.group(1));km+=num(legs.group(2));}else{km+=num(legs.group(3));min+=num(legs.group(4));}n++;}
  double fare=prices.iterator().next();
  boolean complete=n==2&&!s.contains("distância total")&&!s.contains("distancia total");
  if(delivery&&n==1&&(s.contains("distância total")||s.contains("distancia total"))&&(s.contains("tempo total")||s.contains("duração total")||s.contains("duracao total")))complete=true;
  if(!complete||fare<=0||km<=0||min<=0||!Double.isFinite(fare+km+min)||km>1000||min>1440)return null;
  if(ninetyNine&&!rates.isEmpty()){if(rates.size()!=1||Math.abs(rates.iterator().next()-fare/km)>0.05)return null;}
  return new Offer(fare,km,min);
 }
}