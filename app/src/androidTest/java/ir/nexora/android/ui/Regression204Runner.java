package ir.nexora.android.ui;
import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.view.accessibility.*;
import android.graphics.Bitmap;
import android.widget.*;
import ir.nexora.android.core.*;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;
import org.json.*;

public final class Regression204Runner extends Instrumentation {
  int checks;MainActivity activity;
  void check(boolean ok,String label) throws Exception {if(!ok)throw new Exception(label);checks++;Bundle b=new Bundle();b.putString("stream","PASS "+label+"\n");sendStatus(0,b);}
  TextView find(View v,String label){if(v instanceof TextView&&label.equals(((TextView)v).getText().toString()))return (TextView)v;if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){TextView found=find(((ViewGroup)v).getChildAt(i),label);if(found!=null)return found;}return null;}
  Dialog sheet()throws Exception{Field f=MainActivity.class.getDeclaredField("activeSheet");f.setAccessible(true);return (Dialog)f.get(activity);}
  void shot(String name)throws Exception{SystemClock.sleep(300);waitForIdleSync();try(OutputStream out=new FileOutputStream(new File(getTargetContext().getFilesDir(),name+".png"))){getUiAutomation().takeScreenshot().compress(Bitmap.CompressFormat.PNG,100,out);}}
  AccessibilityNodeInfo node(AccessibilityNodeInfo root,String text){if(root==null)return null;if(text.contentEquals(root.getText()==null?"":root.getText()))return root;for(int i=0;i<root.getChildCount();i++){AccessibilityNodeInfo match=node(root.getChild(i),text);if(match!=null)return match;}return null;}
  public void onCreate(Bundle args){super.onCreate(args);start();}
  public void onStart(){Bundle result=new Bundle();try{
    Store store=Store.get(getTargetContext());store.prefs.edit().putString("language","fa").putBoolean("autoSubscriptions",true).putBoolean("animations",false).commit();
    activity=(MainActivity)startActivitySync(new Intent(getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();
    runOnMainSync(()->activity.importDialog(""));check(sheet().isShowing(),"add connection chooser visible");
    runOnMainSync(()->activity.rawImportDialog(""));waitForIdleSync();sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);waitForIdleSync();
    check(sheet().isShowing(),"Back from empty import returns to chooser");shot("204-add-flow");
    runOnMainSync(()->activity.rawImportDialog("trojan://Synthetic@127.0.0.1:4443?security=tls#US%20Validation"));
    waitForIdleSync();AccessibilityNodeInfo add=node(getUiAutomation().getRootInActiveWindow(),"افزودن");check(add!=null,"valid import submit visible");add.performAction(AccessibilityNodeInfo.ACTION_CLICK);SystemClock.sleep(500);waitForIdleSync();
    check(sheet()==null,"successful import dismisses chooser");check(find(activity.getWindow().getDecorView(),"مدیریت اتصال‌ها")!=null,"successful import navigates to servers");
    Profile p=store.snapshot().stream().filter(x->x.name.equals("US Validation")).findFirst().get();p.latency=87;p.pingAt=System.currentTimeMillis();p.pingStatus=87;store.save();
    runOnMainSync(()->activity.pageForTest("servers"));check(find(activity.getWindow().getDecorView(),"87 ms")!=null,"last ping visible as bordered action");
    check(find(activity.getWindow().getDecorView(),"مرتب‌سازی")==null,"sort menu removed");
    check(!activity.displayName(p).contains("🇺🇸"),"flag separate from profile title");check(activity.countryLabel(p).contains("🇺🇸"),"country has its own fixed chip");shot("204-servers");
    runOnMainSync(activity::selectServerGroup);shot("204-lists");sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);
    runOnMainSync(()->activity.pageForTest("settings"));shot("204-settings");
    runOnMainSync(()->activity.openSettings("connection"));check(find(activity.getWindow().getDecorView(),"حالت اتصال")!=null,"connection mode selector visible");shot("204-connection");
    runOnMainSync(activity::connectionMode);shot("204-modes");sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);
    runOnMainSync(()->activity.openSettings("ports"));runOnMainSync(activity::onBackPressed);check(find(activity.getWindow().getDecorView(),"حالت اتصال")!=null,"Back from ports returns to connection settings");
    runOnMainSync(()->activity.pageForTest("home"));runOnMainSync(activity::onBackPressed);waitForIdleSync();
    check(node(getUiAutomation().getRootInActiveWindow(),"خروج از Nexora؟")!=null,"home Back asks before exit");shot("204-exit");sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);
    android.app.job.JobScheduler scheduler=getTargetContext().getSystemService(android.app.job.JobScheduler.class);check(scheduler.getPendingJob(2046)!=null,"automatic subscription job scheduled");
    JSONObject group=new JSONObject().put("id","validation204").put("name","Validation list");
    Profile old=LinkParser.parse("trojan://test@127.0.0.1:4444?security=tls#DE%20Validation");old.assignGroup("validation204");old.latency=52;old.pingAt=12345;old.pingStatus=52;old.favorite=true;store.add(Collections.singletonList(old));
    Profile incoming=LinkParser.parse(old.raw);store.replaceGroup(group,Collections.singletonList(incoming));check(incoming.latency==52&&incoming.pingAt==12345&&incoming.favorite,"subscription refresh preserves last ping and favorites");
    result.putString("stream","PASS "+checks+" regression checks\n");finish(-1,result);
  }catch(Throwable error){result.putString("stream","FAIL "+error+"\n"+android.util.Log.getStackTraceString(error));finish(0,result);}}
}
