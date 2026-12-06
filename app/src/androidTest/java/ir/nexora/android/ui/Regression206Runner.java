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
import java.util.*;
import org.json.*;

/** Runs against the separate .debug app using synthetic data. Never touches production data. */
public final class Regression206Runner extends Instrumentation {
  MainActivity activity; Store store; int checks;
  public void onCreate(Bundle args){super.onCreate(args);start();}
  void check(boolean ok,String label)throws Exception{if(!ok)throw new Exception(label);checks++;Bundle b=new Bundle();b.putString("stream","PASS "+label+"\n");sendStatus(0,b);}
  TextView find(View v,String label){if(v instanceof TextView && ((TextView)v).getText().toString().startsWith(label))return (TextView)v;if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){TextView t=find(((ViewGroup)v).getChildAt(i),label);if(t!=null)return t;}return null;}
  View root(){return activity.getWindow().getDecorView();}
  void shot(String name)throws Exception{SystemClock.sleep(200);waitForIdleSync();try(OutputStream out=new FileOutputStream(new File(getTargetContext().getFilesDir(),name+".png"))){getUiAutomation().takeScreenshot().compress(Bitmap.CompressFormat.PNG,100,out);}}
  void fits(View view)throws Exception{
    if(view instanceof TextView && !(view instanceof EditText) && view.getVisibility()==View.VISIBLE){
      TextView t=(TextView)view;android.text.Layout l=t.getLayout();
      if(l!=null && !t.getText().toString().isEmpty() && !t.isSingleLine() && l.getHeight()>t.getHeight()-t.getCompoundPaddingTop()-t.getCompoundPaddingBottom()+2)
        throw new Exception("Clipped text: "+t.getText());
    }
    if(view instanceof ViewGroup)for(int i=0;i<((ViewGroup)view).getChildCount();i++)fits(((ViewGroup)view).getChildAt(i));
  }
  Profile profile(int i)throws Exception{return LinkParser.parse("trojan://synthetic@server"+i+".invalid:443?security=tls#DE%20Premium%20"+i);}
  public void onStart(){Bundle result=new Bundle();try{
    Context context=getTargetContext();
    context.getSharedPreferences("settings",0).edit().putString("language","fa").putBoolean("autoSubscriptions",false).commit();
    // Seed the old fragmented shape before the singleton Store loads it.
    JSONArray profiles=new JSONArray(),groups=new JSONArray();Profile selected=null;
    for(int i=0;i<5;i++){
      Profile p=profile(i);if(i<3){p.assignGroup("import-"+i);groups.put(new JSONObject().put("id",p.group).put("kind","configs").put("name",p.name));}
      p.favorite=i==1;p.latency=87;profiles.put(p.json());if(i==1)selected=p;
    }
    context.getSharedPreferences("settings",0).edit().putString("selected",selected.id).commit();
    try(OutputStream out=new FileOutputStream(new File(context.getFilesDir(),"profiles.json"))){out.write(new JSONObject().put("profiles",profiles).put("groups",groups).toString().getBytes("UTF-8"));}
    store=Store.get(context);
    check(store.snapshot().size()==5,"migration preserves all old profiles");
    check(store.groups.size()==2,"legacy singleton groups and loose profiles repaired into batches");
    check(store.selected().favorite && store.selected().latency==87,"migration preserves selection favorite and ping");
    List<Profile> batch=new ArrayList<>();for(int i=100;i<2100;i++)batch.add(profile(i));
    long start=SystemClock.elapsedRealtime();check(store.addBatch(batch,"گروه آزمایشی") == 2000,"2000 profiles imported as one group");
    check(store.groups.size()==3,"no per-link subscriptions created");
    List<Profile> again=new ArrayList<>();for(int i=100;i<2100;i++)again.add(profile(i));
    check(store.addBatch(again,"گروه آزمایشی")==0,"reimport does not duplicate configs");
    TransferCodec.Envelope envelope=new TransferCodec.Envelope();for(int i=3000;i<3200;i++)envelope.sources.add(new TransferCodec.Source("configs","Server "+i,profile(i).raw));
    check(store.importTransfer(envelope,false)==200,"multi-source QR/file transfer imports all configurations");
    check(store.groups.size()==4,"multi-source transfer creates a single group");
    Bundle timing=new Bundle();timing.putString("stream","Bulk persistence and transfer: "+(SystemClock.elapsedRealtime()-start)+" ms\n");sendStatus(0,timing);
    activity=(MainActivity)startActivitySync(new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();shot("206-home-fa");
    runOnMainSync(()->activity.pageForTest("servers"));waitForIdleSync();fits(root());
    check(find(root(),"نمایش بیشتر")!=null,"large lists are paginated");shot("206-servers-fa");
    runOnMainSync(()->find(root(),"نمایش بیشتر").performClick());waitForIdleSync();check(find(root(),"نمایش بیشتر").getText().toString().contains("120/"),"next page reveals more profiles");
    String[] categories={"general","connection","routing","subscriptions","background","dns","ports","blocking","appearance","personalization","updates"};
    for(String language:new String[]{"fa","en"}){
      runOnMainSync(()->{store.prefs.edit().putString("language",language).commit();Language.load(context);activity.pageForTest("settings");});waitForIdleSync();shot("206-settings-"+language);
      for(String category:categories){runOnMainSync(()->activity.openSettings(category));waitForIdleSync();fits(root());check(true,"settings cards and text fit: "+language+" / "+category);
        if(category.equals("updates"))check(find(root(),"منبع بررسی")==null&&find(root(),"Update source")==null,"update source hidden from user flow");
        if(category.equals("connection"))check(find(root(),"تست کیفیت اتصال فعلی")==null&&find(root(),"Current connection quality test")==null,"redundant connection quality setting removed");
        if(category.equals("background")) {check(find(root(),language.equals("fa")?"ویجت اتصال":"Connection widget")!=null,"widget control is available");shot("206-background-"+language);}
      }
    }
    store.prefs.edit().putString("language","fa").commit();Language.load(context);
    for(String phase:new String[]{"idle","connecting","connected","error"}) {
      NexoraVpnService.phase=phase;
      final View[] widget={null};runOnMainSync(()->widget[0]=ConnectionWidget.views(context).apply(context,null));
      check(find(widget[0],phase.equals("error")?"اتصال برقرار نشد":phase.equals("connected")?"متصل":phase.equals("connecting")?"در حال اتصال":"قطع است")!=null,"widget status: "+phase);
    }
    runOnMainSync(()->{
      FrameLayout host=new FrameLayout(activity);host.setBackgroundColor(MainActivity.BG);
      FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams((int)(260*context.getResources().getDisplayMetrics().density),(int)(190*context.getResources().getDisplayMetrics().density),Gravity.CENTER);
      host.addView(ConnectionWidget.views(context).apply(context,host),lp);activity.setContentView(host);
    });waitForIdleSync();shot("206-widget-fa");NexoraVpnService.phase="idle";
    runOnMainSync(()->{store.prefs.edit().putString("language","fa").commit();Language.load(context);activity.pageForTest("servers");activity.rawImportDialog("");});waitForIdleSync();shot("206-import-fa");
    result.putString("stream","PASS "+checks+" checks. Native connectivity has a separate runner.\n");finish(-1,result);
  }catch(Throwable e){result.putString("stream","FAIL "+android.util.Log.getStackTraceString(e));finish(0,result);}}
}
