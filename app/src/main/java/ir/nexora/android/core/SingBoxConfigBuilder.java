package ir.nexora.android.core;

import java.net.URI;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/** sing-box configuration for profiles that Xray cannot run. */
public final class SingBoxConfigBuilder {
  private SingBoxConfigBuilder() {}

  public static JSONObject build(Profile profile, android.content.SharedPreferences prefs) throws Exception {
    if(profile.protocol.equals("singbox-json"))return importedConfig(profile,prefs);
    JSONObject config = profile.protocol.equals("wireguard")
        ? buildWireGuard(profile, prefs.getString("dns", "1.1.1.1"), prefs.getString("bypass", ""))
        : profile.protocol.equals("openvpn") ? OpenVpnConfigBuilder.build(profile,prefs)
        : build(profile, prefs.getString("dns", "1.1.1.1"), prefs.getString("bypass", ""));
    config.getJSONArray("inbounds").getJSONObject(0)
        .put("listen_port", prefs.getInt("socksPort", ConfigBuilder.SOCKS_PORT))
        .put("listen", prefs.getBoolean("lan", false) ? "0.0.0.0" : "127.0.0.1");
    config.getJSONArray("inbounds").put(new JSONObject().put("type", "http").put("tag", "http-in")
        .put("listen", prefs.getBoolean("lan", false) ? "0.0.0.0" : "127.0.0.1")
        .put("listen_port", prefs.getInt("httpPort", 10809)));
    JSONArray rules = config.getJSONObject("route").getJSONArray("rules"), sets = new JSONArray();
    // DNS hijacking remains first; reject lists precede direct routes.
    JSONArray ordered = new JSONArray().put(rules.get(0));
    for (String tag : new String[] {"ads", "adult"}) if (prefs.getBoolean(tag, false)) {
      sets.put(ruleSet(tag));
      ordered.put(new JSONObject().put("rule_set", tag).put("action", "reject"));
    }
    for (int i = 1; i < rules.length(); i++) ordered.put(rules.get(i));
    ordered.put(new JSONObject().put("ip_is_private", true).put("outbound", "direct"));
    if (prefs.getBoolean("iran", false)) {
      sets.put(ruleSet("ir"));
      ordered.put(new JSONObject().put("rule_set", "ir").put("outbound", "direct"));
    }
    config.getJSONObject("route").put("rules", ordered);
    if (sets.length() > 0) config.getJSONObject("route").put("rule_set", sets);
    String strategy = prefs.getString("dnsStrategy", "UseIPv4");
    config.getJSONObject("dns").put("strategy", strategy.equals("UseIPv6") ? "ipv6_only"
        : strategy.equals("UseIP") ? "prefer_ipv4" : "ipv4_only");
    return config;
  }

  private static JSONObject ruleSet(String tag) throws Exception {
    return new JSONObject().put("type", "local").put("tag", tag).put("format", "binary")
        .put("path", tag + ".srs");
  }

