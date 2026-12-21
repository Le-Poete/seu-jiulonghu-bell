package seu;

import static seu.Bell.*;
import static seu.StudioScene.*;
import com.google.gson.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.*;
import seu.StudioLedger.Entry;

/** Authoring sessions never reuse Bell.State or operate on real drops. */
final class Studio {
    private static final String RESTORE="seuraid:editor_return";
    private static final class Trial {
        final Entry entry;
        boolean visit,search,taken,carrying;
        int kills;
        Trial(Entry e){entry=e;}
    }
    private static final class Session {
        final StudioScene scene=new StudioScene();
        Trial trial;
        String focus="";
        int nextUse,requests,window;
    }
    private final Bell b;
    private final Map<UUID,Session> sessions=new HashMap<>();
    private final Set<String> authors=new HashSet<>();
    private StudioLedger ledger;
    private MinecraftServer host;
    private Path path;
    private int nextRefresh;
    private boolean broken;
    Studio(Bell b){this.b=b;}
    static void chat(ServerPlayer p,String message,int color){p.sendSystemMessage(text(message,color));}
    static void bar(ServerPlayer p,String message){p.sendOverlayMessage(text(message,GOLD));}
    void commands(RegisterCommandsEvent e){
        var dev=Commands.literal("dev").executes(c->{open(c.getSource().getPlayerOrException());return 1;});
        for(String key:List.of("leave","campus","check","use","open","cancel","drop")){
            dev.then(Commands.literal(key).executes(c->{
                var p=c.getSource().getPlayerOrException();
                if(!editing(p)){chat(p,"请先用 /jl dev 进入创作工坊",GOLD);return 0;}
                var o=new JsonObject();o.addProperty("action",key);receive(p,gson.toJson(o));return 1;
            }));
        }
        e.getDispatcher().register(Commands.literal("jl").then(dev));
    }
    void start(ServerStartedEvent ev){
        host=ev.getServer();nextRefresh=0;broken=false;
        Path root=host.getWorldPath(LevelResource.ROOT);
        if(!Files.isRegularFile(root.resolve("seu-bell.world"))||Bell.fold.folded()!=Files.isRegularFile(root.resolve("bell-fold.world")))return;
        path=root.resolve("bell-studio");
        try{
            ledger=new StudioLedger(path);refresh();
            StudioBadges.install(host,live());
        }catch(Exception ex){
            if(ledger==null)broken=true;
            System.err.println("Studio startup: "+ex);
        }
    }
    List<Entry> live(){return ledger==null?List.of():ledger.view().live();}
    void stop(ServerStoppingEvent ev){
        if(host!=ev.getServer())return;
        for(var p:host.getPlayerList().getPlayers())leave(p,false);
        sessions.clear();authors.clear();host=null;ledger=null;path=null;
    }
    private void refresh(){
        if(path==null||host.getTickCount()<nextRefresh)return;
        nextRefresh=host.getTickCount()+100;
        authors.clear();Path file=path.resolve("editors.txt");
        try{
            if(Files.isRegularFile(file)&&Files.size(file)<32768)
                for(String id:Files.readAllLines(file))authors.add(id.strip().toLowerCase(Locale.ROOT));
        }catch(IOException ignored){authors.clear();}
    }
    private boolean owner(ServerPlayer p){return host!=null&&host.isSingleplayer()&&host.isSingleplayerOwner(p.nameAndId());}
    private boolean publish(ServerPlayer p){return owner(p)||p.permissions().hasPermission(Permissions.COMMANDS_ADMIN);}
    private boolean allowed(ServerPlayer p){
        if(ledger==null||p.level()!=host.overworld())return false;
        refresh();
        return publish(p)||p.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)||authors.contains(p.getStringUUID());
    }
    boolean editing(ServerPlayer p){return p!=null&&sessions.containsKey(p.getUUID());}
    private void signal(ServerPlayer p,boolean on){
        var msg=new JsonObject();msg.addProperty("editing",on);StudioWire.send(p,msg);
    }
    void open(ServerPlayer p){
        if(!allowed(p)){
            chat(p,ledger==null?(broken?"工坊稿件读取失败，请检查备份。":"请在九龙湖校园存档内打开。"):"需要社团编辑权限，并位于校园主世界。",RED);return;
        }
        if(b.s!=null&&b.s.active){chat(p,"请先结束当前行动。",GOLD);return;}
        if(p.isPassenger()||p.isSpectator()||!p.isAlive()){chat(p,"请在地面以普通角色进入。",GOLD);return;}
        if(!editing(p)){
            p.closeContainer();
            if(p==b.p){b.post=null;b.study=null;b.queue=-1;b.closePack();}
            var a=p.getAbilities();
            var tag=new CompoundTag();
            tag.putDouble("x",p.getX());tag.putDouble("y",p.getY());tag.putDouble("z",p.getZ());
            tag.putFloat("yaw",p.getYRot());tag.putFloat("pitch",p.getXRot());
            tag.putBoolean("mayfly",a.mayfly);tag.putBoolean("flying",a.flying);tag.putBoolean("invulnerable",a.invulnerable);
            p.getPersistentData().put(RESTORE,tag);
            a.mayfly=true;a.invulnerable=true;p.onUpdateAbilities();
            sessions.put(p.getUUID(),new Session());
            chat(p,"创作工坊  ·  J 面板  ·  右键地面或点位  ·  双击空格飞行  ·  /jl dev leave 返回",GOLD);
        }
        Session session=sessions.get(p.getUUID());session.trial=null;
        page(p,session,pick(p,session,false),"",false);
    }
    private Entry pick(ServerPlayer p,Session session,boolean last){
        var draft=ledger.view().draft();
        Entry a=last?by(draft,session.focus):find(p,draft,8);
        return a==null?template(p):a;
    }
    private static Entry by(List<Entry> es,String id){
        for(var e:es)if(e.id().equals(id))return e;return null;
    }
    private void page(ServerPlayer p,Session s,Entry point,String message,boolean error){
        var v=ledger.view();var o=new JsonObject();
        if(point==null)point=template(p);
        s.focus=point.id();o.addProperty("editing",true);
        o.addProperty("rev",v.rev());o.addProperty("release",v.release());o.addProperty("focus",s.focus);
        o.add("point",gson.toJsonTree(point));o.add("draft",gson.toJsonTree(v.draft()));o.add("history",gson.toJsonTree(v.history()));
        o.addProperty("message",message);o.addProperty("error",error);o.addProperty("publish",publish(p));
        JsonArray items=new JsonArray();
        for(int i=0;i<=Collections31.LAST_RELIC;i++){
            if(i==Vaults.SEALED)continue;
            var a=new JsonObject();a.addProperty("id",i);a.addProperty("name",prizes[i].name());a.addProperty("group",prizes[i].group());items.add(a);
        }
        o.add("items",items);StudioWire.send(p,o);
    }
    void logout(PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof ServerPlayer p)leave(p,false);
    }
    void leave(ServerPlayer p,boolean announce){
        Session old=sessions.remove(p.getUUID());
        if(old!=null&&announce){old.scene.clear(p);signal(p,false);}
        var store=p.getPersistentData();
        if(!store.contains(RESTORE))return;
        var tag=store.getCompoundOrEmpty(RESTORE);store.remove(RESTORE);
        var a=p.getAbilities();
        a.mayfly=tag.getBooleanOr("mayfly",false);a.flying=tag.getBooleanOr("flying",false);
        a.invulnerable=tag.getBooleanOr("invulnerable",false);
        if(p.level()==host.overworld()){
            p.teleportTo(p.level(),tag.getDoubleOr("x",p.getX()),tag.getDoubleOr("y",p.getY()),tag.getDoubleOr("z",p.getZ()),
                Set.of(),tag.getFloatOr("yaw",0),tag.getFloatOr("pitch",0),false);
        }
        p.fallDistance=0;p.onUpdateAbilities();
        if(announce)chat(p,"已退出工坊，草稿保留在校园存档中。",GREEN);
    }
    private void warp(ServerPlayer p,Entry e){
        var target=loc(e);var w=p.level();w.getChunkAt(target);
        Direction forward=Direction.valueOf(e.face().toUpperCase(Locale.ROOT));
        for(Direction d:List.of(forward,forward.getClockWise(),forward.getCounterClockWise(),forward.getOpposite()))
            for(int length:new int[]{2,3,1})for(int offset:new int[]{0,-1,1,-2,2}){
                BlockPos at=target.relative(d,length).offset(0,offset,0);
                if(!w.isInWorldBounds(at)||!w.getWorldBorder().isWithinBounds(at)||!w.isEmptyBlock(at)||!w.isEmptyBlock(at.above()))continue;
                if(!w.getBlockState(at.below()).getFluidState().isEmpty()||w.getBlockState(at.below()).getCollisionShape(w,at.below()).isEmpty())continue;
                Vec3 dst=Vec3.atBottomCenterOf(at),delta=center(e).subtract(dst.add(0,1.62,0));
                p.teleportTo(w,dst.x,dst.y+.02,dst.z,Set.of(),
                    (float)Math.toDegrees(Math.atan2(-delta.x,delta.z)),(float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance())),false);
                p.fallDistance=0;return;
            }
        throw new IllegalStateException("附近没有安全落脚位置");
    }
    private void trial(ServerPlayer p,Session s,String action){
        var t=s.trial;Entry a=t.entry;
        if(action.equals("drop")){
            t.carrying=false;chat(p,"已模拟丢弃物资。",GOLD);return;
        }
        if(action.equals("use")){
            if(find(p,List.of(a),6)==null){bar(p,"请对准试跑点位");return;}
            t.visit=true;
            if(!a.kind().equals("decor")){
                if(!t.search){
                    t.search=true;chat(p,"已搜查  ·  "+prizes[a.item()].name()+"  ·  再次右键模拟拿取",GOLD);return;
                }
                t.taken=true;t.carrying=true;chat(p,"已拿到本点物资。按 G 模拟撤离。",GREEN);
            }
            return;
        }
        if(action.equals("check")){
            boolean success=StudioCampaign.satisfied(a,t.visit,t.search,t.taken,t.carrying)||a.goal().equals("place");
            String cause=!t.visit?"还未到达":!t.search?"尚未搜查":!t.taken?"还未拿到指定物品":"物资不在身上";
            String report=success?"模拟成功  +"+(a.goal().equals("place")?0:a.reward())+" 币":"未完成  "+cause;
            if(success&&!a.badge().isBlank())report+=a.quiet()&&t.kills>0?"  ·  有击杀，未获荣誉":"  ·  "+a.badge();
            chat(p,report+"  ·  试跑不入账",success?GREEN:RED);
            s.trial=null;page(p,s,by(ledger.view().draft(),a.id()),report,false);
        }
    }
    void kill(LivingDeathEvent ev){
        if(ev.getSource().getEntity() instanceof ServerPlayer p){
            var s=sessions.get(p.getUUID());
            if(s!=null&&s.trial!=null)s.trial.kills++;
        }
    }
    boolean tick(ServerPlayer p){
        if(host==null||p.level().getServer()!=host)return false;
        Session s=sessions.get(p.getUUID());
        if(s==null){
            if(p.getPersistentData().contains(RESTORE))leave(p,false);
            return false;
        }
        if(!allowed(p)||!p.isAlive()){leave(p,true);return false;}
        if(host.getTickCount()%5!=0)return true;
        if(s.trial==null){
            var list=ledger.view().draft();
            s.scene.update(p,list,Set.of(),Set.of());
            if(host.getTickCount()%20==0){
                Entry hit=find(p,list,8);
                bar(p,hit!=null?hit.title()+"  ·  右键编辑":"创作  ·  右键选点  ·  J 工坊  ·  双击空格飞行");
            }
        }else{
            var t=s.trial;var e=t.entry;
            if(distance(p,e)<4)t.visit=true;
            s.scene.update(p,List.of(e),t.search?Set.of(e.id()):Set.of(),t.taken?Set.of(e.id()):Set.of());
            if(host.getTickCount()%10==0)bar(p,"试跑  ·  "+(t.taken?"已拿取":t.search?"右键拿取":StudioCampaign.objective(e))+"  ·  G 模拟撤离  ·  J 结束");
        }
        return true;
    }
    private void saveCheck(ServerPlayer p,Entry a,Entry old){
        if(a==null)throw new IllegalArgumentException("缺少点位");
        if(!StudioCampaign.legal(a))throw new IllegalArgumentException("一卡通、专场奖品与七星奖章仅可陈列");
        if(old!=null&&loc(old).equals(loc(a))&&a.kind().equals(old.kind())&&a.face().equals(old.face()))return;
        if(Math.abs((long)a.x())>4096||Math.abs((long)a.z())>4096||a.y()<50||a.y()>300||distance(p,a)>10)
            throw new IllegalArgumentException("请在校园内对准 8 格内的物体顶部放置");
        if(!suitable(p,a))throw new IllegalArgumentException("此处有占用或缺少支撑，请检查柜前与上方");
        if(!loc(a).equals(aim(p)))throw new IllegalArgumentException("瞄准位置已变化，请回地图重新选点");
    }
    void receive(ServerPlayer p,String json){
        Session s=sessions.get(p.getUUID());
        if(s==null||host==null)return;
        if(!allowed(p)){leave(p,true);return;}
        int now=host.getTickCount();
        if(now-s.window>=20){s.window=now;s.requests=0;}
        if(++s.requests>12||json.length()>4096)return;
        Entry edit=null;
        try{
            JsonObject o=JsonParser.parseString(json).getAsJsonObject();
            String action=o.get("action").getAsString();
            if(action.equals("leave")){leave(p,true);return;}
            if(action.equals("use")){
                if(now<s.nextUse)return;s.nextUse=now+4;
            }
            if(s.trial!=null){
                if(action.equals("cancel")||action.equals("open")){
                    String id=s.trial.entry.id();s.trial=null;page(p,s,by(ledger.view().draft(),id),"已结束试跑",false);
                }else trial(p,s,action);
                return;
            }
            if(action.equals("campus")){
                Entry a=relocate(template(p),Bell.map.rooms[3].pos(),newId(),"south");
                warp(p,a);chat(p,"纪忠楼 · 模拟考场   对准桌面或地面，右键新建点位。",BLUE);return;
            }
            if(Set.of("use","open","refresh").contains(action)){
                page(p,s,pick(p,s,!action.equals("use")),"",false);return;
            }
            if(action.equals("check")||action.equals("drop")||action.equals("cancel"))return;
            var v=ledger.view();long rev=o.get("rev").getAsLong();
            if(o.has("entry"))edit=gson.fromJson(o.get("entry"),Entry.class);
            if(v.rev()!=rev)throw new IllegalStateException("内容已更新，请刷新后再提交");
            Entry old=edit==null?null:by(v.draft(),edit.id());
            if(Set.of("delete","test","goto","move","copy").contains(action)&&old==null)
                throw new IllegalStateException("请先保存这个点位");
            switch(action){
                case "goto"->{warp(p,old);return;}
                case "test"->{
                    warp(p,old);
                    s.trial=new Trial(old);
                    chat(p,"试跑《"+old.title()+"》  ·  忽略前置与刷新率，右键搜查／拿取，G 模拟撤离，J 结束。",GOLD);return;
                }
                case "move","copy"->{
                    var a=relocate(old,aim(p),action.equals("move")?old.id():newId(),p.getDirection().getOpposite().getName());
                    saveCheck(p,a,action.equals("move")?old:null);
                    page(p,s,a,"请核对新位置后保存",false);return;
                }
                case "save"->saveCheck(p,edit,old);
                case "delete"->edit=old;
                case "publish","rollback"->{
                    if(!publish(p))throw new IllegalStateException("需要发布权限");
                    if(action.equals("publish")){
                        for(Entry a:v.draft())if(!StudioCampaign.legal(a))throw new IllegalStateException("请检查受限物资");
                    }
                }
                case "undo","redo"->{}
                default->{return;}
            }
            var next=ledger.apply(rev,p.nameAndId().name()+"/"+p.getStringUUID(),action,edit);
            String msg=switch(action){
                case "save"->"已保存草稿";
                case "delete"->"已删除点位";
                case "publish","rollback"->"当前发布版本  "+next.release();
                case "undo"->"已撤销";
                default->"已重做";
            };
            if(next.release()!=v.release()){
                try{StudioBadges.install(host,next.live());}
                catch(Exception ex){System.err.println("Studio badges: "+ex);msg+="，进度资源将在重启后重试";}
            }
            var point=by(next.draft(),edit==null?s.focus:edit.id());
            if(point==null&&!next.draft().isEmpty())point=next.draft().getLast();
            page(p,s,point,msg,false);
        }catch(Exception ex){
            String why=ex instanceof IOException?"写入失败，请检查草稿目录":ex.getMessage();
            if(why==null||why.length()>100)why="请求无效，请重新选择点位";
            if(edit!=null&&by(ledger.view().draft(),edit.id())!=null)s.focus=edit.id();
            page(p,s,pick(p,s,true),why,true);
        }
    }
}
