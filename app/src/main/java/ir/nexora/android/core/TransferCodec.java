package ir.nexora.android.core;

import java.io.*;
import java.net.URI;
import java.nio.*;
import java.nio.charset.*;
import java.util.*;
import java.util.zip.*;
import org.json.*;

/** Nexora Transfer v1. Pure codec: no sockets, refresh, service starts or preferences writes. */
public final class TransferCodec {
  public static final int MAX_JSON = 16777216, MAX_LINK = 262144, MAX_QR = 1800;
  public static final String[] FEATURES = {
    "blockAds", "blockMalware", "blockAdultContent", "fragmentTls", "routeIranDirect"
  };
  public static String groupId(Source source) {
    return "transfer-"+Profile.hash(source.name+"\u0000"+ImportBatch.id(source.profiles));
  }

  /** Match Windows: retain names/settings for JSON groups, use raw links only for share links. */
  public static String shareText(Envelope envelope) throws Exception {
    if(envelope.sources.size()==1 && envelope.features.length()==0) {
      Source source=envelope.sources.get(0);
      String raw=source.value.trim();
      if(source.kind.equals("subscription") || (source.profiles.size()==1 && raw.matches("(?s)^[a-zA-Z][a-zA-Z0-9+.-]*://[^\\r\\n]+$")))return source.value;
    }
    return link(envelope);
  }

  public static final class Source {
    public final String kind, name, value;
    public final List<Profile> profiles;

    public Source(String kind, String name, String value) throws Exception {
      this.kind = kind;
      this.name = name == null ? "" : name;
      this.value = value;
      if (value == null || value.trim().isEmpty()) throw new IOException("EMPTY_SOURCE");
      if (kind.equals("subscription")) {
        subscription(value);
        profiles = Collections.emptyList();
      } else if (kind.equals("configs")) {
        profiles = strictProfiles(value);
      } else throw new IOException("UNKNOWN_SOURCE");
    }

    public JSONObject json() throws Exception {
      return new JSONObject().put("kind", kind).put("name", name).put("value", value);
    }
  }

  public static final class Envelope {
    public final List<Source> sources = new ArrayList<>();
    public JSONObject features = new JSONObject();

    public JSONObject json() throws Exception {
      JSONArray a = new JSONArray();
      for (Source s : sources) a.put(s.json());
      return new JSONObject()
          .put("kind", "nexora-sync")
          .put("version", 1)
          .put("device", "Nexora Android")
          .put("sources", a)
          .put("features", features);
    }
  }

  public static List<Profile> strictProfiles(String value) throws Exception {
    return strictProfiles(value,0);
  }
  private static List<Profile> strictProfiles(String value,int depth) throws Exception {
    if(depth>4)throw new IOException("CONFIG_NESTING_TOO_DEEP");
    String t = ImportText.clean(value);
    if (t.isEmpty()) throw new IOException("EMPTY_CONFIGS");
    List<Profile> profiles = new ArrayList<>();
    if (t.startsWith("{") || WireGuardConfig.document(t) || t.matches("(?s).*\\bremote\\s+.*")) {
      profiles.add(ExternalProfiles.parseOrV2Ray(t));
      return profiles;
    }
    if (t.startsWith("[")) {
      JSONArray array=new JSONArray(t);
      for(int i=0;i<array.length();i++) {
        Object item=array.get(i);
        profiles.add(ExternalProfiles.parseOrV2Ray(item instanceof String?(String)item:array.getJSONObject(i).toString()));
      }
      if(profiles.isEmpty())throw new IOException("EMPTY_CONFIGS");
      return profiles;
    }
    if (!t.contains("://")) return strictProfiles(LinkParser.unbase64(t),depth+1);
    for (String line : t.split("[\\r\\n]+|\\s+(?=(?i:vless|vmess|trojan|ss|ssh|hy2|hysteria2|tuic|dnstt|wireguard|wg|anytls|hysteria|socks|socks5|socks4|http|https)://)")) {
      if (line.trim().isEmpty() || line.trim().startsWith("#")) continue;
      profiles.add(ExternalProfiles.parseOrV2Ray(line));
    }
    if (profiles.isEmpty()) throw new IOException("EMPTY_CONFIGS");
    return profiles;
  }

  public static void subscription(String value) throws Exception {
    URI u = new URI(value);
    if (!Arrays.asList("http", "https").contains(u.getScheme())
        || u.getHost() == null
        || u.getUserInfo() != null) throw new IOException("INVALID_SUBSCRIPTION");
  }

