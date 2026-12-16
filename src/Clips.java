package port;
import android.app.KeyguardManager;
import android.content.*;
import android.inputmethodservice.InputMethodService;
import android.os.*;
import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import android.view.*;
import java.util.*;
import android.net.Uri;
import android.graphics.BitmapFactory;
import java.io.*;
import java.lang.ref.WeakReference;
import java.util.concurrent.*;
import java.util.regex.Pattern;

/** Bridge Android's default IME clipboard events to HoneyBoard's own local repository. */
public final class Clips implements ClipboardManager.OnPrimaryClipChangedListener {
    private static final Clips observer=new Clips();
    private static final Executor io=Executors.newSingleThreadExecutor();
    private static final Pattern code=Pattern.compile("(?i)(?:验证码|校验码|动态码|动态口令|登录码|一次性密码|verification code|security code|passcode|\\bOTP\\b)|^\\s*\\d{4,8}\\s*$");
    private static long lastTimestamp;
    private static WeakReference<InputMethodService> service;
    private static ClipboardManager clipboard;
    private static final String PREF="x80_text_history";
    public static boolean confirm(View anchor,android.app.Dialog dialog){
        Window w=dialog.getWindow();
        if(w==null||!anchor.isAttachedToWindow())return false;
        WindowManager.LayoutParams p=w.getAttributes();
        p.type=WindowManager.LayoutParams.TYPE_APPLICATION_ATTACHED_DIALOG;
        p.token=anchor.getWindowToken();
        w.setAttributes(p);
        try{dialog.show();return true;}catch(WindowManager.BadTokenException ended){return false;}
    }
    private static final Pattern link=Pattern.compile("(?i)https?://[^\\s]+|(?<![\\w@.])(?:[a-z0-9-]{1,63}\\.){1,6}[a-z]{2,24}\\b");
    private static final Pattern phone=Pattern.compile("(?<![\\d.])(?:\\+?86[ -]?)?(?:1[3-9]\\d[ -]?\\d{4}[ -]?\\d{4}|0\\d{2,3}[ -]?\\d{7,8}|400[ -]?\\d{3}[ -]?\\d{4})(?!\\d)");
    private static final Pattern address=Pattern.compile("[\\u4E00-\\u9FFF]{2,12}(?:省|市|区|县|镇|街道|乡).{2,32}(?:路|街|巷|村|弄|小区|大厦|大道|号)|[\\u4E00-\\u9FFF]{2,10}(?:路|大街|大道)\\d{1,6}号");
    public static Set<String> categories(String text){
        Set<String> result=new HashSet<>();
        String sample=text.substring(0,Math.min(text.length(),4096));
        if(android.util.Patterns.EMAIL_ADDRESS.matcher(sample).find())result.add("email_address");
        if(link.matcher(sample).find())result.add("url");
        if(phone.matcher(sample).find())result.add("phone_number");
        if(address.matcher(sample).find())result.add("map_address");
        return result;
    }
    public static boolean isPrivateCaller(Context c,String name){
        return c!=null && Binder.getCallingUid()==android.os.Process.myUid()
                && Compat.PKG.equals(name) && name.equals(c.getPackageName());
    }
    public static void attach(InputMethodService s){
        service=new WeakReference<>(s);
        if(clipboard==null){
            clipboard=s.getApplicationContext().getSystemService(ClipboardManager.class);
            if(clipboard!=null)clipboard.addPrimaryClipChangedListener(observer);
        }
    }
    static boolean enabled(){return Compat.local.getBoolean(PREF,true);}
    static void toggle(){Compat.local.edit().putBoolean(PREF,!enabled()).apply();}
    private boolean allowed(InputMethodService s){
        if(!enabled()||s==null||!Compat.currentIme().startsWith(Compat.PKG+"/"))return false;
        if(!s.getSystemService(UserManager.class).isUserUnlocked()||s.getSystemService(KeyguardManager.class).isDeviceLocked())return false;
        EditorInfo info=s.getCurrentInputEditorInfo();
        if(info==null||!s.isInputViewShown())return true;
        int type=info.inputType&(InputType.TYPE_MASK_CLASS|InputType.TYPE_MASK_VARIATION);
        return (info.imeOptions&EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)==0
            &&type!=(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD)
            &&type!=(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
            &&type!=(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)
            &&type!=(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);
    }
    private boolean supported(ClipDescription desc){
        if(desc==null||(!desc.hasMimeType("text/*")&&!desc.hasMimeType("image/*")))return false;
        PersistableBundle flags=desc.getExtras();
        return flags==null||!flags.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE);
    }
    private static boolean validFormat(String mime){
        return "image/png".equals(mime)||"image/jpeg".equals(mime)||"image/webp".equals(mime)||"image/gif".equals(mime);
    }
    public static boolean readable(Context context,Uri uri){
        if(uri==null||!"content".equals(uri.getScheme())||uri.getAuthority()==null||
                uri.getAuthority().contains(Compat.PKG))return false;
        return context.checkUriPermission(uri,android.os.Process.myPid(),android.os.Process.myUid(),
               Intent.FLAG_GRANT_READ_URI_PERMISSION)==android.content.pm.PackageManager.PERMISSION_GRANTED;
    }
    public static boolean copyImage(Context context,Uri uri,File dst){
        if(!readable(context,uri))return false;
        try{
            try(InputStream in=context.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(dst)){
                if(in==null)return false;
                int total=0,n;
                byte[] buf=new byte[32768];
                while((n=in.read(buf))>0){
                    total+=n;
                    if(total>12*1024*1024)return false;
                    out.write(buf,0,n);
                }
            }
            BitmapFactory.Options bounds=new BitmapFactory.Options();
            bounds.inJustDecodeBounds=true;
            BitmapFactory.decodeFile(dst.getPath(),bounds);
            return validFormat(bounds.outMimeType)&&bounds.outWidth>0&&bounds.outHeight>0
                   &&(long)bounds.outWidth*bounds.outHeight<=20000000L;
        }catch(IOException|RuntimeException ignored){return false;}
    }
    public void onPrimaryClipChanged(){
        try{
            if(!allowed(service.get())||!supported(clipboard.getPrimaryClipDescription()))return;
            ClipData data=clipboard.getPrimaryClip();
            if(data==null||data.getItemCount()==0||!supported(data.getDescription()))return;
            long timestamp=data.getDescription().getTimestamp();
            if(timestamp>0 && timestamp==lastTimestamp)return;
            lastTimestamp=timestamp;
            final Uri image=data.getDescription().hasMimeType("image/*")?data.getItemAt(0).getUri():null;
            final ContentValues row=new ContentValues();
            if(image!=null){
                if(!readable(Compat.app,image))return;
                row.put("type",2);
                row.put("clip_uri",image.toString());
                row.put("clip_text","");
            }else{
                CharSequence value=data.getItemAt(0).getText();
                if(value==null||value.length()>32768)return;
                String text=value.toString();
                if(text.trim().isEmpty()||code.matcher(text).find())return;
                row.put("clip_text",text);
                row.put("clip_mimetypes","text/plain");
                row.put("type",1);
            }
            row.put("time_stamp",System.currentTimeMillis());
            row.put("caller_app_uid",android.os.Process.myUid());
            row.put("user_id",android.os.Process.myUserHandle().hashCode());
            row.put("clip_label","");
            row.put("skip_continuity",true);
            row.put("is_migration",true);
            io.execute(new Runnable(){public void run(){
                try{
                    if(image!=null){
                        String mime=Compat.app.getContentResolver().getType(image);
                        if(!validFormat(mime))return;
                        row.put("clip_mimetypes",mime);
                    }
                    if(enabled())Compat.app.getContentResolver().insert(
                        android.net.Uri.parse("content://"+Compat.PKG+".provider.RichcontentProvider/clipboard"),row);
                }
                catch(RuntimeException e){android.util.Log.w("X80","Clipboard store unavailable: "+e.getClass().getSimpleName());}
            }});
        }catch(RuntimeException e){android.util.Log.w("X80","Clipboard unavailable: "+e.getClass().getSimpleName());}
    }
}
