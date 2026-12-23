import java.io.*; import java.util.*;
import org.jf.dexlib2.*; import org.jf.dexlib2.iface.*; import org.jf.dexlib2.iface.reference.*;
import org.jf.dexlib2.dexbacked.*;
public class VerifyDex{
 public static void main(String[] a)throws Exception{
  Set<String> all=new TreeSet<>(), old=new TreeSet<>(), app=new TreeSet<>();
  var op=Opcodes.forApi(28);
  for(int i=0;i<2;i++) for(ClassDef c:DexFileFactory.loadDexFile(a[i],op).getClasses())old.add(c.getType());
  for(int i=2;i<5;i++)for(ClassDef c:DexFileFactory.loadDexFile(a[i],op).getClasses()){
   if(!all.add(c.getType()))throw new IllegalStateException("Duplicate "+c.getType());
   if(i==4)app.add(c.getType());
  }
  Set<String> missing=new TreeSet<>(old);missing.removeAll(all);
  for(String c:missing)if(!c.startsWith("Lcom/jc/pdf/")||(!c.contains("$")&&!c.contains("Kt;")))throw new IllegalStateException("Lost "+c);
  for(String c:app)if(!c.startsWith("Lcom/jc/pdf/"))throw new IllegalStateException("Non-app class "+c);
  var dex=DexFileFactory.loadDexFile(a[4],op);
  Set<String> missingLib=new TreeSet<>();
  for(TypeReference t:dex.getTypeReferences()){
   String n=t.getType();while(n.startsWith("["))n=n.substring(1);
   if(n.startsWith("L")&&!all.contains(n)&&!n.startsWith("Landroid/")&&!n.startsWith("Ljava/")&&!n.startsWith("Ljavax/")&&!n.startsWith("Lorg/json/")&&!n.startsWith("Lorg/w3c/")&&!n.startsWith("Lorg/xml/")&&!n.startsWith("Ldalvik/"))missingLib.add(n);
  }
  if(!missingLib.isEmpty())throw new IllegalStateException("Unresolved app type references "+missingLib);
  System.out.println("PASS: "+all.size()+" unique final classes; "+app.size()+" rebuilt app classes; "+missing.size()+" obsolete app-generated classes removed; all app type refs resolve against packaged classes or Android/Java.");
 }
}
