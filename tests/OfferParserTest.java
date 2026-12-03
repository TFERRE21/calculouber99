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
  OfferParser.Offer d=OfferParser.parse("Aceitar entrega R$ 12,00 distância total tempo total 5 km 20 min",true,false);
  if(d==null||d.km!=5||d.minutes!=20)throw new AssertionError("delivery total");
  if(OfferParser.parse("Aceitar entrega R$ 12,00 5 km 20 min",true,false)!=null)throw new AssertionError("missing total");
  if(OfferParser.parse("Aceitar viagem R$ 12,00 embarque 5 min 1 km viagem 15 min 4 km",false,true)!=null)throw new AssertionError("mixed mode");
  if(OfferParser.parse("Aceitar oferta de corrida R$ 12,00 embarque 5 min 1 km viagem 15 min 4 km",false,true)==null)throw new AssertionError("driver offer");
  String screen="Pgto. no app Prioritário R$7,20 R$1,40/km R$2,23 por deslocamento incl. 4,92 110 corridas CPF e Cartão verif. 7 min (1,6 km) EMBARQUE 8 min (3,5 km) DESTINO";
  OfferParser.Offer n=OfferParser.parse99(screen);
  if(n==null||Math.abs(n.fare-7.2)>.001||Math.abs(n.km-5.1)>.001||Math.abs(n.minutes-15)>.001)throw new AssertionError("99 screenshot fixture");
  if(OfferParser.parse99(screen+" R$9,00")!=null)throw new AssertionError("ambiguous fare");
  if(OfferParser.parse99(screen.replace("R$1,40/km","R$5,40/km"))!=null)throw new AssertionError("inconsistent rate");
  if(OfferParser.parse99(screen.replace("Pgto. no app","Histórico"))!=null)throw new AssertionError("missing offer marker");
  if(OfferParser.parse(screen)!=null)throw new AssertionError("99 exception must not affect other platforms");
  System.out.println("17 parser cases passed");
 }
}