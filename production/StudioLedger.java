package seu;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.Strictness;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Pattern;
import java.util.zip.CRC32;
import static java.nio.file.StandardCopyOption.*;
import static java.nio.file.StandardOpenOption.*;

/** Per-world authoring data, separate from player inventories and quest progress.
 * The caller owns permissions, terrain checks and the policy on restricted items.
 * Only published.json is meant to leave the studio. */
public final class StudioLedger {
    public record Entry(String id,int x,int y,int z,String face,String kind,int item,int chance,
                        String title,String text,String speaker,int reward,String goal,String prev,
                        String badge,String detail,boolean quiet,boolean hidden) {}
    public record View(long rev,long release,List<Entry> draft,List<Entry> live,List<String> history) {}

    private static final int SCHEMA=1, LIMIT=128, STEPS=128;
    private static final Pattern ID=Pattern.compile("[0-9a-f]{32}");
    private static final Pattern UUID_TEXT=Pattern.compile("(?i)[0-9a-f]{8}(?:-?[0-9a-f]{4}){3}-?[0-9a-f]{12}");
    private static final Set<String> FACES=Set.of("north","south","east","west");
    private static final Set<String> KINDS=Set.of("dispatch","strongbox","suitcase","instrument","locker13","loose","decor");
    private static final Set<String> GOALS=Set.of("place","visit","search","take","extract");
    private static final DateTimeFormatter TIME=DateTimeFormatter.ofPattern("MM-dd HH:mm").withZone(ZoneId.systemDefault());
    private static final Gson JSON=new GsonBuilder().setStrictness(Strictness.STRICT).disableHtmlEscaping().serializeNulls().create();
    private static final Gson PORTABLE=JSON.newBuilder().setPrettyPrinting().create();
    private record Published(int schema,long release,List<Entry> entries) {}
    private record Cell(int x,long y,int z) {}
    private record Edit(String owner,int index,Entry before,Entry after,boolean blocked) {
        Entry target(){return after==null?before:after;}
    }
    private record Event(long rev,long time,String actor,String action,Entry before,Entry after,long release) {
        String line(){
            String name=UUID_TEXT.matcher(actor).replaceFirst("").replaceAll("[()<>: /|@]","");
            if(name.isBlank())name=actor.substring(0,Math.min(8,actor.length()));
            String label=switch(action){
                case "save"->before==null?"新增":"修改";
                case "delete"->"删除";
                case "undo"->"撤销";
                case "redo"->"重做";
                case "publish"->"发布";
                case "rollback"->"回退";
                default->"导入";
            };
            Entry point=after!=null?after:before;
            return TIME.format(Instant.ofEpochMilli(time))+"  "+shorten(name,12)+" "+label+
                (point==null?" v"+release:"《"+shorten(point.title,14)+"》");
        }
    }
    private record Book(int schema,long rev,long release,List<Entry> draft,List<Entry> live,
                        List<Entry> previous,List<Edit> undo,List<Edit> redo,List<Event> log) {}

    private final Path ledger,backup,published,lockFile;
    private Book current;
    private byte[] baseline;

    public StudioLedger(Path dir) throws IOException {
        Files.createDirectories(dir);
        ledger=dir.resolve("ledger.json");
        backup=dir.resolve("ledger.previous.json");
        published=dir.resolve("published.json");
        lockFile=dir.resolve("ledger.lock");
        try(var channel=FileChannel.open(lockFile,CREATE,WRITE);var _=lock(channel)){
            load();
        }
    }

    public synchronized View view(){
        return new View(current.rev,current.release,List.copyOf(current.draft),List.copyOf(current.live),
            current.log.stream().limit(15).map(Event::line).toList());
    }

    public synchronized View apply(long rev,String actor,String action,Entry entry) throws IOException {
        field(actor,128,"作者",false);
        require(!actor.isBlank()&&action!=null,"缺少作者或操作");
        try(var channel=FileChannel.open(lockFile,CREATE,WRITE);var _=lock(channel)){
            // A second world handle must not overwrite a newer file, even after reconnect.
            byte[] actual=read(ledger);
            if(!Arrays.equals(baseline,actual)){
                current=decodeBook(actual);
                baseline=actual;
            }
            if(rev!=current.rev)throw new IllegalStateException("内容已更新，请刷新后再提交");
            Book next=change(current,actor,action,entry);
            persist(next);
            return view();
        }
    }

