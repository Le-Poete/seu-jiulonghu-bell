package campusvalidation;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerInput;
@Mod("localverify")
public class Check{
 int ticks,world;
 public Check(){NeoForge.EVENT_BUS.addListener(this::check);}
 void check(ClientTickEvent.Post event){
  Minecraft c=Minecraft.getInstance();ticks++;
  if(c.player!=null)world++;
  if(ticks>1600||world>310){if(c.level!=null)c.disconnectWithSavingScreen();c.stop();return;}
  if(c.player==null)return;
  var h=c.player.containerMenu;
  if(world==50||world==136||world==241){c.player.getInventory().setSelectedSlot(0);c.gameMode.useItem(c.player,InteractionHand.MAIN_HAND);}
  if(world==73||world==162||world==272){
   int j=world==162?15:25;
   if(h==c.player.inventoryMenu){System.out.println("BAD no menu");return;}
   System.out.println("RELEASE "+h.getSlot(j).getItem().getHoverName().getString());
   c.gameMode.handleContainerInput(h.containerId,j,0,ContainerInput.PICKUP,c.player);
  }
  if(world==106){
   var ui=c.gui.screen();System.out.println("RELEASE status "+h.getSlot(33).getItem().getHoverName().getString());
   if(ui!=null)ui.onClose();
  }
  if(world==226)System.out.println("RELEASE raid "+c.player.position()+" "+c.gui.screen()+" chapter="+(c.player.getY()>60));
 }
}
