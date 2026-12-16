import brut.androlib.mod.SmaliMod;
import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.writer.builder.DexBuilder;
import com.android.tools.smali.dexlib2.writer.io.FileDataStore;
import java.nio.file.*;
import java.io.*;
class Assemble {
    public static void main(String[] args) throws Exception {
        DexBuilder dex=new DexBuilder(new Opcodes(33,-1));
        Files.readAllLines(Path.of("build/assemble.list")).parallelStream().forEach(path->{
            if(!SmaliMod.assembleSmaliFile(new File(path),dex,33))throw new IllegalStateException(path);
        });
        dex.writeTo(new FileDataStore(new File("build/patch.dex")));
    }
}
