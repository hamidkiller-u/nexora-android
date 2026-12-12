package ir.nexora.android.core;

import android.content.*;
import android.os.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Owns a private bound service, keeping the two native Go runtimes in separate processes. */
public final class SingBoxRuntime {
  private static volatile ISingBoxEngine remote;
  private static Context boundContext;
  private static ServiceConnection connection;
  private SingBoxRuntime() {}

  public static synchronized void start(Context context, String config) throws Exception {
    start(context,config,null);
  }
  public static synchronized void start(Context context,String config,ParcelFileDescriptor tun) throws Exception {
    if (Looper.myLooper() == Looper.getMainLooper()) throw new IllegalStateException("ENGINE_ON_MAIN_THREAD");
    stop();
    Context app = context.getApplicationContext();
    CountDownLatch ready = new CountDownLatch(1);
    connection = new ServiceConnection() {
      public void onServiceConnected(ComponentName name, IBinder binder) {
        remote = ISingBoxEngine.Stub.asInterface(binder); ready.countDown();
      }
      public void onServiceDisconnected(ComponentName name) { remote = null; }
      public void onNullBinding(ComponentName name) { ready.countDown(); }
      public void onBindingDied(ComponentName name) { remote = null; ready.countDown(); }
    };
    try {
      if (!app.bindService(new Intent(app, NativeEnvironment.probe ? (NativeEnvironment.probeSlot==1?SingBoxProbeServiceTwo.class:NativeEnvironment.probeSlot==2?SingBoxProbeServiceThree.class:SingBoxProbeService.class) : SingBoxService.class), connection, Context.BIND_AUTO_CREATE))
        throw new IllegalStateException("SINGBOX_BIND_FAILED");
      boundContext = app;
      if (!ready.await(15, TimeUnit.SECONDS) || remote == null)
        throw new IllegalStateException("SINGBOX_BIND_TIMEOUT");
      String error = tun==null?remote.startEngine(config):remote.startEngineWithTun(config,tun);
      if (!error.isEmpty()) throw new IllegalStateException("SINGBOX_START_" + error);
    } catch (Exception error) { stop(); throw error; }
  }

  public static synchronized boolean isActive() {
    try { return remote != null && remote.isActive(); }
    catch (RemoteException error) { return false; }
  }
  public static long[] traffic(){try{ISingBoxEngine engine=remote;return engine==null?new long[]{0,0}:engine.traffic();}catch(RemoteException error){return new long[]{0,0};}}

  public static synchronized void stop() {
    try { if (remote != null) remote.stopEngine(); } catch (RemoteException ignored) {}
    remote = null;
    if (boundContext != null && connection != null) {
      try { boundContext.unbindService(connection); } catch (IllegalArgumentException ignored) {}
    }
    boundContext = null; connection = null;
  }
}
