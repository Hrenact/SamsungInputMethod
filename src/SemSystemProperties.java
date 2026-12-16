package android.os;
public final class SemSystemProperties extends port.Compat {
    public static String get(String key){return port.Compat.get(key);}
    public static String get(String key,String fallback){return port.Compat.get(key,fallback);}
    public static int getInt(String key,int fallback){return port.Compat.getInt(key,fallback);}
    public static boolean getBoolean(String key,boolean fallback){return port.Compat.getBoolean(key,fallback);}
}
