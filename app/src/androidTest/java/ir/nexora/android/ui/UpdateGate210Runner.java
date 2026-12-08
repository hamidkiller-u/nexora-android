package ir.nexora.android.ui;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import ir.nexora.android.BuildConfig;
import ir.nexora.android.core.*;
import ir.nexora.android.vpn.NexoraVpnService;
import java.util.concurrent.atomic.AtomicReference;

/** Debug-only lifecycle regression tests using a synthetic mandatory minimum. */
public final class UpdateGate210Runner extends Instrumentation {
  int checks; MainActivity activity;
  void check(boolean ok,String label) { if(!ok)throw new AssertionError(label);checks++;Bundle b=new Bundle();b.putString("stream","PASS "+label+"\n");sendStatus(0,b); }
  String policy(int minimum) { return "{\"latestVersionCode\":"+Math.max(minimum,BuildConfig.VERSION_CODE)+",\"minimumVersionCode\":"+minimum+",\"downloadUrl\":\"https://nexora.hamidgogoli.ir/downloads/test.apk\",\"sha256\":\""+"0000000000000000000000000000000000000000000000000000000000000000"+"\"}"; }
  boolean has(View view,String text) { if(view instanceof TextView&&((TextView)view).getText().toString().contains(text))return true;if(view instanceof ViewGroup)for(int i=0;i<((ViewGroup)view).getChildCount();i++)if(has(((ViewGroup)view).getChildAt(i),text))return true;return false; }
  void launch() {activity=(MainActivity)startActivitySync(new Intent(getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();}
  public void onCreate(Bundle b){super.onCreate(b);start();}
  public void onStart(){Bundle result=new Bundle();try {
    Context c=getTargetContext();Store store=Store.get(c);store.prefs.edit().putString("language","en").putBoolean("autoSubscriptions",false).putBoolean("connectOnOpen",false).remove("requiredUpdateMinimum").commit();
    store.prefs.edit().remove("updatePolicy").commit();
    UpdateGate.remember(c,UpdatePolicy.parse(policy(BuildConfig.VERSION_CODE)));
    check(!UpdateGate.required(c),"installed build meeting the minimum is usable");
    UpdateGate.remember(c,UpdatePolicy.parse(policy(BuildConfig.VERSION_CODE+1)));
    check(UpdateGate.required(c),"higher minimum locks this installed version");
    UpdateGate.remember(c,UpdatePolicy.parse(policy(0)));
    check(UpdateGate.required(c),"a lower later policy cannot clear a known installation requirement");
    store.prefs.edit().putString("updatePolicy","invalid").commit();
    check(UpdateGate.required(c),"missing or invalid cached policy does not unlock the app");
    store.prefs.edit().putString("updatePolicy",policy(BuildConfig.VERSION_CODE+1)).commit();
    launch();check(has(activity.getWindow().getDecorView(),"Update required"),"launch displays only the mandatory update screen");
    runOnMainSync(()->activity.pageForTest("servers"));waitForIdleSync();
    check(has(activity.getWindow().getDecorView(),"Update required"),"navigation cannot expose the server list while locked");
    c.getSharedPreferences(UpdateInstaller.PREFS,Context.MODE_PRIVATE).edit().putInt("lastStatus",android.content.pm.PackageInstaller.STATUS_FAILURE_ABORTED).commit();
    runOnMainSync(()->{activity.onPause();activity.onResume();});waitForIdleSync();
    check(UpdateGate.required(c)&&has(activity.getWindow().getDecorView(),"Update required"),"canceling Android installation preserves the gate on resume");
    runOnMainSync(()->activity.onBackPressed());waitForIdleSync();launch();
    check(has(activity.getWindow().getDecorView(),"Update required"),"closing and reopening does not unlock the app");
    c.startForegroundService(new Intent(c,NexoraVpnService.class));SystemClock.sleep(900);waitForIdleSync();
    check(NexoraVpnService.phase.equals("idle"),"direct service start is blocked before any connection attempt");
    check(UpdateGate.minimum(c)>BuildConfig.VERSION_CODE,"requirement clears only when installed build reaches its minimum");
    result.putString("stream","PASS "+checks+" mandatory-update lifecycle checks.\n");finish(Activity.RESULT_OK,result);
  }catch(Throwable e){result.putString("stream","FAIL "+android.util.Log.getStackTraceString(e));finish(Activity.RESULT_CANCELED,result);}finally {
    getTargetContext().getSharedPreferences("settings",Context.MODE_PRIVATE).edit().remove("requiredUpdateMinimum").remove("updatePolicy").commit();
  }}
}
