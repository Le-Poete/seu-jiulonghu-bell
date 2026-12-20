package seu;

import java.util.*;
import static seu.Bell.*;
import static seu.StudioScene.*;
import seu.StudioLedger.Entry;

/** A publication is pinned for a full raid. No mutable player state lives in the editing ledger. */
final class StudioCampaign {
    static final int TRACK=104;
    static final class Progress {
        Set<String> done=new LinkedHashSet<>(),honors=new LinkedHashSet<>();
        List<Entry> pinned=new ArrayList<>();
        Set<String> rolled=new HashSet<>(),visited=new HashSet<>(),searched=new HashSet<>(),taken=new HashSet<>();
        String guide="";
        int round=-1;
    }
    static boolean collectible(Entry e){
        return e.item()>=0&&e.item()<=Collections31.LAST_RELIC&&e.item()!=Vaults.SEALED&&e.item()!=32&&e.item()!=CampusLab.MEDAL
                &&(e.item()<118||e.item()>123);
    }
    static boolean legal(Entry e){
        return collectible(e)||"decor".equals(e.kind());
    }
    static String objective(Entry a){
        return switch(a.goal()){
            case "visit"->"到达标记地点";
            case "search"->"搜查指定点位";
            case "take"->"从指定点取走"+prizes[a.item()].name();
            case "extract"->"从指定点带出"+prizes[a.item()].name();
            default->"场景布置";
        };
    }
    static boolean satisfied(Entry e,boolean visit,boolean searched,boolean taken,boolean has){
        return switch(e.goal()){
            case "visit"->visit;
            case "search"->searched;
            case "take"->taken;
            case "extract"->searched&&taken&&has;
            default->false;
        };
    }
    final Bell b;
    final StudioScene scene=new StudioScene();
    StudioCampaign(Bell b){this.b=b;}
    Progress state(){if(b.s.studio==null)b.s.studio=new Progress();return b.s.studio;}
    List<Entry> contents(){return b.s.active?state().pinned:b.studio.live();}
    List<Entry> visible(){
        Progress r=state();
        return r.pinned.stream().filter(x->r.rolled.contains(x.id())).toList();
    }
    void begin(){
        var r=state();r.round=b.s.round;r.pinned=new ArrayList<>(b.studio.live());
        r.rolled.clear();r.visited.clear();r.searched.clear();r.taken.clear();
        for(var a:r.pinned){
            if(!a.prev().isBlank()&&!r.done.contains(a.prev()))continue;
            if(legal(a)&&b.random.nextInt(100)<a.chance())r.rolled.add(a.id());
        }
        if(!r.guide.isBlank()&&r.rolled.contains(r.guide))b.s.stopTarget=TRACK;
    }
    void update(){
        var r=state();
        if(r.round!=b.s.round||r.rolled.isEmpty()||b.tick%5!=0)return;
        var rows=visible();
        scene.update(b.p,rows,r.searched,r.taken);
        for(Entry a:rows)if(distance(b.p,a)<4&&r.visited.add(a.id())&&a.goal().equals("visit"))b.say("已到达  "+a.title(),GREEN);
    }
    Entry aim(){
        if(!b.s.active||state().rolled.isEmpty())return null;
        return find(b.p,visible(),5.3);
    }
    String hint(){
        Entry a=aim();if(a==null)return "";
        if(a.kind().equals("decor"))return a.title()+"  ·  陈列";
        var r=state();
        if(r.taken.contains(a.id()))return "已取走";
        return a.title()+"  ·  "+(r.searched.contains(a.id())?"右键取走 "+prizes[a.item()].name():"右键搜查");
    }
    boolean interact(){
        Entry a=aim();
        if(a==null||a.kind().equals("decor"))return false;
        if(b.inspect>=0||b.sheet!=null||b.s.wait>0)return true;
        var r=state();String id=a.id();
        if(r.taken.contains(id)){b.notice("该点位已经取空");return true;}
        if(r.searched.add(id)){
            r.visited.add(id);b.ding("block.chest.open");
            if(type(a)>=0){
                b.say("发现 "+prizes[a.item()].name()+"  ·  再次右键取走",GOLD);b.save();return true;
            }
        }
        if(!b.stow(a.item(),new Mark(id,a.title(),b.s.round))){
            b.notice("行囊空间不足，整理后可以再来。");return true;
        }
        r.taken.add(id);b.say("已取走  "+prizes[a.item()].name(),GREEN);
        if(r.guide.equals(id)&&b.s.stopTarget==TRACK)b.s.stopTarget=-1;
        b.save();return true;
    }
    boolean carries(Entry e){
        for(var a:b.s.cargo)if(matches(e,a))return true;
        for(var a:b.secured())if(matches(e,a))return true;
        return false;
    }
    boolean matches(Entry e,Piece a){
        return a.id()==e.item()&&a.mark()!=null&&e.id().equals(a.mark().serial())&&a.mark().round()==b.s.round;
    }
    void settle(boolean won){
        scene.clear(b.p);if(!won)return;
        var r=state();
        for(var a:visible()){
            String id=a.id();
            if(!satisfied(a,r.visited.contains(id),r.searched.contains(id),r.taken.contains(id),carries(a)))continue;
            if(r.done.add(id)){
                b.s.cash+=a.reward();
                b.say("社团委托  "+a.title()+"  +"+a.reward()+" 币",GREEN);
            }
            if(!a.badge().isBlank()&&(!a.quiet()||b.s.kills==0)&&r.honors.add(id))
                b.say("荣誉  "+a.badge(),GOLD);
            if(id.equals(r.guide))r.guide="";
        }
    }
    void medals(){
        var r=state();
        for(String id:r.honors)b.honor("studio/"+id,true);
    }
    Pin target(){
        for(Entry a:contents())if(a.id().equals(state().guide))return pin(a);
        return map.ends[b.s.exit];
    }
    void letters(List<Letter> list){
        Progress r=state();
        for(Entry a:contents()){
            if(a.goal().equals("place")||!a.prev().isBlank()&&!r.done.contains(a.prev()))continue;
            boolean done=r.done.contains(a.id());
            String position=pin(a).coord();
            if(b.s.active&&!r.rolled.contains(a.id()))position="本局未刷新";
            var q=new Quest("studio/"+a.id(),a.title(),a.text(),a.speaker(),2,-1,"","studio",0,1,a.reward(),null,0,null);
            list.add(new Letter(q,objective(a),position,done?2:0,a.id().equals(r.guide)?0:-1,-1));
        }
    }
    void track(String id,int choice){
        for(Entry a:contents())if(id.equals("studio/"+a.id())){
            if(choice!=-2&&choice!=-3)return;
            if(choice==-2&&b.s.active&&!state().rolled.contains(a.id())){b.say("本局未刷新",GRAY);return;}
            state().guide=choice==-2?a.id():"";
            if(b.s.active){
                b.s.stopTarget=choice==-2?TRACK:-1;
                if(choice==-2){b.post=null;b.say("追踪  "+pin(a).coord(),GOLD);}
            }
            if(b.post!=null)b.publishPost(id);
            b.save();return;
        }
    }
}
