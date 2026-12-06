package ir.nexora.android.ui;

import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.os.*;
import android.view.*;
import android.widget.*;
import ir.nexora.android.core.*;
import ir.nexora.android.vpn.*;
import java.io.*;
import java.net.*;
import java.lang.reflect.Field;
import java.util.*;

/** Synthetic fixtures in the separate debug application. */
public final class Regression207Runner extends Instrumentation {
  MainActivity activity; int checks;
  public void onCreate(Bundle args) { super.onCreate(args); start(); }
  void check(boolean ok,String label) throws Exception {
    if(!ok) throw new Exception(label); checks++; Bundle b=new Bundle();b.putString("stream","PASS "+label+"\n");sendStatus(0,b);
  }
  Object field(String name) throws Exception { Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(activity); }
  TextView find(View v,String label) {
    if(v instanceof TextView && ((TextView)v).getText().toString().contains(label))return (TextView)v;
    if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){TextView t=find(((ViewGroup)v).getChildAt(i),label);if(t!=null)return t;}return null;
  }
  void shot(String name) throws Exception {
    waitForIdleSync();try(OutputStream out=new FileOutputStream(new File(getTargetContext().getFilesDir(),name+".png"))){getUiAutomation().takeScreenshot().compress(Bitmap.CompressFormat.PNG,100,out);}
  }
  public void onStart(){Bundle result=new Bundle();try(ServerSocket listener=new ServerSocket(0,128,InetAddress.getByName("127.0.0.1"))) {
    Context context=getTargetContext();Store store=Store.get(context);
    store.prefs.edit().putString("language","fa").putBoolean("autoSubscriptions",false).putBoolean("translateNames",true).putString("connectionMode","proxy").commit();
    Language.load(context);synchronized(store){store.profiles.clear();store.groups.clear();}
    List<Profile> profiles=new ArrayList<>();
    profiles.add(LinkParser.parse("trojan://synthetic@127.0.0.1:"+listener.getLocalPort()+"#%F0%9F%87%A9%F0%9F%87%AA%20Germany%201%20half-price"));
    profiles.add(LinkParser.parse("trojan://other@127.0.0.1:"+listener.getLocalPort()+"#US%20Backup%202"));
    try(ServerSocket closed=new ServerSocket(0)){profiles.add(LinkParser.parse("trojan://failed@127.0.0.1:"+closed.getLocalPort()+"#NL%20Server%203"));}
    store.addBatch(profiles,"آزمایش گروهی");store.select(profiles.get(0));
    activity=(MainActivity)startActivitySync(new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();
    check(activity.displayName(profiles.get(0)).contains("آلمان 1 نیم‌بها"),"translation changes actual title, keeping number and flag");
    runOnMainSync(()->activity.pageForTest("servers"));waitForIdleSync();
    check(find(activity.getWindow().getDecorView(),"کشور نامشخص")==null,"no extra country badge below title");shot("207-servers-fa");
    store.prefs.edit().putBoolean("translateNames",false).commit();
    check(activity.displayName(profiles.get(0)).equals(profiles.get(0).name),"translation off restores complete original title");
    store.prefs.edit().putBoolean("translateNames",true).commit();
    runOnMainSync(()->{activity.pageForTest("home");activity.ping(false);});waitForIdleSync();
    ProgressDialog ping=(ProgressDialog)field("pingProgress");
    check(ping!=null&&ping.isShowing(),"ping message box is visible");
    long deadline=SystemClock.elapsedRealtime()+8000;
    while((QuickPing.ACTIVE.get() || (Boolean)field("ownsPing"))&&SystemClock.elapsedRealtime()<deadline)SystemClock.sleep(50);
    waitForIdleSync();check(!QuickPing.ACTIVE.get(),"batch finishes within timeout");
    check(profiles.get(0).pingStatus>0&&profiles.get(1).pingStatus>0&&profiles.get(2).pingStatus==-1,"home ping tests all profiles and reports failed endpoint");
    check(ping.isShowing()&&ping.getButton(-2).getText().toString().equals("بستن"),"completed summary stays visible until closed");shot("207-ping-results-fa");
    runOnMainSync(()->ping.getButton(-2).performClick());SystemClock.sleep(250);waitForIdleSync();
    check(find(activity.getWindow().getDecorView(),"ms")!=null&&find(activity.getWindow().getDecorView(),"بی‌پاسخ")!=null,"server list displays both pings and timeout after completion");shot("207-all-pings-fa");
    NexoraVpnService.phase="connected";
    runOnMainSync(()->activity.pageForTest("servers"));waitForIdleSync();
    check(find(activity.getWindow().getDecorView(),"متصل")!=null,"connected card includes protocol and connection status");shot("207-connected-card-fa");
    NexoraVpnService.phase="idle";
    // A real service run can ping on x86 and must stop with ARM_REQUIRED, never spin forever.
    runOnMainSync(()->activity.bestServer());waitForIdleSync();
    deadline=SystemClock.elapsedRealtime()+10000;
    while(!NexoraVpnService.phase.equals("error")&&SystemClock.elapsedRealtime()<deadline)SystemClock.sleep(100);
    waitForIdleSync();
    check(NexoraVpnService.phase.equals("error")&&!NexoraVpnService.searchingBest,"best-server exits with an explicit architecture error on x86");
    check(BestServerPlan.rank(profiles,QuickPing.RESULTS).size()==2,"failed endpoint is excluded from this best-server batch");
    runOnMainSync(()->activity.updateStatus());waitForIdleSync();
    check(field("bestProgress")==null,"best-server progress closes on failure");
    UpdatePolicy policy=UpdatePolicy.parse("{\"latestVersionCode\":208,\"minimumVersionCode\":208,\"downloadUrl\":\"https://nexora.hamidgogoli.ir/test.apk\",\"notesFa\":\"آزمایش نسخه الزامی\"}");
    Field policyField=MainActivity.class.getDeclaredField("updatePolicy");policyField.setAccessible(true);policyField.set(activity,policy);
    runOnMainSync(()->{activity.showUpdate();activity.showUpdate();});waitForIdleSync();
    AlertDialog update=(AlertDialog)field("updateDialog");check(update!=null&&update.isShowing()&&activity.updateRequired(),"required update is enforced with a single visible dialog");shot("207-required-update-fa");
    runOnMainSync(()->update.dismiss());
    try { ApkUpdate.download(context,policy,(bytes,total)->{});throw new Exception("full APK downloaded without permission"); }
    catch(IOException expected){check("FULL_DOWNLOAD_REQUIRED".equals(expected.getMessage()),"missing delta cannot silently download a full APK");}
    result.putString("stream","PASS "+checks+" targeted checks; native ARM traffic requires an ARM device.\n");finish(Activity.RESULT_OK,result);
  }catch(Throwable e){result.putString("stream","FAIL "+android.util.Log.getStackTraceString(e));finish(Activity.RESULT_CANCELED,result);}}
}
