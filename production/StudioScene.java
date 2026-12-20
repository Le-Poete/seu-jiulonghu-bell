package seu;

import static seu.Bell.*;
import seu.StudioLedger.Entry;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.nbt.*;
import net.minecraft.util.ProblemReporter;

/** The projections are sent to one connection. No authoring entity is saved in campus chunks. */
final class StudioScene {
    record Projection(int entityId,Entry entry,int stage){}
    private final Map<String,Projection> shown=new HashMap<>();
    private static final Set<BlockPos> furniture=new HashSet<>();
    static { for(Pin a:indoors)furniture.add(a.pos()); }
    static BlockPos loc(Entry e){return new BlockPos(e.x(),e.y(),e.z());}
    static Pin pin(Entry e){return new Pin(e.x(),e.y(),e.z(),e.title(),"studio");}
    static int type(Entry e){return Arrays.asList(Vaults.IDS).indexOf(e.kind());}
    static Vec3 center(Entry e){return Vec3.atBottomCenterOf(loc(e)).add(0,Vaults.tall(type(e))?.86:.35,0);}
    static double distance(ServerPlayer p,Entry e){return center(e).distanceTo(p.getEyePosition());}
    static boolean reserved(BlockPos a){
        return boxes.containsKey(a)||ground.containsKey(a)||furniture.contains(a)||Vaults.keys.containsKey(a)||CampusLab.keys.containsKey(a);
    }
    static boolean free(ServerPlayer p,BlockPos a){
        var w=p.level();
        return w.isInWorldBounds(a)&&w.getWorldBorder().isWithinBounds(a)&&w.hasChunkAt(a)
            &&w.isEmptyBlock(a)&&!reserved(a);
    }
    static boolean suitable(ServerPlayer p,Entry e){
        var a=loc(e);
        if(!free(p,a)||p.level().isEmptyBlock(a.below()))return false;
        if(!Vaults.tall(type(e)))return true;
        var front=a.relative(Direction.valueOf(e.face().toUpperCase(Locale.ROOT)));
        return free(p,a.above())&&free(p,front)&&free(p,front.above());
    }
    static Entry find(ServerPlayer p,Collection<Entry> entries,double range){
        Vec3 eye=p.getEyePosition(),end=p.pick(range,1f,false).getLocation();
        Entry found=null;double best=Double.MAX_VALUE;
        for(Entry a:entries){
            if(distance(p,a)>range+2)continue;
            var pos=loc(a);
            var box=new AABB(pos.getX()+.035,pos.getY(),pos.getZ()+.035,pos.getX()+.965,
                pos.getY()+(Vaults.tall(type(a))?1.92:.83),pos.getZ()+.965);
            var ray=box.clip(eye,end);
            if(ray.isEmpty())continue;
            double d=ray.get().distanceToSqr(eye);
            if(d<best){found=a;best=d;}
        }
        return found;
    }
    static BlockPos aim(ServerPlayer p){
        if(p.pick(8,1,false) instanceof BlockHitResult h && h.getType()==HitResult.Type.BLOCK)
            return h.getBlockPos().above();
        return p.blockPosition().relative(p.getDirection(),2);
    }
    static Entry relocate(Entry a,BlockPos pos,String id,String dir){
        return new Entry(id,pos.getX(),pos.getY(),pos.getZ(),dir,a.kind(),a.item(),a.chance(),
                a.title(),a.text(),a.speaker(),a.reward(),a.goal(),a.prev(),a.badge(),a.detail(),a.quiet(),a.hidden());
    }
    static Entry template(ServerPlayer p){
        var a=aim(p);
        return new Entry(newId(),a.getX(),a.getY(),a.getZ(),p.getDirection().getOpposite().getName(),
            "dispatch",295,100,"差一分","教室里还留着一份没领走的答卷。请搜查我标出的那只文件箱，把答卷带回来。","小满",800,
            "extract","","一分也不能少","全程零击杀，成功带出指定答卷。",true,true);
    }
    static String newId(){return UUID.randomUUID().toString().replace("-","");}
    void reset(){shown.clear();}
    void clear(ServerPlayer p){
        if(!shown.isEmpty())p.connection.send(new ClientboundRemoveEntitiesPacket(shown.values().stream().mapToInt(Projection::entityId).toArray()));
        shown.clear();
    }
    void update(ServerPlayer p,Collection<Entry> entries,Set<String> searched,Set<String> taken){
        var keep=new HashSet<String>();
        for(Entry e:entries){
            int type=type(e);
            if(distance(p,e)>50 || type<0&&taken.contains(e.id()) || !p.level().hasChunkAt(loc(e)))continue;
            if(!p.level().isEmptyBlock(loc(e)))continue;
            keep.add(e.id());int stage=searched.contains(e.id())?3:0;
            var old=shown.get(e.id());
            if(old!=null&&old.entry().equals(e)&&old.stage()==stage)continue;
            if(old!=null)p.connection.send(new ClientboundRemoveEntitiesPacket(old.entityId()));
            int id=spawn(p,e,stage);
            shown.put(e.id(),new Projection(id,e,stage));
        }
        shown.entrySet().removeIf(x->{
            if(keep.contains(x.getKey()))return false;
            p.connection.send(new ClientboundRemoveEntitiesPacket(x.getValue().entityId()));return true;
        });
    }
    static Display model(ServerPlayer p,Entry e,int stage){
        int type=type(e);var w=p.level();Display d;
        CompoundTag n=new CompoundTag();
        if(type>=0||e.item()<118){
            d=new Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY,w);
            BlockState s=type<0?DROP.get().defaultBlockState().setValue(SAMPLE,e.item()):
                VAULTS.get(type).get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING,
                    Direction.valueOf(e.face().toUpperCase(Locale.ROOT))).setValue(Vaults.STAGE,stage);
            n.put("block_state",BlockState.CODEC.encodeStart(NbtOps.INSTANCE,s).getOrThrow());
        }else{
            d=new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY,w);
            n.put("item",ItemStack.CODEC.encodeStart(w.registryAccess().createSerializationContext(NbtOps.INSTANCE),prize(e.item(),1)).getOrThrow());
            n.putString("billboard","vertical");n.putString("item_display","ground");
        }
        d.load(TagValueInput.create(ProblemReporter.DISCARDING,w.registryAccess(),n));
        if(d instanceof Display.ItemDisplay)d.setPos(e.x()+.5,e.y()+.25,e.z()+.5);
        else d.setPos(e.x(),e.y(),e.z());
        return d;
    }
    private static int spawn(ServerPlayer p,Entry e,int stage){
        Display d=model(p,e,stage);
        p.connection.send(new ClientboundAddEntityPacket(d.getId(),d.getUUID(),d.getX(),d.getY(),d.getZ(),0,0,d.getType(),0,Vec3.ZERO,0));
        var values=d.getEntityData().getNonDefaultValues();
        if(values!=null)p.connection.send(new ClientboundSetEntityDataPacket(d.getId(),values));
        return d.getId();
    }
}
