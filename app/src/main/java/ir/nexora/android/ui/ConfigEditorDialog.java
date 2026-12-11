package ir.nexora.android.ui;

import android.app.*;
import android.content.*;
import android.view.*;
import android.widget.*;
import ir.nexora.android.core.*;
import java.util.*;

/** A form draft stays separate from the saved/running configuration until Save succeeds. */
final class ConfigEditorDialog {
  final MainActivity a;final Profile original;ProfileEditor model;AlertDialog dialog;
  final Map<String,EditText> fields=new LinkedHashMap<>();LinearLayout content;EditText raw;String rawSource;
  ConfigEditorDialog(MainActivity a,Profile p){this.a=a;original=p;rawSource=p.raw;}
  void show(){
    try{model=new ProfileEditor(original);}catch(Exception e){a.toast(MainActivity.tx("کانفیگ خوانده نشد","Cannot read configuration"));return;}
    ScrollView scroll=new ScrollView(a);content=a.column();content.setPadding(a.dp(20),a.dp(8),a.dp(20),a.dp(12));scroll.addView(content);build();
    dialog=new AlertDialog.Builder(a).setTitle(MainActivity.tx("ویرایش کانفیگ · ","Edit configuration · ")+original.protocolLabel()).setView(scroll)
        .setNegativeButton(MainActivity.tx("بستن","Close"),null).setPositiveButton(MainActivity.tx("ذخیره","Save"),null).create();
    dialog.setOnShowListener(d->dialog.getButton(-1).setOnClickListener(v->save()));dialog.show();
    dialog.getWindow().setBackgroundDrawable(a.shape(MainActivity.BG,18));
    dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
  }
  void build(){
    fields.clear();content.removeAllViews();
    TextView notice=a.text(MainActivity.tx("ویرایش اتصال را قطع نمی‌کند. تغییرات ذخیره‌شده در اتصال بعدی اعمال می‌شوند.","Editing keeps the current connection. Saved changes apply on the next connection."),13,MainActivity.MUTED,false);a.right(notice);content.addView(notice);
    field(content,"name",MainActivity.tx("نام","Name"),model.name,false);
    if(!model.structured){
      if(original.protocol.equals("openvpn") && OpenVpnConfigBuilder.needsCredentials(original)){
        field(content,"openvpn-user",MainActivity.tx("نام کاربری OpenVPN","OpenVPN username"),a.getSharedPreferences("settings",0).getString("openvpn-user:"+original.id,""),false);
        field(content,"openvpn-pass",MainActivity.tx("رمز عبور OpenVPN","OpenVPN password"),a.getSharedPreferences("settings",0).getString("openvpn-pass:"+original.id,""),false)
            .setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
      }
      raw=field(content,"raw",MainActivity.tx("متن کامل کانفیگ","Complete configuration"),rawSource,true);return;
    }
    field(content,"host",MainActivity.tx("آدرس سرور","Server address"),model.host,false);
    if(!model.protocol.equals("dnstt"))field(content,"port",MainActivity.tx("پورت","Port"),model.port,false).setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
    if(model.protocol.equals("ss")){
      field(content,"cipher",MainActivity.tx("روش رمزنگاری","Encryption method"),model.cipher,false);field(content,"password",MainActivity.tx("رمز","Password"),model.password,false);
    }else{
      field(content,"credential",MainActivity.tx("شناسه / رمز / کلید","ID / password / key"),model.credential,false);
      if(model.protocol.equals("tuic")||model.protocol.equals("ssh"))field(content,"password",MainActivity.tx("رمز","Password"),model.password,false);
    }
    List<String> main=new ArrayList<>();
    boolean transport=Arrays.asList("vless","vmess","trojan").contains(model.protocol);
    if(transport){
      parameter(model.protocol.equals("vmess")?"scy":"encryption",MainActivity.tx("رمزنگاری","Encryption"),model.protocol.equals("vmess")?"auto":"none");main.add(model.protocol.equals("vmess")?"scy":"encryption");
      if(model.protocol.equals("vless")){parameter("flow","Flow","");main.add("flow");}
      String net=model.protocol.equals("vmess")?"net":"type",tls=model.protocol.equals("vmess")?"tls":"security",header=model.protocol.equals("vmess")?"type":"headerType";
      parameter(net,MainActivity.tx("نوع انتقال","Transport"),"tcp");main.add(net);
      parameter(tls,"TLS / Reality",model.protocol.equals("trojan")?"tls":"none");main.add(tls);
      parameter(header,MainActivity.tx("هدر انتقال","Header type"),"none");main.add(header);
      for(String[] item:new String[][]{{"host",MainActivity.tx("هاست انتقال","Transport host")},{"path",MainActivity.tx("مسیر","Path")},{"sni","SNI"},{"fp",MainActivity.tx("اثر انگشت TLS","TLS fingerprint")},{"alpn","ALPN"},{"pbk",MainActivity.tx("کلید عمومی Reality","Reality public key")},{"sid",MainActivity.tx("شناسه کوتاه Reality","Reality short ID")},{"spx","SpiderX"}}){parameter(item[0],item[1],"");main.add(item[0]);}
    }
    TextView advanced=a.actionButton(MainActivity.tx("پیشرفته و لینک کامل ▾","Advanced and complete link ▾"),()->{});content.addView(advanced);
    LinearLayout extra=a.column();extra.setVisibility(View.GONE);content.addView(extra);advanced.setOnClickListener(v->extra.setVisibility(extra.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE));
    for(Map.Entry<String,String> entry:model.parameters.entrySet())if(!main.contains(entry.getKey()))field(extra,"q:"+entry.getKey(),entry.getKey(),entry.getValue(),false);
    raw=field(extra,"raw",MainActivity.tx("لینک کامل؛ پس از تغییر «خواندن لینک» را بزنید","Complete link; tap Read link after editing"),rawSource,true);
    extra.addView(a.actionButton(MainActivity.tx("خواندن لینک و پرکردن فیلدها","Read link into fields"),()->{
      try{String candidate=raw.getText().toString();ProfileEditor loaded=new ProfileEditor(ExternalProfiles.parseOrV2Ray(candidate));rawSource=candidate;model=loaded;build();}catch(Exception error){raw.setError(MainActivity.tx("لینک معتبر نیست","Invalid link"));}
    }));
    extra.addView(a.actionButton(MainActivity.tx("ساخت و کپی لینک از فیلدها","Build and copy link from fields"),()->{
      try{readFields();String link=model.profile().raw;raw.setText(link);a.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Nexora",link));a.toast(MainActivity.tx("کپی شد","Copied"));}catch(Exception error){a.toast(MainActivity.tx("فیلدهای کانفیگ معتبر نیستند","Configuration fields are invalid"));}
    }));
  }
  void parameter(String key,String label,String fallback){field(content,"q:"+key,label,model.get(key,fallback),false);}
  EditText field(LinearLayout parent,String key,String label,String value,boolean multiline){
    TextView title=a.text(label,12,MainActivity.MUTED,false);a.right(title);a.gap(parent,9);parent.addView(title);
    EditText input=a.input(label,value,multiline);
    String[] choices=null;
    if(key.equals("q:security")||key.equals("q:tls"))choices=new String[]{"none","tls","reality"};
    else if(key.equals("q:net")||key.equals("q:type")&&!model.protocol.equals("vmess"))choices=new String[]{"tcp","ws","grpc","httpupgrade","xhttp","kcp","quic"};
    else if(key.equals("q:headerType")||key.equals("q:type")&&model.protocol.equals("vmess"))choices=new String[]{"none","http"};
    if(choices!=null){AutoCompleteTextView picker=new AutoCompleteTextView(a);picker.setTextColor(MainActivity.INK);picker.setHintTextColor(MainActivity.MUTED);picker.setTextSize(16);picker.setPadding(a.dp(12),a.dp(10),a.dp(12),a.dp(10));picker.setBackground(a.shape(MainActivity.CARD,12));picker.setSingleLine(true);picker.setCompoundDrawablesWithIntrinsicBounds(0,0,android.R.drawable.arrow_down_float,0);picker.setCompoundDrawablePadding(a.dp(8));picker.setThreshold(0);picker.setAdapter(new ArrayAdapter<>(a,android.R.layout.simple_dropdown_item_1line,choices));picker.setText(value,false);picker.setOnClickListener(v->picker.showDropDown());input=picker;}
    input.setTextDirection(key.equals("name")?View.TEXT_DIRECTION_FIRST_STRONG:View.TEXT_DIRECTION_LTR);input.setTag("editor:"+key);fields.put(key,input);parent.addView(input);return input;
  }
  String value(String key){EditText input=fields.get(key);return input==null?"":input.getText().toString();}
  void readFields(){
    model.name=value("name");model.host=value("host");model.port=value("port");model.credential=value("credential");model.password=value("password");model.cipher=value("cipher");
    for(Map.Entry<String,EditText> entry:fields.entrySet())if(entry.getKey().startsWith("q:")){
      String key=entry.getKey().substring(2),value=entry.getValue().getText().toString();
      if(!value.isEmpty()||model.parameters.containsKey(key))model.parameters.put(key,value);
    }
  }
  void save(){
    try{
      Profile next;
      if(model.structured){readFields();next=model.profile();}else{next=ExternalProfiles.parseOrV2Ray(value("raw"));next.name=value("name");}
      if(fields.containsKey("openvpn-user") && (value("openvpn-user").trim().isEmpty()!=value("openvpn-pass").isEmpty())){
        fields.get("openvpn-user").setError(MainActivity.tx("نام کاربری و رمز را با هم وارد کنید","Enter both username and password"));return;
      }
      dialog.getButton(-1).setEnabled(false);
      a.saveEditedProfile(original,next,()->{
        if(next.protocol.equals("openvpn") && fields.containsKey("openvpn-user"))
          a.getSharedPreferences("settings",0).edit().putString("openvpn-user:"+next.id,value("openvpn-user").trim()).putString("openvpn-pass:"+next.id,value("openvpn-pass")).apply();
        dialog.dismiss();
      },()->dialog.getButton(-1).setEnabled(true));
    }catch(Exception error){a.toast(MainActivity.tx("فیلدها معتبر نیستند؛ آدرس، پورت و اطلاعات اتصال را بررسی کنید","Invalid fields; check address, port and connection settings"));}
  }
}
