package ir.nexora.android.core;

import android.content.Context;
import android.content.SharedPreferences;
import tunnel.Tunnel;

/** Call under CoreRuntime.LEASE; the same engine dispatch is used for tests and VPN. */
public final class EngineRuntime {
  private static String protocol = "";
  private static boolean singBox;
  private EngineRuntime() {}

  public static synchronized void start(Context context, Profile profile, SharedPreferences prefs)
      throws Exception {
    start(context,profile,prefs,null);
  }

  public static synchronized void start(Context context,Profile profile,SharedPreferences prefs,android.os.ParcelFileDescriptor tun)throws Exception{
    stop();
    try {
      if (profile.usesSingBox()) {
        org.json.JSONObject config=SingBoxConfigBuilder.build(profile,prefs);
        if(tun!=null)config.getJSONArray("inbounds").put(new org.json.JSONObject().put("type","tun").put("tag","nexora-tun").put("address",new org.json.JSONArray().put("10.0.0.2/32").put("fd00:1:fd00:1::2/128")).put("mtu",1500).put("stack","gvisor").put("auto_route",false));
        SingBoxRuntime.start(context,config.toString(),tun);
      } else {
        if (profile.protocol.equals("dnstt")) DnsttRuntime.start(context, profile);
        Tunnel.start(ConfigBuilder.build(profile, prefs).toString());
      }
      protocol = profile.protocol;
      singBox = profile.usesSingBox();
    } catch (Exception | LinkageError error) { stop(); throw error; }
  }

  public static synchronized boolean isRunning() {
    if (protocol.isEmpty()) return false;
    if (singBox) return SingBoxRuntime.isActive();
    return Tunnel.isRunning() && (!protocol.equals("dnstt") || DnsttRuntime.isRunning());
  }

  public static synchronized void stop() {
    protocol = "";
    singBox = false;
    SingBoxRuntime.stop();
    DnsttRuntime.stop();
    try { Tunnel.stop(); } catch (Throwable ignored) {}
  }
}
