package local.x80.keyboardtest;
import android.content.*;
import android.database.*;
import android.graphics.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.*;
public class Sample extends ContentProvider {
    File f;
    public boolean onCreate(){
        f=new File(getContext().getCacheDir(),"test.png");
        Bitmap b=Bitmap.createBitmap(480,240,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);c.drawColor(0xff296ce4);
        Paint p=new Paint(1);p.setColor(Color.WHITE);p.setTextSize(78);p.setTextAlign(Paint.Align.CENTER);
        c.drawText("X80",240,146,p);
        try(FileOutputStream out=new FileOutputStream(f)){b.compress(Bitmap.CompressFormat.PNG,100,out);return true;}
        catch(IOException e){return false;}
    }
    public String getType(Uri u){return "image/png";}
    public Cursor query(Uri u,String[] cols,String where,String[] args,String order){
        MatrixCursor c=new MatrixCursor(new String[]{"_display_name","_size"});
        c.addRow(new Object[]{"test.png",f.length()});return c;
    }
    public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{
        if(!"r".equals(mode)||!"/test.png".equals(u.getPath()))throw new FileNotFoundException();
        return ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY);
    }
    public Uri insert(Uri u,ContentValues c){return null;}
    public int update(Uri u,ContentValues c,String w,String[] a){return 0;}
    public int delete(Uri u,String w,String[] a){return 0;}
}
