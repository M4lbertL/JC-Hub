import java.io.File;
import java.util.*;
import org.jf.dexlib2.*;
import org.jf.dexlib2.iface.ClassDef;
import org.jf.dexlib2.dexbacked.DexBackedDexFile;
import org.jf.dexlib2.writer.pool.DexPool;
public class PreserveDex {
 public static void main(String[] args) throws Exception {
  var op=Opcodes.forApi(28);
  var input=DexFileFactory.loadDexFile(new File(args[0]),op);
  var pool=new DexPool(op);
  Set<String> kept=new TreeSet<>(), removed=new TreeSet<>();
  for(ClassDef c:input.getClasses()){
   String n=c.getType();
   if(n.startsWith("Lcom/jc/pdf/")&&!n.startsWith("Lcom/jc/pdf/R$")&&!n.equals("Lcom/jc/pdf/R;")&&!n.equals("Lcom/jc/pdf/BuildConfig;")) removed.add(n);
   else {pool.internClass(c);kept.add(n);}
  }
  if(removed.isEmpty()){java.nio.file.Files.copy(new File(args[0]).toPath(),new File(args[1]).toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);}
  else pool.writeTo(new org.jf.dexlib2.writer.io.FileDataStore(new File(args[1])));
  var actual=DexFileFactory.loadDexFile(new File(args[1]),op);
  Set<String> result=new TreeSet<>();for(ClassDef c:actual.getClasses())result.add(c.getType());
  if(!result.equals(kept))throw new IllegalStateException("retained class list changed");
  System.out.println(args[0]+" retained="+kept.size()+" replaced="+removed.size());
  for(String c:removed)System.out.println("REPLACE "+c);
 }
}
