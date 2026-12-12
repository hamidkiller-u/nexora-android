package ir.nexora.android.core;

import java.util.*;
import org.json.*;

public final class ConfigBuilder {
  public static final int SOCKS_PORT = 10808;

  public static JSONObject build(Profile p, android.content.SharedPreferences prefs)
      throws Exception {
    if (p.external() || p.usesSingBox()) throw new IllegalArgumentException("Profile requires its matching built-in engine");
    JSONObject root =
        build(
            p,
            prefs.getBoolean("iran", false),
            prefs.getBoolean("ads", false),
            prefs.getString("dns", "1.1.1.1"),
            prefs.getString("bypass", ""),
            prefs.getBoolean("fragmentTls", false));
    String listen = prefs.getBoolean("lan", false) ? "0.0.0.0" : "127.0.0.1";
    JSONArray in = root.getJSONArray("inbounds");
    in.getJSONObject(0).put("listen", listen).put("port", prefs.getInt("socksPort", SOCKS_PORT));
    in.put(
        new JSONObject()
            .put("tag", "http-in")
            .put("protocol", "http")
            .put("listen", listen)
            .put("port", prefs.getInt("httpPort", 10809)));
    root.getJSONObject("dns").put("queryStrategy", prefs.getString("dnsStrategy", "UseIPv4"));
    JSONArray rules = root.getJSONObject("routing").getJSONArray("rules");

    if (prefs.getBoolean("adult", false)) {
      JSONArray withBlock =
          new JSONArray()
              .put(rule("block").put("domain", new JSONArray().put("geosite:category-porn")));
      for (int i = 0; i < rules.length(); i++) withBlock.put(rules.get(i));
      root.getJSONObject("routing").put("rules", withBlock);
    }
    return root;
  }

  public static JSONObject build(
      Profile p, boolean iranDirect, boolean blockAds, String dns, String bypass) throws Exception {
    return build(p, iranDirect, blockAds, dns, bypass, false);
  }

  public static JSONObject build(
      Profile p, boolean iranDirect, boolean blockAds, String dns, String bypass,
      boolean fragmentTls) throws Exception {
    JSONObject root = p.protocol.equals("json") ? new JSONObject(p.raw) : new JSONObject();
    JSONArray outs =
        p.protocol.equals("json")
            ? root.getJSONArray("outbounds")
            : new JSONArray().put(LinkParser.outbound(p));
    // Own tags are reserved; imported entries are otherwise preserved.
    Set<String> tags = new HashSet<>();
    for (int i = 0; i < outs.length(); i++) tags.add(outs.getJSONObject(i).optString("tag"));
    if (!tags.contains("direct"))
      outs.put(
          new JSONObject()
              .put("tag", "direct")
              .put("protocol", "freedom")
              .put("settings", new JSONObject().put("domainStrategy", "UseIP")));
    if (!tags.contains("block"))
      outs.put(new JSONObject().put("tag", "block").put("protocol", "blackhole"));
    if (!tags.contains("dns-out"))
      outs.put(new JSONObject().put("tag", "dns-out").put("protocol", "dns"));
    // Some providers pass TCP while dropping UDP. DNS must not depend on their UDP relay.
    String proxyTag=outs.getJSONObject(0).optString("tag","nexora-proxy");
    outs.getJSONObject(0).put("tag",proxyTag);
    for(int i=0;i<outs.length();i++)if(outs.getJSONObject(i).optString("tag").equals("dns-out"))
      outs.getJSONObject(i).put("settings",new JSONObject().put("network","tcp").put("address",dns).put("port",53))
          .put("proxySettings",new JSONObject().put("tag",proxyTag));
    if (fragmentTls && supportsTlsFragment(p)) {
      JSONObject proxy = null;
      for (int i = 0; i < outs.length(); i++) {
        JSONObject candidate = outs.getJSONObject(i);
        if (candidate.optString("tag").equals("proxy")) {
          proxy = candidate;
          break;
        }
      }
      if (proxy != null) {
        JSONObject stream = proxy.optJSONObject("streamSettings");
        if (stream != null) {
          stream.put("sockopt", new JSONObject().put("dialerProxy", "nexora-fragment"));
          outs.put(
              new JSONObject()
                  .put("tag", "nexora-fragment")
                  .put("protocol", "freedom")
                  .put(
                      "settings",
                      new JSONObject()
                          .put(
                              "fragment",
                              new JSONObject()
                                  .put("packets", "tlshello")
                                  .put("length", "1-3")
                                  .put("interval", "1-5"))));
        }
      }
    }
    root.put("outbounds", outs).put("log", new JSONObject().put("loglevel", "warning"));
    root.put("stats", new JSONObject())
        .put(
            "policy",
            new JSONObject()
                .put(
                    "system",
                    new JSONObject()
                        .put("statsOutboundUplink", true)
                        .put("statsOutboundDownlink", true)));
    root.put(
        "inbounds",
        new JSONArray()
            .put(
                new JSONObject()
                    .put("tag", "socks-in")
                    .put("listen", "127.0.0.1")
                    .put("port", SOCKS_PORT)
                    .put("protocol", "socks")
                    .put("settings", new JSONObject().put("auth", "noauth").put("udp", true))
                    .put(
                        "sniffing",
                        new JSONObject()
                            .put("enabled", true)
                            .put("routeOnly", true)
                            .put(
                                "destOverride",
                                new JSONArray(Arrays.asList("http", "tls", "quic"))))));
    root.put(
        "dns",
        new JSONObject().put("servers", new JSONArray().put(p.protocol.equals("dnstt") ? "tcp://" + dns : dns)).put("queryStrategy", "UseIPv4"));
    JSONArray rules = new JSONArray();
    rules.put(rule("dns-out").put("inboundTag", new JSONArray().put("socks-in")).put("port", "53"));
    if (p.protocol.equals("dnstt")) rules.put(rule("block").put("network", "udp"));
    if (blockAds)
      rules.put(rule("block").put("domain", new JSONArray().put("geosite:category-ads-all")));
    rules.put(rule("direct").put("ip", new JSONArray().put("geoip:private")));
    JSONArray domains = new JSONArray();
    for (String domain : bypass.split("[\\n,]"))
      if (!domain.trim().isEmpty()) domains.put("domain:" + domain.trim());
    if (domains.length() > 0) rules.put(rule("direct").put("domain", domains));
    if (iranDirect) {
      rules.put(rule("direct").put("domain", new JSONArray().put("domain:ir")));
      rules.put(rule("direct").put("ip", new JSONArray().put("geoip:ir")));
    }
    if (p.protocol.equals("json") && root.has("routing")) {
      JSONArray original = root.getJSONObject("routing").optJSONArray("rules");
      if (original != null) for (int i = 0; i < original.length(); i++) rules.put(original.get(i));
    }
    root.put("routing", new JSONObject().put("domainStrategy", "IPIfNonMatch").put("rules", rules));
    return root;
  }

  private static JSONObject rule(String target) throws Exception {
    return new JSONObject().put("type", "field").put("outboundTag", target);
  }

  private static boolean supportsTlsFragment(Profile p) throws Exception {
    if (!(p.protocol.equals("vless") || p.protocol.equals("vmess") || p.protocol.equals("trojan")))
      return false;
    JSONObject outbound = LinkParser.outbound(p);
    JSONObject stream = outbound.optJSONObject("streamSettings");
    if (stream == null) return false;
    String security = stream.optString("security", "none");
    return security.equals("tls") || security.equals("reality");
  }
}
