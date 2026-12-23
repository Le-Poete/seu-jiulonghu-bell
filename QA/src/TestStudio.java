package seu;
import static seu.Bell.*;
import static seu.StudioScene.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.input.*;
import net.minecraft.world.entity.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.util.ProblemReporter;
import seu.StudioLedger.Entry;

public class TestStudio {
    int ticks,world,count,step,when=85;
    volatile boolean done;
    volatile String failed;
    Entry active;
    void check(boolean test,String s){
        if(!test)throw new AssertionError(s);
        count++;System.out.println("STUDIO OK "+s);
    }
    public TestStudio(){NeoForge.EVENT_BUS.addListener(this::client);}
    void click(int x,int y){
        var screen=(StudioScreen)Minecraft.getInstance().gui.screen();
        float k=Math.max(.1f,Math.min(1.8f,Math.min((screen.width-8f)/520,(screen.height-8f)/294)));
        var m=new MouseButtonEvent(screen.width*.5+(x-260)*k,screen.height*.5+(y-147)*k,new MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0));
        check(screen.mouseClicked(m,false),"click "+x+","+y);
        screen.mouseReleased(m);
    }
    void shot(Minecraft c){Screenshot.grab(c,false);}
    void server(Runnable action){
        instance.server.execute(()->{try{action.run();}catch(Throwable ex){ex.printStackTrace();failed=ex.toString();}});
    }
    void client(ClientTickEvent.Post ev){
        Minecraft c=Minecraft.getInstance();ticks++;if(c.player!=null)world++;
        if(done||world>2800||ticks>4800){if(c.level!=null)c.disconnectWithSavingScreen();c.stop();return;}
        if(world<when)return;
        try{
            if(failed!=null)throw new AssertionError(failed);
            Bell b=instance;var ui=c.gui.screen();
            System.out.println("STUDIO step "+step+" "+ui);
            when=world+15;
            if(System.getProperty("seu.qa","").startsWith("reload")){
                if(step++==0){
                    check(b.studio.live().size()==1,"reload live");
                    active=b.studio.live().getFirst();
                    check(b.s.studio.done.contains(active.id())&&b.s.studio.honors.contains(active.id()),"reload journal");
                    check(b.server.getAdvancements().get(key("seuraid:studio/"+active.id()))!=null,"reload native award");
                    cash0=b.s.cash;
                    c.getConnection().sendCommand("jl dev");
                }else if(step==2){check(ui instanceof StudioScreen,"reload UI");click(22,275);}
                else {check(cash0==b.s.cash&&!StudioClient.editing,"reload cash");System.out.println("STUDIO PASS "+count);done=true;}
                return;
            }
            switch(step++){
                case 0->{
                    check(b.p!=null&&b.s!=null,"ready");
                    c.getConnection().sendCommand("jl dev");
                }
                case 1->{check(ui instanceof StudioScreen&&StudioClient.editing,"editor opens");click(120,46);when=world+45;}
                case 2->{check(ui==null&&b.p.getY()>60,"campus");
                    server(()->{
                        var p=b.p;var a=template(p);
                        System.out.println("STUDIO AIM "+a+" valid="+suitable(p,a));
                        for(int j=0;j<=Collections31.LAST_RELIC;j++){
                            if(j==Vaults.SEALED)continue;
                            Entry e=new Entry(a.id(),a.x(),a.y(),a.z(),a.face(),"decor",j,100,"test","","",0,"place","","","",false,false);
                            var m=model(p,e,0);
                            var tag=TagValueOutput.createWithContext(ProblemReporter.DISCARDING,p.level().registryAccess());
                            m.saveWithoutId(tag);if(!tag.buildResult().contains(j<118?"block_state":"item"))throw new AssertionError("display "+j);
                        }
                        check(true,"442 display templates");
                    });
                }
                case 3->StudioClient.action("use");
                case 4->{check(ui instanceof StudioScreen,"right click");shot(c);}
                case 5->click(452,218);
                case 6->{shot(c);}
                case 7->click(474,55);
                case 8->click(295,46);
                case 9->{
                    shot(c);click(376,90);
                    ui.keyPressed(new KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_A,'a',com.mojang.blaze3d.platform.InputConstants.MOD_CONTROL));
                    for(int ch:"纪忠楼值班员".codePoints().toArray())check(ui.charTyped(new CharacterEvent(ch)),"type "+ch);
                }
                case 10->click(382,46);
                case 11->shot(c);
                case 12->click(467,275);
                case 13->{shot(c);check(b.studio.live().isEmpty(),"draft invisible");}
                case 14->click(375,275);
                case 15->{if(!c.gui.hud.isHidden())c.gui.hud.toggle();check(ui==null,"trial begins");shot(c);StudioClient.action("use");}
                case 16->{shot(c);StudioClient.action("use");}
                case 17->{if(c.gui.hud.isHidden())c.gui.hud.toggle();StudioClient.action("check");}
                case 18->{check(ui instanceof StudioScreen&&b.s.studio.done.isEmpty()&&b.s.cash==cash0,"trial isolated");click(469,46);}
                case 19->{shot(c);}
                case 20->click(411,228);
                case 21->{click(329,176);when=world+85;}
                case 22->{check(b.studio.live().size()==1,"published");
                    active=b.studio.live().getFirst();shot(c);check(active.speaker().equals("纪忠楼值班员"),"Chinese author saved "+active.speaker());
                    check(b.server.getAdvancements().get(key("seuraid:studio/"+active.id()))!=null,"native advancement registered");
                    click(43,275);
                }
                case 23->{check(ui==null&&!StudioClient.editing&&b.p.getY()<60,"exit restores");
                    server(()->{b.openPost("studio/"+active.id());});
                }
                case 24->{check(ui instanceof Letters,"journal");shot(c);}
                case 25->{ui.onClose();server(()->{
                    b.p.getInventory().clearContent();b.s.mode=0;b.s.studio.guide=active.id();
                    b.start(1,false);check(b.s.active&&b.s.stopTarget==104,"raid");
                    var p=b.p;var d=Direction.valueOf(active.face().toUpperCase(Locale.ROOT));
                    var at=loc(active).relative(d,2);
                    var eye=net.minecraft.world.phys.Vec3.atBottomCenterOf(at);
                    var delta=center(active).subtract(eye.add(0,1.62,0));
                    p.teleportTo(p.level(),eye.x,eye.y+.02,eye.z,Set.of(),(float)Math.toDegrees(Math.atan2(-delta.x,delta.z)),(float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance())),false);
                    p.setInvulnerableTime(600);
                });when=world+55;}
                case 26->{server(()->{
                    check(b.campaign.aim()!=null,"raid aim");
                    b.campaign.interact();check(b.s.studio.searched.contains(active.id())&&!b.campaign.carries(active),"search");
                    b.campaign.interact();check(b.s.studio.taken.contains(active.id())&&b.campaign.carries(active),"take");
                    b.campaign.interact();check(b.count(active.item())==1,"one item");
                    var keep=b.s.cargo.removeFirst();
                    b.stow(active.item(),new Mark("old","来源",b.s.round-1));
                    check(!b.campaign.carries(active),"same name rejected");
                    b.s.cargo.clear();b.s.cargo.add(keep);
                    b.finish(true,"测试撤离");
                    check(b.s.studio.done.contains(active.id())&&b.s.studio.honors.contains(active.id()),"raid success");
                    b.nextMedal=0;b.campaign.medals();check(b.honored.contains("studio/"+active.id()),"native achievement");
                    int cash=b.s.cash;b.campaign.settle(true);check(cash==b.s.cash,"no replay");
                });}
                case 27->{System.out.println("STUDIO PASS "+count);done=true;}
            }
            if(step==1)cash0=b.s.cash;
        }catch(Throwable ex){System.out.println("STUDIO FAIL "+step);ex.printStackTrace();shot(c);done=true;}
    }
    int cash0;
}
