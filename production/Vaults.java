package seu;

import static seu.Bell.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.*;

/** Loot, searching and presentation for the five campus vault families. */
final class Vaults {
    static final int BASE=10000, SEALED=317, TRACK=103;
    static final String[] IDS={"dispatch","strongbox","suitcase","instrument","locker13"};
    static final String[] NAMES={"机要文件箱","校级保密柜","毕业生行李箱","科研仪器箱","第十三号柜"};
    static final int[] TIME={80,180,100,240,130};
    static final int[] MINI_PER_MILLE={15,35,45,50,160};
    static final String[] OWNERS={"保研的学长","四号床的室友","卸任的社长","远行的同窗","还在改论文的师兄","留守者"};
    static final String[] LETTERS={
        "复试那天，你把唯一一支黑笔借给了我。",
        "四个存档都在。等你回来再打最后一关。",
        "招新横幅卷在最里面。明年换你挂了。",
        "登机前给你发了消息。九龙湖那边下雨了吗？",
        "如果我这次能赶上毕业照，麻烦给我留个位置。",
        "相纸背面写着你的名字。可那天你明明没有来。"
    };
    static final int[][] MEMORY={
        {20,21,22,200,201},{205,213,284,285,286},{52,56,57,58,260},
        {78,79,82,199,274},{44,166,200,201,214},{33,82,89,179,267}
    };
    static final int[][] POOLS={
        {20,21,33,44,56,57,199,200,213,271,272,22,58},
        {22,34,35,58,82,185,186,201,202,216,217,262,263,273,274,275},
        {},{41,44,45,213,216,226,228,229,231,232,288,289},{}
    };
    static final IntegerProperty STAGE=IntegerProperty.create("stage",0,3);
    static final class CaseBlock extends Block {
        final int type;
        CaseBlock(BlockBehaviour.Properties props,int type){
            super(props);this.type=type;
            registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH).setValue(STAGE,0));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
            b.add(BlockStateProperties.HORIZONTAL_FACING,STAGE);
        }
        @Override protected VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext c){
            if(tall(type))return Block.box(1,0,1,15,16,15);
            return s.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis()==Direction.Axis.X?
                Block.box(2,0,1,14,9,15):Block.box(1,0,2,15,9,14);
        }
    }
    static final class Top extends Block {
        Top(BlockBehaviour.Properties p){super(p);}
        @Override protected RenderShape getRenderShape(BlockState s){return RenderShape.INVISIBLE;}
        @Override protected VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext c){return Block.box(1,0,1,15,14,15);}
    }

    record Site(int x,int y,int z,String name,String kind,String face){
        Pin pin(){return new Pin(x,y,z,name,kind);}
        Direction dir(){return Direction.valueOf(face.toUpperCase(Locale.ROOT));}
        int type(){return Arrays.asList(IDS).indexOf(kind);}
    }
    static final Site[] sites=data("vault_sites",Site[].class);
    static final Map<BlockPos,Integer> keys=new HashMap<>();
    static final List<List<Integer>> families=new ArrayList<>();
    static {
        for(int i=0;i<IDS.length;i++)families.add(new ArrayList<>());
        for(int i=0;i<sites.length;i++){
            Site a=sites[i];int key=BASE+i;
            families.get(a.type()).add(key);
            index(a.pin().pos(),key);if(tall(a.type()))index(a.pin().pos().above(),key);
        }
    }
    static void index(BlockPos p,int k){
        if(keys.put(p,k)!=null || boxes.containsKey(p) || ground.containsKey(p) || CampusLab.keys.containsKey(p))
            throw new IllegalArgumentException("Duplicate vault site "+p);
    }
    static boolean tall(int type){return type==1 || type==4;}
    static boolean valid(int k){return k>=BASE && k<BASE+sites.length;}
    static Site site(int k){return sites[k-BASE];}
    static boolean miniature(int id){return id>=312 && id<=316;}
    static String label(int k){return NAMES[site(k).type()];}
    static final class Box {
        int[] loot;
        int owner=-1;
        boolean alert,packed;
        String serial=UUID.randomUUID().toString();
    }
    record Parcel(int id,Mark origin){}
    static final class State {
        int round=-1;
        Map<Integer,Box> placed=new TreeMap<>();
        List<Parcel> delivery=new ArrayList<>();
        int packedOut;
    }
    final Bell b;
    int opening=-1,length,frame;
    final List<Integer> overflow=new ArrayList<>();
    Vaults(Bell b){this.b=b;}
    State state(){return b.s.vaults;}
    void attach(){
        opening=-1;overflow.clear();
        if(b.s.vaults==null)b.s.vaults=new State();
        if(b.s.active && state().round!=b.s.round)roll();
    }
    void roll(){
        State s=state();s.round=b.s.round;s.placed.clear();opening=-1;overflow.clear();
        int[] sizes={25+b.random.nextInt(11),8+b.random.nextInt(5),5,5,b.random.nextInt(4)==0?1:0};
        for(int t=0;t<families.size();t++){
            var candidates=new ArrayList<>(families.get(t));Collections.shuffle(candidates,b.random);
            Set<String> picked=new HashSet<>();List<Integer> order=new ArrayList<>();
            for(int k:candidates)if(picked.add(site(k).name()))order.add(k);
            for(int k:candidates)if(!order.contains(k))order.add(k);
            for(int j=0;j<Math.min(order.size(),sizes[t]);j++)s.placed.put(order.get(j),generate(t,b.random));
        }
    }
    static int pick(Random rng,int[] pool){return pool[rng.nextInt(pool.length)];}
    static Box generate(int t,Random rng){
        Box box=new Box();
        int q=rng.nextInt(1000);
        List<Integer> result=new ArrayList<>();
        int main=switch(t){
            case 0->q<10?295:q<65?294:q<330?293:292;
            case 1->q<50?299:q<290?298:q<790?297:296;
            case 2->{box.owner=q<30?5:q<160?2:q<350?3:q<550?4:q<780?1:0;yield 300+box.owner;}
            case 3->q<30?310:q<105?308:q<225?309:q<555?307:306;
            default->311;
        };
        result.add(main);
        boolean bonus=rng.nextInt(1000)<MINI_PER_MILLE[t];
        int n=switch(t){case 0->2+rng.nextInt(3);case 1->4+rng.nextInt(4);case 2,3->3+rng.nextInt(3);default->1;};
        if(bonus){result.add(312+t);if(t==4)n++;}
        int[] pool=t==2?MEMORY[box.owner]:POOLS[t];
        // Reduce the chance of duplicate finds and honour the physical 3x3 / 4x5 layouts.
        int cols=t==0?3:4,rows=t==0?3:5;
        for(int tries=0;result.size()<n && tries<32;tries++){
            int id=pick(rng,pool);if(result.contains(id))continue;
            if(t==0||t==1){
                List<Piece> test=new ArrayList<>();
                for(int v:result)test.add(new Piece(test.size()+1,v,0,0,0));
                test.add(new Piece(test.size()+1,id,0,0,0));
                if(new Layout(cols,rows,test).solve()==null)continue;
            }
            result.add(id);
        }
        box.loot=result.stream().mapToInt(Integer::intValue).toArray();
        return box;
    }

    boolean exists(int k){
        if(!valid(k)||!b.s.active)return false;
        Box data=state().placed.get(k);
        if(data==null || data.packed)return false;
        Site a=site(k);BlockPos p=a.pin().pos();
        return b.w.hasChunkAt(p) && b.w.getBlockState(p).is(VAULTS.get(a.type()).get())
            && (!tall(a.type()) || b.w.getBlockState(p.above()).is(VAULT_TOP.get()));
    }
    void remove(int k){
        Site a=site(k);BlockPos pos=a.pin().pos();
        if(!b.w.hasChunkAt(pos))return;
        if(tall(a.type()) && b.w.getBlockState(pos.above()).is(VAULT_TOP.get()))
            b.w.setBlock(pos.above(),Blocks.AIR.defaultBlockState(),2);
        if(b.w.getBlockState(pos).is(VAULTS.get(a.type()).get()))
            b.w.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
    }
    void sync(){
        for(int i=0;i<sites.length;i++){
            Site a=sites[i];Pin p=a.pin();if(!b.close(p,61))continue;
            int k=BASE+i;Box box=state().placed.get(k);
            if(box==null || box.packed){remove(k);continue;}
            BlockPos pos=p.pos();var current=b.w.getBlockState(pos);
            var block=VAULTS.get(a.type()).get();
            if(!current.isAir() && !current.is(block))continue;
            if(b.w.isEmptyBlock(pos.below()))continue;
            if(tall(a.type())){
                var top=b.w.getBlockState(pos.above());
                if(!top.isAir() && !top.is(VAULT_TOP.get())){remove(k);continue;}
                if(top.isAir())b.w.setBlock(pos.above(),VAULT_TOP.get().defaultBlockState(),2);
            }
            int stage=b.s.searched.contains(k)?3:opening==k?frame:0;
            var next=block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,a.dir()).setValue(STAGE,stage);
            if(current!=next)b.w.setBlock(pos,next,2);
        }
    }
    void stage(int k,int n){
        frame=n;
        if(!exists(k))return;
        BlockPos p=site(k).pin().pos();
        b.w.setBlock(p,b.w.getBlockState(p).setValue(STAGE,n),2);
    }
    String hint(int k){
        if(!exists(k))return "";
        if(b.s.searched.contains(k))return label(k)+"  ·  右键查看余物";
        int t=site(k).type();
        return switch(t){
            case 0->"机要文件箱  ·  右键翻找 4 秒";
            case 1->"校级保密柜  ·  右键开锁 9 秒  ·  当心声响";
            case 2->"毕业生行李箱  ·  右键解开行李带";
            case 3->"科研仪器箱  ·  右键拆封 12 秒  /  潜行右键整箱带走 3×3";
            default->"13    ·    门缝里夹着一张相纸";
        };
    }
    Pin nearest(){
        Pin best=null;double min=Double.MAX_VALUE;
        for(var entry:state().placed.entrySet()){
            int k=entry.getKey();if(!valid(k)||entry.getValue().packed||b.s.searched.contains(k)||site(k).type()==4)continue;
            Pin p=site(k).pin();double d=p.d(b.p);
            if(d<min && (!b.close(p,61)||exists(k))){best=p;min=d;}
        }
        return best;
    }
    void menu(SimpleContainer inv){
        int n=b.found(312,317);
        if(b.s.active){
            Pin p=nearest();
            inv.setItem(25,icon("tripwire_hook","机要与行李",GOLD,p==null?"没有可追踪的箱子":"追踪最近一处  ·  "+p.coord(),
                "在箱边等候，潜行可取消","科研仪器箱可潜行右键整箱带走"));
        }else inv.setItem(25,icon("tripwire_hook","微缩收藏  "+n+" / 5",GOLD,
            "带回模型，放进公寓展柜播放开合动画",
            "行李有六位主人  ·  封存带出 "+state().packedOut+" 箱","点击查看拾光册末页"));
    }
    void track(){
        if(!b.s.active)b.queue=18;
        else if(nearest()!=null)b.track(TRACK);
        else b.say("本局标记的箱子都查过了。",GRAY);
    }
    boolean nearby(int k){
        return exists(k) && site(k).pin().d(b.p)<5.6;
    }
    void begin(int k,boolean sneak){
        if(b.inspect>=0 || !nearby(k) || b.fatal || b.s.wait>0 || b.sheet!=null)return;
        if(b.s.searched.contains(k)){b.unpack(k);return;}
        int t=site(k).type();
        if(sneak && t==3){pack(k);return;}
        if(sneak){b.notice("松开潜行，再右键开箱。");return;}
        opening=k;frame=0;b.inspect=k;length=TIME[t];b.inspectTime=length;
        b.ding(switch(t){
            case 0->"block.iron_trapdoor.open";
            case 1->"block.vault.activate";
            case 2->"item.armor.equip_leather";
            case 3->"block.piston.extend";
            default->"block.bell.resonate";
        });
        if(t==4)b.say("广播里报到了十二。走廊尽头又响了一声。",GRAY);
        progress();
    }
    void cancel(){
        int k=opening;if(k<0)return;
        if(!b.s.searched.contains(k))stage(k,0);
        opening=-1;if(b.inspect==k)b.inspect=-1;
        b.inspectTime=b.searchLeft=b.searchTotal=0;
    }
    void progress(){
        if(opening<0)return;
        int elapsed=length-b.inspectTime;
        int n=Math.clamp(elapsed*10/length,0,10);
        String verb=switch(site(opening).type()){
            case 1->elapsed<length/2?"转动锁盘":"收回锁舌";
            case 2->"解开行李带";
            case 3->"拆除防震扣";
            case 4->"有人在敲门";
            default->"拆开封条";
        };
        b.flash(verb+"   "+"▰".repeat(n)+"▱".repeat(10-n)+"   "+(b.inspectTime+19)/20+" 秒    潜行取消",GOLD);
    }
    void alert(int k){
        Box box=state().placed.get(k);
        if(box.alert)return;
        box.alert=true;
        int alerted=0;
        for(var m:b.w.getEntitiesOfClass(Mob.class,new AABB(site(k).pin().pos()).inflate(28))){
            if(m.entityTags().contains("jl.wave."+b.s.round)&&m.entityTags().contains("jl.mob")&&m.isAlive()){
                m.setTarget(b.p);alerted++;
            }
        }
        if(alerted==0 && b.s.mode>0 && b.s.field<0){
            var a=site(k);Direction d=a.dir();
            b.spawnAt(a.x()+d.getStepX()*9,a.z()+d.getStepZ()*9,"巡夜人",5);
        }
        b.say("金属撞击声传进了走廊。",GOLD);b.save();
    }
    void tick(){
        int k=opening;if(k<0)return;
        if(!nearby(k) || b.p.isShiftKeyDown() || b.s.wait>0 || b.inspect!=k || b.p.containerMenu!=b.p.inventoryMenu){
            cancel();b.notice("已中止，箱内物资未变。");return;
        }
        int t=site(k).type(),elapsed=length-(--b.inspectTime);
        if((t==1||t==3) && elapsed==length/3)alert(k);
        if(t==1 && elapsed%22==0)b.ding("block.iron_trapdoor.close");
        if(t==3 && elapsed%39==0)b.ding("block.chain.hit");
        if(t==4){
            if(elapsed==25)b.p.addEffect(new MobEffectInstance(MobEffects.DARKNESS,80,0,false,false));
            if(elapsed==40||elapsed==69||elapsed==95)b.ding(elapsed==95?"block.bell.use":"block.copper_bulb.turn_off");
            if(elapsed%5==0){
                var a=site(k);double off=Math.max(.4,6-elapsed/16.0);
                b.w.sendParticles(ParticleTypes.SMOKE,a.x()+.5+a.dir().getStepX()*off,a.y()+1.9,a.z()+.5+a.dir().getStepZ()*off,5,.16,.08,.16,.01);
            }
        }
        int f=b.inspectTime<=9?3:b.inspectTime<=22?2:elapsed>=length/3?1:0;
        if(f!=frame){
            stage(k,f);
            b.ding(f==3?(t==2?"block.chest.open":"block.iron_door.open"):"block.lever.click");
        }
        if(b.inspectTime<=0){
            opening=-1;b.inspect=-1;
            if(b.unpack(k)==null){stage(k,0);b.closePack();}
        }
    }

    void pack(int k){
        if(!nearby(k) || site(k).type()!=3 || b.s.searched.contains(k) || b.inspect>=0)return;
        Box data=state().placed.get(k);
        var mark=new Mark(data.serial,site(k).name(),b.s.round);
        if(!b.stow(SEALED,mark)){b.notice("需要连续 3×3 空位。整理行囊或原地拆封。");return;}
        data.packed=true;remove(k);b.s.searched.add(k);resetTrack();
        b.say("封箱已入包。撤离后自动拆封，留在地上的箱子不会寄回。",GOLD);
        b.ding("block.piston.contract");b.save();
    }
    void resetTrack(){
        if(b.s.stopTarget==TRACK)b.s.stopTarget=b.running()?-3:-1;
    }
    Mark relic(int id,int k,int slot,Box box){
        if(!b.valuable(id) && id<292)return null;
        // The slot and box identify the find even across interrupted searches and reloads.
        String suffix=Integer.toHexString(slot);
        return new Mark(suffix+box.serial.substring(1),site(k).name(),b.s.round);
    }
    SimpleContainer unpack(int k){
        if(!nearby(k))return null;
        Box box=state().placed.get(k);
        int[] data=box.loot;
        var inv=new SimpleContainer(data.length){
            @Override public ItemStack removeItem(int slot,int count){
                ItemStack v=super.removeItem(slot,count);
                if(!v.isEmpty() && b.s.active && state().placed.get(k)==box && getItem(slot).isEmpty())data[slot]=-1;
                return v;
            }
        };
        for(int j=0;j<data.length;j++){
            int id=data[j];
            if(id>=0)inv.setItem(j,b.recordItem(id,relic(id,k,j,box)));
        }
        if(b.s.searched.add(k)){
            stage(k,3);resetTrack();
            if(site(k).type()==4)b.say("照片里有所有人，连正在看它的你也在。",GOLD);
            if(box.owner>=0)b.say(OWNERS[box.owner]+"的留言  “"+LETTERS[box.owner]+"”",BLUE);
            b.ding("block.amethyst_block.chime");b.save();
        }
        return inv;
    }
    String message(int k){
        Box box=state().placed.get(k);
        if(box==null)return "";
        if(box.owner>=0)return OWNERS[box.owner]+" · "+LETTERS[box.owner];
        if(site(k).type()==4)return "快门响了两次。第二次，你在照片里。";
        return "";
    }

    void unseal(){
        overflow.clear();
        for(var a:new ArrayList<>(b.s.cargo)){
            if(a.id()!=SEALED||b.field.packed(a.mark()))continue;
            b.s.cargo.remove(a);
            if(a.mark()==null || a.mark().round()!=b.s.round)continue;
            for(var entry:state().placed.entrySet()){
                int k=entry.getKey();Box box=entry.getValue();
                if(!box.packed || !box.serial.equals(a.mark().serial()) || site(k).type()!=3)continue;
                int n=0;
                for(int j=0;j<box.loot.length;j++){
                    int id=box.loot[j];if(id<0)continue;
                    Mark mark=relic(id,k,j,box);
                    if(!b.p.getInventory().add(b.recordItem(id,mark))){
                        state().delivery.add(new Parcel(id,mark));overflow.add(id);
                    }
                    n++;box.loot[j]=-1;
                }
                if(n>0){
                    state().packedOut++;b.say("科研仪器箱已拆封  ·  "+n+" 件    "+site(k).name(),GREEN);
                }
                break;
            }
        }
        if(!overflow.isEmpty())b.say("物品栏已满，腾出空位后补寄 "+overflow.size()+" 件。",GOLD);
    }
    void deliver(){
        if(b.s.active || state().delivery.isEmpty())return;
        boolean changed=false;
        while(!state().delivery.isEmpty()){
            Parcel q=state().delivery.getFirst();
            if(!b.p.getInventory().add(b.recordItem(q.id(),q.origin())))break;
            state().delivery.removeFirst();changed=true;
            b.say("仪器箱补寄  ·  "+prizes[q.id()].name(),GREEN);
        }
        if(changed){b.server.getPlayerList().saveAll();b.save();}
    }
    void retire(){
        for(int k:state().placed.keySet())if(valid(k))remove(k);
        state().placed.clear();opening=-1;overflow.clear();
    }
    void honors(){
        b.honor("found/miniatures",java.util.stream.IntStream.range(312,317).allMatch(b.gallery::collected));
        b.honor("found/picture",b.gallery.collected(311));
        b.honor("found/luggage",b.found(300,306)==6);
        b.honor("found/packed",state().packedOut>0);
    }

    static String miniState(int id,int frame){
        var state=VAULTS.get(id-312).get().defaultBlockState()
            .setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.SOUTH).setValue(STAGE,frame);
        return BlockState.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE,state).getOrThrow().toString();
    }
    static String model(BlockPos pos,String tag,int id){
        double scale=tall(id-312)?.43:.67;
        double inset=(1-scale)*.5;
        return "summon minecraft:block_display "+(pos.getX()+inset)+" "+(pos.getY()+1.08)+" "+(pos.getZ()+inset)
            +" {Tags:[\""+tag+"\"],view_range:0.45f,brightness:{block:13,sky:15},block_state:"+miniState(id,0)
            +",transformation:{scale:["+scale+"f,"+scale+"f,"+scale+"f],translation:[0f,0f,0f],left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]}}";
    }
    final int[] exhibit=new int[16],stageAt=new int[16];
    void display(int index,int id){
        if(exhibit[index]!=id){exhibit[index]=id;stageAt[index]=0;}
    }
    void animate(){
        if(b.tick%5!=0)return;
        for(int i=0;i<Math.min(16,b.homeStage()*4);i++){
            int id=exhibit[i];if(!miniature(id))continue;
            var pos=aptPoint(i,true);
            int target=b.p.distanceToSqr(pos.getX()+.5,pos.getY()+1,pos.getZ()+.5)<12.25?3:0;
            if(stageAt[i]==target)continue;
            stageAt[i]+=Integer.signum(target-stageAt[i]);
            b.cmd("data merge entity @e[type=minecraft:block_display,tag=jl.apt.item."+i+"."+id+",limit=1] {block_state:"+miniState(id,stageAt[i])+"}");
        }
    }
}
