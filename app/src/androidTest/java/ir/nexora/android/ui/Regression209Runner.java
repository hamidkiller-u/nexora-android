package ir.nexora.android.ui;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.graphics.Bitmap;
import ir.nexora.android.core.*;
import ir.nexora.android.vpn.NexoraVpnService;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Synthetic debug-package checks; never imports user profiles or claims ARM traffic. */
public final class Regression209Runner extends Instrumentation {
  MainActivity a;Store store;int checks;
  public void onCreate(Bundle args){super.onCreate(args);start();}
  void check(boolean value,String label)throws Exception{if(!value)throw new Exception(label);checks++;Bundle b=new Bundle();b.putString("stream","PASS "+label+"\n");sendStatus(0,b);}
  <T extends View>T view(View root,Class<T> type){if(type.isInstance(root))return type.cast(root);if(root instanceof ViewGroup)for(int i=0;i<((ViewGroup)root).getChildCount();i++){T found=view(((ViewGroup)root).getChildAt(i),type);if(found!=null)return found;}return null;}
  ListView list(){return view(a.getWindow().getDecorView(),ListView.class);}
  void settled(int count)throws Exception{long end=SystemClock.elapsedRealtime()+15000;while(SystemClock.elapsedRealtime()<end){waitForIdleSync();if(list()!=null&&list().getAdapter().getCount()==count)return;SystemClock.sleep(80);}throw new Exception("List timeout");}
  void shot(String name)throws Exception{waitForIdleSync();SystemClock.sleep(350);waitForIdleSync();try(OutputStream out=new FileOutputStream(new File(getTargetContext().getFilesDir(),name+".png"))){getUiAutomation().takeScreenshot().compress(Bitmap.CompressFormat.PNG,100,out);}}
  int windows(){int count=0;for(android.view.accessibility.AccessibilityWindowInfo w:getUiAutomation().getWindows())if(w.getType()==android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION)count++;return count;}
  public void onStart(){Bundle result=new Bundle();ExecutorService background=Executors.newSingleThreadExecutor();try{
    getUiAutomation().setServiceInfo(serviceInfo());
    store=Store.get(getTargetContext());store.prefs.edit().putString("language","fa").putBoolean("autoSubscriptions",false).putBoolean("connectOnOpen",false).putString("serverLayout","detail").putBoolean("translateNames",true).commit();
    synchronized(store){store.profiles.clear();store.groups.clear();}
    List<Profile> profiles=new ArrayList<>();
    for(int i=0;i<12;i++)profiles.add(LinkParser.parse("trojan://synthetic@example.invalid:443?security=tls#DE%20Irancell%20half-price%20"+i));
    store.addBatch(profiles,"Synthetic209");store.select(profiles.get(0));
    a=(MainActivity)startActivitySync(new Intent(getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    runOnMainSync(()->a.pageForTest("servers"));settled(12);
    ServerListAdapter adapter=(ServerListAdapter)list().getAdapter();
    check(adapter.profiles.get(0).id.equals(profiles.get(0).id),"source order is preserved before ping");
    CountDownLatch started=new CountDownLatch(1),release=new CountDownLatch(1);AtomicBoolean stop=new AtomicBoolean();
    Future<?> batch=background.submit(()->{try{QuickPing.test(profiles,(d,t,p)->{if(p!=null)a.runOnUiThread(adapter::notifyDataSetChanged);},stop::get,p->{started.countDown();release.await(5,TimeUnit.SECONDS);return 40+profiles.indexOf(p);});}catch(Exception e){throw new RuntimeException(e);}});
    check(started.await(5,TimeUnit.SECONDS),"measurement starts off the main thread");
    runOnMainSync(a::updateStatus);waitForIdleSync();
    shot("209-ping-running-fa");check(a.hasWindowFocus(),"ping has no modal window over the server list; windows="+windows());
    release.countDown();batch.get(10,TimeUnit.SECONDS);waitForIdleSync();
    check(adapter.profiles.get(0).id.equals(profiles.get(0).id)&&adapter.profiles.get(11).id.equals(profiles.get(11).id),"results never reorder cards");
    ServerListAdapter.Card first=(ServerListAdapter.Card)((ViewGroup)list().getChildAt(0)).getChildAt(0);
    check(first.ping.getText().toString().equals("40 ms"),"measured result appears directly on the card");
    check(first.title.getText().toString().contains("ایرانسل")&&first.title.getText().toString().contains("نیم‌بها"),"Windows operator and plan translations appear on card");shot("209-ping-results-fa");
    store.prefs.edit().putBoolean("translateNames",false).commit();runOnMainSync(()->a.pageForTest("servers"));settled(12);
    first=(ServerListAdapter.Card)((ViewGroup)list().getChildAt(0)).getChildAt(0);
    check(first.title.getText().toString().contains("Irancell")&&first.title.getText().toString().contains("half-price"),"translation switch restores the exact source title");
    store.prefs.edit().putBoolean("translateNames",true).putString("language","en").commit();Language.load(getTargetContext());runOnMainSync(()->a.pageForTest("servers"));settled(12);shot("209-servers-en");
    // Real binder lifecycle on x86 must fail cleanly without touching the active service state.
    NexoraVpnService.phase="connected";NexoraVpnService.connectedProfileId="sentinel-live";
    runOnMainSync(()->a.startPing(Collections.singletonList(profiles.get(0))));
    long end=SystemClock.elapsedRealtime()+15000;
    do{SystemClock.sleep(100);waitForIdleSync();}while((QuickPing.ACTIVE.get()||profiles.get(0).pingStatus==40)&&SystemClock.elapsedRealtime()<end);
    check(!QuickPing.ACTIVE.get()&&profiles.get(0).pingStatus==-1,"unsupported native architecture fails honestly through the probe binder");
    check(NexoraVpnService.phase.equals("connected")&&NexoraVpnService.connectedProfileId.equals("sentinel-live"),"isolated probe preserves active connection state");
    check(a.hasWindowFocus(),"real ping completion creates no message box");
    NexoraVpnService.phase="idle";NexoraVpnService.connectedProfileId="";
    synchronized(store){store.profiles.clear();store.groups.clear();}
    String raw="trojan://synthetic@example.invalid:443?security=tls#DE";
    TransferCodec.Envelope envelope=new TransferCodec.Envelope();envelope.sources.add(new TransferCodec.Source("configs","Windows A",raw));envelope.sources.add(new TransferCodec.Source("configs","Windows B",raw));
    check(store.importTransfer(envelope,false)==2,"QR Sync imports identical configurations into distinct named groups");
    check(store.groups.size()==2&&store.groups.get(0).optString("name").equals("Windows A")&&store.groups.get(1).optString("name").equals("Windows B"),"QR Sync preserves all Windows source names");
    check(store.importTransfer(envelope,false)==0,"re-import is additive and deduplicates within each source");
    store.prefs.edit().putString("connectionMode","proxy").commit();
    runOnMainSync(()->{a.pageForTest("settings");a.openSettings("connection");});waitForIdleSync();shot("209-proxy-settings-en");
    check(a.getWindow().getDecorView().isShown(),"proxy-only mode setting remains accessible");
    result.putString("stream","PASS "+checks+" checks. ARM internet traffic is not verified.\n");finish(Activity.RESULT_OK,result);
  }catch(Throwable failure){result.putString("stream","FAIL "+android.util.Log.getStackTraceString(failure));finish(Activity.RESULT_CANCELED,result);}finally{background.shutdownNow();}}
  android.accessibilityservice.AccessibilityServiceInfo serviceInfo(){android.accessibilityservice.AccessibilityServiceInfo info=getUiAutomation().getServiceInfo();info.flags|=android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;return info;}
}
