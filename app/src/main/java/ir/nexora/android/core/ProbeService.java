package ir.nexora.android.core;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import java.net.*;
import org.json.JSONObject;
import tunnel.Tunnel;

/** Separate process: a measurement can never stop the user's VPN core. */
public final class ProbeService extends Service {
  public void onCreate() { super.onCreate(); NativeEnvironment.probe = true; }
  private final IProfileProbe.Stub binder = new IProfileProbe.Stub() {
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
      } catch (Throwable failure) { return -1; }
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
