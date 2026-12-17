package seu;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Original single-player event introductions. The integrated server only publishes immutable cues. */
public final class BellCinema {
    private BellCinema() {}
    private static final AtomicReference<Cue> pending = new AtomicReference<>();
    private static final AtomicBoolean installed = new AtomicBoolean();
    static final int W = 384, H = 68;

    record Cue(int type, int phase, String name, String detail) {
        double seconds() { return switch (phase) { case 1 -> 2.85; case 2 -> 3.90; case 3 -> 3.30; default -> 3.70; }; }
    }

    public static void install() {
        if (FMLEnvironment.getDist().isClient() && installed.compareAndSet(false,true)) Client.bind();
    }
    public static void play(int type, int phase, String title, String subtitle) {
        String name = title == null || title.isBlank() ? (type == 1 ? "九曲回潮" : "穹顶来信") : title.strip();
        String hint = subtitle == null ? "" : subtitle.strip().replace('\n',' ');
        pending.set(new Cue(type == 1 ? 1 : 0, Math.max(0,Math.min(3,phase)),name,hint));
    }
    public static void stop() { pending.set(null); }

    /** Keep all game client classes behind a physical client guard. */
    private static final class Client implements Surface {
        static Cue playing;
        static double start;
        static void bind() {
            NeoForge.EVENT_BUS.addListener(Client::render);
            NeoForge.EVENT_BUS.addListener(Client::leave);
        }
        static void leave(ClientPlayerNetworkEvent.LoggingOut e) {
            pending.set(null); playing = null;
        }
        static void render(RenderGuiEvent.Post e) {
            Cue cue = pending.get();
            if (cue == null) { playing = null; return; }
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null) return;
            double clock = mc.gui.hud.getGuiTicks() + e.getPartialTick().getGameTimeDeltaPartialTick(false);
            if (mc.gui.hud.isHidden() || mc.gui.screen() != null) return;
            if (playing != cue) { playing = cue; start = clock; }
            double seconds = Math.max(0,clock-start)*.05;
            if (seconds >= cue.seconds()) {
                pending.compareAndSet(cue,null); playing = null; return;
            }
            GuiGraphicsExtractor g = e.getGuiGraphics();
            int width=g.guiWidth(), height=g.guiHeight();
            if (width<40 || height<60) return;
            float fit=Math.min((width-12f)/W,height*.244f/H);
            float zoom=fit<1?fit:Math.min(3,(float)Math.floor(fit));
            int y=Math.max(2,Math.min(Math.round(height*.095f),Math.round(height*.43f-H*zoom)));
            g.nextStratum();
            g.pose().pushMatrix();
            try {
                g.pose().translate(Math.round((width-W*zoom)*.5f),y).scale(zoom,zoom);
                new Artwork(new Client(g,mc),cue,seconds).paint();
            } finally { g.pose().popMatrix(); }
        }

