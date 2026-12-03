package br.com.calculouber99;
import android.content.Context;import android.widget.*;import android.graphics.Typeface;import android.graphics.drawable.GradientDrawable;import android.view.Gravity;import java.util.Locale;
final class OfferCard {
 static int dp(Context c,int n){return (int)(n*c.getResources().getDisplayMetrics().density+.5f);}
 static TextView text(Context c,String s,int size,int color,boolean bold){TextView t=new TextView(c);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
 static LinearLayout build(Context c,String platform,double f,double k,double m,boolean demo){
  int r=Calc.rank(c,f,k,m);int[] colors={0xffd71935,0xffa94c00,0xff007b3d};int[] fills={0xfffff0f1,0xfffff3e4,0xffeaf8ee};
  boolean dark=Calc.prefs(c).getBoolean("cardDark",false);
  int[] vivid={0xffff6d82,0xffffb65c,0xff67ee9e};int foreground=dark?0xfff4f8f5:0xff142c24,muted=dark?0xffc5d6ca:0xff4c6257;
  int[] accent=dark?vivid:colors;
  LinearLayout card=new LinearLayout(c);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(c,12),dp(c,10),dp(c,12),dp(c,10));
  GradientDrawable bg=new GradientDrawable();bg.setColor(dark?0xff15241e:fills[r]);bg.setCornerRadius(dp(c,18));bg.setStroke(dp(c,2),accent[r]);card.setBackground(bg);
  card.addView(text(c,(demo?"SIMULAÇÃO • ":"")+platform+"  |  "+new String[]{"NÃO ATINGE AS METAS","PRÓXIMA DA META","VALE A PENA"}[r],13,accent[r],true));
  card.addView(text(c,Calc.money(f)+"  •  "+String.format(new Locale("pt","BR"),"%.1f km  •  %.0f min",k,m),15,foreground,true));
  double profit=f-k*Calc.cost(c);double[] values={f/k,f*60/m,profit,100*profit/Math.max(.01,f)};
  double[] goals={Calc.v(c,"goalKm",2),Calc.v(c,"goalHour",40),Calc.v(c,"goalProfit",0),Calc.v(c,"goalMargin",0)};
  String[] labels={"R$/km","R$/hora","Lucro R$","Margem"};
  LinearLayout row=new LinearLayout(c);row.setPadding(0,dp(c,9),0,dp(c,5));
  for(int i=0;i<4;i++){LinearLayout cell=new LinearLayout(c);cell.setOrientation(LinearLayout.VERTICAL);cell.setGravity(Gravity.CENTER_HORIZONTAL);cell.addView(text(c,labels[i],11,muted,false));TextView v=text(c,String.format(new Locale("pt","BR"),"%.2f",values[i])+(i==3?"%":""),17,accent[Calc.metric(c,values[i],goals[i])],true);v.setMaxLines(1);v.setAutoSizeTextTypeUniformWithConfiguration(10,17,1,android.util.TypedValue.COMPLEX_UNIT_SP);cell.addView(v,new LinearLayout.LayoutParams(-1,-2));v.setGravity(Gravity.CENTER);row.addView(cell,new LinearLayout.LayoutParams(0,-2,1));}
  card.addView(row);card.addView(text(c,"Custo estimado "+Calc.money(k*Calc.cost(c))+"  •  RotaBR",11,muted,false));return card;
 }
}