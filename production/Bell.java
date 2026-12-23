package seu;
import com.google.gson.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import noobanidus.mods.lootr.common.block.LootrBarrelBlock;
import noobanidus.mods.lootr.common.api.LootrRegistry;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.entity.ai.attributes.*;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.*;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.minecraft.commands.Commands;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.*;
import net.minecraft.server.*;
import net.minecraft.server.level.*;
import net.minecraft.network.chat.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.phys.*;
import net.minecraft.nbt.CompoundTag;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import noobanidus.mods.lootr.common.api.LootrAPI;
import noobanidus.mods.lootr.common.api.data.ILootrContainerInstance;
import com.fiw.fiw_bosses.summon.BossSpawner;
import com.fiw.fiw_bosses.config.BossConfigLoader;

@Mod("seuraid")
public class Bell {
 static final Gson gson=new GsonBuilder().disableHtmlEscaping().create();
 static <T>T data(String n,Class<T> t){try(var r=new InputStreamReader(Bell.class.getResourceAsStream("/"+n+".json"),StandardCharsets.UTF_8)){return gson.fromJson(r,t);}catch(IOException e){throw new UncheckedIOException(e);}}
 record Pin(int x,int y,int z,String name,String kind){
  BlockPos pos(){return new BlockPos(x,y,z);}
  double d(Entity p){return Math.sqrt(p.distanceToSqr(x+.5,y,z+.5));}
  String coord(){return name+"  ("+x+", "+z+")";}
 }
 record Prize(int id,String name,String story,int t,int price,String base,String color,String tier,int width,int height,String group,int food){}
 static class Plan{Pin[] ends,stops,roads,rooms,loot,boss,signs,enemies,loose;int[] models;Pin stage;int[][][] paths;}
 static final Plan map=data("jiulong",Plan.class);
 static final Prize[] prizes=Collections31.expand(data("prizes",Prize[].class));
 static final String[] modes={"漫游","标准","极限"},events={"早八危机","还差一次跑操","百团大战","快递到件","毕业歌会返场","期末周占座"};
 static final String[] bags={"backpack","copper_backpack","iron_backpack","gold_backpack","diamond_backpack","netherite_backpack"};
 static final int[] prices={0,600,1450,2950,5250,8900};
 static final int[][] pairs={{0,1},{2,3},{4,5},{6,5}};
 static final int BLUE=0x77d3ef,GOLD=0xffd175,GREEN=0x6fdfaf,RED=0xff867b,GRAY=0xb9ccda,WHITE=0xf4fbff;
 static final Pin home=new Pin(0,34,208,"候车厅","");
 static final HashMap<BlockPos,Integer> boxes=new HashMap<>();
 static {for(int i=0;i<map.loot.length;i++) boxes.put(map.loot[i].pos(),i);}
 static class State {
  StudioCampaign.Progress studio=new StudioCampaign.Progress();
  Collections31.Progress gallery31=new Collections31.Progress();
  int schema=21;Mark[] origins=new Mark[2];
  Journal book=new Journal();
  Apartment apt=new Apartment();
  CampusLab.Research lab=new CampusLab.Research();
  Vaults.State vaults=new Vaults.State();
  int lv=1,xp,credits;int[] slots={0,3,6},seals=new int[4],advanced=new int[4];
  String transcript="选好三门课，再出发。",liveBoss="";
  boolean honors,late,graduated;
  int practice,focus,cd,maxCd,react,notes,contacts,dome,bell,lockout,field=-1,grace,insight,attacks,marked,window,outside,absent;
  double dx,dy,dz,lane;
  List<Piece> cargo=new ArrayList<>();List<Pile> piles=new ArrayList<>();int uid,pack;
  int op=-1,phase,pad,begin,sealTime,sealed=-1;
  boolean ticket,fast;
  int[] order={1,2,3},opWins=new int[2],opBest=new int[2];
  List<Integer> mail=new ArrayList<>();
  int[] ground;int taken;
  int wait,spin;boolean active,used,reverse,pass,first=true;int mode=1,cash=360,round,wins,streak,best,record,earned,kills,attempt,failures,elapsed,route,exit,origin,other,progress,bonus,quest,task,required,board=-1,station=-1,depart=-1,road,beat,tab,stopTarget=-1,ring,evTimer,challenge,runner;
  int caseTier=0;int[] directions;int[] safe={-1,-1},qty={0,0};boolean[] gallery=new boolean[prizes.length],eventDone=new boolean[6],champ=new boolean[4],summoned=new boolean[4];
  Set<Integer> searched=new HashSet<>(),fired=new HashSet<>(),newItems=new HashSet<>();
  Set<String> generated=new HashSet<>();Map<String,Integer> carried=new HashMap<>();
  int[] quests=new int[3];String report="准备好后，右键金台。";
 }
 static final DeferredRegister.Blocks REG=DeferredRegister.createBlocks("seuraid");
 static final String[] TYPES={"satchel","first_aid","folio","parcel","cooler","toolbox","duffel","relic","drawer","locker","flight","crate"};
 static final String[] LABELS={"帆布书包","校医急救箱","线装档案盒","封条快递箱","保温餐箱","工科工具箱","训练提包","周年典藏匣","讲台抽屉","铁皮更衣柜","巡演器材箱","木条周转箱"};
 static final int[] HEIGHT={15,11,9,12,12,12,10,11,12,16,14,12},TIMES={12,14,16,16,13,19,12,27,15,20,19,18};
 static final BooleanProperty CHECKED=BooleanProperty.create("checked");
 static final IntegerProperty SAMPLE=IntegerProperty.create("sample",0,117);
 static final class CampusCase extends LootrBarrelBlock {
  final int kind;
  CampusCase(BlockBehaviour.Properties p,int k){super(p);kind=k;registerDefaultState(defaultBlockState().setValue(CHECKED,false));}
  @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(CHECKED);}
  @Override protected VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext c){
   return Block.box(1,0,1,15,HEIGHT[kind],15);
  }
 }
 static final class GroundFind extends Block {
  GroundFind(BlockBehaviour.Properties p){super(p);}
  @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(SAMPLE);}
  @Override protected VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext c){return Block.box(2,0,2,14,9,14);}
 }
 static final List<DeferredBlock<CampusCase>> CASES=new ArrayList<>();
 static {
  for(int i=0;i<TYPES.length;i++){int j=i;
   CASES.add(REG.registerBlock(TYPES[i],x->new CampusCase(x,j),x->x.strength(2.5f).noOcclusion().noLootTable()));
  }
 }
 final CampusLab lab=new CampusLab(this);
 static final DeferredBlock<CampusLab.Laptop> LAPTOP=REG.registerBlock("laptop",CampusLab.Laptop::new,
  b->b.strength(-1f,3600000f).noOcclusion().noLootTable().lightLevel(s->s.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)?4:0));
 static final DeferredBlock<GroundFind> DROP=REG.registerBlock("find",GroundFind::new,b->b.noCollision().noOcclusion().noLootTable().instabreak());
 void allowStates(BlockEntityTypeAddBlocksEvent e){
  for(var h:CASES)e.modify(LootrRegistry.getBarrelBlockEntity(),h.get());
 }
 static final Map<BlockPos,Integer> ground=new HashMap<>();
 static {for(int i=0;i<map.loose.length;i++)ground.put(map.loose[i].pos(),i);}
 final Vaults vaults=new Vaults(this);
 static final List<DeferredBlock<Vaults.CaseBlock>> VAULTS=new ArrayList<>();
 static {
  for(int t=0;t<Vaults.IDS.length;t++){
   int type=t;
   VAULTS.add(REG.registerBlock(Vaults.IDS[t],p->new Vaults.CaseBlock(p,type),b->b.strength(-1f,3600000f).noOcclusion().noLootTable()));
  }
 }
 static final DeferredBlock<Vaults.Top> VAULT_TOP=REG.registerBlock("vault_top",Vaults.Top::new,b->b.strength(-1f,3600000f).noOcclusion().noLootTable());
 static final int[][] POOL={
  {0,0,1,2,3,4,5,6,7,8,9,10},{12,13,14,15,16,17,18,19,20,21,22,23},
  {24,25,26,27,28,29,30,31,33,34,35,28},{36,37,38,39,40,41,42,43,44,45,46,47},
  {48,49,50,51,52,53,54,55,56,57,58,59},{60,61,62,63,64,65,66,67,68,69,70,71},
  {72,73,74,75,76,77,78,79,80,81,82,83},{84,85,86,87,88,89,90,91,92,93,94,95}};
 void rollGround(){
  s.ground=new int[map.loose.length];Arrays.fill(s.ground,-1);s.taken=0;
  for(int i=0;i<map.loose.length;i++){var a=map.loose[i];
   int rate=switch(a.name){case "start"->100;case "desk"->54;case "shelter","stage"->56;case "path"->30;case "bench","yard","ring"->38;default->45;};
   if(random.nextInt(100)>=rate)continue;
   if(a.name.equals("start")){s.ground[i]=new int[]{0,2,3,6}[random.nextInt(4)];continue;}
   int group=switch(a.kind){case "food","market","aid"->0;case "study","exam"->1;case "tech","code"->3;case "club"->4;case "sport"->5;case "parcel"->6;case "archive"->7;default->2;};
   int q=random.nextInt(1000);
   int k=q<610?random.nextInt(4):q<915?4+random.nextInt(4):q<993?8+random.nextInt(2):10+random.nextInt(2);
   s.ground[i]=POOL[group][k];
  }
 }
 boolean close(Pin a,int r){return Math.abs(p.getX()-a.x-.5)<r&&Math.abs(p.getZ()-a.z-.5)<r&&Math.abs(p.getY()-a.y)<22&&w.hasChunkAt(a.pos());}
 void setChecked(int i,boolean checked){
  Pin a=map.loot[i];BlockPos pos=a.pos();BlockState st=w.getBlockState(pos);
  if(st.getBlock() instanceof CampusCase && st.getValue(CHECKED)!=checked)w.setBlock(pos,st.setValue(CHECKED,checked),2);
 }
 static final Pin[] indoors=data("interiors",Pin[].class);
 void syncSites(){
  for(var a:indoors)if(close(a,60)&&w.isEmptyBlock(a.pos())){
    var block=BuiltInRegistries.BLOCK.getValue(key(a.kind));if(block!=null)w.setBlock(a.pos(),block.defaultBlockState(),2);
  }
  lab.sync();vaults.sync();
  if(s.ground==null||s.ground.length!=map.loose.length){rollGround();save();}
  for(int i=0;i<map.loose.length;i++){
   var a=map.loose[i];if(!close(a,67))continue;
   var q=a.pos();var bs=w.getBlockState(q);int id=s.ground[i];
   if(bs.is(DROP.get())){
    if(id<0)w.setBlock(q,Blocks.AIR.defaultBlockState(),2);
    else if(bs.getValue(SAMPLE)!=id)w.setBlock(q,bs.setValue(SAMPLE,id),2);
   }else if(id>=0&&bs.isAir())w.setBlock(q,DROP.get().defaultBlockState().setValue(SAMPLE,id),2);
  }
  for(int i=0;i<map.loot.length;i++){
   var a=map.loot[i];if(!close(a,67))continue;
   var pos=a.pos();var bs=w.getBlockState(pos);
   if(!(bs.getBlock() instanceof CampusCase)&&!s.searched.contains(i)&&(i>=602&&bs.isAir()||bs.is(Blocks.BARREL)||bs.is(LootrRegistry.getBarrelBlock()))){
    w.setBlock(pos,CASES.get(map.models[i]).get().defaultBlockState().setValue(BarrelBlock.FACING,Direction.SOUTH),2);
   }
   setChecked(i,s.searched.contains(i));
  }
 }
 int pickupDelay;String pickupText="";
 void notice(String msg){pickupDelay=tick+32;pickupText=msg;flash(msg,GOLD);}
 boolean collect(BlockPos b){
  if(!s.active||!ground.containsKey(b))return false;
  int index=ground.get(b);
  if(s.ground==null||index>=s.ground.length||s.ground[index]<0||map.loose[index].d(p)>6)return false;
  BlockState bs=w.getBlockState(b);int k=s.ground[index];
  if(!bs.is(DROP.get())||bs.getValue(SAMPLE)!=k)return false;
  if(!stow(k)){notice("行囊空间不足  ·  物品留在原处");return false;}
  s.ground[index]=-1;s.taken++;
  w.setBlock(b,Blocks.AIR.defaultBlockState(),2);save();ding("entity.item.pickup");
  notice("已拾取  "+prizes[k].name+"   +1");return true;
 }
 String looking(){
  String custom=campaign.hint();if(!custom.isEmpty())return custom;
  if(tick<pickupDelay)return pickupText;
  var hit=p.pick(p.blockInteractionRange(),1.0f,false);
  if(hit instanceof BlockHitResult r&&hit.getType()==HitResult.Type.BLOCK){
   int spot=field.find(r.getBlockPos());if(spot>=0)return field.hint(spot);
    Integer ix=ground.get(r.getBlockPos());
   if(ix!=null&&s.ground!=null&&ix<s.ground.length&&s.ground[ix]>=0){
    int k=s.ground[ix];return "右键拾取  "+prizes[k].name+"   ·   "+prizes[k].width+"×"+prizes[k].height+"   ·   "+prizes[k].price+" 币";
   }
   Integer vault=Vaults.keys.get(r.getBlockPos());if(vault!=null&&vaults.exists(vault))return vaults.hint(vault);
   Integer laptop=CampusLab.keys.get(r.getBlockPos());
   if(laptop!=null && lab.exists(laptop))return CampusLab.label(laptop)+(s.searched.contains(laptop)?"    已搜索 · 右键查看余物":"    右键搜索");
   Integer j=boxes.get(r.getBlockPos());
   if(j!=null)return LABELS[map.models[j]]+(s.searched.contains(j)?"    已翻找":"    右键翻找");
  }
  return "";
 }

 // Grid records are the sole inventory of campus finds while a raid is active.
 record Piece(int key,int id,int x,int y,int r,Mark mark){ Piece(int key,int id,int x,int y,int r){this(key,id,x,y,r,null);} Piece {r=(prizes[id].width==prizes[id].height)?0:r&1;} }
 record Pile(int key,int id,int x,int y,int z,Mark mark){}
 record Offer(int key,int id,String name,ItemStack stack){}
 record Sheet(int session,long rev,int cols,int rows,List<Piece> goods,int tier,List<Piece> locked,List<Offer> offers,String origin,String note,boolean active){}
 static final int[] COL={3,6,9,9,9,9},ROW={3,3,3,4,5,6};
 static final String[] packNames={"布包","铜包","铁包","金包","钻石包","下界合金包"};
 // Campus finds always occupy the complete width by height rectangle.
 static {
  for(int i=0;i<prizes.length;i++){
   Prize q=prizes[i];
   if(q.id!=i||q.width<1||q.height<1||q.width>3||q.height>3||(q.width*q.height>6&&i!=Vaults.SEALED))
    throw new IllegalArgumentException("Invalid campus dimensions "+i);
  }
 }
 static int area(int i){return prizes[i].width*prizes[i].height;}
 static int span(int i,int r,int axis){return ((r^axis)&1)==0?prizes[i].width:prizes[i].height;}
 static int turns(int id){return prizes[id].width==prizes[id].height?1:2;}
 static boolean has(Piece a,int x,int y){
  return x>=a.x&&x<a.x+span(a.id,a.r,0)&&y>=a.y&&y<a.y+span(a.id,a.r,1);
 }
 static boolean fits(List<Piece> list,int cols,int rows,Piece a){
  int w=span(a.id,a.r,0),h=span(a.id,a.r,1);
  if(a.x<0||a.y<0||a.x>cols-w||a.y>rows-h)return false;
  for(Piece v:list)if(v.key!=a.key&&a.x<v.x+span(v.id,v.r,0)&&a.x+w>v.x&&a.y<v.y+span(v.id,v.r,1)&&a.y+h>v.y)return false;
  return true;
 }
 static Piece place(List<Piece> list,int tier,int id,int key){
  for(int y=0;y<ROW[tier];y++)for(int x=0;x<COL[tier];x++)for(int r=0;r<turns(id);r++){
   Piece a=new Piece(key,id,x,y,r);
   if(fits(list,COL[tier],ROW[tier],a))return a;
  }return null;
 }
 // At most 54 bits. Explore a free corner, group equal rectangles, then fill singletons.
 static final class Layout {
  final int cols,rows;
  final List<Piece> pieces,placed=new ArrayList<>();
  final long full;
  int work=40000;
  Layout(int pack,List<Piece> src){
   this(COL[pack],ROW[pack],src);
  }
  Layout(int width,int height,List<Piece> src){
   cols=width;rows=height;full=(1L<<(cols*rows))-1;
   pieces=new ArrayList<>(src);
   pieces.sort(Comparator.comparingInt((Piece a)->area(a.id)).thenComparingInt(a->prizes[a.id].t).reversed());
  }
  boolean search(long taken,int free){
   if(--work<0||free<0)return false;
   if(pieces.isEmpty())return true;
   long holes=full&~taken;
   if(holes==0)return false;
   if(area(pieces.get(0).id)==1){
    for(Piece v:pieces){int q=Long.numberOfTrailingZeros(holes);holes&=holes-1;placed.add(new Piece(v.key,v.id,q%cols,q/cols,0,v.mark));}
    return true;
   }
   int pos=Long.numberOfTrailingZeros(holes),x=pos%cols,y=pos/cols,seen=0;
   for(int i=0;i<pieces.size();i++){
    Piece p=pieces.get(i);int a=area(p.id);
    if(a==1&&free>0)break;
    if((seen&(1<<a))!=0)continue;
    seen|=1<<a;
    for(int r=0;r<turns(p.id);r++){
     int w=span(p.id,r,0),h=span(p.id,r,1);
     if(x+w>cols||y+h>rows)continue;
     long mask=0;for(int j=0;j<h;j++)mask|=((1L<<w)-1)<<(pos+cols*j);
     if((taken&mask)!=0)continue;
     pieces.remove(i);placed.add(new Piece(p.key,p.id,x,y,r,p.mark));
     if(search(taken|mask,free))return true;
     placed.removeLast();pieces.add(i,p);
     if(work<=0)return false;
    }
   }
   return free>0&&search(taken|(1L<<pos),free-1);
  }
  List<Piece> solve(){
   int total=0;for(Piece p:pieces)total+=area(p.id);
   return search(0,cols*rows-total)?placed:null;
  }
 }
 void checkLayout(){
  if(s.cargo.isEmpty())return;
  boolean ok=true;
  for(Piece a:s.cargo)if(a.r<0||a.r>=turns(a.id)||!fits(s.cargo,COL[s.pack],ROW[s.pack],a)){ok=false;break;}
  if(ok||tidy())return;
  var old=new ArrayList<>(s.cargo);s.cargo.clear();
  for(Piece a:old){
   Piece q=place(s.cargo,s.pack,a.id,a.key);
   if(q!=null)s.cargo.add(new Piece(q.key,q.id,q.x,q.y,q.r,a.mark));else if(s.active)spill(a.id,a.mark);else if(CampusLab.api(a.id)&&a.mark!=null&&a.mark.tokens>0)s.lab.returns.add(a.mark);else s.mail.add(a.id);
  }
 }
 boolean takeAt(int id,boolean manual,int x,int y,int r,Mark origin){
  if(!manual)return stow(id,origin);
  Piece v=new Piece(s.uid+1,id,x,y,r,origin);
  if(!fits(s.cargo,COL[s.pack],ROW[s.pack],v))return false;
  s.uid++;s.cargo.add(v);return true;
 }

 int areaUsed(){int n=0;for(Piece it:s.cargo)n+=area(it.id);return n;}
 int tierFromBag(){int[] top={-1};each(v->{if(bag(v))for(int j=0;j<bags.length;j++)if(reg(v).equals("sophisticatedbackpacks:"+bags[j]))top[0]=Math.max(j,top[0]);});return top[0];}
 // Keep the physical backpack (including its storage UUID) with the player save.
 // Only the nine quick slots hold ordinary inventory while inside the raid.
 static final String BAR16="seuraid:gear16",RETURN16="seuraid:returns16";
 static boolean add16(ItemStack[] slots,ItemStack v){
  int left=v.getCount();
  for(int i=0;i<9&&left>0;i++){
   ItemStack a=slots[i];if(a.isEmpty()||!ItemStack.isSameItemSameComponents(a,v))continue;
   int n=Math.min(left,a.getMaxStackSize()-a.getCount());if(n>0){slots[i]=a.copyWithCount(a.getCount()+n);left-=n;}
  }
  for(int i=0;i<9&&left>0;i++)if(slots[i].isEmpty()){
   int n=Math.min(left,v.getMaxStackSize());slots[i]=v.copyWithCount(n);left-=n;
  }
  return left==0;
 }
 boolean putHotbar(ItemStack v){
  if(v.isEmpty())return true;
  if(id(v)>=0||bag(v))return false;
  Inventory inv=p.getInventory();ItemStack[] q=new ItemStack[9];
  for(int i=0;i<9;i++)q[i]=inv.getItem(i);
  if(!add16(q,v))return false;
  for(int i=0;i<9;i++)if(inv.getItem(i)!=q[i])inv.setItem(i,q[i]);
  inv.setChanged();return true;
 }
 boolean linked16(ItemStack v){
  return net.p3pp3rf1y.sophisticatedcore.linkedstorage.LinkedStorageStackLifecycle.classifyEndpoint(v)!=
         net.p3pp3rf1y.sophisticatedcore.linkedstorage.LinkedStorageEndpointStackState.UNLINKED;
 }
 CompoundTag receipt16(int round){
  CompoundTag a=new CompoundTag();a.putInt("round",round);a.putString("owner",p.getStringUUID());return a;
 }
 boolean owns16(CompoundTag a){
  return a.getIntOr("round",-1)==s.round&&p.getStringUUID().equals(a.getStringOr("owner",""));
 }
 void hold16(CompoundTag a,ItemStack v){
  int n=a.getIntOr("size",0);a.put("stack"+n,ItemStack.CODEC.encodeStart(w.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE),v).getOrThrow());a.putInt("size",n+1);
 }
 boolean return16(){
  var store=p.getPersistentData();if(s.active||!store.contains(RETURN16))return true;
  var a=store.getCompoundOrEmpty(RETURN16);if(!owns16(a))return false;
  var ops=w.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
  for(int i=0;i<a.getIntOr("size",0);i++){
   String name="stack"+i;if(!a.contains(name))continue;
   var decoded=ItemStack.CODEC.parse(ops,a.get(name)).result();if(decoded.isEmpty())return false;
   ItemStack v=decoded.get();p.getInventory().add(v);
   if(!v.isEmpty()){a.put(name,ItemStack.CODEC.encodeStart(ops,v).getOrThrow());return false;}
   a.remove(name);
  }
  store.remove(RETURN16);return true;
 }
 void settleBar16(boolean win){
  var store=p.getPersistentData();var a=store.getCompoundOrEmpty(BAR16);store.remove(BAR16);
  if(win&&owns16(a)){
   store.put(RETURN16,a);
   if(!return16())say("请在候车厅腾出空格，寄存装备会自动归还。",GOLD);
  }
 }
 boolean prepareBar16(){
  if(!return16()){say("请腾出空格领取寄存装备后再出击。",GOLD);return false;}
  Inventory inv=p.getInventory();int slot=-1,tier=0,bread=0;
  boolean compass=false,bell=false,guide=false;
  ItemStack bagItem=raw("sophisticatedbackpacks:backpack");
  List<ItemStack> ordinary=new ArrayList<>();
  for(int i=0;i<inv.getContainerSize();i++){
   ItemStack v=inv.getItem(i);if(v.isEmpty()||id(v)>=0)continue;
   if(bag(v)){
    if(slot>=0||v.getCount()!=1){say("每次出击可带一个背包。把多余的背包存进两侧仓库。",GOLD);return false;}
    if(linked16(v)){say("请换用独立背包出击。",GOLD);return false;}
    slot=i;bagItem=v;tier=Arrays.asList(bags).indexOf(reg(v).substring("sophisticatedbackpacks:".length()));
    if(tier<0){say("请选择六级行囊中的一种背包。",GOLD);return false;}
   }else if(i<36)ordinary.add(v);
   else {if(v.is(Items.BREAD))bread+=v.getCount();compass|=id(v)==-2;bell|=id(v)==-3;guide|=reg(v).equals("modonomicon:modonomicon");}
  }
  var h=BackpackWrapper.fromStack(bagItem).getInventoryHandler();
  for(int j=0;j<h.size();j++){
   ItemStack v=h.getStackInSlot(j);if(v.isEmpty())continue;
   if(bag(v)){say("请先取出嵌套背包。",GOLD);return false;}
   if(id(v)<0)ordinary.add(v);
  }
  for(ItemStack v:ordinary){
   if(v.is(Items.BREAD))bread+=v.getCount();compass|=id(v)==-2;bell|=id(v)==-3;guide|=reg(v).equals("modonomicon:modonomicon");
  }
  if(bread<6)ordinary.add(new ItemStack(Items.BREAD,6-bread));
  int reserve=(compass?0:1)+(bell?0:1)+(guide?0:1);
  ItemStack[] q=new ItemStack[9];boolean fits=false;
  // Retain selected slots whenever possible. Compact split stacks only if necessary.
  for(int pass=0;pass<2&&!fits;pass++){
   Arrays.fill(q,ItemStack.EMPTY);int first=0;
   if(pass==0)for(int i=0;i<9;i++){
    ItemStack v=inv.getItem(i);if(!v.isEmpty()&&id(v)<0&&!bag(v)){q[i]=v.copy();first++;}
   }
   fits=true;for(int j=first;j<ordinary.size();j++)if(!add16(q,ordinary.get(j))){fits=false;break;}
   if(Arrays.stream(q).filter(ItemStack::isEmpty).count()<reserve)fits=false;
  }
  if(!fits){say("普通装备和包内补给需装入 9 格快捷栏，含行动面板、铃、手册和口粮。请先入仓。",GOLD);return false;}
  CompoundTag a=receipt16(s.round+1);hold16(a,bagItem);
  if(!loadBag(tier))return false;
  for(int j=0;j<h.size();j++)if(!h.getStackInSlot(j).isEmpty())h.setStackInSlot(j,ItemStack.EMPTY);
  p.getPersistentData().put(BAR16,a);
  if(slot>=36)inv.setItem(slot,ItemStack.EMPTY);
  for(int i=0;i<36;i++)inv.setItem(i,i<9?q[i]:ItemStack.EMPTY);
  inv.setChanged();tools();return true;
 }
 void guardBar16(){
  if(!s.active)return;
  var data=p.getPersistentData();var a=data.getCompoundOrEmpty(BAR16);boolean old=!owns16(a);
  if(old)a=receipt16(s.round);
  var inv=p.getInventory();int overflow=0;
  // Seal legacy bags intact. There is never a usable physical backpack during play.
  for(int i=0;i<inv.getContainerSize();i++){
   ItemStack v=inv.getItem(i);if(v.isEmpty()||!bag(v))continue;
   hold16(a,v);inv.setItem(i,ItemStack.EMPTY);
  }
  for(int i=0;i<inv.getContainerSize();i++){
   ItemStack v=inv.getItem(i);if(v.isEmpty())continue;
   int k=id(v);
   if(k>=0){inv.setItem(i,ItemStack.EMPTY);for(int j=0;j<v.getCount();j++){Mark m=readMark(v);if(!stow(k,m))spill(k,m);}continue;}
   if(i<9||i>=36)continue;
   if(!putHotbar(v)){
    if(old){hold16(a,v);overflow++;}
    else p.spawnAtLocation(w,v.copy());
   }
   inv.setItem(i,ItemStack.EMPTY);
  }
  if(old){data.put(BAR16,a);if(overflow>0)say("已迁移旧局，"+overflow+" 组超额物品将在成功撤离后归还。",GOLD);}
 }
 void pickup16(ItemEntityPickupEvent.Pre e){
  if(e.getPlayer()!=p||s==null||!s.active||e.canPickup().isFalse())return;
  e.setCanPickup(net.minecraft.util.TriState.FALSE);
  var drop=e.getItemEntity();
  if(drop.isRemoved()||drop.hasPickUpDelay()||drop.getTarget()!=null&&!drop.getTarget().equals(p.getUUID()))return;
  var v=drop.getItem();if(v.isEmpty()||bag(v))return;
  int k=id(v);int before=v.getCount();ItemStack copy=v.copy();
  if(k<0){if(!putHotbar(v))return;v.setCount(0);}
  else {while(!v.isEmpty()&&stow(k,readMark(v)))v.shrink(1);if(v.getCount()==before)return;if(sheet!=null)refresh("");}
  net.neoforged.neoforge.event.EventHooks.fireItemPickupPost(drop,p,copy);
  int n=before-v.getCount();p.take(drop,n);if(v.isEmpty()){drop.discard();v.setCount(n);}else drop.setItem(v.copy());
  p.awardStat(net.minecraft.stats.Stats.ITEM_PICKED_UP.get(copy.getItem()),n);p.onItemPickup(drop);
 }
 void closeBag16(PlayerContainerEvent.Open e){
  if(p!=null&&p==e.getEntity()&&s!=null&&s.active&&e.getContainer() instanceof net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer)p.closeContainer();
 }
 boolean loadBag(){return loadBag(tierFromBag());}
 boolean loadBag(int tier){
  if(tier<0){say("请在物品栏腾出一格并领取基础背包。",RED);return false;}
  List<Integer> ids=new ArrayList<>();List<Mark> marks=new ArrayList<>();for(Piece a:s.cargo){ids.add(a.id);marks.add(a.mark);}
  each(v->{int k=id(v);if(k>=0&&k!=32)for(int n=0;n<v.getCount();n++){ids.add(k);marks.add(readMark(v));}});
  List<Piece> all=new ArrayList<>();int key=s.uid;
  for(int i:ids){
   if(CampusLab.api(i)){say("出击前请将 API 额度存入算力工作站或仓库。",GOLD);return false;}
   if(Collections31.relic(i)){say("请先在 /jl 典藏馆入藏或将藏品存入仓库。",GOLD);return false;}
   if(i==Vaults.SEALED || Vaults.miniature(i)){say("请先把微缩模型放进仓库或展柜。",GOLD);return false;}
   if(i==CampusLab.MEDAL){say("请先将七星奖章存入仓库或公寓展柜。",GOLD);return false;}
   if(i>=118&&i<=123){say("专场纪念品请先存入候车厅仓库或回收。",GOLD);return false;}
   all.add(new Piece(++key,i,0,0,0,marks.get(all.size())));
  }
  List<Piece> test=new Layout(tier,all).solve();
  if(test==null){say("无法排入 "+COL[tier]+"×"+ROW[tier]+" 行囊，先把多余物资入仓或回收。",GOLD);return false;}
  each(v->{if(id(v)>=0)v.setCount(0);});
  s.pack=tier;s.cargo=test;s.uid=key;s.piles.clear();return true;
 }
 boolean tidy(){
  List<Piece> dest=new Layout(s.pack,s.cargo).solve();
  if(dest==null)return false;s.cargo=dest;return true;
 }
 boolean stow(int id){return stow(id,stamp(id));}
 boolean stow(int id,Mark m){
  Piece q=place(s.cargo,s.pack,id,s.uid+1);if(q==null)return false;
  s.uid++;s.cargo.add(new Piece(q.key,q.id,q.x,q.y,q.r,m));return true;
 }
 void spill(int k){spill(k,stamp(k));}
 void spill(int k,Mark origin){
  s.piles.add(new Pile(++s.uid,k,p.getBlockX(),p.getBlockY(),p.getBlockZ(),origin));
  notice(prizes[k].name+"留在脚边  ·  E 拾取");say(prizes[k].name+"  ·  脚边  ("+p.getBlockX()+", "+p.getBlockZ()+")  按 E 整理",GOLD);
 }
 boolean nextTo(Pile f){return p.distanceToSqr(f.x+.5,f.y+.5,f.z+.5)<=16;}
 void looseGlints(){
  boolean shown=false;for(Pile f:s.piles)if(p.distanceToSqr(f.x+.5,f.y+.5,f.z+.5)<225){
   w.sendParticles(ParticleTypes.END_ROD,f.x+.5,f.y+.24,f.z+.5,2,.2,.1,.2,0);
   if(!shown&&nextTo(f)){shown=true;if(tick%80==0&&s.progress==0)notice("脚边有物资  ·  E 查看");}
  }
 }
 void realOut(){
  for(Piece a:new ArrayList<>(s.cargo))if(a.id==32||p.getInventory().add(recordItem(a.id,a.mark)))s.cargo.remove(a);
  if(!s.cargo.isEmpty())say("物品栏已满，余下 "+s.cargo.size()+" 件仍在行囊，按 E 取出。",GOLD);
 }
 static final int[] CASE_W={1,2,2,3,3},CASE_H={2,2,3,3,4};
 static String caseName(int t){return CASE_W[t]+"×"+CASE_H[t];}
 static int caseSlot(int t,int i){return 10+i/CASE_W[t]*9+i%CASE_W[t];}
 List<Piece> secured(){
  List<Piece> out=new ArrayList<>();int w=CASE_W[s.caseTier];
  for(int i=0;i<s.safe.length;i++)if(s.safe[i]>=0)
   out.add(new Piece(i,s.safe[i],i%w,i/w,s.directions!=null&&i<s.directions.length?s.directions[i]:0,safeMark(i)));
  return out;
 }
 void setSafe(int t,List<Piece> goods){
  int w=CASE_W[t],n=w*CASE_H[t];
  int[] a=new int[n],r=new int[n],q=new int[n];Arrays.fill(a,-1);Mark[] m=new Mark[n];
  for(Piece v:goods){
   int k=v.x+v.y*w;
   for(int j=0;j<span(v.id,v.r,1);j++)for(int i=0;i<span(v.id,v.r,0);i++)a[k+j*w+i]=-2;
   a[k]=v.id;r[k]=v.r;q[k]=1;m[k]=v.mark;
  }
  s.safe=a;s.qty=q;s.directions=r;s.caseTier=t;s.origins=m;
 }
 void initSafe(){
  int t=Math.clamp(s.caseTier,0,4);
  s.caseTier=t;
  var list=secured();int w=CASE_W[t],h=CASE_H[t];
  if(s.safe.length==w*h&&s.directions!=null&&s.directions.length==w*h&&list.stream().allMatch(v->fits(list,w,h,v))){
   setSafe(t,list);return;
  }
  var packed=new Layout(w,h,list).solve();
  if(packed!=null){setSafe(t,packed);return;}
  List<Piece> kept=new ArrayList<>();
  for(Piece v:list){
    var next=new ArrayList<>(kept);next.add(v);var fit=new Layout(w,h,next).solve();
    if(fit==null)s.mail.add(v.id);else kept=fit;
  }
  setSafe(t,kept);
 }
 boolean protect(int id){return protect(id,stamp(id));}
 boolean protect(int id,Mark origin){
  if(id<0||id>=prizes.length||!Collections31.canProtect(id)||id==32||id>=118&&id<=123||CampusLab.api(id)||id==CampusLab.MEDAL||id==Vaults.SEALED||Vaults.miniature(id))return false;
  int t=s.caseTier,w=CASE_W[t],h=CASE_H[t];
  var list=secured();
  for(int y=0;y<h;y++)for(int x=0;x<w;x++)for(int r=0;r<turns(id);r++){
   Piece a=new Piece(-1,id,x,y,r,origin);
   if(fits(list,w,h,a)){list.add(a);setSafe(t,list);return true;}
  }
  list.add(new Piece(-1,id,0,0,0,origin));
  var sorted=new Layout(w,h,list).solve();if(sorted==null)return false;
  setSafe(t,sorted);return true;
 }
 void emptySafe(int i){var list=secured();list.removeIf(v->v.key==i);setSafe(s.caseTier,list);}
 void vaultMenu(SimpleContainer menu){
  int t=s.caseTier,w=CASE_W[t];
  menu.setItem(4,icon("ender_chest","安全箱  "+caseName(t),GOLD,"下方点击存入，箱内点击取回","可自动旋转，不收一卡通与行动奖品"));
  var list=secured();
  for(int i=0;i<s.safe.length;i++){
   int slot=caseSlot(t,i);
   menu.setItem(slot,s.safe[i]==-1?icon("light_blue_stained_glass_pane","空位",BLUE):s.safe[i]==-2?
    icon("cyan_stained_glass_pane","已占用",GRAY,"点击取回整件物品"):recordItem(s.safe[i],safeMark(i)));
  }
  for(int tier=1;tier<=4;tier++){
   boolean owned=tier<=t,next=tier==t+1;
   menu.setItem(14+(tier-1)*9,icon(owned?"lime_dye":next?"writable_book":"gray_dye",
    caseName(tier)+(owned?"   已解锁":tier==4?"   纪念":"   委托"),owned?GREEN:next?GOLD:GRAY,tierHelp[tier],"点击查看八方联络簿"));
  }
 }
 void vaultClick(int slot){
  int t=s.caseTier;
  for(int tier=1;tier<=4;tier++)if(slot==14+(tier-1)*9){queue=62;return;}
  for(int i=0;i<s.safe.length;i++)if(slot==caseSlot(t,i)){
   for(Piece v:secured())if(has(v,i%CASE_W[t],i/CASE_W[t])){
    if(!p.getInventory().add(recordItem(v.id,v.mark))){say("请先在整备区腾出一格。",GOLD);return;}
    emptySafe(v.key);queue=1;save();return;
   }
  }
 }
 volatile MinecraftServer inputOwner;
 volatile int searchTotal,searchLeft,remaining=1200;
 volatile Sheet sheet;int session;long revision;int boxId=-1;Container browse;
 void closePack(){
  field.close();
  if(inspect>=0&&inspect==boxId){inspect=-1;inspectTime=0;}
  searchLeft=searchTotal=0;sheet=null;browse=null;boxId=-1;session++;
 }
 void requestPack(MinecraftServer run){
  if(studio.editing(p))return;
  run.execute(()->{
   if(inputOwner==run&&server==run&&s!=null&&p!=null&&!fatal&&p.containerMenu==p.inventoryMenu&&
     sheet==null&&study==null&&queue<0&&inspect<0&&s.wait<=0)showPack(-1,null);
  });
 }
 void showPack(int box,Container inv){
  if(p==null||fatal)return;
  if(p.containerMenu!=p.inventoryMenu)p.closeContainer();
  session++;boxId=box;browse=inv;
  searchLeft=searchTotal=box>=0&&box==inspect?inspectTime:0;
  if(!s.active&&s.cargo.isEmpty())s.pack=Math.max(0,tierFromBag());
  refresh(Vaults.valid(box)?vaults.message(box):"");CargoPanel.appear(this,session);
 }
 void refresh(String line){
  List<Offer> offers=new ArrayList<>();
  if(browse!=null)for(int j=0;j<browse.getContainerSize();j++){
   ItemStack v=browse.getItem(j);if(v.isEmpty())continue;int k=id(v);
   offers.add(new Offer(j,k,k>=0?prizes[k].name:v.getHoverName().getString(),v.copy()));
  }
  for(Pile f:s.piles)if(searchLeft==0&&s.active&&nextTo(f))offers.add(new Offer(-f.key-1,f.id,"脚边 · "+prizes[f.id].name,recordItem(f.id,f.mark)));
  sheet=new Sheet(session,++revision,COL[s.pack],ROW[s.pack],List.copyOf(s.cargo),s.caseTier,List.copyOf(secured()),List.copyOf(offers),boxId<0?(s.active?"脚边物资":"候车厅"):boxLabel(boxId),line,s.active);
 }
 static Pin boxPin(int k){return Expedition31.valid(k)?Expedition31.sites[k-Expedition31.BASE].pin():Vaults.valid(k)?Vaults.site(k).pin():CampusLab.pin(k);}
 static String boxLabel(int k){return Expedition31.valid(k)?instance.field.label(k):Vaults.valid(k)?Vaults.label(k):CampusLab.label(k);}
 boolean leftBox(int k){
  if(!s.active || boxPin(k).d(p)>7)return true;
  if(Expedition31.valid(k))return !field.visible(Expedition31.sites[k-Expedition31.BASE]);
  return Vaults.valid(k)?!vaults.exists(k):k>=CampusLab.OFFSET&&!lab.exists(k);
 }
 // A new inspection result can arrive while the player is holding a previously revealed item.
 static boolean addedReveals(Sheet before,Sheet after){
  if(before==null||after==null||before.session()!=after.session()||after.offers().size()<=before.offers().size()||
     !before.goods().equals(after.goods())||!before.locked().equals(after.locked()))return false;
  for(var old:before.offers()){
   boolean kept=false;
   for(var q:after.offers())if(q.key()==old.key()&&q.id()==old.id()){kept=true;break;}
   if(!kept)return false;
  }
  return true;
 }
 void send(Sheet stamp,String action,int key,int x,int y,int r){
  var run=server;if(run==null)return;
  run.execute(()->{
   if(run!=server||s==null||p==null||fatal||(sheet!=stamp&&!addedReveals(stamp,sheet))||session!=stamp.session||stamp.active!=s.active)return;
   if(browse!=null&&(boxId<0||leftBox(boxId))){closePack();return;}
   if(action.equals("vault")&&!s.active){closePack();queue=1;return;}
   String result=handle(action,key,x,y,r);
   if(result.startsWith("✓")){ding("ui.button.click");save();}
   refresh(result);
  });
 }
 String handle(String op,int key,int x,int y,int r){
  String no="没有连续空间，可按 R 旋转或整理";String ok="✓ 已放入行囊";
  boolean manual=op.equals("place");if(manual)no="此处有重叠或越界，物品仍在原处";
  if(manual||op.equals("take")){
   if(!s.active)return "仅在行动中可用";
   if(searchLeft>0)return "正在翻找";
   if(key<0){for(Pile f:new ArrayList<>(s.piles))if(-f.key-1==key&&nextTo(f)){
     if(!takeAt(f.id,manual,x,y,r,f.mark))return no;s.piles.remove(f);return ok;}return "物品已不在附近";}
   if(browse==null||key>=browse.getContainerSize())return "已离开容器";
   var v=browse.getItem(key);if(v.isEmpty())return "此格已空";
   int k=id(v);if(k<0){if(manual)return "普通补给请单击收入快捷栏";if(!putHotbar(v.copyWithCount(1)))return "快捷栏已满";}
   else if(!takeAt(k,manual,x,y,r,readMark(v)))return no;
   browse.removeItem(key,1);browse.setChanged();return k<0?"✓ 已放入快捷栏":ok;
  }
  if(op.equals("tidy"))return tidy()?"✓ 已重新排列":"保留原布局，试试手动旋转";
  if(op.equals("safeOut")){
   if(key<0||key>=s.safe.length||s.safe[key]<0)return "";
   if(s.active){if(!stow(s.safe[key],safeMark(key)))return no;}
   else if(!p.getInventory().add(recordItem(s.safe[key],safeMark(key))))return "物品栏已满";
   emptySafe(key);return s.active?ok:"✓ 已取到物品栏";
  }
  for(int i=0;i<s.cargo.size();i++){
   var a=s.cargo.get(i);if(a.key!=key)continue;
   if(op.equals("move")){
    var q=new Piece(key,a.id,x,y,r,a.mark);if(!fits(s.cargo,COL[s.pack],ROW[s.pack],q))return "位置重叠或越界";
    s.cargo.set(i,q);return "✓ 已移动";
   }
   if(op.equals("safe")){if(!protect(a.id,a.mark))return a.id==Vaults.SEALED||Vaults.miniature(a.id)?"整箱与模型需成功撤离":CampusLab.api(a.id)?"API 额度需随身带出，不能保护":a.id==32||a.id>=118&&a.id<=123?"一卡通和行动奖品不可保护":"安全箱放不下这件物资";s.cargo.remove(i);return "✓ 已保护";}
   if(op.equals("eat")&&s.active){
     if(a.id>=Collections31.FIRST){
       String result=gallery.use(a.id);
       if(result.startsWith("✓"))s.cargo.remove(i);
       return result;
     }
    int amt=prizes[a.id].food;
    if(a.id>=124&&a.id<=139){
      if(s.book.medical>0)return "包扎间隔  "+(s.book.medical+19)/20+" 秒";
      if(p.getHealth()>=p.getMaxHealth())return "无需治疗";
      s.book.medical=160;p.heal(amt);s.cargo.remove(i);ding("item.armor.equip_leather");return "✓ 已包扎";
    }if(amt<1)return "这件物品不能食用";
    if(p.getFoodData().getFoodLevel()>=20&&p.getHealth()>=p.getMaxHealth())return "体力充足，留到稍后";
    if(s.slots[2]==7){p.heal(s.lv>=18?3:2);s.cd=Math.max(0,s.cd-80);}
    p.getFoodData().setFoodLevel(Math.min(20,p.getFoodData().getFoodLevel()+amt));p.heal(Math.min(3f,.35f*amt));
    s.cargo.remove(i);ding("entity.generic.eat");return "✓ 已食用";
   }
   if(op.equals("unpack")){
    if(!s.active){if(!p.getInventory().add(recordItem(a.id,a.mark)))return "物品栏已满";s.cargo.remove(i);return "✓ 已取到物品栏";}
    spill(a.id,a.mark);s.cargo.remove(i);return "✓ 已卸到脚边，本局可捡回";
   }
  }return "请先选中物品";
 }

 static final String[] acts={"穹顶来信","九曲回潮"};
 // Optional map metadata. The original campaign works without a fold.json.
 record Fold(boolean folded,int[][] sites,int[] track,int[] lengths){
  Fold{
   if(!folded){
    sites=new int[][]{{-50,540},{-68,536},{-32,536},{-50,557},{-472,38},{-472,29},{-472,18},{-472,7}};
    track=new int[]{1900,-246};
   }
   if(sites==null||sites.length!=8||Arrays.stream(sites).anyMatch(v->v==null||v.length!=2)
      ||track==null||track.length!=2||Arrays.equals(sites[4],sites[7]))
    throw new IllegalArgumentException("fold.json 需要 8 个活动点和 1 个田径场坐标，潮汐首尾不能重合");
  }
  Pin site(int i,String name){return new Pin(sites[i][0],65,sites[i][1],name,"");}
 }
 static final Fold fold=Bell.class.getResource("/fold.json")==null?new Fold(false,null,null,null):data("fold",Fold.class);
 static final boolean triad=Bell.class.getResource("/triad.json")!=null;
 static final int[][][] campusGuides=triad?data("triad_paths",int[][][].class):null;
 static final Pin runningTrack=new Pin(fold.track[0],65,fold.track[1],"桃园田径场","");
 static final Pin[][] sites={{
  fold.site(0,"草坪 · 星图台"),fold.site(1,"西侧 · 初弦"),
  fold.site(2,"东侧 · 望月"),fold.site(3,"南侧 · 归星")},{
  fold.site(4,"九曲桥 · 潮汐暗房"),fold.site(5,"第一片 · 桥灯"),
  fold.site(6,"第二片 · 倒影"),fold.site(7,"第三片 · 夏天")}};
 static final int[][][] guide=data("specialpaths",int[][][].class);
 int launchType=-1;
 void launch(int kind){
  if(s.active)return;
  launchType=kind;try{start(kind==0?1:2,false);}finally{launchType=-1;}
 }
 void beginOp(){
  s.op=launchType;s.phase=-1;s.pad=0;s.sealed=-1;s.sealTime=0;s.begin=0;s.ticket=false;s.fast=false;
  s.order=new int[]{1,2,3};
  if(s.op<0)return;
  s.stopTarget=-3;
  if(s.op==0){
   for(int j=2;j>0;j--){int k=random.nextInt(j+1);int v=s.order[k];s.order[k]=s.order[j];s.order[j]=v;}
   say("大草坪  ·  找到金色罗盘，再按引导依次点亮三座星盘。",GOLD);
  }else{
   s.exit=0;s.other=2;
   say("九曲桥  ·  退潮时站在铜框内冲洗。可随时封存，带出才算完成。",BLUE);
  }
 }
 boolean running(){return s.op>=0&&s.phase<4;}
 Pin opGoal(){
  if(s.phase<0||s.phase>=3)return sites[s.op][0];
  return sites[s.op][s.order[s.phase]];
 }
 int opLeft(){return Math.max(0,((s.op==0?150:100)*20-(s.elapsed-s.begin)+19)/20);}
 int tideBeat(){return (s.elapsed-s.begin)%140;}
 boolean calm(){return tideBeat()<72;}
 void opLine(String line,int color){flash(clock()+"   "+line,color);}
 boolean opHud(){
  if(!running()||s.stopTarget!=-3)return false;
  Pin g=opGoal();int d=(int)g.d(p);
  if(s.phase<0||sites[s.op][0].d(p)>54)return false;
  String v=clock(opLeft())+"   "+direction(g)+" "+g.name+" "+d+"格   ";
  if(s.op==0){
   String note=s.phase<3?"校准 "+s.pad*2+"%   "+s.phase+"/3":"接应 "+s.pad/2+"%"+(s.fast?"   潜行收信 "+Math.min(100,s.sealTime)+"%":"");
   opLine(v+note,GOLD);
  }else{
   int beat=tideBeat();
   String flow=calm()?"退潮  "+(72-beat+19)/20+"秒  "+s.pad*100/30+"%":"涨潮  "+(140-beat+19)/20+"秒";
   opLine(v+flow+(s.phase>0?"   潜行封存 "+Math.min(100,s.sealTime*100/30)+"%":""),calm()?GREEN:RED);
  }
  return true;
 }
 void pulse(Pin loc,double rad,int size,boolean lit){
  for(int i=0;i<size;i++){
   double a=(s.elapsed*.032)+2*Math.PI*i/size;
   w.sendParticles(lit?ParticleTypes.END_ROD:ParticleTypes.SOUL_FIRE_FLAME,loc.x+.5+rad*Math.cos(a),65.2+.07*Math.sin(3*a),loc.z+.5+rad*Math.sin(a),1,0,0,0,0);
  }
 }
 void opFx(){
  Pin c=sites[s.op][0],g=opGoal();
  if(c.d(p)>56||s.elapsed%4!=0)return;
  pulse(g,s.op==0?(s.phase==3?4:2.5):1.7,14,s.op==0||s.phase<0||calm());
  if(s.op==0){
   double a=s.elapsed*.045;
   for(int j=0;j<Math.max(0,s.phase);j++){
    Pin f=sites[0][s.order[j]];
    for(int k=0;k<=8;k++){
     double u=(k+(s.elapsed%20)/20.)/9.;
     w.sendParticles(ParticleTypes.END_ROD,f.x+.5+(c.x-f.x)*u,65.3+u*7+Math.sin(u*Math.PI)*3,f.z+.5+(c.z-f.z)*u,1,0,0,0,0);
    }
   }
   if(s.phase==3){
    for(int k=0;k<18;k++){
     double y=k*.66+.015*(s.elapsed%40),r=3.5-.014*s.pad+Math.cos(y)*.34;
     w.sendParticles(ParticleTypes.END_ROD,c.x+.5+Math.cos(a+y)*r,65.4+y,c.z+.5+Math.sin(a+y)*r,2,.04,.08,.04,0);
    }
   }
  }else if(s.phase>=0){
   Pin end=sites[1][3];
   double u=tideBeat(),t=calm()?u/72:1-(u-72)/68;
   double dx=c.x-end.x,dz=c.z-end.z,len=Math.hypot(dx,dz);
   double x0=end.x+.5+t*dx,z0=end.z+t*dz;
   for(int k=-6;k<=6;k++){
    double y=65.3+.23*Math.cos(k*.8+u*.16);
    double side=k*.31/len,wave=.55*Math.cos(k*.52)/len;
    w.sendParticles(calm()?ParticleTypes.END_ROD:ParticleTypes.SPLASH,
      x0+side*dz+wave*dx,y,z0-side*dx+wave*dz,calm()?1:4,.06,.12,.04,.04);
   }
  }
 }
 void invite(){
  s.phase=0;s.begin=s.elapsed;s.stopTarget=-3;s.pad=s.sealTime=0;
  ding(s.op==0?"block.amethyst_block.chime":"block.conduit.activate");
  BellCinema.play(s.op,1,s.op==0?"星图已展开":"胶卷入水",s.op==0?"依次站定三处星盘，每处两秒半":"退潮站定一秒半，潜行可提前封存");
  if(s.op==0)say("两分半内归位。90 秒内回到主盘可取星象仪，接应时再潜行五秒可换密信。",GOLD);
  else say("暗房开放 100 秒。每 7 秒一次潮汐，停在上一枚铜框内潜行 1.5 秒即可封存。",BLUE);
  save();
 }
 void leaveOp(){
  s.phase=5;s.stopTarget=-1;s.sealTime=s.pad=0;
  BellCinema.play(s.op,3,s.op==0?"云层合拢":"底片曝光","专场已结束，仍可从常规出口撤离");
  ding("block.note_block.bass");save();
 }
 void opTick(){
  if(!running())return;
  Pin hub=sites[s.op][0],g=opGoal();double d=g.d(p);
  opFx();
  if(s.phase==-1){if(d<3)invite();return;}
  if(opLeft()==0){leaveOp();return;}
  if(s.op==0){
   if(s.phase<3){
    if(d>2.65){s.pad=0;return;}
    if(++s.pad==1)ding("block.note_block.bell");
    if(s.pad<50)return;
    s.phase++;s.pad=0;s.stopTarget=-3;ding("block.amethyst_block.chime");
    for(int j=0;j<s.mode+1;j++)spawnAt(g.x+5,g.z,"失序星尘",j%2==0?4:1);
    w.sendParticles(ParticleTypes.END_ROD,g.x+.5,66,g.z+.5,40,.4,1.4,.4,.05);
    if(s.phase==3){BellCinema.play(0,1,"三点连星","回到主盘坚守十秒，潜行收信");s.fast=s.elapsed-s.begin<=1800;}
    else say("已校准 "+s.phase+" / 3    下一站  "+opGoal().coord(),BLUE);
    save();return;
   }
   if(d>4){s.pad=s.sealTime=0;s.fast=s.elapsed-s.begin<=1800;return;}
   if(++s.pad==1){s.fast=s.elapsed-s.begin<=1800;ding("block.beacon.activate");}
   if(s.fast&&p.isShiftKeyDown())s.sealTime++;
   if(s.pad%40==0)ding("block.note_block.bell");
   if(s.pad==60||s.pad==120)for(int j=0;j<=s.mode;j++)spawnAt(hub.x+(s.pad==60?6:-6),hub.z,"未寄出的回声",j%2==0?2:4);
   if(s.pad>=200){
    s.ticket=true;s.sealed=!s.fast?118:s.sealTime>=100?120:119;
    w.sendParticles(ParticleTypes.END_ROD,p.getX(),66,p.getZ(),100,1,3,1,.17);
    finish(true,"星网接应");
   }
   return;
  }
  if(tideBeat()==0&&hub.d(p)<48)ding("block.note_block.chime");
  if(tideBeat()==72&&hub.d(p)<48)ding("entity.player.splash");
  if(s.phase>0&&sites[1][s.phase].d(p)<=2.25&&p.isShiftKeyDown()){
   if(++s.sealTime>=30)sealTide();return;
  }else s.sealTime=0;
  if(d>1.85){s.pad=0;return;}
  if(!calm()){
   s.pad=0;
   if(tideBeat()%20==0)p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,28,1,false,false));
   return;
  }
  if(++s.pad>=30){
   s.phase++;s.pad=0;s.stopTarget=-3;ding("item.book.page_turn");
   if(s.phase==3){sealTide();return;}
   String selection=prizes[120+s.phase].name;
   BellCinema.play(1,1,selection,"原地潜行封存，或前往下一枚铜框");
   say(selection+"  ·  "+area(120+s.phase)+" 格   潜行封存或继续。潮汐结束前未封存会失去底片。",GOLD);
   for(int j=0;j<s.mode+s.phase-1;j++)spawnAt(g.x,g.z-4,"溺水的旧影",4);
   save();
  }
 }
 void sealTide(){
  if(s.op!=1||s.phase<=0||s.phase>3||opLeft()<=0)return;
  s.sealed=120+s.phase;s.phase=4;s.stopTarget=-1;s.pad=s.sealTime=0;
  boolean ok=stow(s.sealed);if(!ok)spill(s.sealed);
  if(sheet!=null)refresh("");
  BellCinema.play(1,1,"暗房封存",ok?"携带"+prizes[s.sealed].name+"前往撤离点":"行囊已满，按 E 整理并捡回奖品");
  ding("block.conduit.deactivate");say("封存  ·  "+prizes[s.sealed].name+"   "+(ok?"带至撤离点才可结算":"仍在脚边，按 E 捡回"),GOLD);save();
 }
 boolean settleOp(boolean win){
  if(s.op<0)return false;
  boolean ok=win&&(s.op==0?s.ticket:s.sealed>=121&&count(s.sealed)>0);
  if(ok){
   s.opWins[s.op]++;s.bonus+=s.opWins[s.op]==1?680:220;
   s.opBest[s.op]=Math.max(s.opBest[s.op],s.sealed);
   if(s.op==0){
    // The letterbox is on the far side of the special exit. One parcel is posted even on a full grid.
    if(!p.getInventory().add(recordItem(s.sealed,new Mark(UUID.randomUUID().toString(),acts[0],s.round))))s.mail.add(s.sealed);
   }
   BellCinema.play(s.op,2,s.op==0?"星网接应":"潮声入藏",prizes[s.sealed].name+(s.opWins[s.op]==1?"  ·  首通纪念章":"  ·  带出成功"));
   say(acts[s.op]+"   "+prizes[s.sealed].name+"   "+(s.opWins[s.op]==1?"首通纪念章  +680":"再次完成  +220"),GOLD);
  }else if(s.phase!=5)BellCinema.play(s.op,3,s.op==0?"来信未抵达":"潮声消散",win?"已常规撤离，未获得专场纪念章":"本次行动未完成，安全箱已保留");
  return s.phase!=5;
 }
 void mailbox(){
  if(!s.active)return16();
  if(s.active)return;
  vaults.deliver();
  while(!s.lab.returns.isEmpty()){
   Mark m=s.lab.returns.getFirst();
   if(!p.getInventory().add(recordItem(TokenCurve.tier(m.tokens),m)))break;
   s.lab.returns.removeFirst();save();
  }
  if(s.mail.isEmpty())return;
  for(int i:new ArrayList<>(s.mail)){
   String receipt="seuraid:seven_delivered";
   if(i==CampusLab.MEDAL && p.getPersistentData().getBooleanOr(receipt,false)){
    s.mail.remove((Integer)i);save();continue;
   }
   if(!p.getInventory().add(recordItem(i,stamp(i))))break;
   if(i==CampusLab.MEDAL){
    p.getPersistentData().putBoolean(receipt,true);
    server.getPlayerList().saveAll();
   }
   s.mail.remove((Integer)i);say("补寄到件   "+prizes[i].name,GOLD);save();
  }
 }
 void opMenu(SimpleContainer inv){
  if(!s.active){
   for(int i=0;i<2;i++){
    String a=i==0?"南门 → 大草坪 · 专属撤离":"钟山书院 → 九曲桥 → 橘园";
    String b=i==0?"星盘校准后在中央守候 10 秒":"退潮冲洗，选择封存或冒险继续";
    String c=i==0?"90 秒内归位争取星象仪，潜行收信":"样片 → 水纹玻璃 → 放映机";
    inv.setItem(i==0?37:43,icon(i==0?"end_crystal":"nautilus_shell",acts[i]+"  ▸  "+modes[s.mode],i==0?GOLD:BLUE,a,b,c,(s.opWins[i]==0?"首通纪念章  +680":"◆ 通关 "+s.opWins[i]+" 次   最佳  "+prizes[s.opBest[i]].name),"点击出击   ·   20 分钟"));
   }
   if(!s.mail.isEmpty())inv.setItem(41,icon("paper","待签收 "+s.mail.size()+" 件",GOLD,"腾出物品栏后自动投递"));
  }else if(s.op>=0){
   inv.setItem(37,icon(s.op==0?"end_crystal":"nautilus_shell",acts[s.op],GOLD,
    running()?opGoal().coord():s.sealed>=121?"带出 "+prizes[s.sealed].name:"行动已结束",
    running()?(s.phase<0?"抵达后启动倒计时":clock(opLeft())+"  ·  点击恢复引导"):"点击返回撤离指引"));
  }
 }

 record Skill(String name,int lv,String info,String icon){}
 static class Balance { Skill[] skills;int[] cool,xp,hp,focus,bossCoins,basic,cap,tier,bonus; }
 static final Balance rules=data("curriculum",Balance.class);
 static final Skill[] syllabus=rules.skills;
 static final String[] campusPhases={"入校","换课","晚课","末铃"};
 record Study(int session,int level,int xp,int goal,int[] slots,int[] seals,boolean honors,boolean active,int focus,String report,int[] advanced){}
 record Meter(int lv,int focus,int next,String skill,int left,int total,int proc,int stack,String passive,String mood,String tip,int bar,int tint){}
 volatile Study study;volatile Meter meter;int studyId;
 int toNext(){return s.lv>=20?0:rules.xp[s.lv-1];}
 int bellPeriod(){return 24-s.lv/10-(s.focus>=2?2:0);}
 int bellPower(){return rules.basic[s.mode]+(s.slots[2]==6?(s.lv>=18?2:1):0)+(s.focus>=1?1:0)+(s.notes>0?2:0);}
 int courseTime(){return rules.cool[s.slots[0]]*(s.focus>=3?16:20);}
 boolean certified(){for(int i:s.seals)if(i==0)return false;return true;}
 int schoolPeriod(){for(int i=3;i>0;i--)if(s.elapsed>=rules.tier[i])return i;return 0;}
 void syncHealth(){
  var h=p.getAttribute(Attributes.MAX_HEALTH);if(h==null)return;
  var key=key("seuraid:curriculum");h.removeModifier(key);
  int extra=s.lv>=15?4:s.lv>=5?2:0;
  if(extra!=0)h.addTransientModifier(new AttributeModifier(key,extra,AttributeModifier.Operation.ADD_VALUE));
 }
 void studyKey(){var run=server;if(run!=null)run.execute(()->{if(server==run&&p!=null&&s!=null&&p.containerMenu==p.inventoryMenu&&sheet==null&&!fatal&&study==null)openStudy();});}
 void openStudy(){
  if(studio.editing(p))return;
  if(p.containerMenu!=p.inventoryMenu)p.closeContainer();
  studyId++;publishStudy();StudyPanel.appear(this);
 }
 void publishStudy(){study=new Study(studyId,s.lv,s.xp,toNext(),s.slots.clone(),s.seals.clone(),s.honors,s.active,s.focus,(s.graduated?"至善学人   ·   ":"")+s.transcript,s.advanced.clone());}
 void hideStudy(Study old){var run=server;if(run!=null&&old!=null)run.execute(()->{if(server==run&&study!=null&&study.session==old.session)study=null;});}
 void choose(Study old,int k){
  var run=server;if(run==null||old==null)return;
  run.execute(()->{if(server!=run||p==null||s==null||s.active||study!=old||k<0||k>9)return;
   if(k==9){if(!certified())return;s.honors=!s.honors;}
   else{if(s.lv<syllabus[k].lv)return;s.slots[k/3]=k;}
   ding("block.note_block.chime");publishStudy();save();
  });
 }
 void resetCourses(){
  s.maxCd=s.cd=s.react=s.notes=s.contacts=s.dome=s.focus=s.bell=s.grace=s.practice=0;
  s.field=-1;s.liveBoss="";s.insight=0;s.marked=0;s.lockout=0;
  study=null;meter=null;
 }
 void credit(boolean won,boolean abandon,boolean special,int newCount){
  int n=4*Math.min(10,s.searched.size())+6*Math.min(8,s.kills)+10*s.task;
  int gained=abandon?0:Math.min(25,n/4);
  int medals=0;
  if(won){
   gained=60+rules.bonus[s.mode]+n+(goal()>=s.required?20:0)+5*Math.min(4,newCount)+(special?35:0);
   for(int i=0;i<4;i++)if(s.champ[i]){
    gained+=30+(s.seals[i]==0?20:0)+(s.honors?25:0);
    if(s.seals[i]++==0)medals++;if(s.honors)s.advanced[i]++;
   }
  }
  int old=s.lv;s.credits+=gained;s.xp+=gained;
  while(s.lv<20&&s.xp>=toNext()){s.xp-=toNext();s.lv++;}
  if(s.lv==20)s.xp=0;
  if(s.lv==20&&Arrays.stream(s.advanced).allMatch(v->v>0)&&!s.graduated){
   s.graduated=true;s.cash+=1902;
   say("止于至善   ·   四区金章集齐，授予「至善学人」称号及 1902 币。",GOLD);
   ding("ui.toast.challenge_complete");
  }
  s.transcript="上局 +"+gained+" 学分  ·  累计 "+s.credits;
  say("学分 +"+gained+"   ·   Lv."+s.lv+(s.lv==20?"  结业":"   "+s.xp+" / "+toNext())+(medals>0?"   新章 ×"+medals:"")+"   K 选课",GOLD);
  if(old<s.lv){
   for(int lv=old+1;lv<=s.lv;lv++){
    for(Skill sk:syllabus)if(sk.lv==lv)say("新课程   "+sk.name+"   ·   "+sk.info,GREEN);
    String addition=switch(lv){case 5,15->"生命上限 +2";case 10,20->"铃响间隔再缩短一刻";case 12->"主动技能精通";case 16->"反应技能精通";case 18->"专长技能精通";default->"";};
    if(!addition.isEmpty())say("Lv."+lv+"   "+addition,GREEN);
   }
   ding("entity.player.levelup");
  }
  if(medals>0&&certified())say("集齐四章！按 K 可开启进阶挑战。",GOLD);
  resetCourses();syncHealth();
 }
 void skillKey(){
  var run=server;if(run!=null)run.execute(()->{if(server==run&&s!=null&&p!=null&&sheet==null&&study==null&&p.containerMenu==p.inventoryMenu)cast();});
 }
 void cast(){
  if(!s.active||fatal||s.wait>0||s.cd>0)return;
  int k=s.slots[0];boolean m=s.lv>=12;
  if(k==0){
   for(LivingEntity e:w.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(7),v->v.entityTags().contains("jl.mob")&&v.isAlive()))
    if(p.distanceToSqr(e)<=49&&p.hasLineOfSight(e)){
     e.hurtServer(w,w.damageSources().indirectMagic(p,p),m?12f:9f);
     e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,40,1));
    }
   s.notes=3;ding("block.amethyst_block.resonate");
   for(int k2=1;k2<=3;k2++)for(int j=0;j<26;j++)w.sendParticles(ParticleTypes.END_ROD,p.getX()+k2*2*Math.cos(.242*j),p.getY()+.5,p.getZ()+k2*2*Math.sin(.242*j),1,0,0,0,0);
  }else if(k==1){
   if(p.getHealth()>=p.getMaxHealth()&&!p.hasEffect(MobEffects.SLOWNESS)){notice("体力充足，春晖尚未消耗");return;}
   p.removeEffect(MobEffects.SLOWNESS);p.heal(m?8:6);ding("block.note_block.flute");
   w.sendParticles(ParticleTypes.HAPPY_VILLAGER,p.getX(),p.getY()+1,p.getZ(),40,.65,.7,.65,.05);
  }else{
   s.dome=m?140:100;s.dx=p.getX();s.dy=p.getY();s.dz=p.getZ();ding("block.beacon.activate");
  }
  s.cd=s.maxCd=courseTime();save();updateMeter();
 }
 boolean inDome(){return s.dome>0&&p.distanceToSqr(s.dx,s.dy,s.dz)<=16;}
 void hurt(LivingIncomingDamageEvent event){
  if(p==null||s==null||!s.active||s.wait>0||event.getAmount()<=0)return;
  var target=event.getEntity();
  if(event.getSource().getEntity()==p||target==p)s.book.attention=80;
  if(target==p){s.book.injured=true;
   if(s.dome>0&&inDome())event.setAmount(event.getAmount()*.5f);
   if(s.slots[1]==5&&s.react==0){s.react=s.lv>=16?200:280;event.setAmount(event.getAmount()*.5f);ding("block.note_block.iron_xylophone");}
   return;
  }
  if(s.field<0||!target.getStringUUID().equals(s.liveBoss))return;
  if(event.getSource().getEntity()!=p||map.boss[s.field].d(p)>17){event.setCanceled(true);return;}
  float damage=event.getAmount()*(s.grace>0?1.5f:1f);
  if(!passed()){
   float gap=target.getHealth()-target.getMaxHealth()*.50f;
   if(gap<=.01f){event.setCanceled(true);return;}
   damage=Math.min(gap,damage);
  }
  event.setAmount(damage);
 }
 void echoContact(){
  if(s.notes>0)s.notes--;
  if(s.slots[1]==3&&++s.contacts>=3){s.contacts=0;s.cd=Math.max(0,s.cd-(s.lv>=16?60:40));}
 }
 void practice(){
  s.practice=s.searched.size()+s.kills*2+s.task*3;
  while(s.focus<3&&s.practice>=rules.focus[s.focus]){
   s.focus++;ding("block.note_block.chime");say("专注 "+s.focus+"   "+new String[]{"","回声铃伤害 +1","回声铃间隔缩短两刻","主动技能基础冷却缩短 20%"}[s.focus],BLUE);
   if(study!=null)publishStudy();
  }
 }
 void updateMeter(){
  if(!s.active){meter=null;return;}
  int next=s.focus>=3?0:Math.max(0,rules.focus[s.focus]-s.practice);
  String tip=s.field<0?"":arenaHint();
  String mood=s.dome>0?(inDome()?"穹顶内":"穹顶外")+(s.dome+19)/20+"秒":s.notes>0?"强化 ×"+s.notes:campusPhases[schoolPeriod()];
  meter=new Meter(s.lv,s.focus,next,syllabus[s.slots[0]].name,s.cd,s.maxCd,s.react,s.contacts,syllabus[s.slots[1]].name,mood,tip,s.field<0?0:arenaBar(),s.field<0?GOLD:s.grace>0?GREEN:RED);
 }
 void courseTick(){
  if(s.cd>0)s.cd--;if(s.react>0)s.react--;if(s.lockout>0)s.lockout--;
  if(s.dome>0&&--s.dome%5==0)for(int j=0;j<22;j++)w.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,s.dx+4*Math.cos(j*.286),s.dy+.25,s.dz+4*Math.sin(j*.286),1,0,.08,0,0);
  if(s.slots[1]==4&&s.react==0&&p.getHealth()>0&&p.getHealth()<=8){s.react=1200;p.heal(s.lv>=16?6:4);ding("block.note_block.flute");}
  if(tick%10==0)practice();
  if(s.slots[2]==8&&tick%20==0){
   int count=0,range=s.lv>=18?18:12;
   for(int i=0;i<map.loot.length&&count<6;i++)if(!s.searched.contains(i)&&map.loot[i].d(p)<range){
    Pin a=map.loot[i];count++;w.sendParticles(ParticleTypes.HAPPY_VILLAGER,a.x+.5,a.y+1.35,a.z+.5,5,.16,.25,.16,0);}
   lab.scan(count,range);
  }
  if(s.field>=0)battleTick();if(tick%2==0)updateMeter();
 }

 static Bell instance;
 final Collections31 gallery=new Collections31(this);
 final Expedition31 field=gallery.field;
 final Studio studio=new Studio(this);
 final StudioCampaign campaign=new StudioCampaign(this);
 static final boolean CLIENT=net.neoforged.fml.loading.FMLEnvironment.getDist().isClient();
 MinecraftServer server;ServerPlayer p;ServerLevel w;State s;Path statefile;Random random=new Random();
 int tick,cooldown,ringLast=-1,queue=-1,loadDelay,inspect=-1,inspectTime;boolean fatal;long menuStamp;
 int lastClick=-20;Set<Integer> cache=new HashSet<>();
 public Bell(IEventBus lifecycle){
  REG.register(lifecycle);lifecycle.addListener(this::allowStates);
  instance=this;
  lifecycle.addListener(StudioWire::register);
  if(CLIENT){CargoPanel.install();BellCinema.install();Letters.install();StudyPanel.install();CourseHud.install();StudioClient.install();}
  var bus=NeoForge.EVENT_BUS;
  bus.addListener(this::pickup16);bus.addListener(this::closeBag16);bus.addListener(this::update);bus.addListener(this::death);bus.addListener(this::interact);bus.addListener(this::entityClick);bus.addListener(this::use);
  bus.addListener(studio::start);bus.addListener(studio::stop);bus.addListener(studio::commands);
  bus.addListener(studio::logout);bus.addListener(studio::kill);
  bus.addListener(this::hurt);bus.addListener(this::joined);bus.addListener(this::command);bus.addListener(this::logout);bus.addListener(this::stop);
 }
 void command(RegisterCommandsEvent e){e.getDispatcher().register(Commands.literal("jl")
  .then(Commands.literal("label")
   .then(Commands.argument("index",com.mojang.brigadier.arguments.IntegerArgumentType.integer(1,126))
    .then(Commands.argument("note",com.mojang.brigadier.arguments.StringArgumentType.greedyString())
     .executes(c->{
      if(p==null||p!=c.getSource().getPlayerOrException()||s==null||s.active||studio.editing(p))return 0;
      gallery.label(c.getArgument("index",Integer.class),c.getArgument("note",String.class));return 1;
     }))))
  .executes(c->{
  var pl=c.getSource().getPlayerOrException();if(studio.editing(pl))studio.open(pl);else if(pl==p && s!=null)open(0);return 1;}));}
 void logout(PlayerEvent.PlayerLoggedOutEvent e){if(p==e.getEntity()){campaign.scene.reset();inputOwner=null;post=null;study=null;meter=null;closePack();if(CLIENT)BellCinema.stop();save();p=null;}}
 void stop(ServerStoppingEvent e){if(server==e.getServer()){inputOwner=null;post=null;study=null;meter=null;closePack();if(CLIENT)BellCinema.stop();save();p=null;w=null;server=null;s=null;}}
 void save(){
  if(s==null||statefile==null)return;
  try{gallery.save();Path f=statefile.resolveSibling("bell.tmp");Files.writeString(f,gson.toJson(s));Files.move(f,statefile,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
  catch(Exception e){System.err.println("SEU save failure "+e);}
 }
 static boolean matchesCampus(Path root){
  Path marker=root.resolve("bell-fold.world");
  if(!fold.folded)return !triad&&!Files.isRegularFile(marker);
  try{return Files.isRegularFile(marker)&&(triad?"fold-3":"fold-2").equals(Files.readString(marker).trim());}
  catch(java.io.IOException e){return false;}
 }
 boolean ready(ServerPlayer pl){
  if(!pl.level().getServer().isSingleplayer()||!pl.level().getServer().isSingleplayerOwner(pl.nameAndId()))return false;
  if(server!=pl.level().getServer()){
   inputOwner=null;server=pl.level().getServer();p=null;w=null;s=null;statefile=null;
   Path root=server.getWorldPath(LevelResource.ROOT);
   if(!Files.isRegularFile(root.resolve("seu-bell.world"))||!server.isSingleplayer())return false;
   if(!matchesCampus(root)){
      pl.sendSystemMessage(text("当前地图与实例不匹配，请从主菜单选择对应的校园存档。",RED));return false;
   }
   statefile=root.resolve("bell-progress.json");
   try{
    if(Files.exists(statefile)){
     String json=Files.readString(statefile);var raw=JsonParser.parseString(json).getAsJsonObject();
     if(!raw.has("schema")||!Set.of(20,21).contains(raw.get("schema").getAsInt())){
      pl.sendSystemMessage(text("无法识别存档版本，请用 3.1 新存档或 3.0 存档副本。",RED));return false;}
     s=gson.fromJson(json,State.class);
     if(s.schema==20){
      Path backup=root.resolve("bell-before-3.1.json");
      if(!Files.exists(backup))Files.copy(statefile,backup);
      s.gallery31=new Collections31.Progress();s.gallery31.enabled=false;s.schema=21;
     }
     Path previous=root.resolve("bell-previous.json");
     Files.copy(statefile,previous,StandardCopyOption.REPLACE_EXISTING);
    }else s=new State();
   }
   catch(Exception e){s=null;pl.sendSystemMessage(text("无法读取 bell-progress.json，请先恢复存档备份。",RED));return false;}
  }
  if(s==null)return false;
  if(p!=pl){
   s.book.tracked.removeIf(k->!storyIndex.containsKey(k));
   s.gallery=Arrays.copyOf(s.gallery,prizes.length);p=pl;w=pl.level();tick=0;cache.clear();honored.clear();nextMedal=0;endFlight();loadDelay=35;inspect=-1;fatal=false;queue=-1;lastClick=-20;ringLast=-1;
   p.setGameMode(GameType.ADVENTURE);syncHealth();cooldown=s.bell;checkLayout();initSafe();lab.attach();vaults.attach();inputOwner=server;
   gallery.attach();
   if(s.active)guardBar16();else return16();
   if(!s.active){restore();go(home,180);tools();if(s.first){s.first=false;say("失联第七夜。先搜一个金扣容器，再去绿色出口。J 委托簿，/jl 进公寓。E 行囊，K 选课，Z 主动技。",GOLD);}}
   else say("已续接第 "+s.round+" 局  ·  "+map.ends[s.exit].coord(),GREEN);
   save();
  }
  return true;
 }
 static MutableComponent text(String msg,int color){return Component.literal(msg).withStyle(t->t.withColor(color).withItalic(false));}
 void say(String t,int c){p.sendSystemMessage(text(t,c));}
 void flash(String t,int c){p.sendOverlayMessage(text(t,c));}
 void cmd(String c){server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(w).withEntity(p).withPosition(p.position()).withSuppressedOutput(),c);}
 void ding(String id){cmd("playsound minecraft:"+id+" master @s ~ ~ ~ 0.6 1");}
 void title(String t,String sub){
  cmd("title @s times 5 45 12");cmd("title @s subtitle {text:"+gson.toJson(sub)+",color:\"aqua\"}");cmd("title @s title {text:"+gson.toJson(t)+",color:\"gold\"}");
 }
 static Identifier key(String id){return Identifier.parse(id);}
 static String reg(ItemStack a){return BuiltInRegistries.ITEM.getKey(a.getItem()).toString();}
 static ItemStack raw(String id){return new ItemStack(BuiltInRegistries.ITEM.getValue(key(id)));}
 static int id(ItemStack v){CustomData c=v.get(DataComponents.CUSTOM_DATA);return c==null?-1:c.copyTag().getIntOr("seu",-1);}
 static ItemStack mark(ItemStack v,int id){CustomData.update(DataComponents.CUSTOM_DATA,v,t->t.putInt("seu",id));return v;}
 static ItemStack named(ItemStack v,String name,int co,String... lore){
  v.set(DataComponents.CUSTOM_NAME,text(name,co));List<Component> lines=new ArrayList<>();for(String l:lore)lines.add(text(l,GRAY));v.set(DataComponents.LORE,new ItemLore(lines));return v;
 }
 static ItemStack icon(String item,String name,int co,String... lines){return named(raw(item),name,co,lines);}
 static ItemStack prize(int i,int n){
  Prize q=prizes[i];ItemStack v=mark(icon(q.base,q.name,Integer.parseInt(q.color.substring(1),16),q.group+" · "+q.width+"×"+q.height+" · "+q.tier+"  ·  "+(i==CampusLab.MEDAL?"荣誉纪念 · 不可出售":i==32?"仅限当局":CampusLab.api(i)?"按 Token 估价":q.price+" 校园币"),q.story),i);
  v.set(DataComponents.ITEM_MODEL,key(Collections31.model(i)));v.setCount(n);
  if(q.t>=4)v.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE,true);return v;
 }
 boolean bag(ItemStack a){return reg(a).startsWith("sophisticatedbackpacks:")&&reg(a).endsWith("backpack");}
 void each(Consumer<ItemStack> act){
  Inventory inv=p.getInventory();
  for(int i=0;i<inv.getContainerSize();i++){
   ItemStack v=inv.getItem(i);if(v.isEmpty())continue;
   act.accept(v);if(!v.isEmpty()&&bag(v)){
    var h=BackpackWrapper.fromStack(v).getInventoryHandler();
    for(int k=0;k<h.size();k++){ItemStack it=h.getStackInSlot(k);if(it.isEmpty())continue;int old=it.getCount();act.accept(it);if(old!=it.getCount())h.setStackInSlot(k,it.isEmpty()?ItemStack.EMPTY:it.copy());}
   }
  }
 }
 int count(int item){int[] n={0};for(Piece a:s.cargo)if(a.id==item)n[0]++;each(a->{if(id(a)==item)n[0]+=a.getCount();});return n[0];}
 boolean take(int i){for(Piece a:new ArrayList<>(s.cargo))if(a.id==i){s.cargo.remove(a);if(sheet!=null)refresh("");return true;}
  boolean[] done={false};each(a->{if(!done[0]&&id(a)==i){a.shrink(1);done[0]=true;}});return done[0];
 }
 void grant(ItemStack v){int k=id(v);if(s.active&&k>=0){for(int i=0;i<v.getCount();i++){Mark m=readMark(v);if(!stow(k,m))spill(k,m);}if(sheet!=null)refresh("");return;}if(s.active){if(!putHotbar(v)&&!v.isEmpty())p.spawnAtLocation(w,v);return;}if(!p.getInventory().add(v)&&!v.isEmpty())p.spawnAtLocation(w,v);}
 void give(String id,int n){ItemStack v=raw(id);v.setCount(n);grant(v);}
 void tools(){
  if(count(-2)==0)grant(mark(icon("compass","九龙湖  ·  行动面板",BLUE,"右键打开    /jl","路线  ·  安全箱  ·  收藏"),-2));
  if(count(-3)==0)grant(mark(icon("echo_shard","回声铃",GOLD,"右键驱散异怪，命中时触发强化","K 选课   ·   Z 主动技"),-3));
  boolean[] b={false};each(v->{if(reg(v).equals("modonomicon:modonomicon"))b[0]=true;});
  if(!b[0]&&p.getInventory().getFreeSlot()>=0)cmd("give @s modonomicon:modonomicon[modonomicon:book_id=\"seuraid:guide\"]");
 }
 void kit(){
  tools();boolean[] any={false};int[] bread={0};
  each(v->{if(bag(v))any[0]=true;if(v.is(Items.BREAD))bread[0]+=v.getCount();});
  if(!any[0])give("sophisticatedbackpacks:backpack",1);
  if(bread[0]<6)give("bread",6-bread[0]);
 }
 void go(Pin a,float yaw){
  p.stopRiding();p.teleportTo(w,a.x+.5,a.y+.05,a.z+.5,Set.of(),yaw,0,false);p.setDeltaMovement(0,0,0);p.fallDistance=0;p.setInvulnerableTime(65);
 }
 void restore(){p.removeAllEffects();p.setHealth(p.getMaxHealth());p.getFoodData().setFoodLevel(20);p.getFoodData().setSaturation(10);p.clearFire();}
 void start(){start(random.nextInt(4),random.nextBoolean());}
 void start(int route,boolean rev){
  if(s.active)return;
  p.closeContainer();
  closePack();if(!prepareBar16())return;apartmentReturn();restore();s.searched.clear();s.generated.clear();s.newItems.clear();s.fired.clear();
  s.round++;s.active=true;s.route=route;s.reverse=rev;s.used=false;s.pass=false;s.evTimer=s.elapsed=s.progress=s.bonus=s.kills=s.challenge=s.runner=0;
  s.stopTarget=s.board=s.station=s.depart=-1;s.champ=new boolean[4];s.summoned=new boolean[4];s.eventDone=new boolean[6];s.beat=0;
  s.origin=pairs[route][rev?1:0];s.exit=pairs[route][rev?0:1];
  s.other=new int[][]{{5,3,6},{1,3,5},{6,1,4},{0,1,4},{5,6,2},{0,3,4},{0,5,2}}[s.origin][random.nextInt(3)];
  if(s.other==s.exit)s.other=(s.exit==1?3:1);
  // Keep the seven original departures. Only ordinary raids can draw an annex exit.
  if(triad&&launchType<0&&random.nextBoolean()){
   Pin start=map.ends[s.origin];
   int k=7+random.nextInt(2);
   if(Math.hypot(start.x-map.ends[k].x,start.z-map.ends[k].z)<480)k=15-k;
   s.other=k;
  }
  s.quest=random.nextInt(3);s.required=new int[]{5+s.mode*2,3+s.mode,1}[s.quest];
  s.task=0;s.quests=new int[]{random.nextInt(2),2+random.nextInt(2),4+random.nextInt(2)};
  resetCourses();beginOp();rollGround();lab.roll();vaults.roll();field.begin();muster();campaign.begin();pickupDelay=0;s.carried=items();queue=-1;s.wait=0;cooldown=0;inspect=-1;ringLast=-1;fatal=false;
  go(map.ends[s.origin],s.origin==3||s.origin==6?0:180);save();
  if(s.op>=0)BellCinema.play(s.op,0,acts[s.op],s.op==0?"南门出发  ·  寻找大草坪上的星图台":"钟山书院出发  ·  九曲桥暗房重开");else title("第 "+s.round+" 班  ·  "+modes[s.mode],map.ends[s.origin].name+"   →   "+map.ends[s.exit].name+"    /    20:00");
  say("常规撤离  "+map.ends[s.exit].coord()+"    条件撤离  "+map.ends[s.other].coord()+"  ·  需钥匙或免跑操券",GREEN);
  say("委托  "+mission()+"   /   金扣可搜，灰扣已搜。右键拿取路边与桌面物品。",GOLD);
  ding("block.note_block.chime");
 }
 Map<String,Integer> items(){
  Map<String,Integer> c=new HashMap<>();each(v->{int i=id(v);if(i>=0)c.merge(""+i,v.getCount(),Integer::sum);});
  for(Piece a:s.cargo)c.merge(""+a.id,1,Integer::sum);
  for(int k:vaults.overflow)c.merge(""+k,1,Integer::sum);
  for(int j=0;j<s.safe.length;j++)if(s.safe[j]>=0)c.merge(""+s.safe[j],s.qty[j],Integer::sum);return c;
 }
 // API cards cannot enter a raid or the secure case. Value the individual cards carried out.
 int apiValue(int k){
  int[] sum={0};
  for(Piece a:s.cargo)if(a.id==k)sum[0]+=CampusLab.price(k,a.mark);
  each(v->{if(id(v)==k)sum[0]+=CampusLab.price(v)*v.getCount();});
  return sum[0];
 }
 int goal(){return switch(s.quest){case 0->s.searched.size();case 1->s.kills;default->s.task;};}
 String mission(){return new String[]{"搜查补给点","驱散异怪","完成校园活动"}[s.quest]+"  "+Math.min(goal(),s.required)+"/"+s.required;}
 void finish(boolean win,String why){
  if(!s.active)return;
  vaults.cancel();post=null;closePack();p.closeContainer();guardBar16();s.active=false;settleBar16(win);inspect=-1;queue=-1;fatal=false;int net=0,reward=0,unlocked=0;
  boolean card=s.used||count(32)>0;s.cargo.removeIf(a->a.id==32);s.piles.clear();
  each(v->{if(id(v)==32)v.setCount(0);});
  boolean special=win&&(s.op==0?s.ticket:s.op==1&&s.sealed>=121&&count(s.sealed)>0);
  int mailBefore=s.mail.size();
  boolean cinema=settleOp(win);
  campaign.settle(win);
  if(win){
   vaults.unseal();field.unseal();
   if(card)gallery.discover(32);
   if(card&&!s.gallery[32]){s.book.ledger.put("p32",s.round);s.gallery[32]=true;unlocked++;}
   for(var ent:items().entrySet()){
    int i=Integer.parseInt(ent.getKey());int n=Math.max(0,ent.getValue()-s.carried.getOrDefault(ent.getKey(),0));
    if(n>0)gallery.discover(i);
    if(n>0)net+=CampusLab.api(i)?apiValue(i):prizes[i].price*n;
    if(n>0&&!s.gallery[i]){s.book.ledger.put("p"+i,s.round);s.gallery[i]=true;unlocked++;}
   }
   if(s.op==0&&s.ticket&&s.mail.size()>mailBefore){net+=prizes[s.sealed].price;if(!s.gallery[s.sealed]){s.book.ledger.put("p"+s.sealed,s.round);s.gallery[s.sealed]=true;unlocked++;}}
   if(s.road==4&&!s.gallery[115]&&(count(115)>0||Arrays.stream(s.safe).anyMatch(a->a==115))){s.gallery[115]=true;unlocked++;}realOut();s.wins++;s.streak++;reward=100+s.mode*100+s.bonus+50*Math.min(8,s.streak)+(goal()>=s.required?450:0)+Math.min(s.kills,12)*18;
   s.cash+=reward;s.best=Math.max(s.best,net+reward);s.record=Math.max(s.record,s.streak);
   s.report="带出 "+net+"  ·  奖励 "+reward+"  ·  新收藏 "+unlocked;
  }else{
   s.streak=0;s.failures++;s.cargo.clear();p.getInventory().clearContent();s.report="未能撤离  ·  安全箱已保留";
  }
  credit(win,why.equals("放弃行动"),special,unlocked);
  if(win){int end=s.ticket&&s.op==0?-1:ringLast==1?s.other:s.exit;settleStories(net,special,end);}
  vaults.retire();lab.retire();cleanup();restore();go(home,180);tools();s.board=-1;s.elapsed=0;s.progress=0;save();
  if(!cinema)title(why,s.report);say(s.report+"    连胜 "+s.streak+"  ·  余额 "+s.cash,win?GREEN:RED);ding(win?"ui.toast.challenge_complete":"block.note_block.bass");
 }
 void joined(EntityJoinLevelEvent e){
  if(s==null||e.getLevel()!=w)return;
  Entity a=e.getEntity();String mark="jl.wave."+s.round;
  if(a instanceof ItemEntity&&a.getY()>49){
   if(e.loadedFromDisk()&&(!s.active||!a.entityTags().contains(mark))){e.setCanceled(true);return;}
   if(s.active)a.addTag(mark);
  }
  if(!e.loadedFromDisk()&&s.active&&a instanceof net.minecraft.world.entity.monster.cubemob.Slime)tag(a);
 }
 void cleanup(){endFlight();
  List<Entity> rem=new ArrayList<>();
  for(Entity e:w.getAllEntities())if(e.entityTags().contains("jl.mob")||e instanceof ItemEntity && e.getY()>50)rem.add(e);
  rem.forEach(Entity::discard);
 }
 void death(LivingDeathEvent e){
  if(p==null||s==null)return;
  LivingEntity v=e.getEntity();
  if(v==p){e.setCanceled(true);p.setHealth(2);p.setInvulnerableTime(60);if(s.active)fatal=true;else{restore();go(home,180);}return;}
  if(!s.active||!v.entityTags().contains("jl.mob"))return;
  if(!v.entityTags().contains("jl.wave."+s.round))return;
  s.kills++;
  for(int i=0;i<4;i++)if(v.entityTags().contains("jl.boss"+i)&&!s.champ[i]){
   if(i==s.field&&v.getStringUUID().equals(s.liveBoss))trophy(i);return;
  }
  if(random.nextInt(4)==0)grant(prize(12*random.nextInt(8)+4+random.nextInt(6),1));
 }

 static final int[][] selection={{10,11,12},{28,29,30}};
 String clock(){return clock(Math.max(0,(24000-s.elapsed+19)/20));}
 static String clock(int t){return String.format(Locale.ROOT,"%02d:%02d",t/60,t%60);}
 int found(int a,int b){int n=0;for(int i=a;i<b;i++)if(s.gallery[i])n++;return n;}
 void open(int page){
  if(studio.editing(p))return;
  if(p==null||fatal)return;if(s.active&&(page==2||page==3))page=0;
  if(!s.active&&(page==4||page==5))page=0;
  if(page==60){openPost("");return;}if(page==61){openPost(journalId);return;}if(page==62){factionMenu();return;}if(page==63){routesMenu();return;}if(page==64&&!s.active){apartmentMenu();return;}
  if(page==Collections31.PAGE&&!s.active){gallery.menu.open();return;}
  if(page==8){openStudy();return;}if(page==9||s.active&&page==1){showPack(-1,null);return;}
  int current=page; SimpleContainer inv=new SimpleContainer(54);
  String heading=s.active?"九龙湖    /    "+clock():"候车厅    /    "+s.cash+" 币";
  for(int j=0;j<54;j++)if(j<9||j>=45||j%9==0||j%9==8)inv.setItem(j,icon(j%9==4?"yellow_stained_glass_pane":"blue_stained_glass_pane"," ",BLUE));
  if(page>0)inv.setItem(45,icon("oak_sign","返回",GOLD));
  inv.setItem(53,icon("barrier","关闭",RED));
  if(page==0){
   if(!s.active){
    for(int i=0;i<3;i++)inv.setItem(10+i,icon(new String[]{"feather","book","amethyst_shard"}[i],(i==s.mode?"◆  ":"◇  ")+modes[i],i==s.mode?GOLD:WHITE,new String[]{"轻松寻宝，怪物较少","常规风险与奖励","更多遭遇，更高结算"}[i]));
    inv.setItem(15,icon("gold_block","出击  ▸  "+modes[s.mode],GOLD,planName()+"  ·  20 分钟","只带一个背包，其余物资存进仓库","失败失去随身物品，安全箱除外"));
    inv.setItem(20,icon("emerald","许师傅  ·  回收",GREEN,"按件出售，也可整包出售"));
    inv.setItem(22,icon("sophisticatedbackpacks:copper_backpack","小满  ·  补给",BLUE,"购买背包、补给与升级"));
    inv.setItem(24,icon("bread","免费领取基础套装",GOLD,"回声铃、指南针、面包、布包","已有的基础物品不会重复补发"));
    inv.setItem(33,icon("sunflower","个人记录",GOLD,"撤离 "+s.wins+" / "+s.round+"   最长连胜 "+s.record,"最高带出与奖励  "+s.best,"上局  "+s.report));
   }else{
    inv.setItem(10,icon("emerald_block","撤离  "+map.ends[s.exit].coord(),GREEN,"站在绿环内，连续停留 10 秒","点击追踪蓝色引路星"));
    inv.setItem(12,icon("gold_ingot","备选  "+map.ends[s.other].coord(),GOLD,"需闭架书库钥匙或免跑操券","点击追踪"));
    inv.setItem(14,icon("map","校车时刻表",BLUE,s.used?"本局已乘车":"需要当局搜出的一卡通","查看站点与下一班到站时间"));
    inv.setItem(16,icon("written_book","委托  ·  "+mission(),GOLD,"完成并撤离 +450 币","已获活动奖励  "+s.bonus+"  ·  异怪 "+s.kills,"已拾取散落物  "+s.taken+" 件"));
    for(int u=0;u<3;u++){
     int j=s.quests[u];Pin loc=eventPin(j);
     inv.setItem(20+u*2,icon(s.eventDone[j]?"lime_dye":"glow_ink_sac",events[j],s.eventDone[j]?GREEN:BLUE,loc.coord(),eventDesc(j),s.eventDone[j]?"已完成":"点击追踪"));
    }
    inv.setItem(33,icon("amethyst_block","挑战与路碑",GOLD,"四个区域首领  ·  校史拓印 "+s.road+"/4"));
    inv.setItem(43,icon("red_dye","放弃本局",RED,"放弃视为失败，点击后再次确认"));
   }
   opMenu(inv);actionIcons(inv);lab.entry(inv);vaults.menu(inv);gallery.entry(inv);
   inv.setItem(39,icon("enchanted_book","我的课程   K   ·   Lv."+s.lv,GOLD,syllabus[s.slots[0]].name+"   "+syllabus[s.slots[1]].name+"   "+syllabus[s.slots[2]].name,s.active?"Z 施放主动技，局内锁定":"三门课程，可免费调整",s.transcript));
   inv.setItem(28,icon("chest","行囊   E",BLUE,"旋转、食用、保护和整理"));
   inv.setItem(29,icon("ender_chest","安全箱",GOLD,caseName(s.caseTier)+"  ·  永久保管",s.active?"点击打开行囊":"物资存取与解锁条件"));
   inv.setItem(31,icon("amethyst_cluster","拾光册  ·  "+found(0,Vaults.SEALED)+" / "+Vaults.SEALED,BLUE,"周年展品  "+found(96,116)+" / 20","成功带出后点亮，周年展品在侧厅陈列"));
   inv.setItem(40,icon("compass","操作提示",WHITE,"金扣容器右键翻找，散落物右键拾取","右键回声铃  ·  范围回响","右键指南针或输入 /jl  ·  行动面板","M  ·  全域地图，右键手册查坐标","在金台、NPC、紫晶台和校车站右键交互"));
  }else if(page==CampusLab.PAGE&&!s.active){
   heading="算力工作站";lab.bind(inv);
  }else if(page==1){
   heading="安全箱  "+caseName(s.caseTier)+"   /   "+s.cash+" 币";vaultMenu(inv);
  }else if(page==2){
   heading="物资回收    /    点击下方物品出售";
   inv.setItem(21,icon("emerald","批量回收白、绿物资",GREEN,"包括已携带的背包，不涉及仓库","本次预计 +"+sell(false,false)));
   inv.setItem(23,icon("gold_ingot","批量出售所有品质",GOLD,"保留藏品、房卡和算力物品","本次预计 +"+sell(true,false)));
   inv.setItem(4,icon("paper","许师傅",BLUE,"“带回来就好，账我给你记着。”","点击下方校园物资，可单独售出一叠"));
  }else if(page==3){
   heading="校园补给    /    "+s.cash+" 币";
   for(int i=0;i<6;i++)inv.setItem(10+i,icon("sophisticatedbackpacks:"+bags[i],new String[]{"布","铜","铁","金","钻石","下界合金"}[i]+"质背包   ·   "+storePrice(i)+" 币",GOLD,"容量  "+(9+i*9)+" 格",i==0?"免费套装已包含此背包":"E 整理行囊，B 仅供局外整备"));
   inv.setItem(21,icon("golden_apple","金苹果  ·  160 币",GOLD));inv.setItem(23,icon("cooked_beef","补给餐 × 6  ·  55 币",GREEN));
   inv.setItem(25,icon("leather_chestplate","学院外套  ·  180 币",BLUE));
   inv.setItem(40,icon("ender_chest","安全箱进度   "+caseName(s.caseTier),GOLD,"通过任务获得，3×4 仅限社团活动"));
   inv.setItem(4,icon("paper","小满",BLUE,"“车两分钟一班，别忘了带卡。”"));
  }else if(page==4){
   heading="校园巴士   /   下一班 "+clock((2400-s.elapsed%2400+19)/20);
   for(int i=0;i<8;i++){
    Pin a=map.stops[i];boolean ready=near(map.stops,7)>=0&&canRide(i);
    inv.setItem(10+i/4*9+i%4*2,icon(ready?"gold_block":"light_blue_wool",a.coord(),ready?GOLD:BLUE,"距离 "+(int)a.d(p)+" 格",ready?"点击候车，发车时扣除一卡通":"点击追踪该站","需在其他站台 7 格内预约，限乘一次"));
   }
   inv.setItem(40,icon("clock",s.used?"本局已乘车":s.board>=0?"候车中 · 点击取消":"每两分钟发车",GOLD,"离开站台自动取消","目的站不可距撤离点太近"));
  }else if(page==5){
   heading="挑战    /    右键紫晶方块唤醒";
   for(int i=0;i<4;i++){
    inv.setItem(10+i*2,icon("amethyst_block",map.boss[i].coord(),GOLD,s.champ[i]?"已通过":"点击追踪"));
    inv.setItem(28+i*2,icon("chiseled_bookshelf",map.roads[i].coord(),i<s.road?GREEN:BLUE,"按从左到右的顺序右键书架拓印"));
   }
  }else if(page==6||page==7){
   inv.setItem(22,icon("red_concrete",page==6?"确认放弃  ·  只保留安全箱":"确认批售 · 保留藏品、房卡和算力物品",RED));inv.setItem(24,icon("lime_concrete","返回",GREEN));
  }else if(page>=10){
   int start=(page-10)*36;heading="拾光册   /   "+(page-9)+" / "+((Vaults.SEALED+35)/36);
   for(int i=0;i<36&&i+start<Vaults.SEALED;i++){
    int k=start+i;
    inv.setItem(9+i,album(k));
   }
   if(page>10)inv.setItem(48,icon("arrow","上一页",BLUE));
   if(page<9+(Vaults.SEALED+35)/36)inv.setItem(50,icon("arrow","下一页",BLUE));
  }
  p.openMenu(new SimpleMenuProvider((id,inventory,player)->new ChestMenu(MenuType.GENERIC_9x6,id,inventory,inv,6){
   @Override public void clicked(int slot,int btn,ContainerInput type,Player who){
    if(who!=p||fatal||p.containerMenu!=this||type!=ContainerInput.PICKUP&&type!=ContainerInput.QUICK_MOVE)return;
    if(tick-lastClick<3||queue>=0){broadcastFullState();return;}
    lastClick=tick;press(current,slot);broadcastFullState();
   }
   @Override public ItemStack quickMoveStack(Player u,int z){return ItemStack.EMPTY;}
  },Component.literal(heading)));
 }
 int storePrice(int index){return prices[index]*(100-3*rank(3))/100;}
 int sell(boolean all,boolean doIt){
  int[] amount={0};each(v->{int k=id(v);if(k>=0&&k!=32&&k!=CampusLab.MEDAL&&!CampusLab.api(k)&&k!=CampusLab.GPU&&!Vaults.miniature(k)&&!Collections31.relic(k)&&Collections31.uses(k,null)==0&&k!=Vaults.SEALED&&(all||prizes[k].t<2)){amount[0]+=v.getCount()*prizes[k].price;if(doIt)v.setCount(0);}});
  if(doIt){s.cash+=amount[0];say("回收到账  +"+amount[0],GOLD);save();}return amount[0];
 }
 void press(int page,int j){
  if(j==53){queue=99;return;}if(j==45&&page!=0){queue=0;return;}
  if(page==CampusLab.PAGE){lab.press(j);return;}
  if(page==0){
   if(gallery.press(j))return;
   if(j==25){vaults.track();return;}
   if(j==13){if(!s.active)queue=CampusLab.PAGE;else if(lab.nearest()!=null)track(CampusLab.TRACK);else say("暂无可追踪的亮屏电脑。",GRAY);return;}
   if((j==37&&(s.op>=0||!s.active))||j==43&&!s.active){if(s.active){track(running()?-3:-1);}else queue=j==37?94:95;return;}
   if(j==30){journalCategory=0;journalPage=0;queue=60;return;}if(j==32){queue=62;return;}if(j==34){if(!s.active)queue=64;else if(s.op<0)track(101);return;}if(j==16&&!s.active){queue=63;return;}
   if(j==39){queue=8;return;}if(j==28){queue=9;return;}if(j==29){queue=1;return;}if(j==31){queue=10;return;}
   if(!s.active){
    if(j>=10&&j<=12){s.mode=j-10;queue=0;}
    if(j==15)queue=98;
    if(j==20)queue=2;if(j==22)queue=3;if(j==24){kit();queue=99;}
   }else{
    if(j==10)track(-1);if(j==12)track(-2);if(j==14)queue=4;
    if(j==20||j==22||j==24)track(20+s.quests[(j-20)/2]);
    if(j==33)queue=5;if(j==43)queue=6;
   }return;
  }
  if(j>=54&&j<90&&(page==1||page==2)){
   int slot=j>=81?j-81:j-45;ItemStack v=p.getInventory().getItem(slot);int k=id(v);
   if(k<0||k==32)return;
   if(k==CampusLab.MEDAL){say("七星奖章只能收藏或陈列。",GOLD);return;}
   if(page==1){
    if(!protect(k,readMark(v))){say("空间不足，或该物品不能保护。",GOLD);return;}v.shrink(1);
   }else if(!s.active){s.cash+=CampusLab.price(v)*v.getCount();p.getInventory().setItem(slot,ItemStack.EMPTY);}
   save();queue=page;return;
  }
  if(page==1&&!s.active){vaultClick(j);return;}
  if(page==2&&!s.active){if(j==21){sell(false,true);queue=2;}if(j==23)queue=7;}
  if(page==3&&!s.active){
   if(j==40){queue=1;return;}
   if(p.getInventory().getFreeSlot()<0){say("先腾出一格。",RED);return;}
   if(j==10){kit();queue=99;return;}
   int cost=j>=11&&j<=15?storePrice(j-10):j==21?160:j==23?55:j==25?180:0;
   if(cost==0)return;
   if(s.cash<cost){say("还差 "+(cost-s.cash)+" 校园币。",GOLD);queue=99;return;}
   s.cash-=cost;give(j<=15?"sophisticatedbackpacks:"+bags[j-10]:j==21?"golden_apple":j==23?"cooked_beef":"leather_chestplate",j==23?6:1);save();queue=3;
  }
  if(page==4&&s.active){
   if(j==40){s.board=-1;queue=99;}
   for(int i=0;i<8;i++)if(j==10+i/4*9+i%4*2){
    if(canRide(i)){s.station=near(map.stops,7);s.board=i;s.depart=(s.elapsed/2400+1)*2400;queue=99;save();say("已预约 "+map.stops[i].name+"，请在本站候车。",GOLD);}
    else track(i);
   }
  }
  if(page==5){for(int i=0;i<4;i++){if(j==10+i*2)track(8+i);if(j==28+i*2)track(12+i);}}
  if(page==6||page==7){if(j==22){if(page==6)queue=97;else if(!s.active){sell(true,true);queue=0;}}if(j==24)queue=0;}
  if(page>=10){if(j==48&&page>10)queue=page-1;if(j==50&&page<9+(Vaults.SEALED+35)/36)queue=page+1;}
 }
 void track(int i){s.stopTarget=i;queue=99;say("正在追踪  "+target().coord(),GREEN);}
 Pin target(){int k=s.stopTarget;
  if(k==Expedition31.TRACK){Pin a=field.nearest();return a!=null?a:map.ends[s.exit];}
  if(k>=Expedition31.ROOM && k<Expedition31.ROOM+Expedition31.rooms.length)return Expedition31.room(k-Expedition31.ROOM);
  if(k==StudioCampaign.TRACK)return campaign.target();
  if(k==Vaults.TRACK){Pin a=vaults.nearest();return a!=null?a:map.ends[s.exit];}
  if(k==CampusLab.TRACK){Pin a=lab.nearest();return a!=null?a:map.ends[s.exit];}
  if(k==100){Pin a=goalPin(storyIndex.get(s.book.guided));return a==null?map.ends[s.exit]:a;}
  if(k==101)return s.book.bonusEvent<0?map.ends[s.exit]:map.rooms[bonusRooms[s.book.bonusEvent]];if(k==-3&&running())return opGoal();return k==-2?map.ends[s.other]:k<0?map.ends[s.exit]:k<8?map.stops[k]:k<12?map.boss[k-8]:k<16?map.roads[k-12]:eventPin(k-20);}
 int near(Pin[] ar,double max){int res=-1;for(int i=0;i<ar.length;i++){double d=ar[i].d(p);if(d<=max){max=d;res=i;}}return res;}
 boolean canRide(int i){
  Pin a=map.stops[i],e=map.ends[s.exit],h=map.ends[s.other];
  int minRide=fold.folded?210:350,exitGap=fold.folded?110:180;
  return s.active&&!s.used&&s.elapsed<21600&&near(map.stops,7)>=0&&a.d(p)>minRide
      &&Math.hypot(a.x-e.x,a.z-e.z)>exitGap&&Math.hypot(a.x-h.x,a.z-h.z)>exitGap&&count(32)>0;
 }

 void use(PlayerInteractEvent.RightClickItem e){
  if(e.getEntity() instanceof ServerPlayer editor&&studio.editing(editor)){e.setCanceled(true);return;}
  if(e.getEntity()!=p||p==null)return;
  if(s!=null&&s.active&&bag(e.getItemStack())){e.setCancellationResult(InteractionResult.FAIL);e.setCanceled(true);return;}
  int k=id(e.getItemStack());if(k!=-2&&k!=-3)return;
  e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);
  if(k==-2)open(0);else echo();
 }
 void entityClick(PlayerInteractEvent.EntityInteract e){
  if(e.getEntity() instanceof ServerPlayer editor&&studio.editing(editor)){e.setCanceled(true);return;}
  if(e.getEntity()!=p||p==null||s.active)return;
  Entity a=e.getTarget();
  for(int i=0;i<8;i++)if(a.entityTags().contains("jl.contact."+i)){
   e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);if(e.getHand()==InteractionHand.MAIN_HAND)contact(i);return;}
  if(!a.entityTags().contains("jl.npc"))return;
  if(p.isShiftKeyDown()){e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);
   if(e.getHand()==InteractionHand.MAIN_HAND)contact(a.getX()<0?3:4);return;}
  
  e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);
  if(e.getHand()==InteractionHand.MAIN_HAND)open(a.getX()<0?2:3);
 }
 void interact(PlayerInteractEvent.RightClickBlock e){
  if(e.getEntity() instanceof ServerPlayer editor&&studio.editing(editor)){e.setCanceled(true);return;}
  if(e.getEntity()!=p||p==null)return;
  if(s!=null&&s.active&&bag(e.getItemStack())){e.setCancellationResult(InteractionResult.FAIL);e.setCanceled(true);return;}
  BlockPos b=e.getPos();var bs=w.getBlockState(b);String key=BuiltInRegistries.BLOCK.getKey(bs.getBlock()).toString();
  if(!s.active&&e.getHand()==InteractionHand.MAIN_HAND&&apartmentUse(b)){e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);return;}
  if(key.startsWith("sophisticatedstorage:")&&!s.active)return;
  if(key.contains("door")&&!s.active)return;
  if(s.active&&key.contains("door"))return;
  e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);
  if(e.getHand()!=InteractionHand.MAIN_HAND)return;
  int k=id(e.getItemStack());
  if(!s.active){
   if(Math.abs(b.getX())<=5&&b.getZ()<=194&&b.getY()<39)open(0);
   else if(Math.abs(b.getX())==8&&b.getZ()>=194&&b.getZ()<=198)open(b.getX()<0?2:3);
   else if(Math.abs(b.getX())==16)open(b.getX()>0?12:13);
   else if(k==-2)open(0);
   return;
  }
  if(campaign.interact()||field.interact(b))return;
  Integer vault=Vaults.keys.get(b);
  if(vault!=null && vaults.exists(vault)){vaults.begin(vault,p.isShiftKeyDown());return;}
  if(vaults.opening>=0)return;
  if(bs.is(LAPTOP.get())){Integer laptop=CampusLab.keys.get(b);if(laptop!=null&&lab.exists(laptop))search(laptop);return;}
  if(bs.is(DROP.get())){collect(b);return;}
  if(boxes.containsKey(b)){search(boxes.get(b));return;}
  if(near(map.stops,7)>=0&&(bs.is(Blocks.GOLD_BLOCK)||bs.is(Blocks.LODESTONE))){open(4);return;}
  if(bs.is(Blocks.AMETHYST_BLOCK)){
   int i=near(map.boss,13);if(i>=0){boss(i);return;}
  }
  if(bs.is(Blocks.CHISELED_BOOKSHELF)){
   int i=near(map.roads,7);
   if(i>=0){
    if(s.road==4){if(i==3&&!s.gallery[115]&&count(115)==0&&Arrays.stream(s.safe).noneMatch(a->a==115)&&s.piles.stream().noneMatch(a->a.id==115)){grant(prize(115,1));save();}else say("沿革拓印已集齐。",GOLD);return;}
    if(i==s.road){
     s.road++;ding("entity.experience_orb.pickup");say("拓印  "+map.roads[i].name+"    "+s.road+"/4",GOLD);
     if(s.road==4){grant(prize(115,1));s.bonus+=900;}
     save();
    }else say("下一站  "+map.roads[s.road].coord(),BLUE);
    return;
   }
  }
  if(k==-2)open(0);else if(k==-3)echo();
 }
 void search(int i){
  if(inspect>=0&&inspectTime>0)return;
  if(Vaults.valid(i)){vaults.begin(i,false);return;}
  if(i>=CampusLab.OFFSET && (!lab.exists(i)||CampusLab.pin(i).d(p)>7))return;
  if(s.searched.contains(i)){unpack(i);return;}
  if(i>=CampusLab.OFFSET){
   inspect=i;inspectTime=s.slots[2]==8?18:30;ding("block.note_block.hat");showPack(i,null);return;
  }
  inspect=i;inspectTime=TIMES[map.models[i]]+(map.loot[i].name.isEmpty()?0:5);if(s.slots[2]==8)inspectTime=Math.round(inspectTime*.6f);ding(switch(map.models[i]){case 0,6->"item.armor.equip_leather";case 2->"item.book.page_turn";case 9,10,5->"block.iron_trapdoor.open";default->"block.barrel.open";});
  showPack(i,null);
 }
 Container unpack(int i){
  if(Vaults.valid(i)){
   var contents=vaults.unpack(i);if(contents==null)return null;
   presentBox(i,contents);return contents;
  }
  if(i>=CampusLab.OFFSET){
   var files=lab.unpack(i);if(files==null)return null;
   presentBox(i,files);return files;
  }
  Pin a=map.loot[i];BlockPos b=a.pos();
  if(!s.active||a.d(p)>7)return null;
  if(!(w.getBlockEntity(b) instanceof ILootrContainerInstance)){
   var block=CASES.get(map.models[i]).get();
   if(w.getBlockState(b).is(block))w.setBlock(b,Blocks.AIR.defaultBlockState(),2);
   w.setBlock(b,block.defaultBlockState().setValue(BarrelBlock.FACING,Direction.SOUTH),2);
  }
  if(!(w.getBlockEntity(b) instanceof ILootrContainerInstance be)){
   say("物资未加载，请稍后重试。",RED);return null;
  }
  if(be instanceof RandomizableContainer rc&&rc.getLootTable()==null){
   rc.setLootTable(ResourceKey.create(Registries.LOOT_TABLE,key("seuraid:"+a.kind)),0L);
   w.getBlockEntity(b).setChanged();
  }
  if(!s.searched.contains(i)){
   var store=LootrAPI.getData(be);
   if(store!=null&&store.getInventory(p)!=null)store.clearInventories(p);
  }
  var inv=LootrAPI.getInventory(be,p);if(inv==null)return null;
  if(s.searched.add(i)){
   if(s.mode==2&&random.nextInt(4)==0)for(int j=0;j<inv.getContainerSize();j++)if(inv.getItem(j).isEmpty()){inv.setItem(j,prize(9+12*random.nextInt(8),1));break;}
   if(a.name.length()>0)ding("block.amethyst_block.chime");
   save();
  }
  setChecked(i,true);
  presentBox(i,inv);return inv;
 }
 void presentBox(int i,Container inv){
  if(sheet!=null&&boxId==i&&browse==null){browse=inv;searchLeft=searchTotal=0;refresh("");}
  else showPack(i,inv);
 }
 void echo(){
  if(!s.active||cooldown>0)return;
  boolean hit=false;cooldown=bellPeriod();s.bell=cooldown;ding("block.amethyst_cluster.hit");
  for(int i=0;i<30;i++){double t=i*Math.PI/15;w.sendParticles(ParticleTypes.END_ROD,p.getX()+3.7*Math.cos(t),p.getY()+.75,p.getZ()+3.7*Math.sin(t),1,.05,.1,.05,.015);}
  for(LivingEntity e:w.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(5.0),v->v.entityTags().contains("jl.mob")&&v.isAlive())){
   if(p.distanceToSqr(e)<=25&&p.hasLineOfSight(e)){
    if(e.hurtServer(w,w.damageSources().indirectMagic(p,p),bellPower()))hit=true;
    double dx=e.getX()-p.getX(),dz=e.getZ()-p.getZ();double d=Math.max(1,Math.hypot(dx,dz));e.push(.38*dx/d,.16,.38*dz/d);
   }
  }
  if(hit)echoContact();
 }
 void tag(Entity e){e.addTag("jl.mob");e.addTag("jl.wave."+s.round);}
 static final String[] exam={"校区启用？ 西 2006  东 2016","复名东大？ 西 1980  东 1988","校庆日？ 西 6月6日  东 9月1日"};
 static final String[] hints={"躲开纸页标出的合拢带","走到题目对应的一侧","跟随亮起的安全带","依箭头踩四角金砖"};
 static final int[] cornerX={-6,6,6,-6},cornerZ={-6,-6,6,6};
 static final String[] cardinals={"西北","东北","东南","西南"};
 int requiredReads(){return (s.field==3?4:1)*(s.honors?2:1);}
 boolean passed(){return s.insight>=requiredReads();}
 int arenaBar(){return s.grace>0?s.grace:Math.min(100,Math.max(0,s.beat)*100/Math.max(1,s.window));}
 String arenaHint(){
  int i=s.field; if(i<0)return "";
  if(s.outside>0)return "请回到场地 · "+((60-s.outside+19)/20)+" 秒后重置";
  if(s.grace>0)return "破绽   回声伤害 ×1.5    "+((s.grace+19)/20)+" 秒";
  if(s.beat<0)return (s.marked>0?"错过时机，准备再来":"准备  ·  "+hints[i]);
  if(i==3&&passed())return "全程打卡完成   ·   持续回响";
  String goal=switch(i){
   case 0->s.challenge==0?"合页 · 离开南北光带":"折页 · 离开东西光带";
   case 1->exam[s.challenge];
   case 2->s.challenge==0?"退潮 · 站到中央":"涨潮 · 走到两侧蓝带";
   default->direction(corner())+"  "+cardinals[s.challenge]+" 金砖";
  };
  return goal+"    "+((Math.max(0,s.window-s.beat)+19)/20)+" 秒   "+Math.min(s.insight,requiredReads())+"/"+requiredReads();
 }
 Pin corner(){Pin a=map.boss[3];return new Pin(a.x+cornerX[s.challenge],65,a.z+cornerZ[s.challenge],"","");}
 void nextRead(){
  int h=s.field;
  s.window=new int[]{78,130,96,125}[h]+(1-s.mode)*10-(s.honors?12:0)-(s.late?8:0);
  if(h==0){s.challenge=s.attacks%2;s.lane=s.challenge==0?p.getX():p.getZ();}
  if(h==1){s.challenge=(s.challenge+1+random.nextInt(2))%3;}
  if(h==2){
   s.challenge=(s.challenge+1)%2;
   if(s.late&&countReflections()<2)spawnAt(map.boss[2].x+3,map.boss[2].z-3,"湖面倒影",4);
  }
  if(h==3){s.challenge=s.insight<4?s.insight%4:(6-s.insight%4)%4;}
  s.beat=0;s.attacks++;ding("block.note_block.pling");
 }
 int countReflections(){
  int count=0;for(Entity v:w.getAllEntities())if(v.entityTags().contains("jl.reflection"))count++;return count;
 }
 void readFx(Pin a){
  double cx=a.x+.5,cz=a.z+.5;
  if(s.field==0){
   for(int u=-7;u<=7;u++)for(int j:new int[]{-1,1}){
    double b=s.lane+j*1.9;
    w.sendParticles(ParticleTypes.ENCHANT,s.challenge==0?b:cx+u,65.65,s.challenge==0?cz+u:b,1,.04,.23,.04,.01);
    w.sendParticles(ParticleTypes.FLAME,s.challenge==0?b:cx+u,65.14,s.challenge==0?cz+u:b,1,.02,0,.02,0);
   }
  }else if(s.field==1){
   for(int j:new int[]{-1,1})for(int i=-3;i<=3;i++)w.sendParticles(j==1?ParticleTypes.SOUL_FIRE_FLAME:ParticleTypes.END_ROD,cx+6*j,65.35,cz+i-1,2,.25,.05,.15,0);
  }else if(s.field==2){
   double radius=1+7.0*s.beat/s.window;
   for(int j=0;j<26;j++)w.sendParticles(ParticleTypes.SPLASH,cx+radius*Math.cos(j*.242),65.3,cz+radius*Math.sin(j*.242),2,.05,.15,.05,.08);
   for(int j:new int[]{-1,1})for(int u=-4;u<=5;u++)w.sendParticles(ParticleTypes.END_ROD,cx+(s.challenge==0?1:5)*j,65.25,cz+u,1,.1,.1,.1,.005);
  }else if(!passed()){
   Pin c=corner();pulse(c,1.58,11,true);
   w.sendParticles(ParticleTypes.HAPPY_VILLAGER,c.x+.5,66,c.z+.5,13,.45,.55,.45,.03);
  }
 }
 boolean goodRead(Pin a){
  double x=p.getX()-a.x-.5,z=p.getZ()-a.z-.5;
  if(Math.abs(x)>9||Math.abs(z)>9||Math.abs(p.getY()-65)>3)return false;
  return switch(s.field){
   case 0->Math.abs((s.challenge==0?p.getX():p.getZ())-s.lane)>=1.9;
   case 1->Math.abs(x)>=3.5&&(x<0)==(s.challenge!=1);
   case 2->z>=-5.6&&z<=6.5&&(s.challenge==0?Math.abs(x)<=2.1:Math.abs(Math.abs(x)-5)<=1.7);
   default->corner().d(p)<2.05;
  };
 }
 void resolveRead(boolean ok){
  int i=s.field;
  if(ok){
   s.insight++;s.marked=0;ding("block.amethyst_block.chime");
   if(i==3)p.addEffect(new MobEffectInstance(MobEffects.SPEED,90,1));
   if(i==1)p.heal(3);
   if(passed()){s.grace=100;s.beat=-20;}
   else if(i==3)nextRead();else s.beat=-16;
   w.sendParticles(ParticleTypes.HAPPY_VILLAGER,p.getX(),p.getY()+1,p.getZ(),22,.5,.65,.5,.02);
  }else{
   s.marked=1;s.beat=-30;ding("block.note_block.bass");
   if(i==1)say("正确答案  ·  "+new String[]{"西侧 2006","东侧 1988","西侧 6月6日"}[s.challenge],BLUE);
   p.hurtServer(w,w.damageSources().magic(),s.mode+2f);
   p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,22,0));
  }
  save();
 }
 void clearArena(boolean retry){
  int i=s.field;if(i<0)return;
  s.liveBoss="";s.field=-1;s.insight=s.beat=s.grace=s.outside=s.absent=s.marked=0;
  List<Entity> rem=new ArrayList<>();
  for(Entity e:w.getAllEntities())if(e.entityTags().contains("jl.reflection")||retry&&e.entityTags().contains("jl.boss"+i))rem.add(e);
  rem.forEach(Entity::discard);
  if(retry){s.summoned[i]=false;s.lockout=40;say("挑战重置   ·   可回紫晶台重新开始。",GOLD);}
 }
 void battleTick(){
  int i=s.field;Pin a=map.boss[i];
  if(a.d(p)>28){if(++s.outside>=60){clearArena(true);save();}return;}s.outside=0;
  Entity z=s.liveBoss.isEmpty()?null:w.getEntity(UUID.fromString(s.liveBoss));
  if(!(z instanceof Mob mob)||!mob.isAlive()){
   if(++s.absent>=100){clearArena(true);save();}return;
  }
  s.absent=0;
  if(a.d(mob)>13||mob.getY()<63)mob.teleportTo(a.x+.5,65.1,a.z+.5);
  if(mob.getTarget()==null)mob.setTarget(p);
  if(!s.late&&mob.getHealth()<=mob.getMaxHealth()*.51f){s.late=true;ding("block.conduit.activate");}
  if(s.grace>0){s.grace--;return;}
  if(i==3&&passed())return;
  if(s.beat<0){if(++s.beat==0)nextRead();return;}
  if(++s.beat%5==0)readFx(a);
  if(i==3&&goodRead(a)){resolveRead(true);return;}
  if(s.beat>=s.window)resolveRead(goodRead(a));
 }
 void boss(int i){
  if(s.champ[i]){say("本局挑战已完成。",GOLD);return;}
  if(s.field>=0||s.lockout>0){say("当前考验尚未重置。",GOLD);return;}
  Pin a=map.boss[i];Mob e=null;
  try{var def=BossConfigLoader.getDefinition("seu"+i);if(def!=null)e=BossSpawner.spawn(w,def,a.x+.5,a.y+.1,a.z+.5,EntitySpawnReason.EVENT);}
  catch(RuntimeException err){System.err.println("SEU arena "+err);}
  if(e==null)e=EntityTypes.HUSK.spawn(w,a.pos(),EntitySpawnReason.EVENT);
  if(e==null)return;
  e.setCustomName(text(a.name,GOLD));e.setCustomNameVisible(true);e.setPersistenceRequired();tag(e);e.addTag("jl.boss"+i);e.setTarget(p);
  e.getAttribute(Attributes.MAX_HEALTH).setBaseValue(rules.hp[i]);e.setHealth(e.getMaxHealth());
  s.field=i;s.liveBoss=e.getStringUUID();s.summoned[i]=true;
  s.insight=s.attacks=s.grace=s.outside=s.absent=s.marked=0;s.beat=-44;s.late=false;s.challenge=random.nextInt(2);
  title(a.name,hints[i]);say(hints[i]+"   ·   通过考验后才能突破半血。离开中心 28 格三秒重置。",GOLD);save();
 }
 void trophy(int i){
  int emblem=new int[]{109,110,116,71}[i];int bonus=rules.bossCoins[i]+(s.honors?600:0);
  s.champ[i]=true;s.bonus+=bonus;
  if(s.seals[i]==0){grant(prize(emblem,1));grant(prize(96+random.nextInt(19),1));}
  else grant(prize(random.nextInt(100)<(i==2?8:20)?emblem:96+random.nextInt(19),1));
  clearArena(false);say(map.boss[i].name+"   ·   成功撤离后盖章  +"+bonus+" 币",GOLD);ding("entity.player.levelup");save();
 }

 void spawnAt(int x,int z,String name,int t){
  for(int n=0;n<14;n++){
   BlockPos b=new BlockPos(x+random.nextInt(9)-4,65,z+random.nextInt(9)-4);
   if(!w.hasChunkAt(b)||!w.isEmptyBlock(b)||!w.isEmptyBlock(b.above())||!w.getBlockState(b.below()).isSolidRender())continue;
   EntityType<? extends Mob> type=switch(t){case 0->EntityTypes.HUSK;case 1->EntityTypes.SLIME;case 2->EntityTypes.SPIDER;case 3->EntityTypes.SILVERFISH;case 4->EntityTypes.ENDERMITE;default->EntityTypes.ZOMBIE;};
   Mob mob=type.spawn(w,b,EntitySpawnReason.EVENT);if(mob==null)return;
   tag(mob);if(name.equals("湖面倒影"))mob.addTag("jl.reflection");mob.setTarget(p);mob.setCustomName(text(name,RED));
   if(t==5)mob.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.LEATHER_HELMET));
   if(t==1&&mob instanceof net.minecraft.world.entity.monster.cubemob.Slime sl)sl.setSize(2,true);
   if(s.mode==2)mob.addEffect(new MobEffectInstance(MobEffects.SPEED,240,0));
   return;
  }
 }
 static final String[] REGULAR_WAVE={"旷课影子","珍珠奶茶团","织网蛛","书蠹","逃课星","迟到大王"};
 static final String[] HALL_WAVE={"迟到的听众","松脂团","断弦蛛","啃谱书蠹","走调音符","谢幕人"};
 static final String[] WARD_WAVE={"换班残影","蓝墨团","连廊蛛","啃签蠹","漏拍的秒针","旧楼巡夜人"};
 void spawn(){
  int count=0;
  for(Entity e:w.getAllEntities())if(e instanceof ItemEntity&&e.getY()>50&&(!s.active||!e.entityTags().contains("jl.wave."+s.round))){e.discard();}
  else if(e.entityTags().contains("jl.mob")){
   if(!s.active||!e.entityTags().contains("jl.wave."+s.round)||e.entityTags().contains("jl.reflection")&&s.field!=2||
    e.entityTags().stream().anyMatch(t->t.startsWith("jl.boss"))&&!e.getStringUUID().equals(s.liveBoss))e.discard();else count++;
  }
  if(!s.active||s.elapsed<180||s.field>=0)return;int period=schoolPeriod(),cap=rules.cap[period]+s.mode-1;if(count>=cap)return;
  for(int i=0;i<map.enemies.length;i++){
   Pin a=map.enemies[i];double d=a.d(p);
   if(d>36||d<9||!s.fired.add(i))continue;
   int how=1+random.nextInt(2+s.mode);if(s.mode==0&&random.nextBoolean())how=0;
   if(period==0||period==3)how=Math.min(1,how);
   if(period==2&&s.mode>0&&i%3==0)how++;
   how=Math.min(how,cap-count);
   String[] names=triad&&"sipailou".equals(a.kind)?HALL_WAVE:
                  triad&&"dingjiaqiao".equals(a.kind)?WARD_WAVE:REGULAR_WAVE;
   for(int j=0;j<how;j++){
    int k=period==2&&i%3==0&&j==0?2:random.nextInt(6);spawnAt(a.x,a.z,names[k],k);
   }return;
  }
 }
 Pin byRoom(String key){for(Pin a:map.rooms)if(a.name.contains(key))return a;return map.stage;}
 Pin eventPin(int k){
  return switch(k){
   case 0->byRoom("教一");case 1->runningTrack;case 2->byRoom("社团库房");
   case 3->byRoom("快递");case 4->map.stage;default->byRoom("夜读");
  };
 }
 String eventDesc(int k){
  return new String[]{"前 8 分钟内到达指定教室","抵达田径场后，在场内跑动 12 秒","到社团库房内领取招新纪念物","携带快递取件码到站","剩余 12 至 3 分钟，登上舞台","在阅览室内停留 8 秒"}[k];
 }
 void activities(){
  boolean accumulating=false;
  for(int k:s.quests){
   if(s.eventDone[k])continue;
   double d=eventPin(k).d(p);
   if(d>(k==1?(fold.folded?40:75):10))continue;
   if(k==0&&s.elapsed>9600)continue;
   if(k==3&&!take(76)){flash("需要快递取件码",GOLD);continue;}
   if(k==4&&(s.elapsed<9600||s.elapsed>20400))continue;
   if(k==1||k==5){
    accumulating=true;if(k==5||p.isSprinting())s.evTimer++;
    int need=k==5?16:24;
    if(s.evTimer<need){flash(events[k]+"  "+s.evTimer*100/need+"%",BLUE);continue;}
   }
   s.eventDone[k]=true;s.task++;s.bonus+=260;grant(prize(new int[]{22,70,59,80,58,95}[k],1));if(k==4)ding("music_disc.cat");else ding("entity.player.levelup");say(events[k]+"  ·  完成   +260",GOLD);save();
  }
  if(!accumulating)s.evTimer=0;
 }
 void staff(){
  for(int j:new int[]{-1,1}){
   Entity present=null;
   for(Entity a:w.getAllEntities())if(a.entityTags().contains("jl.npc")&&a.getX()*j>0){present=a;break;}
   if(present!=null)continue;
   String model=j<0?"villager":"humanoid_slim";var type=BuiltInRegistries.ENTITY_TYPE.getValue(key("easy_npc:"+model));
   if(type==null||type==EntityTypes.PIG)type=BuiltInRegistries.ENTITY_TYPE.getValue(key("easy_npc:humanoid"));
   var npc=type.create(w,EntitySpawnReason.COMMAND);
   if(npc!=null){
    npc.snapTo(9.5*j+.5,34.0,196.5,90*j,0);npc.addTag("jl.npc");npc.setCustomName(text(j<0?"许师傅":"小满",WHITE));
    if(npc instanceof Mob mob){mob.setNoAi(true);mob.setPersistenceRequired();}
    w.addFreshEntity(npc);
   }
  }
 }
 void exhibits(){
  Set<String> props=new HashSet<>();
  for(Entity e:w.getAllEntities())for(String t:e.entityTags())if(t.startsWith("jl.exhibit."))props.add(t);
  for(int j=0;j<28;j++){
   int k=j<20?96+j:j>=26?j+90:j+98;String tag="jl.exhibit."+j;
   if(!s.gallery[k]||props.contains(tag))continue;
   double x=j<10?16.5:-15.5,z=192.5+2*(j%10);if(j>=26){x=j==26?16.5:-15.5;z=212.5;}else if(j>=20){x=j<23?15.5:-14.5;z=196.5+4*((j-20)%3);}
   cmd("summon minecraft:item_display "+x+(j<20?" 36.8 ":" 38.6 ")+z+" {Tags:[\""+tag+"\"],billboard:\"center\",item:{id:\"minecraft:prismarine_shard\",count:1,components:{\"minecraft:item_model\":\"seuraid:p"+String.format(Locale.ROOT,"%03d",k)+"\"}}}");
  }
 }
 void labels(){
  for(int j=0;j<map.signs.length;j++){
   Pin a=map.signs[j];if(a.y<50==s.active||a.d(p)>34||!w.hasChunkAt(a.pos())||cache.contains(j))continue;
   String tag="jl.sign."+j;cache.add(j);
   boolean exists=false;
   for(Entity n:w.getAllEntities())if(n.entityTags().contains(tag)){exists=true;break;}
   if(exists)continue;
   String co=switch(a.kind){case "gold","title"->"gold";case "green"->"green";default->"aqua";};
   double sc=a.kind.equals("title")?2.6:a.y<50?1.5:1.45;
   cmd("summon minecraft:text_display "+(a.x+.5)+" "+a.y+" "+(a.z+.5)+" {Tags:[\""+tag+"\"],billboard:\"center\",line_width:370,background:-535746239,shadow:true,transformation:{translation:[0f,0f,0f],scale:["+sc+"f,"+sc+"f,"+sc+"f],left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]},text:{text:"+gson.toJson("  "+a.name+"  ")+",color:\""+co+"\",bold:true}}");
  }
 }
 void travel(){
  if(s.board<0)return;
  if(map.stops[s.station].d(p)>7||s.used){s.board=-1;say("已离站，预约取消。",GRAY);return;}
  if(s.elapsed<s.depart)return;
  if(!take(32)){s.board=-1;say("未携带一卡通。",RED);return;}
  s.used=true;s.wait=45;s.spin=s.board;s.board=-1;p.closeContainer();p.setInvulnerableTime(120);
  closePack();p.addEffect(new MobEffectInstance(MobEffects.DARKNESS,55,0,false,false));
  title("校 园 巴 士","下一站    "+map.stops[s.spin].name);ding("block.note_block.bell");save();
 }
 void transit(){
  if(--s.wait==25){
   Pin a=map.stops[s.spin];go(new Pin(a.x,65,a.z+2,a.name,""),0);ding("block.note_block.chime");
  }
  if(s.wait==1){s.stopTarget=running()?-3:-1;title(map.stops[s.spin].name,"到站    ·    请带好随身物品");ding("block.note_block.pling");save();}
 }
 String direction(Pin t){
  double ang=Math.toDegrees(Math.atan2(-(t.x+.5-p.getX()),t.z+.5-p.getZ()))-p.getYRot();
  int sector=Math.floorMod((int)Math.round(ang/45),8);
  return new String[]{"↑","↗","→","↘","↓","↙","←","↖"}[sector];
 }
 void hud(){
  if(!s.active){
   if(inApartment()){flash("留守者公寓  ·  /jl 回到行动面板",GOLD);return;}
   if(tick<330||tick%120<40)flash("右键金台出击    ◆    /jl  行动面板    ◆    "+s.cash+" 校园币",GOLD);
   return;
  }
  String left=clock()+"     ";
  if(s.progress>0){flash(left+"撤离中  "+(s.progress/2)+"%  ·  请勿离开",GREEN);return;}
  if(vaults.opening>=0){vaults.progress();return;}
  if(inspect>=0){flash(left+"正在翻找  "+"◆".repeat(Math.max(1,8-inspectTime/4)),GOLD);return;}
  if(s.board>=0){flash(left+"候车  ·  "+map.stops[s.board].name+"   "+clock(Math.max(0,(s.depart-s.elapsed+19)/20)),GOLD);return;}
  if(opHud())return;
  String looking=looking();if(!looking.isEmpty()){flash(left+looking,GOLD);return;}
  Pin t=target();Pin arrow=t;boolean path=false;
  if(triad&&s.stopTarget==100&&t.d(p)<18){
   Quest q=storyIndex.get(s.book.guided);
   if(q!=null&&q.goal.equals("trace"))w.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,t.x+.5,t.y+1.1,t.z+.5,3,.08,.08,.08,0);
  }
  boolean annex=triad&&s.op<0&&s.stopTarget==-2&&s.other>=7;
  if((s.stopTarget==-1||s.stopTarget==-3||s.op>=0&&s.stopTarget==-2||annex)&&t.d(p)>16){
   int[][] a=annex?campusGuides[s.origin*2+s.other-7]:s.op<0?map.paths[s.route]:guide[7*s.op+(s.stopTarget==-3?s.origin:s.stopTarget==-2?s.other:s.exit)];int idx=-1;double min=36;
   for(int j=0;j<a.length;j++){double d=Math.hypot(p.getX()-a[j][0]-.5,p.getZ()-a[j][1]-.5);if(d<min){min=d;idx=j;}}
   if(idx>=0){
    int step=!annex&&(s.op>=0?s.stopTarget==-3:s.reverse)?-1:1;
    if(min<7)idx+=step;
    if(idx>=0&&idx<a.length){
     arrow=new Pin(a[idx][0],65,a[idx][1],"","");path=true;
     for(int j=idx;j>=0&&j<a.length&&Math.abs(j-idx)<3;j+=step)
      w.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,a[j][0]+.5,65.55,a[j][1]+.5,2,.06,.12,.06,0);
    }
   }
  }
  String extra=near(map.stops,7)>=0&&!s.used?"    ▸  右键金块乘车":cooldown>0?"    铃 "+((cooldown+19)/20):"";
  flash(left+direction(arrow)+(path?"  ◇  ":"  ")+t.name+"  "+(int)t.d(p)+" 格"+extra,s.elapsed>20400?RED:BLUE);
 }
 void extract(){
  Pin goal=map.ends[s.exit],alt=map.ends[s.other];
  int at=goal.d(p)<=4.5?0:alt.d(p)<=4.5?1:-1;
  if(at!=ringLast){s.progress=0;ringLast=at;}
  if(at<0)return;
  if(at==1&&s.progress==0&&count(70)+count(92)==0){if(tick%40==0)say("条件撤离需要免跑操券或闭架书库钥匙。",GOLD);return;}
  if(++s.progress>=200){
   if(at==1&&!take(70)&&!take(92)){s.progress=0;return;}
   finish(true,"撤离成功");
  }
 }
 void update(PlayerTickEvent.Post e){
  if(!(e.getEntity() instanceof ServerPlayer player)||studio.tick(player)||!ready(player)||p!=player)return;
  tick++;
  if(s.active){guardBar16();campaign.update();}
  if(fatal){finish(false,"行动失败");return;}
  if(queue!=-1){
   int next=queue;queue=-1;
   if(next==94||next==95)launch(next-94);else if(next==99)p.closeContainer();else if(next==98)plannedStart();else if(next==97)finish(false,"放弃行动");else open(next);
  }
  if(sheet!=null&&boxId>=0&&leftBox(boxId))closePack();if(tick%20==0)looseGlints();
  if(tick%100==0)save();
  if(tick%20==0){lab.second();spawn();}
  if(tick%20==5&&tick>=25)labels();
  if(!s.active){
   if(tick%40==0){restore();mailbox();if(p.getY()<32||p.getY()>46)go(home,180);}
   if(tick%20==0)apartmentTick();
   if(inApartment()){vaults.animate();gallery.animate();}
   if(tick==45||tick%100==0){staff();neighbors();exhibits();medalTick();}
   if(tick%10==0)hud();return;
  }
  if(tick%10==1||s.elapsed==0)syncSites();
  remaining=Math.max(0,(24000-s.elapsed+19)/20);if(--cooldown<0)cooldown=0;s.bell=cooldown;
  if(++s.elapsed>=24000){finish(false,"铃响  ·  超时");return;}
  if(s.wait>0){vaults.cancel();transit();return;}journalTick();
  opTick();if(!s.active)return;
  if(s.elapsed==9600)for(int k:s.quests)if(k==4){say("大草坪返场倒计时  ·  演出持续九分钟",GOLD);ding("block.note_block.chime");}
  if(s.elapsed==18000||s.elapsed==22800){title(s.elapsed==18000?"还剩五分钟":"最后一分钟",map.ends[s.exit].coord());ding("block.bell.use");}
  field.tick();
  if(vaults.opening>=0)vaults.tick();
  else if(inspect>=0){
   if(boxPin(inspect).d(p)>7)inspect=-1;
   else if(--inspectTime<=0){int box=inspect;inspect=-1;if(unpack(box)==null)closePack();}
   else searchLeft=inspectTime;
  }
  if(tick%10==0)activities();courseTick();
  if(s.board>=0)travel();
  if(s.elapsed%100==0){

   if(s.elapsed>=s.gallery31.sprintUntil&&areaUsed()>48)p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,110,0,false,false));
   if(s.elapsed>=s.gallery31.sprintUntil&&s.elapsed%300==0&&areaUsed()>48)say("负重较高  ·  校园物品超过 48 格",GOLD);
   if(s.mode==0)p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,110,0,false,false));
  }
  extract();if(tick%5==0)hud();
 }

