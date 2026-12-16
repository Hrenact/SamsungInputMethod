import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import org.jf.dexlib2.Opcodes;
import org.jf.dexlib2.dexbacked.DexBackedDexFile;
import org.jf.dexlib2.writer.pool.DexPool;
class Split {
 public static void main(String[] args)throws Exception{
  Set<String> edits=new HashSet<>(Files.readAllLines(Path.of("build/edits.txt")));
  try(ZipFile z=new ZipFile("original/SamsungKeyboard.apk")){
   List.of("classes.dex","classes2.dex","classes3.dex","classes4.dex").parallelStream().forEach(n->{
    try{
     var op=Opcodes.forApi(30);
     var dex=new DexBackedDexFile(op,z.getInputStream(z.getEntry(n)).readAllBytes());
     List<String> ids=new ArrayList<>();
     for(var c:dex.getClasses())if(edits.contains(c.getType()))ids.add(c.getType());
     Path cache=Path.of("build/base-"+n+".txt"), dest=Path.of("build/base-"+n);
     if(Files.exists(cache)&&Files.exists(dest)&&Files.readAllLines(cache).equals(ids))return;
     var pool=new DexPool(op);
     for(var c:dex.getClasses())if(!edits.contains(c.getType()))pool.internClass(c);
     pool.writeTo(new org.jf.dexlib2.writer.io.FileDataStore(dest.toFile()));
     Files.write(cache,ids);
    }catch(Exception e){throw new RuntimeException(e);}
   });
  }
 }
}
