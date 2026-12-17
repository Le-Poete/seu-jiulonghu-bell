package seu;
import static seu.Bell.*;
import com.mojang.authlib.GameProfile;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class TestClient {
    static final int BATCH=340;
    static final String[] MODES={"walk","sprint_empty","sprint_kit","road"};
    static final Vec3 FORWARD=new Vec3(0,0,.98);
    static final Vec3 STILL=Vec3.ZERO;
    static final class Walker extends FakePlayer {
        Walker(ServerLevel level,int seq){super(level,new GameProfile(UUID.randomUUID(),"Route"+seq));}
        void effectsStep(){tickEffects();}
    }
    volatile boolean done;
    final Random qaRandom=new Random(20201209L);
    volatile int ready;
    int clientTicks,seq,pass,fail,steps,idx,stuck,foodPause,meals,sprintTicks,buffTicks,firstBuff,firstSlow,ringStart,mode,route;
    List<int[]> points;
    State run;
    Walker f;
    double path;
    public TestClient(){
        if(!System.getProperty("seu.qa","").equals("routes20"))throw new IllegalStateException("Wrong profile");
        NeoForge.EVENT_BUS.addListener(this::client);
        NeoForge.EVENT_BUS.addListener(this::server);
    }
    void client(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        clientTicks++;
        if(mc.player!=null)ready++;
        if(done||clientTicks>14500||ready==0&&clientTicks>2100){
            if(!done)out("WATCHDOG ticks="+clientTicks+" world="+ready);
            done=true;if(mc.level!=null)mc.disconnectWithSavingScreen();mc.stop();
        }
    }
    void out(String s){System.out.println("ROUTE20 "+s);}
    void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    void server(ServerTickEvent.Post e){
        Bell b=Bell.instance;
        if(done||ready<70||b==null||b.p==null||b.s==null||b.server!=e.getServer())return;
        var originalPlayer=b.p;var originalState=b.s;var originalPath=b.statefile;int originalRing=b.ringLast;var originalRng=b.random;
        try{
            b.random=qaRandom;
            if(f==null)init(b);
            b.s=run;b.p=f;b.statefile=null;b.ringLast=run.progress>0?0:-1;
            for(int i=0;i<BATCH&&f!=null;i++)step(b);
        }catch(Throwable ex){
            out("EXCEPTION seq="+seq+" tick="+steps+" index="+idx+" "+ex);ex.printStackTrace();done=true;
        }finally{
            b.p=originalPlayer;b.s=originalState;b.statefile=originalPath;b.ringLast=originalRing;b.random=originalRng;
        }
    }
    void init(Bell b)throws Exception{
        mode=seq%4;route=(seq/4)%4;boolean reverse=seq>=16;
        if(seq==0)out("BEGIN difficulty="+b.w.getDifficulty()+" rooms="+map.rooms.length+" loot="+map.loot.length+" loose="+map.loose.length+" variant=physics-extract-2");
        points=new ArrayList<>();
        for(String l:Files.readAllLines(Path.of("../path"+route+".txt"))){
            String[] v=l.trim().split("\\s+");points.add(new int[]{Integer.parseInt(v[0]),Integer.parseInt(v[1])});
        }
        if(!reverse)Collections.reverse(points);
        var start=points.getFirst();var last=points.getLast();
        run=new State();run.route=route;run.reverse=reverse;run.active=true;run.round=seq+1;run.mode=1;run.required=5;
        run.origin=pairs[route][reverse?1:0];run.exit=pairs[route][reverse?0:1];
        run.other=run.exit==0?1:0;run.book.tracked.clear();
        var p0=map.ends[run.origin];var p1=map.ends[run.exit];
        check(p0.x()==start[0]&&p0.z()==start[1]&&p1.x()==last[0]&&p1.z()==last[1],"endpoint mismatch");
        b.w.getChunk(start[0]>>4,start[1]>>4);
        f=new Walker(b.w,seq);
        f.snapTo(start[0]+.5,65.0,start[1]+.5,0,0);
        f.setOnGround(true);
        f.getAbilities().invulnerable=false;
        f.setDeltaMovement(0,-.0784,0);
        b.p=f;b.s=run;b.statefile=null;b.restore();b.rollGround();b.syncSites();
        check(f.getInventory().isEmpty()&&!f.isSprinting()&&!f.hasEffect(MobEffects.SPEED),"bad starting state");
        idx=1;steps=stuck=foodPause=meals=sprintTicks=buffTicks=0;
        firstBuff=firstSlow=ringStart=-1;path=0;
        out("START seq="+seq+" mode="+MODES[mode]+" line="+run.origin+"-"+run.exit+" points="+points.size()+" pos="+f.position()+" food="+f.getFoodData().getFoodLevel()+" saturation="+f.getFoodData().getSaturationLevel());
    }
    void step(Bell b){
        int[] target=points.get(idx);
        double dx=target[0]+.5-f.getX(),dz=target[1]+.5-f.getZ();
        if(Math.hypot(dx,dz)<.37){
            if(++idx==points.size()){result(b,true,"ok");return;}
            stuck=0;return;
        }
        if(stuck==0){
            int[] ahead=points.get(Math.min(points.size()-1,idx+4));
            b.w.getChunk(target[0]>>4,target[1]>>4);
            b.w.getChunk(ahead[0]>>4,ahead[1]>>4);
            if((target[0]&15)==0||(target[1]&15)==0)b.w.getChunk((target[0]-1)>>4,(target[1]-1)>>4);
        }
        var food=f.getFoodData();
        if(mode==2&&foodPause==0&&!food.hasEnoughFood()&&meals<6)foodPause=32;
        boolean sprint=mode!=0&&food.hasEnoughFood()&&foodPause==0;
        if(mode!=0&&!sprint&&firstSlow<0)firstSlow=steps+1;
        if(sprint!=f.isSprinting())f.setSprinting(sprint);
        if(sprint)sprintTicks++;
        boolean accelerated=f.hasEffect(MobEffects.SPEED);
        if(accelerated){buffTicks++;if(firstBuff<0)firstBuff=steps+1;}
        f.setSpeed((float)f.getAttributeValue(Attributes.MOVEMENT_SPEED));
        f.setYRot((float)Math.toDegrees(Math.atan2(-dx,dz)));
        Vec3 old=f.position();
        f.travel(foodPause>0?STILL:FORWARD);
        Vec3 move=f.position().subtract(old);
        path+=move.horizontalDistance();
        check(move.horizontalDistance()<.55,"discontinuous step");
        f.checkMovementStatistics(move.x,move.y,move.z);
        food.tick(f);
        f.effectsStep();
        if(foodPause>0){
            if(--foodPause==0){food.eat(Items.BREAD.getDefaultInstance().get(DataComponents.FOOD));meals++;}
        }else stuck++;
        run.elapsed=++steps;
        // Suppress only the road skill for control groups. No speed modifiers are assigned by this probe.
        if(mode==1||mode==2)run.book.attention=2;
        b.journalTick();
        if(steps%10==0)b.syncSites();
        if(map.ends[run.exit].d(f)<=4.5){
            if(ringStart<0)ringStart=steps;
            b.extract();
            check(run.progress==steps-ringStart+1,"ring not continuous");
        }
        if(steps>23000||stuck>60||Math.abs(f.getY()-65)>.9){
            BlockPos block=new BlockPos(target[0],65,target[1]);
            out("BLOCK seq="+seq+" tick="+steps+" index="+idx+" pos="+f.position()+" next="+block+" lower="+b.w.getBlockState(block)+" upper="+b.w.getBlockState(block.above())+" floor="+b.w.getBlockState(block.below()));
            result(b,false,"stuck");
        }
    }
    void result(Bell b,boolean reached,String why){
        int held=0,extracted=-1;
        int finalFood=f.getFoodData().getFoodLevel();float finalSat=f.getFoodData().getSaturationLevel();
        if(reached){
            check(!run.used&&ringStart>0&&map.ends[run.exit].d(f)<=.37,"did not reach exit");
            // Continue the exact countdown started while approaching the centre. Execute the server's real settlement.
            held=run.progress;
            check(held>0&&b.ringLast==0,"regular extraction did not start");
            while(held<200){
                f.setSprinting(false);f.travel(STILL);f.getFoodData().tick(f);f.effectsStep();
                extracted=++run.elapsed;
                b.journalTick();b.extract();held++;
                if(held<200)check(run.active&&run.progress==held,"regular extraction interrupted");
            }
            check(extracted==ringStart+199&&!run.active&&run.wins==1&&run.failures==0,"settlement failed");
            check(run.book.exits[run.exit]==1&&run.book.runs[route*2+(run.reverse?1:0)]==1,"exit/route ledger mismatch");
            check(mode==3?firstBuff==61:buffTicks==0,"unexpected road effect");
            check(mode!=0||sprintTicks==0,"walk was sprinting");
            check(mode!=1||firstSlow>0,"sprint exhaustion absent");
        }
        if(reached)pass++;else fail++;
        out(String.format(Locale.ROOT,"RESULT seq=%d line=%d from=%d to=%d mode=%s status=%s ticks=%d seconds=%.2f ring=%d held=%d distance=%.2f sprint=%d buff=%d firstBuff=%d firstSlow=%d bread=%d food=%d sat=%.2f bus=%s extracted=%d wins=%d",
            seq,route,run.origin,run.exit,MODES[mode],why,steps,steps*.05,ringStart,held,path,sprintTicks,buffTicks,firstBuff,firstSlow,meals,finalFood,finalSat,run.used,extracted,run.wins));
        f=null;run=null;points=null;
        if(++seq==32){out("DONE pass="+pass+" fail="+fail);done=true;}
    }
}
