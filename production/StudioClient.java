package seu;

import com.google.gson.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;
import static com.mojang.blaze3d.platform.InputConstants.*;

/** Client controls send intents. Coordinates, membership, prices and releases are checked by the server. */
final class StudioClient {
    static boolean editing;
    static void install(){
        var bus=NeoForge.EVENT_BUS;
        bus.addListener(StudioClient::interact);bus.addListener(StudioClient::key);bus.addListener(StudioClient::reset);
    }
    static void reset(ClientPlayerNetworkEvent.LoggingOut e){editing=false;}
    static void send(JsonObject data){
        if(Minecraft.getInstance().getConnection()!=null)
            ClientPacketDistributor.sendToServer(new StudioWire.Action(Bell.gson.toJson(data)));
    }
    static void action(String act){
        var o=new JsonObject();o.addProperty("action",act);send(o);
    }
    static void receive(String json){
        var o=JsonParser.parseString(json).getAsJsonObject();
        editing=o.get("editing").getAsBoolean();
        if(o.has("point"))StudioScreen.open(o,StudioClient::send);
    }
    static void interact(InputEvent.InteractionKeyMappingTriggered e){
        if(!editing||Minecraft.getInstance().gui.screen()!=null)return;
        if(e.isUseItem()||e.isAttack()){
            e.setCanceled(true);e.setSwingHand(false);
            if(e.isUseItem()&&e.getHand()==InteractionHand.MAIN_HAND)action("use");
        }
    }
    static void key(InputEvent.Key e){
        if(!editing||e.getAction()!=1||Minecraft.getInstance().gui.screen()!=null)return;
        if(e.getKey()==KEY_J)action("open");
        if(e.getKey()==KEY_G)action("check");
    }
}
