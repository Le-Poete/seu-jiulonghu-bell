package seu;

import static seu.Bell.*;
import static seu.Collections31.itemId;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.inventory.ContainerInput;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Test-only mod entrypoint. Run with a disposable, separate single-player world. */
public final class TestGallery {
    int ticks,world,step,next=100,count,site;
    volatile boolean done;
    volatile Throwable failed;
    public TestGallery(){NeoForge.EVENT_BUS.addListener(this::client);}
    void test(boolean ok,String label){
        if(!ok)throw new AssertionError(label);
        System.out.println("GALLERY OK "+label);count++;
    }
    void click(int slot){
        var b=instance;
        b.p.containerMenu.clicked(slot,0,ContainerInput.PICKUP,b.p);
    }
    void run(Runnable action){
        instance.server.execute(()->{try{action.run();}catch(Throwable ex){ex.printStackTrace();failed=ex;}});
    }
    void client(ClientTickEvent.Post evt){
        var mc=Minecraft.getInstance();
        ticks++;if(mc.player!=null)world++;
        if(done||failed!=null||world>2600||ticks>4300){
            if(mc.level!=null)mc.disconnectWithSavingScreen();mc.stop();return;
        }
        if(world<next)return;
        try{
            Bell b=instance;var g=b.gallery;var f=b.field;
            System.out.println("GALLERY step "+step+" screen="+mc.gui.screen());
            next=world+20;
            if(System.getProperty("seu.qa","").startsWith("tour")){
                int n=step++;
                run(()->{
                    if(n==0){
                        b.kit();b.s.mode=0;b.start(0,false);
                        test(f.active(),"gallery mode");
                    }
                    if(n>0){
                        var def=Expedition31.rooms[n-1];
                        b.syncSites();
                        var points=Arrays.stream(Expedition31.sites).filter(a->a.roomId().equals(def.roomId())&&a.mandatory()).toList();
                        for(var point:points){
                            if(!f.visible(point))System.out.println("GALLERY missing "+point.id()+" "+b.w.getBlockState(point.pin().pos()));
                        }
                        test(points.stream().allMatch(f::visible),"mandatory sites "+def.roomId()+" x"+points.size());
                        test(b.stow(itemId(def.keycardKey())),"card "+n);
                        var one=points.getFirst();
                        b.go(new Pin(one.x()+1,one.y(),one.z(),"",""),0);
                        b.p.setShiftKeyDown(true);f.interact(one.pin().pos());b.p.setShiftKeyDown(false);
                        test(f.core.isRoomUnlocked(def.roomId()),"room "+n);
                        b.closePack();b.s.cargo.clear();
                    }
                    if(n==Expedition31.rooms.length){
                        b.finish(true,"已完成巡视");System.out.println("GALLERY PASS tour "+count);done=true;
                    }else{
                        b.go(Expedition31.room(n),0);b.p.setInvulnerableTime(200);
                    }
                });
                next=world+43;return;
            }
            if(System.getProperty("seu.qa","").startsWith("reload")){
                test(g.museum.countCopies("c001_plum_badge")>0,"museum restored");
                test(g.museum.corkboardAt(0)!=null,"board restored");
                test(g.economy.rank(5)>=3,"friendship restored");
                test(b.s.active && f.core.isRoomUnlocked("r00"),"in progress room restored");
                test(b.secured().stream().anyMatch(a->a.mark()!=null&&a.mark().uses()==1),"card after restore");
                test(f.core.container("r00_flight_1").slots.stream().anyMatch(v->v.taken),"taken slot restored");
                run(()->{
                    b.finish(false,"测试结束");
                    test(b.secured().size()==1 && b.s.cargo.isEmpty(),"protected item retained on failure");
                    System.out.println("GALLERY PASS reload "+count);done=true;
                });return;
            }
            switch(step++){
                case 0->run(()->{
                    test(b.s!=null&&b.s.schema==21,"ready");
                    test(prizes.length==485,"inventory IDs");
                    for(int i=318;i<prizes.length;i++)if(id(prize(i,1))!=i)throw new AssertionError("id "+i);
                    test(b.server.getAdvancements().get(key("seuraid:found/curator"))!=null,"curator advancement");
                    b.kit();b.open(0);
                });
                case 1->run(()->click(14));
                case 2->{Screenshot.grab(mc,false);run(()->{
                    test(b.p.containerMenu.getSlot(4).getItem().getHoverName().getString().contains("全部藏品"),"museum button");
                    click(4);
                });}
                case 3->{Screenshot.grab(mc,false);run(()->{
                    b.p.closeContainer();
                    b.s.book.done.add("m02");b.aptVisit(0);
                    for(int i=0;i<4;i++)b.grant(b.recordItem(318+i,new Mark(UUID.randomUUID().toString(),"梅园",1)));
                    for(int i=0;i<8;i++)b.grant(b.recordItem(itemId("c084_rare_book"),new Mark(UUID.randomUUID().toString(),"图书馆",1)));
                    g.depositBag();
                    test(g.museum.completedSets().size()>=1,"four gardens");
                    var badge=g.museum.allRelics().stream().filter(v->v.itemKey.equals("c001_plum_badge")).findFirst().orElseThrow();
                    test(g.museum.mountCorkboard(0,badge.relicUid),"mounted");
                    g.label(1,"梅雨季在宿舍楼下捡到的");
                    var mini=g.museum.deposit("c123_mini_instrument",null,0);
                    test(g.museum.mountPedestal(0,mini.relicUid),"miniature on pedestal");
                    b.aptRefresh();test(g.displayed()==2 && g.collected(315),"combined exhibits");
                    test(g.miniatureTags[0]!=null,"animation enabled");
                    for(int i=0;i<6;i++)g.gift(5,"c084_rare_book");
                    test(g.economy.rank(5)>=3&&g.museum.countCopies("c084_rare_book")==2,"deposits and gifts");
                    g.buy(5,"key_closed_stack_red");
                    test(b.count(itemId("key_closed_stack_red"))==1,"redeemed room card");
                    g.menu.open();
                });}
                case 4->run(()->click(4));
                case 5->{Screenshot.grab(mc,false);run(()->{
                    b.p.closeContainer();b.apartmentReturn();
                    b.start(0,false);
                    test(f.active(),"season starts");
                    Expedition31.Site a;
                    site=Arrays.asList(Expedition31.sites).indexOf(Arrays.stream(Expedition31.sites).filter(x->x.id().equals("r00_flight_1")).findFirst().orElseThrow());
                    a=Expedition31.sites[site];
                    b.go(new Pin(a.x()+1,a.y(),a.z(),a.roomName(),""),0);
                });next=world+75;}
                case 6->run(()->{
                    var a=Expedition31.sites[site];b.syncSites();
                    test(f.visible(a),"library box present");
                    test(f.interact(a.pin().pos())&&!f.core.isRoomUnlocked("r00"),"wait for intentional swipe");
                    b.p.setShiftKeyDown(true);
                    test(f.interact(a.pin().pos()),"interaction");
                    b.p.setShiftKeyDown(false);
                    test(f.core.isRoomUnlocked("r00"),"one use unlocks the room");
                    var card=f.card("r00");
                    test(card.mark().uses()==2,"remaining uses");
                    test(b.handle("safe",card.key(),0,0,0).startsWith("✓"),"protect card");
                });
                case 7->{Screenshot.grab(mc,false);next=world+155;}
                case 8->run(()->{
                    test(b.sheet!=null&&!b.sheet.offers().isEmpty(),"items revealed");
                    test(b.s.searched.contains(Expedition31.sites[site].anchor()),"full inspection counts");
                    int slot=b.sheet.offers().getFirst().key();
                    test(b.handle("take",slot,0,0,0).startsWith("✓"),"pickup");
                    b.closePack();b.save();
                    test(f.core.container("r00_flight_1").slots.get(slot).taken,"taken recorded");
                    b.finish(true,"撤离成功");
                    test(!b.s.active && b.s.wins>=1,"extracted");
                    g.depositBag();b.start(0,false);
                    test(f.active()&&!f.core.isRoomUnlocked("r00"),"next raid resets rooms");
                    var a=Expedition31.sites[site];
                    b.go(new Pin(a.x()+1,a.y(),a.z(),a.roomName(),""),0);
                });
                case 9->run(()->{
                    b.syncSites();
                    b.p.setShiftKeyDown(true);f.interact(Expedition31.sites[site].pin().pos());b.p.setShiftKeyDown(false);
                    test(f.card("r00").mark().uses()==1,"second swipe from protected slot");
                    for(int i=0;i<220;i++)f.tick();
                    test(b.handle("take",b.sheet.offers().getFirst().key(),0,0,0).startsWith("✓"),"second pickup");
                    b.closePack();b.save();System.out.println("GALLERY PASS main "+count);done=true;
                });
            }
        }catch(Throwable e){e.printStackTrace();failed=e;}
    }
}
