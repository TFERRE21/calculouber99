package br.com.calculouber99;
final class Mode{
static boolean externalBilling(){return true;}
static void resume(MainActivity a){}
static void setup(MainActivity a){a.panel("Copiloto • modo de avaliação","Análise manual disponível. O monitoramento automático exige a edição Auto.");a.panel("Plataformas selecionadas",Platforms.summary(a));a.button("Configurar copiloto",()->guide(a));}
static void guide(MainActivity a){step(a,0);}
static void step(MainActivity a,int n){a.page("Configurar copiloto");a.label("Etapa "+(n+1)+" de 4",14);if(n==0){a.panel("Aplicativos de trabalho","Selecione suas plataformas para configurar as preferências.");Platforms.choices(a);}else if(n==1){a.panel("Notificações","Autorize as notificações do RotaBR e teste um aviso de demonstração.");a.button("Autorizar notificações",a::notificationSettings);a.button("Testar aviso",a::demoNotification);}else if(n==2){a.panel("Segundo plano e sobreposição","Nesta edição manual não há leitura de ofertas ou sobreposição sobre outros aplicativos. Veja a demonstração dentro do RotaBR.");a.button("Ver demonstração dos cartões",a::cardPreview);}else{a.panel("Metas de rentabilidade","Configure custo por km, ganho por hora, lucro, margem e tolerância.");a.button("Configurar metas",a::costs);}a.button(n==3?"Concluir":"Continuar",()->{if(n==3)a.home();else step(a,n+1);});if(n>0)a.button("Voltar",()->step(a,n-1));}
}