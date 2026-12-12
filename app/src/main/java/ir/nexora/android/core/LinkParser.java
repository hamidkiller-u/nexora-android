package ir.nexora.android.core;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

/** Pure Java parsing, also used by the regression suite. Never logs credentials. */
public final class LinkParser {
  public static String decode(String s) {
    try {
      return URLDecoder.decode(s.replace("+", "%2B"), "UTF-8");
    } catch (java.io.UnsupportedEncodingException impossible) {
      throw new AssertionError(impossible);
    }
  }

  public static String unbase64(String s) {
    String t = s.replaceAll("\\s", "").replace('-', '+').replace('_', '/');
    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
    String alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
    int bits = 0, value = 0;
    boolean padding = false;
    for (int i = 0; i < t.length(); i++) {
      char ch = t.charAt(i);
      if (ch == '=') {
        padding = true;
        continue;
      }
      int n = alphabet.indexOf(ch);
      if (n < 0 || padding) throw new IllegalArgumentException("Base64 نامعتبر");
      value = (value << 6) | n;
      bits += 6;
      if (bits >= 8) {
        bits -= 8;
        out.write((value >> bits) & 255);
      }
    }
    if (bits == 6) throw new IllegalArgumentException("Base64 ناقص");
    return new String(out.toByteArray(), StandardCharsets.UTF_8);
  }

  public static Map<String, String> query(URI u) {
    Map<String, String> q = new LinkedHashMap<>();
    if (u.getRawQuery() != null)
      for (String pair : u.getRawQuery().split("&")) {
        String[] kv = pair.split("=", 2);
        q.put(decode(kv[0]), kv.length == 2 ? decode(kv[1]) : "");
      }
    return q;
  }

  public static Profile parse(String input) throws Exception {
    String raw = ImportText.clean(input);
    if (raw.startsWith("{")) {
      JSONObject o = new JSONObject(raw);
      JSONArray outs = o.optJSONArray("outbounds");
      if (o.has("endpoints") || (outs!=null && outs.length()>0 && outs.getJSONObject(0).has("type"))) {
        JSONObject first=outs!=null&&outs.length()>0?outs.getJSONObject(0):o.getJSONArray("endpoints").getJSONObject(0);
        return new Profile(raw,o.optString("remarks",o.optString("name","Sing-box")),"singbox-json",first.optString("server","JSON"),first.optInt("server_port"));
      }
      if (outs == null || outs.length() == 0)
        throw new IllegalArgumentException("کانفیگ JSON خروجی ندارد");
      JSONObject first = outs.getJSONObject(0);
      String host = "JSON";
      int port = 0;
      JSONObject settings = first.optJSONObject("settings");
      if (settings != null) {
        JSONArray servers = settings.optJSONArray("vnext");
        if (servers == null) servers = settings.optJSONArray("servers");
        if (servers != null && servers.length() > 0) {
          host = servers.getJSONObject(0).optString("address", "JSON");
          port = servers.getJSONObject(0).optInt("port");
        }
      }
      return new Profile(raw, o.optString("remarks", "کانفیگ JSON"), "json", host, port);
    }
    int sep = raw.indexOf("://");
    if (sep < 0) throw new IllegalArgumentException("لینک کانفیگ معتبر نیست");
    String proto = raw.substring(0, sep).toLowerCase(Locale.ROOT);
    if (proto.equals("hy2")) proto = "hysteria2";
    if (proto.equals("dnstt")) return DnsttConfig.parse(raw);
    if (!Arrays.asList("vless", "vmess", "trojan", "ss", "hysteria2", "tuic").contains(proto))
      throw new IllegalArgumentException("پروتکل پشتیبانی نمی‌شود");
    if (proto.equals("vmess")) {
      JSONObject v = new JSONObject(unbase64(raw.substring(sep + 3).split("#", 2)[0]));
      String host = v.getString("add");
      int port = Integer.parseInt(v.get("port").toString());
      checkPort(port);
      UUID.fromString(v.getString("id"));
      if (host.trim().isEmpty()) throw new IllegalArgumentException("آدرس سرور خالی است");
      String name=v.optString("ps",host).trim();
      return new Profile(raw, name.isEmpty()?host:name, proto, host, port);
    }
    String normalized = normalize(raw);
    int labelStart = normalized.indexOf('#');
    if (labelStart >= 0) normalized = normalized.substring(0,labelStart+1) + normalized.substring(labelStart+1).replace(" ", "%20");
    URI u = new URI(normalized);
    String host = u.getHost();
    int port = u.getPort();
    if (host == null || host.trim().isEmpty() || u.getRawUserInfo() == null)
      throw new IllegalArgumentException("آدرس یا اطلاعات سرور ناقص است");
    if (host.startsWith("[")) host = host.substring(1, host.length() - 1);
    checkPort(port);
    String auth = decode(u.getRawUserInfo());
    if (proto.equals("vless")) UUID.fromString(auth);
    if (proto.equals("tuic")) {
      String[] credentials = auth.split(":", 2);
      if (credentials.length != 2 || credentials[1].isEmpty())
        throw new IllegalArgumentException("اطلاعات TUIC ناقص است");
      UUID.fromString(credentials[0]);
    }
    if (proto.equals("ss")) {
      if (!auth.contains(":")) auth = unbase64(auth);
      if (!auth.contains(":")) throw new IllegalArgumentException("رمز Shadowsocks ناقص است");
    }
    if (auth.isEmpty()) throw new IllegalArgumentException("اطلاعات احراز هویت خالی است");
    String name = u.getRawFragment() == null ? host : decode(u.getRawFragment());
    return new Profile(raw, name.trim().isEmpty() ? host : name, proto, host, port);
  }