        final GuiGraphicsExtractor g;
        final Minecraft mc;
        Client(GuiGraphicsExtractor g,Minecraft mc) { this.g=g; this.mc=mc; }
        public void rect(int x,int y,int w,int h,int argb){g.fill(x,y,x+w,y+h,argb);}
        public void fade(int x,int y,int w,int h,int a,int b){g.fillGradient(x,y,x+w,y+h,a,b);}
        public int width(String s){return mc.font.width(s);}
        public void clip(int x,int y,int w,int h){g.enableScissor(x,y,x+w,y+h);}
        public void pop(){g.disableScissor();}
        public void text(String s,float x,float y,float scale,int color) {
            g.pose().pushMatrix();
            try {
                g.pose().translate(x,y).scale(scale,scale);
                g.text(mc.font,s,0,0,color,true);
            } finally { g.pose().popMatrix(); }
        }
    }

    interface Surface {
        void rect(int x,int y,int w,int h,int argb);
        void fade(int x,int y,int w,int h,int top,int bottom);
        int width(String s);
        void text(String value,float x,float y,float scale,int color);
        void clip(int x,int y,int w,int h);
        void pop();
    }

    static final class Artwork {
        static final int WHITE=0xfff5db, BLUE=0x86d8f7, GOLD=0xffcd6b, INK=0x041929, GREEN=0x61e4d1, RED=0xff8871;
        static final double TURN=2*Math.PI;
        final Surface g;
        final Cue cue;
        final boolean stars, win, fail;
        final int light, cool;
        final double time, left, intensity, opening, closing;
        Artwork(Surface surface, Cue c, double t) {
            g=surface;cue=c;time=t;left=c.seconds()-t;
            stars=c.type==0;win=c.phase==2;fail=c.phase==3;
            light=fail?RED:win?0xffdf84:GOLD;
            cool=fail?0xe3a4a0:stars?BLUE:GREEN;
            opening=smooth(time/.33);closing=smooth(left/.43);
            intensity=smooth(time/.17)*smooth(left/.25);
        }
        static double unit(double n){return Math.min(1,Math.max(0,n));}
        static double smooth(double x){double n=unit(x);return n*n*(3-2*n);}
        static int q(double n){return (int)Math.round(n);}
        static double wave(double n){return Math.sin(n);}
        int color(int rgb,double a){return (q(255*unit(a*intensity))<<24)|rgb;}
        void r(int x,int y,int w,int h,int c,double a){
            if(w>0&&h>0&&a>0.003) g.rect(x,y,w,h,color(c,a));
        }
        void glow(int x,int y,int c,double a){
            r(x-4,y-3,9,7,c,a*.09);r(x-2,y-2,5,5,c,a*.25);
            r(x-3,y,7,1,c,a);r(x,y-4,1,9,c,a);r(x,y,1,1,WHITE,a);
        }
        void paint(){
            if(intensity<.01)return;
            int hw=Math.max(1,q(W*.5*smooth(time/.28)*smooth(left/.33)));
            int hh=Math.max(1,q(H*.5*opening*closing));
            int x=W/2-hw, y=H/2-hh;
            g.clip(x,y,2*hw,2*hh);
            try {
                int top=fail?0x281c34:stars?0x070e2c:0x051e31;
                int bottom=fail?0x8a3d3b:stars?0x204582:0x167c87;
                g.fade(0,0,W,H,color(top,.96),color(bottom,.92));
                if(stars) sky(); else water();
                // Keep contrast under text without obscuring the two illustrated edges.
                for(int i=0;i<8;i++){
                    int k=60+6*i;
                    r(k,0,6,H,0x04162d,(i+1)*.066);r(W-k-6,0,6,H,0x04162d,(i+1)*.066);
                }
                r(108,0,W-216,H,0x04162d,.56);
                if(win || fail) embers();
                trim();
                lettering();
            } finally {g.pop();}
            // Edge lights follow the opening and closing of the shutter.
            double flash=1-opening*closing;
            for(int side:new int[]{x,W-1-x}) {
                if(flash>.01)glow(side,H/2,light,flash);
                r(side,y,1,hh*2,light,.28+.45*flash);
            }
            r(x,y,hw*2,1,light,.45+.48*flash);
            r(x,H-1-y,hw*2,1,light,.66+.3*flash);
        }
        void trim(){
            for(int end=0;end<2;end++){
                int x=end==0?1:W-21;
                r(x,1,20,1,light,.94);r(x,H-2,20,1,light,.92);
                r(end==0?1:W-2,1,1,8,light,.84);r(end==0?1:W-2,H-9,1,8,light,.84);
            }
            double p=smooth((time-.23)/.85)*closing;
            int span=q(65*p), k=H-10;
            for(int side:new int[]{-1,1}){
                r(192+(side<0?-span-9:10),k,span,1,light,.36);
                r(192+side*(span+10)-1,k,3,1,light,.9);
                r(192+side*6,k,1,1,light,.98);
            }
            if(stars)glow(192,k,light,p);
            else {
                r(189,k,7,1,light,p);r(190,k+1,5,1,light,p);
                r(192,k-4,1,4,WHITE,p);r(193,k-2,2,1,cool,p);
            }
        }
        void sky() {
            // Light walks up the library colonnade as the observatory plot resolves.
            double energy = fail?1-smooth((time-.45)/1.45):smooth((time-.12)/1.05);
            for(int i=0;i<45;i++){
                int x=(31+73*i)%W, y=4+((i*i*17+19*i+11)%44);
                if(x>82&&x<300&&y>11)continue;
                r(x,y,1,1,WHITE,.44+.35*wave(i*13+time*3));
            }
            for(int i=0;i<12;i++){
                int x=i*8, h=4+(i*7)%10;
                r(x,H-h-5,8,h+5,INK,.48);
            }
            int y=38+q((1-opening)*8);
            r(0,y+5,64,27,0x0a223d,1);
            r(0,y+4,65,2,cool,.7);r(0,y+1,61,3,0x365479,1);
            r(0,y,62,1,WHITE,.82);
            for(int i=0;i<10;i++){
                int x=3+i*6;
                double a=smooth(energy*2-i*.12);
                r(x,y+6,3,15,0x385b7d,1);r(x,y+6,1,15,0x8ab4c8,.9);
                r(x+3,y+8,2,10,light,a*.78);
                r(x-1,y+6,5,1,WHITE,.62);r(x-1,y+20,5,1,cool,.7);
            }
            for(int i=0;i<4;i++)r(0,y+21+2*i,65+4*i,2,0x517697,1.-.21*i);
            r(15,y-3,35,3,0x5387a8,.95);r(17,y-4,31,2,WHITE,.75);
            int[] px={8,20,33,42,55,73,86},py={21,15,18,10,15,7,11};
            for(int i=0;i<px.length;i++){
                double lit=smooth(energy*8-i);
                if(i>0) for(int j=1;j<6;j++){
                    double s=j/6.;
                    r(q(px[i-1]*(1-s)+px[i]*s),q(py[i-1]*(1-s)+py[i]*s),2,1,cool,.66*lit);
                }
                if(i==2||i==5)glow(px[i],py[i],light,.15+.85*lit);
                else r(px[i],py[i],2,2,WHITE,.22+.74*lit);
            }
            // Two projected orbital planes rotate at different angular speeds.
            int cx=343,cy=33;
            double drift=time*.82;
            for(int orbit=0;orbit<2;orbit++){
                double phi=orbit==0?-.44:.64;
                double c=Math.cos(phi),s=wave(phi);
                for(int i=0;i<38;i++){
                    double u=TURN*i/38+(orbit==0?drift:-drift*1.32);
                    double dx=(orbit==0?39:29)*Math.cos(u), dy=(orbit==0?13:17)*wave(u);
                    int x=q(cx+dx*c-dy*s),yy=q(cy+dx*s+dy*c);
                    if(i==0)glow(x,yy,orbit==0?light:cool,.4+.6*energy);
                    else r(x,yy,2,1,cool,(.24+energy*.5)*(i%2==1?.61:1));
                }
            }
            int radius=q(3+energy*(win?8:5)+wave(4*time));
            r(cx-radius,cy,2*radius+1,1,light,.95);
            r(cx,cy-radius,1,2*radius+1,light,.95);
            r(cx-2,cy-1,5,3,light,.86);
            glow(cx,cy,WHITE,.4+.6*energy);
            // A single sweep follows a parabola clear of the subtitle.
            double progress=unit((time-.18)/1.29);
            for(int i=0;i<14;i++){
                double u=progress-i*.012;
                if(u<0)continue;
                int x=q(33+310*u),yy=q(32-112*u*(1-u));
                double a=(1-smooth((time-1.44)/.21))*(14-i)/14;
                if(i==0)glow(x,yy,WHITE,a);
                else r(x,yy,4,1,light,a*.86);
            }
        }

        void water(){
            double surge=smooth((time-.08)/1.06);
            double tide=wave(time*2.9);
            int horizon=52-q(6*surge+1.5*tide)+(fail?q(7*surge):0);
            int moon=24+q((1-surge)*10);
            int cx=339;
            for(int i=0;i<10;i++){
                int d=10-i,a=q(Math.sqrt(100-d*d));
                r(cx-a,moon-d,2*a+1,1,light,.91);
                r(cx-a,moon+d,2*a+1,1,light,.83);
            }
            r(cx-10,moon,21,1,light,.9);
            for(int i=0;i<5;i++){
                int x=296+((i*19+q(time*5))%79),y=13+(i*13%26);
                r(x,y,12+i,1,0xd0ffed,.46);
                r(x+9,y-1,6,1,0x5abdc0,.57);
            }
            for(int i=0;i<13;i++){
                int h=3+(i*7%9);
                r(W-i*8-8,horizon-h,10,h,0x092d43,.88);
                r(W-i*8-8,horizon-h,9,1,0x68adbe,.44);
            }
            g.fade(0,horizon,W,H-horizon,color(0x128991,.91),color(0x06223a,.99));
            for(int i=0;i<22;i++) {
                int x=cx+q(wave(i*31+time*4)*(3+i*.52));
                int y=horizon+(i*5)%(H-horizon);
                r(x-4,y,3+(i*29)%9,1,light,.6-(y-horizon)*.016);
            }
            // Upswept eaves and a timber bridge crossing three planes of ripples.
            int y=31;
            r(5,y+11,46,4,INK,1);r(7,y+10,42,1,light,.94);
            for(int x:new int[]{11,18,37,44}){
                r(x,y-6,3,17,INK,.99);r(x,y-5,1,15,0xda9c5c,.85);
            }
            r(27,8,2,9,light,.88);r(26,10,4,1,WHITE,.94);
            for(int j=0;j<7;j++){
                int w=4+j*3;
                r(28-w,13+j*2,w*2,3,INK,.99);
                r(28-w,13+j*2,2,1,light,.87);r(26+w,13+j*2,2,1,light,.87);
            }
            r(3,24,50,2,cool,.85);r(2,22,4,2,light,.77);
            r(50,22,4,2,light,.77);r(5,26,46,2,INK,.99);
            r(18,36,19,2,INK,.95);r(26,28,4,6,light,.92);glow(27,31,light,.72);
            for(int i=0;i<9;i++){
                int x=3+9*i, yy=46+(i<4?i*2:16-i*2);
                r(x,yy,10,3,INK,.98);r(x,yy-6,10,1,light,.68);
                r(x,yy-8,2,15,INK,.95);r(x,yy-8,2,2,WHITE,.91);
            }
            for(int band=0;band<3;band++) {
                for(int i=0;i<32;i++) {
                    int x=i*6+q((band==0?1:-1)*3*wave(time*1.4));
                    if(i>=16)x+=W-192;
                    int yy=horizon+4+band*5+q(wave(x*.13+time*(3-band))*1.3);
                    r(x,yy,6,1,cool,.24+.21*wave(i+time*2));
                }
            }
            int x=300+q(time*13), yy=horizon+2+q(2*wave(time*4));
            if(fail)yy+=q(surge*6);
            r(x,yy,18,1,WHITE,.94);r(x+2,yy+1,14,2,light,.98);
            r(x+4,yy+3,10,1,0xaf7143,.97);
            r(x+9,yy-9,1,9,INK,1);
            for(int i=0;i<4;i++)r(x+10,yy-8+2*i,i*2+2,2,WHITE,.96);
            glow(x+5,yy-2,light,.87);
            for(int i=0;i<11;i++){
                int u=(int)(i*71+time*6)%W;
                if(u>80&&u<300)continue;
                int v=46-(int)(time*12+i*9)%40;
                r(u,v,1,2,cool,.7);
            }
        }
        void embers(){
            double p=unit((time-.48)/1.25);
            for(int i=0;i<20;i++){
                double a=TURN*i/20;
                int x=192+q(Math.cos(a)*(26+p*120));
                int y=q(29+(fail?20:9)*p*p+wave(a)*(12+p*23));
                if(Math.abs(x-192)<67||y<3||y>64)continue;
                r(x,y,1+(i%2),2,light,1-p);
            }
        }
        void lettering(){
            double reveal=time*(cue.phase==1?1.3:1);
            double fade=smooth((left-.16)/.32);
            String name=cue.name;
            int count=name.codePointCount(0,name.length());
            if(count==0)return;
            int gap=count<=8?2:1;
            int width=g.width(name)+gap*(count-1);
            float scale=Math.min(2f,193f/Math.max(width,1));
            float x=(W-width*scale)/2f;
            double y=cue.detail.isEmpty()?25:16;
            for(int i=0,j=0;i<name.length();j++){
                int next=name.offsetByCodePoints(i,1);
                String ch=name.substring(i,next);
                double e=smooth((reveal-.17-j*.29/count)/.25);
                if(e*fade>.025)g.text(ch,x,(float)(y+(1-e)*6-(1-fade)*5),scale,color(win||fail?light:WHITE,e*fade));
                x+=scale*(g.width(ch)+gap);
                i=next;
            }
            double e=smooth((reveal-.47)/.3);
            if(e*fade>.025&&!cue.detail.isEmpty()){
                int widthDetail=g.width(cue.detail);
                float sz=Math.min(1f,252f/Math.max(1,widthDetail));
                g.text(cue.detail,(W-widthDetail*sz)/2f,(float)(39+5*(1-e)),sz,color(0xe5f8ff,e*fade));
            }
            int mx=q(192-width*scale*.5-14);
            for(int xx:new int[]{mx,W-mx}){
                if(fail){ r(xx-2,25,5,1,RED,e*fade);r(xx-1,27,3,1,RED,e*fade); }
                else glow(xx,25,light,.81*e*fade);
            }
        }
    }
}