record Mark(String serial,String source,int round,int tokens,int uses,int mode,int seconds){
 Mark(String serial,String source,int round,int tokens){this(serial,source,round,tokens,0,0,0);}
 Mark(String serial,String source,int round){this(serial,source,round,0);}
}
boolean valuable(int id){return id>=0&&id<prizes.length&&(id>=292||CampusLab.api(id)||prizes[id].t>=4||id>=118&&id<=123||id>=140&&id<=155);}
Mark stamp(int id){
 if(!valuable(id))return null;
 String from="候车厅";
 if(s.active){
  int j=near(map.rooms,65);
  from=j>=0?map.rooms[j].name:map.ends[s.origin].name+"→"+map.ends[s.exit].name;
  if(id>=118&&id<=123)from=acts[id<121?0:1];
 }
 return new Mark(UUID.randomUUID().toString(),from,s.round);
}
Mark readMark(ItemStack stack){
 int k=id(stack);if(k<0||k>=prizes.length)return null;
 var c=stack.get(DataComponents.CUSTOM_DATA);if(c!=null){
  var data=c.copyTag();String code=data.getStringOr("bell_serial","");
  if(!code.isEmpty())return new Mark(code,data.getStringOr("bell_place","候车厅"),data.getIntOr("bell_raid",0),CampusLab.tokens(stack),
      data.getIntOr("bell_uses",0),data.getIntOr("bell_mode",0),data.getIntOr("bell_seconds",0));
 }
   if(CampusLab.api(k))return new Mark(UUID.randomUUID().toString(),"额度卡",s.round,CampusLab.tokens(stack));
  return stamp(k);
}
ItemStack recordItem(int k,Mark mark){
 ItemStack v=prize(k,1);
  if(CampusLab.api(k)){
    int n=CampusLab.tokens(k,mark);
    CustomData.update(DataComponents.CUSTOM_DATA,v,t->t.putInt("bell_tokens",n));
    var q=prizes[k];
    named(v,q.name,Integer.parseInt(q.color.substring(1),16),TokenCurve.label(n)+"  ·  "+TokenCurve.price(n)+" 校园币",
          "1×1  ·  需随身撤离  ·  局外投入工作站",q.story);
  }
  if(mark==null)return v;
 CustomData.update(DataComponents.CUSTOM_DATA,v,t->{t.putString("bell_serial",mark.serial);t.putString("bell_place",mark.source);t.putInt("bell_raid",mark.round);t.putInt("bell_uses",mark.uses);t.putInt("bell_mode",mark.mode);t.putInt("bell_seconds",mark.seconds);});
 var lines=new ArrayList<Component>(v.get(DataComponents.LORE).lines());
 if(mark.uses>0){
  var d=Collections31.byId.get(k);
  if(d!=null)lines.set(0,text("房卡   ·   剩余 "+mark.uses+" / "+d.maxUses()+" 次   ·   "+Collections31.resale(k,mark.uses)+" 币",GREEN));
 }
 lines.add(text("第 "+mark.round+" 局   "+mark.source,GOLD));
 lines.add(text("藏品  "+mark.serial.substring(0,Math.min(8,mark.serial.length())).toUpperCase(Locale.ROOT),BLUE));
 v.set(DataComponents.LORE,new ItemLore(lines));return v;
}
Mark safeMark(int n){return n<0||n>=s.origins.length?null:s.origins[n];}
ItemStack album(int i){
 if(!s.gallery[i])return icon("gray_dye",prizes[i].name,GRAY,i>=118&&i<=123?acts[i<121?0:1]+" · 专场奖品":i>=96&&i<=115?"周年展品":"尚未带回");
 ItemStack v=prize(i,1);Integer n=s.book.ledger.get("p"+i);
 if(n!=null){
   var lines=new ArrayList<Component>(v.get(DataComponents.LORE).lines());lines.add(text("首次入藏  ·  第 "+n+" 局",GOLD));
   v.set(DataComponents.LORE,new ItemLore(lines));
 }
 return v;
}



