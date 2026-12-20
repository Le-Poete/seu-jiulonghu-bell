package seu;
import static seu.Bell.*;
import static com.mojang.blaze3d.platform.InputConstants.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.inventory.ContainerInput;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import java.util.*;

/** Vanilla inventoryMenu for real equipment, immutable server snapshots for campus goods. */
public final class CargoPanel extends Screen {
 static final int W=470,H=284,L=123,T=104,OX=298,OY=30,RH=30,ROWCOUNT=8,HB=256,SK=18;
 static final int GRAY=0xffc6c6c6,SHADOW=0xff555555,INK=0xff353535,BLACK=0xff080808,WHITE=0xffffffff,VOID=0xff8b8b8b,
  NAVY=0xff213854, SUN=0xffffd067, AQUA=0xff76ff98, PALE=0xffc5c9d4, TXT=WHITE;
 static final int[] COLORS={0xffc9d6df,0xff6eeab1,0xff65c4ff,0xffd08aff,0xffffc958,0xffff7973,0xffff4767};
 static final String[] PART={"头部","胸部","腿部","脚部"};
 final Bell game;final int session;
 int selected=-1,rotate,scroll,hoverX,hoverY,dragX,dragY,grabX,grabY,slotFocus=-1,K=18;
 boolean pressed,drag,pointed;
 int firstX=-10000,firstY;
 Offer incoming;
 Sheet source,last;
 String message="";
 int messageTime;
 float scale=1,originX,originY;
 static final ItemStack[] icons=new ItemStack[prizes.length];
 static ItemStack art(int k){if(icons[k]==null)icons[k]=prize(k,1);return icons[k];}
 final ItemStack COIN=new ItemStack(Items.GOLD_NUGGET),CHEST=new ItemStack(Items.CHEST),WORK=new ItemStack(Items.CRAFTING_TABLE);
 static Bell pending;
 static int token,wait;
 static boolean bound(InputEvent.Key e){return Minecraft.getInstance().options.keyInventory.isActiveAndMatches(getKey(e.getKeyEvent()));}
 static boolean ready(Minecraft c,Bell b){
  return b!=null&&b.inputOwner!=null&&b.inputOwner==c.getSingleplayerServer()&&c.player!=null&&c.level!=null&&c.gui.screen()==null&&
   c.gui.overlay()==null&&c.gui.canInterruptScreen()&&c.gameMode!=null&&!c.gameMode.isServerControlledInventory()&&
   c.player.containerMenu==c.player.inventoryMenu&&c.player.inventoryMenu.getCarried().isEmpty();
 }
 public static void install(){
  var bus=NeoForge.EVENT_BUS;bus.addListener(CargoPanel::key);bus.addListener(CargoPanel::before);bus.addListener(CargoPanel::after);
 }
 static void key(InputEvent.Key e){
  if(e.getAction()!=PRESS||e.getKey()!=KEY_V||bound(e))return;
  var c=Minecraft.getInstance();var b=Bell.instance;
  if(ready(c,b))b.requestPack(c.getSingleplayerServer());
 }
 static void before(ClientTickEvent.Pre e){
  var c=Minecraft.getInstance();var b=Bell.instance;
  if(!ready(c,b)||!c.options.keyInventory.consumeClick())return;
  while(c.options.keyInventory.consumeClick()){}
  c.getTutorial().onOpenInventory();b.requestPack(c.getSingleplayerServer());
 }
 static void after(ClientTickEvent.Post e){if(pending!=null)tryOpen();}
 static void appear(Bell b,int session){
  var c=Minecraft.getInstance();c.execute(()->{pending=b;token=session;wait=15;tryOpen();});
 }
 static void clear(Bell b,int stamp){
  var run=Minecraft.getInstance().getSingleplayerServer();
  if(run!=null)run.execute(()->{if(run==b.inputOwner&&b.session==stamp)b.closePack();});
 }
 static void tryOpen(){
  var c=Minecraft.getInstance();var b=pending;Sheet s=b.sheet;
  if(c.player==null||b.inputOwner==null||c.getSingleplayerServer()!=b.inputOwner||s==null||s.session()!=token){pending=null;return;}
  if(c.gui.screen() instanceof ContainerScreen&&wait-->0)return;
  pending=null;
  if(c.gui.screen() instanceof CargoPanel old&&old.session==token)return;
  if(!ready(c,b)&&!(c.gui.screen() instanceof CargoPanel)){clear(b,token);return;}
  var panel=new CargoPanel(b,token);
  c.gui.setScreen(panel);
  if(c.gui.screen()!=panel)clear(b,token);
 }
 CargoPanel(Bell b,int session){super(Component.literal("九龙湖 · 行囊"));game=b;this.session=session;}
 public boolean isPauseScreen(){return false;}
 public boolean isInGameUi(){return true;}
 public void tick(){
  if(messageTime>0)messageTime--;
  var c=Minecraft.getInstance();var current=game.sheet;
  if((current==null||current.session()!=session||c.player==null)&&c.gui.screen()==this&&c.gui.canInterruptScreen())onClose();
 }
 public void onClose(){
  var c=Minecraft.getInstance();
  if(c.player!=null&&c.player.containerMenu==c.player.inventoryMenu&&!c.player.inventoryMenu.getCarried().isEmpty())c.player.closeContainer();
  else super.onClose();
 }
 public void removed(){reset();clear(game,session);}
 void sync(Sheet s){
  K=s.cols()==3?34:s.cols()==6?27:18;
  if(source!=null&&source!=s){if(addedReveals(source,s))source=s;else reset();}
  if(last!=s){last=s;if(!s.note().isEmpty()){message=s.note();messageTime=44;}}
  scroll=Math.clamp(scroll,0,Math.max(0,s.offers().size()-ROWCOUNT));
 }
 int current(){return 36+Minecraft.getInstance().player.getInventory().getSelectedSlot();}
 int sx(Sheet s){return L+81-CASE_W[s.tier()]*SK/2;}
 int sy(Sheet s){return 44-CASE_H[s.tier()]*SK/2;}
 boolean vault(Sheet s,int x,int y){return box(x,y,sx(s),sy(s),CASE_W[s.tier()]*SK,CASE_H[s.tier()]*SK);}
 void quickEquip(int slot){
  var m=Minecraft.getInstance().player.inventoryMenu;
  var it=m.getSlot(slot).getItem();if(it.isEmpty())return;
  if(slot<9||slot==45){
   for(int i=0;i<9;i++)if(m.getSlot(36+i).getItem().isEmpty()){nativeClick(slot,i,ContainerInput.SWAP);return;}
   warn("快捷栏已满");return;
  }
  for(int i=5;i<=8;i++)if(m.getSlot(i).mayPlace(it)&&it.getCount()==1){
    nativeClick(i,slot-36,ContainerInput.SWAP);return;
  }
  if(it.is(Items.SHIELD)){nativeClick(45,slot-36,ContainerInput.SWAP);return;}
  warn("可用数字键交换快捷栏"); 
 }
 int realAt(int x,int y){
  for(int i=0;i<4;i++)if(box(x,y,10,32+i*43,20,20))return i+5;
  if(box(x,y,37,196,20,20))return current();
  if(box(x,y,88,196,20,20))return 45;
  if(box(x,y,L,HB,162,18))return 36+(x-L)/18;
  
  return -1;
 }
 boolean carrying(){var p=Minecraft.getInstance().player;return p!=null&&!p.inventoryMenu.getCarried().isEmpty();}
 void nativeClick(int slot,int code,ContainerInput action){
  var c=Minecraft.getInstance();var p=c.player;
  if(p==null||c.gameMode==null||p.containerMenu!=p.inventoryMenu||slot<5||slot>45||slot>8&&slot<36)return;
  reset();messageTime=0;c.gameMode.handleContainerInput(p.inventoryMenu.containerId,slot,code,action,p);
 }
 void warn(String line){message=line;messageTime=45;}

