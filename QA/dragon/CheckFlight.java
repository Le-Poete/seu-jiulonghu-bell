package seu;
import java.util.*;
import org.joml.Vector3f;
import static seu.Bell.*;

/** No Minecraft instance or graphics context. Sample the same JOML geometry fed to display entities. */
public class CheckFlight {
 public static void main(String[] args) {
  double xmin=1e6,xmax=-1e6,zmin=1e6,zmax=-1e6,ymin=1e6,ymax=-1e6,span=0,length=0;
  int frames=0,parts=0;List<String> materials=null;
  for(int t=0;t<180;t++)for(int f=0;f<36;f++){
   double a=t*Math.PI/90,b=f*Math.PI/18;
   InkDragon frame=new InkDragon(a,b,-694.5,144,136.5);
   if(frame.parts.size()!=64)throw new AssertionError("count "+frame.parts.size());
   if(materials==null)materials=frame.parts.stream().map(InkPart::material).toList();
   double xminLocal=1e6,xmaxLocal=-1e6,zminLocal=1e6,zmaxLocal=-1e6;
   var inv=new org.joml.Quaternionf(frame.turn).conjugate();
   int i=0;
   for(var p:frame.parts){
    if(!materials.get(i++).equals(p.material()))throw new AssertionError("changed slot");
    if(Math.abs(p.rotation().lengthSquared()-1)>1e-4||!p.corner().isFinite()||p.scale().get(p.scale().minComponent())<=0)throw new AssertionError("bad transform");
    for(int j=0;j<8;j++){
     var v=p.rotation().transform(new Vector3f(j&1,(j>>1)&1,j>>2).mul(p.scale())).add(p.corner());
     xmin=Math.min(xmin,v.x);xmax=Math.max(xmax,v.x);zmin=Math.min(zmin,v.z);zmax=Math.max(zmax,v.z);
     ymin=Math.min(ymin,v.y);ymax=Math.max(ymax,v.y);
     inv.transform(v.sub(frame.center));
     xminLocal=Math.min(xminLocal,v.x);xmaxLocal=Math.max(xmaxLocal,v.x);
     zminLocal=Math.min(zminLocal,v.z);zmaxLocal=Math.max(zmaxLocal,v.z);
    }
    parts++;
   }
   span=Math.max(span,xmaxLocal-xminLocal);length=Math.max(length,zmaxLocal-zminLocal);
   frames++;
  }
  System.out.printf(Locale.ROOT,"%d frames %d parts; x %.2f..%.2f y %.2f..%.2f z %.2f..%.2f; max wingspan %.2f, max length %.2f%n",
     frames,parts,xmin,xmax,ymin,ymax,zmin,zmax,span,length);
  if(ymin<122||span<33||length<26)throw new AssertionError("limits");
 }
}