// Journal data is part of the same world transaction as raid loot.
record Quest(String id,String title,String text,String speaker,int category,int faction,String prev,String goal,int target,int amount,int reward,String[] choice,int other,String[] reply){}
static final Quest[] stories=data("quests",Quest[].class);
static final Map<String,Quest> storyIndex=new LinkedHashMap<>();
static {for(Quest q:stories)if(storyIndex.put(q.id,q)!=null)throw new IllegalStateException(q.id);}
static final String[] factions={"校卫队","科研联合组","校医院","后勤保障组","学生自治会","校史档案组","地下交易网络","未知组织"};
static final String[] roles={"shield","spyglass","honey_bottle","iron_pickaxe","note_block","book","ender_pearl","echo_shard"};
static final String[] shelves={"主线","势力","校园","隐秘","首领","校史","已完成"};
static final String[] insignia={"writable_book","compass","map","ender_eye","amethyst_shard","feather","knowledge_book"};
static final String[] poolNames={"食堂与补给","教学用品","宿舍杂物","科研设备","社团用品","运动用品","快递物资","书库文献"};
static final String[] tierHelp={"初始赠送","第一章结章及后勤第一项委托","第三章结章及后勤前三项委托","八方联合保管任务及四区章","社团百团大战限定 · 暂未发放"};
static class Journal{
 int version=2,lastRound=-1,run,attention,medical,books,delivered,guardCount,quiet,fast,late,perfect,wealth,unhurt,samples,redFinds,readCount,day,forecast,dragon,distinct,walks;
 boolean injured,wing,sighting;
 int[] rep=new int[8],exits=new int[triad?9:7],runs=new int[8],events=new int[18];
 Set<String> done=new LinkedHashSet<>(),pending=new LinkedHashSet<>(),eligible=new LinkedHashSet<>(),visits=new HashSet<>(),announced=new HashSet<>();
 Set<Integer> firstFinds=new HashSet<>(),places=new HashSet<>(),looted=new HashSet<>(),stations=new HashSet<>(),rivals=new HashSet<>();
 Map<String,Integer> watch=new HashMap<>(),decisions=new HashMap<>(),ledger=new HashMap<>();
 List<String> tracked=new ArrayList<>(List.of("m01"));
 int[] types=new int[10];String latest="",lastNotice="";
 int bonusEvent=-1,bonusTicks,bonusNext=-1;boolean bonusDone;
 int preferred=-1;String guided=""; 
}
static boolean gated(Journal b,Quest q){return q.prev!=null&&!q.prev.isBlank()&&!b.done.contains(q.prev);}
static boolean live(Journal b,Quest q){return !gated(b,q)&&!b.done.contains(q.id)&&!b.pending.contains(q.id);}
int career(int f){int n=0;for(Quest q:stories)if(q.category==1&&q.faction==f&&s.book.done.contains(q.id))n++;return n;}
int careerTier(){int n=0;for(int i=0;i<8;i++)if(career(i)>=3)n++;return n;}
int badges(){int n=0;for(int i:s.seals)if(i>0)n++;return n;}
int caseRight(){
 var b=s.book;
 if(!b.done.contains("m08")||career(3)<1)return 0;
 if(!b.done.contains("m24")||career(3)<3)return 1;
 if(careerTier()<8||badges()<4||!b.done.contains("joint"))return 2;
 return 3;
}
void advanceCase(){
 int t=caseRight();if(t<=s.caseTier)return;
 var goods=secured();var packed=new Layout(CASE_W[t],CASE_H[t],goods).solve();
 if(packed==null)return;
 setSafe(t,packed);say("后勤已送达新安全箱  "+caseName(t),GOLD);ding("block.amethyst_block.chime");
}
int rank(int i){int n=s.book.rep[i];return n>=100?5:n>=68?4:n>=40?3:n>=20?2:n>=8?1:0;}
String rankLabel(int i){return new String[]{"初识","熟面孔","可靠","信赖","知己","同行者"}[rank(i)];}
Quest lead(){for(String k:s.book.tracked)if(storyIndex.containsKey(k)&&live(s.book,storyIndex.get(k)))return storyIndex.get(k);return null;}
String traceName(int i){
 Integer alias=Expedition31.positions.get(map.loot[i].pos());
 return alias!=null&&s.gallery31.enabled?field.label(Expedition31.BASE+alias):LABELS[map.models[i]];
}
Pin goalPin(Quest q){
 if(q==null)return null;int t=q.target;
 return switch(q.goal){
 case "visit","guard"->map.rooms[t];case "boss"->map.boss[t];case "event"->eventPin(t);
 case "trace"->{Pin a=map.loot[t];yield new Pin(a.x,a.y,a.z,traceName(t),a.kind);}
 case "exit"->map.ends[t];case "road"->map.roads[Math.min(3,s.road)];
 case "bus"->{int k=near(map.stops,10000);yield k<0?null:map.stops[k];}
 case "operation"->sites[t][0];
 case "group"->groupSite(t);
 default->null;};
}
Pin groupSite(int n){
 String[][] a={{"food","market"},{"study","exam"},{"dorm"},{"tech","code"},{"club"},{"sport"},{"parcel"},{"archive"}};
 Pin best=null;double m=999999;
 for(int i=0;i<map.loot.length;i++){Pin v=map.loot[i];if(s.active&&s.searched.contains(i))continue;
 for(String kind:a[n])if(kind.equals(v.kind)&&v.d(p)<m){m=v.d(p);best=v;}}
 return best;
}
String brief(Quest q){
 int t=q.target,n=q.amount;
 return switch(q.goal){
 case "visit","guard"->map.rooms[t].name+"  "+(q.goal.equals("guard")?"潜行":"停留")+n+" 秒";
 case "trace"->"搜完指定的"+traceName(t);
 case "search"->"搜完 "+n+" 个不同容器";
 case "loose"->"捡起 "+n+" 件露天物资";
 case "event"->"完成「"+events[t]+"」";
 case "bus"->"刷卡乘坐校车";
 case "boss"->"战胜"+map.boss[t].name;
 case "exit"->"从"+map.ends[t].name+"撤离";
 case "kill"->"驱散 "+n+" 只异怪";
 case "value"->"当局新物资估值达到 "+n+" 币";
 case "road"->"累计拓印 "+n+" 条校史路碑";
 case "collect"->"拾光册累计点亮 "+n+" 件";
 case "operation"->"完成「"+acts[t]+"」并获得奖品";
 case "group"->"新带出 "+poolNames[t]+" × "+n;
 case "route"->"穿越 "+map.ends[pairs[t][0]].name+" ↔ "+map.ends[pairs[t][1]].name;
 case "quiet"->"全程不击杀";
 case "streak"->"连续撤离 "+n+" 次";
 case "speed"->"开局 "+clock(n)+" 内撤离";
 case "later"->"最后 "+n+" 秒内撤离";
 case "campus"->"完成 "+n+" 项校园活动";
 default->throw new IllegalArgumentException(q.goal);};
}
static int gained(State s,Map<String,Integer> now,int k){return Math.max(0,now.getOrDefault(""+k,0)-s.carried.getOrDefault(""+k,0));}
boolean met(Quest q,Map<String,Integer> now,int value,boolean special,int end){
 int t=q.target,n=q.amount;var b=s.book;
 return switch(q.goal){
 case "visit","guard"->b.visits.contains(q.id);
 case "trace"->s.searched.contains(t);
 case "search"->s.searched.size()>=n;
 case "loose"->s.taken>=n;
 case "event"->s.eventDone[t];
 case "bus"->s.used;
 case "boss"->s.champ[t];
 case "exit"->end==t;
 case "kill"->s.kills>=n;
 case "value"->value>=n;
 case "road"->s.road>=n;
 case "collect"->found(0,prizes.length)>=n;
 case "operation"->special&&s.op==t;
 case "group"->{int cnt=Collections31.matches(s,now,t);for(int i=t*12;i<t*12+12;i++)if(i!=32)cnt+=gained(s,now,i);yield cnt>=n;}
 case "route"->s.op<0&&s.route==t&&end==s.exit;
 case "quiet"->s.kills==0;
 case "streak"->s.streak>=n;
 case "speed"->s.elapsed<=20*n;
 case "later"->24000-s.elapsed<=20*n;
 case "campus"->s.task>=n;
 default->false;
 };
}
void followNext(Quest q){
 var b=s.book;int ix=b.tracked.indexOf(q.id);if(ix<0)return;
 b.tracked.remove(ix);
 for(Quest k:stories)if(q.id.equals(k.prev)&&live(b,k)&&!b.tracked.contains(k.id)){b.tracked.add(ix,k.id);return;}
}
void completeStory(Quest q,int decision){
 var b=s.book;if(!b.done.add(q.id))return;
 b.pending.remove(q.id);int f=decision==1?q.other:Math.max(q.faction,0);
 if(q.faction>=0||decision>=0)b.rep[f]=Math.min(150,b.rep[f]+(q.category==1?12:8));
 if(decision>=0){
  b.decisions.put(q.id,decision);
  if(q.reply!=null&&q.reply.length>decision)say(q.speaker+"  ·  "+q.reply[decision],BLUE);
 }
 s.cash+=q.reward;b.latest=q.id;followNext(q);
 if(q.id.equals("m02"))say("钥匙已找回。打开 /jl 的床，前往留守者公寓。",GOLD);
 if(q.id.equals("m24"))title("第九站","第一卷完  ·  失联者的留言已经送达");
 say("交卷  "+q.title+"   +"+q.reward+" 币",GREEN);
}
void settleStories(int net,boolean special,int end){
 var b=s.book;if(b.lastRound>=s.round)return;b.lastRound=s.round;
 var now=items();var batch=new ArrayList<Quest>();
 for(String id:b.eligible){Quest q=storyIndex.get(id);if(q!=null&&live(b,q)&&met(q,now,net,special,end))batch.add(q);}
 for(Quest q:batch){
  if(q.choice!=null&&q.choice.length==2){b.pending.add(q.id);say("有一封等你回复的信  ·  "+q.title+"   /jl → 委托簿",GOLD);}
  else completeStory(q,-1);
 }
 if(!b.done.contains("joint")&&b.eligible.contains("joint")&&badges()==4&&careerTier()==8&&net>=1500&&s.taken>0&&s.searched.size()>=3){
  b.done.add("joint");say("联合保管委托完成。八方已签收样本。",GREEN);
 }
 if(end>=0){
  if(end>=b.exits.length)b.exits=Arrays.copyOf(b.exits,end+1);
  b.exits[end]++;
 }
 if(s.op<0&&end==s.exit)b.runs[s.route*2+(s.reverse?1:0)]++;
 for(int i=0;i<6;i++)if(s.eventDone[i])b.events[i]++;
 if(s.used)b.stations.add(s.spin);
 if(!s.used)b.walks++;
 if(s.kills==0)b.quiet++;
 if(s.elapsed<=12000)b.fast++;
 if(s.elapsed>=23400)b.late++;
 if(!b.injured)b.unhurt++;
 if(s.mode==2)b.perfect++;
 b.wealth=Math.max(net,b.wealth);b.books+=s.searched.size();b.delivered+=s.taken;b.guardCount+=s.kills;
 b.looted.addAll(s.searched);
 if(b.bonusDone){b.events[b.bonusEvent+6]++;b.bonusNext=(b.bonusEvent+1)%12;}
 if(s.eventDone[4])b.bonusNext=6;if(s.eventDone[3])b.bonusNext=8;
 for(int i=0;i<prizes.length;i++)if(gained(s,now,i)>0){b.ledger.putIfAbsent("p"+i,s.round);if(prizes[i].t>=5)b.redFinds++;if(i>=140&&i<=155)b.samples++;}
 advanceCase();
}
void muster(){
 var b=s.book;b.eligible.clear();b.visits.clear();b.watch.clear();b.announced.clear();b.injured=false;b.attention=0;b.run=0;b.medical=0;
 for(Quest q:stories)if(live(b,q))b.eligible.add(q.id);
 if(careerTier()==8&&badges()==4&&b.done.contains("m24"))b.eligible.add("joint");
 b.sighting=false;b.wing=random.nextInt(100)<(s.mode==2?65:s.round%2==0?30:18);
 b.bonusDone=false;b.bonusTicks=0;b.bonusEvent=b.bonusNext>=0?b.bonusNext:random.nextInt(12);b.bonusNext=-1;
 if(s.op<0){
  storyEcho();
  Set<Integer> assigned=new HashSet<>();
  for(String id:b.tracked){Quest q=storyIndex.get(id);if(q!=null&&live(b,q)&&q.goal.equals("event")&&assigned.add(q.target/2))s.quests[q.target/2]=q.target;}
 }
 Quest focus=lead();if(focus!=null){say("追踪  "+focus.title+"  ·  "+brief(focus),BLUE);if(s.op<0&&goalPin(focus)!=null){s.stopTarget=100;b.guided=focus.id;}}
}
void plannedStart(){
 var b=s.book;Quest q=lead();
 if(b.preferred==8||q==null&&b.preferred<0){start(random.nextInt(4),random.nextBoolean());return;}
 if(b.preferred>=0){start(b.preferred/2,b.preferred%2==1);return;}
 if(q.goal.equals("operation")){launch(q.target);return;}
 if(q.goal.equals("route")){start(q.target,random.nextBoolean());return;}
 Pin loc=goalPin(q);if(loc==null){start(random.nextInt(4),random.nextBoolean());return;}
 double best=1e9;int pick=0;
 for(int j=0;j<8;j++){
  Pin a=map.ends[pairs[j/2][j%2]],c=map.ends[pairs[j/2][1-j%2]];
  if(q.goal.equals("exit")&&c!=loc)continue;
  double score=Math.hypot(a.x-loc.x,a.z-loc.z)+(q.goal.equals("event")&&q.target==0?.25:1.1)*Math.hypot(c.x-loc.x,c.z-loc.z)+random.nextInt(160);
  if(score<best){pick=j;best=score;}
 }
 start(pick/2,pick%2==1);
}
void journalTick(){
 var b=s.book;
 if(b.attention>0)b.attention--;if(b.medical>0)b.medical--;
 if(!p.isSprinting()||b.attention>0||s.field>=0||s.op>=0||p.getY()<64||p.getY()>67)b.run=0;
 else b.run++;
 if(s.elapsed%10!=0)return;
 if(b.run>=60&&nearRoute()){
  p.addEffect(new MobEffectInstance(MobEffects.SPEED,13,0,false,false,false));
  if(s.elapsed%100==0)p.getFoodData().setSaturation(Math.min(10,p.getFoodData().getSaturationLevel()+1.25f));
 }
 for(String id:b.eligible){
  Quest q=storyIndex.get(id);if(q==null||b.visits.contains(id))continue;
  if(q.goal.equals("visit")||q.goal.equals("guard")){
   Pin r=map.rooms[q.target];
   boolean outside=triad&&id.startsWith("triad")?(r.d(p)>6||Math.abs(r.y-p.getY())>2):r.d(p)>15;
   if(outside||q.goal.equals("guard")&&!p.isShiftKeyDown()){b.watch.remove(id);continue;}
   int n=b.watch.merge(id,1,Integer::sum);
   if(n>=q.amount*2){b.visits.add(id);say("调查完成  ·  "+q.title+"   安全撤离后交卷",GREEN);ding("entity.experience_orb.pickup");}
   else if(b.tracked.contains(id))notice(q.title+"  "+(n/2.0)+" / "+q.amount+" 秒");
  }
 }
 if(s.elapsed%20==0){
  for(int j=0;j<map.rooms.length;j++)if(map.rooms[j].d(p)<15)b.places.add(j);
  for(String id:b.tracked){Quest q=storyIndex.get(id);if(q==null||!b.eligible.contains(id)||b.announced.contains(id))continue;
   if(Set.of("visit","guard","trace","search","loose","event","bus","boss","kill","campus","road").contains(q.goal)&&met(q,Map.of(),0,false,-1)){
    b.announced.add(id);notice("✓ "+q.title+"   ·   可以撤离");if(s.stopTarget==100&&b.guided.equals(q.id))s.stopTarget=-1;
   }
  }
 }
 sideTick();
}
boolean nearRoute(){
 for(int[][] path:map.paths)for(int[] k:path){double x=p.getX()-k[0],z=p.getZ()-k[1];if(x*x+z*z<=121)return true;}return false;
}


