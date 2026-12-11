package ir.nexora.android.core;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;

/** This process loads libbox only; Xray's gomobile runtime stays in the main process. */
public class SingBoxService extends Service {
  public void onCreate() { super.onCreate(); NativeEnvironment.singBox = true; }
  private final ISingBoxEngine.Stub binder = new ISingBoxEngine.Stub() {
    public String startEngine(String config) {
      try { SingBoxEngine.start(SingBoxService.this, config); return ""; }
      catch (Throwable error) { SingBoxEngine.stop(); return error.getClass().getSimpleName(); }
    }
    public void stopEngine() { SingBoxEngine.stop(); }
    public String startEngineWithTun(String config,android.os.ParcelFileDescriptor tun){
      try{SingBoxEngine.start(SingBoxService.this,config,tun);return "";}catch(Throwable error){SingBoxEngine.stop();return error.getClass().getSimpleName();}
    }
    public long[] traffic(){return SingBoxEngine.traffic();}
    public boolean isActive() { return SingBoxEngine.isActive(); }
  };
  public IBinder onBind(Intent intent) { return binder; }
  public boolean onUnbind(Intent intent) { SingBoxEngine.stop(); stopSelf(); return false; }
  public void onDestroy() { SingBoxEngine.stop(); super.onDestroy(); }
}
