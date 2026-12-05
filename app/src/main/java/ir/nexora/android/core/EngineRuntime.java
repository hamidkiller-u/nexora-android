package ir.nexora.android.core;

import android.content.Context;
import android.content.SharedPreferences;
import tunnel.Tunnel;

/** Call under CoreRuntime.LEASE; the same engine dispatch is used for tests and VPN. */
public final class EngineRuntime {
  private static String protocol = "";
  private EngineRuntime() {}

  public static synchronized void start(Context context, Profile profile, SharedPreferences prefs)
      throws Exception {
    stop();
    try {
      if (profile.protocol.equals("tuic")) {
        SingBoxRuntime.start(context, SingBoxConfigBuilder.build(profile, prefs).toString());
      } else {
        if (profile.protocol.equals("dnstt")) DnsttRuntime.start(context, profile);
        Tunnel.start(ConfigBuilder.build(profile, prefs).toString());
      }
      protocol = profile.protocol;
    } catch (Exception | LinkageError error) { stop(); throw error; }
  }

  public static synchronized boolean isRunning() {
    if (protocol.isEmpty()) return false;
    if (protocol.equals("tuic")) return SingBoxRuntime.isActive();
    return Tunnel.isRunning() && (!protocol.equals("dnstt") || DnsttRuntime.isRunning());
  }

  public static synchronized void stop() {
    protocol = "";
    SingBoxRuntime.stop();
    DnsttRuntime.stop();
    try { Tunnel.stop(); } catch (Throwable ignored) {}
  }
}