// The journal reuses the native six-row container. Its slots are inert on the server.
int journalCategory=0,journalPage=0;String journalId="";
static final String[] bonusNames={"书脊上的暗号","找回准考证","食堂留灯","拆下车铃","橘园盘点","兰园夜读","后台返场","换班的哨声","寄错的地址","过热报警","助教的留言","空床登记"};
static final int[] bonusRooms={0,3,7,10,12,16,17,21,19,23,27,31};
static final int[] bonusItem={95,21,9,34,28,19,58,70,80,45,22,10};
static final String[] sideLore={"三本书挤着一张车票，字迹像是刚写完。","照片里没有人，钢印下却有你的学号。","锅里留着最后一份夜宵。阿姨说，回来就好。","响了一声，车棚另一头传来同样的铃声。","少一瓶豆浆。收银小票上签了明天的日期。","窗边的灯灭了，桌上却还留着半句晚安。","歌手没能谢幕，返听里一直在放散场后的掌声。","秒表停在第十三圈，队旗忽然迎着风展开。","寄件人与收件人同名，两个地址相隔二十年。","风扇转慢时，主机里传来一段失真的下课铃。","空白页上显出一行金字。先证存在，再求答案。","床单平整。值班本上最后一栏写着，已回宿舍。"};
String sideRule(int k){return switch(k%4){case 0->"潜行辨认 4 秒";case 1->"附近停留 6 秒";case 2->"本局先搜两箱，再停留 3 秒";default->"蹲下等待 5 秒";};}
void sideTick(){
 var b=s.book;int k=b.bonusEvent;
 if(b.wing&&!b.sighting&&map.rooms[3].d(p)<105){
  b.sighting=true;b.dragon++;say("广播忽然停了。窗外掠过一片试卷，白纸上只剩两条辅助线。",GOLD);ding("entity.ender_dragon.flap");
 }
 if(b.sighting)dragonFlight();
 if(k<0||b.bonusDone||s.op>=0)return;
 Pin t=map.rooms[bonusRooms[k]];int need=new int[]{8,12,6,10}[k%4];
 if(t.d(p)>14||(k%4==0||k%4==3)&&!p.isShiftKeyDown()||k%4==2&&s.searched.size()<2){b.bonusTicks=0;return;}
 if(++b.bonusTicks<need){notice(bonusNames[k]+"  "+b.bonusTicks*100/need+"%");return;}
 b.bonusDone=true;s.task++;s.bonus+=260;grant(prize(bonusItem[k],1));say(bonusNames[k]+"  ·  "+sideLore[k],GREEN);ding("block.note_block.chime");save();
}
String planName(){
 int d=s.book.preferred;if(d==8)return "随机穿校";
 if(d<0)return "按首项任务选路";
 return map.ends[pairs[d/2][d%2]].name+" → "+map.ends[pairs[d/2][1-d%2]].name;
}
void actionIcons(SimpleContainer inv){
 var b=s.book;Quest q=lead();
 inv.setItem(30,icon("writable_book","委托簿   "+(b.done.size()-(b.done.contains("joint")?1:0))+" / "+stories.length,GOLD,q==null?"可同时追踪三件事":q.title,q==null?"符合条件自动记录":brief(q),b.pending.isEmpty()?"交卷需成功撤离":"有 "+b.pending.size()+" 封回信待处理"));
 inv.setItem(32,icon("name_tag","八方联络簿",BLUE,"声望、回信与联合保管委托"));
 if(!s.active){
  inv.setItem(34,icon("blue_bed","留守者公寓",GOLD,b.done.contains("m02")?"进入公寓与展柜":"完成第二个主线任务获得钥匙"));
  inv.setItem(16,icon("map",planName(),GREEN,"选路线或由委托簿安排"));
 }else if(b.bonusEvent>=0&&s.op<0){
  int k=b.bonusEvent;inv.setItem(34,icon(b.bonusDone?"lime_dye":"lantern",bonusNames[k],b.bonusDone?GREEN:GOLD,map.rooms[bonusRooms[k]].coord(),b.bonusDone?sideLore[k]:sideRule(k),"点击追踪"));
 }
}
List<String> questLines(Quest q,boolean detail){
 var b=s.book;List<String> lines=new ArrayList<>();
 if(detail){
  lines.add((q.speaker==null?"值班室":q.speaker)+(q.faction>=0?"  ·  "+factions[q.faction]:""));
  for(int i=0;i<q.text.length();i+=19)lines.add(q.text.substring(i,Math.min(q.text.length(),i+19)));
 }
 lines.add(brief(q));
 Pin a=goalPin(q);if(a!=null&&!q.goal.equals("group")&&!q.goal.equals("bus"))lines.add(a.coord()+"  Y "+a.y);
 if(q.goal.equals("group"))lines.add("匹配的物品在委托详情中列出");
 if(q.goal.equals("event"))lines.add(eventDesc(q.target));
 if(b.done.contains(q.id)){lines.add("已交卷");if(b.decisions.containsKey(q.id)&&q.reply!=null)lines.add(q.reply[b.decisions.get(q.id)]);}
 else if(b.pending.contains(q.id))lines.add("已带回证据  ·  请选一封回信");
 else lines.add("成功撤离   +"+q.reward+" 币");
 return lines;
}
interface Button {void press(int slot,int btn);}
void board(String label,SimpleContainer inv,Button act){
 inv.setItem(45,icon("oak_sign","返回",GOLD));inv.setItem(53,icon("barrier","合上",RED));
 p.openMenu(new SimpleMenuProvider((id,inventory,pl)->new ChestMenu(MenuType.GENERIC_9x6,id,inventory,inv,6){
  @Override public void clicked(int slot,int btn,ContainerInput type,Player who){
   if(who!=p||fatal||p.containerMenu!=this||type!=ContainerInput.PICKUP||slot<0||slot>=54||tick-lastClick<3||queue>=0){broadcastFullState();return;}
   lastClick=tick;if(slot==53)queue=99;else act.press(slot,btn);broadcastFullState();
  }
  @Override public ItemStack quickMoveStack(Player u,int z){return ItemStack.EMPTY;}
 },Component.literal(label)));
}
void pinQuest(Quest q){
 var b=s.book;if(q==null)return;
 if(b.pending.contains(q.id)){journalId=q.id;queue=61;return;}
 if(!live(b,q))return;
 b.tracked.remove(q.id);b.tracked.add(0,q.id);while(b.tracked.size()>3)b.tracked.remove(3);
 if(!s.active){b.preferred=-1;queue=60;}
 else {if(goalPin(q)!=null){b.guided=q.id;s.stopTarget=100;}else s.stopTarget=-1;queue=99;say(q.title+"  ·  "+brief(q),GOLD);}
 save();
}
void factionMenu(){
 var b=s.book;var inv=new SimpleContainer(54);
 for(int i=0;i<8;i++){
  String who="",next="本阶段已完成";for(Quest q:stories)if(q.category==1&&q.faction==i&&!b.done.contains(q.id)){who=q.speaker;next=q.title;break;}
  inv.setItem(10+i/4*9+i%4*2,icon(roles[i],factions[i]+"  ·  "+rankLabel(i),GOLD,who+"  "+b.rep[i]+" 声望",next,"后勤折扣与专项兑换见下排"));
  if(!s.active){int k=exchangeID[i],cost=exchangeCost(i);
   inv.setItem(28+i/4*9+i%4*2,icon(roles[i],prizes[k].name+"  "+cost+" 币",rank(i)>=2?GREEN:GRAY,"需该势力达到可靠（20 声望）","领取后可带入行动"));}
 }
 inv.setItem(4,icon("ender_chest","联合保管  ·  3×3",GOLD,s.caseTier>=2?"✓ 已获得 2×3":"需完成第三章与后勤三项委托","每方三项委托  "+careerTier()+"/8    首领章  "+badges()+"/4","达标后的同一局搜三箱、捡一件散物","新物资估值至少 1500 币并撤离",b.done.contains("joint")?"已签收":"请回候车厅确认进度"));
 board("八方联络簿   /   "+s.cash+" 币",inv,(j,m)->{
  if(j==45){queue=0;return;}
  for(int i=0;i<8;i++){
   if(j==10+i/4*9+i%4*2)for(Quest q:stories)if(q.category==1&&q.faction==i&&!b.done.contains(q.id)){journalCategory=1;journalId=q.id;queue=61;return;}
   if(!s.active&&j==28+i/4*9+i%4*2&&rank(i)>=2){
    int cost=exchangeCost(i);
    if(s.cash>=cost&&p.getInventory().add(prize(exchangeID[i],1))){s.cash-=cost;save();ding("entity.item.pickup");queue=62;}else say("请确认余额和物品栏空位。",GOLD);
   }
  }
 });
}
static final int[] exchangeID={69,41,127,3,51,88,78,142};
int exchangeCost(int i){return Math.max(30,prizes[exchangeID[i]].price*(152-8*rank(i))/100);}
static String routeDescription(int route){
 if(!fold.folded)return "正常步行约 "+new String[]{"13分28秒","11分56秒","12分58秒","9分24秒"}[route];
 if(fold.lengths!=null&&fold.lengths.length==4){
  int d=fold.lengths[route],sec=(int)Math.round(d/5.5);
  return "约 "+d+" 格  ·  跑步约 "+sec/60+" 分 "+sec%60+" 秒";
 }
 int[][] path=map.paths[route];
 double length=0;
 for(int i=1;i<path.length;i++)length+=Math.hypot(path[i][0]-path[i-1][0],path[i][1]-path[i-1][1]);
 return "折叠路线约 "+Math.round(length)+" 格";
}
void routesMenu(){
 if(s.active){open(0);return;}var inv=new SimpleContainer(54);
 for(int i=0;i<8;i++){
  Pin a=map.ends[pairs[i/2][i%2]],c=map.ends[pairs[i/2][1-i%2]];
  inv.setItem(10+i/4*9+i%4*2,icon("map",a.name+" → "+c.name,s.book.preferred==i?GOLD:BLUE,"沿线冲刺 3 秒后加速",routeDescription(i/2)));
 }
 inv.setItem(30,icon("compass","按首项任务选路",GOLD));inv.setItem(32,icon("ender_eye","随机穿校",BLUE));
 board("选择下次出击路线",inv,(j,m)->{
  if(j==45){queue=0;return;}for(int i=0;i<8;i++)if(j==10+i/4*9+i%4*2){s.book.preferred=i;queue=0;save();return;}
  if(j==30||j==32){s.book.preferred=j==30?-1:8;queue=0;save();}
 });
}


