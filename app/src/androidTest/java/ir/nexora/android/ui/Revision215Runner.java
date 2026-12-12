package ir.nexora.android.ui;
import android.app.*;import android.content.*;import android.os.*;import android.view.*;import android.widget.*;import android.graphics.Bitmap;
import ir.nexora.android.core.*;import java.io.*;import java.util.*;

/** Exercises display translation and real list interaction on Android. Demo profiles only. */
public final class Revision215Runner extends Instrumentation {
  MainActivity a;Store store;int checks;
  public void onCreate(Bundle b){super.onCreate(b);start();}
  void check(boolean ok,String label){if(!ok)throw new AssertionError(label);checks++;Bundle b=new Bundle();b.putString("stream","PASS "+label+"\n");sendStatus(0,b);}
  boolean text(View v,String needle){if(v instanceof TextView&&((TextView)v).getText().toString().contains(needle))return true;if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++)if(text(((ViewGroup)v).getChildAt(i),needle))return true;return false;}
  ListView list(View v){if(v instanceof ListView)return (ListView)v;if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){ListView found=list(((ViewGroup)v).getChildAt(i));if(found!=null)return found;}return null;}
  Dialog sheet(){try{java.lang.reflect.Field f=MainActivity.class.getDeclaredField("activeSheet");f.setAccessible(true);return (Dialog)f.get(a);}catch(Exception e){throw new RuntimeException(e);}}
  void shot(String name)throws Exception{waitForIdleSync();SystemClock.sleep(400);try(OutputStream out=new FileOutputStream(new File(getTargetContext().getFilesDir(),"215-"+name+".png"))){getUiAutomation().takeScreenshot().compress(Bitmap.CompressFormat.PNG,100,out);}}
  void settle(){waitForIdleSync();SystemClock.sleep(700);waitForIdleSync();}
  public void onStart(){Bundle result=new Bundle();try{
    store=Store.get(getTargetContext());store.prefs.edit().clear().putString("language","fa").putString("theme","original").putBoolean("batteryPromptShown",true).putBoolean("widgetSetup214",true).putBoolean("autoSubscriptions",false).commit();
    synchronized(store){store.profiles.clear();store.groups.clear();}store.save();
    String[] names={"🇯🇵 𝐉𝐚𝐩𝐚𝐧 | NEW TLS","🇨🇦 C\u200Ba\u200Cnada | Gaming","🇧🇷 Brazil | High Speed","🇹🇷 Türkiye | Private","🇿🇦 South Africa | Free","🇦🇺 Australia | Premium"};
    String uuid="11111111-1111-4111-8111-111111111111";
    String[] links={"vless://"+uuid+"@demo.example.invalid:443?security=tls","trojan://demo@demo.example.invalid:443","hy2://demo@demo.example.invalid:443","tuic://"+uuid+":demo@demo.example.invalid:443","anytls://demo@demo.example.invalid:443","ss://YWVzLTEyOC1nY206ZGVtbw@demo.example.invalid:443"};
    List<Profile> profiles=new ArrayList<>();for(int i=0;i<names.length;i++){Profile p=ExternalProfiles.parseOrV2Ray(links[i]+"#"+java.net.URLEncoder.encode(names[i],"UTF-8").replace("+","%20"));profiles.add(p);}String originalRaw=profiles.get(0).raw;store.add(profiles);store.select(profiles.get(0));
    a=(MainActivity)startActivitySync(new Intent(getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));settle();
    check(text(a.getWindow().getDecorView(),"ژاپن جدید TLS"),"home translates decorated Japanese profile");shot("home");
    runOnMainSync(()->a.pageForTest("servers"));settle();
    check(list(a.getWindow().getDecorView()).getAdapter().getCount()==6,"six imported profiles appear in recycled list");
    check(text(a.getWindow().getDecorView(),"ژاپن جدید TLS")&&text(a.getWindow().getDecorView(),"کانادا بازی"),"different protocols share Persian display path");
    check(profiles.get(0).name.equals(names[0])&&profiles.get(0).raw.equals(originalRaw),"display does not mutate source title or configuration");shot("servers");
    runOnMainSync(()->a.selectServer(profiles.get(1)));settle();check(store.selected().id.equals(profiles.get(1).id),"row selection changes selected profile");
    runOnMainSync(()->a.importDialog(""));settle();View content=sheet().getWindow().getDecorView();
    for(String title:new String[]{"لینک اشتراک یا کانفیگ","اسکن QRCode","فایل OpenVPN یا WireGuard","SSH","DNSTT"})check(text(content,title),"import list retains "+title);
    check(content.findViewWithTag("import-choice:link")!=null&&content.findViewWithTag("import-choice:qr")!=null,"import actions are individually accessible rows");shot("import");runOnMainSync(()->sheet().dismiss());
    final AlertDialog[] entry=new AlertDialog[1];runOnMainSync(()->entry[0]=a.rawImportDialog(""));settle();
    runOnMainSync(()->{AlertDialog dialog=entry[0];EditText value=dialog.getWindow().getDecorView().findViewWithTag("import:value");value.setText("trojan://demo@demo.example.invalid:443#%F0%9F%87%A6%F0%9F%87%B7%20Argentina%20NEW");dialog.getButton(-1).performClick();});
    for(int i=0;i<80&&store.snapshot().size()!=7;i++)SystemClock.sleep(250);settle();
    check(store.snapshot().size()==7&&list(a.getWindow().getDecorView()).getAdapter().getCount()==7,"actual pasted link adds a profile and returns to the list");
    check(CountryNames.profileLabel(store.snapshot().get(6),true,false).contains("آرژانتین جدید"),"pasted profile receives the same translation");
    store.prefs.edit().putString("theme","chalk").commit();runOnMainSync(()->a.pageForTest("servers"));settle();shot("chalk-servers");
    store.prefs.edit().putString("language","en").putString("theme","original").commit();runOnMainSync(()->{Language.load(a);a.pageForTest("servers");});settle();check(text(a.getWindow().getDecorView(),"Japan"),"English layout keeps English country names");shot("english-servers");
    store.prefs.edit().putString("language","fa").commit();runOnMainSync(()->{Language.load(a);a.pageForTest("servers");});settle();
    result.putString("stream","PASS "+checks+" revision215 Android checks\n");finish(Activity.RESULT_OK,result);
  }catch(Throwable e){result.putString("stream","FAIL "+android.util.Log.getStackTraceString(e));finish(Activity.RESULT_CANCELED,result);}}
}
