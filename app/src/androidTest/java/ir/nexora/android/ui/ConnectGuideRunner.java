package ir.nexora.android.ui;

import android.app.*;
import android.content.*;
import android.os.*;
import ir.nexora.android.core.*;
import java.util.*;

/** Record Android's real VPN permission step, then cancel without starting a tunnel. */
public final class ConnectGuideRunner extends Instrumentation {
  public void onCreate(Bundle b){super.onCreate(b);start();}
  public void onStart(){Bundle result=new Bundle();try{
    getTargetContext().getSharedPreferences("settings",0).edit().putString("language","fa").commit();
    MainActivity a=(MainActivity)startActivitySync(new Intent(getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    if(android.net.VpnService.prepare(getTargetContext())==null)throw new Exception("VPN permission already granted");
    runOnMainSync(()->a.pageForTest("home"));waitForIdleSync();
    Bundle begin=new Bundle();begin.putString("stream","RECORD_BEGIN\n");sendStatus(0,begin);SystemClock.sleep(1800);
    runOnMainSync(a::toggleVpn);SystemClock.sleep(4500);
    sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK);SystemClock.sleep(1200);
    Bundle end=new Bundle();end.putString("stream","RECORD_END\n");sendStatus(0,end);
    result.putString("stream","PASS Android VPN permission shown and cancelled\n");finish(Activity.RESULT_OK,result);
  }catch(Throwable error){result.putString("stream","FAILED "+error+"\n");finish(Activity.RESULT_CANCELED,result);}}
}