// Only immutable snapshots cross between the integrated server and renderer.
record Letter(Quest quest,String task,String position,int state,int pin,int answer){}
record Postal(int serial,boolean active,int total,String time,List<Letter> entries,List<String> pins,String focus){}
volatile Postal post;int postId;
void openPost(String focus){
 if(studio.editing(p))return;
 if(s==null||p==null||fatal||sheet!=null||study!=null)return;
 if(p.containerMenu!=p.inventoryMenu)p.closeContainer();
 publishPost(focus);Letters.appear(this);
}
void publishPost(String focus){
 var b=s.book;var list=new ArrayList<Letter>();campaign.letters(list);
 for(Quest q:stories){
  int status=b.pending.contains(q.id)?1:b.done.contains(q.id)?2:live(b,q)?0:-1;
  if(status<0)continue;
  Pin t=status==0?goalPin(q):null;
  String where=t==null?"":t.name+"   "+t.x+" / "+t.y+" / "+t.z;
  if(q.goal.equals("event"))where=eventDesc(q.target)+" · "+eventPin(q.target).name;
  if(q.goal.equals("group"))where="可交付   "+prizes[q.target*12].name+"、"+prizes[q.target*12+1].name+" 等";
  list.add(new Letter(q,brief(q),where,status,b.tracked.indexOf(q.id),b.decisions.getOrDefault(q.id,-1)));
 }
 post=new Postal(++postId,s.active,b.done.size()-(b.done.contains("joint")?1:0),s.active?clock():"候车厅",List.copyOf(list),List.copyOf(b.tracked),focus);
}
void postKey(){
 var host=server;if(host==null)return;
 host.execute(()->{if(host==server&&p!=null&&s!=null&&p.containerMenu==p.inventoryMenu)openPost("");});
}
void postAct(Postal seen,String id,int choice){
 var host=server;if(host==null)return;
 host.execute(()->{
  if(host!=server||seen!=post||p==null||s==null||fatal||s.active!=seen.active()||p.containerMenu!=p.inventoryMenu)return;
  var b=s.book;Quest q=storyIndex.get(id);
  if(choice==-4){post=null;queue=0;return;}
  if(id!=null&&id.startsWith("studio/")){campaign.track(id,choice);return;}
  if(q==null)return;
  if(choice>=0&&choice<=1&&!s.active&&b.pending.contains(id)&&q.choice!=null){
    completeStory(q,choice);advanceCase();publishPost(id);save();return;
  }
  if(!live(b,q))return;
  if(choice==-3){b.tracked.remove(id);save();publishPost(id);return;}
  if(choice==-2){pinQuest(q);queue=-1;if(s.active)post=null;else publishPost(id);}
 });
}
void shutPost(Postal seen){var host=server;if(host!=null)host.execute(()->{if(server==host&&post==seen)post=null;});}



