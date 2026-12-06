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
import java.util.*;

/** Regression checks on an isolated emulator using synthetic loopback profiles only. */
public final class Regression205Runner extends Instrumentation {
  MainActivity activity; Store store; int checks;
  public void onCreate(Bundle args){super.onCreate(args);start();}
  void check(boolean ok,String label)throws Exception{if(!ok)throw new Exception(label);checks++;Bundle b=new Bundle();b.putString("stream","PASS "+label+"\n");sendStatus(0,b);}
  TextView find(View v,String label){if(v instanceof TextView && label.contentEquals(((TextView)v).getText()))return (TextView)v;if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){TextView t=find(((ViewGroup)v).getChildAt(i),label);if(t!=null)return t;}return null;}
  View root(){return activity.getWindow().getDecorView();}
  void shot(String name)throws Exception{SystemClock.sleep(250);waitForIdleSync();try(OutputStream out=new FileOutputStream(new File(getTargetContext().getFilesDir(),name+".png"))){getUiAutomation().takeScreenshot().compress(Bitmap.CompressFormat.PNG,100,out);}}
  void fits(View view)throws Exception{
    if(view instanceof TextView && !(view instanceof EditText) && view.getVisibility()==View.VISIBLE){
      TextView t=(TextView)view;android.text.Layout l=t.getLayout();
      if(l!=null && !t.getText().toString().isEmpty() && !t.isSingleLine())
        check(l.getHeight()<=t.getHeight()-t.getCompoundPaddingTop()-t.getCompoundPaddingBottom()+2,"text fits: "+t.getText());
    }
    if(view instanceof ViewGroup)for(int i=0;i<((ViewGroup)view).getChildCount();i++)fits(((ViewGroup)view).getChildAt(i));
  }
  public void onStart(){Bundle result=new Bundle();try{
    store=Store.get(getTargetContext());
    store.prefs.edit().putString("language","fa").putBoolean("autoSubscriptions",false).putBoolean("confirmDisconnect",true).putString("theme","original").putString("appearanceMode","theme").putBoolean("translateNames",true).commit();
    Profile p=LinkParser.parse("trojan://synthetic@127.0.0.1:4443?security=tls#DE%20Premium%20Gaming%2002");p.latency=87;p.pingStatus=87;store.add(Collections.singletonList(p));store.select(p);
    activity=(MainActivity)startActivitySync(new Intent(getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();shot("205-home-fa");
    check(find(root(),"ویژه بازی 02")!=null,"translated profile name restored on home");
    runOnMainSync(()->activity.pageForTest("settings"));waitForIdleSync();fits(root());shot("205-settings-fa");
    String[] categories={"general","connection","routing","subscriptions","background","dns","ports","appearance","personalization","updates"};
    for(String category:categories){runOnMainSync(()->activity.openSettings(category));waitForIdleSync();fits(root());if(category.equals("general"))check(find(root(),"ترجمه نام کانفیگ‌ها")!=null,"translation control restored");if(category.equals("appearance")){check(find(root(),"انیمیشن‌ها")==null,"no animation option");shot("205-themes-fa");}if(category.equals("personalization"))check(find(root(),"ذخیره قالب من")!=null,"appearance preset controls restored");}
    runOnMainSync(()->{store.prefs.edit().putString("appearanceMode","light").commit();activity.openSettings("general");});shot("205-general-light-fa");
    runOnMainSync(()->{store.prefs.edit().putString("appearanceMode","theme").commit();activity.pageForTest("servers");});waitForIdleSync();fits(root());shot("205-servers-fa");
    check(find(root(),"87 ms")!=null,"saved ping remains an individual action");check(!activity.displayName(p).contains("🇩🇪"),"country separate from profile name");
    final AlertDialog[] dialog={null};runOnMainSync(()->dialog[0]=activity.groups());waitForIdleSync();check(find(dialog[0].getWindow().getDecorView(),"کانفیگ‌های دستی")!=null,"management includes manual profiles");fits(dialog[0].getWindow().getDecorView());shot("205-management-fa");runOnMainSync(()->dialog[0].dismiss());
    runOnMainSync(()->dialog[0]=activity.disconnectDialog());waitForIdleSync();CheckBox remember=(CheckBox)find(dialog[0].getWindow().getDecorView(),"دیگر نپرس");check(remember!=null,"disconnect offers do not ask again");shot("205-disconnect-fa");
    runOnMainSync(()->{remember.setChecked(true);dialog[0].getButton(AlertDialog.BUTTON_NEGATIVE).performClick();});check(store.prefs.getBoolean("confirmDisconnect",true),"cancel does not persist do not ask");
    runOnMainSync(()->{store.prefs.edit().putBoolean("confirmDisconnect",true).commit();dialog[0]=activity.disconnectDialog();});
    runOnMainSync(()->{((CheckBox)find(dialog[0].getWindow().getDecorView(),"دیگر نپرس")).setChecked(true);dialog[0].getButton(AlertDialog.BUTTON_POSITIVE).performClick();});SystemClock.sleep(350);check(!store.prefs.getBoolean("confirmDisconnect",true),"confirmed do not ask persists");
    for(String language:new String[]{"en","fa"}){
      runOnMainSync(()->{store.prefs.edit().putString("language",language).commit();activity.pageForTest("settings");});
      for(String category:categories){runOnMainSync(()->activity.openSettings(category));waitForIdleSync();fits(root());}
    }
    runOnMainSync(()->{store.prefs.edit().putString("language","en").putString("appearanceMode","light").commit();activity.pageForTest("settings");activity.openSettings("general");});shot("205-general-en");
    check(find(root(),"Translate profile names")!=null,"English translation control localized");
    runOnMainSync(()->{store.prefs.edit().putString("language","fa").putString("appearanceMode","theme").commit();activity.pageForTest("home");NexoraVpnService.phase="connected";NexoraVpnService.diagnostic="";activity.bestServer();});
    SystemClock.sleep(1500);check(!NexoraVpnService.phase.equals("connected"),"best server command accepted from connected state");check(CoreRuntime.LEASE.availablePermits()==1,"engine lease released after unsupported emulator search");
    result.putString("stream","PASS "+checks+" regression checks. ARM internet connectivity not tested.\n");finish(-1,result);
  }catch(Throwable e){result.putString("stream","FAIL "+android.util.Log.getStackTraceString(e));finish(0,result);}}
}
