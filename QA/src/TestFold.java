package seu;

import static seu.Bell.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Runs in a test-only client on a disposable folded world. */
public final class TestFold {
    static final double[][] SHOTS={
        {23,72,294, 4,93,226},
        {-12,67,171, 4,95,226},
        {-263,66,86, -196,79,84},
        {-183,89,132, -212,77,73},
        {389,151,324, 340,69,182},
        {-454,117,188, -537,71,92},
        {-78,127,219, -12,83,61}
    };
    int ticks,world,step,next=100,count;
    volatile boolean end;
    public TestFold(){NeoForge.EVENT_BUS.addListener(this::client);}
    void test(boolean ok,String label){
        if(!ok)throw new AssertionError(label);
        System.out.println("FOLD OK "+label);count++;
    }
    void move(Bell b,int k){
        var a=SHOTS[k];double dx=a[3]-a[0],dy=a[4]-a[1]-1.62,dz=a[5]-a[2];
        var p=b.p;p.setNoGravity(true);p.setInvulnerableTime(1200);
        p.teleportTo(b.w,a[0]+.5,a[1],a[2]+.5,Set.of(),
            (float)Math.toDegrees(Math.atan2(-dx,dz)),(float)-Math.toDegrees(Math.atan2(dy,Math.hypot(dx,dz))),false);
        p.setDeltaMovement(0,0,0);p.fallDistance=0;
    }
    void upper(Bell b,int room){
        var r=map.rooms[room];b.go(r,0);b.w.getChunkAt(r.pos());
        for(int i=0;i<map.loose.length;i++)if(map.loose[i].y()>67)b.s.ground[i]=0;
        b.syncSites();
        for(int i=0;i<map.loot.length;i++){
            var p=map.loot[i];
            if(p.y()>67&&Math.abs(p.x()-r.x())<12)
                test(b.w.getBlockState(p.pos()).getBlock() instanceof CampusCase,"upper case "+i);
        }
        for(int i=0;i<map.loose.length;i++){
            var p=map.loose[i];
            if(p.y()>67&&Math.abs(p.x()-r.x())<12)
                test(b.w.getBlockState(p.pos()).is(DROP.get()),"upper pickup "+i);
        }
    }
    int routeIndex,anchorIndex=1,samples,obstacles;
    void sweep(Bell b){
        var line=map.paths[routeIndex];
        int end=Math.min(anchorIndex+24,line.length);
        for(;anchorIndex<end;anchorIndex++){
            var from=line[anchorIndex-1];var to=line[anchorIndex];
            int dx=to[0]-from[0],dz=to[1]-from[1],n=Math.max(Math.abs(dx),Math.abs(dz))*10;
            for(int j=0;j<=n;j++){
                double x=from[0]+.5+dx*(double)j/n,z=from[1]+.5+dz*(double)j/n;
                samples++;
                for(int i=(int)Math.floor(x-.3);i<=(int)Math.floor(x+.3);i++)
                    for(int r=(int)Math.floor(z-.3);r<=(int)Math.floor(z+.3);r++){
                        var p=new net.minecraft.core.BlockPos(i,65,r);
                        if(!b.w.getBlockState(p).getCollisionShape(b.w,p).isEmpty()||
                            !b.w.getBlockState(p.above()).getCollisionShape(b.w,p.above()).isEmpty()||
                            b.w.getBlockState(p.below()).getCollisionShape(b.w,p.below()).isEmpty()){
                            if(obstacles++<8)System.out.println("FOLD blocked "+p+" "+b.w.getBlockState(p)+" "+b.w.getBlockState(p.below()));
                        }
                    }
            }
        }
        if(anchorIndex==line.length){
            test(obstacles==0,"walkable "+routeIndex+" samples "+samples);
            samples=0;anchorIndex=1;routeIndex++;
        }
    }
    void run(Bell b,int k){
        if(k==0){
            test(fold.folded()&&b.s!=null,"folded lobby");
            b.kit();b.start(1,false);test(b.s.active,"deploy");move(b,0);
        }else if(k<SHOTS.length)move(b,k);
        else if(k==SHOTS.length){b.p.setNoGravity(false);upper(b,33);}
        else if(k==SHOTS.length+1)upper(b,34);
        else if(k<SHOTS.length+10){
            int n=k-SHOTS.length-2;
            var p=map.stops[n];b.go(p,0);b.w.getChunkAt(p.pos());
            test(b.w.getBlockState(p.pos()).is(Blocks.LODESTONE)&&
                b.w.isEmptyBlock(p.pos().south(2))&&b.w.isEmptyBlock(p.pos().south(2).above()),"bus "+n);
        }else if(k<SHOTS.length+14){
            int n=k-SHOTS.length-10;var p=map.boss[n];b.go(p,0);b.w.getChunkAt(p.pos());
            test(b.w.getBlockState(p.pos().offset(0,1,6)).is(Blocks.AMETHYST_BLOCK),"boss "+n);
        }else if(routeIndex<map.paths.length){
            sweep(b);
        }else{
            b.finish(true,"折叠巡校");
            test(!b.s.active&&b.s.wins==1,"lobby restored");
            System.out.println("FOLD PASS "+count);end=true;
        }
    }
    void client(ClientTickEvent.Post e){
        var c=Minecraft.getInstance();
        ticks++;if(c.player!=null)world++;
        if(end||world>3100||ticks>4700){
            if(c.level!=null)c.disconnectWithSavingScreen();c.stop();return;
        }
        if(world<next)return;
        if(!c.gui.hud.isHidden())c.gui.hud.toggle();
        int k=step++;
        if(k>0&&k<=SHOTS.length)Screenshot.grab(new java.io.File("."),"fold"+k+".png",c.gameRenderer.mainRenderTarget(),1,msg->{});
        System.out.println("FOLD step "+k);
        next=world+(k<SHOTS.length?95:k>=SHOTS.length+14?5:24);
        var b=instance;
        b.server.execute(()->{try{run(b,k);}catch(Throwable t){t.printStackTrace();end=true;}});
    }
}
