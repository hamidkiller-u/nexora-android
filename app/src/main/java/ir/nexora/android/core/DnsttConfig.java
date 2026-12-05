package ir.nexora.android.core;

import java.net.URI;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/** DNSTT forwards a local TCP listener to the server's SOCKS5 service. */
public final class DnsttConfig {
  public static final int PORT = 10953;
  private DnsttConfig() {}

  public static Profile parse(String raw) throws Exception {
    URI uri = new URI(raw);
    String domain = uri.getHost(), key = uri.getRawUserInfo();
    if (domain == null || domain.length() > 100 || uri.getPort() != -1
        || !domain.contains(".") || !domain.matches("(?i)[a-z0-9](?:[a-z0-9.-]*[a-z0-9])?"))
      throw new IllegalArgumentException("DNSTT_DOMAIN_INVALID");
    for (String label : domain.split("\\.", -1))
      if (label.isEmpty() || label.length() > 63 || label.startsWith("-") || label.endsWith("-"))
        throw new IllegalArgumentException("DNSTT_DOMAIN_INVALID");
    if (key == null || !key.matches("[0-9a-fA-F]{64}"))
      throw new IllegalArgumentException("DNSTT_KEY_INVALID");
    Map<String, String> query = LinkParser.query(uri);
    if (!query.getOrDefault("mode", "udp").equals("udp"))
      throw new IllegalArgumentException("DNSTT_UDP_RESOLVER_REQUIRED");
    resolver(query.getOrDefault("resolver", "1.1.1.1:53"));
    String name = uri.getRawFragment() == null ? domain : LinkParser.decode(uri.getRawFragment());
    return new Profile(raw, name.isEmpty() ? domain : name, "dnstt", domain, 53);
  }

  public static String resolver(String value) throws Exception {
    // Numeric IPv4 only: the standalone client needs no platform bootstrap DNS.
    URI endpoint = new URI("udp://" + value);
    String host = endpoint.getHost();
    if (host == null || !host.matches("[0-9]+\\.[0-9]+\\.[0-9]+\\.[0-9]+")
        || endpoint.getRawUserInfo() != null || endpoint.getRawQuery() != null
        || endpoint.getRawFragment() != null || !endpoint.getRawPath().isEmpty())
      throw new IllegalArgumentException("DNSTT_RESOLVER_INVALID");
    for (String octet : host.split("\\."))
      if (Integer.parseInt(octet) > 255) throw new IllegalArgumentException("DNSTT_RESOLVER_INVALID");
    int port = endpoint.getPort() == -1 ? 53 : endpoint.getPort();
    LinkParser.checkPort(port);
    return host + ":" + port;
  }

  public static JSONObject outbound(Profile profile) throws Exception {
    parse(profile.raw);
    return new JSONObject().put("tag", "proxy").put("protocol", "socks")
        .put("settings", new JSONObject().put("servers", new JSONArray().put(
            new JSONObject().put("address", "127.0.0.1").put("port", PORT))));
  }
}
