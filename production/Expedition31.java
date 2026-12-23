package seu;

import static seu.Bell.*;
import static seu.Collections31.itemId;
import java.io.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.effect.*;
import seu.v2.ContainerCore;
import seu.v2.ContainerCore.*;
import seu.v2.GridInventory;
import seu.v2.ItemCatalog.Provenance;

/** A new search itinerary reuses the physical anchors of the original world. */
final class Expedition31 {
    static final int BASE=20000, TRACK=105, ROOM=110;
    record Site(String id,int x,int y,int z,String family,String roomId,String roomName,
                boolean lockedRoom,boolean mandatory,String source){
        Pin pin(){return new Pin(x,y,z,roomName,family);}
        int index(){return Integer.parseInt(source.substring(source.indexOf(':')+1));}
        int anchor(){
            int i=index();
            if(source.startsWith("vault:"))return Vaults.BASE+i;
            if(source.startsWith("laptop:"))return CampusLab.OFFSET+i;
            if(source.startsWith("loose:"))return -1-i;
            return i;
        }
    }
    record Sites(Site[] sites){}
    record Rooms(KeycardRoomDef[] rooms){}
    static final Site[] sites=data("container_sites",Sites.class).sites();
    static final KeycardRoomDef[] rooms=data("keycard_rooms",Rooms.class).rooms();
    static final Map<BlockPos,Integer> positions=new HashMap<>();
    static final List<Integer> lockers=new ArrayList<>();
    static {
        for(int n=0;n<sites.length;n++){
            Site a=sites[n];BlockPos pos=a.pin().pos();
            if(positions.put(pos,n)!=null)throw new IllegalStateException("Duplicate site "+a.id());
            if(Vaults.valid(a.anchor())&&Vaults.tall(Vaults.site(a.anchor()).type()))positions.put(pos.above(),n);
            if("locker13".equals(a.family()))lockers.add(n);
        }
    }
    final Bell b;
    final ContainerCore core;
    record Inspection(int box,int known,int total,int elapsed,int duration){}
    volatile Inspection status;
    Expedition31(Collections31 gallery){
        b=gallery.b;
        try(var f=Collections31.resource("containers");var r=Collections31.resource("keycard_rooms")){
            core=new ContainerCore(Collections31.catalog,f,r);
        } catch(IOException e){throw new UncheckedIOException(e);}
    }
    static boolean valid(int k){return k>=BASE&&k<BASE+sites.length;}
    static Pin room(int i){
        var r=rooms[i];int[] p=r.center();
        return new Pin(p[0],p[1],p[2],r.roomName(),r.roomId());
    }
    boolean active(){return b.s!=null && b.s.active && b.s.gallery31.enabled;}
    void attach(){status=null;core.restore(active()?b.s.gallery31.raid:null);}
    void begin(){
        core.resetRaid();status=null;
        var s=b.s;var progress=s.gallery31;
        progress.lightUntil=progress.sprintUntil=0;
        progress.locker=-1;
        if(!active())return;
        int beacon=itemId("pass_locker13_beacon");
        boolean carried=b.count(beacon)>0;
        if(carried)b.take(beacon);
        if(b.random.nextInt(100)<(carried?75:12))progress.locker=lockers.get(b.random.nextInt(lockers.size()));
        for(int i=0;i<sites.length;i++){
            Site a=sites[i];int k=a.anchor();
            if(Vaults.valid(k)){
                if(a.family().equals("locker13")&&progress.locker!=i){s.vaults.placed.remove(k);continue;}
                if(a.mandatory() || a.family().equals("locker13") || !a.roomId().equals("corridor"))
                    s.vaults.placed.computeIfAbsent(k,unused->new Vaults.Box());
            }else if(k>=CampusLab.OFFSET && (a.mandatory()||!a.family().equals("server")))
                b.lab.state().disks.putIfAbsent(k,new int[0]);
        }
    }
    boolean rolled(Site a){
        int k=a.anchor();
        if(k<0)return b.s.ground[-1-k]>=0;
        if(Vaults.valid(k))return b.s.vaults.placed.containsKey(k)&&!b.s.vaults.placed.get(k).packed;
        return k<CampusLab.OFFSET||b.lab.state().disks.containsKey(k);
    }
    boolean visible(Site a){
        if(!active()||!rolled(a))return false;
        int k=a.anchor();
        if(Vaults.valid(k))return b.vaults.exists(k);
        if(k>=CampusLab.OFFSET)return b.lab.exists(k);
        var pos=a.pin().pos();
        if(!b.w.hasChunkAt(pos))return false;
        var state=b.w.getBlockState(pos);
        return k<0?state.is(DROP.get()):state.getBlock() instanceof CampusCase;
    }
    int find(BlockPos pos){
        if(!active())return -1;
        Integer i=positions.get(pos);
        // Every route retains the original guaranteed starting meal.
        if(i==null||sites[i].id().startsWith("loose_start_")||!visible(sites[i]))return -1;
        return i;
    }
    Pin nearest(){
        double distance=Double.MAX_VALUE;
        Pin found=null;
        for(Site a:sites){
            if(a.anchor()<0 || b.s.searched.contains(a.anchor()) || !rolled(a) || a.family().equals("locker13"))continue;
            if(a.lockedRoom()&&!core.isRoomUnlocked(a.roomId())&&card(a.roomId())==null)continue;
            Pin pin=a.pin();double d=pin.d(b.p);
            if(d<distance&&(!b.close(pin,57)||visible(a))){
                distance=d;found=new Pin(a.x(),a.y(),a.z(),core.family(a.family()).name(),a.family());
            }
        }
        return found;
    }
    void rooms(){
        var inv=new SimpleContainer(54);
        for(int i=0;i<rooms.length;i++){
            var room=rooms[i];var a=room(i);
            var holder=card(room.roomId());var def=Collections31.catalog.require(room.keycardKey());
            int left=holder==null?0:Collections31.uses(holder.id(),holder.mark());
            boolean used=core.isRoomUnlocked(room.roomId());
            inv.setItem(11+i%5+9*(i/5)*2,named(prize(itemId(def.key()),1),room.roomName(),used?GREEN:left>0?GOLD:GRAY,
                used?"本局已刷卡":def.name()+"   "+left+" / "+def.maxUses(),(int)a.d(b.p)+" 格   ·   点击追踪",
                "到达后潜行右键带标识的容器"));
        }
        b.board("十间密室",inv,(slot,btn)->{
            if(slot==45)b.queue=0;
            for(int i=0;i<rooms.length;i++)if(slot==11+i%5+9*(i/5)*2)b.track(ROOM+i);
        });
    }
    Piece card(String room){
        int id=itemId(core.keycardRoom(room).keycardKey());
        for(Piece a:b.s.cargo)if(a.id()==id)return a;
        for(Piece a:b.secured())if(a.id()==id)return a;
        return null;
    }
    boolean swipe(Site a){
        if(!a.lockedRoom()||core.isRoomUnlocked(a.roomId()))return true;
        var key=core.keycardRoom(a.roomId()).keycardKey();
        var piece=card(a.roomId());
        if(piece==null||!b.p.isShiftKeyDown()){
            b.notice("需要"+Collections31.catalog.require(key).name()+"  ·  潜行右键刷卡");return false;
        }
        int left=Collections31.uses(piece.id(),piece.mark());
        var inventory=new GridInventory(Collections31.catalog,2,2);
        var c=inventory.autoPlace(key,left,null);
        if(!core.unlockRoom(a.roomId(),inventory,null))return false;
        int after=inventory.findByUid(c.uid())==null?0:inventory.findByUid(c.uid()).usesLeft();
        Mark mark=piece.mark()==null?b.stamp(piece.id()):piece.mark();
        Mark changed=new Mark(mark.serial(),mark.source(),mark.round(),0,after,mark.mode(),mark.seconds());
        int index=-1;
        for(int i=0;i<b.s.cargo.size();i++)if(b.s.cargo.get(i)==piece){index=i;break;}
        if(index>=0){
            if(after==0)b.s.cargo.remove(index);
            else b.s.cargo.set(index,new Piece(piece.key(),piece.id(),piece.x(),piece.y(),piece.r(),changed));
        }else if(after==0)b.emptySafe(piece.key());
        else b.s.origins[piece.key()]=changed;
        b.say(a.roomName()+"  ·  本局已开放    剩余 "+after+" 次",GREEN);
        b.ding("block.iron_door.open");b.save();
        return true;
    }
    String label(int box){return core.family(sites[box-BASE].family()).name();}
    String hint(int n){
        Site a=sites[n];var f=core.family(a.family());
        if(a.lockedRoom()&&!core.isRoomUnlocked(a.roomId())){
            String need=core.keycardRoom(a.roomId()).keycardKey();
            return a.roomName()+"  ·  "+(card(a.roomId())==null?"需要"+Collections31.catalog.require(need).name():"潜行右键刷卡");
        }
        var box=core.container(a.id());
        if(box!=null&&box.slots.stream().allMatch(v->v.taken))return f.name()+"   ·   已取空";
        if(f.openMode().equals("INSTANT")){
            var d=Collections31.catalog.require(spawn(a).slots.getFirst().itemKey);
            return d.name()+"  ·  "+d.width()+"×"+d.height()+"   右键拾取";
        }
        if(box!=null && box.nextUnrevealedIndex()>0)return f.name()+"  ·  继续鉴定 "+box.nextUnrevealedIndex()+"/"+box.slots.size();
        return f.name()+(b.s.searched.contains(a.anchor())?"   ·   查看余物":f.allowPack3x3()?"   ·   潜行右键整箱带走":"   ·   右键鉴定");
    }
    ContainerInstance spawn(Site a){
        return core.spawn(a.id(),a.family(),a.roomId(),a.roomName(),a.lockedRoom(),b.s.round,b.s.mode,b.random);
    }
    Mark mark(SlotItem v,Site a){
        var m=v.provenance;
        if(m==null)return null;
        return new Mark(m.serial(),a.roomName(),b.s.round,m.tokens(),v.usesLeft,b.s.mode,Math.max(0,(24000-b.s.elapsed)/20));
    }
    boolean interact(BlockPos pos){
        int i=find(pos);if(i<0)return false;
        Site a=sites[i];int k=a.anchor();
        if(b.inspect>=0||b.sheet!=null||b.s.wait>0||a.pin().d(b.p)>7)return true;
        boolean first=a.lockedRoom()&&!core.isRoomUnlocked(a.roomId());
        if(!swipe(a))return true;
        var box=spawn(a);var f=core.family(a.family());
        if(box.packed)return true;
        if(f.openMode().equals("INSTANT")){
            SlotItem v=box.slots.getFirst();int id=itemId(v.itemKey);
            if(v.taken){b.notice("这里已取空");return true;}
            if(!b.stow(id,mark(v,a))){b.notice("整理行囊后再拿取");return true;}
            v.taken=true;b.s.taken++;
            if(k<0){
                b.s.ground[-1-k]=-1;
                b.w.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
            }else b.s.searched.add(k);
            b.ding("entity.item.pickup");b.notice("已拾取  "+prizes[id].name());b.save();return true;
        }
        if(f.allowPack3x3() && !first && b.p.isShiftKeyDown() && !box.lockOpened){
            var mark=new Mark(box.crateSerial,a.roomName(),b.s.round);
            if(!b.stow(Vaults.SEALED,mark)){b.notice("需要连续 3×3 空位");return true;}
            var tmp=new GridInventory(Collections31.catalog,3,3);
            if(core.packCrate(a.id(),tmp,b.s.round,b.s.mode)==null){
                b.s.cargo.removeLast();return true;
            }
            b.s.searched.add(k);
            if(Vaults.valid(k)){b.s.vaults.placed.get(k).packed=true;b.vaults.remove(k);}
            b.say("封存箱占用九格，成功撤离后拆封。",GOLD);b.ding("block.piston.contract");b.save();return true;
        }
        var session=core.beginSearch(a.id());if(session==null)return true;
        var container=new SimpleContainer(box.slots.size()){
            @Override public ItemStack removeItem(int slot,int count){
                var v=super.removeItem(slot,count);
                if(!v.isEmpty())box.slots.get(slot).taken=true;
                return v;
            }
        };
        for(int j=0;j<box.slots.size();j++){
            var v=box.slots.get(j);
            if(v.revealed&&!v.taken)container.setItem(j,b.recordItem(itemId(v.itemKey),mark(v,a)));
        }
        b.showPack(BASE+i,container);
        b.searchLeft=b.searchTotal=session.lockTicksRemaining;
        updateStatus(session,box);
        b.ding("block.barrel.open");b.save();return true;
    }
    void updateStatus(SearchSession s,ContainerInstance box){
        status=s.currentRevealSlot<0?null:new Inspection(b.boxId,s.currentRevealSlot,box.slots.size(),s.revealElapsedMs,s.revealTargetMs);
    }
    void close(){core.interruptSearch();status=null;}
    void tick(){
        if(!active())return;
        if(b.s.elapsed%300==0 && b.count(Vaults.SEALED)>0){
            b.ding("block.note_block.didgeridoo");b.notice("封箱发出一阵低鸣");
            attract(b.p.blockPosition(),18);
        }
        var session=core.session();
        if(session==null||!valid(b.boxId)||b.browse==null)return;
        Site a=sites[b.boxId-BASE];var box=core.container(a.id());
        if(box==null||!visible(a)||!a.id().equals(session.siteId)){b.closePack();return;}
        boolean locking=session.isLocking();
        if(core.tickLock()){
            attract(a.pin().pos(),core.family(a.family()).alertRadius());
            b.ding("block.anvil.land");b.say("走廊里传来脚步声。",GOLD);
            if(a.family().equals("locker13")&&b.s.elapsed>=b.s.gallery31.lightUntil)
                b.p.addEffect(new MobEffectInstance(MobEffects.DARKNESS,80,0,false,false));
            b.save();
        }
        if(locking){
            b.searchLeft=session.lockTicksRemaining;
            if(b.searchLeft>0)return;
            b.ding("block.iron_trapdoor.open");
        }
        var event=core.tickReveal(b.s.slots[2]==8?80:50);
        updateStatus(session,box);
        if(event==null)return;
        var v=box.slots.get(event.slotIndex());
        b.browse.setItem(event.slotIndex(),b.recordItem(itemId(v.itemKey),mark(v,a)));
        if(box.nextUnrevealedIndex()<0)b.s.searched.add(a.anchor());
        b.ding(event.tier()>=5?"ui.toast.challenge_complete":event.tier()==4?"block.bell.use":"block.note_block.hat");
        b.refresh(event.tier()>=4?prizes[itemId(v.itemKey)].name():"");
        b.save();
    }
    void attract(BlockPos pos,int radius){
        for(var m:b.w.getEntitiesOfClass(Mob.class,new AABB(pos).inflate(radius)))
            if(m.entityTags().contains("jl.mob")&&m.isAlive())m.setTarget(b.p);
    }
    boolean packed(Mark mark){
        if(mark==null)return false;
        for(var site:sites){
            var box=core.container(site.id());
            if(box!=null&&box.packed&&box.crateSerial.equals(mark.serial()))return true;
        }
        return false;
    }
    void unseal(){
        for(Piece piece:new ArrayList<>(b.s.cargo)){
            if(piece.id()!=Vaults.SEALED||!packed(piece.mark()))continue;
            var m=piece.mark();var tmp=new GridInventory(Collections31.catalog,3,3);
            tmp.autoPlace("part_sealed_crate",0,new Provenance(m.serial(),m.source(),m.round(),b.s.mode,0,0,""));
            var delivery=core.unsealAllOnExtract(tmp);
            if(delivery.isEmpty())continue;
            b.s.cargo.remove(piece);b.s.vaults.packedOut++;
            for(var v:delivery){
                int id=itemId(v.itemKey);var p=v.provenance;
                var origin=p==null?null:new Mark(p.serial(),p.source(),p.round(),p.tokens(),v.usesLeft,p.mode(),b.remaining);
                if(!b.p.getInventory().add(b.recordItem(id,origin))){
                    b.s.vaults.delivery.add(new Vaults.Parcel(id,origin));b.vaults.overflow.add(id);
                }
            }
            b.say("科研箱已拆封  ·  "+delivery.size()+" 件",GOLD);
        }
    }
}
