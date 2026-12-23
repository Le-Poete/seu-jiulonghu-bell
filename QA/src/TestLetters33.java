package seu;
import static seu.Bell.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Accelerated server-logic regression in a disposable single-player world.
 *  Chooses exits deliberately and teleports. Does not measure human travel time. */
public class TestLetters33 {
    int n=1,phase,ticks,stage;
    volatile boolean end,busy;
    Quest q;
    public TestLetters33(){NeoForge.EVENT_BUS.addListener(this::client);}
    void require(boolean ok,String message){if(!ok)throw new AssertionError(n+" "+message);}
    static Pin near(Bell b,Pin pin){
        var loc=pin.pos();b.w.getChunkAt(loc);
        for(int r=0;r<4;r++)for(int i=-r;i<=r;i++)for(int j=-r;j<=r;j++){
            BlockPos pos=loc.offset(i,0,j);
            if(b.w.isEmptyBlock(pos)&&b.w.isEmptyBlock(pos.above())&&!b.w.isEmptyBlock(pos.below()))
                return new Pin(pos.getX(),pin.y(),pos.getZ(),pin.name(),pin.kind());
        }
        throw new AssertionError("cannot stand "+pin);
    }
    void act(Bell b){
        if(phase==0){
            q=storyIndex.get(String.format(Locale.ROOT,"triad%02d",n));
            b.pinQuest(q);if(n==1)b.kit();b.s.mode=0;b.plannedStart();
            require(b.s.active&&b.s.book.eligible.contains(q.id())&&b.s.book.guided.equals(q.id()),"start "+q.id());
            b.p.setInvulnerableTime(1200);
            var at=b.goalPin(q);
            if(at.y()>=72){
                b.go(new Pin(at.x(),65,at.z(),"",""),0);b.p.setShiftKeyDown(true);
                for(int j=0;j<20;j++){b.s.elapsed+=10;b.journalTick();}
                require(!b.s.book.visits.contains(q.id()),"wrong floor");
            }
            b.go(near(b,at),0);
            b.p.setShiftKeyDown(false);
            if(q.goal().equals("trace")){
                b.syncSites();
                boolean use=b.field.interact(at.pos());
                if(!use)b.search(q.target());
                require(b.sheet!=null,"no search at "+at);
                stage=b.tick+500;phase=1;return;
            }
            if(q.goal().equals("guard")){
                for(int j=0;j<20;j++){b.s.elapsed+=10;b.journalTick();}
                require(!b.s.book.visits.contains(q.id()),"guard without sneaking");
                b.p.setShiftKeyDown(true);
            }
            for(int i=0;i<2*q.amount();i++){b.s.elapsed+=10;b.journalTick();}
            require(b.s.book.visits.contains(q.id()),"visit "+q.title()+" "+b.p.position()+" shift="+b.p.isShiftKeyDown());
            b.p.setShiftKeyDown(false);phase=2;
        }else if(phase==1){
            if(!b.s.searched.contains(q.target())){require(b.tick<stage,"search timeout "+q.title());return;}
            b.closePack();phase=2;
        }else if(phase==2){
            int endpoint=n%2==1?7:8;
            b.s.other=endpoint;b.s.stopTarget=-2;
            require(b.target().equals(map.ends[endpoint]),"annex target");
            b.go(map.ends[endpoint],0);
            int old=b.s.book.exits[endpoint];
            require(b.count(70)+b.count(92)==0,"prior credential");
            b.extract();require(b.s.progress==0,"missing item");
            require(b.stow(n%2==1?70:92),"cannot stow ticket");
            for(int j=0;j<199;j++)b.extract();
            require(b.s.active&&b.s.progress==199,"early settlement");
            b.extract();
            require(!b.s.active&&b.s.book.exits[endpoint]==old+1,"annex settlement");
            require(b.count(70)+b.count(92)==0,"ticket not consumed");
            System.out.println("LETTERS OK "+q.id()+" "+q.title()+" exit "+endpoint);
            if(n<12){require(b.s.book.done.contains(q.id()),"missing credit");n++;phase=0;}
            else{
                require(b.s.book.pending.contains(q.id()),"letter should await reply");
                b.publishPost(q.id());b.postAct(b.post,q.id(),1);stage=b.tick+100;phase=3;
            }
        }else{
            if(!b.s.book.done.contains(q.id())){require(b.tick<stage,"reply missing");return;}
            b.post=null;
            var badge=b.server.getAdvancements().get(key("seuraid:memory/overdue"));
            require(badge!=null,"missing advancement");
            for(int i=0;i<200&&!b.honored.contains("memory/overdue");i++){b.nextMedal=0;b.medalTick();}
            require(b.p.getAdvancements().getOrStartProgress(badge).isDone(),"advancement not awarded");
            require(b.s.book.exits[7]==6&&b.s.book.exits[8]==6,"wrong exit counts");
            System.out.println("LETTERS PASS 12 replies=1 both exits=6 advancement=overdue");end=true;
        }
    }
    void client(ClientTickEvent.Post e){
        Minecraft c=Minecraft.getInstance();
        if(end||++ticks>5300){
            if(!end)System.out.println("LETTERS FAIL timeout "+phase+" "+n);
            if(c.level!=null)c.disconnectWithSavingScreen();c.stop();return;
        }
        Bell b=instance;
        if(ticks%6!=0||b==null||b.server==null||b.p==null||b.s==null||c.player==null||busy)return;
        busy=true;b.server.execute(()->{
            try{act(b);}catch(Throwable ex){System.out.println("LETTERS FAIL "+phase+" "+n);ex.printStackTrace();end=true;}
            finally{busy=false;}
        });
    }
}
