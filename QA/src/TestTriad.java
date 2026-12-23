package seu;

import static seu.Bell.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import noobanidus.mods.lootr.common.api.data.ILootrContainerInstance;

/** Disposable 3.3 client only. Inject new TestTriad() into the test copy of Bell. */
public final class TestTriad {
    static final int OLD_ROOMS=60, OLD_BOXES=850;
    static final double[][] SHOTS={
        {336,76,450, 336,86,511},
        {365,72,454, 388,78,503},
        {-579,87,46, -591,83,7},
        {336,71,501, 336,76,531},
        {-595,66,18, -645,70,18}
    };
    int ticks,world,step,checks,until,route,anchor=1,samples,box=-1,goods=-1;
    volatile int next=100;
    volatile boolean end,busy;
    Quest quest;
    public TestTriad(){NeoForge.EVENT_BUS.addListener(this::client);}
    void test(boolean ok,String name){
        if(!ok)throw new AssertionError(name);
        System.out.println("TRIAD OK "+name);
        checks++;
    }
    void photo(Bell b,double[] a){
        double dx=a[3]-a[0],dy=a[4]-a[1]-1.62,dz=a[5]-a[2];
        b.p.setNoGravity(true);
        b.p.teleportTo(b.w,a[0]+.5,a[1],a[2]+.5,Set.of(),
            (float)Math.toDegrees(Math.atan2(-dx,dz)),
            (float)-Math.toDegrees(Math.atan2(dy,Math.hypot(dx,dz))),false);
        b.p.setDeltaMovement(0,0,0);b.p.fallDistance=0;
    }
    static boolean stand(Bell b,BlockPos p){
        return b.w.getBlockState(p).getCollisionShape(b.w,p).isEmpty()
            && b.w.getBlockState(p.above()).getCollisionShape(b.w,p.above()).isEmpty()
            && !b.w.getBlockState(p.below()).getCollisionShape(b.w,p.below()).isEmpty();
    }
    static Pin nearby(Bell b,Pin r){
        for(int radius=0;radius<=3;radius++)
            for(int dy:new int[]{0,-1,1})
                for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++){
                    var p=r.pos().offset(x,dy,z);
                    if(stand(b,p))return new Pin(p.getX(),p.getY(),p.getZ(),r.name(),r.kind());
                }
        throw new AssertionError("No floor at "+r);
    }
    // Check the full width of a player along each segment, not only at its two ends.
    void sweep(Bell b){
        int[][] line=map.paths[route];
        int last=Math.min(anchor+24,line.length);
        for(;anchor<last;anchor++){
            int[] a=line[anchor-1],z=line[anchor];
            int dx=z[0]-a[0],dz=z[1]-a[1],n=Math.max(Math.abs(dx),Math.abs(dz))*10;
            if(n==0)throw new AssertionError("Repeated anchor "+anchor);
            for(int i=0;i<=n;i++){
                double u=a[0]+.5+dx*(double)i/n,v=a[1]+.5+dz*(double)i/n;
                for(int x=(int)Math.floor(u-.3);x<=(int)Math.floor(u+.3);x++)
                    for(int y=(int)Math.floor(v-.3);y<=(int)Math.floor(v+.3);y++){
                        if(!stand(b,new BlockPos(x,65,y)))throw new AssertionError("Blocked route "+route+" at "+x+","+y);
                    }
                samples++;
            }
        }
        if(anchor==line.length){
            test(samples>0,"route "+route+" clear at "+samples+" samples");
            samples=0;anchor=1;route++;
        }
    }
    void checkSites(Bell b){
        for(int i=OLD_ROOMS;i<map.rooms.length;i++){
            var r=map.rooms[i];
            b.w.getChunkAt(r.pos());
            nearby(b,r);
        }
        test(map.rooms.length>OLD_ROOMS,"room floors "+(map.rooms.length-OLD_ROOMS));
        var target=map.rooms[quest.target()];
        double best=Double.POSITIVE_INFINITY;
        for(int i=459;i<map.loot.length;i++){
            if(i>466 && i<OLD_BOXES)continue;
            var a=map.loot[i];var pos=a.pos();
            b.w.getChunkAt(pos);
            if(!b.close(a,60)){
                b.go(nearby(b,a),0);
                b.p.setInvulnerableTime(1800);
            }
            b.syncSites();
            if(!(b.w.getBlockState(pos).getBlock() instanceof CampusCase)
               || !(b.w.getBlockEntity(pos) instanceof ILootrContainerInstance))
                throw new AssertionError("Missing case "+i+" at "+a+" state="+b.w.getBlockState(pos));
            var site=Expedition31.positions.get(pos);
            if(i<OLD_BOXES || site!=null && Expedition31.sites[site].lockedRoom())continue;
            double score=pos.distSqr(target.pos())+(site==null?0:10000000);
            if(score<best){box=i;best=score;}
        }
        test(box>=0,"8 relocated + "+(map.loot.length-OLD_BOXES)+" new Lootr cases");
    }
    void run(Bell b,int frame){
        int delay=4;
        if(step==0){
            test(triad&&fold.folded()&&b.s!=null&&matchesCampus(b.statefile.getParent()),"fold-3 lobby");
            test(b.s.round==0&&!b.s.active,"fresh test world");
            test(map.paths.length==4&&guide.length==14,"four routes and fourteen event paths");
            quest=Arrays.stream(stories).filter(q->q.target()>=OLD_ROOMS&&q.goal().equals("visit")
                &&live(b.s.book,q)&&q.choice()==null).findFirst().orElseThrow();
            b.pinQuest(quest);b.kit();b.s.mode=0;b.plannedStart();
            test(b.s.active&&b.s.book.eligible.contains(quest.id()),"deploy "+quest.id());
            test(b.s.stopTarget==100&&b.target().equals(map.rooms[quest.target()]),"quest tracking");
            b.p.setInvulnerableTime(1800);
            photo(b,SHOTS[0]);delay=110;step++;
        }else if(step<SHOTS.length){
            photo(b,SHOTS[step++]);delay=100;
        }else if(step==SHOTS.length){
            b.p.setNoGravity(false);checkSites(b);
            var q=map.rooms[quest.target()];
            b.go(nearby(b,q),0);b.p.setInvulnerableTime(1800);
            until=b.tick+quest.amount()*20+60;delay=12;step++;
        }else if(step==SHOTS.length+1){
            if(b.s.book.visits.contains(quest.id())){
                test(!b.s.book.done.contains(quest.id()),"investigated, awaiting extraction");
                var a=map.loot[box];b.go(nearby(b,a),0);b.p.setInvulnerableTime(1800);b.syncSites();
                if(!b.field.interact(a.pos()))b.search(box);
                test(b.sheet!=null,"search started "+box);
                until=b.tick+420;step++;
            }else if(b.tick>until)throw new AssertionError("Visit did not register "+quest.id());
        }else if(step==SHOTS.length+2){
            if(b.s.searched.contains(box)){
                test(b.sheet!=null&&!b.sheet.offers().isEmpty(),"revealed items");
                var item=b.sheet.offers().stream().filter(a->a.id()>=0 && a.id()!=32)
                    .findFirst().orElse(b.sheet.offers().getFirst());
                test(b.handle("take",item.key(),0,0,0).startsWith("✓"),"picked up "+item.name());
                goods=item.id();b.closePack();step++;
            }else if(b.tick>until)throw new AssertionError("Search timed out "+box);
        }else if(route<map.paths.length){
            sweep(b);
        }else if(step==SHOTS.length+3){
            b.go(map.ends[b.s.exit],0);b.p.setInvulnerableTime(500);
            until=b.tick+270;step++;
        }else if(!b.s.active){
            test(b.s.wins==1&&b.s.book.done.contains(quest.id()),"extraction and quest settlement");
            if(goods>=0&&goods!=32)test(b.count(goods)>0,"loot retained");
            int cash=b.s.cash;b.settleStories(0,false,b.s.exit);
            test(cash==b.s.cash,"no double reward");
            System.out.println("TRIAD PASS "+checks);end=true;
        }else if(b.tick>until)throw new AssertionError("Extraction did not complete");
        next=frame+delay;
    }
    void client(ClientTickEvent.Post event){
        Minecraft c=Minecraft.getInstance();
        ticks++;if(c.player!=null)world++;
        if(end||world>3000||ticks>5000){
            if(!end)System.out.println("TRIAD FAIL timeout step "+step);
            if(c.level!=null)c.disconnectWithSavingScreen();
            c.stop();return;
        }
        if(busy||world<next)return;
        if(!c.gui.hud.isHidden())c.gui.hud.toggle();
        if(step>0&&step<=SHOTS.length)Screenshot.grab(new java.io.File("."),"triad"+step+".png",
            c.gameRenderer.mainRenderTarget(),1,msg->{});
        Bell b=instance;
        if(b==null||b.server==null)return;
        int frame=world;
        busy=true;
        b.server.execute(()->{
            try{run(b,frame);}
            catch(Throwable e){System.out.println("TRIAD FAIL step "+step);e.printStackTrace();end=true;}
            finally{busy=false;}
        });
    }
}
