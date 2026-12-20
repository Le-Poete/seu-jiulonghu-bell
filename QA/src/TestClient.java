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
  if(delayedShot>0&&--delayedShot==0)shots=1;
  if((qa.equals("survey")||qa.equals("vaultWorld")||qa.equals("vaultResume"))&&c.player!=null&&!c.gui.hud.isHidden())c.gui.hud.toggle();
  if(qa.equals("movie"))capture(c);if(shots>0){shots--;tell("screen "+c.gui.screen());Screenshot.grab(c,false);}
  if(done||ticks>13000||world==0&&ticks>2100){if(c.level!=null)c.disconnectWithSavingScreen();c.stop();}
 }
 void check(boolean q,String name){if(!q)throw new AssertionError(name);tell("OK "+name);count++;}
 void play(PlayerTickEvent.Post ev){
  Bell b=Bell.instance;if(b==null||ev.getEntity()!=b.p||b.s==null||done||b.tick<when)return;
  try{if(qa.equals("vaultCheck")||qa.equals("vaultResume"))vaultChecks(b);else if(qa.equals("vaultWorld"))vaultWorld(b);else if(qa.startsWith("token"))tokens(b);else if(qa.equals("survey"))survey(b);else if(qa.equals("labResume"))labResume(b);else if(qa.equals("lab"))lab(b);else if(qa.equals("movie"))movie(b);else if(qa.equals("flight"))flightCase(b);else if(qa.equals("identity"))identity(b);else if(qa.equals("volume"))volume(b);else if(qa.equals("resume"))full(b);else activity(b);}catch(Throwable ex){tell("FAIL step="+step);ex.printStackTrace();done=true;}
 }
 void activity(Bell b){
  var p=b.p;var s=b.s;var a=s.book;int t=b.tick;
  when=t+15;
  switch(step++){
  case 0->{check(s.schema==21,"schema");check(prizes.length==485,"318 original + 167 new IDs");b.medalTick();check(b.honored.size()>=10,"native advancements "+b.honored.size());b.open(0);}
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



 // Lab QA uses a separate client and a fresh world. Finish "lab", reopen the same save with "labResume".
 int computer;
 void desk(Bell b,int slot){
  Pin a=CampusLab.pin(slot);
  b.p.teleportTo(b.w,a.x()+.5,a.y()-.94,a.z()+2.17,Set.of(),180f,14f,false);
  b.p.setInvulnerableTime(200);
 }
 boolean marked(Bell b,int i){
  var a=b.server.getAdvancements().get(key("seuraid:millennium/a0"+i));
  if(a==null)throw new AssertionError("Missing advancement "+i);
  return b.p.getAdvancements().getOrStartProgress(a).isDone();
 }
 void lab(Bell b){
  var r=b.s.lab;var s=b.s;int t=b.tick;when=t+14;
  switch(step++){
   case 0->{
    check(CampusLab.sites.length==67&&CampusLab.rooms.size()==35,"desk manifest");
    check(!marked(b,0)&&!marked(b,2),"hidden at start");
    var legacy=gson.toJsonTree(s).getAsJsonObject();legacy.remove("lab");
    check(gson.fromJson(legacy,State.class).lab.target==-1,"2.0 defaults");
    b.open(0);b.press(0,13);
   }
   case 1->{check(b.p.containerMenu.getSlot(4).getItem().getHoverName().getString().contains("第一张"),"panel");shots=1;}
   case 2->{
    b.start(0,false);check(s.active&&r.disks.size()==16,"sixteen laptops");
    check(r.disks.keySet().stream().filter(j->CampusLab.sites[j-CampusLab.OFFSET].dorm()).count()==4,"four dorm rooms");
    check(r.disks.keySet().stream().map(j->CampusLab.pin(j).name()).distinct().count()==16,"one per room");
    b.press(0,13);check(s.stopTarget==102 && b.target().equals(b.lab.nearest()),"navigation");
    computer=r.disks.keySet().stream().filter(j->CampusLab.sites[j-CampusLab.OFFSET].desk()).findFirst().orElseThrow();
    // Fixed credit for repeatable save/reload assertions.
    r.cards.remove(computer);r.disks.get(computer)[1]=282;
    desk(b,computer);when=t+45;
   }
   case 3->{
    b.syncSites();check(b.lab.exists(computer),"dorm spawn "+computer);
    check(b.w.getBlockState(CampusLab.pin(computer).pos()).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT),"lit");
    tell("looking "+b.looking());shots=1;b.search(computer);when=t+9;
   }
   case 4->{check(b.searchLeft>0 && !s.searched.contains(computer),"search delay");b.closePack();check(b.inspect<0,"cancel");when=t+20;}
   case 5->{check(!s.searched.contains(computer),"cancel does not consume");shots=1;when=t+8;}
   case 6->{b.search(computer);when=t+42;}
   case 7->{
    check(b.browse!=null && b.sheet.offers().size()>=2 && s.searched.size()==1,"desktop offers");
    check(!b.w.getBlockState(CampusLab.pin(computer).pos()).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT),"sleep");
    shots=1;
   }
   case 8->{
    check(b.handle("take",1,0,0,0).startsWith("✓")&&b.count(282)==1,"take credit");
    check(!b.protect(282)&&b.handle("safe",s.cargo.getFirst().key(),0,0,0).contains("不能保护"),"credit at risk");
    check(r.disks.get(computer)[1]==-1,"item removed durably");
    b.closePack();b.search(computer);check(b.browse.getItem(1).isEmpty() && s.searched.size()==1,"no reroll");
    b.closePack();b.save();tell("FINISH "+count);done=true;
   }
  }
 }
 void labResume(Bell b){
  var r=b.s.lab;var s=b.s;var p=b.p;int t=b.tick;when=t+16;
  switch(step++){
   case 0->{
    check(s.active && r.disks.size()==16 && b.count(282)==1 && s.searched.size()==1,"resumed active");
    computer=s.searched.iterator().next();
    b.syncSites();b.search(computer);
    check(b.browse!=null && b.browse.getItem(1).isEmpty() && !b.browse.getItem(0).isEmpty(),"only remaining files");
    check(b.handle("take",0,0,0,0).startsWith("✓"),"download application");
    b.closePack();b.finish(true,"带回第一张额度卡");
    check(s.gallery[282] && b.count(282)==1 && r.charge==0,"extract credit");
    b.sell(true,true);check(b.count(282)==1,"bulk sale safe");
    b.start();check(!s.active && b.count(282)==1,"cannot redeploy with API");
    b.open(65);b.press(65,12);
    check(b.count(282)==0 && r.charge==8 && r.target==0,"deposit exactly once");
    b.press(65,12);check(r.charge==8,"no double deposit");
    check(!marked(b,0),"locked before Riemann");
   }
   case 1->{
    shots=1;
    int old=r.work;b.lab.second();check(r.work==old+2,"base speed");
    b.grant(prize(290,1));b.press(65,15);
    check(r.gpu==1 && b.count(290)==0,"install GPU");
    old=r.work;b.lab.second();check(r.work==old+3,"GPU speed");
   }
   case 2->{
    p.closeContainer();b.start(1,true);check(s.active,"second raid");
    check(s.searched.isEmpty()&&r.disks.values().stream().allMatch(x->x[0]>=284),"refill");
    computer=r.disks.keySet().stream().filter(j->!CampusLab.sites[j-CampusLab.OFFSET].dorm()).findFirst().orElseThrow();
    desk(b,computer);when=t+45;
   }
   case 3->{
    b.syncSites();check(b.lab.exists(computer),"teaching spawn");shots=1;
    r.work=177;int n=r.charge;b.lab.second();
    check(r.done[0]==1 && r.charge==n-1,"in raid research");
    check(b.stow(283),"carry high tier credit");
   }
   case 4->{
    b.finish(false,"测试未撤离");check(!s.gallery[283]&&b.count(283)==0&&r.done[0]==1,"lose carried credit only");
    for(int i=0;i<310;i++)b.lab.second();
    check(r.total()==2 && r.charge==2&&r.target==-1,"unlock 2/7 + overflow");
    check(marked(b,0)&&marked(b,1)&&marked(b,2)&&!marked(b,3)&&!marked(b,8),"bread auto-award");
    b.open(65);
   }
   case 5->{
    b.press(65,31);for(int i=0;i<125;i++)b.lab.second();
    check(r.done[3]==2 && r.charge==0 && r.target==3,"empty credit pause");
    b.grant(prize(283,3));for(int i=0;i<3;i++)b.press(65,13);
    check(r.charge==60,"buffer");
    b.grant(prize(280,1));b.press(65,10);check(b.count(280)==1,"full buffer leaves item");
    b.press(65,30);check(r.target==2&&r.done[3]==2,"switch safely");shots=1;
   }
   case 6->{
    for(int i=2;i<7;i++){
     if(r.charge<CampusLab.COST[i]){
      b.grant(prize(283,2));b.press(65,13);b.press(65,13);
     }
     b.press(65,28+i);
     for(int j=0;j<CampusLab.COST[i]*60;j++)b.lab.second();
     check(marked(b,i+1)&&r.solved(i)&&r.total()==i+1,"topic "+i);
    }
    check(marked(b,8)&&r.finale && s.gallery[291] && s.mail.contains(291),"seven solved");
    p.closeContainer();b.mailbox();b.mailbox();b.lab.award();
    check(b.count(291)==1&&s.mail.isEmpty(),"single delivery");
    b.sell(true,true);check(b.count(291)==1,"medal protected");
    b.lab.press(10);int money=s.cash;
    for(int j=0;j<60;j++)b.lab.second();
    b.lab.press(42);b.lab.press(42);
    check(s.cash==money+90,"one payout");
    when=t+67;
   }
   case 7->{check(r.celebrated,"safe finale");shots=1;}
   case 8->{b.open(65);}
   case 9->{shots=1;}
   case 10->{p.closeContainer();b.save();tell("FINISH "+count);done=true;}
  }
 }

 void survey(Bell b){
  int i=step++,offset=CampusLab.OFFSET;var r=b.s.lab;
  when=b.tick+3;
  if(i==0){
   b.start(0,false);r.disks.clear();
   for(int j=0;j<CampusLab.sites.length;j++)r.disks.put(offset+j,new int[]{287,281,290});
   computer=offset+13;desk(b,computer);when=b.tick+70;return;
  }
  if(i==1){shots=1;when=b.tick+10;return;}
  if(i==2){computer=offset+5;desk(b,computer);when=b.tick+55;return;}
  if(i==3){shots=1;when=b.tick+10;return;}
  if(i==4){b.search(computer);when=b.tick+42;return;}
  if(i==5){shots=1;when=b.tick+10;return;}
  if(i==6)b.closePack();
  int j=i-6;
  if(j<CampusLab.sites.length){
   computer=offset+j;var pin=CampusLab.pin(computer);desk(b,computer);
   var pos=pin.pos();b.w.getChunkAt(pos);b.syncSites();
   var front=pos.south();
   check(b.lab.exists(computer)&& !b.w.isEmptyBlock(pos.below()) &&
    b.w.getBlockState(front).getCollisionShape(b.w,front).isEmpty(),
    "site "+j+" "+pin.name()+" "+b.w.getBlockState(pos.below())+" front "+b.w.getBlockState(front));
   var old=r.disks.remove(computer);b.syncSites();
   check(b.w.isEmptyBlock(pos),"remove stale "+j);r.disks.put(computer,old);return;
  }
  b.finish(false,"巡查完毕");tell("FINISH "+count);done=true;
 }

 ItemStack credit(Bell b,int n){
  return b.recordItem(TokenCurve.tier(n),new Mark(UUID.randomUUID().toString(),"测试",b.s.round,n));
 }
 void tokens(Bell b){
  int t=b.tick;when=t+15;
  var r=b.s.lab;var s=b.s;var inv=b.p.getInventory();
  if(qa.equals("tokenReload")){
   check(!s.active && r.remainder==1234567 && r.charge==23 && r.target==0,"reopen exact balance");
   check(CampusLab.tokens(inv.getItem(9))==7654321,"physical card persists");
   b.open(65);b.press(65,54);
   check(r.balance()==100888888 && inv.getItem(9).isEmpty(),"spend physical card after reopen");
   tell("FINISH "+count);done=true;return;
  }
  if(qa.equals("tokens")){
   switch(step++){
    case 0->{
     b.start(0,false);
     check(r.disks.size()==16,"normal roll");
     for(var e:r.disks.entrySet()){
      Mark m=r.cards.get(e.getKey());int k=e.getValue()[1];
      if(k<0 && m!=null || k>=0 && (m==null || TokenCurve.tier(m.tokens())!=k))throw new AssertionError("tier");
     }
     check(!r.cards.isEmpty(),"generated credit records "+r.cards.size());
     computer=r.cards.keySet().iterator().next();desk(b,computer);when=t+54;
    }
    case 1->{
     b.syncSites();b.search(computer);when=t+45;
    }
    case 2->{
     Mark m=r.cards.get(computer);int n=m.tokens();
     check(CampusLab.tokens(b.browse.getItem(1))==n && b.sheet.offers().size()>=2,"amount generated "+n);
     check(b.readMark(b.browse.getItem(1)).equals(m),"serial and amount");
     shots=1;
    }
    case 3->{
     b.closePack();b.search(computer);check(b.readMark(b.browse.getItem(1)).equals(r.cards.get(computer)),"no reroll");
     b.closePack();b.save();tell("FINISH "+count);done=true;
    }
   }return;
  }
  switch(step++){
   case 0->{
    check(s.active && s.searched.size()==1,"reopened raid");
    computer=s.searched.iterator().next();
    Mark m=r.cards.get(computer);int n=m.tokens(),k=TokenCurve.tier(n);
    b.syncSites();b.search(computer);check(b.readMark(b.browse.getItem(1)).equals(m),"unchanged amount "+n);
    check(b.handle("take",1,0,0,0).startsWith("✓") && !r.cards.containsKey(computer) && r.disks.get(computer)[1]==-1,"debit exactly once");
    check(b.tidy() && s.cargo.getFirst().mark().equals(m),"tidy");
    check(b.handle("unpack",s.cargo.getFirst().key(),0,0,0).startsWith("✓") && s.piles.getFirst().mark().equals(m),"drop on floor");
    int key=-s.piles.getFirst().key()-1;
    check(b.handle("take",key,0,0,0).startsWith("✓") && s.cargo.getFirst().mark().equals(m),"pick back up");
    check(!b.protect(k) && b.apiValue(k)==TokenCurve.price(n),"at risk and exact sell value");
    b.closePack();b.finish(true,"测试撤离");
    check(s.report.startsWith("带出 "+TokenCurve.price(n)+"  ") && b.count(k)==1,"matching extraction value");
    int slot=-1;for(int j=0;j<36;j++)if(id(inv.getItem(j))==k)slot=j;
    check(slot>=0 && CampusLab.tokens(inv.getItem(slot))==n && b.readMark(inv.getItem(slot)).equals(m),"physical NBT");
    int cash=s.cash;b.press(2,slot<9?slot+81:slot+45);
    check(b.count(k)==0 && s.cash==cash+TokenCurve.price(n),"sell specific card");b.queue=-1;
    inv.setItem(9,credit(b,7654321));inv.setItem(10,credit(b,10000));inv.setItem(11,credit(b,3990000));b.open(65);
   }
   case 1->{
    b.press(65,10);
    check(r.balance()==10000 && inv.getItem(10).isEmpty() && CampusLab.tokens(inv.getItem(9))==7654321,"smallest of same color");
    b.lab.second();check(r.work==0 && r.charge==0,"no free work");
    b.press(65,56);check(r.balance()==4000000 && inv.getItem(11).isEmpty(),"fractional point accumulated");
    r.work=178;b.lab.second();check(r.balance()==0 && r.done[0]==1,"spend one point");
    inv.setItem(12,credit(b,100000000));inv.setItem(13,credit(b,100000000));inv.setItem(14,credit(b,50000000));
    b.press(65,57);b.press(65,58);b.press(65,59);
    check(r.charge==50 && CampusLab.tokens(inv.getItem(14))==50000000,"capacity and overflow protection");
    check(CampusLab.price(inv.getItem(14))==813 && TokenCurve.price(100000000)==1625,"price rounding");
    check(CampusLab.tokens(prize(280,1))==4000000 && CampusLab.tokens(prize(281,1))==12000000 && CampusLab.tokens(prize(282,1))==32000000 && CampusLab.tokens(prize(283,1))==80000000,"2.1 cards");
    r.charge=0;r.work=0;
    inv.setItem(15,credit(b,93234567));b.press(65,60);
    check(r.charge==23 && r.remainder==1234567,"exact balance");
    b.p.closeContainer();b.save();tell("FINISH "+count);done=true;
   }
  }
 }

 void visitVault(Bell b,int key){
  var a=Vaults.site(key);var d=a.dir();
  double distance=Vaults.tall(a.type())?2.35:2.04;
  double ax=a.x()+.5+d.getStepX()*distance+d.getStepZ()*.20,az=a.z()+.5+d.getStepZ()*distance-d.getStepX()*.20;
  double h=65.04,y=a.y()+(Vaults.tall(a.type())?.86:.31);
  b.p.teleportTo(b.w,ax,h,az,Set.of(),(float)Math.toDegrees(Math.atan2(ax-a.x()-.5,a.z()+.5-az)),(float)-Math.toDegrees(Math.atan2(y-h-1.62,distance)),false);
  b.p.setInvulnerableTime(500);b.w.getChunkAt(a.pin().pos());b.syncSites();
 }
 int[] showcase={3,58,83,88,100};
 void vaultWorld(Bell b){
  var g=b.vaults;var s=b.s;int t=b.tick;when=t+12;
  if(step==0){
   s.mode=0;b.start(0,false);
   check(s.active&&s.vaults.placed.size()>=43,"vault raid");
   for(int i=0;i<showcase.length;i++)s.vaults.placed.put(Vaults.BASE+showcase[i],Vaults.generate(i,b.random));
  }
  int i=step/6;
  if(i==5){b.finish(false,"展览结束");tell("FINISH "+count);done=true;return;}
  int key=Vaults.BASE+showcase[i];
  switch(step++%6){
   case 0->{visitVault(b,key);when=t+55;}
   case 1->{
    check(g.exists(key),"present "+i+" "+b.looking());
    var q=Vaults.site(key).pin().pos();
    if(Vaults.tall(i))check(b.w.getBlockState(q.above()).is(VAULT_TOP.get()),"upper "+i);
    check(b.w.getBlockState(q).getValue(Vaults.STAGE)==0,"closed "+i);
    shots=1;
   }
   case 2->{g.begin(key,false);check(g.opening==key && b.inspectTime==Vaults.TIME[i],"opening "+i);when=t+Vaults.TIME[i]/2;}
   case 3->{check(g.frame==1,"midway "+i);when=t+Vaults.TIME[i]/2+12;}
   case 4->{
    check(b.browse!=null && b.boxId==key && s.searched.contains(key),"unlocked "+i);
    check(b.sheet.offers().size()>=1 && b.sheet.origin().equals(Vaults.NAMES[i]),"loot "+i);
    if(i==4)check(b.sheet.offers().getFirst().id()==311,"photograph");
    shots=1;
   }
   case 5->{b.closePack();check(b.w.getBlockState(Vaults.site(key).pin().pos()).getValue(Vaults.STAGE)==3,"open "+i);when=t+24;delayedShot=9;}
  }
 }
 volatile int delayedShot;

 void vaultChecks(Bell b){
  var v=b.vaults;var r=b.s.vaults;var s=b.s;int t=b.tick;when=t+3;
  if(qa.equals("vaultResume")){
   if(step==0){
    check(s.active && s.cargo.size()==1 && s.cargo.getFirst().id()==317 && s.cargo.getFirst().mark().round()==s.round,"resume sealed");
    int stored=Vaults.BASE+88;check(r.placed.get(stored).packed,"only one manifest");
    int prev=Vaults.BASE+3;visitVault(b,prev);
    check(s.searched.contains(prev) && r.placed.get(prev).loot[0]==-1,"resume search empty slot");
    b.search(prev);check(b.browse.getItem(0).isEmpty(),"empty after re-open");b.closePack();
    visitVault(b,stored);check(!v.exists(stored),"no duplicate physical crate");
    // Simulate a full equipment return. The raid guard drops unauthorized main-inventory stacks.
    var receipt=b.p.getPersistentData().getCompoundOrEmpty(BAR16);
    for(int i=0;i<27;i++)b.hold16(receipt,new ItemStack(Items.COBBLESTONE,64));
    b.p.getPersistentData().put(BAR16,receipt);
    for(int i=0;i<9;i++)if(b.p.getInventory().getItem(i).isEmpty())b.p.getInventory().setItem(i,new ItemStack(Items.COBBLESTONE,64));
    b.finish(true,"整箱上交");check(!s.active && r.packedOut==1 && b.count(317)==0 && !s.gallery[317],"unseal at extraction");
    check(s.gallery[310]&&s.gallery[315] && r.delivery.size()>=2,"mail overflow gallery");
    check(b.s.report.startsWith("带出 "+(prizes[310].price()+prizes[315].price()+prizes[306].price())+"  "),"net counts overflow once");
    b.p.getInventory().clearContent();b.mailbox();b.mailbox();
    check(r.delivery.isEmpty() && b.count(310)==1 && b.count(315)==1 && b.count(306)==1,"one delivery");
    b.s.book.done.add("m02");b.aptVisit(0);b.apartmentReturn();
    b.p.getInventory().clearContent();
    b.start(3,true);check(s.active && s.searched.isEmpty(),"clean new round");
    r.placed.put(stored,Vaults.generate(3,b.random));visitVault(b,stored);v.begin(stored,true);
    check(b.count(317)==1,"second seal");b.finish(false,"失败");
    check(b.count(317)==0&&r.packedOut==1&&r.delivery.isEmpty(),"failed raid drops crate");
    b.p.getInventory().clearContent();b.aptVisit(0);
    if(b.homeStage()<1)b.apartmentAction(10);
    b.aptVisit(0);check(b.inApartment(),"showcase room");
    b.p.getInventory().setItem(8,b.recordItem(313,b.stamp(313)));check(b.aptTransfer(0,8).isEmpty(),"put mini on plinth");
    var q=aptPoint(0,true);
    b.p.teleportTo(b.w,q.getX()+.5,34.02,q.getZ()+2.45,Set.of(),180,6,false);
    b.aptRefresh();when=t+85;step++;return;
   }
   if(step==1){
    check(v.stageAt[0]==3,"miniature opens");
    int n=0;
    for(var e:b.w.getAllEntities())if(e.entityTags().contains("jl.apt.item.0.313")&&e instanceof net.minecraft.world.entity.Display.BlockDisplay){
     var data=net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING,b.w.registryAccess());
     e.saveWithoutId(data);
     var actual=net.minecraft.world.level.block.state.BlockState.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE,data.buildResult().get("block_state")).getOrThrow();
     check(actual.is(VAULTS.get(1).get())&&actual.getValue(Vaults.STAGE)==3,"display shows open strongbox");n++;
    }
    check(n==1,"one 3D miniature");shots=1;step++;when=t+13;return;
   }
   if(step==2){
    b.go(new Pin(40,34,215,"公寓",""),0);step++;when=t+27;return;
   }
   check(v.stageAt[0]==0,"miniature closes");
   check(b.aptTransfer(0,-1).isEmpty()&&b.count(313)==1,"take miniature");
   check(b.sell(true,true)==0 && b.count(313)==1,"mini kept on bulk sale");
   for(int id=312;id<317;id++)s.gallery[id]=true;
   b.nextMedal=0;v.honors();check(b.honored.contains("found/miniatures"),"native miniature award");
   Random sample=new Random(22013L);
   Set<Integer> drops=new TreeSet<>();
   for(int type=0;type<5;type++){
    int models=0;int[] owners=new int[6];
    for(int i=0;i<10000;i++){
     var box=Vaults.generate(type,sample);int size=box.loot.length;
     if(size==0||Arrays.stream(box.loot).distinct().count()!=size)throw new AssertionError("empty / repeated");
     int lo=new int[]{292,296,300,306,311}[type],hi=new int[]{295,299,305,310,311}[type];
     if(box.loot[0]<lo||box.loot[0]>hi)throw new AssertionError("signature");
     if(type==2){if(box.loot[0]!=300+box.owner)throw new AssertionError("owner");owners[box.owner]++;}
     var pieces=new ArrayList<Piece>();
     for(int id:box.loot){
      if(id>=292)drops.add(id);
      if(Vaults.miniature(id)){if(id!=312+type)throw new AssertionError("wrong model");models++;}
      pieces.add(new Piece(pieces.size()+1,id,0,0,0));
     }
     if(type<=1 && new Layout(type==0?3:4,type==0?3:5,pieces).solve()==null)throw new AssertionError("layout");
    }
    check(Math.abs(models-10*Vaults.MINI_PER_MILLE[type])<160,"10000 "+Vaults.IDS[type]+" mini="+models+(type==2?" owners="+Arrays.toString(owners):""));
   }
   check(drops.size()==25 && !drops.contains(317),"25 finds and no sealed credential");
   tell("FINISH "+count);done=true;return;
  }
  if(step==0){
   b.p.getInventory().clearContent();s.mode=0;b.start(1,false);
   check(s.active&&s.gallery.length==prizes.length,"full item registry");
   check(b.lab.nearest()!=null&&v.nearest()!=null,"combined navigation");
   int[] n=new int[5];for(int key:r.placed.keySet())n[Vaults.site(key).type()]++;
   check(n[0]>=25&&n[0]<=35&&n[1]>=8&&n[1]<=12&&n[2]==5&&n[3]==5&&n[4]<=1,"roll "+Arrays.toString(n));
   b.press(0,25);check(s.stopTarget==Vaults.TRACK && b.target().equals(v.nearest()),"navigate");
   r.placed.clear();for(int i=0;i<Vaults.sites.length;i++)r.placed.put(Vaults.BASE+i,Vaults.generate(Vaults.sites[i].type(),b.random));
   step++;return;
  }
  int index=step++-1;
  if(index<Vaults.sites.length){
   int k=Vaults.BASE+index;var p=Vaults.site(k);
   visitVault(b,k);check(v.exists(k),"present "+index);
   var pos=p.pin().pos();var front=pos.relative(p.dir());
   check(!b.w.isEmptyBlock(pos.below())&&b.w.getBlockState(front).getCollisionShape(b.w,front).isEmpty(),"front "+index);
   v.remove(k);check(b.w.isEmptyBlock(pos)&&(!Vaults.tall(p.type())||b.w.isEmptyBlock(pos.above())),"clean "+index);
   return;
  }
  int i=index-Vaults.sites.length,prev=Vaults.BASE+3,k=Vaults.BASE+88;
  switch(i){
   case 0->{
    s.cargo.clear();visitVault(b,prev);
    v.begin(prev,false);check(b.inspect==prev,"begin");when=t+33;
   }
   case 1->{
    check(v.frame==1,"unlatched");b.go(map.ends[s.origin],0);when=t+5;
   }
   case 2->{
    check(v.opening==-1&&!s.searched.contains(prev),"cancel on distance");visitVault(b,prev);
    b.search(prev);when=t+85;
   }
   case 3->{
    check(s.searched.contains(prev)&&b.browse!=null,"open after cancellation");
    check(b.handle("take",0,0,0,0).startsWith("✓") && r.placed.get(prev).loot[0]<0,"remove from manifest");
    b.closePack();b.search(prev);check(b.browse.getItem(0).isEmpty(),"no duplicate");b.closePack();
    s.cargo.clear();b.stow(20);visitVault(b,k);r.placed.get(k).loot=new int[]{310,315,306};v.begin(k,true);
    check(v.exists(k)&&b.count(317)==0,"reject without 3x3 space");s.cargo.clear();
    v.begin(k,true);check(b.count(317)==1&&!v.exists(k)&&b.areaUsed()==9,"3x3 packed");
    check(!b.protect(317)&&!b.protect(312),"protection denied");
    var a=s.cargo.getFirst();check(b.handle("unpack",a.key(),0,0,0).startsWith("✓"),"drop sealed box");
    var f=s.piles.getFirst();check(b.handle("take",-f.key()-1,0,0,0).startsWith("✓")&&s.cargo.getFirst().mark().equals(a.mark()),"pick up intact");
    b.save();tell("FINISH "+count);done=true;
   }
  }
 }
}
