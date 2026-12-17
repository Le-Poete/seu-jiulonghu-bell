package seu;
import static com.mojang.blaze3d.platform.InputConstants.*;

import static seu.Bell.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client view. All progression and equipment are owned by the integrated server. */
public final class StudyPanel extends Screen {
    private static final int W=492,H=284,X=62,Y=58,DX=94,DY=44,CW=90,CH=40;
    private static final int NAVY=0xff071b31, DEEP=0xff0c2742, INK=0xff133653,
        EDGE=0xff2b5070, TEXT=0xfff7f3e6, DIM=0xffa3bfd2, FAINT=0xff7896ae,
        GOLD=0xffffd17b, MINT=0xff7fe2c3, SKY=0xff88d5ff, WARM=0xffffab90;
    private static final int[] ACCENT={SKY,MINT,0xffe4bcff}, MASTERY={12,16,18};
    private static final String[] FIELD={"工学","医学","建筑"}, KIND={"主动","反应","专长"};
    private static final int[] MILE={5,10,12,15,16,18,20};
    private static final String[] CHANGE={"生命 +2","铃冷却 −1 刻","主动精通","生命 +2","反应精通","专长精通","铃冷却 −1 刻"};
    private static final String[] EFFECT={"震慑伤害 9 → 12","回复 6 → 8 点","持续 5 → 7 秒","冷却缩短 2 → 3 秒",
            "回复 4 → 6 点","间隔 14 → 10 秒","额外伤害 1 → 2","额外回复 2 → 3 点","范围 12 → 18 格"};
    private static Bell pending;
    private static int pendingSession,pendingTicks;
    private final Bell game;
    private final int session;
    private final ItemStack[] icons=new ItemStack[9];
    private float scale=1,x0,y0;
    private int last,mouseX,mouseY;

