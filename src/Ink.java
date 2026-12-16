package port;
import java.io.*;
import java.util.*;
public final class Ink {
    public static String[] locales(){ return new String[]{"zh_CN","en_US"}; }
    public static List<String> installed(){return new ArrayList<>(Arrays.asList(locales()));}
    public static boolean supports(String tag){return md5(tag)!=null;}
    public static String md5(String tag){
        if("zh_CN".equals(tag))return "2e948f26c7e6a039f0966d35995c98fa";
        if("en_US".equals(tag))return "65a2c85ed0600ccb75aa00b7f59a56b5";
        return null;
    }
    public static byte[] buffer(String tag){
        if(!supports(tag))return null;
        try(DataInputStream in=new DataInputStream(Compat.app.getAssets().open("hwrdb/hwr_"+tag+".dat"))){
            byte[] data=new byte["zh_CN".equals(tag)?12533288:4652452];
            in.readFully(data);
            return data;
        }catch(IOException ex){android.util.Log.e("X80","Handwriting assets missing",ex);return null;}
    }
    public static boolean load(){
        try{System.loadLibrary("SDKRecognitionText.spensdk.samsung");return true;}
        catch(UnsatisfiedLinkError ex){android.util.Log.e("X80","Handwriting library unavailable",ex);return false;}
    }
}
