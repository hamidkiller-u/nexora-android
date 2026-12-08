package ir.nexora.android.core;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.json.JSONObject;

public final class Profile {
  public String id, name, raw, protocol, host, group;
  public int port, latency = -1;
  public boolean favorite;
  public volatile long pingAt;
  public volatile int pingStatus;
  public volatile boolean pingVerified;

  public boolean external() {
    return protocol.equals("openvpn") || protocol.equals("wireguard") || protocol.equals("ssh");
  }

  public Profile(String raw, String name, String protocol, String host, int port) {
    this.raw = raw;
    this.name = name;
    this.protocol = protocol;
    this.host = host;
    this.port = port;
    this.group = "manual";
    assignGroup("manual");
  }

  public void assignGroup(String group) {
    this.group = group;
    id = hash(raw + "\u0000" + group);
  }

  public static String hash(String value) {
    try {
      byte[] hash =
          MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
      StringBuilder s = new StringBuilder();
      final char[] hex="0123456789abcdef".toCharArray();
      for (byte b : hash) s.append(hex[(b&255)>>>4]).append(hex[b&15]);
      return s.toString();
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  public JSONObject json() throws Exception {
    return new JSONObject()
        .put("raw", raw)
        .put("name", name)
        .put("group", group)
        .put("favorite", favorite).put("latency", latency).put("pingAt", pingAt).put("pingStatus", pingStatus).put("pingVerified",pingVerified);
  }

  public static Profile fromJson(JSONObject o) throws Exception {
    Profile p = ExternalProfiles.parseOrV2Ray(o.getString("raw"));
    p.name = o.optString("name", p.name);
    p.assignGroup(o.optString("group", "manual"));
    p.favorite = o.optBoolean("favorite");
    p.latency = o.optInt("latency", -1); p.pingAt = o.optLong("pingAt"); p.pingStatus = o.optInt("pingStatus");
    p.pingVerified=o.optBoolean("pingVerified",false);
    if(p.pingStatus>0&&!p.pingVerified)p.pingStatus=0; // Old TCP handshakes are not HTTPS measurements.
    return p;
  }
}
