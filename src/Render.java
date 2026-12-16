import android.graphics.*;
import android.graphics.drawable.Drawable;
import java.io.*;
import java.util.zip.*;
import java.util.*;
import java.nio.*;
import java.lang.reflect.*;
class Render{
 public static void main(String[] a)throws Exception{
  ZipFile apk=new ZipFile(a[0]);
  Class<?> cls=Class.forName("com.samsung.android.spr.drawable.SprDrawable");
  Method parse=cls.getMethod("createFromStream",InputStream.class);
  int count=0;
  try(ZipOutputStream out=new ZipOutputStream(new FileOutputStream(a[1]))){
   for(ZipEntry e: Collections.list(apk.entries())){
    if(!e.getName().endsWith(".bmp"))continue;
    byte[] data=apk.getInputStream(e).readAllBytes();
    ByteBuffer header=ByteBuffer.wrap(data);
    int w=Math.round(header.getFloat(36)),h=Math.round(header.getFloat(40));
    Drawable d=(Drawable)parse.invoke(null,new ByteArrayInputStream(data));
    Bitmap image=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
    d.setBounds(0,0,w,h);
    d.draw(new Canvas(image));
    out.putNextEntry(new ZipEntry(e.getName()));
    image.compress(Bitmap.CompressFormat.PNG,100,out);
    out.closeEntry();
    count++;
   }
  }
  System.out.println("Rendered "+count);
 }
}
