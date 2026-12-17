package seu;
import static seu.Bell.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.item.*;
import java.util.*;
public class TestClient {
 volatile boolean done;volatile int shots;int ticks,world,step,when=70,count;
 String qa=System.getProperty("seu.qa");
 public TestClient(){NeoForge.EVENT_BUS.addListener(this::client);NeoForge.EVENT_BUS.addListener(this::play);}
 void tell(Object a){System.out.println("CHECK "+a);}
 void client(ClientTickEvent.Post ev){
  Minecraft c=Minecraft.getInstance();ticks++;if(c.player!=null)world++;
  if(qa.equals("movie"))capture(c);if(shots>0){shots--;tell("screen "+c.gui.screen());Screenshot.grab(c,false);}
  if(done||ticks>13000||world==0&&ticks>2100){if(c.level!=null)c.disconnectWithSavingScreen();c.stop();}
 }
 void check(boolean q,String name){if(!q)throw new AssertionError(name);tell("OK "+name);count++;}
 void play(PlayerTickEvent.Post ev){
  Bell b=Bell.instance;if(b==null||ev.getEntity()!=b.p||b.s==null||done||b.tick<when)return;
  try{if(qa.equals("movie"))movie(b);else if(qa.equals("flight"))flightCase(b);else if(qa.equals("identity"))identity(b);else if(qa.equals("volume"))volume(b);else if(qa.equals("resume"))full(b);else activity(b);}catch(Throwable ex){tell("FAIL step="+step);ex.printStackTrace();done=true;}
 }
 void activity(Bell b){
  var p=b.p;var s=b.s;var a=s.book;int t=b.tick;
  when=t+15;
  switch(step++){
  case 0->{check(s.schema==20,"schema");check(prizes.length==280,"280 loot");b.medalTick();check(b.honored.size()>=10,"native advancements "+b.honored.size());b.open(0);}
  case 1->{shots=1;}
  case 2->{b.open(60);}
  case 3->{shots=1;}
  case 4->{b.post=null;}
  case 5->{b.open(62);}
  case 6->{shots=1;}
  case 7->{b.open(63);}
  case 8->{b.open(1);}
  case 9->{b.start(0,false);check(s.active&&s.book.eligible.contains("m01"),"deploy");b.go(map.loot[0],0);}
  case 10->{b.syncSites();var inv=b.unpack(0);check(inv!=null&&s.searched.size()==1,"lootr");check(b.stow(124),"medicine");}
  case 11->{b.closePack();b.finish(true,"初次撤离");check(a.done.contains("m01"),"story1");check(s.gallery[124],"new item");}
  case 12->{a.done.add("m02");b.apartmentMenu();b.apartmentAction(10);check(b.homeStage()==1,"apartment");}
  case 13->{b.aptVisit(0);check(b.inApartment(),"inside");p.getInventory().setItem(8,prize(125,1));check(b.aptTransfer(0,8).isEmpty()&&b.homeExhibits()==1,"display");}
  case 14->{shots=1;}
  case 15->{check(b.aptTransfer(0,-1).isEmpty()&&b.homeExhibits()==0,"take");b.apartmentReturn();check(!b.inApartment(),"return");}
  case 16->{b.open(17);if(qa.equals("smoke")){tell("FINISH "+count);done=true;}else full(b);}
  default->{full(b);}
  }
 }
 int cycle;
 void full(Bell b){
  var s=b.s;var a=s.book;var p=b.p;
  when=b.tick+3;
  if(qa.equals("resume")){check(s.active&&s.round==32,"resume active");check(s.book.done.contains("joint")&&s.caseTier==3,"resume case");check(b.homeExhibits()==1,"resume display");b.finish(false,"超时");check(s.caseTier==3&&b.homeExhibits()==1,"resume finish");tell("FINISH "+count);done=true;return;}
  if(step==17){
   check(stories.length==180,"180");check(map.loot.length==850&&map.loose.length==750&&map.rooms.length==60,"locations");
   check(!b.protect(32)&&!b.protect(118)&&!b.protect(123),"limits");
   check(b.protect(0)&&s.caseTier==0,"safe keep");check(!b.protect(116),"large item");
   for(var q:stories){b.brief(q);b.goalPin(q);b.questLines(q,true);}
   for(int k=0;k<10;k++)for(int j=0;j<12;j++){String id=new String[]{"enter","roads","found","combat","echo","memory","home","hard","ties","tales"}[k]+String.format("/a%02d",j);if(b.server.getAdvancements().get(key("seuraid:"+id))==null)throw new AssertionError(id);}
   check(true,"120 advances present");p.closeContainer();b.aptVisit(0);p.getInventory().setItem(7,prize(144,1));check(b.aptTransfer(0,7).isEmpty(),"place rare");
   b.aptRefit(0,1);b.aptRefit(1,0);check(b.homeExhibits()==1,"fit");b.apartmentReturn();return;
  }
  if(cycle<30){
   int i=cycle;boolean success=i%5!=0;
   switch((step-18)%3){
    case 0->{
     p.getInventory().clearContent();s.cargo.clear();s.mode=i%3;
     if(i==7)p.getInventory().setItem(6,prize(129,1));
     b.start(i%4,(i/4)%2==1);check(s.active&&s.searched.isEmpty()&&!s.used,"start "+s.round);
     var q=map.loot[i%2==0?602:603];b.go(q,0);when=b.tick+7;
    }
    case 1->{
     b.syncSites();int n=i%2==0?602:603;
     check(b.w.getBlockState(map.loot[n].pos()).getBlock() instanceof CampusCase,"spawn "+n);
     var inv=b.unpack(n);check(inv!=null&&s.searched.size()==1,"search");b.closePack();
     int k=s.pack;check(b.stow(124),"med carry");
     if(i==1){
      check(b.stow(32),"card");b.go(map.stops[0],0);s.station=0;s.board=4;s.depart=0;b.travel();check(s.used&&b.count(32)==0,"card removed");s.wait=0;
     }
     if(i==0)check(b.stow(156),"failed loot");
     if(i==2||i==8){int bag=s.caseTier;var pane=gson.fromJson(gson.toJson(s),State.class);check(pane.caseTier==bag&&pane.book.eligible.size()>0&&pane.searched.size()==1,"checkpoint");}
     if(i==3){s.eventDone[2]=true;s.taken=1;s.task=1;}
     if(i==4){s.taken=1;a.done.add("m07");a.eligible.add("m08");b.stow(12);}
     if(i==6){b.go(map.rooms[5],0);a.eligible.add("m02");for(int u=0;u<6;u++){s.elapsed=100;b.journalTick();}check(a.visits.contains("m02"),"visit 3 s");}
     b.go(map.ends[s.exit],0);s.progress=188;b.ringLast=0;
    }
    case 2->{
     int round=s.round;
     if(!success)b.finish(false,"行动失败");
     else {for(int h=0;h<20&&s.active;h++)b.extract();}
     check(!s.active,"settle "+round);int cash=s.cash;b.finish(true,"duplicate");check(s.cash==cash,"one payout");
     check(s.safe[0]==0&&b.homeExhibits()==1,"preserved");
     if(i==0)check(b.count(156)==0&&!s.gallery[156],"loss");
     if(i==3)check(s.caseTier==0,"no festival upgrade");
     if(i==4){
      check(a.pending.contains("m08"),"choice");b.completeStory(storyIndex.get("m08"),1);int money=s.cash;b.completeStory(storyIndex.get("m08"),0);check(money==s.cash&&a.decisions.get("m08")==1,"one choice");
      a.done.add("f3_01");b.advanceCase();check(s.caseTier==1,"case 2x2");
     }
     if(i==7)check(!s.gallery[129],"old item id");
     if(i==8){
      a.done.addAll(List.of("m16","m24","f3_02","f3_03"));b.advanceCase();check(s.caseTier==2,"case 2x3");
      for(int j=1;j<4;j++){b.aptVisit(j);check(b.homeStage()==j+1,"home "+(j+1));}
      b.aptRefit(2,0);b.aptRefit(4,0);check(b.homeExhibits()==1,"house rebuild");
      for(int j=0;j<8;j++)for(int u=1;u<=3;u++)a.done.add("f"+j+"_0"+u);Arrays.fill(s.seals,1);
      b.advanceCase();check(s.caseTier==2,"joint requires own run");b.apartmentReturn();
     }
     if(i==12){a.done.add("joint");b.advanceCase();check(s.caseTier==3&&!b.protect(32),"case 3x3");}
     cycle++;tell("ROUND "+cycle+" "+success);
    }
   }
   return;
  }
  if(step==108){b.aptVisit(3);when=b.tick+20;return;}
  if(step==109){shots=1;when=b.tick+12;return;}
  if(step==110){b.apartmentReturn();b.journalId="m08";b.open(61);when=b.tick+14;return;}
  if(step==111){shots=1;when=b.tick+12;return;}
  b.post=null;p.getInventory().clearContent();s.cargo.clear();b.start(1,true);check(s.round==32&&s.active,"active saved");b.save();tell("FINISH "+count+" checks over "+cycle+" rounds");done=true;
 }


