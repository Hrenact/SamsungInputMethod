package port;
import android.content.*;
import android.os.*;
import android.view.*;
import android.media.*;
import android.content.res.Resources;
import java.io.*;
import java.util.*;
public class Compat {
    public static final String PKG="local.vivo.honeyboard";
    static File root;
    static SharedPreferences local;
    static Context app;
    public static synchronized void init(Context c) {
        app=c;
        local=c.createDeviceProtectedStorageContext().getSharedPreferences("keyboard-config",0);
        root=new File(c.createDeviceProtectedStorageContext().getFilesDir(),"prism");
        File flag=new File(root, "complete_1");
        if (flag.exists())return;
        try {
            copy(c,"prism",root);
            flag.createNewFile();
        }catch(IOException e){android.util.Log.e("X80","Language resource installation failed",e);}
    }
    private static void copy(Context c,String path,File f)throws IOException {
        String[] children=c.getAssets().list(path);
        if(children!=null && children.length!=0){
            f.mkdirs();
            for(String ch:children)copy(c,path+"/"+ch,new File(f,ch));
        } else {
            File temp=new File(f.getPath()+".tmp");
            try(InputStream in=c.getAssets().open(path);FileOutputStream out=new FileOutputStream(temp)){
                byte[] buf=new byte[65536];
                int n;
                while((n=in.read(buf))!=-1)out.write(buf,0,n);
            }
            if(!temp.renameTo(f)) throw new IOException("copy "+path);
        }
    }
    public static String db(){return root+"/sipdb/";}
    // The fullscreen handwriting view sends a single stroke to the SPen surface.
    public static MotionEvent semObtain(long down,long time,int action,int count,MotionEvent.PointerProperties[] props,
        MotionEvent.PointerCoords[] points,int meta,int buttons,int display,float rawX,float rawY,
        int device,int edge,int source,int flags){
        return MotionEvent.obtain(down,time,action,Math.min(count,Math.min(props.length,points.length)),
                props,points,meta,buttons,1f,1f,device,edge,source,flags);
    }
    public static android.graphics.Typeface typeface(String name){
        if("/system/fonts/OneUISans-VF.ttf".equals(name))
            return android.graphics.Typeface.createFromAsset(app.getAssets(),"fonts/OneUISans-VF.ttf");
        return android.graphics.Typeface.createFromFile(name);
    }
    private static java.lang.ref.WeakReference<android.inputmethodservice.InputMethodService> activeService;
    public static void attach(android.inputmethodservice.InputMethodService s) {
        activeService=new java.lang.ref.WeakReference<>(s);
        Clips.attach(s);
    }
    // Long press keeps the editor shortcuts separate from Samsung's history view.
    public static boolean editMenu(String id,View anchor){
        if(!"com.samsung.android.clipboarduiservice.plugin_clipboard".equals(id))return false;
        final android.inputmethodservice.InputMethodService s=activeService==null?null:activeService.get();
        if(s==null||!s.isInputViewShown())return true;
        if(anchor==null)anchor=s.getWindow().getWindow().getDecorView();
        if(!anchor.isAttachedToWindow())return true;
        final android.view.inputmethod.InputConnection ic=s.getCurrentInputConnection();
        if(ic==null)return true;
        boolean dark=(s.getResources().getConfiguration().uiMode & 48)==32;
        Context theme=new ContextThemeWrapper(s,dark?android.R.style.Theme_Material:android.R.style.Theme_Material_Light);
        android.widget.PopupMenu menu=new android.widget.PopupMenu(theme,anchor);
        final Menu m=menu.getMenu();
        m.add(0,android.R.id.paste,0,android.R.string.paste);
        m.add(0,android.R.id.pasteAsPlainText,1,"粘贴为纯文本");
        m.add(0,android.R.id.selectAll,2,android.R.string.selectAll);
        m.add(0,android.R.id.copy,3,android.R.string.copy);
        m.add(0,android.R.id.cut,4,android.R.string.cut);
        m.add(0,99,5,Clips.enabled()?"暂停记录剪贴板":"恢复记录剪贴板");
        menu.setOnMenuItemClickListener(new android.widget.PopupMenu.OnMenuItemClickListener(){
            public boolean onMenuItemClick(MenuItem item){
                if(item.getItemId()==99)Clips.toggle();
                else if(s.isInputViewShown() && s.getCurrentInputConnection()==ic)
                    ic.performContextMenuAction(item.getItemId());
                return true;
            }
        });
        try{menu.show();}catch(WindowManager.BadTokenException ignored){}
        return true;
    }
    public static String get(String k){return get(k,"");}
    public static String get(String k,String def) {
        switch(k){
            case "ro.csc.country_code":case "persist.omc.country_code": return "China";
            case "ro.csc.countryiso_code":case "persist.sys.selected_country_iso": return "CN";
            case "ro.csc.sales_code":case "persist.omc.sales_code": return "CHC";
            case "ro.build.version.oneui":return "80500";
            case "ro.build.version.sep":return "170500";
            case "ro.build.type":return Build.TYPE;
            case "ro.product_ship":return "true";
            case "ro.build.characteristics":return "phone";
            case "ro.product.device":return Build.DEVICE;
            case "ro.product.name":return Build.PRODUCT;
            case "ro.hardware":return Build.HARDWARE;
            case "ro.board.platform":return "mt6983";
            case "ro.product.first_api_level":return "31";
            case "SEC_FLOATING_FEATURE_SIP_CONFIG_PACKAGE_NAME":return PKG;
            case "SEC_FLOATING_FEATURE_SIP_CONFIG_HWR_ENGINE":return "SSHWRPANEL";
            case "SEC_FLOATING_FEATURE_SIP_CONFIG_PREDICTION_ENGINE":return "XT9";
            case "CscFeature_Sip_ConfigPredictionEngine":return "SWIFTKEY";
            case "SEC_FLOATING_FEATURE_SIP_SUPPORT_CURSOR_CONTROL":
            case "SEC_FLOATING_FEATURE_COMMON_DISABLE_NATIVE_AI":
            case "CscFeature_Sip_SupportBlockNetwork":return "true";
            case "SEC_FLOATING_FEATURE_CONTACTS_CONFIG_PACKAGE_NAME":return "com.android.contacts";
            case "SEC_FLOATING_FEATURE_CALENDAR_CONFIG_PACKAGE_NAME":return "com.android.calendar";
            case "SEC_FLOATING_FEATURE_MESSAGE_CONFIG_PACKAGE_NAME":return "com.android.mms";
            default: return def;
        }
    }
    public static boolean getBoolean(String k,boolean def){return Boolean.parseBoolean(get(k,Boolean.toString(def)));}
    public static int getInt(String k,int def){try{return Integer.parseInt(get(k));}catch(Exception e){return def;}}
    public static String getSalesCode(){return "CHC";}
    public static int semGetIntForUser(ContentResolver r,String k,int def,int user){
        return SystemgetInt(r,k,def);
    }
    private static int asInt(String val,int fallback){
        try{return Integer.parseInt(val);}catch(Exception e){return fallback;}
    }
    private static String read(ContentResolver r,String k,String namespace){
        if("default_input_method".equals(k))return currentIme();
        if(local!=null&&local.contains(namespace+k))return local.getString(namespace+k,null);
        try{
            if("enabled_input_methods".equals(k)){
                List<String> ids=new ArrayList<>();
                for(android.view.inputmethod.InputMethodInfo i:app.getSystemService(android.view.inputmethod.InputMethodManager.class).getEnabledInputMethodList())ids.add(i.getId());
                String active=currentIme();
                if(!active.isEmpty() && !ids.contains(active))ids.add(active);
                return android.text.TextUtils.join(":",ids);
            }
            if("Secure".equals(namespace))return android.provider.Settings.Secure.getString(r,k);
            if("Global".equals(namespace))return android.provider.Settings.Global.getString(r,k);
            return android.provider.Settings.System.getString(r,k);
        }catch(SecurityException ignored){return null;}
    }
    private static boolean write(String ns,String k,String v){
        if(local==null)return false;
        local.edit().putString(ns+k,v).apply();
        return true;
    }
    public static String SecuregetString(ContentResolver r,String k){return read(r,k,"Secure");}
    public static int SecuregetInt(ContentResolver r,String k,int def){return asInt(read(r,k,"Secure"),def);}
    public static int SecuregetInt(ContentResolver r,String k){return SecuregetInt(r,k,0);}
    public static boolean SecureputInt(ContentResolver r,String k,int v){return write("Secure",k,Integer.toString(v));}
    public static boolean SecureputString(ContentResolver r,String k,String v){return write("Secure",k,v);}
    public static String GlobalgetString(ContentResolver r,String k){return read(r,k,"Global");}
    public static int GlobalgetInt(ContentResolver r,String k,int def){return asInt(read(r,k,"Global"),def);}
    public static int GlobalgetInt(ContentResolver r,String k){return GlobalgetInt(r,k,0);}
    public static boolean GlobalputInt(ContentResolver r,String k,int v){return write("Global",k,Integer.toString(v));}
    public static boolean GlobalputString(ContentResolver r,String k,String v){return write("Global",k,v);}
    public static String SystemgetString(ContentResolver r,String k){return read(r,k,"System");}
    public static int SystemgetInt(ContentResolver r,String k,int def){return asInt(read(r,k,"System"),def);}
    public static int SystemgetInt(ContentResolver r,String k){return SystemgetInt(r,k,0);}
    public static boolean SystemputInt(ContentResolver r,String k,int v){return write("System",k,Integer.toString(v));}
    public static boolean SystemputString(ContentResolver r,String k,String v){return write("System",k,v);}
    public static int semGetVibrationIndex(int i){return HapticFeedbackConstants.KEYBOARD_TAP;}
    public static int semGetSupportedVibrationType(Vibrator v){return v!=null && v.hasVibrator()?3:0;}
    public static String currentIme(){
        if(app==null)return "";
        if(Build.VERSION.SDK_INT>=34){
            android.view.inputmethod.InputMethodInfo current=app.getSystemService(android.view.inputmethod.InputMethodManager.class).getCurrentInputMethodInfo();
            if(current!=null)return current.getId();
        }
        String current=android.provider.Settings.Secure.getString(app.getContentResolver(),"default_input_method");
        return current==null?"":current;
    }
    public static String enabledIme(){
        if(app==null)return "";
        String ids=read(app.getContentResolver(),"enabled_input_methods","Secure");
        return ids==null?"":ids;
    }
    public static VibrationEffect semCreateWaveform(int i,int n){return VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK);}
    public static void semSetMarginsRelative(ViewGroup.MarginLayoutParams p,int start,int top,int end,int bottom){
        p.setMarginStart(start);p.topMargin=top;p.setMarginEnd(end);p.bottomMargin=bottom;
    }
    public static int density(){return Resources.getSystem().getDisplayMetrics().densityDpi;}
    public static void size(android.graphics.Point p){
        android.util.DisplayMetrics dm=Resources.getSystem().getDisplayMetrics();
        p.set(dm.widthPixels,dm.heightPixels);
    }
    public static Intent registerReceiver(Context c,BroadcastReceiver r,IntentFilter f){
        return c.registerReceiver(r,f,Context.RECEIVER_NOT_EXPORTED);
    }
    public static Intent registerReceiver(Context c,BroadcastReceiver r,IntentFilter f,String perm, Handler h){
        return c.registerReceiver(r,f,perm,h,Context.RECEIVER_NOT_EXPORTED);
    }
    public static List<?> semQueryIntentActivitiesAsUser(android.content.pm.PackageManager pm,Intent i,int flags,int u){
        return pm.queryIntentActivities(i,flags);
    }
    public static int semGetUserId(int uid){return uid/100000;}
    public static int semGetMyUserId(){return android.os.Process.myUid()/100000;}
    public static int semGetIdentifier(UserHandle u){return semGetMyUserId();}
    public static float semGetSituationVolume(AudioManager a,int stream,int type){return 0.4f;}
    public static int semGetStreamType(int i){return AudioManager.STREAM_SYSTEM;}
    public static void semOverridePendingTransition(android.app.Activity a,int i,int j){a.overridePendingTransition(i,j);}
}