    private static Book change(Book old,String actor,String action,Entry entry){
        require(old.rev<Long.MAX_VALUE-1,"修订号超出范围");
        var draft=new ArrayList<>(old.draft);
        var undo=new ArrayList<>(old.undo);
        var redo=new ArrayList<>(old.redo);
        var live=old.live;
        var previous=old.previous;
        long release=old.release;
        Entry before=null,after=null;
        String owner=owner(actor);
        switch(action){
            case "save","delete"->{
                require(entry!=null&&validId(entry.id),"点位编号无效");
                int pos=position(draft,entry.id);
                if(pos<draft.size())before=draft.get(pos);
                if(action.equals("save"))after=entry;
                else require(before!=null,"找不到要删除的点位");
                require(!Objects.equals(before,after),"内容没有变化");
                redo.removeIf(e->e.owner.equals(owner));
                push(undo,new Edit(owner,pos,before,after,false));
            }
            case "undo","redo"->{
                require(entry==null,"撤销与重做无需选择点位");
                boolean back=action.equals("undo");
                var source=back?undo:redo;
                int i=source.size()-1;
                while(i>=0&&!source.get(i).owner.equals(owner))i--;
                if(i<0)throw new IllegalStateException(back?"没有可撤销的编辑":"没有可重做的编辑");
                Edit edit=source.remove(i);
                before=back?edit.after:edit.before;
                after=back?edit.before:edit.after;
                int pos=position(draft,edit.target().id);
                if(edit.blocked||!Objects.equals(pos<draft.size()?draft.get(pos):null,before))
                    throw new IllegalStateException("该点位已被他人修改，无法覆盖");
                push(back?redo:undo,edit);
            }
            case "publish"->{
                require(entry==null,"发布无需选择点位");
                require(!draft.equals(live),"没有待发布的修改");
                previous=release==0?null:live;
                live=List.copyOf(draft);
                release++;
            }
            case "rollback"->{
                require(entry==null,"回退无需选择点位");
                if(previous==null)throw new IllegalStateException("没有可回退的发布版本");
                live=previous;
                previous=old.live;
                draft=new ArrayList<>(live);
                undo.clear();
                redo.clear();
                release++;
            }
            default->throw new IllegalArgumentException("未知编辑操作");
        }
        if(before!=null||after!=null){
            String id=(before!=null?before:after).id;
            int i=position(draft,id);
            if(before!=null)draft.remove(i);
            if(after!=null){
                if(before==null&&action.equals("undo"))i=redo.getLast().index;
                if(before==null&&action.equals("redo"))i=undo.getLast().index;
                draft.add(Math.min(i,draft.size()),after);
            }
            // Even editing back to the original value counts as another author's change.
            blockOthers(undo,id,owner);
            blockOthers(redo,id,owner);
        }
        validate(draft);
        var log=new ArrayList<>(old.log);
        log.addFirst(new Event(old.rev+1,System.currentTimeMillis(),actor,action,before,after,release));
        if(log.size()>STEPS)log.removeLast();
        return new Book(SCHEMA,old.rev+1,release,draft,live,previous,undo,redo,log);
    }

