package ir.nexora.android.ui;
import android.app.*;import android.content.*;import android.os.*;import android.view.*;import android.widget.*;import android.graphics.Bitmap;
import ir.nexora.android.core.*;import java.io.*;import java.util.*;

/** Checks the requested visible behavior, confirmation and actual Android scrolling. */
public final class Revision214Runner extends Instrumentation {
  MainActivity a;Store store;int checks;
  public void onCreate(Bundle b){super.onCreate(b);start();}
  void check(boolean ok,String label){if(!ok)throw new AssertionError(label);checks++;Bundle b=new Bundle();b.putString("stream","PASS "+label+"\n");sendStatus(0,b);}
  boolean text(View v,String needle){if(v instanceof TextView&&((TextView)v).getText().toString().contains(needle))return true;if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++)if(text(((ViewGroup)v).getChildAt(i),needle))return true;return false;}
  View theme(View v,String name){if(v instanceof ViewGroup){ViewGroup group=(ViewGroup)v;for(int i=0;i<group.getChildCount();i++)if(group.getChildAt(i) instanceof PreviewView&&text(v,name))return v;for(int i=0;i<group.getChildCount();i++){View found=theme(group.getChildAt(i),name);if(found!=null)return found;}}return null;}
  ScrollView findScroll(View v){if(v instanceof ScrollView)return (ScrollView)v;if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){ScrollView found=findScroll(((ViewGroup)v).getChildAt(i));if(found!=null)return found;}return null;}
  Dialog sheet(){try{java.lang.reflect.Field f=MainActivity.class.getDeclaredField("activeSheet");f.setAccessible(true);return (Dialog)f.get(a);}catch(Exception e){throw new RuntimeException(e);}}
  void shot(String name)throws Exception{waitForIdleSync();SystemClock.sleep(250);try(OutputStream out=new FileOutputStream(new File(getTargetContext().getFilesDir(),"214-"+name+".png"))){getUiAutomation().takeScreenshot().compress(Bitmap.CompressFormat.PNG,100,out);}}
  public void onStart(){Bundle result=new Bundle();try{
    getTargetContext().getSharedPreferences("settings",0).edit().putString("connectionMode","proxy").putBoolean("connectOnOpen",true).putFloat("density",1.2f).putString("preset","obsolete").putBoolean("lan",true).commit();
    store=Store.get(getTargetContext());
    check(store.prefs.getString("connectionMode","").equals("tun")&&!store.prefs.getBoolean("connectOnOpen",true)&&!store.prefs.getBoolean("lan",true)&&!store.prefs.contains("density")&&!store.prefs.contains("preset"),"upgrade migrates obsolete proxy, autoconnect and stretching customization");
    store.prefs.edit().clear().putString("language","fa").putBoolean("batteryPromptShown",true).putBoolean("widgetSetup214",true).putBoolean("autoSubscriptions",false).commit();
    synchronized(store){store.profiles.clear();store.groups.clear();}store.save();
    Profile p=ExternalProfiles.parseOrV2Ray("socks5://test:password@10.0.2.2:19680#"+java.net.URLEncoder.encode("🇫🇮 𝐅𝐢𝐧𝐥𝐚𝐧𝐝 | 𝑵𝑬𝑾","UTF-8").replace("+","%20"));store.add(Collections.singletonList(p));store.select(p);
    a=(MainActivity)startActivitySync(new Intent(getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();
    check(!text(a.getWindow().getDecorView(),"بهترین سرور"),"home removes best-server action");check(text(a.getWindow().getDecorView(),"فنلاند جدید"),"actual imported decorated name is shown as Finland New in Persian");shot("home");
    runOnMainSync(()->a.pageForTest("settings"));
    for(String removed:new String[]{"حالت اتصال","اشتراک‌ها و فایل‌ها","پس‌زمینه و ویجت","به‌روزرسانی"})check(!text(a.getWindow().getDecorView(),removed),"settings removes "+removed);
    check(text(a.getWindow().getDecorView(),"مسیریابی و DNS"),"routing remains accessible");shot("settings");
    runOnMainSync(()->a.openSettings("routing"));
    check(text(a.getWindow().getDecorView(),"سایت‌های ایران مستقیم باز شوند")&&text(a.getWindow().getDecorView(),"برنامه‌های خارج از VPN")&&text(a.getWindow().getDecorView(),"فیلتر دامنه‌ها"),"Iran routes, app selection and domain filters remain accessible");
    check(!text(a.getWindow().getDecorView(),"جلوگیری از اینترنت بدون VPN"),"block-without-VPN entry is removed");
    runOnMainSync(()->a.openSettings("general"));check(!text(a.getWindow().getDecorView(),"اتصال هنگام"),"connect-on-open entry removed");
    runOnMainSync(()->a.openSettings("appearance"));
    for(String removed:new String[]{"چیدمان سرورها","شخصی‌سازی","رنگ دلخواه","حالت روشن و تاریک"})check(!text(a.getWindow().getDecorView(),removed),"appearance removes "+removed);
    final ScrollView scroll=findScroll(a.getWindow().getDecorView());
    runOnMainSync(()->scroll.fullScroll(View.FOCUS_DOWN));SystemClock.sleep(250);int y=scroll.getScrollY();
    check(y>0,"theme list really scrolls");
    runOnMainSync(()->theme(a.getWindow().getDecorView(),"گچی").performClick());waitForIdleSync();
    check(store.prefs.getString("theme","original").equals("original"),"touching chalk theme does not save before confirmation");
    shot("theme-confirm");getUiAutomation().performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK);SystemClock.sleep(200);
    check(store.prefs.getString("theme","original").equals("original"),"cancel keeps the previous theme");
    // Confirm through the dialog's actual accessibility button.
    runOnMainSync(()->theme(a.getWindow().getDecorView(),"گچی").performClick());SystemClock.sleep(150);
    android.view.accessibility.AccessibilityNodeInfo node=getUiAutomation().getRootInActiveWindow();
    List<android.view.accessibility.AccessibilityNodeInfo> yes=node.findAccessibilityNodeInfosByText("بله");check(!yes.isEmpty(),"theme asks for explicit yes");yes.get(0).performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK);SystemClock.sleep(400);waitForIdleSync();
    check(store.prefs.getString("theme","").equals("chalk"),"confirmed theme is applied");
    ScrollView restored=findScroll(a.getWindow().getDecorView());check(Math.abs(restored.getScrollY()-y)<a.dp(4),"theme confirmation preserves settings scroll position: "+y+" -> "+restored.getScrollY());shot("chalk-theme");
    runOnMainSync(()->a.importDialog(""));
    View sheet=sheet().getWindow().getDecorView();
    for(String removed:new String[]{"از کلیپ‌بورد","فایل کانفیگ","ساخت دستی V2Ray","اسکن داخل قاب","VLESS · Reality","تونل SSH با موتور"})check(!text(sheet,removed),"import removes "+removed);
    check(text(sheet,"لینک اشتراک یا کانفیگ")&&text(sheet,"اسکن QRCode")&&text(sheet,"فایل OpenVPN یا WireGuard")&&text(sheet,"SSH"),"requested import titles remain");shot("import");runOnMainSync(()->sheet().dismiss());
    runOnMainSync(()->a.pageForTest("servers"));SystemClock.sleep(400);shot("chalk-servers");
    result.putString("stream","PASS "+checks+" revision214 Android checks\n");finish(Activity.RESULT_OK,result);
  }catch(Throwable e){result.putString("stream","FAIL "+android.util.Log.getStackTraceString(e));finish(Activity.RESULT_CANCELED,result);}}
}