static final String[] residents={"周砚","唐栩","林禾","许师傅","小满","沈苇","阿秤","第九席"};
static final int[][] seats={{-6,197},{6,197},{-9,203},{-9,196},{10,196},{9,203},{-4,213},{4,213}};
static final String[] greetings={"那两张工牌，哪张才是我的？","如果仪表指向昨天，先记录，别调零。","不管谁在外面敲门，先问他冷不冷。","先吃口热的，我这儿还留着灯。","海报上的空白，能不能留到毕业再填？","档案袋里夹着两张同名的借书条。","账本上那一毛钱，谁也别替我划掉。","第九个座位上，从来没有人坐过。"};
void contact(int i){
 var b=s.book;String welcome=greetings[i];
 String branch="f"+i+"_09";Quest finalQ=storyIndex.get(branch);
 if(b.decisions.containsKey(branch)&&finalQ!=null&&finalQ.reply!=null)welcome=finalQ.reply[b.decisions.get(branch)];
 say(residents[i]+"  ·  "+welcome,BLUE);
 for(Quest q:stories)if(q.category==1&&q.faction==i&&!b.done.contains(q.id)){
  openPost(q.id);return;
 }
 factionMenu();
}
void neighbors(){
 if(s.active||inApartment())return;
 boolean[] seen=new boolean[8];
 for(Entity e:w.getAllEntities())for(String tag:e.entityTags())if(tag.startsWith("jl.contact.")&&tag.length()==12){
  int i=tag.charAt(11)-'0';if(i>=0&&i<8){if(seen[i])e.discard();seen[i]=true;}
 }
 for(int i:new int[]{0,1,2,5,6,7}){
  if(seen[i])continue;
  int x=seats[i][0],z=seats[i][1];
  if(!w.hasChunkAt(new BlockPos(x,34,z)))continue;
  var type=BuiltInRegistries.ENTITY_TYPE.getValue(key(i==0||i==5?"easy_npc:villager":i==7?"easy_npc:humanoid":"easy_npc:humanoid_slim"));
  if(type==null||type==EntityTypes.PIG)continue;
  var npc=type.create(w,EntitySpawnReason.COMMAND);
  if(npc==null)continue;
  npc.snapTo(x+.5,34,z+.5,z>210?180:x<0?-90:90,0);npc.addTag("jl.contact."+i);
  npc.setCustomName(text(residents[i],i==7?GOLD:WHITE));npc.setCustomNameVisible(true);
  if(npc instanceof Mob m){m.setNoAi(true);m.setPersistenceRequired();}
  w.addFreshEntity(npc);
 }
}
void storyEcho(){
 var b=s.book;
 if(b.decisions.containsKey("m08")){
  boolean posters=b.decisions.get("m08")==1;
  if(s.round%4==0){b.bonusEvent=posters?6:7;say(posters?"小满把寻人启事贴到了后台。":"周砚在更衣室的值班簿上留下了一张回执。",BLUE);}
 }
 if(b.decisions.containsKey("m16")&&s.round%4==1){
  boolean archive=b.decisions.get("m16")==0;b.bonusEvent=archive?0:2;
  say(archive?"档案室把副票藏回原书。去文正闭架书库看看。":"小满约你去梅园夜宵窗口。她带着那张车票。",GOLD);
 }
 if(b.decisions.containsKey("m24")&&s.round%4==2){
  boolean speak=b.decisions.get("m24")==0;
  b.bonusEvent=speak?11:9;
  say(speak?"第九站的回信已经送到了校医院。":"机房正在反复播放那一段静音。",BLUE);
 }
}


 // 纪忠楼 · 做题龙. Local axes: +Z muzzle, +X starboard, +Y spine.
 // One shared origin prevents the two wings being tracked in different chunks.
 static final String DRAGON_TAG="jl.inkflight";
 static final class FlightPart extends net.minecraft.world.entity.Display.BlockDisplay {
  private final CompoundTag poseData=new CompoundTag();
  FlightPart(ServerLevel world,BlockPos origin,String material){
   super(EntityTypes.BLOCK_DISPLAY,world);
   BlockState state=BuiltInRegistries.BLOCK.getValue(key(material)).defaultBlockState();
   poseData.store("block_state",BlockState.CODEC,world.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE),state);
   poseData.putFloat("view_range",3.8f);
   poseData.putInt("start_interpolation",0);
   poseData.putInt("interpolation_duration",10);
   CompoundTag light=new CompoundTag();light.putInt("block",11);light.putInt("sky",15);poseData.put("brightness",light);
   snapTo(origin.getX()+.5,origin.getY(),origin.getZ()+.5,0,0);
   setNoGravity(true);setSilent(true);addTag(DRAGON_TAG);
  }
  void placePart(com.mojang.math.Transformation transform){
   poseData.store("transformation",com.mojang.math.Transformation.CODEC,transform);
   // Display's vanilla loader synchronizes the transform and restarts client interpolation.
   super.readAdditionalSaveData(net.minecraft.world.level.storage.TagValueInput.create(
    net.minecraft.util.ProblemReporter.DISCARDING,level().registryAccess(),poseData));
  }
  @Override public boolean shouldBeSaved(){return false;}
 }
 final List<FlightPart> flightParts=new ArrayList<>(64);
 BlockPos flightOrigin;
 int flightLast=-1,flightRound=-1;
 double flightStart;
 void endFlight(){
  for(var a:flightParts)if(!a.isRemoved())a.discard();
  flightParts.clear();flightOrigin=null;flightLast=flightRound=-1;
  if(w==null)return;
  List<Entity> stale=new ArrayList<>();
  for(Entity e:w.getAllEntities())if(e instanceof net.minecraft.world.entity.Display.BlockDisplay&&e.entityTags().contains(DRAGON_TAG))stale.add(e);
  stale.forEach(Entity::discard);
 }
 static record InkPart(String material,org.joml.Vector3f corner,org.joml.Quaternionf rotation,org.joml.Vector3f scale){}
 static final class InkDragon {
  static final String INK="blue_concrete",EDGE="blue_terracotta",GILT="gold_block",PAGE="smooth_quartz",WAX="red_concrete";
  final List<InkPart> parts=new ArrayList<>(64);
  final org.joml.Quaternionf turn;
  final org.joml.Vector3f center;
  final double wave;
  static org.joml.Vector3f pt(double x,double y,double z){return new org.joml.Vector3f((float)x,(float)y,(float)z);}
  static org.joml.Quaternionf rot(double yaw,double pitch,double roll){
   return new org.joml.Quaternionf().rotationYXZ((float)yaw,(float)pitch,(float)roll);
  }
  void box(String mat,double x,double y,double z,double dx,double dy,double dz){
   box(mat,pt(x,y,z),rot(0,0,0),dx,dy,dz);
  }
  void box(String mat,org.joml.Vector3f mid,org.joml.Quaternionf local,double dx,double dy,double dz){
   var q=new org.joml.Quaternionf(turn).mul(local).normalize();
   var corner=q.transform(pt(-dx*.5,-dy*.5,-dz*.5)).add(turn.transform(new org.joml.Vector3f(mid))).add(center);
   parts.add(new InkPart(mat,corner,q,pt(dx,dy,dz)));
  }
  void spar(String mat,org.joml.Vector3f a,org.joml.Vector3f b,double width,double high){
   double x=b.x-a.x,y=b.y-a.y,z=b.z-a.z;
   var axis=rot(Math.atan2(x,z),-Math.atan2(y,Math.hypot(x,z)),0);
   box(mat,new org.joml.Vector3f(a).lerp(b,.5f),axis,width,high,a.distance(b)+.09);
  }
  // The two wing bones have different phases. The four vanes overlap on the downstroke.
  void wing(int side){
   double roll=.14+.62*Math.sin(wave),tip=-.13+.72*Math.sin(wave-.9);
   var root=pt(side*1.03,.54,2.5);var upper=rot(0,0,side*roll);var lower=rot(0,0,side*tip);
   var wrist=upper.transform(pt(side*6.6,0,0)).add(root);
   var point=lower.transform(pt(side*10.3,0,-6.15)).add(wrist);
   box(PAGE,upper.transform(pt(side*3.34,0,-3.41)).add(root),upper,6.78,.24,7.1);
   spar(INK,root,wrist,.74,.76);
   box(GILT,upper.transform(pt(side*3.25,-.02,.38)).add(root),upper,6.5,.39,.21);
   box(WAX,upper.transform(pt(side*1.6,0,-3.61)).add(root),upper,.22,.32,6.48);
   for(double z:new double[]{-2.55,-4.28})
    box("light_blue_terracotta",upper.transform(pt(side*4.15,0,z)).add(root),upper,3.65,.31,.20);
   spar(EDGE,wrist,point,.68,.69);
   box(GILT,wrist,lower,1.04,.93,1.01);
   for(int i=0;i<4;i++){
    double x=1.22+2.46*i,depth=8.08-.72*x;
    var a=lower.transform(pt(x*side,(i%2)*.042,-.60*x-depth*.5+.23)).add(wrist);
    var q=new org.joml.Quaternionf(lower).rotateY((float)(side*(.09+.032*i)));
    box(i%2==0?"quartz_pillar":"white_concrete",a,q,2.62,.23,depth+.71);
   }
  }
  void tail(){
   var joint=pt(0,0,-4.15);
   for(int j=0;j<7;j++){
    double v=wave*.5-j*.54;
    var q=rot(.52*Math.sin(v),.21*Math.cos(v+.94)-.03,.13*Math.sin(v));
    double d=1.88-.225*j;
    var c=q.transform(pt(0,0,-.96)).add(joint);
    box(j%2==0?INK:EDGE,c,q,d,d*.94,2.18);
    if(j%2==0&&j<6)box(GILT,q.transform(pt(0,.11*d,-.66)).add(joint),q,d*1.08,d, .38);
    joint=q.transform(pt(0,0,-1.91)).add(joint);
    if(j==6)for(int s:new int[]{-1,1}){
     var tip=q.transform(pt(1.31*s,.36,-1.28)).add(joint);
     spar(s>0?PAGE:GILT,joint,tip,.73,.26);
    }
   }
  }
  InkDragon(double angle,double flap,double ox,double oy,double oz){
   wave=flap;
   double sn=Math.sin(angle),cs=Math.cos(angle);
   // Centre of the two roof ridges. The 1.6 region's highest block here is y=120.
   center=pt(ox+45*cs,oy+3*Math.sin(2*angle+.35)+.64*Math.cos(flap)-2*sn,oz+74*sn);
   turn=rot(Math.atan2(-45*sn,74*cs),-.071*Math.cos(2*angle+.35),.16+.09*sn);
   box(INK,0,0,.63,3.12,2.78,5.74);
   box(EDGE,0,0,-2.94,2.38,2.08,3.38);
   box("smooth_sandstone",0,-1.19,.74,2.35,.64,5.37);
   for(int j=0;j<3;j++){
    box(GILT,0,-.28,2.09-1.63*j,3.24,2.63,.31);
    box(GILT,pt(0,1.59,2.05-1.71*j),rot(0,-.55,0),.56,1.17,1.02);
   }
   for(int side:new int[]{-1,1}){
    var ankle=pt(side*1.61,-1.24,-3.83);
    spar(INK,pt(side*.86,.09,-1.98),ankle,.79,.80);
    spar("yellow_terracotta",ankle,pt(side*1.25,-1.59,-4.98),.51,.49);
   }
   spar(EDGE,pt(0,0,3.26),pt(0,.88,6.86),1.91,1.84);
   box(GILT,pt(0,.62,5.58),rot(0,-.215,0),2.08,2.07,.44);
   box(INK,0,1.12,7.63,2.68,2.18,2.66);
   box(EDGE,0,.9,9.6,2.08,1.09,2.01);
   box(GILT,pt(0,.18,9.46),rot(0,.07,0),1.83,.32,2.15);
   for(int side:new int[]{-1,1}){
    box("sea_lantern",side*1.31,1.16,8.27,.28,.64,.91);
    box(GILT,pt(side*1.34,1.61,8.27),rot(0,.21,0),.43,.26,1.43);
    var root=pt(side*.8,1.87,7.2);var end=pt(side*1.62,3.95,5.67);
    spar("yellow_concrete",root,end,.52,.52);
    spar("black_concrete",end,pt(side*1.86,4.56,5.21),.29,.29);
    spar(PAGE,pt(side*.95,.66,10.02),pt(side*2.72,.12,7.47),.28,.2);
    wing(side);
   }
   tail();
  }
 }
 void dragonFlight(){
  if(s==null||!s.active||p==null||w==null||!s.book.sighting){
   if(flightOrigin!=null)endFlight();return;
  }
  double x=map.rooms[3].x+.5,z=map.rooms[3].z+24.5;
  double dx=p.getX()-x,dz=p.getZ()-z;
  if(dx*dx+dz*dz>154*154||p.getY()<50){
   if(flightOrigin!=null)endFlight();return;
  }
  if(flightOrigin!=null&&flightRound==s.round&&flightLast==s.elapsed)return;
  if(flightOrigin!=null&&(flightRound!=s.round||!w.hasChunkAt(flightOrigin)||
       flightParts.stream().anyMatch(e->e.isRemoved()||e.level()!=w)))endFlight();
  if(flightOrigin==null){
   double dist=Math.max(1,Math.hypot(dx,dz)),factor=Math.max(0,1-45/dist);
   flightOrigin=BlockPos.containing(x+factor*dx,144,z+factor*dz);
   if(!w.hasChunkAt(flightOrigin))flightOrigin=new BlockPos(p.getBlockX(),144,p.getBlockZ());
   flightRound=s.round;
   flightStart=Math.atan2(dz/74,dx/45)-.34-s.elapsed*.0083;
  }
  flightLast=s.elapsed;
  InkDragon frame=new InkDragon(flightStart+s.elapsed*.0083,s.elapsed*(2*Math.PI/72),
     x-flightOrigin.getX()-.5,144-flightOrigin.getY(),z-flightOrigin.getZ()-.5);
  boolean first=flightParts.isEmpty();
  if(frame.parts.size()>65||!first&&flightParts.size()!=frame.parts.size()){endFlight();return;}
  for(int i=0;i<frame.parts.size();i++){
   InkPart q=frame.parts.get(i);
   FlightPart part=first?new FlightPart(w,flightOrigin,q.material):flightParts.get(i);
   part.placePart(new com.mojang.math.Transformation(q.corner,q.rotation,q.scale,null));
   if(first){
    if(!w.addFreshEntity(part)){part.discard();endFlight();return;}
    flightParts.add(part);
   }
  }
 }


