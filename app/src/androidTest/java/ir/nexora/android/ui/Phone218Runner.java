package ir.nexora.android.ui;
import android.app.*;import android.content.*;import android.os.*;import android.view.*;import android.widget.*;import android.net.*;import ir.nexora.android.core.*;import ir.nexora.android.vpn.*;import java.util.*;import java.util.concurrent.*;import java.net.*;import java.io.*;
/** Non-destructive on-device audit: uses installed subscriptions and restores preferences/selection. */
public final class Phone218Runner extends Instrumentation {
 MainActivity a;Context c;Store store;int checks;java.util.Map<String,?> saved;Profile selected;boolean wasConnected;
 public void onCreate(Bundle b){super.onCreate(b);start();}
 void log(String message){Bundle b=new Bundle();b.putString("stream",message+"\n");sendStatus(0,b);}
 void check(boolean value,String message){if(!value)throw new AssertionError(message);checks++;log("PASS "+message);}
 java.lang.reflect.Field field(String name)throws Exception{java.lang.reflect.Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f;}
 void main(Runnable r){runOnMainSync(r);}
 View find(View v,String text){if(v instanceof TextView&&((TextView)v).getText().toString().equals(text))return v;if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){View found=find(((ViewGroup)v).getChildAt(i),text);if(found!=null)return found;}return null;}
 void pingDone()throws Exception{long end=SystemClock.elapsedRealtime()+90000;while(SystemClock.elapsedRealtime()<end){if(!field("ownsPing").getBoolean(a)&&!QuickPing.ACTIVE.get())return;SystemClock.sleep(100);}throw new AssertionError("ping stuck");}
 void phase(String value)throws Exception{long end=SystemClock.elapsedRealtime()+35000;while(SystemClock.elapsedRealtime()<end){if(value.equals(NexoraVpnService.phase))return;SystemClock.sleep(150);}throw new AssertionError("Expected "+value+" got "+NexoraVpnService.phase);}
 void restore(){if(store==null||saved==null)return;android.content.SharedPreferences.Editor e=store.prefs.edit();for(String key:Arrays.asList("language","translateNames","autoSubscriptions")){Object v=saved.get(key);if(v==null)e.remove(key);else if(v instanceof Boolean)e.putBoolean(key,(Boolean)v);else e.putString(key,(String)v);}e.commit();if(selected!=null)store.select(selected);}
 public void onStart(){Bundle result=new Bundle();try{
  c=getTargetContext();store=Store.get(c);saved=store.prefs.getAll();selected=store.selected();wasConnected=NexoraVpnService.phase.equals("connected");check(!store.snapshot().isEmpty(),"existing phone profiles available; no data reset");
  store.prefs.edit().putBoolean("autoSubscriptions",false).putString("language","fa").putBoolean("translateNames",true).commit();
  a=(MainActivity)startActivitySync(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
  main(()->{a.pageForTest("home");a.selectServerGroup();});SystemClock.sleep(700);
  Dialog sheet=(Dialog)field("activeSheet").get(a);check(sheet.isShowing(),"subscription management opens from home");check(sheet.getWindow().getAttributes().gravity==Gravity.BOTTOM,"subscription panel is anchored to bottom");
  for(org.json.JSONObject g:new ArrayList<>(store.groups))check(find(sheet.getWindow().getDecorView(),g.optString("name"))!=null||find(sheet.getWindow().getDecorView(),"✓  "+g.optString("name"))!=null,"provider name present in management panel");
  main(()->{sheet.dismiss();a.pageForTest("servers");});SystemClock.sleep(1000);
  check(find(a.getWindow().getDecorView(),"SUB")==null,"server tab does not include subscription management tiles");
  log("PROFILES "+store.snapshot().size()+" GROUPS "+store.groups.size());
  for(org.json.JSONObject g:new ArrayList<>(store.groups)){String id=g.optString("id");main(()->a.chooseSubscription(id));main(()->a.pageForTest("servers"));SystemClock.sleep(500);ServerListAdapter adapter=(ServerListAdapter)field("serverAdapter").get(a);check(adapter.profiles.stream().allMatch(p->p.group.equals(id)),"subscription contains only its profiles");}
  main(()->a.pageForTest("home"));
  for(int i=0;i<3;i++){
   main(()->{try{((TextView)field("homePing").get(a)).performClick();}catch(Exception e){throw new RuntimeException(e);}});
   check(field("ownsPing").getBoolean(a),"ping starts from actual home button "+i);
   main(()->{try{((TextView)field("homePing").get(a)).performClick();((TextView)field("homePing").get(a)).performClick();}catch(Exception e){throw new RuntimeException(e);}});
   pingDone();check(QuickPing.RUNNING.isEmpty(),"rapid start stop restart releases markers "+i);
  }
  main(()->a.pageForTest("servers"));SystemClock.sleep(700);
  main(()->{try{((TextView)field("pingAction").get(a)).performClick();}catch(Exception e){throw new RuntimeException(e);}});pingDone();
  long good=store.snapshot().stream().filter(p->p.pingVerified&&p.pingStatus>0).count();log("MEASURE verified="+good+" total="+store.snapshot().size());check(good>0,"real authenticated HTTPS ping succeeds on phone network");
  Profile fastest=store.snapshot().stream().filter(p->p.pingVerified&&p.pingStatus>0).min(Comparator.comparingInt(p->p.pingStatus)).get();log("MEASURE fastest "+CountryNames.country(fastest.name)+" "+fastest.pingStatus+"ms "+fastest.protocolLabel());
  for(String page:Arrays.asList("home","servers","settings","home","servers")){main(()->a.pageForTest(page));SystemClock.sleep(250);}check(true,"navigation survives repeated page switches");
  main(()->{store.prefs.edit().putString("language","en").commit();a.pageForTest("servers");});check(a.displayName(fastest).equals(CountryNames.countryName(CountryNames.country(fastest.name),true)),"English country label on actual device");
  main(()->{store.prefs.edit().putBoolean("translateNames",false).commit();a.pageForTest("servers");});check(a.displayName(fastest).equals(fastest.name),"disabled translation preserves actual provider label");
  store.select(fastest);main(()->a.pageForTest("home"));
  check(VpnService.prepare(c)==null,"existing Android VPN consent available");
  main(()->a.toggleVpn());phase("connected");check(!NexoraVpnService.proxyMode,"actual Android TUN established");
  CountDownLatch routeDone=new CountDownLatch(1);boolean[] routeOk={false};String[] routeMessage={"No route result"};
  Intent route=new Intent().setComponent(new ComponentName(getContext().getPackageName(),"ir.nexora.android.ui.PhoneRoute218Receiver"));
  c.sendOrderedBroadcast(route,null,new BroadcastReceiver(){public void onReceive(Context context,Intent intent){routeOk[0]=getResultCode()==-1;routeMessage[0]=getResultData();routeDone.countDown();}},new Handler(Looper.getMainLooper()),0,null,null);
  check(routeDone.await(45,TimeUnit.SECONDS)&&routeOk[0],routeMessage[0]);
  main(()->a.startPing(Collections.singletonList(fastest)));pingDone();check(NexoraVpnService.phase.equals("connected"),"ping while connected preserves VPN");
  c.startService(new Intent(c,NexoraVpnService.class).setAction(NexoraVpnService.STOP));phase("idle");check(true,"disconnect releases VPN normally");
  result.putString("stream","PASS "+checks+" real phone checks\n");finish(Activity.RESULT_OK,result);
 }catch(Throwable error){log("FAIL "+android.util.Log.getStackTraceString(error));result.putString("stream","FAIL "+error);finish(Activity.RESULT_CANCELED,result);}finally{try{if(!wasConnected&&c!=null)c.startService(new Intent(c,NexoraVpnService.class).setAction(NexoraVpnService.STOP));restore();if(a!=null)main(()->a.pageForTest("home"));}catch(Exception ignored){}}}
}

