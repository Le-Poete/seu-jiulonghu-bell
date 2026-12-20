package seu;

import static com.mojang.blaze3d.platform.InputConstants.*;
import com.google.gson.*;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;

/** Client-only editor. The server owns the revision, permissions, world and saved definitions. */
public final class StudioScreen extends Screen {
    private static final int WIDTH=520,HEIGHT=294;
    private static final int DEEP=0xff081b30,NAVY=0xff102e4b,BLUE=0xff1b4b75,EDGE=0xff396083,
        PAPER=0xfff4efde,PARCHMENT=0xffe3dbc5,LINE=0xffcdbf9f,WHITE=0xfffff7e7,MUTED=0xff51667a,
        GOLD=0xffffcc6a,MINT=0xff83e4c5,SKY=0xffaac9e1,WARM=0xffffad91,RUST=0xff873721;
    private static final String[] TABS={"点位","任务书","成就","版本"};
    private static final String[] KINDS={"dispatch","strongbox","suitcase","instrument","locker13","loose","decor"};
    private static final String[] OBJECTS={"机要文件箱","校级保密柜","毕业生行李箱","科研仪器箱","第十三号柜","露天物资","固定陈设"};
    private static final String[] FACES={"north","east","south","west"},DIRECTIONS={"北","东","南","西"};
    private static final String[] GOALS={"place","visit","search","take","extract"};
    private static final String[] GOAL_LABELS={"仅放置","到达","搜查","拿取","带出撤离"};
    private static final String[] GOAL_HELP={"关闭任务与成就，仅保留地图点位","到达本点附近","搜查这个点位","拿到本点位的物资","携带本点位的物资成功撤离"};
    private enum Picker { NONE,ITEM,PREV }
    private record Hot(int x,int y,int w,int h,Runnable click) {
        boolean hit(int a,int b){return a>=x&&b>=y&&a<x+w&&b<y+h;}
    }
    private record Prompt(String title,String detail,String accept,Runnable action) {}
    private final List<Hot> buttons=new ArrayList<>();
    private final List<AbstractWidget> fields=new ArrayList<>();
    private final Map<Integer,ItemStack> models=new HashMap<>();
    private final Map<Integer,JsonObject> items=new LinkedHashMap<>();
    private final Map<String,JsonObject> draft=new LinkedHashMap<>();
    private final List<JsonObject> rows=new ArrayList<>(),results=new ArrayList<>();
    private final List<String> history=new ArrayList<>();
    private final long revision,release;
    private final boolean publisher;
    private final Consumer<JsonObject> send;
    private JsonObject point,initial;
    private Picker picker=Picker.NONE;
    private Prompt prompt;
    private String message="",pending="",hint="",query="";
    private boolean changedOnOpen,error;
    private int tab,scroll,offset,histScroll,timeout;
    private float scale=1,left,top;
    private int mx,my;

