package com.samsung.android.feature;
import port.Compat;
public class SemFloatingFeature {
    private static final SemFloatingFeature value=new SemFloatingFeature();
    public static SemFloatingFeature getInstance(){return value;}
    public boolean getBoolean(String k){return getBoolean(k,false);}
    public boolean getBoolean(String k,boolean def){return Compat.getBoolean(k,def);}
    public String getString(String k){return Compat.get(k);}
    public String getString(String k,String def){return Compat.get(k,def);}
    public int getInt(String k){return Compat.getInt(k,0);}
}