    private static String owner(String actor){
        var m=UUID_TEXT.matcher(actor);
        return m.find()?m.group().replace("-","").toLowerCase(Locale.ROOT):actor;
    }
    private static int position(List<Entry> entries,String id){
        for(int i=0;i<entries.size();i++)if(entries.get(i).id.equals(id))return i;
        return entries.size();
    }
    private static void push(List<Edit> stack,Edit edit){
        stack.add(edit);
        if(stack.size()>STEPS)stack.removeFirst();
    }
    private static void blockOthers(List<Edit> stack,String id,String owner){
        stack.replaceAll(e->!e.blocked&&!owner.equals(e.owner)&&e.target().id.equals(id)
            ?new Edit(e.owner,e.index,e.before,e.after,true):e);
    }
    private static String shorten(String value,int n){
        return value.codePointCount(0,value.length())<=n?value:value.substring(0,value.offsetByCodePoints(0,n))+"…";
    }
    private static boolean validId(String value){return value!=null&&ID.matcher(value).matches();}
    private static void require(boolean ok,String error){
        if(!ok)throw new IllegalArgumentException(error);
    }
    private static void field(String value,int max,String name,boolean multiline){
        require(value!=null&&value.codePointCount(0,value.length())<=max,name+"最多 "+max+" 字");
        require(value.codePoints().noneMatch(c->(Character.isISOControl(c)&&!(multiline&&c=='\n'))
            ||c==0xa7||Character.getType(c)==Character.SURROGATE),name+"含有不支持的字符");
    }
    private static void validateEntry(Entry e){
        require(e!=null&&validId(e.id),"点位编号无效");
        require(e.face!=null&&FACES.contains(e.face),"朝向无效");
        require(e.kind!=null&&KINDS.contains(e.kind),"点位类型无效");
        require(e.item>=0&&e.item<=442&&e.item!=317,"请选择可入册物资");
        require(e.chance>=1&&e.chance<=100,"概率应为 1 至 100");
        require(e.reward>=0&&e.reward<=10000,"奖励应为 0 至 10000");
        require(e.goal!=null&&GOALS.contains(e.goal),"任务条件无效");
        require(!e.kind.equals("decor")||e.goal.equals("place")||e.goal.equals("visit"),"陈设只支持放置或到访");
        require(e.prev!=null&&(e.prev.isEmpty()||validId(e.prev)),"前置编号无效");
        field(e.title,32,"标题",false);
        require(!e.title.isBlank(),"请填写标题");
        field(e.speaker,16,"发信人",false);
        field(e.text,240,"正文",true);
        field(e.badge,32,"成就名称",false);
        field(e.detail,100,"成就说明",true);
    }
    private static void validate(List<Entry> list){
        require(list!=null&&list.size()<=LIMIT,"每份方案最多 128 个点位");
        var ids=new HashMap<String,Entry>();
        var occupied=new HashSet<Cell>();
        for(Entry e:list){
            validateEntry(e);
            require(ids.put(e.id,e)==null,"点位编号重复");
            int height=e.kind.equals("strongbox")||e.kind.equals("locker13")?2:1;
            for(int h=0;h<height;h++)
                require(occupied.add(new Cell(e.x,(long)e.y+h,e.z)),"点位重叠，请检查箱柜上方空间");
        }
        var checked=new HashSet<String>();
        for(Entry start:list){
            var chain=new HashSet<String>();
            Entry e=start;
            while(!e.prev.isEmpty()&&!checked.contains(e.id)){
                require(chain.add(e.id),"前置任务循环，请检查《"+shorten(start.title,12)+"》");
                e=ids.get(e.prev);
                require(e!=null&&!e.goal.equals("place"),"《"+shorten(start.title,12)+"》仍需有效前置任务");
            }
            checked.addAll(chain);
        }
    }

    private static FileLock lock(FileChannel channel) throws IOException {
        try{
            var guard=channel.tryLock();
            if(guard!=null)return guard;
        }catch(OverlappingFileLockException ignored){}
        throw new IllegalStateException("另一位编辑正在保存，请稍后再试");
    }
    private static byte[] read(Path path) throws IOException {
        if(!Files.isRegularFile(path)||Files.size(path)>8L*1024*1024)
            throw new IOException("创作文件不可用或过大，已停止加载");
        return Files.readAllBytes(path);
    }
    private static void atomic(Path path,byte[] bytes) throws IOException {
        Path tmp=Files.createTempFile(path.getParent(),".studio-",".tmp");
        try{
            try(var channel=FileChannel.open(tmp,WRITE)){
                var src=ByteBuffer.wrap(bytes);
                while(src.hasRemaining())channel.write(src);
                channel.force(true);
            }
            Files.move(tmp,path,ATOMIC_MOVE,REPLACE_EXISTING);
        }finally{ Files.deleteIfExists(tmp); }
    }

