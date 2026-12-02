package br.com.calculouber99;
public class OfferParserTest {
 static void ok(String s,double f,double k,double m){OfferParser.Offer o=OfferParser.parse(s);if(o==null||Math.abs(o.fare-f)>0.001||Math.abs(o.km-k)>0.001||Math.abs(o.minutes-m)>0.001)throw new AssertionError(s);}
 static void reject(String s){if(OfferParser.parse(s)!=null)throw new AssertionError("Ambiguous: "+s);}
 public static void main(String[] args){
  ok("Aceitar corrida R$ 26,00 embarque 5 min (2 km) viagem 20 min (8 km)",26,10,25);
  ok("Recusar viagem R$ 19,50 embarque 2,5 km • 5 min corrida 7,5 km • 20 min",19.5,10,25);
  ok("Aceitar viagem R$ 12.00 3 minutos 1 km 12 min 4 km",12,5,15);
  reject("Histórico R$ 26,00 5 min 2 km 20 min 8 km");
  reject("Aceitar corrida R$ 26,00 R$ 30,00 5 min 2 km 20 min 8 km");
  reject("Aceitar corrida R$ 26,00 20 min 8 km");
  reject("Aceitar corrida R$ 26,00 5 min 2 km 20 min 8 km 3 min 1 km");
  reject("Aceitar corrida R$ 0,00 5 min 2 km 20 min 8 km");
  System.out.println("8 synthetic parser cases passed");
 }
}