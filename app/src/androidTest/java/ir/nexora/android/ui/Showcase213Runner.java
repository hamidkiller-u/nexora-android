package ir.nexora.android.ui;
import android.app.*;import android.content.*;import android.os.*;import android.graphics.Bitmap;import ir.nexora.android.core.*;import java.io.*;import java.util.*;import org.json.*;
/** Captures real Android screens with clearly labelled demonstration profiles. */
public final class Showcase213Runner extends Instrumentation {
 MainActivity a;Store store;
 public void onCreate(Bundle b){super.onCreate(b);start();}
 void shot(String name)throws Exception{waitForIdleSync();SystemClock.sleep(650);try(OutputStream out=new FileOutputStream(new File(getTargetContext().getFilesDir(),"showcase-"+name+".png"))){if(!getUiAutomation().takeScreenshot().compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("Screenshot");}Bundle b=new Bundle();b.putString("stream","CAPTURE "+name+"\n");sendStatus(0,b);}
 public void onStart(){Bundle result=new Bundle();try{
 store=Store.get(getTargetContext());store.prefs.edit().clear().putString("language","fa").putString("theme","original").putString("appearanceMode","theme").putBoolean("batteryPromptShown",true).putBoolean("autoSubscriptions",false).commit();synchronized(store){store.profiles.clear();store.groups.clear();}store.save();
 String id="11111111-1111-4111-8111-111111111111";
 String[] links={"vless://"+id+"@demo.example.org:443?security=tls&sni=demo.example.org#DE%20GERMANY%2001","trojan://demo@demo.example.org:443?sni=demo.example.org#NL%20NETHERLANDS%2002","hy2://demo@demo.example.org:443?sni=demo.example.org#FR%20FRANCE%2003","tuic://"+id+":demo@demo.example.org:443?sni=demo.example.org#FI%20FINLAND%2004","anytls://demo@demo.example.org:443?sni=demo.example.org#GB%20UNITED%20KINGDOM%2005","ss://YWVzLTEyOC1nY206ZGVtbw@demo.example.org:443#US%20UNITED%20STATES%2006"};
 List<Profile> ps=new ArrayList<>();for(String link:links)ps.add(ExternalProfiles.parseOrV2Ray(link));
 JSONObject group=new JSONObject().put("id","showcase-demo").put("name","سرورهای نمایشی").put("url","https://demo.example.org/sub").put("updated",System.currentTimeMillis()).put("upload",1073741824L).put("download",2147483648L).put("total",10737418240L).put("expire",1800000000L);
 store.replaceGroup(group,ps);store.select(store.snapshot().get(0));
 a=(MainActivity)startActivitySync(new Intent(getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));shot("home");
 runOnMainSync(()->a.pageForTest("servers"));shot("servers");
 runOnMainSync(()->a.editConfig(store.snapshot().get(0)));shot("editor");runOnMainSync(()->a.configEditor.dialog.dismiss());
 runOnMainSync(()->a.qr(store.snapshot().get(0)));shot("qr");getUiAutomation().performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK);SystemClock.sleep(250);
 runOnMainSync(()->a.apps());SystemClock.sleep(2000);shot("apps");getUiAutomation().performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK);SystemClock.sleep(250);
 runOnMainSync(()->{a.pageForTest("settings");a.openSettings("dns");});shot("dns");
 runOnMainSync(()->a.openSettings("appearance"));shot("appearance");
 store.prefs.edit().putString("theme","ocean").commit();runOnMainSync(()->a.pageForTest("home"));shot("ocean");
 store.prefs.edit().putString("theme","daylight").commit();runOnMainSync(()->a.pageForTest("home"));shot("daylight");
 store.prefs.edit().putString("theme","original").commit();
 TransferActivity transfer=(TransferActivity)startActivitySync(new Intent(getTargetContext(),TransferActivity.class).putExtra("receive",true).putExtra("text",String.join("\n",links)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));runOnMainSync(()->transfer.previewImport(String.join("\n",links)));shot("import-preview");
 result.putString("stream","PASS real Android feature screenshots captured; demo profiles only\n");finish(Activity.RESULT_OK,result);
 }catch(Throwable e){result.putString("stream","FAIL "+android.util.Log.getStackTraceString(e));finish(Activity.RESULT_CANCELED,result);}}
}
