package ir.nexora.android.ui;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.graphics.Bitmap;
import ir.nexora.android.core.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Exercises real Android forms, theme switches and provider HTTP metadata in the debug package. */
public final class Audit212Runner extends Instrumentation {
  MainActivity a; Store store; int checks; AlertDialog dialog;
  public void onCreate(Bundle args){super.onCreate(args);start();}
  void check(boolean ok,String label){if(!ok)throw new AssertionError(label);checks++;Bundle b=new Bundle();b.putString("stream","PASS "+label+"\n");sendStatus(0,b);}
  void shot(String name)throws Exception{waitForIdleSync();SystemClock.sleep(150);try(OutputStream out=new FileOutputStream(new File(getTargetContext().getFilesDir(),name+".png"))){getUiAutomation().takeScreenshot().compress(Bitmap.CompressFormat.PNG,100,out);}}
  boolean text(View v,String value){if(v instanceof TextView&&((TextView)v).getText().toString().contains(value))return true;if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++)if(text(((ViewGroup)v).getChildAt(i),value))return true;return false;}
  public void onStart(){Bundle result=new Bundle();try{
    store=Store.get(getTargetContext());store.prefs.edit().clear().putString("language","fa").putBoolean("batteryPromptShown",true).putBoolean("autoSubscriptions",false).commit();
    synchronized(store){store.profiles.clear();store.groups.clear();}store.save();
    a=(MainActivity)startActivitySync(new Intent(getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();
    String input="\uFEFF\u2066vless://11111111-1111-4111-8111-111111111111@example.org:443?security=none#\u2069";
    runOnMainSync(()->dialog=a.rawImportDialog(input));
    check(((EditText)dialog.findViewById(android.R.id.content).findViewWithTag("import:name")).getText().length()==0,"clipboard import permits an empty optional name");
    runOnMainSync(()->dialog.getButton(-1).performClick());
    long end=SystemClock.elapsedRealtime()+12000;while(dialog.isShowing()&&SystemClock.elapsedRealtime()<end)SystemClock.sleep(60);
    check(!dialog.isShowing()&&store.snapshot().size()==1,"clipboard controls and empty fragment import successfully without a name");
    check(store.snapshot().get(0).name.equals("example.org"),"missing profile title falls back to the server host");
    check(!store.groups.get(0).optString("name").isEmpty(),"unnamed batch receives a visible group title");
    runOnMainSync(()->dialog=a.rawImportDialog("invalid configuration"));runOnMainSync(()->dialog.getButton(-1).performClick());
    SystemClock.sleep(400);waitForIdleSync();
    check(dialog.isShowing()&&((EditText)dialog.findViewById(android.R.id.content).findViewWithTag("import:value")).getError()!=null,"invalid clipboard text stays editable and displays a field error");
    runOnMainSync(dialog::dismiss);
    String raw="trojan://secret@example.org:443#DE%20GERMNAY";
    ExecutorService http=Executors.newSingleThreadExecutor();
    try(ServerSocket listener=new ServerSocket(0,4,InetAddress.getByName("127.0.0.1"))){
      Future<?> response=http.submit(()->{try(Socket s=listener.accept()){
        BufferedReader reader=new BufferedReader(new InputStreamReader(s.getInputStream(),StandardCharsets.US_ASCII));String line;while((line=reader.readLine())!=null&&!line.isEmpty()){}
        byte[] bytes=raw.getBytes(StandardCharsets.UTF_8);
        s.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Length: "+bytes.length+"\r\nprofile-title: base64:REUgR0VSTU5BWQ==\r\nsubscription-userinfo: upload=1073741824; download=2147483648; total=10737418240; expire=4102444800\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));s.getOutputStream().write(bytes);
      }catch(Exception e){throw new RuntimeException(e);}});
      SubscriptionClient.Result sub=SubscriptionClient.fetch("http://127.0.0.1:"+listener.getLocalPort()+"/subscription","",null);response.get(5,TimeUnit.SECONDS);
      check(sub.profiles.size()==1&&sub.group.optString("name").equals("DE GERMNAY"),"provider base64 title is used when subscription name is blank");
      check(SubscriptionMetadata.used(sub.group)==3221225472L&&SubscriptionMetadata.volume(sub.group,false).contains("3.00 GB")&&SubscriptionMetadata.volume(sub.group,false).contains("10.00 GB"),"upload plus download and total quota display with 64-bit values");
      store.replaceGroup(sub.group,sub.profiles);store.select(sub.profiles.get(0));
      check(a.groupDisplayName(sub.group).equals("آلمان"),"subscription title translates DE and the provider spelling GERMNAY");
      store.prefs.edit().putBoolean("translateNames",false).commit();check(a.groupDisplayName(sub.group).equals("DE GERMNAY"),"subscription title restores exact provider text with translation off");store.prefs.edit().putBoolean("translateNames",true).commit();
      runOnMainSync(()->dialog=a.groupActions(sub.group));
      check(dialog.getListView().getAdapter().getCount()==6,"subscription actions include view, edit, URL copy, refresh, configurations and delete");runOnMainSync(dialog::dismiss);
    }finally{http.shutdownNow();}
    for(String language:new String[]{"fa","en"})for(String key:Palette.KEYS)for(String mode:new String[]{"theme","light","dark","system"}){
      store.prefs.edit().putString("language",language).putString("theme",key).putString("appearanceMode",mode).remove("accent").commit();
      runOnMainSync(()->a.pageForTest("home"));waitForIdleSync();Palette palette=new Palette(store.prefs,(getTargetContext().getResources().getConfiguration().uiMode&48)!=32);
      check(Palette.contrast(palette.accent,palette.bg)>=4.5&&Palette.contrast(palette.accent,palette.card)>=4.5,"readable accent "+language+" "+key+" "+mode);
      check(Palette.contrast(palette.ink,palette.card)>=4.5&&Palette.contrast(palette.muted,palette.card)>=4.5,"readable content "+language+" "+key+" "+mode);
    }
    for(String language:new String[]{"fa","en"})for(String theme:new String[]{"original","daylight"}){
      store.prefs.edit().putString("language",language).putString("theme",theme).putString("appearanceMode","theme").commit();
      runOnMainSync(()->a.pageForTest("settings"));
      for(String category:new String[]{"connection","routing","blocking","dns","ports","subscriptions","background","appearance","about"}){runOnMainSync(()->a.openSettings(category));waitForIdleSync();check(a.getWindow().getDecorView().isShown(),"settings "+language+" "+theme+" "+category);}
      runOnMainSync(()->dialog=a.rawImportDialog(""));waitForIdleSync();android.util.TypedValue light=new android.util.TypedValue();dialog.getContext().getTheme().resolveAttribute(android.R.attr.isLightTheme,light,true);
      check((light.data!=0)==theme.equals("daylight"),"native dialog matches "+theme+" surface in "+language);
      shot("212-import-"+theme+"-"+language);runOnMainSync(dialog::dismiss);
      runOnMainSync(()->a.pageForTest("home"));shot("212-home-"+theme+"-"+language);
    }
    store.prefs.edit().putString("language","fa").putString("theme","original").putString("appearanceMode","theme").commit();runOnMainSync(()->a.pageForTest("home"));
    result.putString("stream","PASS "+checks+" Android UI, theme and subscription checks\n");finish(Activity.RESULT_OK,result);
  }catch(Throwable e){result.putString("stream","FAIL "+android.util.Log.getStackTraceString(e));finish(Activity.RESULT_CANCELED,result);}}
}