    public static void install(){
        NeoForge.EVENT_BUS.addListener(StudyPanel::key);
        NeoForge.EVENT_BUS.addListener(StudyPanel::flush);
    }
    private static void key(InputEvent.Key event){
        if(event.getAction()!=1||event.getKey()!=KEY_K||CargoPanel.bound(event))return;
        Minecraft client=Minecraft.getInstance();
        Bell b=Bell.instance;
        if(client.player!=null&&client.gui.screen()==null&&b!=null&&b.server!=null
                &&client.getSingleplayerServer()==b.server)b.studyKey();
    }
    public static void appear(Bell b){
        Study opened=b.study;
        if(opened==null)return;
        Minecraft c=Minecraft.getInstance();
        c.execute(()->{
            pending=b;pendingSession=opened.session();pendingTicks=20;
            tryShow();
        });
    }
    private static void flush(ClientTickEvent.Post event){if(pending!=null)tryShow();}
    private static void tryShow(){
        Bell b=pending;
        Minecraft c=Minecraft.getInstance();
        Study s=b.study;
        if(s==null||s.session()!=pendingSession||c.player==null||c.getSingleplayerServer()!=b.server){
            pending=null;return;
        }
        // A request from the action menu can arrive just before the vanilla close packet.
        if(c.gui.screen() instanceof ContainerScreen&&pendingTicks-->0)return;
        pending=null;
        if(c.gui.screen() instanceof StudyPanel old&&old.game==b&&old.session==s.session())return;
        if(c.gui.screen()!=null&&!(c.gui.screen() instanceof StudyPanel)){
            b.hideStudy(s);return;
        }
        c.gui.setScreen(new StudyPanel(b,s));
    }
    private StudyPanel(Bell b,Study s){
        super(Component.literal("九龙湖 · 选课"));
        game=b;session=s.session();last=Math.clamp(s.slots()[0],0,2);
    }
    private Study current(){
        Study s=game.study;
        return s!=null&&s.session()==session?s:null;
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){
        Minecraft c=Minecraft.getInstance();
        if(current()==null||c.player==null||c.getSingleplayerServer()!=game.server)onClose();
    }
    @Override public void removed(){
        Study s=current();
        if(s!=null)game.hideStudy(s);
        super.removed();
    }
    @Override public boolean keyPressed(KeyEvent e){
        if(e.key()==KEY_K||e.key()==KEY_ESCAPE||Minecraft.getInstance().options.keyInventory.matches(e)){onClose();return true;}
        return super.keyPressed(e);
    }
    private int localX(double x){return (int)Math.floor((x-x0)/scale);}
    private int localY(double y){return (int)Math.floor((y-y0)/scale);}
    private static boolean in(int x,int y,int u,int v,int w,int h){
        return x>=u&&y>=v&&x<u+w&&y<v+h;
    }
    private boolean over(int x,int y,int w,int h){return in(mouseX,mouseY,x,y,w,h);}
    private static int node(int x,int y){
        for(int i=0;i<9;i++)if(in(x,y,X+i%3*DX,Y+i/3*DY,CW,CH))return i;
        return -1;
    }
    private static int chapters(Study s){
        int total=0;
        for(int i=0;i<4;i++)if(s.seals()[i]>0)total++;
        return total;
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        int x=localX(e.x()),y=localY(e.y());
        if(e.button()!=MOUSE_BUTTON_LEFT)return true;
        if(in(x,y,459,4,28,26)){onClose();return true;}
        Study s=current();if(s==null)return true;
        int i=node(x,y);
        if(i>=0){
            last=i;
            if(!s.active()&&s.level()>=syllabus[i].lv()&&s.slots()[i/3]!=i)game.choose(s,i);
        }else if(in(x,y,355,167,123,24)&&!s.active()&&chapters(s)==4)game.choose(s,9);
        return true;
    }
    private static void rect(GuiGraphicsExtractor g,int x,int y,int w,int h,int c){
        if(w>0&&h>0)g.fill(x,y,x+w,y+h,c);
    }
    private void txt(GuiGraphicsExtractor g,String t,int x,int y,int c){g.text(font,t,x,y,c,false);}
    private void right(GuiGraphicsExtractor g,String t,int x,int y,int c){txt(g,t,x-font.width(t),y,c);}
    private void mid(GuiGraphicsExtractor g,String t,int x,int y,int c){txt(g,t,x-font.width(t)/2,y,c);}
    private String fit(String t,int width){
        if(t==null)return "";
        if(font.width(t)<=width)return t;
        int n=t.length();
        while(n>0&&font.width(t.substring(0,n)+"…")>width)n--;
        return t.substring(0,n)+"…";
    }
    private static void spark(GuiGraphicsExtractor g,int x,int y,int c){
        rect(g,x,y-3,1,7,c);rect(g,x-3,y,7,1,c);rect(g,x-1,y-1,3,3,c);
    }
    private static void dome(GuiGraphicsExtractor g,int x,int y,int c){
        rect(g,x+1,y+16,27,1,c);rect(g,x+3,y+14,23,1,c);
        for(int j=0;j<6;j++)rect(g,x+4+j*4,y+9,1,5,c);
        rect(g,x+2,y+7,25,1,c);rect(g,x+5,y+6,19,1,c);
        rect(g,x+8,y+4,13,2,c);rect(g,x+10,y+2,9,2,c);rect(g,x+13,y,3,2,c);
        spark(g,x+26,y+2,SKY);
    }
    private void header(GuiGraphicsExtractor g,Study s){
        rect(g,0,0,W,34,DEEP);rect(g,0,0,W,1,EDGE);
        dome(g,12,8,GOLD);txt(g,"九龙湖",49,12,TEXT);txt(g,"选课",86,12,GOLD);
        rect(g,123,8,1,17,EDGE);
        txt(g,"等级 "+s.level(),137,8,GOLD);
        String progress=s.goal()>0?s.xp()+" / "+s.goal()+" 学分":"已满级";
        right(g,progress,326,8,TEXT);
        float pct=s.goal()>0?Math.clamp((float)s.xp()/s.goal(),0,1):1;
        rect(g,137,22,189,3,EDGE);rect(g,137,22,Math.round(189*pct),3,GOLD);
        for(int j=1;j<10;j++)rect(g,137+j*19,22,1,3,DEEP);
        if(s.active()){
            txt(g,"本局锁定",355,12,WARM);
            for(int j=0;j<3;j++)spark(g,416+12*j,16,s.focus()>j?GOLD:EDGE);
        }else txt(g,"候车厅  ·  可换课",355,12,MINT);
        if(over(459,4,28,26))rect(g,461,6,24,22,EDGE);
        mid(g,"×",473,12,TEXT);
    }
    private void curriculum(GuiGraphicsExtractor g,Study s){
        for(int j=0;j<3;j++){
            int x=X+j*DX;
            rect(g,x,47,23,1,EDGE);rect(g,x+67,47,23,1,EDGE);
            mid(g,FIELD[j],x+45,43,ACCENT[j]);
            int y=Y+j*DY;
            mid(g,KIND[j],33,y+8,TEXT);
            boolean mastered=s.level()>=MASTERY[j];
            mid(g,mastered?"已精通":j==0?"Z 施放":"自动",33,y+23,mastered?GOLD:DIM);
        }
        for(int i=0;i<9;i++){
            int col=i%3,row=i/3,x=X+col*DX,y=Y+row*DY;
            Skill a=syllabus[i];boolean equipped=s.slots()[row]==i,locked=s.level()<a.lv(),hover=over(x,y,CW,CH);
            if(hover)last=i;
            int tint=ACCENT[col];
            rect(g,x,y,CW,CH,hover?TEXT:equipped?GOLD:locked?DEEP:EDGE);
            rect(g,x+1,y+1,CW-2,CH-2,hover?0xff244e6c:equipped?INK:locked?0xff0a2037:DEEP);
            if(equipped)rect(g,x,y,3,CH,GOLD);
            if(icons[i]==null)icons[i]=Bell.raw(a.icon());
            g.item(icons[i],x+7,y+11);
            txt(g,fit(a.name(),59),x+26,y+8,locked?DIM:TEXT);
            String label=locked?a.lv()+" 级解锁":equipped?"已装配":s.active()?"未装配":hover?"点击换课":"可选";
            txt(g,label,x+26,y+23,locked?FAINT:equipped?GOLD:tint);
        }
    }
    private void detail(GuiGraphicsExtractor g,Study s){
        int i=last,row=i/3,col=i%3;
        Skill a=syllabus[i];
        rect(g,14,193,326,51,DEEP);rect(g,14,193,2,51,ACCENT[col]);
        txt(g,FIELD[col]+"  /  "+a.name(),24,200,ACCENT[col]);
        String ability=s.level()>=MASTERY[row]?"已精通":MASTERY[row]+" 级精通";
        right(g,fit(ability+"   "+EFFECT[i],194),330,200,s.level()>=MASTERY[row]?GOLD:DIM);
        txt(g,fit(a.info(),305),24,215,TEXT);
        int equipped=s.slots()[row];
        String hint=s.level()<a.lv()?"还差 "+(a.lv()-s.level())+" 级解锁":
                s.active()?"出击期间不可换课":equipped==i?"当前"+KIND[row]+"技能":
                equipped>=0&&equipped<9?"点击替换「"+syllabus[equipped].name()+"」":"点击装配";
        txt(g,fit(hint,145),24,229,s.level()<a.lv()?WARM:DIM);
        for(int j=0;j<MILE.length;j++)if(MILE[j]>s.level()){
            right(g,MILE[j]+" 级  "+CHANGE[j],330,229,GOLD);break;
        }
    }
    // Four cut-corner seals. Advanced clears acquire a gold trim.
    private static void stamp(GuiGraphicsExtractor g,int x,int y,int i,int c){
        rect(g,x+3,y,10,1,c);rect(g,x+3,y+15,10,1,c);
        rect(g,x,y+3,1,10,c);rect(g,x+15,y+3,1,10,c);
        for(int j=1;j<=2;j++){
            rect(g,x+j,y+3-j,1,1,c);rect(g,x+15-j,y+3-j,1,1,c);
            rect(g,x+j,y+12+j,1,1,c);rect(g,x+15-j,y+12+j,1,1,c);
        }
        switch(i){
            case 0 -> {rect(g,x+3,y+5,4,6,c);rect(g,x+9,y+5,4,6,c);rect(g,x+7,y+11,2,1,c);}
            case 1 -> {rect(g,x+4,y+4,8,8,c);rect(g,x+5,y+6,5,1,DEEP);rect(g,x+5,y+8,3,1,DEEP);}
            case 2 -> {for(int j=0;j<5;j++){int v=j%2;rect(g,x+3+j*2,y+6-v,2,1,c);rect(g,x+3+j*2,y+10-v,2,1,c);}}
            default -> {rect(g,x+4,y+4,8,4,c);rect(g,x+5,y+8,6,1,c);rect(g,x+7,y+9,2,2,c);rect(g,x+5,y+11,6,1,c);}
        }
    }
    private void honors(GuiGraphicsExtractor g,Study s){
        int n=chapters(s),hover=-1;
        rect(g,347,42,1,202,EDGE);
        txt(g,"首领通关章",355,43,TEXT);right(g,n+" / 4",478,43,GOLD);
        for(int i=0;i<4;i++){
            int y=58+i*26;boolean seen=s.seals()[i]>0,advanced=s.advanced()[i]>0;
            if(over(355,y,123,24))hover=i;
            int col=advanced?GOLD:seen?MINT:FAINT;
            rect(g,355,y,123,24,hover==i?INK:DEEP);stamp(g,359,y+4,i,col);
            txt(g,fit(map.boss[i].name(),70),380,y+8,seen?TEXT:DIM);
            right(g,seen?s.seals()[i]>99?"99+":""+s.seals()[i]:"—",472,y+8,col);
        }
        boolean can=n==4&&!s.active(),on=s.honors();
        int color=can?(on?GOLD:SKY):FAINT;
        rect(g,355,167,123,24,can&&over(355,167,123,24)?EDGE:INK);
        txt(g,"进阶挑战",362,175,can?TEXT:DIM);
        right(g,n<4?"未解锁":on?"开启":"关闭",446,175,color);
        rect(g,451,174,20,10,color);rect(g,452,175,18,8,NAVY);rect(g,453+(on?10:0),176,6,6,color);
        if(hover>=0){
            txt(g,fit(map.boss[hover].name(),122),355,201,TEXT);
            txt(g,fit("成功带出  "+s.seals()[hover]+" 次",122),355,216,MINT);
            txt(g,fit("进阶带出  "+s.advanced()[hover]+" 次",122),355,231,GOLD);
        }else{
            txt(g,n<4?"集齐四枚章后开启":s.active()?"本局设置已锁定":"每只首领多一次考验",355,201,n<4?DIM:TEXT);
            txt(g,n<4||s.active()?"预警缩短 · 加试一次":"预警缩短 · 操场加圈",355,216,DIM);
            txt(g,"每只额外 +600 币",355,231,GOLD);
        }
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float dt){
        Study s=current();if(s==null)return;
        scale=Math.max(.1f,Math.min(1.6f,Math.min((width-8f)/W,(height-8f)/H)));
        x0=(width-scale*W)/2;y0=(height-scale*H)/2;
        mouseX=localX(mx);mouseY=localY(my);
        g.fill(0,0,width,height,0x9b031224);
        var pose=g.pose();pose.pushMatrix();pose.translate(x0,y0);pose.scale(scale,scale);
        rect(g,-1,-1,W+2,H+2,EDGE);rect(g,0,0,W,H,NAVY);
        header(g,s);curriculum(g,s);detail(g,s);honors(g,s);
        rect(g,0,253,W,31,DEEP);
        String line=s.active()?"专注  "+s.focus()+" / 3    ·    面板打开时对局继续":s.report();
        if(line==null||line.isBlank())line="每行选一门，出击后锁定";
        txt(g,fit(line,320),14,264,s.active()?GOLD:DIM);
        right(g,"Z 施放主动    K 关闭",478,264,TEXT);
        pose.popMatrix();
    }
}
