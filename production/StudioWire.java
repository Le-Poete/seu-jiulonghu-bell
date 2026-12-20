package seu;

import com.google.gson.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

final class StudioWire {
    record Action(String json) implements CustomPacketPayload {
        static final Type<Action> ID=new Type<>(Bell.key("seuraid:edit_action"));
        public Type<Action> type(){return ID;}
    }
    record Page(String json) implements CustomPacketPayload {
        static final Type<Page> ID=new Type<>(Bell.key("seuraid:edit_state"));
        public Type<Page> type(){return ID;}
    }
    static void register(RegisterPayloadHandlersEvent event){
        var r=event.registrar("3.0.1");
        r.playToServer(Action.ID,ByteBufCodecs.stringUtf8(4096).map(Action::new,Action::json),(a,ctx)->{
            if(ctx.player() instanceof ServerPlayer p)Bell.instance.studio.receive(p,a.json());
        });
        r.playToClient(Page.ID,ByteBufCodecs.stringUtf8(240000).map(Page::new,Page::json),
            (a,ctx)->StudioClient.receive(a.json()));
    }
    static void send(ServerPlayer p,JsonObject o){
        PacketDistributor.sendToPlayer(p,new Page(Bell.gson.toJson(o)));
    }
}
