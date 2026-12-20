package seu;
import static seu.Bell.*;
import static com.mojang.blaze3d.platform.InputConstants.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.input.*;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.*;
import java.util.*;

public final class Letters extends Screen {
 static final int W=486,H=281,INK=0xff102b44,BLUE=0xff164873,LINE=0xff406181,TXT=0xfffff5de,GOLD=0xffffca79,SKY=0xff9ac7dc,DARK=0xff071c31,PAPER=0xfff3ebd9,MUTED=0xff51687b,TEAL=0xff4eb5ae;
 static Bell pending;static int wait;
 final Bell game;Postal seen;String id="";
 int tab,scroll,mx,my,letterScroll;float x0,y0,scale=1;
 static final String[] tags={"主线","势力","校园","隐秘","首领","校史","归档","回信"};
 static void install(){
  NeoForge.EVENT_BUS.addListener(Letters::key);
  NeoForge.EVENT_BUS.addListener(Letters::flush);
 }
 static void key(InputEvent.Key e){
  if(StudioClient.editing||e.getAction()!=1||e.getKey()!=KEY_J||CargoPanel.bound(e))return;
  Minecraft c=Minecraft.getInstance();Bell game=Bell.instance;
  if(c.player!=null&&c.gui.screen()==null&&game!=null&&game.server!=null&&c.getSingleplayerServer()==game.server)game.postKey();
 }
 static void appear(Bell game){Minecraft.getInstance().execute(()->{pending=game;wait=32;});}
 static void flush(ClientTickEvent.Post e){
  if(pending==null)return;
  Minecraft c=Minecraft.getInstance();var g=pending;
  if(c.player==null||c.getSingleplayerServer()!=g.server||g.post==null){pending=null;return;}
  if(c.gui.screen() instanceof ContainerScreen&&wait-->0)return;
  pending=null;
  if(c.gui.screen()==null)c.gui.setScreen(new Letters(g));else g.shutPost(g.post);
 }
 Letters(Bell b){super(Component.literal("九龙湖 · 委托簿"));game=b;sync();}
 static int group(Letter l){return l.state()==2?6:l.state()==1?7:l.quest().category();}
 List<Letter> entries(){
  ArrayList<Letter> a=new ArrayList<>();for(var v:seen.entries())if(group(v)==tab)a.add(v);
  if(tab==6)Collections.reverse(a);return a;
 }
 Letter get(String k){for(var v:seen.entries())if(k.equals(v.quest().id()))return v;return null;}
 Letter choose(){Letter v=get(id);return v!=null&&group(v)==tab?v:null;}
 void select(String k){
  Letter l=get(k);if(l==null)return;if(!id.equals(k))letterScroll=0;id=k;tab=group(l);List<Letter> rows=entries();
  int idx=rows.indexOf(l);if(idx<scroll||idx>=scroll+8)scroll=Math.max(0,idx-3);scroll=Math.min(scroll,Math.max(0,rows.size()-8));
 }
 void sync(){
  if(game.post==null||game.post==seen)return;
  seen=game.post;String k=seen.focus();
  if(k==null||k.isEmpty()){
   for(Letter v:seen.entries())if(v.state()==1){k=v.quest().id();break;}
   if((k==null||k.isEmpty())&&!seen.pins().isEmpty())k=seen.pins().get(0);
   if(k==null||k.isEmpty())for(Letter v:seen.entries())if(v.state()==0){k=v.quest().id();break;}
  }select(k==null?"":k);
 }
 @Override public boolean isPauseScreen(){return false;}
 @Override public void removed(){game.shutPost(seen);super.removed();}
 @Override public void tick(){if(game.post==null||Minecraft.getInstance().getSingleplayerServer()!=game.server){onClose();return;}sync();}
 @Override public boolean keyPressed(KeyEvent e){
  if(e.key()==KEY_J||e.key()==KEY_ESCAPE||Minecraft.getInstance().options.keyInventory.matches(e)){onClose();return true;}
  if(studio(choose())){
   switch(e.key()){
    case KEY_HOME->{shiftLetter(-1000);return true;}
    case KEY_END->{shiftLetter(1000);return true;}
    case KEY_PAGEUP->{shiftLetter(-VISIBLE);return true;}
    case KEY_PAGEDOWN->{shiftLetter(VISIBLE);return true;}
    case KEY_UP->{shiftLetter(-1);return true;}
    case KEY_DOWN->{shiftLetter(1);return true;}
   }
  }
  return super.keyPressed(e);
 }
 int x(double x){return (int)Math.floor((x-x0)/scale);}
 int y(double y){return (int)Math.floor((y-y0)/scale);}
 boolean hit(int x,int y,int w,int h){return mx>=x&&mx<x+w&&my>=y&&my<y+h;}
 @Override public boolean mouseScrolled(double x,double y,double a,double b){
  mx=x(x);my=y(y);
  if(hit(184,56,293,185)&&studio(choose()))shiftLetter(-(int)Math.signum(b));
  else scroll=Math.clamp(scroll-(int)Math.signum(b),0,Math.max(0,entries().size()-8));
  return true;
 }
 @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){
  mx=x(e.x());my=y(e.y());if(hit(452,0,34,31)){onClose();return true;}
  if(hit(6,248,66,28)){game.postAct(seen,id,-4);return true;}
  for(int i=0;i<8;i++)if(hit(10+58*i,32,56,19)){tab=i;scroll=letterScroll=0;var a=entries();id=a.isEmpty()?"":a.get(0).quest().id();return true;}
  var rows=entries();for(int i=0;i<8&&i+scroll<rows.size();i++)if(hit(9,57+i*23,170,22)){select(rows.get(i+scroll).quest().id());return true;}
  for(int i=0;i<seen.pins().size();i++)if(hit(78+i*133,249,130,25)){String k=seen.pins().get(i);if(e.button()==MOUSE_BUTTON_RIGHT)game.postAct(seen,k,-3);else select(k);return true;}
  Letter v=choose();if(v==null)return true;
  if(v.state()==0){
   if(hit(197,210,133,23))game.postAct(seen,id,-2);
   if(v.pin()>=0&&hit(339,210,130,23))game.postAct(seen,id,-3);
  }else if(v.state()==1&&!seen.active())for(int i=0;i<2;i++)if(hit(197+142*i,210,130,23))game.postAct(seen,id,i);
  return true;
 }
 void rect(GuiGraphicsExtractor g,int x,int y,int w,int h,int c){g.fill(x,y,x+w,y+h,c);}
 void text(GuiGraphicsExtractor g,String v,int x,int y,int color){g.text(font,v,x,y,color,false);}
 void mid(GuiGraphicsExtractor g,String v,int x,int y,int c){text(g,v,x-font.width(v)/2,y,c);}
 String fit(String s,int width){return font.width(s)<=width?s:font.plainSubstrByWidth(s,width-font.width("…"))+"…";}
 static final int VISIBLE=7;
 static boolean studio(Letter info){return info!=null&&info.quest().id().startsWith("studio/");}
 record Row(net.minecraft.util.FormattedCharSequence text,int color){}
 private Quest wrapped;
 private final List<Row> page=new ArrayList<>();
 void paragraph(String value,int color){
  for(var line:font.split(Component.literal(value),256))page.add(new Row(line,color));
 }
 int lastLine(Quest q){
  if(wrapped!=q){
   wrapped=q;page.clear();
   paragraph(q.title(),BLUE);
   paragraph((q.speaker().isBlank()?"社团":q.speaker())+"   ·   +"+q.reward()+" 币",MUTED);
   paragraph(q.text(),INK);
  }
  return Math.max(0,page.size()-VISIBLE);
 }
 void shiftLetter(int by){
  Letter selected=choose();if(!studio(selected))return;
  letterScroll=Math.clamp(letterScroll+by,0,lastLine(selected.quest()));
 }
 void studioLetter(GuiGraphicsExtractor g,Quest q){
  int end=lastLine(q);
  letterScroll=Math.clamp(letterScroll,0,end);
  for(int i=0;i<VISIBLE&&i+letterScroll<page.size();i++){
   var row=page.get(i+letterScroll);g.text(font,row.text(),201,66+12*i,row.color(),false);
  }
  if(end==0)return;
  rect(g,467,66,2,83,0xffcdbf9f);
  int thumb=Math.max(5,83*VISIBLE/page.size());
  rect(g,467,66+(83-thumb)*letterScroll/end,2,thumb,BLUE);
  String n=(letterScroll+1)+"–"+(letterScroll+VISIBLE)+" / "+page.size();
  text(g,n,462-font.width(n),181,MUTED);
 }
 void line(GuiGraphicsExtractor g,String s,int y,int color){
  int from=0;while(from<s.length()){
   int to=from+1;while(to<s.length()&&font.width(s.substring(from,to+1))<258)to++;
   text(g,s.substring(from,to),202,y,color);y+=14;from=to;
  }
 }
 void btn(GuiGraphicsExtractor g,int x,String t,boolean hot){
  rect(g,x,210,130,23,hit(x,210,130,23)?BLUE:hot?INK:0xffd8ccaf);
  mid(g,fit(t,122),x+65,217,hot||hit(x,210,130,23)?TXT:INK);
 }
 void crest(GuiGraphicsExtractor g){
  rect(g,16,21,24,2,GOLD);rect(g,19,18,18,1,GOLD);
  for(int i=0;i<5;i++)rect(g,19+i*4,12,2,7,GOLD);
  for(int i=0;i<5;i++)rect(g,16+i*2,11-i,24-i*4,1,GOLD);
 }
 @Override public void extractRenderState(GuiGraphicsExtractor g,int x,int y,float dt){
  if(seen==null)return;
  scale=Math.max(.1f,Math.min(1.75f,Math.min((width-8f)/W,(height-8f)/H)));
  x0=(width-W*scale)/2;y0=(height-H*scale)/2;mx=x(x);my=y(y);
  g.fill(0,0,width,height,0xb2081628);var m=g.pose();m.pushMatrix();m.translate(x0,y0);m.scale(scale,scale);
  rect(g,-1,-1,W+2,H+2,LINE);rect(g,0,0,W,H,DARK);rect(g,0,0,W,29,INK);crest(g);
  text(g,"九龙湖   /   委托簿",51,10,TXT);text(g,"第一卷   "+seen.total()+" / "+stories.length,303,10,GOLD);
  text(g,seen.time(),407,10,SKY);mid(g,"×",468,10,hit(452,0,34,31)?GOLD:TXT);
  int[] counts=new int[8];for(var v:seen.entries())counts[group(v)]++;
  for(int i=0;i<8;i++){
   int xx=10+i*58;rect(g,xx,32,56,19,tab==i?BLUE:hit(xx,32,56,19)?INK:DARK);
   if(tab==i)rect(g,xx,49,56,2,GOLD);
   mid(g,tags[i]+(counts[i]==0?"":" "+counts[i]),xx+28,37,tab==i||i==7&&counts[i]>0?GOLD:counts[i]==0?LINE:TXT);
  }
  var rows=entries();
  for(int i=0;i<8&&i+scroll<rows.size();i++){
   var v=rows.get(i+scroll);int yy=57+i*23;boolean current=v.quest().id().equals(id);
   rect(g,9,yy,167,22,current?BLUE:hit(9,yy,167,22)?LINE:INK);
   if(current)rect(g,9,yy,2,22,GOLD);
   String marker=v.pin()>=0?"◆":studio(v)?"社":String.format(Locale.ROOT,"%02d",i+scroll+1);
   text(g,marker,16,yy+7,v.pin()>=0?GOLD:SKY);
   int titleX=Math.max(34,20+font.width(marker));
   text(g,fit(v.quest().title(),168-titleX),titleX,yy+7,current?TXT:0xffbdd8e7);
  }
  if(rows.size()>8)rect(g,177,57+(182*scroll)/rows.size(),2,182*8/rows.size(),GOLD);
  rect(g,184,56,293,185,PAPER);rect(g,184,56,3,185,0xffd2b77c);
  var l=choose();
  if(l==null){mid(g,tab==7?"还没有需要回复的信。":tab==0?"本卷已读完，去看看八方来信吧。":"这一页暂时空着。",329,140,MUTED);}
  else{
   Quest q=l.quest();
   if(studio(l))studioLetter(g,q);
   else{
   text(g,q.title(),201,69,INK);
   String who=q.speaker()+(q.faction()>=0?"  ·  "+factions[q.faction()]:"");
   text(g,who,201,85,MUTED);String money="+"+q.reward()+" 币";text(g,money,463-font.width(money),85,0xff9b5c21);
   rect(g,201,99,260,1,0xffcdbf9f);
   line(g,q.text(),108,INK);
   }
   rect(g,201,156,260,1,0xffcdbf9f);
   text(g,fit(l.task(),260),202,166,0xff185c61);
   text(g,fit(l.position(),studio(l)&&page.size()>VISIBLE?184:261),202,181,MUTED);
   if(l.state()==0){
    btn(g,197,studio(l)?"追踪点位":seen.active()?"在地图上追踪":"置顶并自动选路",true);
    if(l.pin()>=0)btn(g,339,"取消追踪",false);else mid(g,"撤离后交卷",403,217,MUTED);
   }else if(l.state()==1){
    if(seen.active())mid(g,"回到候车厅后再回信",330,217,MUTED);
    else for(int j=0;j<2;j++){int f=j==0?Math.max(0,q.faction()):q.other();mid(g,factions[f]+(q.category()==1?"  +12":"  +8"),262+j*142,196,MUTED);btn(g,197+142*j,q.choice()[j],true);}
   }else mid(g,l.answer()>=0&&q.reply()!=null?q.reply()[l.answer()]:"已交卷",330,216,INK);
  }
  rect(g,0,246,W,35,INK);text(g,"‹ 行动面板",12,257,hit(6,248,66,28)?GOLD:SKY);
  for(int i=0;i<3;i++){
   int xx=78+133*i;rect(g,xx,252,130,22,hit(xx,249,130,25)?BLUE:DARK);
   Letter v=i<seen.pins().size()?get(seen.pins().get(i)):null;
   text(g,""+(i+1),xx+7,259,GOLD);if(v!=null)text(g,fit(v.quest().title(),106),xx+20,259,TXT);
  }
  m.popMatrix();
 }
}
