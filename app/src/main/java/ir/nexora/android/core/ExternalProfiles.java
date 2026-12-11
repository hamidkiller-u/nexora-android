package ir.nexora.android.core;

import java.net.URI;
import java.util.regex.*;

/** Additional formats are dispatched to Nexora’s matching built-in engine. */
public final class ExternalProfiles {
  public static Profile parseOrV2Ray(String raw) throws Exception {
    String text = ImportText.clean(raw);
    int separator=text.indexOf("://");
    if(separator>0 && AdditionalProtocols.supports(text.substring(0,separator).toLowerCase(java.util.Locale.ROOT)))return AdditionalProtocols.parse(text);
    if(text.matches("(?is)^(wireguard|wg)://.*")) {
      URI uri=new URI(LinkParser.normalize(text));
      WireGuardConfig.fromLink(text);
      String name=uri.getRawFragment()==null?"":ImportText.clean(LinkParser.decode(uri.getRawFragment()));
      return new Profile(text,name.isEmpty()?uri.getHost():name,"wireguard",uri.getHost(),uri.getPort());
    }
    if (text.regionMatches(true,0,"ssh://",0,6)) {
      URI u = new URI(LinkParser.normalize(text));
      if (u.getHost() == null || u.getRawUserInfo() == null)
        throw new IllegalArgumentException("SSH endpoint is incomplete");
      int port=u.getPort()<0?22:u.getPort();LinkParser.checkPort(port);
      String name=u.getRawFragment()==null?"":ImportText.clean(LinkParser.decode(u.getRawFragment()));
      return new Profile(
          text,
          name.isEmpty()?u.getHost():name,
          "ssh",
          u.getHost(),
          port);
    }
    if (WireGuardConfig.document(text)) {
      if (!Pattern.compile("(?im)^\\s*PrivateKey\\s*=").matcher(text).find() || !Pattern.compile("(?im)^\\s*PublicKey\\s*=").matcher(text).find())
        throw new IllegalArgumentException("WireGuard keys are required");
      Matcher m = Pattern.compile("(?im)^\\s*Endpoint\\s*=\\s*(.+):([0-9]+)\\s*$").matcher(text);
      if (!m.find()) throw new IllegalArgumentException("WireGuard endpoint is required");
      int port = Integer.parseInt(m.group(2));
      LinkParser.checkPort(port);
      String endpoint=m.group(1).trim();
      if(endpoint.startsWith("[")&&endpoint.endsWith("]"))endpoint=endpoint.substring(1,endpoint.length()-1);
      return new Profile(text, "WireGuard · " + endpoint, "wireguard", endpoint, port);
    }
    Matcher m = Pattern.compile("(?im)^\\s*remote\\s+(\\S+)(?:\\s+(\\d+))?.*$").matcher(text);
    if (m.find() && (text.contains("client") || text.contains("dev tun"))) {
      int port = m.group(2)==null?1194:Integer.parseInt(m.group(2));
      LinkParser.checkPort(port);
      return new Profile(text, "OpenVPN · " + m.group(1), "openvpn", m.group(1), port);
    }
    return LinkParser.parse(text);
  }
}