 int part=0,frame=0;
 void volume(Bell b) {
  var p=b.p;var s=b.s;var a=s.book;
  when=b.tick+4;
  if(frame==0){
   if(part==0){
    int residents=0;for(var e:b.w.getAllEntities())if(e.entityTags().contains("jl.npc")||e.entityTags().stream().anyMatch(x->x.startsWith("jl.contact.")))residents++;
    check(residents==8,"eight residents "+residents);
    check(b.honored.size()>=10,"tabs");
    b.journalId="f0_01";b.open(61);frame=1;when=b.tick+45;return;
   }else frame=3;
  }
  if(frame==1){shots=1;frame++;when=b.tick+10;return;}
  if(frame==2){b.post=null;frame=3;when=b.tick+10;return;}
  if(part>=24){
   if(frame==3){check(b.completedType(0)==24&&a.decisions.keySet().containsAll(List.of("m08","m16","m24")),"volume one");check(s.caseTier==2,"earned case");
    for(int j=0;j<4;j++){b.aptVisit(j);check(b.homeStage()==j+1,"built "+j);}
    p.getInventory().setItem(6,prize(119,1));check(b.aptTransfer(12,6).isEmpty(),"view");
    b.cmd("title @s clear");when=b.tick+240;frame++;return;
   }
   if(frame==4){shots=1;when=b.tick+12;frame++;return;}
   if(frame==5){b.aptVisit(2);b.aptRefit(2,0);b.cmd("title @s clear");when=b.tick+20;frame++;return;}
   if(frame==6){shots=1;when=b.tick+12;frame++;return;}
   if(frame==7){b.apartmentMenu();when=b.tick+12;frame++;return;}
   if(frame==8){shots=1;when=b.tick+12;frame++;return;}
   if(frame==9){b.apartmentReturn();p.closeContainer();b.cmd("title @s clear");b.openPost("m24");when=b.tick+15;frame++;return;}
   if(frame==10){shots=1;when=b.tick+12;frame++;return;}
   b.post=null;b.save();tell("FINISH "+count+" volume checks");done=true;return;
  }
  Quest q=stories[part];
  if(frame==3){
   p.getInventory().clearContent();s.mode=0;b.plannedStart();check(a.eligible.contains(q.id()),"unlocked "+q.id());
   check(s.active,"active");
   if(q.goal().equals("visit")||q.goal().equals("guard"))b.go(map.rooms[q.target()],0);
   frame++;when=b.tick+5;return;
  }
  if(frame==4){
   if(q.goal().equals("visit")||q.goal().equals("guard")){
    p.setShiftKeyDown(q.goal().equals("guard"));
    for(int i=0;i<q.amount()*2+1;i++){s.elapsed=200;b.journalTick();}
    p.setShiftKeyDown(false);check(a.visits.contains(q.id()),"observed");
   }
   if(q.goal().equals("group"))for(int i=0;i<q.amount();i++)check(b.stow(q.target()*12),"group");
   if(q.goal().equals("search"))for(int i=0;i<q.amount();i++){int slot=602+i;b.go(map.loot[slot],0);b.syncSites();var inv=b.unpack(slot);check(inv!=null,"search "+slot);b.closePack();}
   if(q.goal().equals("loose")){for(int i=0;i<s.ground.length&&s.taken<q.amount();i++)if(s.ground[i]>=0&&map.loose[i].name().equals("start")){b.go(map.loose[i],0);b.syncSites();b.collect(map.loose[i].pos());}check(s.taken>=q.amount(),"loose");}
   if(part<12)b.stow(124+part);
   if(part==3)check(b.stow(0),"meal");
   if(part==4){b.go(map.rooms[7],0);for(int i=0;i<13;i++){s.elapsed=200;b.journalTick();}}
   b.go(map.ends[s.exit],0);b.ringLast=0;s.progress=199;b.extract();
   check(!s.active,"successful exit");
   if(q.choice()!=null){check(a.pending.contains(q.id()),"reply");b.openPost(q.id());frame=5;when=b.tick+16;}
   else frame=7;return;
  }
  if(frame==5){shots=1;frame++;when=b.tick+7;return;}
  if(frame==6){b.postAct(b.post,q.id(),part%2);frame++;when=b.tick+6;return;}
  if(frame==7){check(a.done.contains(q.id()),"completed "+q.id());b.post=null;if(part==7)check(s.caseTier==1,"earned tier");part++;frame=0;}
 }



