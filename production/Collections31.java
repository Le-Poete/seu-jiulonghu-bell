package seu;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.effect.*;
import seu.v2.*;
import seu.v2.ItemCatalog.*;
import static seu.Bell.*;

/** Bridge between the campus inventory, the collection ledger and apartment displays. */
final class Collections31 {
    static final int FIRST=318, LAST_RELIC=442, PAGE=66;
    static final String[] GROUPS={"food","study","dorm","tech","club","sport","parcel","archive"};
    static final String[] LABELS={"校园烟火","社团星光","工科造物","百年文脉","铃响异常","匠心微缩"};
    static final ItemCatalog catalog;
    static final Map<String,Integer> ids=new LinkedHashMap<>();
    static final Map<Integer,ItemDef> byId=new HashMap<>();
    static Reader resource(String name) {
        return new InputStreamReader(Objects.requireNonNull(
            Bell.class.getResourceAsStream("/"+name+".json"),name),StandardCharsets.UTF_8);
    }
    static {
        try (var r=resource("catalog")) {
            catalog=ItemCatalog.load(r);
        } catch (IOException e) { throw new UncheckedIOException(e); }
        // The first 318 IDs are part of the original world. Append only, even if the catalog is reordered.
        String[] keys=data("gallery_ids",String[].class);
        for (int i=0;i<keys.length;i++) {
            catalog.require(keys[i]);
            if(ids.put(keys[i],FIRST+i)!=null)throw new IllegalStateException(keys[i]);
        }
        for(var d:catalog.items) {
            if(!ids.containsKey(d.key()))ids.put(d.key(),Objects.requireNonNull(d.legacyId(),d.key()));
            int id=ids.get(d.key());
            if(byId.put(id,d)!=null)throw new IllegalStateException("Duplicate inventory ID "+id);
        }
    }
    static int itemId(String key){return ids.get(key);}
    static boolean relic(int id){return id>=FIRST && id<=LAST_RELIC;}
    static boolean canProtect(int id){return id<FIRST || byId.get(id).canSafeProtect();}
    static boolean medical(int id){return id>=124&&id<=139||id>=FIRST&&byId.get(id).key().startsWith("med_");}
    static int stat(ItemDef d,String name){return d.extra()!=null&&d.extra().get(name) instanceof Number n?n.intValue():0;}
    static Prize[] expand(Prize[] original){
        if(original.length!=FIRST)throw new IllegalStateException("Legacy catalog changed");
        Prize[] all=Arrays.copyOf(original,FIRST+(int)ids.values().stream().filter(i->i>=FIRST).count());
        for(int i=FIRST;i<all.length;i++){
            var d=byId.get(i);
            if(d.isCollectible()!=relic(i))throw new IllegalStateException("Unexpected collection ID "+i);
            String group=d.isCollectible()?LABELS[catalog.series.get(d.series()).order()-1]:
                d.isConsumable()?(medical(i)?"医疗用品":"食品饮料"):d.isKeycard()?"校园通行":"工贸零件";
            all[i]=new Prize(i,d.name(),d.story(),d.tier(),d.price(),"prismarine_shard",d.color(),d.tierName(),
                d.width(),d.height(),group,stat(d,medical(i)?"heal":"food"));
        }
        return all;
    }
    static String model(int i){
        if(i>=FIRST){
            var d=byId.get(i);
            if(d.legacyId()==null||d.maxUses()>0)return "seuraid:gallery/"+d.key();
            i=d.legacyId();
        }
        return String.format(Locale.ROOT,"seuraid:p%03d",i);
    }
    static int resale(int id,int remaining){
        var d=byId.get(id);
        int max=d==null?0:d.maxUses();
        return max<1||remaining<1 ? prizes[id].price() : prizes[id].price()*Math.min(max,remaining)/max;
    }
    static int uses(int id,Mark m) {
        if(m!=null&&m.uses()>0)return m.uses();
        var d=byId.get(id);
        return d==null?0:d.maxUses();
    }
    static int matches(State s, Map<String,Integer> now,int group) {
        int n=0;
        for(var entry:byId.entrySet()){
            int i=entry.getKey();
            if(i>=FIRST && catalog.matchesQuestGroup(entry.getValue().key(),GROUPS[group]))n+=gained(s,now,i);
        }
        return n;
    }

