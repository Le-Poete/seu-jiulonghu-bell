package seu;
import net.minecraft.core.component.DataComponents;

import static seu.Bell.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.*;

/** Single-player research and the transient, per-raid laptop inventories. */
final class CampusLab {
    static final int PAGE=65, TRACK=102, FIRST=280, GPU=290, MEDAL=291;
    static final int[] CYCLE={90,60,45,36};
    static final int PAY=90, BUFFER=60;
    static final int[] COST={6,0,12,16,20,24,30};
    static final String[] TOPIC={"黎曼猜想","庞加莱猜想","P 与 NP 问题","霍奇猜想",
        "伯奇与斯温纳顿-戴尔猜想","纳维–斯托克斯方程","杨–米尔斯理论和质量缺口"};
    static final String[] ICON={"spyglass","bread","comparator","amethyst_shard",
        "prismarine_crystals","water_bucket","end_crystal"};
    static final int[] SLOTS={28,29,30,31,32,33,34};
    static boolean api(int id){return TokenCurve.api(id);}

    static final class Laptop extends Block {
        Laptop(BlockBehaviour.Properties props){
            super(props);
            registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH)
                .setValue(BlockStateProperties.LIT,true));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
            b.add(BlockStateProperties.HORIZONTAL_FACING,BlockStateProperties.LIT);
        }
        @Override protected VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext c){
            return switch(s.getValue(BlockStateProperties.HORIZONTAL_FACING)){
                case SOUTH -> Block.box(1,0,0,15,10,13);
                case EAST  -> Block.box(0,0,1,13,10,15);
                case WEST  -> Block.box(3,0,1,16,10,15);
                default    -> Block.box(1,0,3,15,10,16);
            };
        }
    }
    record Site(int x,int y,int z,String name,String kind,String face,boolean desk){
        Pin pin(){return new Pin(x,y,z,name,kind);}
        boolean dorm(){return "dorm".equals(kind);}
        Direction direction(){return Direction.valueOf(face.toUpperCase(Locale.ROOT));}
    }
    static final Site[] sites=data("laptop_sites",Site[].class);
    static final int OFFSET=map.loot.length;
    static final Map<BlockPos,Integer> keys=new HashMap<>();
    static final Map<String,List<Integer>> rooms=new TreeMap<>();
    static {
        for(int i=0;i<sites.length;i++){
            Site a=sites[i];
            BlockPos pos=a.pin().pos();
            if(keys.put(pos,i+OFFSET)!=null || boxes.containsKey(pos) || ground.containsKey(pos))
                throw new IllegalArgumentException("Overlapping laptop site "+pos);
            rooms.computeIfAbsent(a.name,k->new ArrayList<>()).add(i);
        }
    }

    static int tokens(int k,Mark m){return TokenCurve.amount(k,m==null?0:m.tokens());}
    static int tokens(ItemStack v){
        int k=id(v);if(!api(k))return 0;
        var c=v.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        return TokenCurve.amount(k,c==null?0:c.copyTag().getIntOr("bell_tokens",0));
    }
    static int price(int k,Mark m){return api(k)?TokenCurve.price(tokens(k,m)):Collections31.resale(k,m==null?0:m.uses());}
    static int price(ItemStack v){
        int k=id(v);
        if(api(k))return TokenCurve.price(tokens(v));
        var c=v.get(DataComponents.CUSTOM_DATA);
        return Collections31.resale(k,c==null?0:c.copyTag().getIntOr("bell_uses",0));
    }

    static final class Research {
        // The active roll and the empty slots survive leaving and rejoining the world.
        int round=-1, target=-1, charge, gpu, work, payout;
        Map<Integer,int[]> disks=new TreeMap<>();
        Map<Integer,Mark> cards=new TreeMap<>();
        List<Mark> returns=new ArrayList<>();
        // Keep the original whole-point field for saves made before 2.1.1.
        int remainder;
        int balance(){return charge*TokenCurve.UNIT+remainder;}
        void deposit(int tokens){
            int total=balance()+tokens;
            charge=total/TokenCurve.UNIT;
            remainder=total%TokenCurve.UNIT;
        }
        int[] done=new int[TOPIC.length];
        boolean finale, celebrated;
        boolean solved(int i){return i==1 ? done[0]>=COST[0] : done[i]>=COST[i];}
        int total(){int n=0;for(int i=0;i<TOPIC.length;i++)if(solved(i))n++;return n;}
    }
    private final Bell b;
    private SimpleContainer panel;
    private int celebrateAfter;
    CampusLab(Bell game){b=game;}
    Research state(){return b.s.lab;}
    void attach(){
        panel=null;celebrateAfter=b.tick+75;
        if(b.s.lab==null)b.s.lab=new Research();
        if(b.s.active && state().round!=b.s.round)roll();
        award();
    }

    // One guaranteed download, plus independent chance for credit and a physical upgrade.
    static int[] files(Random rng,boolean dorm,int key,Research r){
        int q=rng.nextInt(100);
        int app=dorm ? (q<48?284:q<76?285:q<87?286:q<94?289:q<99?288:287)
                     : (q<33?289:q<62?288:q<74?287:q<87?284:q<96?285:286);
        int credit=-1;
        if(rng.nextInt(100)<(dorm?28:42)){
            int t=TokenCurve.roll(rng.nextDouble());
            credit=TokenCurve.tier(t);
            r.cards.put(key,new Mark(UUID.randomUUID().toString(),pin(key).name(),r.round,t));
        }
        return new int[]{app,credit,rng.nextInt(100)<(dorm?4:6)?GPU:-1};
    }
    void roll(){
        Research r=state();r.disks.clear();r.cards.clear();r.round=b.s.round;
        for(boolean dorm:new boolean[]{false,true}){
            List<List<Integer>> group=new ArrayList<>();
            for(var row:rooms.values())if(sites[row.getFirst()].dorm()==dorm)group.add(row);
            Collections.shuffle(group,b.random);
            for(int j=0;j<Math.min(group.size(),dorm?4:12);j++){
                List<Integer> row=group.get(j);
                int index=row.get(b.random.nextInt(row.size()));
                r.disks.put(index+OFFSET,files(b.random,dorm,index+OFFSET,r));
            }
        }
    }
    static Pin pin(int key){return key<OFFSET?map.loot[key]:sites[key-OFFSET].pin();}
    static String label(int key){
        return key<OFFSET?LABELS[map.models[key]]:(sites[key-OFFSET].dorm()?"宿舍笔记本":"教学笔记本");
    }
    boolean exists(int key){
        return b.s.active && key>=OFFSET && key<OFFSET+sites.length && state().disks.containsKey(key)
            && b.w.hasChunkAt(pin(key).pos()) && b.w.getBlockState(pin(key).pos()).is(LAPTOP.get());
    }
    void sync(){
        for(int i=0;i<sites.length;i++){
            Site site=sites[i];Pin a=site.pin();
            if(!b.close(a,60))continue;
            BlockPos pos=a.pos();
            BlockState old=b.w.getBlockState(pos);
            if(!old.isAir() && !old.is(LAPTOP.get()))continue;
            BlockPos below=pos.below();
            if(site.desk && b.w.isEmptyBlock(below)){
                var desk=BuiltInRegistries.BLOCK.getValue(key("mcwfurnitures:oak_desk"));
                if(desk!=null && desk!=Blocks.AIR){
                    BlockState base=desk.defaultBlockState();
                    if(base.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
                        base=base.setValue(BlockStateProperties.HORIZONTAL_FACING,site.direction());
                    b.w.setBlock(below,base,2);
                }
            }
            if(!state().disks.containsKey(i+OFFSET) || b.w.isEmptyBlock(below)){
                if(old.is(LAPTOP.get()))b.w.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
                continue;
            }
            var block=LAPTOP.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,site.direction())
                .setValue(BlockStateProperties.LIT,!b.s.searched.contains(i+OFFSET));
            if(old!=block)b.w.setBlock(pos,block,2);
        }
    }
    void retire(){
        // Never load distant terrain on extraction. Unloaded blocks reconcile on approach.
        for(int key:state().disks.keySet()){
            BlockPos pos=pin(key).pos();
            if(b.w.hasChunkAt(pos) && b.w.getBlockState(pos).is(LAPTOP.get()))
                b.w.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
        }
        state().disks.clear();state().cards.clear();celebrateAfter=b.tick+85;
    }
    SimpleContainer unpack(int key){
        if(!exists(key) || pin(key).d(b.p)>7)return null;
        int[] disk=state().disks.get(key);
        var inv=new SimpleContainer(disk.length){
            @Override public ItemStack removeItem(int slot,int amount){
                var v=super.removeItem(slot,amount);
                if(!v.isEmpty() && b.s.active && state().disks.get(key)==disk && getItem(slot).isEmpty()){
                    if(api(disk[slot]))state().cards.remove(key);
                    disk[slot]=-1;
                }
                return v;
            }
        };
        for(int j=0;j<disk.length;j++){
            int k=disk[j];if(k<0)continue;
            Mark m=api(k)?state().cards.computeIfAbsent(key,x->new Mark(UUID.randomUUID().toString(),
                pin(key).name(),b.s.round,TokenCurve.amount(k,0))):
                b.valuable(k)?new Mark(UUID.randomUUID().toString(),pin(key).name(),b.s.round):null;
            inv.setItem(j,b.recordItem(k,m));
        }
        if(b.s.searched.add(key)){
            b.ding("block.note_block.bit");
            sync();
            if(b.s.stopTarget==TRACK)b.s.stopTarget=b.running()?-3:-1;
            b.save();
        }
        return inv;
    }
    Pin nearest(){
        Pin best=null;double dist=Double.MAX_VALUE;
        for(int k:state().disks.keySet())if(!b.s.searched.contains(k)){
            Pin a=pin(k);double d=a.d(b.p);
            if(d<dist && (!b.close(a,60)||exists(k))){dist=d;best=a;}
        }
        return best;
    }
    void scan(int n,int range){
        for(int k:state().disks.keySet())if(n<6 && !b.s.searched.contains(k) && pin(k).d(b.p)<range && exists(k)){
            Pin a=pin(k);n++;
            b.w.sendParticles(ParticleTypes.HAPPY_VILLAGER,a.x()+.5,a.y()+.85,a.z()+.5,5,.16,.1,.16,0);
        }
    }

    // One unit of work is 180 steps. Capacity is shared, partial work belongs to
    // the machine, and only the completed unit is charged to the selected topic.
    static final int STEPS=180;
    String status(){
        Research r=state();
        if(r.target<0)return r.finale?"七题已归档":r.solved(0)?"请选择下一项课题":"等待第一张额度卡";
        String topic=r.target==7?"机时结算":TOPIC[r.target]+"  "+r.done[r.target]+"/"+COST[r.target];
        int secs=(STEPS-r.work+step()-1)/step();
        return topic+(r.charge==0?"  ·  还差 "+TokenCurve.label(TokenCurve.UNIT-r.remainder):"  ·  "+secs+" 秒");
    }
    int step(){return STEPS/CYCLE[state().gpu];}
    void entry(SimpleContainer inv){
        if(b.s.active){
            Pin a=nearest();
            inv.setItem(13,icon("observer","笔记本电脑",BLUE,a==null?"暂无亮屏电脑":"点击追踪  "+a.coord(),
                "亮屏可搜，暗屏可取回余物","宿舍多游戏，教学区多工程程序",status()));
        }else inv.setItem(13,icon("observer","算力工作站",GREEN,status(),
             "已存 "+TokenCurve.label(state().balance())+"  ·  GPU "+state().gpu+"/3","带回笔记本里的大模型 API 额度"));
    }
    void bind(SimpleContainer cells){panel=cells;paint();}
    void paint(){
        Research r=state();
        boolean open=r.solved(0);
        var inv=panel;
        inv.setItem(4,icon("observer",status(),GREEN,
            "已存 "+TokenCurve.label(r.balance())+"  /  2.4 亿",
            "可用 "+r.charge+" 点  ·  余 "+TokenCurve.label(r.remainder),
            "400 万 Token 一点  ·  每点 "+CYCLE[r.gpu]+" 秒",
            "世界运行时计时，出击期间也可推进","暂停、退出或额度用尽时保留进度"));
        for(int i=0;i<4;i++){
            int k=FIRST+i,amt=b.count(k),next=smallest(k);
            inv.setItem(10+i,named(prize(k,1),prizes[k].name(),amt>0?GREEN:GRAY,
                next>0?"随身 "+amt+" 张  ·  下张 "+TokenCurve.label(next):"暂无随身额度卡",
                "点击投入本档最小的一张","也可点击下方物品栏指定一张"));
        }
        inv.setItem(15,named(prize(GPU,1),"加速卡  "+r.gpu+" / 3",GOLD,
            "随身 "+b.count(GPU)+" 张  ·  永久安装",
            r.gpu==3?"已满配":"点击安装一张，每点只需 "+CYCLE[r.gpu+1]+" 秒"));
        inv.setItem(16,icon("bookshelf","校园软件库",BLUE,
            "Steam  "+b.found(284,287)+" / 3    工程程序  "+b.found(287,290)+" / 3",
            "成功带出后收录到拾光册第八、九页","可在公寓陈列，或交许师傅回收"));
        int fill=r.work*7/STEPS;
        for(int j=0;j<7;j++)inv.setItem(19+j,icon(j<fill?"lime_stained_glass_pane":"gray_stained_glass_pane",
            "下一点  "+r.work*100/STEPS+"%",j<fill?GREEN:GRAY,status()));
        for(int i=0;i<TOPIC.length;i++){
            int slot=SLOTS[i];
            if(!open && i>0){inv.setItem(slot,ItemStack.EMPTY);continue;}
            boolean done=r.solved(i), running=i==r.target;
            String action=done?"已归档":running?"当前课题":!open?"投入额度自动立项":"点击切换，保留进度";
            inv.setItem(slot,icon(done?"lime_dye":ICON[i],(running?"▶  ":"")+TOPIC[i],done?GREEN:running?GOLD:WHITE,
                i==1?"只需要大列巴就能解决吗？！！":"研究进度  "+r.done[i]+" / "+COST[i],action));
        }
        inv.setItem(40,icon(r.finale?"nether_star":"writable_book",open?"千禧年七大难题  "+r.total()+" / 7":"来自机房的便签",GOLD,
            open?(r.finale?"七星奖章已寄往候车厅":"按原版进度键查看个人荣誉"):"“黎曼那一页算完，记得翻到背面。”",
            "校园虚构研究  ·  仅消耗游戏道具"));
        if(r.finale){
            inv.setItem(38,icon("daylight_detector","开放机时",BLUE,"点击启动，按点消耗剩余额度","每点产出 "+PAY+" 校园币，点右侧领取"));
            inv.setItem(42,icon("gold_ingot","领取  "+r.payout+" 校园币",GOLD,"领取后转到账户余额"));
        }
    }
    int smallest(int k){
        int[] min={Integer.MAX_VALUE};
        for(Piece a:b.s.cargo)if(a.id()==k)min[0]=Math.min(min[0],tokens(k,a.mark()));
        b.each(v->{if(id(v)==k)min[0]=Math.min(min[0],tokens(v));});
        return min[0]==Integer.MAX_VALUE?0:min[0];
    }
    boolean consume(int k,int n,ItemStack selected){
        if(selected!=null){
            if(selected.isEmpty() || id(selected)!=k || tokens(selected)!=n)return false;
            selected.shrink(1);b.p.getInventory().setChanged();return true;
        }
        for(int j=0;j<b.s.cargo.size();j++){
            Piece a=b.s.cargo.get(j);
            if(a.id()==k && tokens(k,a.mark())==n){b.s.cargo.remove(j);return true;}
        }
        boolean[] spent={false};
        b.each(v->{if(!spent[0] && id(v)==k && tokens(v)==n){v.shrink(1);spent[0]=true;}});
        return spent[0];
    }
    void press(int slot){
        if(b.s.active || slot<0 || slot>=90)return;
        Research r=state();
        boolean card=slot>=10 && slot<=13 || slot>=54;
        if(card){
            ItemStack selected=slot<54?null:b.p.getInventory().getItem(slot>=81?slot-81:slot-45);
            int k=selected==null?FIRST+slot-10:id(selected);
            if(!api(k))return;
            int n=selected==null?smallest(k):tokens(selected);
            if(n==0){b.say("请先从仓库取出对应的额度卡。",GRAY);return;}
            if(n>TokenCurve.UNIT*BUFFER-r.balance()){
                b.say("缓存不足，卡片已保留。还可存 "+TokenCurve.label(TokenCurve.UNIT*BUFFER-r.balance()),GOLD);
                return;
            }
            if(!consume(k,n,selected))return;
            r.deposit(n);
            b.say("已投入 "+TokenCurve.label(n)+"  ·  共 "+r.charge+" 点，余 "+TokenCurve.label(r.remainder),GREEN);
            if(!r.solved(0))r.target=0;
            else if(r.finale)r.target=7;
            else if(r.target<0)b.say("额度已入账，点击下方课题启动。",GREEN);
        }else if(slot==15){
            if(r.gpu>=3 || !b.take(GPU)){b.say(r.gpu>=3?"加速卡已满。":"需要一张随身 GPU 加速卡。",GOLD);return;}
            r.gpu++;
        }else if(slot>=30 && slot<=34 && r.solved(0) && !r.solved(slot-28)){
            r.target=slot-28;
        }else if(slot==38 && r.finale){
            r.target=7;
        }else if(slot==42 && r.finale && r.payout>0){
            b.s.cash+=r.payout;r.payout=0;
        }else return;
        b.ding("block.note_block.bit");
        if(card || slot==15)b.server.getPlayerList().saveAll();
        b.save();if(panel!=null)paint();
    }
    void award(){
        Research r=state();
        if(!r.solved(0))return;
        // This branch must reveal immediately, even with a full queue of other medals.
        for(int i=0;i<=8;i++){
            if(i==8?!r.finale:i>0&&!r.solved(i-1))continue;
            String name="millennium/a0"+i;
            if(b.honored.contains(name))continue;
            var a=b.server.getAdvancements().get(key("seuraid:"+name));
            if(a==null)continue;
            var list=b.p.getAdvancements();
            if(list.getOrStartProgress(a).isDone() || list.award(a,"mark"))b.honored.add(name);
        }
    }
    void complete(int i){
        Research r=state();
        r.target=-1;
        b.say("课题归档  ·  "+TOPIC[i]+"    "+r.total()+"/7",GOLD);
        if(i==0)b.say("千禧年七大难题已揭示。庞加莱那页早已写完，剩下五页由你选择。",GREEN);
        if(r.total()==7 && !r.finale){
            r.finale=true;
            b.s.mail.add(MEDAL);b.s.gallery[MEDAL]=true;
            b.s.book.ledger.putIfAbsent("p"+MEDAL,b.s.round);
            celebrateAfter=b.tick+40;
        }
        award();b.ding("block.amethyst_block.chime");
    }
    void second(){
        Research r=state();
        if(r.target>=0 && r.charge>0){
            r.work+=step();
            if(r.work>=STEPS){
                r.charge--;r.work-=STEPS;
                if(r.target==7)r.payout+=PAY;
                else if(++r.done[r.target]>=COST[r.target])complete(r.target);
                b.save();
            }
        }
        if(!b.s.active && r.finale && !r.celebrated && b.tick>=celebrateAfter && b.sheet==null &&
            b.post==null && b.study==null && b.p.containerMenu==b.p.inventoryMenu){
            r.celebrated=true;
            b.title("成功——瘫坐眩晕","七题归档   ·   天亮了，去梅园吃早饭吧。");
            b.ding("ui.toast.challenge_complete");
            for(int i=0;i<7;i++){
                double a=i*Math.PI*2/7;
                b.w.sendParticles(ParticleTypes.END_ROD,b.p.getX()+Math.cos(a),b.p.getY()+1.6,b.p.getZ()+Math.sin(a),5,.05,.08,.05,.01);
            }
            b.save();
        }
        if(panel!=null){
            if(b.p.containerMenu==b.p.inventoryMenu || b.p.containerMenu.slots.isEmpty() || b.p.containerMenu.getSlot(0).container!=panel)panel=null;
            else paint();
        }
    }
}
