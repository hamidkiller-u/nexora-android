package ir.nexora.android.ui;

import android.app.*;
import android.content.*;
import android.os.*;
import ir.nexora.android.BuildConfig;
import ir.nexora.android.core.*;
import java.lang.reflect.Field;

/** Exercises foreground deferral and duplicate suppression without downloading a full APK. */
public final class AutomaticUpdate216Runner extends Instrumentation {
  int checks;
  void check(boolean ok,String label) { if(!ok)throw new AssertionError(label);checks++;Bundle b=new Bundle();b.putString("stream","PASS "+label+"\n");sendStatus(0,b); }
  Object field(MainActivity a,String name)throws Exception {Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(a);}
  public void onCreate(Bundle b){super.onCreate(b);start();}
  public void onStart(){Bundle result=new Bundle();try {
    Context c=getTargetContext();Store store=Store.get(c);
    store.prefs.edit().putString("language","en").putBoolean("autoSubscriptions",false).putBoolean("batteryPromptShown",true).putBoolean("widgetSetup214",true).remove("requiredUpdateMinimum").remove("updatePolicy").commit();
    MainActivity a=(MainActivity)startActivitySync(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    SystemClock.sleep(8000);waitForIdleSync();
    UpdatePolicy p=UpdatePolicy.parse("{\"latestVersionCode\":"+(BuildConfig.VERSION_CODE+1)+",\"minimumVersionCode\":0,\"downloadUrl\":\"https://nexora.hamidgogoli.ir/downloads/test.apk\",\"sha256\":\""+"0".repeat(64)+"\"}");
    runOnMainSync(()->{a.onPause();a.receivedUpdatePolicy(p,null);});
    check((Integer)field(a,"automaticUpdateAttempt")==0,"policy received in background defers automatic download");
    runOnMainSync(a::onResume);SystemClock.sleep(1200);waitForIdleSync();
    check((Integer)field(a,"automaticUpdateAttempt")==p.latest,"foreground return starts update without tapping download");
    for(int i=0;i<40 && (Boolean)field(a,"downloadingUpdate");i++){SystemClock.sleep(500);waitForIdleSync();}
    check(!(Boolean)field(a,"downloadingUpdate"),"missing delta ends automatic download without fetching full APK");
    runOnMainSync(()->a.receivedUpdatePolicy(p,null));waitForIdleSync();
    check(!(Boolean)field(a,"downloadingUpdate"),"same policy does not repeat downloads after failure or cancellation");
    runOnMainSync(()->{a.onPause();a.onResume();});waitForIdleSync();
    check(!(Boolean)field(a,"downloadingUpdate"),"installer return does not trigger a download loop");
    result.putString("stream","PASS "+checks+" automatic-update lifecycle checks\n");finish(Activity.RESULT_OK,result);
  }catch(Throwable e){result.putString("stream","FAIL "+android.util.Log.getStackTraceString(e));finish(Activity.RESULT_CANCELED,result);}}
}
