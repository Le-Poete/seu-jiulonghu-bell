import java.util.*;
import java.util.jar.JarFile;
class VerifyLink {
    public static void main(String[] args) throws Exception {
        var cl=VerifyLink.class.getClassLoader();
        if (cl.getResource("net/minecraft/client/Minecraft.class")!=null)throw new AssertionError("Client in classpath");
        if (cl.getResource("net/minecraft/server/MinecraftServer.class")==null)throw new AssertionError("No dedicated classes");
        int checked=0;
        try(var jar=new JarFile(args[0])){
            for(String name:Collections.list(jar.entries()).stream().map(e->e.getName()).filter(n->n.startsWith("seu/") && n.endsWith(".class")).toList()){
                String top=name.substring(4,name.length()-6).split("\\$")[0];
                if(Arrays.asList(args).subList(1,args.length).contains(top))continue;
                String type=name.substring(0,name.length()-6).replace('/','.');
                var c=Class.forName(type,false,cl);
                c.getDeclaredConstructors();c.getDeclaredFields();c.getDeclaredMethods();checked++;
            }
        }
        System.out.println("Verified "+checked+" common class signatures without loading client classes or game state.");
    }
}
