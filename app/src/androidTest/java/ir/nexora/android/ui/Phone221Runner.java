package ir.nexora.android.ui;
import android.app.*;import android.content.*;import android.os.*;import android.view.*;
import ir.nexora.android.core.*;import ir.nexora.android.vpn.*;
import java.util.*;import java.util.concurrent.*;
import org.json.JSONObject;import android.widget.TextView;

public final class Phone221Runner extends Instrumentation {
  MainActivity a;Store store;Context c;int checks;Profile original;boolean connectedBefore;
  Map<String,?> saved;
  public void onCreate(Bundle b){super.onCreate(b);start();}
  void log(String s){Bundle b=new Bundle();b.putString("stream",s+"\n");sendStatus(0,b);}
  void check(boolean ok,String s){if(!ok)throw new AssertionError(s);checks++;log("PASS "+s);}
  Object field(String name)throws Exception{java.lang.reflect.Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(a);}
  View findDescription(View v,String text){if(text.equals(String.valueOf(v.getContentDescription())))return v;if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){View found=findDescription(((ViewGroup)v).getChildAt(i),text);if(found!=null)return found;}return null;}
  boolean has(View v,String text){if(v instanceof TextView&&((TextView)v).getText().toString().contains(text))return true;if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++)if(has(((ViewGroup)v).getChildAt(i),text))return true;return false;}
  void main(Runnable r){runOnMainSync(r);}
  void phase(String expected)throws Exception{long end=SystemClock.elapsedRealtime()+95000;while(SystemClock.elapsedRealtime()<end){if(NexoraVpnService.phase.equals(expected))return;if(NexoraVpnService.phase.equals("error"))throw new Exception("VPN error: "+NexoraVpnService.message);SystemClock.sleep(100);}throw new Exception("Expected "+expected+" actual "+NexoraVpnService.phase);}
  void stop()throws Exception{c.startService(new Intent(c,NexoraVpnService.class).setAction(NexoraVpnService.STOP));phase("idle");}
  void restore(){if(saved==null)return;android.content.SharedPreferences.Editor e=store.prefs.edit();for(String key:new String[]{"language","translateNames","autoSubscriptions","batteryPromptShown","widgetSetup214","connectionNotificationAsked","confirmDisconnect"}){Object value=saved.get(key);if(value==null)e.remove(key);else if(value instanceof Boolean)e.putBoolean(key,(Boolean)value);else if(value instanceof String)e.putString(key,(String)value);}e.commit();if(original!=null)store.select(original);}
  public void onStart(){Bundle result=new Bundle();try{
    c=getTargetContext();store=Store.get(c);original=store.selected();saved=store.prefs.getAll();connectedBefore=NexoraVpnService.phase.equals("connected");
    check(!connectedBefore,"test starts with VPN idle");
    int count=store.snapshot().size();check(count>1,"existing profiles available; data preserved");
    store.prefs.edit().putString("language","fa").putBoolean("translateNames",true).putBoolean("autoSubscriptions",false).putBoolean("batteryPromptShown",true).putBoolean("widgetSetup214",true).putBoolean("connectionNotificationAsked",true).putBoolean("confirmDisconnect",false).commit();
    for(JSONObject g:new ArrayList<>(store.groups))if(!g.optString("url").isEmpty()){
      SubscriptionClient.Result fetched=SubscriptionClient.fetch(g.optString("url"),SubscriptionMetadata.alias(g),g.optString("id"));
      check(store.finishRefresh(fetched.group,fetched.profiles,g.optString("id"),g.optString("url")),"real subscription refresh preserves group");
      check(!SubscriptionMetadata.providerName(fetched.group).equals("اشتراک من"),"provider account name found: "+SubscriptionMetadata.providerName(fetched.group));
    }
    count=store.snapshot().size();
    a=(MainActivity)startActivitySync(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    for(JSONObject g:new ArrayList<>(store.groups)){
      String provider=SubscriptionMetadata.providerName(g),alias=SubscriptionMetadata.alias(g);String expected=provider+(alias.isEmpty()||alias.equals(provider)?"":" ("+alias+")");
      check(a.groupDisplayName(g).equals(expected),"provider account followed by optional alias");
    }
    main(()->a.pageForTest("servers"));
    check(!has(a.getWindow().getDecorView(),"پینگ واقعی؛ نمایش از کمترین تأخیر"),"removed ping description absent");
    TextView selectedSub=(TextView)a.getWindow().getDecorView().findViewWithTag("selected-subscription");
    check(selectedSub!=null&&selectedSub.getText().toString().startsWith("ساب انتخاب‌شده: ")&&selectedSub.getTextSize()/a.getResources().getDisplayMetrics().scaledDensity>=18,"selected subscription header is large and explicit");
    final View[] tab={null};main(()->tab[0]=findDescription(a.getWindow().getDecorView(),"سرورها"));
    check(tab[0]!=null,"real Servers navigation button located");
    Object adapterBefore=field("serverAdapter");
    main(()->{for(int i=0;i<500;i++)tab[0].performClick();});
    check(field("serverAdapter")==adapterBefore,"500 repeated Servers tab taps preserve list and adapter");
    ExecutorService busyIo=(ExecutorService)field("io");CountDownLatch entered=new CountDownLatch(4),release=new CountDownLatch(1);
    for(int i=0;i<4;i++)busyIo.execute(()->{entered.countDown();try{release.await(20,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}});
    check(entered.await(5,TimeUnit.SECONDS),"download executor deliberately occupied");
    try{main(()->a.pageForTest("servers"));ServerListAdapter immediate=(ServerListAdapter)field("serverAdapter");check(immediate.getCount()>0,"server list loads immediately while download executor is busy");check(!has(a.getWindow().getDecorView(),"در حال آماده‌سازی فهرست…"),"preparing list placeholder never appears");}finally{release.countDown();}
    for(int i=0;i<30;i++){main(()->{a.pageForTest("home");a.pageForTest("servers");});check(((ServerListAdapter)field("serverAdapter")).getCount()>0,"rapid page change loads list "+i);}
    JSONObject active=store.activeGroup();if(active!=null&&!active.optString("url").isEmpty()){
      String savedAlias=SubscriptionMetadata.alias(active),groupId=active.optString("id"),address=active.optString("url");
      try{store.editGroup(groupId,"hh",address);main(()->a.pageForTest("servers"));check(has(a.getWindow().getDecorView(),SubscriptionMetadata.providerName(active)+" (hh)"),"custom alias appears in parentheses after actual account");}finally{store.editGroup(groupId,savedAlias,address);}
    }
    main(()->a.pageForTest("servers"));
    ServerListAdapter adapter=(ServerListAdapter)field("serverAdapter");
    check(adapter.getCount()>0,"server list loaded");
    final Profile[] last={null};
    main(()->{for(int i=0;i<300;i++){
      Profile p=adapter.profiles.get(i%adapter.getCount());
      ServerListAdapter.Card row=(ServerListAdapter.Card)adapter.getView(i%adapter.getCount(),null,null);
      row.surface.performClick();last[0]=p;
    }});waitForIdleSync();check(store.selected().id.equals(last[0].id),"300 rapid actual row clicks keep last selection");
    main(()->{for(int i=0;i<adapter.getCount();i++){
      ServerListAdapter.Card row=(ServerListAdapter.Card)adapter.getView(i,null,null);
      boolean chosen=adapter.profiles.get(i).id.equals(last[0].id);
      check(row.selected.getText().toString().equals(chosen?"✓":""),"selection marker agrees with stored selection");
    }});
    List<Profile> candidates=new ArrayList<>();for(Profile p:store.snapshot())if(p.nativeExecutable()&&!CountryNames.metadataLabel(p.name))candidates.add(p);
    log("MEASURE profiles="+candidates.size());
    QuickPing.test(c,candidates,(done,total,p)->{},()->false);
    log("MEASURE successful="+candidates.stream().filter(p->p.pingVerified&&p.pingStatus>0).count());
    Profile fastest=candidates.stream().filter(p->p.pingVerified&&p.pingStatus>0).min(Comparator.comparingInt(p->p.pingStatus)).orElseThrow(()->new AssertionError("No real HTTPS ping succeeded"));
    check(true,"real HTTPS ping succeeded");store.select(fastest);
    log("CONNECT "+fastest.protocolLabel()+" "+CountryNames.country(fastest.name)+" ping="+fastest.pingStatus);
    Profile other=store.snapshot().stream().filter(p->!p.id.equals(fastest.id)).findFirst().get();
    check(android.net.VpnService.prepare(c)==null,"VPN permission already granted");
    main(()->{a.pageForTest("home");a.toggleVpn();a.toggleVpn();a.toggleVpn();a.selectServer(other);});
    phase("connected");check(NexoraVpnService.connectedProfileId.equals(fastest.id),"connection uses profile captured at start");
    check(store.selected().id.equals(other.id),"connecting does not overwrite a newer selection");
    check(!NexoraVpnService.proxyMode,"connection uses internal Android TUN");
    CountDownLatch latch=new CountDownLatch(1);boolean[] route={false};String[] report={"no report"};
    Intent request=new Intent().setComponent(new ComponentName(getContext().getPackageName(),"ir.nexora.android.ui.PhoneRoute221Receiver"));
    c.sendOrderedBroadcast(request,null,new BroadcastReceiver(){public void onReceive(Context context,Intent intent){route[0]=getResultCode()==-1;report[0]=getResultData();latch.countDown();}},new Handler(Looper.getMainLooper()),0,null,null);
    check(latch.await(120,TimeUnit.SECONDS),"independent app network test completed");log("NETWORK "+report[0]);
    if(!route[0])throw new AssertionError("App endpoint network test failed: "+report[0]);
    check(true,"UDP DNS, concurrent HTTPS and Telegram Instagram through internal VPN");
    SystemClock.sleep(400);main(()->{a.toggleVpn();a.toggleVpn();a.toggleVpn();});phase("idle");
    check(true,"rapid disconnect taps release VPN once");check(store.snapshot().size()==count,"profile count preserved");
    result.putString("stream","PASS "+checks+" phone checks\n");
  }catch(Throwable failure){log("FAIL "+android.util.Log.getStackTraceString(failure));result.putString("stream","FAIL "+failure);}
  finally{try{if(!connectedBefore&&c!=null&&!NexoraVpnService.phase.equals("idle"))stop();restore();if(a!=null)main(()->a.pageForTest("home"));}catch(Exception ignored){}}
  finish(result.getString("stream","").startsWith("PASS")?Activity.RESULT_OK:Activity.RESULT_CANCELED,result);}
}
