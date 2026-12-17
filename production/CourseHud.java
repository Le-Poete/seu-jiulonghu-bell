package seu;
import static com.mojang.blaze3d.platform.InputConstants.*;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.common.NeoForge;
final class CourseHud {
 static void install(){
  NeoForge.EVENT_BUS.addListener(CourseHud::key);
  NeoForge.EVENT_BUS.addListener(CourseHud::draw);
 }
 static void key(InputEvent.Key e){
  if(e.getAction()!=1||e.getKey()!=KEY_Z||CargoPanel.bound(e))return;
  var c=Minecraft.getInstance();var b=Bell.instance;
  if(b!=null&&c.player!=null&&c.gui.screen()==null&&c.getSingleplayerServer()!=null&&b.server==c.getSingleplayerServer())b.skillKey();
 }
 static void draw(RenderGuiEvent.Post ev){
  var c=Minecraft.getInstance();var b=Bell.instance;if(b==null||c.player==null||c.gui.hud.isHidden()||c.gui.screen()!=null||c.getSingleplayerServer()==null||c.getSingleplayerServer()!=b.server)return;
  var m=b.meter;if(m==null)return;var g=ev.getGuiGraphics();int w=g.guiWidth(),h=g.guiHeight();var f=c.font;
  g.nextStratum();
  int y=7,ink=m.left()==0?0xff8ce7c3:0xffb8cbdb;
  String status="Z  "+m.skill()+(m.left()==0?"":" "+((m.left()+19)/20)+"s")+"   "+m.mood();
  String line="Lv."+m.lv()+"   专注 "+m.focus()+(m.next()>0?"  差"+m.next():"");
  String passive=m.passive()+(m.passive().equals("余音")?"  "+m.stack()+"/3":m.proc()==0?"  就绪":"  "+((m.proc()+19)/20)+"s");
  int width=Math.max(f.width(status),Math.max(f.width(line),f.width(passive)))+12;
  if(w<435) y=h/3;
  g.fill(6,y,width+6,y+41,0xb6071b30);
  g.text(f,status,12,y+4,ink,false);g.text(f,line,12,y+16,0xffffd58d,false);
  g.text(f,passive,12,y+27,0xffb0c6d8,false);
  g.fill(6,y+39,6+(m.total()==0?width:width*(m.total()-m.left())/m.total()),y+41,ink);
  if(m.tip().isEmpty())return;
  int len=f.width(m.tip())+16,x=(w-len)/2;int top=Math.max(43,h/5);
  g.fill(x,top,x+len,top+20,0xe4081d34);g.text(f,m.tip(),x+8,top+5,0xfffff4d5,false);
  g.fill(x,top+18,x+len*m.bar()/100,top+20,0xff000000|m.tint());
 }
}