    // The private file includes all undo stacks, publish history and an integrity check.
    // Player saves, operator IDs and drafts are never copied into published.json.
    private record Snapshot(Book data,long crc32) {}
    private static long checksum(Book book){
        var crc=new CRC32();
        crc.update(JSON.toJson(book).getBytes(StandardCharsets.UTF_8));
        return crc.getValue();
    }
    private static byte[] encode(Book book){
        return JSON.toJson(new Snapshot(book,checksum(book))).getBytes(StandardCharsets.UTF_8);
    }
    private static byte[] export(Book book){
        return PORTABLE.toJson(new Published(SCHEMA,book.release,book.live)).getBytes(StandardCharsets.UTF_8);
    }
    private static Book decodeBook(byte[] bytes) throws IOException {
        try{
            String json=StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            Snapshot saved=JSON.fromJson(json,Snapshot.class);
            Book book=saved.data;
            require(book.schema==SCHEMA&&book.rev>=book.release&&book.release>=0&&book.rev<Long.MAX_VALUE,
                "创作文件版本无效");
            require(saved.crc32==checksum(book),"创作文件校验失败");
            validate(book.draft);
            validate(book.live);
            if(book.previous!=null)validate(book.previous);
            require(book.undo.size()<=STEPS&&book.redo.size()<=STEPS&&book.log.size()<=STEPS,"编辑记录过长");
            return book;
        }catch(RuntimeException e){throw new IOException("无法读取创作档案，请检查文件版本或备份",e);}
    }
    private static Published readPublication(byte[] bytes) throws IOException {
        try{
            String json=StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            JsonElement source=JSON.fromJson(json,JsonElement.class);
            Published pub=JSON.fromJson(source,Published.class);
            require(pub.schema==SCHEMA&&pub.release>=1&&pub.release<Long.MAX_VALUE&&source.equals(JSON.toJsonTree(pub)),
                "发布文件字段不完整或版本无效");
            validate(pub.entries);
            return pub;
        }catch(RuntimeException e){throw new IOException("发布文件无效，已取消导入",e);}
    }
    private static Book importFile(byte[] bytes) throws IOException {
        Published pub=readPublication(bytes);
        var imported=new Event(pub.release,System.currentTimeMillis(),"社团","import",null,null,pub.release);
        return new Book(SCHEMA,pub.release,pub.release,pub.entries,pub.entries,null,List.of(),List.of(),List.of(imported));
    }
    private void replayRelease() throws IOException {
        // If the very last commit was a release, its export and the previous draft can
        // corroborate one another. Never promote an unrelated file during recovery.
        if(!Files.isRegularFile(published))return;
        Published pub;
        try{pub=readPublication(read(published));}
        catch(IOException invalid){return;}
        if(pub.release!=current.release+1||pub.entries.equals(current.live))return;
        if(pub.entries.equals(current.previous))current=change(current,"自动恢复","rollback",null);
        else if(pub.entries.equals(current.draft))current=change(current,"自动恢复","publish",null);
        else return;
        baseline=encode(current);
    }
    private static void keepCopy(Path path) throws IOException {
        Files.copy(path,path.resolveSibling(path.getFileName()+"."+UUID.randomUUID()+".saved"));
    }
    private void load() throws IOException {
        if(Files.notExists(ledger)&&Files.notExists(backup)){
            current=Files.notExists(published)?
                new Book(SCHEMA,0,0,List.of(),List.of(),null,List.of(),List.of(),List.of()):
                importFile(read(published));
            baseline=encode(current);
            atomic(ledger,baseline);
            return;
        }
        try{
            baseline=read(ledger);
            current=decodeBook(baseline);
        }catch(IOException failure){
            if(!Files.isRegularFile(backup))throw failure;
            baseline=read(backup);
            current=decodeBook(baseline);
            replayRelease();
            if(Files.isRegularFile(ledger))keepCopy(ledger);
            atomic(ledger,baseline);
            System.err.println("创作档案已从上一份备份恢复，当前修订 "+current.rev);
        }
        if(current.release>0){
            // A hard stop can interrupt the two file replacements. The ledger is authoritative.
            byte[] expected=export(current);
            if(Files.notExists(published))atomic(published,expected);
            else if(!Arrays.equals(read(published),expected)){
                keepCopy(published);
                atomic(published,expected);
            }
        }
    }
    private void persist(Book next) throws IOException {
        byte[] bytes=encode(next);
        if(bytes.length>8L*1024*1024)throw new IOException("创作档案过大，无法保存");
        boolean releasing=next.release!=current.release;
        byte[] payload=releasing?export(next):null;
        atomic(backup,baseline);
        atomic(ledger,bytes);
        if(releasing){
            try{atomic(published,payload);}
            catch(IOException failure){
                try{atomic(ledger,baseline);}
                catch(IOException restore){failure.addSuppressed(restore);}
                throw failure;
            }
        }
        current=next;
        baseline=bytes;
    }
}