  public static JSONObject build(Profile profile, String dns, String bypass) throws Exception {
    if (AdditionalProtocols.supports(profile.protocol)) {
      JSONObject result=baseLocalConfig(dns,bypass,"proxy");
      result.getJSONArray("outbounds").put(0,AdditionalProtocols.outbound(profile)).put(new JSONObject().put("type","direct").put("tag","direct"));
      if(java.util.Arrays.asList("http","https","socks4").contains(profile.protocol))result.getJSONObject("dns").getJSONArray("servers").getJSONObject(1).put("type","tcp");
      return result;
    }
    if (profile.protocol.equals("wireguard")) return buildWireGuard(profile,dns,bypass);
    if (profile.protocol.equals("ssh")) {
      URI uri=new URI(LinkParser.normalize(profile.raw));
      String[] auth=LinkParser.decode(uri.getRawUserInfo()).split(":",2);
      JSONObject ssh=new JSONObject().put("type","ssh").put("tag","proxy").put("server",profile.host).put("server_port",profile.port).put("user",auth[0]);
      if(auth.length>1)ssh.put("password",auth[1]);
      Map<String,String> params=LinkParser.query(uri);
      if(params.containsKey("private_key"))ssh.put("private_key",params.get("private_key"));
      if(params.containsKey("host_key"))ssh.put("host_key",new JSONArray().put(params.get("host_key")));
      if(params.containsKey("private_key_passphrase"))ssh.put("private_key_passphrase",params.get("private_key_passphrase"));
      JSONObject result=baseLocalConfig(dns,bypass,"proxy");
      result.getJSONArray("outbounds").put(0,ssh).put(new JSONObject().put("type","direct").put("tag","direct"));
      result.getJSONObject("dns").getJSONArray("servers").getJSONObject(1).put("type","tcp");
      return result;
    }
    if (!profile.protocol.equals("tuic"))
      throw new IllegalArgumentException("Unsupported sing-box profile");
    URI uri = new URI(profile.raw);
    String[] credentials = LinkParser.decode(uri.getRawUserInfo()).split(":", 2);
    if (credentials.length != 2 || credentials[1].isEmpty())
      throw new IllegalArgumentException("TUIC_CREDENTIALS_INVALID");
    Map<String, String> query = LinkParser.query(uri);
    if (truthy(query.get("allowInsecure")) || truthy(query.get("insecure")))
      throw new IllegalArgumentException("TUIC_INSECURE_TLS_UNSUPPORTED");

    JSONObject tls = new JSONObject().put("enabled", true).put("insecure", false);
    String serverName = query.getOrDefault("sni", query.getOrDefault("server_name", profile.host));
    tls.put("server_name", serverName);
    String alpn = query.get("alpn");
    if (alpn != null && !alpn.trim().isEmpty()) {
      JSONArray protocols = new JSONArray();
      for (String item : alpn.split(",")) protocols.put(item.trim());
      tls.put("alpn", protocols);
    }

    String congestion = query.getOrDefault("congestion_control", "bbr");
    String relay = query.getOrDefault("udp_relay_mode", "native");
    if (!java.util.Arrays.asList("bbr", "cubic", "new_reno").contains(congestion)
        || !java.util.Arrays.asList("native", "quic").contains(relay))
      throw new IllegalArgumentException("TUIC_OPTIONS_INVALID");
    JSONObject outbound =
        new JSONObject()
            .put("type", "tuic")
            .put("tag", "proxy")
            .put("server", profile.host)
            .put("server_port", profile.port)
            .put("uuid", credentials[0])
            .put("password", credentials[1])
            .put("congestion_control", query.getOrDefault("congestion_control", "bbr"))
            .put("udp_relay_mode", query.getOrDefault("udp_relay_mode", "native"))
            .put("tls", tls);

    JSONArray rules = new JSONArray().put(new JSONObject().put("port", 53).put("action", "hijack-dns"));
    JSONArray bypassDomains = new JSONArray();
    if (bypass != null)
      for (String item : bypass.split("[\\n,]")) {
        String domain = item.trim();
        if (domain.startsWith("domain:")) domain = domain.substring("domain:".length());
        if (!domain.isEmpty()) bypassDomains.put(domain);
      }
    if (bypassDomains.length() > 0)
      rules.put(
          new JSONObject().put("domain_suffix", bypassDomains).put("outbound", "direct"));

    JSONObject dnsServer =
        new JSONObject()
            .put("type", "udp")
            .put("tag", "remote")
            .put("server", dns)
            .put("detour", "proxy");
    return new JSONObject()
        .put(
            "inbounds",
            new JSONArray()
                .put(
                    new JSONObject()
                        .put("type", "socks")
                        .put("tag", "socks-in")
                        .put("listen", "127.0.0.1")
                        .put("listen_port", ConfigBuilder.SOCKS_PORT)))
        .put(
            "outbounds",
            new JSONArray()
                .put(outbound)
                .put(new JSONObject().put("type", "direct").put("tag", "direct")))
        .put("dns", new JSONObject().put("servers", new JSONArray().put(new JSONObject().put("type", "udp").put("tag", "bootstrap").put("server", dns)).put(dnsServer)).put("final", "remote"))
        .put(
            "route",
            new JSONObject()
                .put("rules", rules)
                .put("final", "proxy")
                .put("default_domain_resolver", "bootstrap")
                .put("auto_detect_interface", false));
  }