  static void checkPort(int port) {
    if (port < 1 || port > 65535) throw new IllegalArgumentException("پورت معتبر نیست");
  }

  static String normalize(String raw) {
    int fragmentAt = raw.indexOf('#');
    if(fragmentAt>=0)raw=raw.substring(0,fragmentAt+1)+raw.substring(fragmentAt+1).replace(" ","%20");
    if (!raw.toLowerCase(Locale.ROOT).startsWith("ss://")) return raw;
    String body = raw.substring(5);
    int hash = body.indexOf('#');
    String fragment = hash >= 0 ? body.substring(hash) : "";
    body = hash >= 0 ? body.substring(0, hash) : body;
    if (!body.contains("@")) body = unbase64(body);
    return "ss://" + body + fragment;
  }

  public static List<Profile> parseList(String text) throws Exception {
    return parseList(text,0);
  }

  private static List<Profile> parseList(String text,int depth) throws Exception {
    if(depth>4)throw new IllegalArgumentException("اشتراک بیش از حد تودرتو است");
    String body = ImportText.clean(text);
    if(body.startsWith("<")){
      java.util.regex.Matcher links=java.util.regex.Pattern.compile("(?i)(?:vless|vmess|trojan|ss|hy2|hysteria2|tuic|dnstt|wireguard|wg|ssh|anytls|hysteria|socks5?|socks4|https?)://[^\\s\"'<>`]+").matcher(body);
      StringBuilder extracted=new StringBuilder();
      while(links.find()){
        String link=links.group().replace("&amp;","&");
        // Web pages also contain ordinary navigation links. Only proxy HTTP links carry credentials.
        if(link.matches("(?is)^https?://.*")&&!link.substring(link.indexOf("://")+3).contains("@"))continue;
        extracted.append(link).append('\n');
      }
      body=extracted.toString();
    }
    List<Profile> out = new ArrayList<>();
    Set<String> ids = new HashSet<>();
    if (WireGuardConfig.document(body) || body.matches("(?is).*\\bremote\\s+\\S+.*") && (body.contains("client") || body.contains("dev tun")))
      return new ArrayList<>(Arrays.asList(ExternalProfiles.parseOrV2Ray(body)));
    if (body.startsWith("[")) {
      JSONArray a = new JSONArray(body);
      for (int i = 0; i < a.length(); i++) {
        Object item=a.get(i);
        try{
          Profile p=item instanceof String?ExternalProfiles.parseOrV2Ray((String)item):parse(a.getJSONObject(i).toString());
          if(ids.add(p.id))out.add(p);
        }catch(Exception invalidEntry){ /* Preserve valid neighbors in mixed provider arrays. */ }
      }
      if(out.isEmpty())throw new IllegalArgumentException("هیچ کانفیگ قابل استفاده‌ای پیدا نشد");
      return out;
    }
    if (body.startsWith("{")) return new ArrayList<>(Arrays.asList(parse(body)));
    if (!body.contains("://")) {
      String decoded=unbase64(body);
      if(decoded.equals(body))throw new IllegalArgumentException("هیچ کانفیگ قابل استفاده‌ای پیدا نشد");
      return parseList(decoded,depth+1);
    }
    for (String line : body.split("[\\r\\n]+|\\s+(?=(?i:vless|vmess|trojan|ss|hy2|hysteria2|tuic|dnstt|wireguard|wg|ssh|anytls|hysteria|socks|socks5|socks4|http|https)://)")) {
      if (line.trim().isEmpty() || line.trim().startsWith("#")) continue;
      try {
        Profile p = ExternalProfiles.parseOrV2Ray(line);
        if (ids.add(p.id)) out.add(p);
      } catch (Exception ignored) {
        /* Invalid entries must not discard valid neighbors. */
      }
    }
    if (out.isEmpty()) throw new IllegalArgumentException("هیچ کانفیگ قابل استفاده‌ای پیدا نشد");
    return out;
  }

