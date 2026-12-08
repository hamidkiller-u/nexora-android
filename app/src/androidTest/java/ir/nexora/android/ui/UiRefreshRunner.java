package ir.nexora.android.ui;

import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.os.*;
import android.view.*;
import android.widget.*;
import ir.nexora.android.core.*;
import ir.nexora.android.vpn.NexoraVpnService;
import java.io.*;
import java.net.*;
import java.util.*;

/** Test/record actual app UI with synthetic, clearly labelled fixture data. */
public final class UiRefreshRunner extends Instrumentation {
  MainActivity a;int checks;Bundle args;
  public void onCreate(Bundle args){super.onCreate(args);this.args=args;start();}
  void check(boolean ok,String label)throws Exception{if(!ok)throw new Exception(label);checks++;Bundle b=new Bundle();b.putString("stream","PASS "+label+"\n");sendStatus(0,b);}
  void main(Runnable r){runOnMainSync(r);waitForIdleSync();}
  TextView find(View v,String label){if(v instanceof TextView && ((TextView)v).getText().toString().equals(label))return (TextView)v;if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){TextView t=find(g.getChildAt(i),label);if(t!=null)return t;}}return null;}
  void shot(String name)throws Exception{SystemClock.sleep(400);Bitmap b=getUiAutomation().takeScreenshot();try(OutputStream out=new FileOutputStream(new File(getTargetContext().getFilesDir(),name+".png"))){b.compress(Bitmap.CompressFormat.PNG,100,out);}b.recycle();}
  void back(){sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);waitForIdleSync();SystemClock.sleep(250);}
  void pause(){SystemClock.sleep(3000);}
  ScrollView scroll(View v){if(v instanceof ScrollView)return(ScrollView)v;if(v instanceof ViewGroup){for(int i=0;i<((ViewGroup)v).getChildCount();i++){ScrollView s=scroll(((ViewGroup)v).getChildAt(i));if(s!=null)return s;}}return null;}
  android.view.accessibility.AccessibilityNodeInfo node(android.view.accessibility.AccessibilityNodeInfo root,String className) {
    if(root==null)return null;if(className.equals(String.valueOf(root.getClassName())))return root;
    for(int i=0;i<root.getChildCount();i++){android.view.accessibility.AccessibilityNodeInfo found=node(root.getChild(i),className);if(found!=null)return found;}return null;
  }
  void searchApps() throws Exception {
    android.view.accessibility.AccessibilityNodeInfo edit=node(getUiAutomation().getRootInActiveWindow(),"android.widget.EditText");
    check(edit!=null,"app picker exposes search input");Bundle text=new Bundle();text.putCharSequence(android.view.accessibility.AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,"chrome");
    check(edit.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SET_TEXT,text),"app search accepts input");SystemClock.sleep(650);
    android.view.accessibility.AccessibilityNodeInfo root=getUiAutomation().getRootInActiveWindow();
    check(!root.findAccessibilityNodeInfosByText("Chrome").isEmpty() && root.findAccessibilityNodeInfosByText("Calendar").isEmpty(),"app search filters to matching installed apps");
    android.view.accessibility.AccessibilityNodeInfo box=node(root,"android.widget.CheckBox");check(box!=null && box.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK),"app can be selected from filtered results");SystemClock.sleep(400);
  }
  public void onStart(){Bundle result=new Bundle();try{
    android.content.SharedPreferences prefs=getTargetContext().getSharedPreferences("settings",0);
    prefs.edit().putString("language","fa").putString("theme","original").putString("appearanceMode","theme").putBoolean("animations",false).commit();
    a=(MainActivity)startActivitySync(new Intent(getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));Store store=Store.get(getTargetContext());
    main(()->a.pageForTest("settings"));check(find(a.getWindow().getDecorView(),"به‌روزرسانی و درباره")==null,"about section removed");
    main(()->a.openSettings("general"));check(find(a.getWindow().getDecorView(),"🇮🇷  فارسی  ✓")!=null,"language has flag and visible selection");shot("refresh-general-fa");back();check(find(a.getWindow().getDecorView(),"عمومی و زبان")!=null,"system Back returns from category to settings");back();check(find(a.getWindow().getDecorView(),"برای اتصال بزنید")!=null,"system Back returns settings to home");check(!a.isFinishing(),"system Back does not close app from settings");
    main(()->a.pageForTest("servers"));back();check(find(a.getWindow().getDecorView(),"برای اتصال بزنید")!=null,"system Back returns servers to home");
    main(()->a.importDialog(""));shot("refresh-import-fa");back();
    try(ServerSocket endpoint=new ServerSocket(0)){
      Profile p=new Profile("fixture-only","CH ایرانسل","vless","127.0.0.1",endpoint.getLocalPort());
      // Round-trip-safe raw profile used for persistence; no credentials/provider data.
      p=LinkParser.parse("vless://11111111-1111-4111-8111-111111111111@127.0.0.1:"+endpoint.getLocalPort()+"?security=none#CH%20%D8%A7%DB%8C%D8%B1%D8%A7%D9%86%D8%B3%D9%84");
      synchronized(store){store.profiles.clear();store.groups.clear();}store.add(Collections.singletonList(p));store.select(p);
      for(String label:new String[]{"DE ایرانسل","NL همراه اول","US وای فای"}) store.add(Collections.singletonList(LinkParser.parse("vless://11111111-1111-4111-8111-111111111111@127.0.0.1:"+endpoint.getLocalPort()+"?security=none#"+java.net.URLEncoder.encode(label,"UTF-8").replace("+","%20"))));
      String original=p.name,raw=p.raw;check(a.displayName(p).contains("سوئیس")&&a.displayName(p).contains("ایرانسل"),"CH translated with flag and Persian provider");check(original.equals(p.name)&&raw.equals(p.raw),"translation does not mutate stored profile");
      String phase=NexoraVpnService.phase;long start=SystemClock.elapsedRealtime();QuickPing.test(store.snapshot(),(d,t,profile)->{},()->false,profile->-1);check(QuickPing.RESULTS.get(p.id)==-1,"unverified endpoint cannot count as a successful configuration ping");check(SystemClock.elapsedRealtime()-start<2500,"quick loopback ping completes below 2.5 seconds");check(phase.equals(NexoraVpnService.phase),"quick ping never changes VPN state");
      main(()->a.pageForTest("servers"));shot("refresh-servers-fa");
      for(String layout:new String[]{"compact","detail","grid","readable"}){main(()->{prefs.edit().putString("serverLayout",layout).commit();a.pageForTest("servers");});check(find(a.getWindow().getDecorView(),a.displayName(store.selected()))!=null,"server layout "+layout+" renders profile");shot("refresh-layout-"+layout);}
    }
    main(()->{a.pageForTest("settings");a.openSettings("appearance");});shot("refresh-themes-fa");
    main(()->scroll(a.getWindow().getDecorView()).smoothScrollBy(0,a.dp(700)));SystemClock.sleep(700);shot("refresh-layout-picker-fa");
    main(()->a.openSettings("routing"));shot("refresh-routing-fa");main(a::apps);SystemClock.sleep(2200);shot("refresh-apps-fa");searchApps();shot("refresh-apps-search-fa");back();
    main(()->a.openSettings("updates"));shot("refresh-updates-fa");check(find(a.getWindow().getDecorView(),"درباره Nexora")==null,"updates has no about copy");
    main(()->{a.setLanguage("en");a.pageForTest("settings");a.openSettings("general");});shot("refresh-general-en");check(find(a.getWindow().getDecorView(),"🇬🇧  English  ✓")!=null,"English language selection visible");
    main(()->{prefs.edit().putString("language","fa").putString("serverLayout","detail").commit();a.pageForTest("home");});shot("refresh-home-fa");
    if("record".equals(args.getString("mode")))record(store,prefs);
    result.putString("stream","Passed "+checks+" refresh checks.\n");finish(Activity.RESULT_OK,result);
  }catch(Throwable error){result.putString("stream","FAILED "+error+"\n");finish(Activity.RESULT_CANCELED,result);}}
  void record(Store store,android.content.SharedPreferences prefs)throws Exception{
    // A real screenrecord captures this sequence. Never simulate a connected VPN state.
    Bundle marker=new Bundle();marker.putString("stream","RECORD_BEGIN\n");sendStatus(0,marker);
    SystemClock.sleep(1800);
    try(ServerSocket endpoint=new ServerSocket(0)) {
    java.util.List<Profile> examples=new ArrayList<>();
    for(String label:new String[]{"CH ایرانسل","DE ایرانسل","NL همراه اول","US وای فای"}) examples.add(LinkParser.parse("vless://11111111-1111-4111-8111-111111111111@127.0.0.1:"+endpoint.getLocalPort()+"?security=none#"+java.net.URLEncoder.encode(label,"UTF-8").replace("+","%20")));
    synchronized(store){store.profiles.clear();store.groups.clear();}store.add(examples);store.select(examples.get(0));
    main(()->a.pageForTest("home"));
    pause();main(()->a.importDialog(""));pause();back();
    main(()->a.pageForTest("servers"));pause();main(()->a.ping(false));SystemClock.sleep(1800);pause();
    main(()->a.pageForTest("settings"));pause();main(()->a.openSettings("general"));pause();
    main(()->a.setLanguage("en"));pause();main(()->a.setLanguage("fa"));
    main(()->a.openSettings("appearance"));pause();
    main(()->{prefs.edit().putString("theme","ocean").commit();a.pageForTest("settings");a.openSettings("appearance");});pause();
    main(()->{prefs.edit().putString("theme","original").commit();a.pageForTest("settings");a.openSettings("appearance");scroll(a.getWindow().getDecorView()).smoothScrollBy(0,a.dp(700));});pause();
    main(()->{prefs.edit().putString("serverLayout","grid").commit();a.pageForTest("servers");});pause();
    main(()->{a.pageForTest("settings");a.openSettings("routing");});pause();main(a::apps);SystemClock.sleep(2500);
    searchApps();SystemClock.sleep(2500);back();
    main(()->a.openSettings("dns"));pause();main(()->a.openSettings("connection"));pause();
    main(()->a.pageForTest("home"));pause();
    main(()->{prefs.edit().putString("theme","original").putString("serverLayout","detail").commit();a.pageForTest("home");});pause();
    }
    Bundle end=new Bundle();end.putString("stream","RECORD_END\n");sendStatus(0,end);
  }
}