    /** Called on the render thread for an initial open or a response to an editor action. */
    public static void open(JsonObject data,Consumer<JsonObject> sender){
        var gui=Minecraft.getInstance().gui;
        StudioScreen old=gui.screen() instanceof StudioScreen editor?editor:null;
        if(old!=null&&flag(data,"error")&&!old.pending.isEmpty()){
            // In particular, never silently rebase text on top of a new server revision.
            old.pending="";old.show(str(data,"message"),true);
            return;
        }
        if(old!=null&&old.pending.isEmpty()&&old.dirty()){
            old.show("收到服务器更新。请先处理当前修改。",true);return;
        }
        var ui=new StudioScreen(data,sender);
        if(old!=null){
            ui.changedOnOpen|=old.pending.equals("copy")||old.pending.equals("move");
            if(old.pending.equals("save")||old.tab==3)ui.tab=old.tab;
            ui.models.putAll(old.models);
        }
        gui.setScreen(ui);
    }
    private StudioScreen(JsonObject data,Consumer<JsonObject> sender){
        super(Component.literal("九龙湖 · 校园创作工坊"));
        send=sender;revision=data.get("rev").getAsLong();release=data.get("release").getAsLong();
        publisher=flag(data,"publish");show(str(data,"message"),flag(data,"error"));
        for(JsonElement e:data.getAsJsonArray("items"))items.put(e.getAsJsonObject().get("id").getAsInt(),e.getAsJsonObject());
        for(JsonElement e:data.getAsJsonArray("draft")){
            JsonObject r=e.getAsJsonObject();draft.put(str(r,"id"),r);
        }
        for(JsonElement e:data.getAsJsonArray("history"))history.add(e.getAsString());
        initial=data.getAsJsonObject("point");
        if(initial==null)initial=draft.get(str(data,"focus"));
        if(initial==null)throw new IllegalArgumentException("Missing studio point");
        point=initial.deepCopy();
        changedOnOpen=saved()!=null&&!point.equals(saved());
        rows.add(initial);
        for(var r:draft.values())if(!str(r,"id").equals(id()))rows.add(r);
    }
    private static String str(JsonObject o,String k){return o!=null&&o.has(k)&&!o.get(k).isJsonNull()?o.get(k).getAsString():"";}
    private static boolean flag(JsonObject o,String k){return o.has(k)&&!o.get(k).isJsonNull()&&o.get(k).getAsBoolean();}
    private static int number(JsonObject o,String k){try{return Integer.parseInt(str(o,k));}catch(NumberFormatException ignored){return -1;}}
    private static int index(String[] a,String s){return Math.max(0,Arrays.asList(a).indexOf(s));}
    private static String xyz(JsonObject r){return str(r,"x")+"   "+str(r,"y")+"   "+str(r,"z");}
    private static String object(JsonObject r){return OBJECTS[index(KINDS,str(r,"kind"))];}
    private String value(String key){return str(point,key);}
    private String id(){return value("id");}
    private JsonObject saved(){return draft.get(id());}
    private boolean dirty(){return changedOnOpen||!point.equals(initial);}
    private boolean placedOnly(){return value("goal").equals("place");}
    private boolean decor(){return value("kind").equals("decor");}
    private void put(String key,String v){point.addProperty(key,v);show("",false);}
    private void toggle(String key){point.addProperty(key,!flag(point,key));show("",false);}
    private void show(String text,boolean warning){message=text;error=warning;}
    private void select(JsonObject next){
        if(str(next,"id").equals(id()))return;
        if(dirty()){discard(()->load(next));return;}
        load(next);
    }
    private void load(JsonObject next){
        initial=next;point=next.deepCopy();changedOnOpen=false;
        show("",false);if(tab==3||tab==2&&placedOnly())tab=0;reset();
    }
    private void confirm(String title,String body,String accept,Runnable action){
        prompt=new Prompt(title,body,accept,action);reset();
    }
    private void discard(Runnable then){
        confirm("放弃未保存的修改？","若要保留此处编辑，请先返回保存草稿。","放弃修改",then);
    }
    private void clearDialog(){picker=Picker.NONE;prompt=null;reset();}
    private void finish(){super.onClose();}
    @Override public void onClose(){
        if(prompt!=null||picker!=Picker.NONE){clearDialog();return;}
        if(pending.isEmpty()&&dirty()){discard(this::finish);return;}
        if(!pending.isEmpty()){show("正在等候服务器。",true);return;}
        finish();
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){
        if(!pending.isEmpty()&&--timeout<=0){pending="";show("未收到回复。请刷新核对草稿。",true);}
    }
    private void navigate(String action){
        if(dirty()){discard(()->submit(action));return;}
        submit(action);
    }
    private static boolean decorOnly(int item){
        return item==32||(item>=118&&item<=123)||item==CampusLab.MEDAL;
    }
    private void save(){
        if(value("title").isBlank()){warn(1,"请填写标题。");return;}
        int chance=number(point,"chance"),reward=number(point,"reward");
        if(chance<1||chance>100){warn(0,"刷新率请填 1 到 100 的整数。");return;}
        if(reward<0||reward>10000){warn(1,"奖励请填 0 到 10000 的整数。");return;}
        if(!items.containsKey(number(point,"item"))){warn(0,"请选择物资。");return;}
        if(!decor()&&decorOnly(number(point,"item"))){warn(0,"这件物资仅可用于固定陈设。");return;}
        submit("save");
    }
    private void warn(int which,String text){tab=which;reset();show(text,true);}
    private void submit(String action){
        if(!pending.isEmpty())return;
        JsonObject packet=new JsonObject();
        packet.addProperty("action",action);packet.addProperty("rev",revision);
        switch(action){
            case "save"->{
                var def=point.deepCopy();
                def.addProperty("reward",number(point,"reward"));def.addProperty("chance",number(point,"chance"));
                if(placedOnly()){def.addProperty("prev","");def.addProperty("badge","");}
                packet.add("entry",def);
            }
            case "test","goto","move","copy","delete"->{
                if(saved()==null){show("请先保存点位。",true);return;}
                packet.add("entry",saved().deepCopy());
            }
        }
        pending=action;timeout=180;
        if(Set.of("test","goto","leave","campus").contains(action))finish();
        send.accept(packet);
    }

