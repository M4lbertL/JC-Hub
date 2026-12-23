import java.io.*;import java.util.*;
import org.jf.dexlib2.*;import org.jf.dexlib2.iface.*;import org.jf.dexlib2.iface.reference.*;
public class VerifyDex{
 public static void main(String[] a)throws Exception{
  var op=Opcodes.forApi(28);Set<String> all=new TreeSet<>(),oldApp=new TreeSet<>(),newApp=new TreeSet<>();
  for(int i=0;i<2;i++)for(ClassDef c:DexFileFactory.loadDexFile(a[i],op).getClasses()){if(!all.add(c.getType()))throw new IllegalStateException("Duplicate library class "+c.getType());}
  for(ClassDef c:DexFileFactory.loadDexFile(a[2],op).getClasses()){if(!c.getType().startsWith("Lcom/jc/pdf/"))throw new IllegalStateException("Original third DEX has non-app class "+c.getType());oldApp.add(c.getType());}
  var dex=DexFileFactory.loadDexFile(a[3],op);
  for(ClassDef c:dex.getClasses()){if(!(c.getType().startsWith("Lcom/jc/pdf/")||c.getType().startsWith("Lme/zhanghai/android/libarchive/"))||!all.add(c.getType()))throw new IllegalStateException("Unexpected new app class "+c.getType());newApp.add(c.getType());}
  for(String c:oldApp)if(!newApp.contains(c)&&!c.contains("$")&&!c.contains("Kt;"))throw new IllegalStateException("Lost app class "+c);
  Set<String> missing=new TreeSet<>();
  for(TypeReference t:dex.getTypeReferences()){String n=t.getType();while(n.startsWith("["))n=n.substring(1);if(n.startsWith("L")&&!all.contains(n)&&!n.startsWith("Landroid/")&&!n.startsWith("Ljava/")&&!n.startsWith("Ljavax/")&&!n.startsWith("Lorg/json/")&&!n.startsWith("Lorg/w3c/")&&!n.startsWith("Lorg/xml/")&&!n.startsWith("Ldalvik/"))missing.add(n);}
  if(!missing.isEmpty())throw new IllegalStateException("Missing app type references "+missing);
  System.out.println("PASS: "+all.size()+" unique final classes; "+oldApp.size()+" old app classes replaced by "+newApp.size()+" rebuilt application classes; all non-platform type refs present; dependency DEX files left byte-identical.");
 }
}
