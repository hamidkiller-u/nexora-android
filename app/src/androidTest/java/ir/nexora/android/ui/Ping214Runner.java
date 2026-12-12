package ir.nexora.android.ui;
import android.app.*;import android.content.*;import android.os.*;import ir.nexora.android.core.*;import ir.nexora.android.vpn.*;import java.io.*;import java.util.*;

/** Real authenticated SOCKS5 outbound, TLS/HTTPS verification, and active Android TUN. */
public final class Ping214Runner extends Instrumentation {
  int checks;Context c;Store store;
  public void onCreate(Bundle b){super.onCreate(b);start();}
  void check(boolean ok,String label){if(!ok)throw new AssertionError(label);checks++;Bundle b=new Bundle();b.putString("stream","PASS "+label+"\n");sendStatus(0,b);}
  void phase(String expected)throws Exception{long end=SystemClock.elapsedRealtime()+35000;while(SystemClock.elapsedRealtime()<end){if(NexoraVpnService.phase.equals(expected))return;if(NexoraVpnService.phase.equals("error"))throw new IOException(NexoraVpnService.diagnostic);SystemClock.sleep(100);}throw new IOException("Expected "+expected+" got "+NexoraVpnService.phase);}
  public void onStart(){Bundle result=new Bundle();try{
    c=getTargetContext();store=Store.get(c);store.prefs.edit().clear().putString("language","en").putBoolean("autoSubscriptions",false).putBoolean("batteryPromptShown",true).putBoolean("widgetSetup214",true).commit();
    synchronized(store){store.profiles.clear();store.groups.clear();}store.save();
    List<Profile> profiles=new ArrayList<>();for(int i=0;i<6;i++)profiles.add(ExternalProfiles.parseOrV2Ray("socks5://test:password@10.0.2.2:19680#verified-"+i));
    Profile bad=ExternalProfiles.parseOrV2Ray("socks5://test:wrong-password@10.0.2.2:19680#wrong-auth");profiles.add(bad);store.add(profiles);store.select(profiles.get(0));
    MainActivity a=(MainActivity)startActivitySync(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();
    // Deliberately retain an obsolete value: service must still establish TUN.
    store.prefs.edit().putString("connectionMode","proxy").commit();
    check(android.net.VpnService.prepare(c)==null,"Android VPN permission is granted and package prepared");
    runOnMainSync(()->c.startForegroundService(new Intent(c,NexoraVpnService.class)));phase("connected");
    check(!NexoraVpnService.proxyMode,"obsolete proxy preference cannot enable proxy-only connection");
    String active=NexoraVpnService.connectedProfileId;
    store.prefs.edit().putBoolean("iran",true).putBoolean("ads",true).putBoolean("adult",true).commit();
    long start=SystemClock.elapsedRealtime();List<Integer> steps=new ArrayList<>();
    QuickPing.test(c,profiles,(done,total,p)->{steps.add(done);if(p!=null){Bundle b=new Bundle();b.putString("stream","RESULT "+p.name+" = "+p.pingStatus+"\n");sendStatus(0,b);}},()->false);
    long elapsed=SystemClock.elapsedRealtime()-start;
    for(int i=0;i<6;i++)check(profiles.get(i).pingStatus>0&&profiles.get(i).pingVerified,"parallel native worker verifies HTTPS through authenticated outbound "+i);
    check(store.prefs.getBoolean("iran",false)&&store.prefs.getBoolean("ads",false)&&store.prefs.getBoolean("adult",false),"parallel probes load Iran, ads and adult rule sets from the shared read-only asset paths");
    check(bad.pingStatus==-1&&!bad.pingVerified,"bad authentication cannot be reported as successful ping");
    check(steps.size()==2&&steps.get(1)==7,"results published together without per-profile progress");
    check(NexoraVpnService.phase.equals("connected")&&NexoraVpnService.connectedProfileId.equals(active),"parallel ping leaves active TUN connected to the same profile");
    check(!QuickPing.ACTIVE.get()&&QuickPing.RUNNING.isEmpty(),"batch releases active state and running markers");
    List<Profile> sorted=ServerListQuery.select(profiles,"all",false,"",false,true);check(sorted.get(6)==bad,"failed authentication sorted after all successful servers");
    for(int i=1;i<6;i++)check(sorted.get(i-1).pingStatus<=sorted.get(i).pingStatus,"verified results sorted in ascending latency "+i);
    long cancelStart=SystemClock.elapsedRealtime();QuickPing.test(c,profiles,(done,total,p)->{if(done==0)QuickPing.cancelled=true;},()->false);
    check(QuickPing.RESULTS.isEmpty()&&!QuickPing.ACTIVE.get(),"cancelled batch cannot publish a stale success");
    check(SystemClock.elapsedRealtime()-cancelStart<3000,"stop responds within three seconds");
    check(NexoraVpnService.phase.equals("connected"),"cancelling ping also preserves active TUN");
    c.startService(new Intent(c,NexoraVpnService.class).setAction(NexoraVpnService.STOP));phase("idle");
    result.putString("stream","PASS "+checks+" actual parallel HTTPS/TUN checks; 7 profiles completed in "+elapsed+" ms\n");finish(Activity.RESULT_OK,result);
  }catch(Throwable e){result.putString("stream","FAIL "+android.util.Log.getStackTraceString(e));finish(Activity.RESULT_CANCELED,result);}finally{try{c.startService(new Intent(c,NexoraVpnService.class).setAction(NexoraVpnService.STOP));}catch(Exception ignored){}}}
}