 int lx(double x){return (int)Math.floor((x-originX)/scale);}
 int ly(double y){return (int)Math.floor((y-originY)/scale);}
 int gx(Sheet s){return L+(162-s.cols()*K)/2;}
 int gy(Sheet s){return T+(108-s.rows()*K)/2;}
 boolean box(int mx,int my,int x,int y,int w,int h){return mx>=x&&my>=y&&mx<x+w&&my<y+h;}
 Piece selected(Sheet s){for(Piece a:s.goods())if(a.key()==selected)return a;return null;}
 Piece at(Sheet s,int x,int y){for(var p:s.goods())if(has(p,x,y))return p;return null;}
 int xx(Sheet s,int x){return Math.floorDiv(x-gx(s),K);}
 int yy(Sheet s,int y){return Math.floorDiv(y-gy(s),K);}
 int offer(int x,int y){return box(x,y,OX,OY,157,ROWCOUNT*RH)?(y-OY)/RH+scroll:-1;}
 boolean grid(Sheet s,int x,int y){return box(x,y,gx(s),gy(s),s.cols()*K,s.rows()*K);}
 void reset(){selected=-1;pressed=drag=false;incoming=null;source=null;grabX=grabY=rotate=0;}
 void send(Sheet s,String op,int k,int x,int y,int r){game.send(s,op,k,x,y,r&1);reset();messageTime=0;}
 void begin(Sheet s,int x,int y){source=s;pressed=true;dragX=x;dragY=y;messageTime=0;}
 int held(Sheet s){Piece a=selected(s);return incoming!=null?incoming.id():a!=null?a.id():-1;}
 Piece position(Sheet s,int x,int y){
  int id=held(s);
  return id<0?null:new Piece(incoming==null?selected:Integer.MIN_VALUE,id,xx(s,x)-grabX,yy(s,y)-grabY,rotate);
 }
 void drop(Sheet s,int x,int y){
  Piece a=position(s,x,y);
  if(a==null||source!=s){reset();return;}
  if(!fits(s.goods(),s.cols(),s.rows(),a)){
   message="位置重叠或越界   ·   R 旋转后再放入";messageTime=42;
   if(incoming!=null)reset();
   return;
  }
  send(s,incoming==null?"move":"place",incoming==null?selected:incoming.key(),a.x(),a.y(),rotate);
 }
 public boolean keyPressed(KeyEvent e){
  int k=e.key();Sheet s=game.sheet;if(s==null)return false;
  var c=Minecraft.getInstance();var opt=c.options;
  if(k==KEY_V||k==KEY_ESCAPE||opt.keyInventory.isActiveAndMatches(getKey(e))){onClose();return true;}
  sync(s);
  if(carrying())return true;
  if(slotFocus>=5&&!pressed&&selected<0){
   if(slotFocus>=36&&slotFocus<=44&&opt.keyDrop.isActiveAndMatches(getKey(e))){
    nativeClick(slotFocus,e.hasControlDown()?1:0,ContainerInput.THROW);return true;
   }
   for(int i=0;i<9;i++)if(opt.keyHotbarSlots[i].isActiveAndMatches(getKey(e))){nativeClick(slotFocus,i,ContainerInput.SWAP);return true;}
   if(opt.keySwapOffhand.isActiveAndMatches(getKey(e))){if(slotFocus!=45)nativeClick(slotFocus,40,ContainerInput.SWAP);return true;}
  }
  if(k==KEY_R&&source==s&&held(s)>=0){
   int id=held(s),old=grabX,w=span(id,rotate,0),h=span(id,rotate,1);
   if(incoming==null&&w!=h){
    if(rotate==0){grabX=h-1-grabY;grabY=old;}
    else{grabX=grabY;grabY=w-1-old;}
   }
   rotate^=1;messageTime=0;return true;
  }
  if(k==KEY_F&&selected>=0){send(s,"safe",selected,0,0,0);return true;}
  if(k==KEY_X&&selected>=0){send(s,"unpack",selected,0,0,0);return true;}
  return super.keyPressed(e);
 }
 public boolean mouseClicked(MouseButtonEvent e,boolean twice){
  var s=game.sheet;if(s==null||s.session()!=session)return true;int x=lx(e.x()),y=ly(e.y());
  sync(s);
  var c=Minecraft.getInstance();
  if(c.options.keyInventory.matchesMouse(e)&&c.options.keyInventory.isConflictContextAndModifierActive()){onClose();return true;}
  if(e.button()==MOUSE_BUTTON_LEFT&&box(x,y,445,8,15,15)){onClose();return true;}
  int slot=realAt(x,y);
  if(slot>=5&&(e.button()==MOUSE_BUTTON_LEFT||e.button()==MOUSE_BUTTON_RIGHT)){
   if(e.hasShiftDown()&&!carrying())quickEquip(slot);
   else nativeClick(slot,e.button()==MOUSE_BUTTON_RIGHT?1:0,ContainerInput.PICKUP);return true;
  }
  if(carrying()){warn("请先放回手中物品");return true;}
  if(!s.active()&&e.button()==MOUSE_BUTTON_LEFT&&box(x,y,L,14,49,58)){send(s,"vault",0,0,0,0);return true;}
  if(!s.active()&&e.button()==MOUSE_BUTTON_LEFT&&box(x,y,10,HB-2,98,20)){
   if(c.player!=null&&c.player.containerMenu==c.player.inventoryMenu)c.gui.setScreen(new InventoryScreen(c.player));return true;
  }
  if(e.button()==MOUSE_BUTTON_RIGHT){
   Piece a=grid(s,x,y)?at(s,xx(s,x),yy(s,y)):null;
   reset();if(a!=null)send(s,"move",a.key(),a.x(),a.y(),a.r()^1);
   return true;
  }
  if(e.button()!=MOUSE_BUTTON_LEFT)return true;
  int n=offer(x,y);if(n>=0&&n<s.offers().size()){
   reset();incoming=s.offers().get(n);begin(s,x,y);return true;
  }
  if(vault(s,x,y)){
   if(selected>=0){send(s,"safe",selected,0,0,0);return true;}
   for(Piece v:s.locked())if(has(v,(x-sx(s))/SK,(y-sy(s))/SK)){send(s,"safeOut",v.key(),0,0,0);break;}
   return true;
  }
  if(box(x,y,L+119,82,43,18)){send(s,"tidy",0,0,0,0);return true;}
  for(int j=0;j<3;j++)if(box(x,y,L+j*55,221,52,19)){
   if(selected>=0)send(s,new String[]{"safe","eat","unpack"}[j],selected,0,0,0);return true;}
  if(grid(s,x,y)){
   int px=xx(s,x),py=yy(s,y);Piece p=at(s,px,py);
   if(selected>=0&&(p==null||p.key()==selected&&p.r()!=rotate)){drop(s,x,y);return true;}
   if(p!=null){
    reset();selected=p.key();rotate=p.r()&1;grabX=px-p.x();grabY=py-p.y();begin(s,x,y);
   }
   return true;
  }
  reset();return true;
 }
 boolean far(int x,int y){return Math.abs(x-dragX)>4||Math.abs(y-dragY)>4;}
 public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){
  if(pressed&&far(lx(e.x()),ly(e.y())))drag=true;return true;
 }
 public boolean mouseReleased(MouseButtonEvent e){
  if(e.button()!=MOUSE_BUTTON_LEFT||!pressed)return true;
  Sheet s=game.sheet;
  if(s!=source&&addedReveals(source,s))source=s;
  if(s==null||s!=source){reset();return true;}
  int x=lx(e.x()),y=ly(e.y());boolean moved=drag||far(x,y);
  pressed=drag=false;
  if(incoming!=null){
   if(!moved)send(s,"take",incoming.key(),0,0,0);
   else if(incoming.id()<0){reset();message="普通补给请单击收入快捷栏";messageTime=42;}
   else if(grid(s,x,y))drop(s,x,y);else reset();
  }else if(moved&&selected>=0){
   if(vault(s,x,y))send(s,"safe",selected,0,0,0);
   else if(grid(s,x,y))drop(s,x,y);else reset();
  }
  return true;
 }
 public boolean mouseScrolled(double x,double y,double vx,double vy){var s=game.sheet;if(s!=null&&!pressed&&box(lx(x),ly(y),OX,OY,162,ROWCOUNT*RH))scroll=Math.clamp(scroll-(int)Math.signum(vy),0,Math.max(0,s.offers().size()-ROWCOUNT));return true;}
 void txt(GuiGraphicsExtractor g,String str,int x,int y,int color){g.text(font,str,x,y,color,false);}
 void center(GuiGraphicsExtractor g,String str,int x,int y,int color){txt(g,str,x-font.width(str)/2,y,color);}
 void right(GuiGraphicsExtractor g,String str,int x,int y,int color){txt(g,str,x-font.width(str),y,color);}
 void rect(GuiGraphicsExtractor g,int x,int y,int w,int h,int c){if(w>0&&h>0)g.fill(x,y,x+w,y+h,c);}
 String cut(String v,int n){if(font.width(v)<=n)return v;while(v.length()>1&&font.width(v+"…")>n)v=v.substring(0,v.length()-1);return v+"…";}
 static String dims(int id,int r){return span(id,r,0)+"×"+span(id,r,1);}
 static int mix(int a,int b,int part){
  int r=0xff000000;for(int s=0;s<=16;s+=8)r|=(((a>>s&255)*(100-part)+(b>>s&255)*part)/100)<<s;return r;
 }
 void bevel(GuiGraphicsExtractor g,int x,int y,int w,int h,int color,int light,int dark,int a){
  rect(g,x,y,w,h,light);rect(g,x+a,y+a,w-a,h-a,dark);rect(g,x+a,y+a,w-2*a,h-2*a,color);
 }
 void well(GuiGraphicsExtractor g,int x,int y,int w,int h,int c){bevel(g,x,y,w,h,c,0xff373737,WHITE,1);}
 void panel(GuiGraphicsExtractor g){
  rect(g,3,0,W-6,H,BLACK);rect(g,0,3,W,H-6,BLACK);rect(g,1,1,W-2,H-2,BLACK);
  bevel(g,1,1,W-2,H-2,GRAY,WHITE,SHADOW,3);
  for(int x:new int[]{1,W-3})for(int y:new int[]{1,H-3})rect(g,x,y,2,2,BLACK);
  for(int x:new int[]{114,291}){rect(g,x,8,1,H-16,0xff888888);rect(g,x+1,8,1,H-16,0xffeeeeee);}
 }
 boolean hot(int x,int y,int w,int h){return box(hoverX,hoverY,x,y,w,h);}
 void button(GuiGraphicsExtractor g,String t,int x,int y,int w,int h,boolean active){
  boolean over=active&&hot(x,y,w,h);
  rect(g,x,y,w,h,active?BLACK:0xff757575);
  bevel(g,x+1,y+1,w-2,h-2,over?0xff8194be:active?0xff777777:0xffa7a7a7,
    over?0xffd7e1ff:active?0xffb9b9b9:0xffbbbbbb,over?0xff465681:active?0xff434343:0xff909090,2);
  g.text(font,t,x+(w-font.width(t))/2,y+(h-8)/2,over?SUN:active?WHITE:0xff494949,active);
 }
 void artAt(GuiGraphicsExtractor g,ItemStack it,int x,int y,int size){
  var p=g.pose();p.pushMatrix();p.translate(x,y);p.scale(size/16f,size/16f);g.item(it,0,0);p.popMatrix();
 }
 void card(GuiGraphicsExtractor g,int k,int x,int y,int w,int h,boolean chosen,boolean hot,boolean safe){
  int color=safe?SUN:COLORS[prizes[k].t()];
  int edge=chosen?SUN:hot?WHITE:mix(color,BLACK,55);
  int base=mix(color,NAVY,56);
  rect(g,x,y,w,h,edge);
  int b=chosen?2:1;
  bevel(g,x+b,y+b,w-2*b,h-2*b,hot?mix(base,WHITE,16):base,color,mix(color,BLACK,40),1);
  int size=safe?16:Math.min(32,Math.min(w,h)-2);
  if(size>16&&size<22)size=16;
  artAt(g,art(k),x+(w-size)/2,y+(h-size)/2,size);
 }
 String hint="";
 ItemStack tip=ItemStack.EMPTY;
 void slot(GuiGraphicsExtractor g,int slot,int x,int y,int size,String label,boolean border){
  var p=Minecraft.getInstance().player;
  var sg=p.inventoryMenu.getSlot(slot);var item=sg.getItem();boolean over=hot(x,y,size,size);
  well(g,x,y,size,size,VOID);
  if(border){rect(g,x-1,y-1,size+2,size+2,BLACK);rect(g,x,y,size,size,WHITE);rect(g,x+1,y+1,size-2,size-2,0xff999999);}
  int X=x+(size-16)/2,Y=y+(size-16)/2;
  if(!item.isEmpty()){g.item(item,X,Y);g.itemDecorations(font,item,X,Y);}
  else if(sg.getNoItemIcon()!=null)g.blitSprite(RenderPipelines.GUI_TEXTURED,sg.getNoItemIcon(),X,Y,16,16);
  if(over){rect(g,x+1,y+1,size-2,size-2,0x77ffffff);if(item.isEmpty())hint=label;else tip=item;}
 }
 void hudIcon(GuiGraphicsExtractor g,String path,int x,int y){
  g.blitSprite(RenderPipelines.GUI_TEXTURED,net.minecraft.resources.Identifier.parse("minecraft:hud/"+path),x,y,9,9);
 }
 void left(GuiGraphicsExtractor g,boolean active){
  var p=Minecraft.getInstance().player;
  txt(g,"装备",10,12,INK);hudIcon(g,"armor_full",74,12);txt(g,""+p.getArmorValue(),87,12,INK);
  well(g,34,27,74,159,0xff101317);
  for(int i=0;i<4;i++)slot(g,5+i,10,32+i*43,20,PART[i],false);
  txt(g,"主手",10,202,INK);txt(g,"副手",62,202,INK);
  slot(g,current(),37,196,20,"主手",false);slot(g,45,88,196,20,"副手",false);
  hudIcon(g,"heart/container",11,228);hudIcon(g,"heart/full",11,228);
  txt(g,(int)Math.ceil(p.getHealth())+"/"+Math.round(p.getMaxHealth()),24,228,INK);
  hudIcon(g,"food_empty",66,228);hudIcon(g,"food_full",66,228);txt(g,p.getFoodData().getFoodLevel()+"/20",78,228,INK);
  if(active){
   well(g,10,HB-2,98,20,0xff393a40);g.item(timer,16,HB);
   center(g,Bell.clock(game.remaining),68,HB+4,game.remaining<=120?0xffff8d7a:SUN);
  }else lobbyButton(g);
 }
 final ItemStack timer=new ItemStack(Items.CLOCK);
 void lobbyButton(GuiGraphicsExtractor g){
  {button(g,"候车厅整备",10,HB-2,98,20,!carrying());
   g.item(WORK,14,HB);
  }
 }
 void lock(GuiGraphicsExtractor g,int x,int y){
  rect(g,x+2,y,6,6,0xff60441c);rect(g,x+3,y+1,4,4,GRAY);
  bevel(g,x,y+4,10,8,0xffe5ad47,0xfffdeb9e,0xff694e25,1);
  rect(g,x+4,y+6,2,4,0xff57411c);
 }
 void portrait(GuiGraphicsExtractor g,int mx,int my){
  int x=Math.round(originX+35*scale),y=Math.round(originY+28*scale),r=Math.round(originX+107*scale),b=Math.round(originY+185*scale);
  g.enableScissor(x,y,r,b);
  try{
   var pl=Minecraft.getInstance().player;
   boolean shield=pl.getOffhandItem().is(Items.SHIELD)||pl.getMainHandItem().is(Items.SHIELD);
   float cx=(x+r)*.5f,cy=(y+b)*.5f;
   int shift=shield?Math.round(4*scale)*(pl.getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT?1:-1):0;
   float lookX=cx-shift+Math.clamp((mx-cx)*.45f,-43f,43f),lookY=cy+Math.clamp((my-cy)*.39f,-15f,15f);
   InventoryScreen.extractEntityInInventoryFollowsMouse(g,x-shift,y,r-shift,b,Math.max(1,Math.round((shield?40:51)*scale)),0.0625f,lookX,lookY,pl);
  }
  finally {g.disableScissor();}
 }

 void preview(GuiGraphicsExtractor g,Sheet s,Piece a){
  int w=span(a.id(),a.r(),0),h=span(a.id(),a.r(),1);
  boolean pass=fits(s.goods(),s.cols(),s.rows(),a);
  int l=Math.max(0,a.x()),t=Math.max(0,a.y()),r=Math.min(s.cols(),a.x()+w),b=Math.min(s.rows(),a.y()+h);
  if(r<=l||b<=t)return;
  int x=gx(s)+l*K+1,y=gy(s)+t*K+1,dw=(r-l)*K-2,dh=(b-t)*K-2;
  rect(g,x,y,dw,dh,pass?0x5966ffb6:0x80ff5b68);
  int c=pass?AQUA:0xffff7777;
  rect(g,x,y,dw,1,c);rect(g,x,y+dh-1,dw,1,c);rect(g,x,y,1,dh,c);rect(g,x+dw-1,y,1,dh,c);
  if(pass&&drag)g.item(art(a.id()),x+dw/2-8,y+dh/2-8);
 }
 @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float dt){
  var c=Minecraft.getInstance();
  Sheet s=game.sheet;if(s==null||s.session()!=session||c.player==null)return;
  sync(s);scale=Math.min(1.65f,Math.min((width-6f)/W,(height-8f)/H));
  if(scale>1&&scale<1.19f)scale=1;
  originX=Math.round((width-W*scale)/2);originY=Math.round((height-H*scale)/2);
  hoverX=lx(mx);hoverY=ly(my);int x=hoverX,y=hoverY;slotFocus=realAt(x,y);
  if(firstX==-10000){firstX=mx;firstY=my;}
  if(mx!=firstX||my!=firstY||pressed||selected>=0)pointed=true;
  tip=ItemStack.EMPTY;hint="";
  g.fill(0,0,width,height,0x960a0b0f);
  var pose=g.pose();pose.pushMatrix();pose.translate(originX,originY);pose.scale(scale,scale);
  panel(g);left(g,s.active());
  int count=0,sum=0,focus=-1,rotation=0,credit=0;
  for(Piece a:s.goods()){count+=area(a.id());sum+=CampusLab.price(a.id(),a.mark());}
  int tier=s.tier(),cw=CASE_W[tier],ch=CASE_H[tier];
  lock(g,L,18);txt(g,"安全箱",L+13,20,INK);
  txt(g,caseName(tier),L+12,37,0xff664119);
  if(!s.active())button(g,"管理",L,52,43,18,true);
  else{
   int n=0;for(Piece v:s.locked())n+=area(v.id());
   txt(g,n+"/"+(cw*ch),L+12,54,INK);
  }
  for(int j=0;j<ch;j++)for(int i=0;i<cw;i++)bevel(g,sx(s)+i*SK,sy(s)+j*SK,SK,SK,0xff8a785b,0xff5a412b,0xffffefae,1);
  if(vault(s,x,y))hint="拖入保护  ·  F 自动装箱";
  for(Piece v:s.locked()){
   int X=sx(s)+v.x()*SK,Y=sy(s)+v.y()*SK,w=span(v.id(),v.r(),0)*SK,h=span(v.id(),v.r(),1)*SK;
   boolean over=hot(X,Y,w,h);card(g,v.id(),X,Y,w,h,false,over,true);
   if(over){focus=v.id();rotation=v.r();hint="";if(Collections31.uses(v.id(),v.mark())>0)tip=game.recordItem(v.id(),v.mark());}
  }
  center(g,"回收估值",261,19,INK);g.item(COIN,253,32);center(g,""+sum,261,54,0xff654100);
  int cap=s.cols()*s.rows();
  txt(g,packNames[cap/9-1]+"  "+count+"/"+cap,L,87,count>48?0xff932e17:INK);
  button(g,"整理",L+119,82,43,18,!s.goods().isEmpty());
  int x0=gx(s),y0=gy(s);
  for(int j=0;j<s.rows();j++)for(int i=0;i<s.cols();i++)well(g,x0+i*K,y0+j*K,K,K,VOID);
  for(Piece a:s.goods()){
   int X=x0+a.x()*K,Y=y0+a.y()*K,w=span(a.id(),a.r(),0)*K,h=span(a.id(),a.r(),1)*K;
   boolean over=pointed&&hot(X,Y,w,h);card(g,a.id(),X,Y,w,h,a.key()==selected,over,false);
   if(over){focus=a.id();rotation=a.r();credit=CampusLab.tokens(focus,a.mark());if(Collections31.uses(focus,a.mark())>0)tip=game.recordItem(focus,a.mark());}
  }
  Piece chosen=selected(s);
  button(g,"保护 F",L,221,52,19,chosen!=null&&Collections31.canProtect(chosen.id())&&!CampusLab.api(chosen.id())&&chosen.id()!=Vaults.SEALED&&!Vaults.miniature(chosen.id()));
  button(g,chosen!=null&&Collections31.medical(chosen.id())?"治疗":"食用",L+55,221,52,19,chosen!=null&&s.active()&&prizes[chosen.id()].food()>0);
  button(g,s.active()?"卸下 X":"取出 X",L+110,221,52,19,chosen!=null);
  for(int i=0;i<9;i++)slot(g,i+36,L+i*18,HB,18,"",i+36==current());
  g.item(CHEST,OX,8);txt(g,cut(s.origin(),103),OX+20,12,INK);
  int n=s.offers().size(),left=game.searchLeft,total=game.searchTotal;
  var inspection=game.field.status;
  boolean inspecting=inspection!=null && game.boxId==inspection.box() && left==0;
  if(left==0)right(g,inspecting?(inspection.known()+1)+"/"+inspection.total():n+" 件",439,12,INK);
  button(g,"×",445,8,15,15,true);
  well(g,OX,OY,162,RH*ROWCOUNT,0xff717171);
  if(left>0&&total>0){
   int bar=Math.clamp((total-left)*130/total,0,130);
   g.text(font,"正在翻找",OX+81-font.width("正在翻找")/2,OY+97,WHITE,true);
   well(g,OX+15,OY+116,132,9,0xff323232);
   rect(g,OX+16,OY+117,bar,7,0xff589643);rect(g,OX+16,OY+117,bar,4,0xff8bed4f);
  }else if(n==0&&!inspecting){
   String line=!s.active()?"整备区":s.origin().equals("脚边物资")?"附近暂无散落物":"已搜空";
   center(g,line,OX+81,OY+115,WHITE);
  }else{
   int pick=offer(x,y);
   for(int i=0;i<ROWCOUNT;i++){
    int pos=i+scroll,yy=OY+RH*i;if(pos>=n)break;
    Offer o=s.offers().get(pos);int k=o.id();boolean over=pick==pos;
    int color=k<0?WHITE:COLORS[prizes[k].t()],w=n>ROWCOUNT?155:160;
    rect(g,OX+1,yy+1,w,RH-1,over?0xff475b70:0xff34383c);
    rect(g,OX+1,yy+1,3,RH-1,color);
    artAt(g,o.stack(),OX+6,yy+5,20);
    if(o.stack().getCount()>1)g.itemDecorations(font,o.stack(),OX+10,yy+9);
    String label=k<0?"快捷栏":dims(k,0);
    int vx=OX+w-5;
    txt(g,cut(o.name(),vx-OX-34-font.width(label)),OX+31,yy+5,color);
    right(g,label,vx,yy+5,0xffcfdae4);
    int units=CampusLab.tokens(o.stack());
    String category=units>0?TokenCurve.digits(units)+" T":k<0?"普通补给":prizes[k].group();
    txt(g,category,OX+31,yy+17,0xffb6c2cc);
    right(g,k<0?"单击收取":k==32?"限本局":CampusLab.price(o.stack())+" 币",vx,yy+17,0xffefe5c4);
    if(over){if(k<0)tip=o.stack();else{focus=k;rotation=0;credit=units;}}
   }
   if(n>ROWCOUNT){
    int h=RH*ROWCOUNT-2,sz=Math.max(8,h*ROWCOUNT/n);
    bevel(g,OX+157,OY+1+scroll*(h-sz)/(n-ROWCOUNT),4,sz,GRAY,WHITE,INK,1);
   }
  }
  if(inspecting && n-scroll<ROWCOUNT){
   int lineY=OY+Math.clamp(n-scroll,0,ROWCOUNT-1)*RH;
   rect(g,OX+1,lineY+1,160,RH-1,0xff243344);
   int a=Math.max(0,inspection.elapsed()), t=Math.max(1,inspection.duration());
   for(int j=0;j<10;j++){
    double angle=(j*36-90)*Math.PI/180;
    rect(g,OX+15+(int)(8*Math.cos(angle)),lineY+14+(int)(8*Math.sin(angle)),3,3,
         j*t<=10*a?0xffffcd71:0xff496582);
   }
   txt(g,"鉴定中",OX+31,lineY+6,0xffffe7ac);
   rect(g,OX+31,lineY+21,120,2,0xff45607d);
   rect(g,OX+31,lineY+21,120*a/t,2,0xff7dcdec);
  }
  int item=held(s);
  if(item>=0){
   if(grid(s,x,y)){
    Piece target=position(s,x,y);
    if(drag||incoming!=null||chosen==null||target.x()!=chosen.x()||target.y()!=chosen.y()||target.r()!=chosen.r())preview(g,s,target);
   }
   if(drag||incoming!=null){focus=item;rotation=rotate;credit=incoming!=null?CampusLab.tokens(incoming.stack()):chosen==null?0:CampusLab.tokens(item,chosen.mark());}
  }
  pose.popMatrix();
  portrait(g,mx,my);
  if(messageTime>0&&!message.isBlank()){
   int tw=font.width(message),Y=Math.min(height-14,Math.round(originY+H*scale+4));
   rect(g,(width-tw)/2-4,Y-2,tw+8,13,0xed151324);center(g,message,width/2,Y,message.startsWith("✓")?AQUA:SUN);
  }
  if(carrying()||drag&&item>=0&&!grid(s,x,y)){
   ItemStack it=carrying()?c.player.inventoryMenu.getCarried():art(item);
   g.nextStratum();g.item(it,mx-8,my-8);g.itemDecorations(font,it,mx-8,my-8);
  }else if(pointed&&!drag&&!pressed){
   if(!tip.isEmpty())g.setTooltipForNextFrame(font,tip,mx,my);
   else if(!hint.isEmpty())g.setTooltipForNextFrame(Component.literal(hint),mx,my);
   else if(focus>=0){
    var q=prizes[focus];int d=area(focus);
    g.setComponentTooltipForNextFrame(font,List.of(text(q.name(),COLORS[q.t()]&0xffffff),
     text(q.group()+"  ·  "+q.tier()+"  ·  "+dims(focus,rotation),0xcad9df),
     text(focus==Vaults.SEALED?"内容未知  ·  占九格":credit>0?TokenCurve.label(credit)+"   "+TokenCurve.price(credit)+" 币":focus==CampusLab.MEDAL?"荣誉纪念":focus==32?"仅限本局":q.price()+" 币   "+Math.round((float)q.price()/d)+" 币/格",0xffd369),
     text(focus==Vaults.SEALED?"成功撤离后拆封  ·  X 卸下":Vaults.miniature(focus)?"带回后可在公寓陈列":CampusLab.api(focus)?"需随身撤离  ·  局外投入工作站":vault(s,x,y)?"单击取出":hot(OX,OY,162,ROWCOUNT*RH)?"单击收取   拖动放置":"R 旋转   F 保护   X "+(s.active()?"卸下":"取出"),0x9cabb5)),mx,my);
   }
  }
 }
}
