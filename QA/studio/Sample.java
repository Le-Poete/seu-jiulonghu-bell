package campusvalidation;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.*;
@Mod("localverify")
public class Sample{
 int ticks,world;
 public Sample(){NeoForge.EVENT_BUS.addListener(this::check);}
 boolean editor(Minecraft c){return c.gui.screen()!=null&&c.gui.screen().getClass().getSimpleName().equals("StudioScreen");}
 void click(Minecraft c,int x,int y){
    if(!editor(c))return;
    var screen=c.gui.screen();float k=Math.max(.1f,Math.min(1.8f,Math.min((screen.width-8f)/520,(screen.height-8f)/294)));
    var event=new MouseButtonEvent(screen.width*.5+(x-260)*k,screen.height*.5+(y-147)*k,new MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0));
    screen.mouseClicked(event,false);screen.mouseReleased(event);
 }
 void check(ClientTickEvent.Post event){
  Minecraft c=Minecraft.getInstance();ticks++;
  if(c.player!=null)world++;
  if(ticks>2200||world>194){if(c.level!=null)c.disconnectWithSavingScreen();c.stop();return;}
  if(c.player==null)return;
  if(world==94){
   var ms=c.getSingleplayerServer();
   ms.execute(()->{
      var badge=ms.getAdvancements().get(net.minecraft.resources.Identifier.parse("seuraid:studio/"+System.getProperty("seu.sample")));
      System.out.println("SAMPLE registered="+(badge!=null));
   });
   c.getConnection().sendCommand("jl dev");
  }
  if(world==135){System.out.println("SAMPLE editor="+editor(c));click(c,38,275);}
 }
}