 String code="";int phase=0;
 int serialSlot(Bell b,int id){for(int i=0;i<36;i++)if(id(b.p.getInventory().getItem(i))==id)return i;return -1;}
 void identity(Bell b){
  var s=b.s;var a=s.book;var p=b.p;when=b.tick+12;
  switch(phase++){
   case 0->{b.start(0,false);check(b.stow(99),"stamp");check(b.tidy(),"rotate");var l=s.cargo.get(0);code=l.mark().serial();check(l.id()==99&&code.length()==36,"uuid");check(b.handle("safe",l.key(),0,0,0).startsWith("✓"),"secure");b.finish(false,"死亡");check(b.safeMark(0).serial().equals(code),"failure retain");}
   case 1->{check(b.handle("safeOut",0,0,0,0).startsWith("✓"),"restore");check(b.readMark(p.getInventory().getItem(serialSlot(b,99))).serial().equals(code),"restore uuid");b.start(0,true);var v=s.cargo.get(0);check(v.mark().serial().equals(code),"carry again");b.handle("unpack",v.key(),0,0,0);var pile=s.piles.get(0);check(b.handle("take",-pile.key()-1,0,0,0).startsWith("✓"),"pickup");check(s.cargo.get(0).mark().serial().equals(code),"pickup uuid");b.finish(true,"测试");}
   case 2->{
    check(!s.gallery[99],"old valuables do not count");check(b.readMark(p.getInventory().getItem(serialSlot(b,99))).serial().equals(code),"same mark extract");a.done.add("m02");b.aptVisit(0);
    check(b.aptTransfer(0,serialSlot(b,99)).isEmpty(),"put");check(b.readMark(b.aptRead(0)).serial().equals(code),"display id");
    for(int i=0;i<36;i++)p.getInventory().setItem(i,new ItemStack(Items.COBBLESTONE,64));
    check(!b.aptTransfer(0,-1).isEmpty()&&b.homeExhibits()==1,"full reject");
    p.getInventory().clearContent();check(b.aptTransfer(0,-1).isEmpty(),"back");check(b.readMark(p.getInventory().getItem(serialSlot(b,99))).serial().equals(code)&&b.homeExhibits()==0,"one original");
    b.apartmentReturn();p.getInventory().clearContent();
   }
   case 3->{
    for(Quest q:stories){
     int t=q.target(),n=q.amount(),exit=-1,value=0;
     s.champ=new boolean[4];s.eventDone=new boolean[6];s.searched.clear();s.carried.clear();
     var net=new HashMap<String,Integer>();boolean special=false;s.op=-1;
     s.streak=s.kills=s.road=s.taken=s.task=0;s.elapsed=7000;s.route=0;s.exit=2;s.used=false;
     Arrays.fill(s.gallery,false);a.visits.clear();
     switch(q.goal()){
      case "visit","guard"->a.visits.add(q.id());
      case "search"->{for(int i=0;i<n;i++)s.searched.add(i);}
      case "loose"->s.taken=n;
      case "event"->s.eventDone[t]=true;
      case "bus"->s.used=true;
      case "boss"->s.champ[t]=true;
      case "exit"->exit=t;
      case "kill"->s.kills=n;
      case "value"->value=n;
      case "road"->s.road=n;
      case "collect"->{for(int i=0;i<n;i++)s.gallery[i]=true;}
      case "operation"->{special=true;s.op=t;}
      case "group"->{net.put(""+(12*t),n);s.carried.put(""+(12*t),n);check(!b.met(q,net,value,special,exit),"old "+q.id());s.carried.clear();}
      case "route"->{s.route=t;exit=s.exit;}
      case "quiet"->s.kills=0;
      case "streak"->s.streak=n;
      case "speed"->s.elapsed=n*20;
      case "later"->s.elapsed=24000-n*20;
      case "campus"->s.task=n;
     }
     check(b.met(q,net,value,special,exit),"goal "+q.id());a.done.add(q.id());
    }
    s.caseTier=0;s.op=-1;s.road=0;s.elapsed=0;s.streak=0;Arrays.fill(s.seals,1);Arrays.fill(s.gallery,false);
    b.advanceCase();check(s.caseTier==2,"no fake joint");b.start(1,false);s.searched.addAll(List.of(100,101,102));s.taken=1;check(b.stow(116),"valuable");b.finish(true,"联合测试");
    check(s.caseTier==3&&a.done.contains("joint"),"real joint");b.initSafe();check(s.caseTier==3,"case locked");
    b.openPost("f1_05");when=b.tick+9;
   }
   case 4->{b.post=null;check(stories.length==180,"all");tell("FINISH "+count);done=true;}
  }
 }



