package local.x80.keyboardtest;
import android.app.Activity;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import android.graphics.*;
import android.os.*;
import android.content.*;
public class Test extends Activity implements View.OnClickListener,OnReceiveContentListener {
 Button sample;
 int step;
 final String marker="x80.test.ink.5d829";
 public void onClick(View v){
    ClipboardManager cm=getSystemService(ClipboardManager.class);
    ClipDescription desc=cm.getPrimaryClipDescription();
    if(cm.hasPrimaryClip() && (desc==null||!marker.equals(desc.getLabel()))){
       sample.setText("已保留现有内容");return;
    }
    if(v.getId()==91){
        android.net.Uri u=android.net.Uri.parse("content://local.x80.keyboardtest.sample/test.png");
        cm.setPrimaryClip(ClipData.newUri(getContentResolver(),marker,u));sample.setText("已复制图片");return;
    }
    String[] texts={"你好，三星键盘","Vivo X80 · 离线输入","敏感内容测试","今天一起去看电影吧！","hello@example.com","https://example.com","北京市示例区测试路18号","010-55550123","验证码 123456"};
    if(step>=texts.length||v.getId()==90){
        if(desc!=null)cm.clearPrimaryClip();
        step=0;sample.setText("示例已清除");return;
    }
    ClipData clip=ClipData.newPlainText(marker,texts[step]);
    if(step==2){
        PersistableBundle b=new PersistableBundle();b.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE,true);
        clip.getDescription().setExtras(b);
    }
    cm.setPrimaryClip(clip);
    sample.setText("已复制示例 "+(++step));
 }
 public ContentInfo onReceiveContent(View view,ContentInfo info){
    android.net.Uri u=info.getClip().getItemAt(0).getUri();
    if(u==null)return info;
    try(java.io.InputStream stream=getContentResolver().openInputStream(u)){
        Bitmap b=BitmapFactory.decodeStream(stream);
        if(b!=null && b.getWidth()==480 && b.getHeight()==240){
            ((EditText)view).append("【已收到图片 480×240】");return null;
        }
    }catch(Exception ignored){}
    sample.setText("未读取到示例图");return info;
 }
 LinearLayout column;
 int px(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
 void label(String s,int size,int color,int h){
    TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);
    v.setGravity(Gravity.CENTER_VERTICAL);
    column.addView(v,-1,px(h));
 }
 EditText field(String hint,int type,int h){
    EditText e=new EditText(this);
    e.setInputType(type);e.setTextSize(18);e.setHint(hint);e.setHintTextColor(0xFF80888F);
    e.setPadding(px(13),px(8),px(12),px(8));
    e.setBackgroundColor(0xff24272b);e.setTextColor(Color.WHITE);
    e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
    column.addView(e,-1,px(h));return e;
 }
 public void onCreate(Bundle state){
    super.onCreate(state);
    column=new LinearLayout(this);column.setOrientation(LinearLayout.VERTICAL);
    column.setPadding(px(22),px(49),px(22),0);column.setBackgroundColor(0xff111315);
    label("键盘输入测试",22,Color.WHITE,48);
    label("多行文本",14,0xFFa0c8ff,35);
    EditText first=field("中文、英文、表情",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE,85);
    first.setOnReceiveContentListener(new String[]{"image/*"},this);
    label("数字",14,0xFFa0c8ff,39);
    field("0–9",InputType.TYPE_CLASS_NUMBER,51);
    label("电子邮箱",14,0xFFa0c8ff,39);
    field("example@example.com",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,51);
    LinearLayout controls=new LinearLayout(this);
    sample=new Button(this);sample.setText("复制示例");sample.setOnClickListener(this);
    controls.addView(sample,px(130),px(49));
    Button pic=new Button(this);pic.setText("图片");pic.setId(91);pic.setOnClickListener(this);
    controls.addView(pic,px(75),px(49));
    Button clear=new Button(this);clear.setText("清除示例");clear.setId(90);clear.setOnClickListener(this);
    controls.addView(clear,px(105),px(49));
    column.addView(controls);
    setContentView(column);
    first.requestFocus();
 }
}