  /** Convert a standard WireGuard .conf into a bundled sing-box endpoint. */
  private static JSONObject buildWireGuard(Profile profile, String dns, String bypass) throws Exception {
    JSONObject config=baseLocalConfig(dns,bypass,"wg-ep");
    config.put("endpoints",new JSONArray().put(WireGuardConfig.endpoint(profile)));
    return config;
  }

  private static JSONObject baseLocalConfig(String dns, String bypass, String finalOutbound) throws Exception {
    org.json.JSONArray rules = new org.json.JSONArray().put(new JSONObject().put("port", 53).put("action", "hijack-dns"));
    if (bypass != null) {
      org.json.JSONArray domains = new org.json.JSONArray();
      for (String item : bypass.split("[\\n,]")) if (!item.trim().isEmpty()) domains.put(item.trim().replaceFirst("^domain:", ""));
      if (domains.length() > 0) rules.put(new JSONObject().put("domain_suffix", domains).put("outbound", "direct"));
    }
    return new JSONObject().put("inbounds", new org.json.JSONArray().put(new JSONObject().put("type", "socks").put("tag", "socks-in").put("listen", "127.0.0.1").put("listen_port", ConfigBuilder.SOCKS_PORT)))
        .put("outbounds", new org.json.JSONArray().put(new JSONObject().put("type", "direct").put("tag", "direct")))
        .put("dns", new JSONObject().put("servers", new org.json.JSONArray().put(new JSONObject().put("type", "udp").put("tag", "bootstrap").put("server", dns)).put(new JSONObject().put("type", "udp").put("tag", "remote").put("server", dns).put("detour", finalOutbound))).put("final", "remote"))
        .put("route", new JSONObject().put("rules", rules).put("final", finalOutbound).put("default_domain_resolver", "bootstrap").put("auto_detect_interface", false));
  }

  private static JSONObject importedConfig(Profile profile,android.content.SharedPreferences prefs)throws Exception{
    JSONObject config=new JSONObject(profile.raw);
    // Display metadata belongs to the saved profile, not the native schema.
    config.remove("remarks");
    config.remove("name");
    String listen=prefs.getBoolean("lan",false)?"0.0.0.0":"127.0.0.1";
    JSONArray old=config.optJSONArray("inbounds");
    java.util.Set<String> tags=new java.util.HashSet<>();
    if(old!=null)for(int i=0;i<old.length();i++)tags.add(old.getJSONObject(i).optString("tag"));
    String socks="nexora-socks",http="nexora-http";while(tags.contains(socks))socks+="-local";while(tags.contains(http))http+="-local";
    config.put("inbounds",new JSONArray().put(new JSONObject().put("type","socks").put("tag",socks).put("listen",listen).put("listen_port",prefs.getInt("socksPort",ConfigBuilder.SOCKS_PORT)))
        .put(new JSONObject().put("type","http").put("tag",http).put("listen",listen).put("listen_port",prefs.getInt("httpPort",10809))));
    if(!config.has("route"))config.put("route",new JSONObject());
    JSONObject route=config.getJSONObject("route");
    JSONArray outs=config.optJSONArray("outbounds"),eps=config.optJSONArray("endpoints");
    if(!route.has("final")){
      JSONObject first=outs!=null&&outs.length()>0?outs.getJSONObject(0):eps.getJSONObject(0);
      if(first.optString("tag").isEmpty())first.put("tag","nexora-imported");route.put("final",first.getString("tag"));
    }
    route.put("auto_detect_interface",false);
    return config;
  }

  private static boolean truthy(String value) {
    return value != null
        && (value.equalsIgnoreCase("true") || value.equals("1") || value.equalsIgnoreCase("yes"));
  }
}
