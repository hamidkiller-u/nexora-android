package ir.nexora.android.ui;

import android.app.*;
import android.os.Bundle;
import ir.nexora.android.core.*;
import java.net.*;

/** Real native engine test against a synthetic local VLESS server on the emulator host. */
public final class Native206Runner extends Instrumentation {
  public void onCreate(Bundle args){super.onCreate(args);start();}
  public void onStart(){Bundle result=new Bundle();boolean initialized=false;try{
    CoreRuntime.initialize(getTargetContext());
    initialized=true;
    Store store=Store.get(getTargetContext());
    Profile p=LinkParser.parse("vless://11111111-1111-4111-8111-111111111111@10.0.2.2:19091?security=none&type=tcp#Synthetic");
    for(int i=0;i<2;i++){
      EngineRuntime.start(getTargetContext(),p,store.prefs);
      int latency=ConnectivityProbe.verify(new Proxy(Proxy.Type.HTTP,new InetSocketAddress("127.0.0.1",10809)));
      if(latency<1)throw new Exception("No response");
      EngineRuntime.stop();
    }
    result.putString("stream","PASS native proxy traffic through synthetic VLESS and restart\n");finish(Activity.RESULT_OK,result);
  }catch(Throwable error){if(initialized)EngineRuntime.stop();result.putString("stream","FAIL "+android.util.Log.getStackTraceString(error));finish(Activity.RESULT_CANCELED,result);}}
}