    static final class Progress {
        boolean enabled=true;
        MuseumVault.State vault;
        ContactEconomy.State friends;
        ContainerCore.RaidState raid;
        int locker=-1, lightUntil, sprintUntil;
    }
    final Bell b;
    final MuseumVault museum=new MuseumVault(catalog);
    final ContactEconomy economy;
    final GalleryMenu menu;
    final Expedition31 field;
    private Progress loaded;
    Collections31(Bell bell){
        b=bell;
        try(var r=resource("contacts_economy")){
            economy=new ContactEconomy(catalog,r);
        }catch(IOException e){throw new UncheckedIOException(e);}
        field=new Expedition31(this);
        menu=new GalleryMenu(this);
    }
    void attach(){
        loaded=b.s.gallery31;
        Arrays.fill(miniatureTags,null);
        museum.restore(loaded.vault);
        economy.restore(loaded.friends);
        field.attach();
    }
    void save(){
        if(loaded==null||b.s.gallery31!=loaded)return;
        loaded.vault=museum.snapshot();
        loaded.friends=economy.snapshot();
        loaded.raid=field.active()?field.core.snapshot():null;
    }
    void entry(SimpleContainer inv){
        if(!b.s.active){
            inv.setItem(14,icon("chiseled_bookshelf","九龙湖典藏馆   "+museum.museumCount()+" / 126",GOLD,
                "收存藏品   ·   八方赠礼   ·   公寓陈列","已集齐 "+museum.completedSets().size()+" 套"));
            inv.setItem(23,icon(loaded.enabled?"echo_shard":"clay_ball",loaded.enabled?"典藏寻访  ◆":"经典搜刮",
                loaded.enabled?BLUE:GRAY,"点击切换下局玩法","典藏寻访开放逐件鉴定与十间刷卡密室"));
        }else if(field.active()){
            var nearest=field.nearest();
            inv.setItem(23,icon("spyglass","典藏寻访",GOLD,nearest==null?"本局已搜完":nearest.coord(),
                "追踪最近的典藏容器","带回藏品后，在典藏馆选择入藏"));
            inv.setItem(15,icon("map","密室指引",BLUE,"查看十间密室与随身房卡"));
        }
    }
    boolean press(int slot){
        if(!b.s.active && slot==14){b.queue=PAGE;return true;}
        if(slot==23){
            if(!b.s.active){loaded.enabled=!loaded.enabled;b.save();b.queue=0;}
            else if(field.active())b.track(Expedition31.TRACK);
            return true;
        }
        if(slot==15&&field.active()){field.rooms();return true;}
        return false;
    }
    void discover(int id){
        var d=byId.get(id);
        if(d!=null && museum.recordDiscovery(d.key(),b.s.round) && d.isCollectible())
            b.say("首次发现  ·  "+d.name()+"    "+museum.museumCount()+"/126",GOLD);
    }
    void deposit(String key,Mark m){
        int round=m==null?b.s.round:m.round();
        var mark=m==null?Provenance.create("候车厅",round,b.s.mode,0,0):
            new Provenance(m.serial(),m.source(),round,m.mode(),m.seconds(),m.tokens(),"");
        museum.deposit(key,mark,round);
    }
    void depositBag(){
        if(b.s.active)return;
        int[] n={0};
        b.each(v->{
            int id=id(v);
            if(!relic(id)&&id!=CampusLab.MEDAL)return;
            while(!v.isEmpty()){
                deposit(byId.get(id).key(),b.readMark(v));v.shrink(1);n[0]++;
            }
        });
        b.s.cargo.removeIf(a->{
            if(!relic(a.id()))return false;
            deposit(byId.get(a.id()).key(),a.mark());n[0]++;return true;
        });
        finish(n[0]==0?"没有待入藏的藏品，保护格中的物品需先取出。":"已入藏 "+n[0]+" 件",n[0]>0);
    }
    void donateMenu(){
        if(b.s.active)return;
        var inv=new SimpleContainer(54);
        for(int i=0;i<36;i++){
            var v=b.p.getInventory().getItem(i);
            int k=id(v);
            if(v.isEmpty()||k<0||k>=FIRST||k==CampusLab.MEDAL)continue;
            var m=catalog.migrateLegacy(k,null);
            if(!"KEEP_UPGRADE".equals(m.action()))continue;
            var d=catalog.require(m.targetKey());
            if(d.isCollectible())inv.setItem(i+9,named(v.copyWithCount(1),prizes[k].name(),GOLD,
                "捐赠一件  →  "+d.name(),"保留来源，入藏后不可换回"));
        }
        inv.setItem(4,icon("book","旧物捐赠",BLUE,"只显示随身可捐赠的旧物","点击预览，确认后收存一件"));
        b.board("旧物捐赠",inv,(slot,btn)->{
            if(slot==45){menu.open();return;}
            if(slot<9||slot>44||inv.getItem(slot).isEmpty())return;
            int pos=slot-9,k=id(inv.getItem(slot));
            String key=catalog.migrateLegacy(k,null).targetKey();
            var c=new SimpleContainer(54);
            c.setItem(20,prize(k,1));c.setItem(24,prize(itemId(key),1));
            c.setItem(22,icon("lime_dye","确认捐赠一件",GREEN,"不可换回原件"));
            b.board("将旧物收入典藏馆",c,(j,z)->{
                if(j==45){donateMenu();return;}
                var stack=b.p.getInventory().getItem(pos);
                if(j==22&&!b.s.active&&!stack.isEmpty()&&id(stack)==k){
                    deposit(key,b.readMark(stack));stack.shrink(1);
                    finish("已入藏  "+catalog.require(key).name(),true);donateMenu();
                }
            });
        });
    }
    void gift(int contactId,String key){
        if(b.s.active)return;
        var r=economy.commitGiftFromVault(contactId,key,museum,false);
        finish(r.message(),r.success());
        if(r.unlockedStoryNow()!=null)b.say("收到回信《"+r.unlockedStoryNow().title()+"》",GOLD);
    }
    void buy(int contactId,String key){
        if(b.s.active)return;
        var inv=b.p.getInventory();
        int slot=inv.getFreeSlot();
        if(slot<0){b.say("先在物品栏留一个空位。",GOLD);return;}
        GridInventory parcel=new GridInventory(catalog,3,3);
        var deal=economy.exchangeIntoGrid(contactId,key,b.s.cash,parcel,b.s.round);
        if(deal.success()){
            int id=itemId(key);
            Mark m=new Mark(UUID.randomUUID().toString(),economy.contact(contactId).resident(),b.s.round,
                0,deal.mintedUses(),b.s.mode,0);
            inv.setItem(slot,b.recordItem(id,m));
            b.s.cash=deal.remainingCash();
            discover(id);
        }
        finish(deal.message(),deal.success());
    }
    void finish(String line,boolean success){
        if(success){
            b.p.getInventory().setChanged();
            b.ding("block.amethyst_block.chime");
            b.server.getPlayerList().saveAll();
            b.save();
        }
        b.say(line,success?GREEN:GOLD);
    }
    String use(int id){
        var d=byId.get(id);var p=b.p;var s=b.s;
        if(!d.isConsumable())return "这件物品不能食用";
        boolean med=medical(id);
        if(med && s.book.medical>0)return "包扎间隔  "+(s.book.medical+19)/20+" 秒";
        if(p.getHealth()>=p.getMaxHealth() && (med||p.getFoodData().getFoodLevel()>=20)
           &&stat(d,"speedSec")==0&&stat(d,"ignoreOverweightSec")==0&&!d.hasFlag("clearDarkness"))return "状态良好，留到稍后";
        if(med)s.book.medical=20*stat(d,"medCooldown");
        else{
            p.getFoodData().setFoodLevel(Math.min(20,p.getFoodData().getFoodLevel()+stat(d,"food")));
            if(s.slots[2]==7){p.heal(s.lv>=18?3:2);s.cd=Math.max(0,s.cd-80);}
        }
        p.heal(stat(d,"heal"));
        if(d.hasFlag("clearDarkness"))p.removeEffect(MobEffects.DARKNESS);
        if(d.hasFlag("clearSlow")||stat(d,"ignoreOverweightSec")>0)p.removeEffect(MobEffects.SLOWNESS);
        if(stat(d,"resistDarkSec")>0)loaded.lightUntil=s.elapsed+20*stat(d,"resistDarkSec");
        if(stat(d,"ignoreOverweightSec")>0)loaded.sprintUntil=s.elapsed+20*stat(d,"ignoreOverweightSec");
        if(stat(d,"speedSec")>0)p.addEffect(new MobEffectInstance(MobEffects.SPEED,stat(d,"speedSec")*20,0,false,false));
        b.ding(med?"item.armor.equip_leather":"entity.generic.eat");
        return "✓ "+d.name();
    }
    void label(int index,String note){
        if(b.s.active)return;
        var d=catalog.collectibles().get(index-1);
        var item=museum.allRelics().stream().filter(a->a.itemKey.equals(d.key()))
            .min(Comparator.comparing(a->!museum.isMounted(a.relicUid))).orElse(null);
        if(item==null){b.say("请先入藏  "+d.name(),GRAY);return;}
        museum.setPlaqueNote(item.relicUid,note);
        b.aptRefresh();b.save();b.say(d.name()+"  ·  "+item.provenance.plaqueNote(),GOLD);
    }
    final String[] miniatureTags=new String[16];
    final int[] modelId=new int[16], frames=new int[16];
    void animate(){
        if(b.tick%5!=0)return;
        for(int i=0;i<b.homeStage()*4;i++){
            if(miniatureTags[i]==null)continue;
            var at=aptPoint(i,true);
            int target=b.p.distanceToSqr(at.getX()+.5,at.getY()+1,at.getZ()+.5)<12.25?3:0;
            if(frames[i]==target)continue;
            frames[i]+=Integer.signum(target-frames[i]);
            b.cmd("data merge entity @e[type=minecraft:block_display,tag="+miniatureTags[i]+",limit=1] {block_state:"+
                Vaults.miniState(modelId[i],frames[i])+"}");
        }
    }
    void display(Map<String,String> out,int desk){
        String previous=miniatureTags[desk];
        miniatureTags[desk]=null;
        for(int n=0;n<3;n++){
            boolean big=n==0;
            String uid=big?museum.pedestalAt(desk):museum.corkboardAt(desk*2+n-1);
            if(uid==null)continue;
            var a=museum.getRelic(uid);if(a==null)continue;
            BlockPos at=aptPoint(desk,big);
            if(!big)at=at.offset(n==1?-1:1,0,0);
            int id=itemId(a.itemKey);
            String tag="jl.apt.relic."+desk+"."+n+"."+uid;
            String data="item:{id:\"minecraft:prismarine_shard\",count:1,components:{\"minecraft:item_model\":\""+model(id)+"\"}}";
            var legacy=catalog.require(a.itemKey).legacyId();
            if(big&&legacy!=null&&Vaults.miniature(legacy)){
                miniatureTags[desk]=tag;
                modelId[desk]=legacy;
                if(!tag.equals(previous))frames[desk]=0;
                out.put(tag,Vaults.model(at.above(2),tag,legacy));
            }else out.put(tag,aptDisplay(at,big?3.5:2.52,tag,data,true));
            String note=a.provenance==null?"":a.provenance.plaqueNote();
            if(!note.isBlank())aptLabel(out,at,big?3.94:3.03,"note."+desk+"."+n,note,"yellow");
        }
    }
    int displayed(){
        int count=0;
        for(int i=0;i<b.homeStage()*4;i++){
            if(museum.pedestalAt(i)!=null)count++;
            if(museum.corkboardAt(2*i)!=null)count++;
            if(museum.corkboardAt(2*i+1)!=null)count++;
        }
        return count;
    }
    boolean collected(int oldId){
        if(b.s.gallery[oldId])return true;
        for(var d:catalog.items)
            if(d.isCollectible() && Objects.equals(d.legacyId(),oldId) && museum.isDiscovered(d.key()))return true;
        return false;
    }
    void awards(){
        if(b.s.gallery[CampusLab.MEDAL])discover(CampusLab.MEDAL);
        for(var set:museum.completedSets())b.honor("found/gallery_"+set.id(),true);
        b.honor("found/curator",museum.museumCount()==126);
    }
}