 void flightCase(Bell b){
  var s=b.s;var p=b.p;var a=s.book;when=b.tick+13;
  switch(phase++){
  case 0->{s.mode=0;b.start(2,false);a.wing=true;a.sighting=true;var r=map.rooms[3];b.go(new Pin(r.x(),119,r.z()+92,"test",""),180);
   p.setNoGravity(true);p.setInvulnerableTime(3000);b.cmd("title @s clear");b.dragonFlight();
   check(!b.flightParts.isEmpty()&&b.flightParts.size()<=65,"spawn "+b.flightParts.size());when=b.tick+110;
  }
  case 1,3,5->{
   check(!b.flightParts.isEmpty(),"alive");
   var r=map.rooms[3];double angle=b.flightStart+(s.elapsed+4)*.0083;double x=r.x()+.5+45*Math.cos(angle),y=144+3*Math.sin(2*angle+.35)-2*Math.sin(angle),z=r.z()+24.5+74*Math.sin(angle);
   double ax=x+23,az=z+24;if(phase==4){ax=x-33;az=z+10;}
   double h=phase==6?153:124;
   p.teleportTo(b.w,ax,h,az,Set.of(),(float)Math.toDegrees(Math.atan2(-(x-ax),z-az)),(float)-Math.toDegrees(Math.atan2(y-h-1.62,Math.hypot(ax-x,az-z))),false);
   p.setNoGravity(true);p.setDeltaMovement(0,0,0);when=b.tick+7;
  }
  case 2,4,6->{shots=1;when=b.tick+25;}
  case 7->{p.setNoGravity(false);b.finish(false,"迭代试验");check(b.flightParts.size()==0,"despawn");b.cmd("title @s clear");
    a.done.addAll(List.of("m01","m02","m08","m16","m24"));for(int i=0;i<4;i++)b.aptVisit(i);
    for(int i=12;i<16;i++){p.getInventory().setItem(6,prize(118+(i-12),1));b.aptTransfer(i,6);}
    b.cmd("title @s clear");when=b.tick+250;}
  case 8->{shots=1;when=b.tick+14;}
  case 9->{b.aptVisit(2);when=b.tick+30;}
  case 10->{shots=1;when=b.tick+14;}
  case 11->{b.apartmentReturn();b.openPost("f0_01");when=b.tick+12;}
  case 12->{shots=1;when=b.tick+11;}
  case 13->{b.post=null;when=b.tick+10;}
  case 14->{a.done.remove("m08");a.pending.add("m08");b.openPost("m08");when=b.tick+12;}
  case 15->{shots=1;when=b.tick+9;}
  default->{b.post=null;tell("FINISH "+count);done=true;}
  }
 }