    // All editable text uses Minecraft widgets, preserving the input method, clipboard and selection.
    @Override protected void init(){reset();}
    private void single(String key,String label,int x,int y,int w,int limit){
        var edit=new EditBox(font,x,y,w,20,Component.literal(label));
        edit.setMaxLength(limit);edit.setTextShadow(false);edit.setTextColor(WHITE);
        edit.setValue(key.equals("filter")?query:value(key));edit.moveCursorToStart(false);
        edit.setResponder(v->{
            if(key.equals("filter")){query=v;filter();return;}
            if(key.equals("chance")||key.equals("reward")){
                try{point.addProperty(key,Integer.parseInt(v));show("",false);}
                catch(NumberFormatException ex){put(key,v);}
            }else put(key,v);
        });
        fields.add(addWidget(edit));
        if(key.equals("filter"))setFocused(edit);
    }
    private void multi(String key,String label,int x,int y,int w,int h,int limit){
        var edit=MultiLineEditBox.builder().setX(x).setY(y).setTextShadow(false).setTextColor(WHITE)
            .setShowDecorations(false).build(font,w,h,Component.literal(label));
        edit.setCharacterLimit(limit);edit.setValue(value(key));edit.setValueListener(v->put(key,v));
        fields.add(addWidget(edit));
    }
    private void reset(){
        clearFocus();setDragging(false);clearWidgets();fields.clear();buttons.clear();
        if(prompt!=null)return;
        if(picker!=Picker.NONE){
            single("filter","搜索",232,44,207,64);return;
        }
        switch(tab){
            case 0->single("chance","刷新率",431,162,48,3);
            case 1->{
                single("title","标题",177,80,150,32);
                single("speaker","署名",333,80,86,16);
                single("reward","奖励",425,80,76,5);
                multi("text","来信正文",177,118,324,63,240);
            }
            case 2->{
                if(!placedOnly()){
                    single("badge","成就名称",177,139,324,32);
                    multi("detail","成就说明",177,177,324,37,100);
                }
            }
        }
    }
    private void pick(Picker type){query="";picker=type;filter();reset();}
    private void filter(){
        offset=0;results.clear();String q=query.toLowerCase(Locale.ROOT).strip();
        if(picker==Picker.ITEM){
            for(var item:items.values()){
                String hay=str(item,"id")+" "+str(item,"name")+" "+str(item,"group");
                if(hay.toLowerCase(Locale.ROOT).contains(q))results.add(item);
            }
        }else{
            // A task cannot depend on itself or on one of its descendants.
            Set<String> blocked=new HashSet<>();blocked.add(id());boolean more;
            do{more=false;for(var r:draft.values())if(blocked.contains(str(r,"prev")))more|=blocked.add(str(r,"id"));}while(more);
            for(var r:draft.values()){
                String hay=str(r,"title")+" "+str(r,"speaker")+" "+xyz(r)+" "+object(r);
                if(!blocked.contains(str(r,"id"))&&!str(r,"goal").equals("place")&&hay.toLowerCase(Locale.ROOT).contains(q))results.add(r);
            }
        }
    }
    private void choose(JsonObject r){
        if(picker==Picker.ITEM)point.addProperty("item",number(r,"id"));
        else put("prev",str(r,"id"));
        show("",false);clearDialog();
    }
    private void setGoal(int i){put("goal",GOALS[i]);}
    private void setKind(int i){
        put("kind",KINDS[i]);
        if(decor()&&!placedOnly()&&!value("goal").equals("visit")){
            setGoal(1);show("固定陈设的目标已改为到达。",false);
        }
    }
    @Override public boolean keyPressed(KeyEvent e){
        if(e.isEscape()){onClose();return true;}
        if(prompt!=null||!pending.isEmpty())return true;
        if(picker==Picker.NONE&&e.hasControlDownWithQuirk()&&e.key()==KEY_S){save();return true;}
        if(picker!=Picker.NONE&&e.isConfirmation()&&results.size()==1){choose(results.getFirst());return true;}
        return super.keyPressed(e);
    }
    @Override public boolean charTyped(CharacterEvent e){return pending.isEmpty()&&prompt==null&&super.charTyped(e);}
    @Override public boolean preeditUpdated(PreeditEvent e){return pending.isEmpty()&&prompt==null&&super.preeditUpdated(e);}
    private MouseButtonEvent local(MouseButtonEvent e){
        return new MouseButtonEvent((e.x()-left)/scale,(e.y()-top)/scale,e.buttonInfo());
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        if(!pending.isEmpty())return true;
        var k=local(e);
        if(super.mouseClicked(k,twice))return true;
        if(k.button()!=MOUSE_BUTTON_LEFT)return true;
        clearFocus();
        for(int i=buttons.size()-1;i>=0;i--){
            Hot h=buttons.get(i);
            if(h.hit((int)Math.floor(k.x()),(int)Math.floor(k.y()))){
                AbstractWidget.playButtonClickSound(minecraft.getSoundManager());
                h.click().run();return true;
            }
        }
        return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){
        return super.mouseDragged(local(e),dx/scale,dy/scale);
    }
    @Override public boolean mouseReleased(MouseButtonEvent e){return super.mouseReleased(local(e));}
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(prompt!=null||!pending.isEmpty())return true;
        double a=(x-left)/scale,b=(y-top)/scale;int amount=(int)Math.signum(dy);
        if(super.mouseScrolled(a,b,dx,dy))return true;
        if(picker!=Picker.NONE)page(-amount);
        else if(a<165)scroll=Math.clamp(scroll-amount,0,Math.max(0,rows.size()-6));
        else if(tab==3)histScroll=Math.clamp(histScroll-amount,0,Math.max(0,history.size()-6));
        return true;
    }
    private void page(int step){offset=Math.clamp(offset+step*10,0,Math.max(0,(results.size()-1)/10)*10);}

    private static void rect(GuiGraphicsExtractor g,int x,int y,int w,int h,int color){
        g.fill(x,y,x+w,y+h,color);
    }
    private void text(GuiGraphicsExtractor g,String t,int x,int y,int c){g.text(font,t,x,y,c,false);}
    private void mid(GuiGraphicsExtractor g,String t,int x,int y,int c){text(g,t,x-font.width(t)/2,y,c);}
    private void right(GuiGraphicsExtractor g,String t,int x,int y,int c){text(g,t,x-font.width(t),y,c);}
    private String fit(String raw,int w){
        String t=raw.replace('\n',' ').replace('\r',' ');
        return font.width(t)<=w?t:font.plainSubstrByWidth(t,w-font.width("…"))+"…";
    }
    private boolean over(int x,int y,int w,int h){return mx>=x&&mx<x+w&&my>=y&&my<y+h;}
    private boolean hot(int x,int y,int w,int h,Runnable click,String tip){
        if(click!=null)buttons.add(new Hot(x,y,w,h,click));
        boolean over=over(x,y,w,h);
        if(over&&!tip.isBlank())hint=tip;
        return over&&click!=null;
    }
    private void button(GuiGraphicsExtractor g,int x,int y,int w,int h,String name,int color,Runnable click,String tip){
        boolean hover=hot(x,y,w,h,click,tip),enabled=click!=null,bright=color==GOLD||color==PARCHMENT;
        int face=!enabled?0xff485867:hover?bright?0xffffe7ac:color==RUST?0xffa5492e:0xff276191:color;
        rect(g,x,y,w,h,DEEP);rect(g,x+1,y+1,w-2,h-3,face);
        rect(g,x+1,y+1,w-2,1,hover?WHITE:0x35ffffff);
        if(hover)g.outline(x,y,w,h,color==RUST?WARM:GOLD);
        mid(g,fit(name,w-4),x+w/2,y+(h-8)/2,!enabled?0xffa2b1be:bright?DEEP:WHITE);
    }
    private ItemStack art(int id){
        if(id<0||id>=Bell.prizes.length)return ItemStack.EMPTY;
        return models.computeIfAbsent(id,n->Bell.prize(n,1));
    }
    private ItemStack symbol(JsonObject r){
        int i=index(KINDS,str(r,"kind"));return art(i<5?312+i:number(r,"item"));
    }
    private void item(GuiGraphicsExtractor g,ItemStack icon,int x,int y){if(!icon.isEmpty())g.item(icon,x,y);}
    private void rail(GuiGraphicsExtractor g,int x,int y,int h,int size,int visible,int start){
        if(size<=visible)return;
        int length=Math.max(6,h*visible/size);
        rect(g,x,y,2,h,EDGE);rect(g,x,y+(h-length)*start/(size-visible),2,length,GOLD);
    }
    private void header(GuiGraphicsExtractor g){
        rect(g,0,0,WIDTH,30,NAVY);
        rect(g,12,21,25,2,GOLD);rect(g,14,18,21,1,GOLD);
        for(int i=0;i<5;i++)rect(g,15+i*4,12,2,7,GOLD);
        for(int i=0;i<5;i++)rect(g,12+i*2,11-i,24-i*4,1,GOLD);
        text(g,"校园创作工坊",46,11,WHITE);
        rect(g,117,8,1,14,EDGE);
        text(g,fit("草稿 "+revision+"    已发布 "+release,140),130,11,SKY);
        button(g,294,5,46,21,"撤销",BLUE,()->navigate("undo"),"撤销已保存的操作");
        button(g,345,5,46,21,"重做",BLUE,()->navigate("redo"),"重做刚撤销的操作");
        button(g,396,5,70,21,"刷新草稿",BLUE,()->navigate("refresh"),"读取服务器上的最新草稿");
        button(g,475,5,36,21,"×",NAVY,this::onClose,"回到地图  Esc");
    }
    private void sidebar(GuiGraphicsExtractor g){
        rect(g,8,35,149,218,NAVY);
        text(g,"点位  "+draft.size(),14,43,SKY);
        button(g,89,37,65,19,"去纪忠楼",BLUE,()->navigate("campus"),"前往模拟考场");
        for(int i=0;i<6&&i+scroll<rows.size();i++){
            var r=rows.get(i+scroll);
            boolean here=id().equals(str(r,"id"));int y=59+28*i;
            if(here)r=point;
            var row=r;
            String name=str(r,"title"),pos=xyz(r);
            boolean hereNew=!draft.containsKey(str(r,"id"));
            String display=(hereNew?"＋ ":here&&dirty()?"* ":"")+name;
            boolean hover=hot(9,y,145,27,()->select(row),object(r)+"  ·  "+name+"  ·  "+pos);
            rect(g,9,y,145,27,here?BLUE:hover?EDGE:DEEP);
            if(here)rect(g,9,y,2,27,GOLD);
            item(g,symbol(r),14,y+5);
            text(g,fit(display,116),34,y+4,here?GOLD:WHITE);
            text(g,fit(pos,116),34,y+16,SKY);
        }
        rail(g,155,59,167,rows.size(),6,scroll);
        boolean stored=saved()!=null;
        button(g,10,231,34,19,"传送",BLUE,stored?()->navigate("goto"):null,"前往已保存的点位");
        button(g,46,231,34,19,"移动",BLUE,stored?()->navigate("move"):null,"移到当前瞄准处，需保存");
        button(g,82,231,34,19,"复制",BLUE,stored?()->navigate("copy"):null,"复制到当前瞄准处，需保存");
        button(g,118,231,35,19,"删除",RUST,stored?()->confirm("删除此点位？","将移除已存草稿里的点位和关联任务。"+(dirty()?"未保存修改也会丢失。":""),"确认删除",()->submit("delete")):null,"删除此点与附属任务");
    }

    private void editor(GuiGraphicsExtractor g){
        for(int i=0;i<4;i++){
            int x=165+i*87,t=i;
            boolean hover=hot(x,35,85,23,()->{tab=t;reset();},"");
            rect(g,x,35,i==3?87:85,23,tab==i?PAPER:hover?BLUE:NAVY);
            if(tab==i)rect(g,x,35,85,2,GOLD);
            mid(g,TABS[i],x+43,43,tab==i?NAVY:WHITE);
        }
        rect(g,165,58,348,195,PAPER);
        switch(tab){
            case 0->placement(g);
            case 1->letter(g);
            case 2->honor(g);
            case 3->versions(g);
        }
    }
    private void placement(GuiGraphicsExtractor g){
        text(g,fit((saved()==null?"新建":"坐标")+"    "+xyz(point),218),177,74,NAVY);
        int direction=index(FACES,value("face"));
        button(g,405,66,96,23,"朝"+DIRECTIONS[direction]+"    转向 >",BLUE,
               ()->put("face",FACES[(direction+1)%4]),"顺时针旋转 90°");
        for(int i=0;i<KINDS.length;i++){
            int x=177+i%4*82,y=96+i/4*47,t=i;
            boolean chosen=value("kind").equals(KINDS[i]);
            boolean hover=hot(x,y,78,42,()->setKind(t),i==5?"露天物资可被拾取":i==6?"陈设仅供展示，不可拾取":"");
            rect(g,x,y,78,42,chosen?NAVY:hover?0xfff8df9c:PARCHMENT);
            if(chosen)rect(g,x,y+40,78,2,GOLD);
            if(i<5)item(g,art(312+i),x+31,y+5);
            else item(g,models.computeIfAbsent(-i,k->new ItemStack(k==-5?Items.GRASS_BLOCK:Items.ITEM_FRAME)),x+31,y+5);
            mid(g,OBJECTS[i],x+39,y+26,chosen?GOLD:NAVY);
        }
        mid(g,"刷新率",462,148,MUTED);text(g,"%",486,169,NAVY);
        int id=number(point,"item");var current=items.get(id);
        rect(g,177,197,324,44,PARCHMENT);
        rect(g,185,205,28,28,BLUE);item(g,art(id),191,211);
        text(g,fit(str(current,"name"),183),222,207,NAVY);
        String note=decorOnly(id)?"仅限固定陈设":str(current,"group");
        text(g,fit(note+"   #"+id,183),222,222,decorOnly(id)&&!decor()?RUST:MUTED);
        button(g,413,207,80,24,"更换物资",BLUE,()->pick(Picker.ITEM),"搜索物资名称、类型或编号");
    }
    private void letter(GuiGraphicsExtractor g){
        text(g,"标题",177,67,NAVY);text(g,"署名",333,67,NAVY);text(g,"奖励 / 币",425,67,NAVY);
        text(g,"来信正文",177,106,NAVY);right(g,value("text").length()+" / 240",501,106,MUTED);
        for(int i=0;i<GOALS.length;i++){
            int t=i;
            button(g,177+65*i,188,64,21,GOAL_LABELS[i],value("goal").equals(GOALS[i])?GOLD:BLUE,
                decor()&&i>1?null:()->setGoal(t),decor()&&i>1?"固定陈设仅支持到达":GOAL_HELP[i]);
        }
        text(g,"前置",177,225,NAVY);
        String k=value("prev");
        String parent=k.isBlank()?"无前置任务":draft.containsKey(k)?str(draft.get(k),"title"):"未找到这封信";
        button(g,211,218,290,23,placedOnly()?"仅放置点位，不启用任务":parent+"   >",PARCHMENT,
            placedOnly()?null:()->pick(Picker.PREV),placedOnly()?"保存时将取消前置与成就":"选择前置任务");
    }
    private void honor(GuiGraphicsExtractor g){
        if(placedOnly()){
            mid(g,"仅放置的点位不能绑定成就。",339,130,NAVY);
            button(g,270,153,138,24,"去设置任务条件",BLUE,()->{tab=1;reset();},"");return;
        }
        String name=value("badge");boolean enabled=!name.isBlank();
        rect(g,177,68,324,51,DEEP);
        rect(g,186,76,34,34,enabled?GOLD:EDGE);
        rect(g,188,78,30,30,NAVY);item(g,art(number(point,"item")),195,85);
        text(g,"挑战达成！",230,80,enabled?GOLD:SKY);
        text(g,enabled?fit(name,262):"尚未启用",230,96,WHITE);
        text(g,"成就名称",177,127,NAVY);right(g,"留空关闭",501,127,MUTED);
        text(g,"成就说明",177,165,NAVY);right(g,value("detail").length()+" / 100",501,165,MUTED);
        button(g,177,221,159,21,flag(point,"quiet")?"额外要求零击杀":"无额外击杀要求",
               flag(point,"quiet")?GOLD:BLUE,enabled?()->toggle("quiet"):null,"切换零击杀条件");
        button(g,342,221,159,21,flag(point,"hidden")?"达成前隐藏":"公开显示",
               flag(point,"hidden")?GOLD:BLUE,enabled?()->toggle("hidden"):null,"切换成就可见性");
    }
    private void versions(GuiGraphicsExtractor g){
        text(g,"最近修改",177,70,NAVY);
        right(g,history.isEmpty()?"":(histScroll+1)+"–"+Math.min(histScroll+6,history.size())+" / "+history.size(),501,70,MUTED);
        for(int i=0;i<6&&i+histScroll<history.size();i++){
            String msg=history.get(histScroll+i);
            int y=86+i*19;
            if(i%2==0)rect(g,177,y,320,19,PARCHMENT);
            text(g,fit(msg,306),183,y+5,NAVY);
            if(over(177,y,320,19))hint=msg;
        }
        rail(g,499,86,114,history.size(),6,histScroll);
        if(history.isEmpty())mid(g,"尚无编辑记录",339,138,MUTED);
        if(!publisher){mid(g,"当前账号没有发布权限",339,223,MUTED);return;}
        button(g,177,216,158,24,"回退上一版",RUST,()->version(false),"回退已发布内容");
        button(g,343,216,158,24,"发布草稿",GOLD,()->version(true),"发布已保存的全部点位");
    }
    private void version(boolean publish){
        if(dirty()){show("当前修改尚未保存。",true);return;}
        if(publish)confirm("发布草稿 "+revision+"？","本次发布包含全部 "+draft.size()+" 个已存点位。","发布",()->submit("publish"));
        else confirm("回退已发布的版本？","将用上一版替换当前发布版与全部草稿，并清空所有人的撤销和重做记录。","确认回退",()->submit("rollback"));
    }
    private void chooser(GuiGraphicsExtractor g){
        boolean itemPicker=picker==Picker.ITEM;
        rect(g,165,35,348,218,PAPER);
        text(g,itemPicker?"搜物资":"搜前置",177,50,NAVY);
        button(g,446,44,55,20,"取消",BLUE,this::clearDialog,"返回编辑页  Esc");
        for(int i=0;i<10&&i+offset<results.size();i++){
            var row=results.get(i+offset);
            int x=177+(i%2)*164,y=73+(i/2)*28;
            boolean selected=itemPicker?str(row,"id").equals(value("item")):str(row,"id").equals(value("prev"));
            String name=str(row,itemPicker?"name":"title");
            boolean limited=itemPicker&&decorOnly(number(row,"id"));
            String sub=itemPicker?(limited?"仅限固定陈设":str(row,"group"))+"   #"+str(row,"id"):xyz(row);
            boolean hover=hot(x,y,160,26,()->choose(row),name+"  ·  "+sub);
            rect(g,x,y,160,26,selected?NAVY:hover?0xfff8df9c:PARCHMENT);
            item(g,itemPicker?art(number(row,"id")):symbol(row),x+5,y+5);
            text(g,fit(name,129),x+26,y+3,selected?GOLD:NAVY);
            text(g,fit(sub,129),x+26,y+15,selected?SKY:limited?RUST:MUTED);
        }
        if(results.isEmpty())mid(g,"没有匹配的"+(itemPicker?"物资":"前置任务"),339,137,MUTED);
        if(!itemPicker)button(g,177,220,87,22,"取消前置",BLUE,()->{put("prev","");clearDialog();},"");
        else text(g,results.size()+" 件物资",177,227,MUTED);
        button(g,280,220,66,22,"上一页",BLUE,offset>0?()->page(-1):null,"");
        mid(g,(results.isEmpty()?0:offset/10+1)+" / "+((results.size()+9)/10),390,227,NAVY);
        button(g,435,220,66,22,"下一页",BLUE,offset+10<results.size()?()->page(1):null,"");
    }
    private void footer(GuiGraphicsExtractor g){
        rect(g,0,258,WIDTH,36,NAVY);
        button(g,9,265,66,23,"退出编辑",BLUE,()->navigate("leave"),"退出开发者模式");
        boolean busy=!pending.isBlank(),edited=dirty();
        String status=busy?"正在提交…":!message.isBlank()?message:edited?"已修改，尚未保存":saved()==null?"新点位，尚未保存":"草稿已保存";
        text(g,fit(status,171),83,272,busy?SKY:error?WARM:edited?GOLD:MINT);
        if(over(80,263,177,27))hint=status;
        button(g,262,265,77,23,"回到地图",BLUE,this::onClose,"关闭窗口，保留编辑模式");
        button(g,344,265,69,23,"试跑",BLUE,saved()!=null&&!edited?()->submit("test"):null,
            saved()!=null&&!edited?"试跑当前已存任务":"请先保存点位");
        button(g,418,265,93,23,"保存草稿",GOLD,this::save,"保存当前点位、任务和成就  Ctrl+S");
    }
    private void dialog(GuiGraphicsExtractor g){
        Prompt p=prompt;
        buttons.clear();hint="";
        rect(g,0,0,WIDTH,HEIGHT,0xbf041124);
        rect(g,111,90,298,113,EDGE);rect(g,112,91,296,111,PAPER);
        text(g,p.title,128,106,NAVY);
        g.textWithWordWrap(font,Component.literal(p.detail),128,127,262,MUTED,false);
        button(g,128,163,124,24,"返回编辑",BLUE,this::clearDialog,"");
        button(g,267,163,124,24,p.accept,p.accept.equals("发布")?GOLD:RUST,()->{
            clearDialog();p.action.run();
        },"");
    }
    // Reuse the status area for hints. Never draw over the selected object or an input field.
    private void tooltip(GuiGraphicsExtractor g){
        if(prompt!=null||!pending.isEmpty())return;
        boolean warning=error&&picker==Picker.NONE;
        String note=warning?message:hint;
        if(note.isBlank())return;
        var content=font.split(Component.literal(note),171);
        int n=Math.min(3,content.size());
        rect(g,80,258,177,36,NAVY);
        int y=272-5*(n-1),color=warning?WARM:SKY;
        for(int i=0;i<n;i++){
            if(i==2&&content.size()>3)text(g,"…",83,y,color);
            else g.text(font,content.get(i),83,y,color,false);
            y+=10;
        }
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int x,int y,float dt){
        scale=Math.max(.1f,Math.min(1.8f,Math.min((width-8f)/WIDTH,(height-8f)/HEIGHT)));
        left=(width-WIDTH*scale)/2;top=(height-HEIGHT*scale)/2;
        mx=(int)Math.floor((x-left)/scale);my=(int)Math.floor((y-top)/scale);
        buttons.clear();hint="";
        g.fill(0,0,width,height,0xbf041225);
        var pose=g.pose();pose.pushMatrix();pose.translate(left,top);pose.scale(scale,scale);
        rect(g,-1,-1,WIDTH+2,HEIGHT+2,EDGE);rect(g,0,0,WIDTH,HEIGHT,DEEP);
        header(g);sidebar(g);footer(g);
        if(picker==Picker.NONE)editor(g);
        else{
            buttons.clear();hint="";rect(g,0,0,WIDTH,HEIGHT,0x99041124);
            chooser(g);
        }
        for(var widget:fields)widget.extractRenderState(g,mx,my,dt);
        if(prompt!=null)dialog(g);
        tooltip(g);pose.popMatrix();
    }
}