  public static Envelope decode(String input) throws Exception {
    if (input == null) throw new IOException("EMPTY");
    String text = ImportText.clean(input);
    if (text.length() > MAX_JSON) throw new IOException("FILE_TOO_LARGE");
    if (text.startsWith("nexora:")) {
      if (text.length() > MAX_LINK) throw new IOException("LINK_TOO_LARGE");
      URI u = new URI(text);
      if (!"nexora".equals(u.getScheme())
          || !"import".equals(u.getHost())
          || (u.getPath() != null && !u.getPath().isEmpty())
          || u.getFragment() != null) throw new IOException("INVALID_TRANSFER_LINK");
      Map<String, String> query = LinkParser.query(u);
      if (!"1".equals(query.get("v"))) throw new IOException("UNSUPPORTED_VERSION");
      String data = query.get("data");
      if (data == null || !data.matches("[A-Za-z0-9_-]+")) throw new IOException("INVALID_BASE64");
      byte[] packed = Base64Url.decode(data);
      try (InputStream gzip = new GZIPInputStream(new ByteArrayInputStream(packed))) {
        text = utf8(read(gzip, MAX_JSON));
      }
    }
    if (text.getBytes(StandardCharsets.UTF_8).length > MAX_JSON)
      throw new IOException("FILE_TOO_LARGE");
    if (text.startsWith("{")) {
      JSONObject o = new JSONObject(text);
      if (!o.has("kind") && (o.has("outbounds") || o.has("endpoints"))) {
        Envelope raw = new Envelope();
        raw.sources.add(new Source("configs", "", input));
        return raw;
      }
      if (!"nexora-sync".equals(o.optString("kind")))
        throw new IOException("INVALID_TRANSFER_KIND");
      Object version = o.get("version");
      if (!(version instanceof Number) || ((Number) version).doubleValue() != 1)
        throw new IOException("UNSUPPORTED_VERSION");
      Envelope envelope = new Envelope();
      JSONArray sources = o.getJSONArray("sources");
      if (sources.length() == 0) throw new IOException("EMPTY_SOURCES");
      for (int i = 0; i < sources.length(); i++) {
        JSONObject s = sources.getJSONObject(i);
        if (!(s.get("kind") instanceof String) || !(s.get("value") instanceof String))
          throw new IOException("INVALID_SOURCE");
        Object name = s.opt("name");
        if (name != null && name != JSONObject.NULL && !(name instanceof String))
          throw new IOException("INVALID_NAME");
        envelope.sources.add(
            new Source(s.getString("kind"), s.optString("name", ""), s.getString("value")));
      }
      Object features = o.opt("features");
      if (features != null && features != JSONObject.NULL) {
        if (!(features instanceof JSONObject)) throw new IOException("INVALID_FEATURES");
        JSONObject f = (JSONObject) features;
        for (Iterator<String> keys = f.keys(); keys.hasNext(); ) {
          String key = keys.next();
          if (!Arrays.asList(FEATURES).contains(key)) throw new IOException("UNKNOWN_FEATURE");
          Object v = f.get(key);
          if (v != JSONObject.NULL && !(v instanceof Boolean))
            throw new IOException("INVALID_FEATURE");
        }
        envelope.features = new JSONObject(f.toString());
      }
      return envelope;
    }
    Envelope envelope = new Envelope();
    boolean url = !text.matches("(?s).*[\\r\\n].*") && (text.startsWith("https://") || text.startsWith("http://")) && !AdditionalProtocols.authenticatedHttpProxy(text);
    envelope.sources.add(new Source(url ? "subscription" : "configs", "", text));
    return envelope;
  }

  public static byte[] read(InputStream in, int limit) throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    byte[] b = new byte[8192];
    int n;
    while ((n = in.read(b)) != -1) {
      if (out.size() + n > limit) throw new IOException("FILE_TOO_LARGE");
      out.write(b, 0, n);
    }
    return out.toByteArray();
  }

  public static String utf8(byte[] bytes) throws CharacterCodingException {
    return StandardCharsets.UTF_8
        .newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .decode(ByteBuffer.wrap(bytes))
        .toString();
  }

  public static String file(Envelope e) throws Exception {
    String json = e.json().toString();
    if (json.getBytes(StandardCharsets.UTF_8).length > MAX_JSON)
      throw new IOException("FILE_TOO_LARGE");
    return json;
  }

  public static String link(Envelope e) throws Exception {
    byte[] data = file(e).getBytes(StandardCharsets.UTF_8);
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    try (GZIPOutputStream gzip = new GZIPOutputStream(out)) {
      gzip.write(data);
    }
    String result = "nexora://import?v=1&data=" + Base64Url.encode(out.toByteArray());
    if (result.length() > MAX_LINK) throw new IOException("LINK_TOO_LARGE");
    return result;
  }
}