 volatile int frameIndex=-1;int written=-1;int startTime;
 void capture(Minecraft c){
  if(c.player==null||c.level==null)return;
  if(!c.gui.hud.isHidden())c.gui.hud.toggle();
  c.gui.toastManager().clear();
  int n=frameIndex;if(n<0||n==written)return;
  written=n;Screenshot.grab(new java.io.File("."),String.format(Locale.ROOT,"jl%04d.png",n),c.gameRenderer.mainRenderTarget(),1,msg->{});
 }
 void movie(Bell b){
  var p=b.p;var a=b.s.book;var r=map.rooms[3];
  if(phase==0){
   b.start(2,false);a.wing=true;a.sighting=true;p.setNoGravity(true);b.go(new Pin(r.x(),154,r.z()+91,"",""),180);p.setInvulnerableTime(2000);
   b.cmd("title @s clear");b.dragonFlight();startTime=b.tick+88;phase=1;
  }
  int k=b.tick-startTime;
  if(k<174){
   double az=b.flightStart+(b.s.elapsed-12)*.0083;
   double x=r.x()+.5+45*Math.cos(az),z=r.z()+24.5+74*Math.sin(az);
   double turn=Math.atan2(-45*Math.sin(az),74*Math.cos(az))+.90+k*.007;
   double ax=x+Math.sin(turn)*29,az0=z+Math.cos(turn)*29;double h=154+5*Math.cos(k*.025);
   p.teleportTo(b.w,ax,h,az0,Set.of(),(float)Math.toDegrees(Math.atan2(-(x-ax),z-az0)),(float)-Math.toDegrees(Math.atan2(143-h-1.62,Math.hypot(ax-x,az0-z))),false);
   p.setNoGravity(true);p.setDeltaMovement(0,0,0);frameIndex=k;
  }else if(k==174){frameIndex=-1;p.setNoGravity(false);b.finish(false,"校内拍摄");b.cmd("title @s clear");}
  else if(k==186){a.done.addAll(List.of("m01","m02","m08","m16","m24"));for(int i=0;i<4;i++)b.aptVisit(i);for(int i=12;i<16;i++){p.getInventory().setItem(6,prize(118+(i-12),1));b.aptTransfer(i,6);}}
  else if(k==221)frameIndex=501;
  else if(k==231){b.aptVisit(2);b.aptRefit(2,0);}
  else if(k==250)frameIndex=502;
  else if(k==258){b.aptVisit(1);}
  else if(k==279)frameIndex=503;
  else if(k==284){b.aptVisit(0);}
  else if(k==303)frameIndex=504;
  else if(k==306){b.apartmentReturn();b.openPost("f0_01");}
  else if(k==325)frameIndex=505;
  else if(k==328)b.post=null;
  else if(k==337){a.done.remove("m08");a.pending.add("m08");b.openPost("m08");}
  else if(k==356)frameIndex=506;
  else if(k==360)b.post=null;
  else if(k==369)b.go(new Pin(0,34,205,"",""),180);
  else if(k==394)frameIndex=507;
  else if(k>425){tell("FINISH movie "+written);done=true;}
 }


}