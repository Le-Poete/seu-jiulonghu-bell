package seu;

import com.google.gson.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.level.storage.LevelResource;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import static java.nio.file.StandardCopyOption.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import seu.StudioLedger.Entry;

/** Standard data pack. Replacing this generated file cannot touch player inventories or advancements. */
final class StudioBadges {
    static final String FILE="seu-studio.zip";
    static void put(ZipOutputStream z,String key,JsonObject o)throws IOException{
        var item=new ZipEntry(key);item.setTime(0);z.putNextEntry(item);
        z.write(Bell.gson.toJson(o).getBytes(UTF_8));z.closeEntry();
    }
    static JsonObject node(String parent,String title,String note,boolean hide,String icon){
        var o=new JsonObject();
        if(parent!=null)o.addProperty("parent",parent);
        o.add("criteria",JsonParser.parseString("{\"mark\":{\"trigger\":\"minecraft:impossible\"}}"));
        var d=new JsonObject();o.add("display",d);
        d.addProperty("title",title);d.addProperty("description",note);
        d.addProperty("hidden",hide);d.addProperty("show_toast",true);
        d.addProperty("announce_to_chat",false);d.addProperty("frame","challenge");
        var i=new JsonObject();d.add("icon",i);i.addProperty("id","minecraft:prismarine_shard");
        var c=new JsonObject();c.addProperty("minecraft:item_model",icon);i.add("components",c);
        return o;
    }
    static byte[] build(List<Entry> entries)throws IOException{
        var buf=new ByteArrayOutputStream();
        var fmt=SharedConstants.getCurrentVersion().packVersion(PackType.SERVER_DATA);
        JsonArray range=new JsonArray();range.add(fmt.major());range.add(fmt.minor());
        var meta=new JsonObject();var pack=new JsonObject();meta.add("pack",pack);
        pack.addProperty("description","九龙湖 · 社团荣誉");
        pack.add("min_format",range);pack.add("max_format",range);
        var valid=new HashMap<String,Entry>();
        for(Entry e:entries)if(!e.goal().equals("place")&&!e.badge().isBlank())valid.put(e.id(),e);
        try(var z=new ZipOutputStream(buf)){
            put(z,"pack.mcmeta",meta);
            for(var e:entries)if(valid.containsKey(e.id())){
                String parent=valid.containsKey(e.prev())?"seuraid:studio/"+e.prev():"seuraid:found/a00";
                var a=node(parent,e.badge(),e.detail().isBlank()?StudioCampaign.objective(e):e.detail(),e.hidden(),
                    "seuraid:p"+String.format(Locale.ROOT,"%03d",e.item()));
                put(z,"data/seuraid/advancement/studio/"+e.id()+".json",a);
            }
        }
        return buf.toByteArray();
    }
    static void install(MinecraftServer s,List<Entry> entries)throws IOException{
        Path dir=s.getWorldPath(LevelResource.ROOT).resolve("datapacks"),path=dir.resolve(FILE);
        if(entries.isEmpty()&&!Files.exists(path))return;
        byte[] payload=build(entries);
        boolean changed=!Files.exists(path)||!Arrays.equals(Files.readAllBytes(path),payload);
        if(changed){
            Files.createDirectories(dir);
            Path temp=Files.createTempFile(dir,"seu-studio",".tmp");
            Files.write(temp,payload);Files.move(temp,path,ATOMIC_MOVE,REPLACE_EXISTING);
        }
        // Authoring servers don't need to reload other teams' data during their sessions.
        if(!s.isSingleplayer())return;
        var repo=s.getPackRepository();String key="file/"+FILE;
        if(!changed&&repo.getSelectedIds().contains(key))return;
        var cur=new LinkedHashSet<>(repo.getSelectedIds());repo.reload();cur.add(key);
        s.reloadResources(cur).exceptionally(ex->{System.err.println("Studio advancement load: "+ex);return null;});
    }
}