  public static JSONObject outbound(Profile p) throws Exception {
    if (p.protocol.equals("dnstt")) return DnsttConfig.outbound(p);
    if (p.protocol.equals("tuic"))
      throw new IllegalArgumentException("TUIC requires the sing-box engine");
    if (p.protocol.equals("json"))
      return new JSONObject(
              new JSONObject(p.raw).getJSONArray("outbounds").getJSONObject(0).toString())
          .put("tag", "proxy");
    JSONObject o = new JSONObject().put("tag", "proxy");
    JSONObject stream = new JSONObject();
    Map<String, String> q;
    String auth;
    if (p.protocol.equals("vmess")) {
      JSONObject v = new JSONObject(unbase64(p.raw.substring(8).split("#", 2)[0]));
      q = new HashMap<>();
      for (String key : Arrays.asList("host", "path", "sni", "fp", "alpn"))
        q.put(key, v.optString(key));
      q.put("type", v.optString("net", "tcp"));
      q.put("security", v.optString("tls"));
      JSONObject user =
          new JSONObject()
              .put("id", v.getString("id"))
              .put("alterId", v.optInt("aid", 0))
              .put("security", v.optString("scy", "auto"));
      o.put("protocol", "vmess")
          .put(
              "settings",
              new JSONObject()
                  .put(
                      "vnext",
                      new JSONArray()
                          .put(
                              new JSONObject()
                                  .put("address", p.host)
                                  .put("port", p.port)
                                  .put("users", new JSONArray().put(user)))));
    } else {
      URI u = new URI(normalize(p.raw));
      q = query(u);
      auth = decode(u.getRawUserInfo());
      JSONObject server = new JSONObject().put("address", p.host).put("port", p.port);
      switch (p.protocol) {
        case "vless":
          JSONObject user =
              new JSONObject()
                  .put("id", auth)
                  .put("encryption", q.getOrDefault("encryption", "none"));
          if (!q.getOrDefault("flow", "").isEmpty()) user.put("flow", q.get("flow"));
          o.put("protocol", "vless")
              .put(
                  "settings",
                  new JSONObject()
                      .put(
                          "vnext",
                          new JSONArray().put(server.put("users", new JSONArray().put(user)))));
          break;
        case "trojan":
          o.put("protocol", "trojan")
              .put(
                  "settings",
                  new JSONObject()
                      .put("servers", new JSONArray().put(server.put("password", auth))));
          break;
        case "ss":
          if (!auth.contains(":")) auth = unbase64(auth);
          String[] parts = auth.split(":", 2);
          if (q.containsKey("plugin"))
            throw new IllegalArgumentException("پلاگین Shadowsocks پشتیبانی نمی‌شود");
          o.put("protocol", "shadowsocks")
              .put(
                  "settings",
                  new JSONObject()
                      .put(
                          "servers",
                          new JSONArray()
                              .put(server.put("method", parts[0]).put("password", parts[1]))));
          break;
        case "hysteria2":
          o.put("protocol", "hysteria").put("settings", server.put("version", 2));
          JSONObject hy = new JSONObject().put("version", 2).put("auth", auth);
          if (!q.getOrDefault("obfs", "").isEmpty()) {
            if (!q.get("obfs").equals("salamander"))
              throw new IllegalArgumentException("نوع obfs پشتیبانی نمی‌شود");
            stream.put(
                "finalmask",
                new JSONObject()
                    .put(
                        "udp",
                        new JSONArray()
                            .put(
                                new JSONObject()
                                    .put("type", "salamander")
                                    .put(
                                        "settings",
                                        new JSONObject()
                                            .put(
                                                "password",
                                                q.getOrDefault("obfs-password", ""))))));
          }
          stream.put("network", "hysteria").put("hysteriaSettings", hy);
          q.put("security", "tls");
          q.putIfAbsent("alpn", "h3");
          break;
      }
    }
    String network = q.getOrDefault("type", "tcp");
    if (network.trim().isEmpty()) network = "tcp";
    if (!p.protocol.equals("hysteria2")) stream.put("network", network);
    String security = q.getOrDefault("security", p.protocol.equals("trojan") ? "tls" : "none");
    if (security.equals("reality")) {
      String key = q.getOrDefault("pbk", "");
      if (key.trim().isEmpty()) throw new IllegalArgumentException("کلید Reality خالی است");
      // Providers sometimes share standard padded Base64; Xray expects raw URL-safe Base64.
      String normalizedKey=key.trim().replace('+','-').replace('/','_').replaceFirst("=+$", "");
      try{byte[] decoded=Base64Url.decode(normalizedKey);if(decoded.length==32)key=Base64Url.encode(decoded);}catch(IllegalArgumentException invalidKey){/* The engine reports unsupported key formats. */}
      String fingerprint=q.getOrDefault("fp", "chrome");if(fingerprint.trim().isEmpty())fingerprint="chrome";
      stream
          .put("security", "reality")
          .put(
              "realitySettings",
              new JSONObject()
                  .put("serverName", q.getOrDefault("sni", q.getOrDefault("peer", p.host)))
                  .put("fingerprint", fingerprint)
                  .put("password", key)
                  .put("shortId", q.getOrDefault("sid", ""))
                  .put("spiderX", q.getOrDefault("spx", "")));
    } else if (security.equals("tls")) {
      JSONObject tls =
          new JSONObject()
              .put("serverName", q.getOrDefault("sni", q.getOrDefault("peer", p.host)))
              .put("allowInsecure", false);
      if (!q.getOrDefault("fp", "").trim().isEmpty() && !q.get("fp").equals("unsafe"))
        tls.put("fingerprint", q.get("fp"));
      String pins = q.getOrDefault("pcs", q.getOrDefault("pinnedPeerCertSha256", "")),
          names = q.getOrDefault("vcn", q.getOrDefault("verifyPeerCertByName", ""));
      if (!pins.isEmpty())
        tls.put("pinnedPeerCertSha256", new JSONArray(Arrays.asList(pins.split(","))));
      if (!names.isEmpty())
        tls.put("verifyPeerCertByName", new JSONArray(Arrays.asList(names.split(","))));
      if ((q.getOrDefault("allowInsecure", q.getOrDefault("insecure", "false")).equals("true")
              || q.getOrDefault("allowInsecure", q.getOrDefault("insecure", "0")).equals("1"))
          && pins.isEmpty()
          && names.isEmpty()) throw new IllegalArgumentException("TLS_INSECURE_REQUIRES_PIN");
      if (!q.getOrDefault("alpn", "").trim().isEmpty())
        tls.put("alpn", new JSONArray(Arrays.asList(q.get("alpn").split(","))));
      stream.put("security", "tls").put("tlsSettings", tls);
    } else if (!security.equals("none") && !security.trim().isEmpty())
      throw new IllegalArgumentException("نوع امنیت پشتیبانی نمی‌شود");
    switch (network) {
      case "ws":
        stream.put(
            "wsSettings",
            new JSONObject()
                .put("path", q.getOrDefault("path", "/"))
                .put("headers", new JSONObject().put("Host", q.getOrDefault("host", p.host))));
        break;
      case "grpc":
        stream.put(
            "grpcSettings",
            new JSONObject()
                .put("serviceName", q.getOrDefault("serviceName", q.getOrDefault("path", "")))
                .put("multiMode", "multi".equals(q.get("mode"))));
        break;
      case "xhttp":
      case "splithttp":
        stream
            .put("network", "xhttp")
            .put(
                "xhttpSettings",
                new JSONObject()
                    .put("host", q.getOrDefault("host", ""))
                    .put("path", q.getOrDefault("path", "/"))
                    .put("mode", q.getOrDefault("mode", "auto")));
        if (q.containsKey("extra") && !q.get("extra").isEmpty())
          stream.getJSONObject("xhttpSettings").put("extra", new JSONObject(q.get("extra")));
        break;
      case "httpupgrade":
        stream.put(
            "httpupgradeSettings",
            new JSONObject()
                .put("host", q.getOrDefault("host", p.host))
                .put("path", q.getOrDefault("path", "/")));
        break;
      case "tcp":
      case "raw":
        break;
      default:
        if (!p.protocol.equals("hysteria2"))
          throw new IllegalArgumentException("ترنسپورت پشتیبانی نمی‌شود: " + network);
    }
    return o.put("streamSettings", stream);
  }
}
