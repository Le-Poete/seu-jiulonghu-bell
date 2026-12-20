package seu;

import static seu.StudioLedger.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

/** Standalone Java 25 + Gson checks. All files live in a private temporary directory. */
public final class StudioLedgerTest {
    static final String A="小满 12345678-1234-1234-1234-123456789abc";
    static final String A2="改名后 12345678123412341234123456789abc";
    static final String B="小明 abcdef12-abcd-abcd-abcd-abcdef123456";
    static int checks;
    static void check(boolean test,String name){
        if(!test)throw new AssertionError(name);
        checks++;
    }
    interface Task { void run() throws Exception; }
    static void io(Task action,String name) throws Exception {
        try{action.run();throw new AssertionError(name);}
        catch(IOException expected){check(expected.getMessage()!=null,name);}
    }
    static String id(int key){return "%032x".formatted(key);}
    static Entry entry(int key,String kind,int x,int y,String goal,int prev){
        return new Entry(id(key),x,y,150,"north",kind,295,100,"差一分"+key,"找到《恰好六十分的答卷》。\n带回来。",
            "小满",800,goal,prev==0?"":id(prev),"一分也不能少","本局无击杀",true,true);
    }
    static Entry point(int key,int x){return entry(key,"dispatch",x,66,"extract",0);}
    static Entry item(String id,int item,int chance,String title,int reward){
        return new Entry(id,0,65,88,"west","loose",item,chance,title,"","",reward,"take","","","",false,false);
    }
    static View doIt(StudioLedger l,String actor,String action,Entry entry) throws IOException {
        long rev=l.view().rev();
        View v=l.apply(rev,actor,action,entry);
        check(v.rev()==rev+1,"monotonic revision");
        return v;
    }
    static View save(StudioLedger l,Entry e) throws IOException{return doIt(l,A,"save",e);}
    static View apply(StudioLedger l,String action) throws IOException{return doIt(l,A,action,null);}
    static void reject(StudioLedger l,String actor,String action,Entry e) throws IOException {
        View old=l.view();
        try{doIt(l,actor,action,e);throw new AssertionError("unexpected success "+action+" "+e);}
        catch(IllegalArgumentException|IllegalStateException expected){
            check(!expected.getMessage().isBlank()&&l.view().equals(old),"rejected without mutation");
        }
    }
    static void edits(Path folder) throws Exception {
        StudioLedger l=new StudioLedger(folder);
        View empty=l.view();
        check(empty.rev()==0&&empty.release()==0&&empty.draft().isEmpty(),"empty");
        reject(l,A,"undo",null);
        reject(l,A,"redo",null);
        reject(l,A,"publish",null);
        reject(l,A,"rollback",null);
        Entry first=point(1,1), second=point(2,2), moved=point(1,3);
        View initial=save(l,first);
        reject(l,A,"save",first);
        reject(l,A,"delete",second);
        try{initial.draft().clear();throw new AssertionError("mutable view");}
        catch(UnsupportedOperationException expected){checks++;}
        doIt(l,B,"save",second);
        save(l,moved);
        check(initial.draft().equals(List.of(first)),"old view remains stable");
        check(doIt(l,A2,"undo",null).draft().equals(List.of(first,second)),"rename keeps owner");
        check(doIt(l,B,"undo",null).draft().equals(List.of(first)),"own undo");
        l=new StudioLedger(folder);
        check(apply(l,"redo").draft().equals(List.of(moved)),"redo after restart");
        check(doIt(l,B,"redo",null).draft().equals(List.of(moved,second)),"separate redo");
        doIt(l,A,"delete",first); // Only the ID matters, even if coordinates have changed.
        check(apply(l,"undo").draft().equals(List.of(moved,second)),"undo deletion keeps order");
        check(apply(l,"redo").draft().equals(List.of(second)),"redo deletion");
        apply(l,"undo");
        save(l,first);
        reject(l,A,"redo",null);
        doIt(l,B,"save",moved);
        reject(l,A,"undo",null);
        doIt(l,B,"undo",null);
        reject(l,A,"undo",null); // B edited and reverted the same object.
        save(l,moved);
        reject(l,B,"redo",null);
        check(l.view().history().getFirst().contains("小满")&&!l.view().history().getFirst().contains("12345678"),"history name");
        check(new StudioLedger(folder).view().equals(l.view()),"history persistence");
    }
    static void constraints(Path folder) throws Exception {
        StudioLedger l=new StudioLedger(folder);
        reject(l,A,"other",point(1,1));
        reject(l,"","save",point(1,1));
        reject(l,A,"save",null);
        reject(l,A,"save",item("outside",295,100,"任务",10));
        reject(l,A,"save",item(id(1),317,100,"任务",10));
        reject(l,A,"save",item(id(1),443,100,"任务",10));
        reject(l,A,"save",item(id(1),-1,100,"任务",10));
        reject(l,A,"save",item(id(1),295,0,"任务",10));
        reject(l,A,"save",item(id(1),295,101,"任务",10));
        reject(l,A,"save",item(id(1),295,50,"　",10));
        reject(l,A,"save",item(id(1),295,50,"带回".repeat(17),10));
        reject(l,A,"save",item(id(1),295,50,"带回\n答卷",10));
        reject(l,A,"save",item(id(1),295,50,"任务",-1));
        reject(l,A,"save",item(id(1),295,50,"任务",10001));
        reject(l,A,"save",entry(1,"decor",1,65,"take",0));
        reject(l,A,"save",entry(1,"unknown",1,65,"visit",0));
        reject(l,A,"save",entry(1,"dispatch",1,65,"exec",0));
        reject(l,A,"save",entry(1,"suitcase",1,65,"extract",2));
        save(l,item(id(1),316,1,"答卷".repeat(16),10000));
        save(l,item(id(1),0,100,"任务",0));
        save(l,entry(2,"strongbox",1,65,"search",1));
        reject(l,A,"save",entry(3,"instrument",1,66,"visit",2));
        reject(l,A,"save",entry(3,"locker13",1,64,"visit",2));
        save(l,entry(3,"decor",1,67,"visit",2));
        reject(l,A,"save",entry(1,"dispatch",2,70,"extract",3));
        reject(l,A,"save",entry(1,"dispatch",2,70,"extract",1));
        reject(l,A,"save",entry(1,"decor",2,70,"place",0));
        reject(l,A,"delete",point(2,9));
        save(l,entry(4,"locker13",2,65,"place",0));
        reject(l,A,"save",entry(5,"dispatch",2,66,"extract",0));
        reject(l,A,"save",entry(5,"dispatch",3,65,"extract",4));
        check(new StudioLedger(folder).view().equals(l.view()),"invalid changes cannot reach disk");
    }
    static void releases(Path dir) throws Exception {
        Path folder=dir.resolve("work"), file=folder.resolve("published.json");
        StudioLedger l=new StudioLedger(folder);
        Entry one=point(1,42),two=point(1,43),draft=point(2,11);
        save(l,one);
        check(!Files.exists(file)&&l.view().live().isEmpty(),"draft invisible");
        check(apply(l,"publish").release()==1,"v1");
        String portable=Files.readString(file);
        check(!portable.contains(A)&&!portable.contains("draft")&&!portable.contains("undo"),"no author data exported");
        reject(l,A,"rollback",null);
        reject(l,A,"publish",null);
        save(l,two);
        check(l.view().live().equals(List.of(one))&&portable.equals(Files.readString(file)),"published content pinned");
        check(apply(l,"publish").release()==2,"v2");
        save(l,draft);
        l=new StudioLedger(folder);
        View reverted=apply(l,"rollback");
        check(reverted.release()==3&&reverted.live().equals(List.of(one))&&reverted.draft().equals(reverted.live()),"rollback");
        reject(l,A,"undo",null);
        Path install=Files.createDirectory(dir.resolve("install"));
        Files.copy(file,install.resolve("published.json"));
        StudioLedger imported=new StudioLedger(install);
        check(imported.view().release()==3&&imported.view().live().equals(List.of(one)),"portable import");
        save(imported,draft);
        Files.writeString(install.resolve("published.json"),"incomplete");
        check(new StudioLedger(install).view().draft().equals(List.of(one,draft)),"later import cannot erase drafts");
        check(Files.readString(install.resolve("published.json")).equals(Files.readString(file)),"repair stale export");
        doIt(l,A,"delete",one);
        check(apply(l,"publish").live().isEmpty(),"release empty book after deletion");
        check(apply(l,"rollback").live().equals(List.of(one)),"recover from empty release");
        Path bad=Files.createDirectory(dir.resolve("bad"));
        for(String json:List.of("not a file","{}",portable.replace(id(1),"invalid"),portable.replace("295","317"),
            portable.replace("\"reward\": 800,",""),portable.replace("\"schema\": 1","\"schema\": 2"))){
            Files.writeString(bad.resolve("published.json"),json);
            io(()->new StudioLedger(bad),"reject damaged import");
            check(Files.notExists(bad.resolve("ledger.json")),"bad import did not initialize");
        }
    }
    static void recovery(Path folder) throws Exception {
        StudioLedger l=new StudioLedger(folder);
        View first=save(l,point(1,11));
        Path export=Files.createDirectory(folder.resolve("published.json"));
        io(()->apply(l,"publish"),"failed export");
        check(first.equals(l.view())&&first.equals(new StudioLedger(folder).view()),"failed publish rolls back");
        Files.delete(export);
        View valid=apply(l,"publish");
        save(l,point(1,12));
        Path ledger=folder.resolve("ledger.json");
        Files.writeString(ledger,Files.readString(ledger).replace("差一分","改了名"));
        check(valid.equals(new StudioLedger(folder).view()),"backup recovered changed payload");
        Files.writeString(ledger,"}");
        Files.writeString(folder.resolve("ledger.previous.json"),"false");
        io(()->new StudioLedger(folder),"both files corrupt");
        check(Files.readString(ledger).equals("}"),"unrecoverable data left untouched");
    }
    static void recoveryAfterPublish(Path folder) throws Exception {
        StudioLedger l=new StudioLedger(folder);
        Entry first=point(1,11);
        save(l,first);
        View released=apply(l,"publish");
        Path ledger=folder.resolve("ledger.json");
        Files.writeString(ledger,"truncated");
        l=new StudioLedger(folder);
        check(l.view().release()==1&&l.view().live().equals(released.live()),"recover first release from matching export");
        save(l,point(1,12));
        apply(l,"publish");
        save(l,point(2,14));
        apply(l,"rollback");
        Files.writeString(ledger,"truncated");
        View restored=new StudioLedger(folder).view();
        check(restored.release()==3&&restored.live().equals(List.of(first))&&restored.draft().equals(restored.live()),
            "recover rollback from matching export");
    }
    static void collaboration(Path folder) throws Exception {
        StudioLedger a=new StudioLedger(folder),b=new StudioLedger(folder);
        var barrier=new CountDownLatch(1);
        try(var pool=Executors.newFixedThreadPool(2)){
            var x=pool.submit(()->attempt(a,A,1,barrier));
            var y=pool.submit(()->attempt(a,B,2,barrier));
            barrier.countDown();
            check(x.get()!=y.get(),"only one writer at a revision");
        }
        try{b.apply(0,A,"save",point(3,3));throw new AssertionError("lost update");}
        catch(IllegalStateException expected){check(a.view().equals(b.view()),"stale second editor refreshed");}
        save(b,point(3,3));
        check(new StudioLedger(folder).view().draft().size()==2,"retry after refresh");
    }
    static boolean attempt(StudioLedger l,String actor,int id,CountDownLatch start) throws Exception {
        start.await();
        try{l.apply(0,actor,"save",point(id,id));return true;}
        catch(IllegalStateException expected){return false;}
    }
    static void capacity(Path folder) throws Exception {
        StudioLedger l=new StudioLedger(folder);
        for(int n=1;n<=128;n++)save(l,entry(n,"dispatch",n,66,"extract",n-1));
        reject(l,A,"save",point(129,129));
        reject(l,A,"save",entry(1,"dispatch",1,66,"extract",128));
        check(l.view().history().size()==15&&l.view().history().getFirst().contains("128"),"bounded history");
        check(apply(l,"publish").live().size()==128,"128 entries");
        check(new StudioLedger(folder).view().equals(l.view()),"full restart");
    }
    public static void main(String[] args) throws Exception {
        Path temp=Files.createTempDirectory("studio-ledger-");
        try{
            edits(temp.resolve("edits"));
            constraints(temp.resolve("validation"));
            releases(temp.resolve("publication"));
            recovery(temp.resolve("restore"));
            recoveryAfterPublish(temp.resolve("replay"));
            collaboration(temp.resolve("concurrent"));
            capacity(temp.resolve("capacity"));
            System.out.println("PASS StudioLedger "+checks+" checks");
        }finally{
            try(var paths=Files.walk(temp)){
                for(var p:paths.sorted(Comparator.reverseOrder()).toList())Files.delete(p);
            }
        }
    }
}
