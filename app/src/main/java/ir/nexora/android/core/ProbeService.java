package ir.nexora.android.core;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import java.net.*;
import org.json.JSONObject;
import tunnel.Tunnel;

/** Separate process: a measurement can never stop the user's VPN core. */
public class ProbeService extends Service {
  public void onCreate() { super.onCreate(); NativeEnvironment.probe = true; }
  private final IProfileProbe.Stub binder = new IProfileProbe.Stub() {
    public synchronized int[] measureBatch(String config,int[] ports) {
      int[] values=new int[ports.length];java.util.Arrays.fill(values,-1);
      java.util.concurrent.ExecutorService workers=java.util.concurrent.Executors.newFixedThreadPool(Math.max(1,Math.min(ports.length,32)));
      try {
        CoreRuntime.initialize(ProbeService.this);Tunnel.start(config);
        java.util.List<java.util.concurrent.Future<Integer>> calls=new java.util.ArrayList<>();
        for(int port:ports)calls.add(workers.submit(()->{Proxy proxy=new Proxy(Proxy.Type.HTTP,new InetSocketAddress("127.0.0.1",port));try{return ConnectivityProbe.verify(proxy);}catch(java.io.IOException first){return ConnectivityProbe.verify(proxy);}}));
        long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(12);
        for(int i=0;i<ports.length;i++)try{values[i]=calls.get(i).get(Math.max(1,deadline-System.nanoTime()),java.util.concurrent.TimeUnit.NANOSECONDS);}catch(Exception failed){}
      }catch(Throwable failed){java.util.Arrays.fill(values,-3);}finally{workers.shutdownNow();EngineRuntime.stop();}
      return values;
    }
    public synchronized int measure(String raw, String config, int httpPort) {
      try {
        Profile profile = Profile.fromJson(new JSONObject(raw));
        if (!profile.nativeExecutable()) return -2;
        if(profile.usesSingBox())CoreRuntime.prepareAssets(ProbeService.this);else CoreRuntime.initialize(ProbeService.this);
        if (profile.usesSingBox()) SingBoxRuntime.start(ProbeService.this, config);
        else {
          if (profile.protocol.equals("dnstt")) DnsttRuntime.start(ProbeService.this, profile,
              new JSONObject(config).getJSONArray("outbounds").getJSONObject(0).getJSONObject("settings").getJSONArray("servers").getJSONObject(0).getInt("port"));
          Tunnel.start(config);
        }
        Proxy proxy = new Proxy(Proxy.Type.HTTP, new InetSocketAddress("127.0.0.1", httpPort));
        // Retry startup once; still require a valid response through the actual outbound.
        try { return ConnectivityProbe.verify(proxy); }
        catch (java.io.IOException first) { return ConnectivityProbe.verify(proxy); }
      } catch (Throwable failure) {
        if(ir.nexora.android.BuildConfig.DEBUG)android.util.Log.d("NexoraProbe","Measurement failed: "+failure.getClass().getSimpleName());
        return -1;
      }
      finally { EngineRuntime.stop(); }
    }
    public void cancel() {
      // Only this private process is disposable. Bound TUIC child loses its binding as well.
      android.os.Process.killProcess(android.os.Process.myPid());
    }
  };
  public IBinder onBind(Intent intent) { return binder; }
  public boolean onUnbind(Intent intent) { EngineRuntime.stop(); stopSelf(); return false; }
  public void onDestroy() { EngineRuntime.stop(); super.onDestroy(); }
}