Set<String> honored=new HashSet<>();int nextMedal;
int completedType(int t){int n=0;for(Quest q:stories)if(q.category==t&&s.book.done.contains(q.id))n++;return n;}
void honor(String n,boolean condition){
 if(!condition||honored.contains(n))return;
 var a=server.getAdvancements().get(key("seuraid:"+n));
 if(a==null)return;
 var list=p.getAdvancements();
 if(list.getOrStartProgress(a).isDone()){honored.add(n);return;}
 boolean root=n.endsWith("/a00");
 if(!root&&(tick<nextMedal||post!=null||study!=null||sheet!=null||p.containerMenu!=p.inventoryMenu))return;
 if(list.award(a,"mark")){honored.add(n);if(!root)nextMedal=tick+80;}
}
void medalTick(){var b=s.book;lab.award();vaults.honors();campaign.medals();gallery.awards();
 honor("enter/a00",true);
 honor("enter/a01",s.wins>0);
 honor("enter/a02",b.books>0);
 honor("enter/a03",b.delivered>0);
 honor("enter/a04",s.caseTier>=1);
 honor("enter/a05",!b.stations.isEmpty());
 honor("enter/a06",s.lv>=9);
 honor("enter/a07",b.done.contains("m02"));
 honor("enter/a08",b.done.contains("m08"));
 honor("enter/a09",s.failures>0&&s.wins>0);
 honor("enter/a10",b.done.contains("m16"));
 honor("enter/a11",b.done.contains("m24"));
 honor("roads/a00",true);
 honor("roads/a01",b.exits[0]>0);
 honor("roads/a02",b.exits[1]>0);
 honor("roads/a03",b.exits[2]>0);
 honor("roads/a04",b.exits[3]>0);
 honor("roads/a05",b.exits[4]>0);
 honor("roads/a06",b.exits[5]>0);
 honor("roads/a07",b.exits[6]>0);
 honor("roads/a08",Arrays.stream(b.runs).allMatch(n->n>0));
 honor("roads/a09",b.places.size()>=5);
 honor("roads/a10",b.places.size()>=20);
 honor("roads/a11",b.places.size()>=35);
 honor("found/a00",true);
 honor("found/a01",found(0,prizes.length)>=8);
 honor("found/a02",found(0,prizes.length)>=30);
 honor("found/a03",found(0,prizes.length)>=80);
 honor("found/a04",found(0,prizes.length)>=160);
 honor("found/a05",b.delivered>=5);
 honor("found/a06",b.delivered>=50);
 honor("found/a07",b.delivered>=120);
 honor("found/a08",b.delivered>=200);
 honor("found/a09",b.looted.size()>=40);
 honor("found/a10",b.looted.size()>=150);
 honor("found/a11",b.looted.size()>=400);
 honor("combat/a00",true);
 honor("combat/a01",s.seals[0]>0);
 honor("combat/a02",s.seals[1]>0);
 honor("combat/a03",s.seals[2]>0);
 honor("combat/a04",s.seals[3]>0);
 honor("combat/a05",s.advanced[0]>0);
 honor("combat/a06",s.advanced[1]>0);
 honor("combat/a07",s.advanced[2]>0);
 honor("combat/a08",s.advanced[3]>0);
 honor("combat/a09",b.guardCount>=10);
 honor("combat/a10",b.guardCount>=80);
 honor("combat/a11",b.guardCount>=240);
 honor("echo/a00",true);
 honor("echo/a01",s.opWins[0]>0);
 honor("echo/a02",s.opWins[1]>0);
 honor("echo/a03",b.dragon>0);
 honor("echo/a04",b.dragon>=3);
 honor("echo/a05",s.gallery[118]);
 honor("echo/a06",s.gallery[119]);
 honor("echo/a07",s.gallery[120]);
 honor("echo/a08",s.gallery[121]);
 honor("echo/a09",s.gallery[122]);
 honor("echo/a10",s.gallery[123]);
 honor("echo/a11",b.samples>0);
 honor("memory/a00",true);
 honor("memory/a01",s.road>=1||s.gallery[115]);
 honor("memory/a02",s.road>=2||s.gallery[115]);
 honor("memory/a03",s.road>=3||s.gallery[115]);
 honor("memory/a04",s.road>=4||s.gallery[115]);
 honor("memory/a05",found(96,116)>=1);
 honor("memory/a06",found(96,116)>=5);
 honor("memory/a07",found(96,116)>=12);
 honor("memory/a08",found(96,116)>=20);
 honor("memory/a09",s.gallery[96]);
 honor("memory/a10",s.gallery[102]);
 honor("memory/a11",s.gallery[113]);
 if(triad)honor("memory/overdue",b.done.contains("triad12"));
 honor("home/a00",true);
 honor("home/a01",homeStage()>=1);
 honor("home/a02",homeStage()>=2);
 honor("home/a03",homeStage()>=3);
 honor("home/a04",homeStage()>=4);
 int displayed=homeExhibits()+gallery.displayed();
 honor("home/a05",displayed>=1);
 honor("home/a06",displayed>=4);
 honor("home/a07",displayed>=8);
 honor("home/a08",displayed>=16);
 honor("home/a09",completedType(2)>=1);
 honor("home/a10",completedType(2)>=10);
 honor("home/a11",completedType(2)>=30);
 honor("hard/a00",true);
 honor("hard/a01",b.quiet>=1);
 honor("hard/a02",b.quiet>=10);
 honor("hard/a03",b.unhurt>=1);
 honor("hard/a04",b.unhurt>=10);
 honor("hard/a05",b.late>=1);
 honor("hard/a06",b.fast>=1);
 honor("hard/a07",b.walks>=20);
 honor("hard/a08",b.perfect>=5);
 honor("hard/a09",s.record>=3);
 honor("hard/a10",s.record>=7);
 honor("hard/a11",s.record>=15);
 honor("ties/a00",true);
 honor("ties/a01",rank(0)>=2);
 honor("ties/a02",rank(1)>=2);
 honor("ties/a03",rank(2)>=2);
 honor("ties/a04",rank(3)>=2);
 honor("ties/a05",rank(4)>=2);
 honor("ties/a06",rank(5)>=2);
 honor("ties/a07",rank(6)>=2);
 honor("ties/a08",rank(7)>=2);
 honor("ties/a09",!b.decisions.isEmpty());
 honor("ties/a10",careerTier()==8);
 honor("ties/a11",s.book.done.contains("joint"));
 honor("tales/a00",true);
 honor("tales/a01",b.events[0]>0);
 honor("tales/a02",b.events[1]>0);
 honor("tales/a03",b.events[2]>0);
 honor("tales/a04",b.events[3]>0);
 honor("tales/a05",b.events[4]>0);
 honor("tales/a06",b.events[5]>0);
 honor("tales/a07",b.events[6]>0);
 honor("tales/a08",b.events[7]>0);
 honor("tales/a09",b.events[8]>0);
 honor("tales/a10",b.events[9]>0);
 honor("tales/a11",b.events[10]>0);
}

 static class Apartment {
  int stage,flowers,sky;
  int[] palette=new int[4],lamps=new int[4],build=new int[4];
  Apartment copy(){
   Apartment n=new Apartment();
   n.stage=stage;n.flowers=flowers;n.sky=sky;
   n.palette=palette.clone();n.lamps=lamps.clone();n.build=build.clone();return n;
  }
 }
 static final int[] APT_TASK={2,8,16,24};
 static final String[] APT_ROOM={"守夜人的客厅","拾光书房","湖岸花房","星潮放映厅"};
 static final String[] APT_ICON={"lantern","bookshelf","flowering_azalea","spyglass"};
 static final String[] APT_STYLE={"南工蓝","梅园春","六朝松"};
 static final String[] APT_WOOD={"spruce","cherry","dark_oak"},APT_DYE={"blue","pink","cyan"};
 static final String[] APT_PLANT={"potted_bamboo","potted_flowering_azalea_bush","potted_cornflower","potted_red_tulip"};
 static final String[] APT_BLOOM={"青竹","杜鹃","矢车菊","郁金香"};
 static final String[] APT_FIT={"留白","茶座","回廊盆景","钟楼模型"};
 static final String[] APT_LAMP={"暖灯","月光","紫霞"};
 static final String[] APT_CEILING={"北斗","仙后座","猎户座"};
 static final int[][] APT_STARS={{-4,-3,-3,-1,-1,-1,0,-3,1,0,2,2,4,3},
                                {-4,-2,-2,2,0,0,2,2,4,-2},{-3,-3,2,-4,-1,-1,0,0,1,1,-2,4,3,3}};
 // NW, NE, SW and SE counters in each room. Four independent plinths sit on its side walls.
 static final String[] APT_DESK={"营造桌","整备柜","小满的补给单","候车厅",
    "拾光索引","研修桌","藏品估价","八音盒",
    "花木台","模型工坊","灯光台","许师傅的回收单",
    "穹顶放映机","回潮放映机","荣誉墙","星图仪"};
 static final String[] APT_BLOCK={"cartography_table","obsidian","smithing_table","lodestone",
    "bookshelf","fletching_table","gold_block","note_block",
    "moss_block","crafting_table","ochre_froglight","emerald_block",
    "amethyst_block","prismarine","chiseled_quartz_block","lapis_block"};
 static final String[] APT_TOOL={"map","ender_chest","bread","minecart",
    "book","writable_book","gold_ingot","music_disc_cat",
    "flower_pot","crafting_table","lantern","emerald",
    "amethyst_shard","heart_of_the_sea","golden_helmet","spyglass"};
 static int aptX(int i){return i<2?40:54;}
 static int aptZ(int i){return i%2==0?215:201;}
 static BlockPos aptPoint(int i,boolean exhibit){
  return new BlockPos(aptX(i/4)+(i%2==0?-1:1)*(exhibit?5:3),34,aptZ(i/4)+(i%4<2?-1:1)*(exhibit?3:5));
 }
 int homeStage(){return s==null||s.apt==null?0:Math.clamp(s.apt.stage,0,4);}
 int aptEligible(){
  int n=0;
  while(n<4&&s.book.done.contains(String.format(Locale.ROOT,"m%02d",APT_TASK[n])))n++;
  return n;
 }
 int aptRoom(){
  if(p==null||s==null||s.active||p.getY()<33||p.getY()>=41)return -1;
  for(int i=0;i<homeStage();i++)if(Math.abs(p.getX()-aptX(i)-.5)<=7.5&&Math.abs(p.getZ()-aptZ(i)-.5)<=7.5)return i;
  return -1;
 }
 boolean inApartment(){return aptRoom()>=0;}
 void apartmentReturn(){
  if(!inApartment())return;
  aptSong=0;p.closeContainer();go(home,180);
 }
 // The only copy of a stored item lives in the same player NBT as the inventory.
 // No currency, gallery bits, block entities or display entities can reconstruct it.
 static String aptKey(int i){return "seuraid:apartment_"+i;}
 CompoundTag aptStock(){return p.getPersistentData().getCompoundOrEmpty(Player.PERSISTED_NBT_TAG);}
 int homeExhibits(){
  if(p==null)return 0;CompoundTag store=aptStock();int n=0;
  for(int i=0;i<16;i++)if(store.contains(aptKey(i)))n++;
  return n;
 }
 ItemStack aptRead(int n){
  var store=aptStock();String k=aptKey(n);if(!store.contains(k))return ItemStack.EMPTY;
  var ops=w.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
  var v=ItemStack.CODEC.parse(ops,store.get(k)).result().orElse(ItemStack.EMPTY);
  return v.getCount()==1&&id(v)>=0&&id(v)<prizes.length?v:ItemStack.EMPTY;
 }
 String aptTransfer(int n,int from){
  if(n<0||n>=4*homeStage()||s.active||aptRoom()!=n/4)return "请回到展柜所在房间。";
  Inventory inv=p.getInventory();var store=aptStock();String key=aptKey(n);
  if(from>=0){
   if(from>=36||store.contains(key))return "请先选择空展位。";
   ItemStack v=inv.getItem(from);int z=id(v);
   if(v.isEmpty()||z<0||z>=prizes.length||z==32||bag(v)||!v.is(raw(prizes[z].base).getItem()))return "仅接收校园物资，一卡通除外。";
   var ops=w.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
   var one=v.copyWithCount(1);
   var encoded=ItemStack.CODEC.encodeStart(ops,one).result();
   if(encoded.isEmpty())return "物品无法保存，已原样保留。";
   var check=ItemStack.CODEC.parse(ops,encoded.get()).result();
   if(check.isEmpty()||check.get().getCount()!=1||!ItemStack.isSameItemSameComponents(one,check.get()))return "物品组件异常，已原样保留。";
   store.put(key,encoded.get());p.getPersistentData().put(Player.PERSISTED_NBT_TAG,store);
   inv.setItem(from,v.getCount()==1?ItemStack.EMPTY:v.copyWithCount(v.getCount()-1));
  }else{
   ItemStack v=aptRead(n);
   if(v.isEmpty())return "展品暂不可读，已保留原始数据。";
   int to=inv.getFreeSlot();
   for(int j=0;j<36;j++){
    var old=inv.getItem(j);if(old.isEmpty()||!ItemStack.isSameItemSameComponents(old,v)||old.getCount()>=old.getMaxStackSize())continue;
    to=j;v=old.copyWithCount(old.getCount()+1);break;
   }
   if(to<0||to>=36)return "背包已满，展品仍在原位。";
   inv.setItem(to,v);store.remove(key);p.getPersistentData().put(Player.PERSISTED_NBT_TAG,store);
  }
  inv.setChanged();p.inventoryMenu.broadcastChanges();aptRefresh();ding("block.amethyst_block.chime");
  return "";
 }

 // The 1.6 map contains plain stone here. This plan is confined to x33..61, y33..40, z194..222.
 static final class AptPlan extends LinkedHashMap<BlockPos,BlockState>{
  final Map<String,BlockState> cache=new HashMap<>();
  BlockState block(String id){
   return cache.computeIfAbsent(id,k->{
    Block b=BuiltInRegistries.BLOCK.getValue(key(k));
    if(b==null||b==Blocks.AIR&&!k.equals("air")||b.defaultBlockState().hasBlockEntity())throw new IllegalStateException("Unsafe apartment palette "+k);
    return b.defaultBlockState();
   });
  }
  void at(int x,int y,int z,String id){put(new BlockPos(x,y,z),block(id));}
  void chair(int x,int z,String wood,Direction face){
   put(new BlockPos(x,34,z),block(wood+"_stairs").setValue(StairBlock.FACING,face));
  }
  void shell(int room,Apartment a){
   int x=aptX(room),z=aptZ(room),style=a.palette[room];
   String wood=APT_WOOD[style],dye=APT_DYE[style],trim="stripped_"+wood+"_log",accent=dye+"_concrete",rug=dye+"_wool";
   String bulb=new String[]{"ochre_froglight","sea_lantern","pearlescent_froglight"}[a.lamps[room]];
   for(int dx=-7;dx<=7;dx++)for(int dz=-7;dz<=7;dz++){
    int u=Math.abs(dx),v=Math.abs(dz),d=Math.max(u,v),t=Math.min(u,v),xx=x+dx,zz=z+dz;
    String floor=d>=6?"dark_oak_planks":d==5?"smooth_quartz":d==4&&t==4?"waxed_cut_copper":wood+"_planks";
    if(u+v<=4)floor=u+v==4?"smooth_sandstone":u+v==3?"yellow_terracotta":rug;
    if(d==0)floor="chiseled_quartz_block";
    at(xx,33,zz,floor);
    for(int y=34;y<=39;y++){
     String id="air";
     if(d==7){
      id=y==34||y==39?"dark_oak_planks":t==6||t==2?"stripped_dark_oak_log":y==35?"spruce_planks":"smooth_sandstone";
      if(t==0)id=y==37?"waxed_cut_copper":"dark_prismarine";
      if(t>=3&&t<=5&&y>=36&&y<=38)id=y==38?"sea_lantern":y==37?"light_blue_concrete":"blue_terracotta";
     }else if(d==6){
      if(t==6||t==2)id=y==35||y==38?"waxed_cut_copper":trim;
      else if(t>=3&&t<=5)id=switch(y){
       case 34->wood+"_planks";case 35->wood+"_slab";case 36,37,38->room==1&&v==6?"bookshelf":dye+"_stained_glass";
       default->trim;};
      else if(y==39)id=accent;
     }else if(y==39&&(d==5||t==3&&d==4))id=d==5&&t==3?bulb:wood+"_planks";
     else if(y==38&&d==5&&t==5)id=bulb;
     else if(y==39&&d==2&&t==2)id=bulb;
     at(xx,y,zz,id);
    }
    String roof=d>=6?"dark_oak_planks":d==4?accent:d==3?"birch_planks":room==3?"blue_terracotta":"smooth_quartz";
    if((u==0||v==0)&&d==4||room!=3&&u+v<=1)roof=bulb;
    at(xx,40,zz,roof);
   }
   if(room==3){
    int[] stars=APT_STARS[a.sky];for(int j=0;j<stars.length;j+=2)at(x+stars[j],40,z+stars[j+1],bulb);
   }
   for(int j=room*4;j<room*4+4;j++){
    BlockPos plinth=aptPoint(j,true),desk=aptPoint(j,false);
    put(plinth,block("chiseled_quartz_block"));put(plinth.above(),block("glass"));put(plinth.above(2),block(wood+"_slab"));
    put(plinth.above(4),block(bulb));put(desk,block(APT_BLOCK[j]));
    for(int side:new int[]{-1,1}){
     int dx=desk.getX()+side;
     at(dx,34,desk.getZ(),wood+"_planks");
     at(dx,35,desk.getZ(),side<0?"lantern":APT_PLANT[room==2?a.flowers:(j+style)%4]);
    }
   }
   for(int k:new int[]{-1,1}){
    at(x+5*k,34,z+5,"smooth_quartz");at(x+5*k,35,z+5,APT_PLANT[a.flowers]);
    at(x+5*k,34,z-5,"smooth_quartz");at(x+5*k,35,z-5,"potted_fern");
   }
   switch(a.build[room]){
    case 1->{
     for(int j=-1;j<=1;j++){
      chair(x-2,z+j,wood,Direction.WEST);chair(x+2,z+j,wood,Direction.EAST);
      at(x,34,z+j,wood+"_slab");
     }
    }
    case 2->{
     for(int j=-1;j<=1;j++)for(int k=-1;k<=1;k++){
      at(x+j,34,z+k,"moss_block");
      if(Math.abs(j)+Math.abs(k)==1)at(x+j,35,z+k,APT_PLANT[a.flowers]);
      if(j*k!=0)at(x+j,35,z+k,"lantern");
     }
     at(x,35,z,trim);at(x,36,z,trim);
     for(int j=-2;j<=2;j++)for(int k=-2;k<=2;k++)if(Math.abs(j)+Math.abs(k)<=2){
      var leaf=block(style==1?"cherry_leaves":"flowering_azalea_leaves").setValue(LeavesBlock.PERSISTENT,true);
      put(new BlockPos(x+j,37,z+k),leaf);if(j*k==0&&Math.abs(j+k)<=1)put(new BlockPos(x+j,38,z+k),leaf);
     }
    }
    case 3->{
     for(int j=-1;j<=1;j++)for(int k=-1;k<=1;k++){
      at(x+j,34,z+k,"polished_deepslate");at(x+j,37,z+k,"dark_prismarine_slab");
      if(j*k!=0){at(x+j,35,z+k,trim);at(x+j,36,z+k,trim);}
     }
     at(x,35,z,"quartz_pillar");at(x,36,z,"gold_block");at(x,37,z,"dark_prismarine");at(x,38,z,bulb);
    }
   }
  }
  AptPlan(Apartment a){
   for(int i=0;i<a.stage;i++)shell(i,a);
   for(int i=0;i<a.stage;i++){
    if(i%2==1)door(aptX(i),208,true);
    if(i>=2)door(47,aptZ(i),false);
   }
  }
  void door(int x,int z,boolean ns){
   for(int t=-1;t<=1;t++){
    int xx=x+(ns?t:0),zz=z+(ns?0:t);
    at(xx,33,zz,"waxed_cut_copper");
    for(int y=34;y<=37;y++)at(xx,y,zz,"air");
    at(xx,38,zz,t==0?"ochre_froglight":"dark_prismarine");
   }
  }
 }

 Apartment aptChecked;
 int aptSong;
 static final int[] APT_SCORE={0,4,7,12,11,7,4,2,0};
 static final int APT_FLAGS=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS;
 boolean aptConstruct(Apartment next){
  if(s.active||next.stage<homeStage()||next.stage>4||next.stage>homeStage()&&next.stage>aptEligible())return false;
  if(aptChecked==next)return true;
  // Check the entire future footprint before the first write. Never replace storage.
  var before=new LinkedHashMap<BlockPos,BlockState>();
  try{
   AptPlan after=new AptPlan(next),old=next==s.apt?after:new AptPlan(s.apt);
   for(var entry:after.entrySet()){
    BlockPos at=entry.getKey();BlockState want=entry.getValue(),actual=w.getBlockState(at);
    if(actual==want)continue;
    if(actual.hasBlockEntity()||!actual.is(Blocks.STONE)&&(old.get(at)==null||actual.getBlock()!=old.get(at).getBlock())){
     say("施工暂停，原有方块已保留  "+at.toShortString(),RED);return false;
    }
    if(actual.getBlock()==want.getBlock()&&!want.is(Blocks.AIR))continue;
    before.put(at,actual);
   }
   for(BlockPos at:before.keySet()){
    BlockState want=after.get(at);
    if(!w.setBlock(at,want,APT_FLAGS)&&w.getBlockState(at).getBlock()!=want.getBlock())throw new IllegalStateException(at.toString());
   }
  }catch(RuntimeException issue){
   for(var e:before.entrySet())if(w.getBlockState(e.getKey())!=e.getValue())w.setBlock(e.getKey(),e.getValue(),APT_FLAGS);
   System.err.println("SEU apartment "+issue);say("施工未完成，保留原有房间。",RED);return false;
  }
  boolean changed=next!=s.apt;aptChecked=s.apt=next;if(changed)save();
  return true;
 }
 void aptVisit(int j){
  if(s.active||j<0||j>=4)return;
  Apartment n=s.apt;boolean fresh=j==homeStage();
  if(fresh){
   if(aptEligible()<=j)return;
   n=n.copy();n.stage++;n.palette[j]=new int[]{0,2,1,0}[j];n.lamps[j]=new int[]{0,0,1,2}[j];
   n.build[j]=new int[]{1,0,2,0}[j];
  }
  if(j>=n.stage||!aptConstruct(n))return;
  p.closeContainer();aptSong=0;go(new Pin(aptX(j),34,aptZ(j)+3,APT_ROOM[j],""),180);
  aptRefresh();ding(fresh?"block.beacon.activate":"block.note_block.chime");
  if(fresh)title(APT_ROOM[j],"新增四个实物展位  ·  右键玻璃柜陈列");
 }
 static String aptDisplay(BlockPos at,double up,String tag,String data,boolean item){
  return "summon minecraft:"+(item?"item_display ":"text_display ")+(at.getX()+.5)+" "+(at.getY()+up)+" "+(at.getZ()+.5)+
    " {Tags:[\""+tag+"\"],billboard:\"center\",view_range:"+(item?"0.32f":"0.13f")+",shadow_radius:0f,"+data+"}";
 }
 static void aptLabel(Map<String,String> out,BlockPos at,double h,String key,String name,String color){
  String tag="jl.apt."+key+"."+Integer.toHexString((name+color).hashCode());
  out.put(tag,aptDisplay(at,h,tag,"line_width:192,background:-1172885458,shadow:true,text:{text:"+gson.toJson(" "+name+" ")+",color:\""+color+"\"}",false));
 }
 void aptRefresh(){
  if(!inApartment())return;
  Map<String,String> out=new LinkedHashMap<>();
  for(int i=0;i<homeStage()*4;i++){
   BlockPos desk=aptPoint(i,false),plinth=aptPoint(i,true);
   aptLabel(out,desk,1.42,"desk."+i,APT_DESK[i],"gold");
   ItemStack stack=aptRead(i);int z=id(stack);
   aptLabel(out,plinth,2.65,"case."+i,z<0?"展位 "+(i+1):prizes[z].name,z<0?"gray":"aqua");
   vaults.display(i,z);gallery.display(out,i);
   if(z>=0){
    String tag="jl.apt.item."+i+"."+z;
    String model=Collections31.model(z);
    out.put(tag,Vaults.miniature(z)?Vaults.model(plinth,tag,z):aptDisplay(plinth,1.5,tag,"item:{id:\"minecraft:prismarine_shard\",count:1,components:{\"minecraft:item_model\":\""+model+"\"}}",true));
   }
   if(i%4==0)aptLabel(out,new BlockPos(aptX(i/4),34,aptZ(i/4)-5),4.1,"room."+i,APT_ROOM[i/4],"yellow");
  }
  List<Entity> stale=new ArrayList<>();
  for(Entity e:w.getAllEntities())if(e instanceof net.minecraft.world.entity.Display){
   for(String t:e.entityTags())if(t.startsWith("jl.apt.")){if(out.remove(t)==null)stale.add(e);break;}
  }
  stale.forEach(Entity::discard);out.values().forEach(this::cmd);
 }
 void apartmentTick(){
  if(!inApartment()){aptSong=0;return;}
  if(tick%100==0)aptRefresh();
  if(aptSong>0){
   int pitch=APT_SCORE[APT_SCORE.length-aptSong--];
   cmd("playsound minecraft:block.note_block.chime master @s ~ ~ ~ 0.5 "+Math.pow(2.0,pitch/12.0));
  }
 }
 boolean apartmentUse(BlockPos b){
  if(s==null||s.active||p==null)return false;
  if((b.getX()==0||b.getX()==1)&&b.getZ()==216&&b.getY()>=34&&b.getY()<=37&&w.getBlockState(b).is(Blocks.BOOKSHELF)){
   apartmentMenu();return true;
  }
  if(!inApartment())return false;
  for(int i=0;i<homeStage()*4;i++){
   BlockPos t=aptPoint(i,true);
   if(t.equals(b)||t.above().equals(b)||t.above(2).equals(b)){aptOpen(i);return true;}
   if(aptPoint(i,false).equals(b)){aptDesk(i);return true;}
  }
  return false;
 }
 void aptRefit(int which,int value){
  int j=aptRoom();if(j<0)return;
  Apartment n=s.apt.copy();
  switch(which){
   case 0->n.palette[j]=value;
   case 1->n.lamps[j]=(n.lamps[j]+1)%3;
   case 2->{if(homeStage()<3)return;n.build[j]=(n.build[j]+1)%4;}
   case 3->n.flowers=(n.flowers+1)%4;
   case 4->n.sky=(n.sky+1)%3;
   default->{return;}
  }
  if(aptConstruct(n)){
   if(which==2)go(new Pin(aptX(j),34,aptZ(j)+3,APT_ROOM[j],""),180);
   ding("block.wood.place");
  }
 }
 String aptValue(){
  int coins=0;Set<Integer> unique=new HashSet<>();
  for(int i=0;i<homeStage()*4;i++){ItemStack item=aptRead(i);int z=id(item);if(z>=0){unique.add(z);coins+=CampusLab.price(item);}}
  return unique.size()+" 种  ·  估价 "+coins+" 币";
 }
 void aptDesk(int i){
  if(i<0||i>=homeStage()*4||aptRoom()!=i/4)return;
  switch(i){
   case 0->apartmentMenu();
   case 1->queue=1;
   case 2->queue=3;
   case 3->apartmentReturn();
   case 4->queue=10;
   case 5->queue=8;
   case 6->{p.closeContainer();say("实物藏品  "+homeExhibits()+" 件  ·  "+aptValue(),GOLD);}
   case 7->{p.closeContainer();aptSong=APT_SCORE.length;ding("block.note_block.harp");}
   case 8->{p.closeContainer();aptRefit(3,0);flash("花木  "+APT_BLOOM[s.apt.flowers],GREEN);}
   case 9->{p.closeContainer();aptRefit(2,0);flash(APT_FIT[s.apt.build[i/4]],GOLD);}
   case 10->{p.closeContainer();aptRefit(1,0);flash(APT_LAMP[s.apt.lamps[i/4]],GOLD);}
   case 11->queue=2;
   case 12,13->{
    int op=i-12;p.closeContainer();
    if(s.opWins[op]<=0){say("成功完成「"+acts[op]+"」并撤离后解锁放映。",BLUE);return;}
    ding(op==0?"block.amethyst_block.chime":"block.conduit.ambient.short");
    BellCinema.play(op,2,acts[op],"个人放映  ·  成功撤离 "+s.opWins[op]+" 次");
   }
   case 14->{
    p.closeContainer();say("最高收益 "+s.best+" 币   最长连胜 "+s.record+"   撤离 "+s.wins+" 次",GOLD);
    for(int j=0;j<4;j++)say(map.boss[j].name+"   带出 "+s.seals[j]+"   进阶 "+s.advanced[j],s.seals[j]>0?BLUE:GRAY);
   }
   case 15->{p.closeContainer();aptRefit(4,0);flash("抬头看  ·  "+APT_CEILING[s.apt.sky],GOLD);}
  }
 }

 void apartmentMenu(){aptOpen(-1);}
 void aptOpen(int selected){
  if(p==null||s==null||fatal||s.active)return;
  if(s.apt==null)s.apt=new Apartment();
  int room=aptRoom();
  String heading="留守者公寓  ·  "+(room<0?"营造册":APT_ROOM[room]);
  p.openMenu(new SimpleMenuProvider((id,inv,who)->new ApartmentChest(id,inv,new SimpleContainer(54),room,selected),Component.literal(heading)));
 }
 final class ApartmentChest extends ChestMenu {
  final SimpleContainer pane;final int room;int pick;
  ApartmentChest(int id,Inventory inv,SimpleContainer cells,int room,int selected){
   super(MenuType.GENERIC_9x6,id,inv,cells,6);
   this.room=room;pane=cells;pick=selected;
   if(room>=0&&selected<0)pick=emptyCase();paint();
  }
  int emptyCase(){
   if(room>=0)for(int j=room*4;j<room*4+4;j++)if(!aptStock().contains(aptKey(j)))return j;
   return -1;
  }
  void paint(){
   pane.clearContent();
   int stage=homeStage(),unlocked=aptEligible();Apartment a=s.apt;
   for(int i=0;i<54;i++)if(i%9==0||i%9==8||i<9||i>=45)pane.setItem(i,icon("blue_stained_glass_pane"," ",BLUE));
   pane.setItem(4,icon("golden_axe","留守者公寓    "+stage+"/4",GOLD,"主线完成后点选房间扩建","每间四个展位，施工与换装免费"));
   for(int i=0;i<4;i++){
    boolean built=i<stage,can=i==stage&&i<unlocked;
    String verb=i==room?"所在  ":built?"前往  ":can?(stage==0?"入住  ":"扩建  "):"待建  ";
    String hint=built?APT_STYLE[a.palette[i]]+"  ·  "+APT_LAMP[a.lamps[i]]:can?"点击施工并进入":i>stage?"先建成前一间房":"完成主线第 "+APT_TASK[i]+" 项";
    pane.setItem(10+i*2,icon(built?APT_ICON[i]:can?"golden_pickaxe":"gray_stained_glass",verb+APT_ROOM[i],can?GOLD:built?GREEN:GRAY,hint,
      APT_DESK[i*4]+"  ·  "+APT_DESK[i*4+1],APT_DESK[i*4+2]+"  ·  "+APT_DESK[i*4+3]));
   }
   if(room<0){
    for(int j=0;j<4;j++)pane.setItem(19+j*2,icon(j<unlocked?"lime_dye":"paper","主线  "+APT_TASK[j],j<unlocked?GREEN:WHITE,
      new String[]{"首间客厅与个人展柜","书房、研修与估价","可改建所有房间的中心陈设","可重映两场已完成的行动"}[j]));
    pane.setItem(30,icon("glass","实物陈列    "+homeExhibits()+"/"+(stage*4),BLUE,"进屋后右键玻璃柜，点击下方物品放入一件","点击已陈列的物品取回"));
    pane.setItem(32,icon("oak_sign","拾光档案室",GOLD,"也可右键候车厅南墙正中的书架"));
   }else{
    for(int j=0;j<3;j++)pane.setItem(19+j*2,icon(APT_DYE[j]+"_wool",(j==a.palette[room]?"◆  ":"◇  ")+APT_STYLE[j],j==a.palette[room]?GOLD:BLUE,"更换本室木饰、织毯与彩窗"));
    pane.setItem(25,icon("lantern",APT_LAMP[a.lamps[room]],GOLD,"点击切换本室灯光"));
    for(int j=0;j<4;j++){
     int i=room*4+j;
     String note=switch(i){
      case 6->aptValue();
      case 8->"花木  ·  "+APT_BLOOM[a.flowers];
      case 9->"中心陈设  ·  "+APT_FIT[a.build[room]];
      case 10->APT_LAMP[a.lamps[room]];
      case 12,13->s.opWins[i-12]>0?"重映  ·  "+acts[i-12]:"需要行动成功撤离  ·  "+acts[i-12];
      case 15->"穹顶  ·  "+APT_CEILING[a.sky];
      default->new String[]{"西北","东北","西南","东南"}[j]+"角";
     };
     pane.setItem(28+j*2,icon(APT_TOOL[i],APT_DESK[i],BLUE,note));
     var v=aptRead(i);boolean occupied=aptStock().contains(aptKey(i));
     if(!v.isEmpty())pane.setItem(37+j*2,v);
     else if(occupied)pane.setItem(37+j*2,icon("barrier","暂不可读，展品已保留",RED));
     else pane.setItem(37+j*2,icon(i==pick?"yellow_stained_glass":"glass",(i==pick?"选中  ":"空位  ")+(i+1),i==pick?GOLD:GRAY,"点选空位，再点下方物品存入一件"));
    }
    pane.setItem(36,icon("item_frame","实物陈列",GOLD,"选空位后点下方物品放入一件","点展品取回，满包时保留原位","不收一卡通，不会被批量回收"));
    pane.setItem(51,icon(stage>=3?"scaffolding":"iron_bars","陈设  ·  "+APT_FIT[a.build[room]],stage>=3?GOLD:GRAY,
      stage>=3?"下一项  ·  "+APT_FIT[(a.build[room]+1)%4]:"花房建成后可改建各室"));
    pane.setItem(47,icon("minecart","返回候车厅",BLUE));
   }
   pane.setItem(45,icon("oak_sign","行动面板",BLUE));
   pane.setItem(49,icon("glass","实物藏品  "+homeExhibits()+"/"+(stage*4),GOLD,"展柜保存原物，出击不携带","装饰和扩建保留全部展品"));
   pane.setItem(53,icon("barrier","关闭",RED));
  }
  @Override public void clicked(int slot,int btn,ContainerInput type,Player who){
   if(who==p&&!fatal&&p.containerMenu==this&&!s.active&&room==aptRoom()&&slot>=0&&slot<90&&btn>=0&&btn<=1&&
       (type==ContainerInput.PICKUP||type==ContainerInput.QUICK_MOVE)&&tick-lastClick>=3&&queue<0&&getCarried().isEmpty()){
    lastClick=tick;apartmentAction(slot);
   }
   if(p!=null&&p.containerMenu==this)broadcastFullState();
  }
  @Override public ItemStack quickMoveStack(Player u,int z){return ItemStack.EMPTY;}
 }
 boolean apartmentAction(int button){
  if(s==null||p==null||s.active||fatal)return false;
  if(button==7200){apartmentMenu();return true;}
  if(!(p.containerMenu instanceof ApartmentChest m))return false;
  if(m.room!=aptRoom()){p.closeContainer();return true;}
  if(button==53){queue=99;return true;}
  if(button==45){queue=0;return true;}
  if(button==47){apartmentReturn();return true;}
  if(button>=10&&button<=16&&button%2==0){
   int j=(button-10)/2;
   if(j<homeStage()||j==homeStage()&&j<aptEligible())aptVisit(j);
   return true;
  }
  if(m.room<0)return true;
  if(button>=19&&button<=23&&button%2==1)aptRefit(0,(button-19)/2);
  else if(button==25)aptRefit(1,0);
  else if(button==51)aptRefit(2,0);
  else if(button>=28&&button<=34&&button%2==0){
   int i=m.room*4+(button-28)/2;if(i!=0)aptDesk(i);return true;
  }else if(button>=37&&button<=43&&button%2==1||button>=54&&button<90){
   boolean deposit=button>=54;
   int target=deposit?m.pick:m.room*4+(button-37)/2;
   if(!deposit&&!aptStock().contains(aptKey(target)))m.pick=target;
   else{
    String error=target<0?"本室展柜已满，请先取回一件。":aptTransfer(target,deposit?(button>=81?button-81:button-45):-1);
    if(!error.isEmpty()){
     m.pane.setItem(49,icon("barrier",error,RED));say(error,RED);ding("block.note_block.bass");return true;
    }
    m.pick=deposit?m.emptyCase():target;
   }
  }else return true;
  if(p.containerMenu==m)m.paint();
  return true;
 }

}
