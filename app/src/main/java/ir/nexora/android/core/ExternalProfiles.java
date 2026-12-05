package ir.nexora.android.core;

import java.net.URI;
import java.util.regex.*;

/** External VPN formats are stored without pretending that the Xray engine can execute them. */
public final class ExternalProfiles {
  public static Profile parseOrV2Ray(String raw) throws Exception {
    String text = raw.trim();
    if (text.startsWith("ssh://")) {
      URI u = new URI(text);
      if (u.getHost() == null || u.getRawUserInfo() == null)
        throw new IllegalArgumentException("SSH endpoint is incomplete");
      return new Profile(
          text,
          u.getFragment() == null ? u.getHost() : u.getFragment(),
          "ssh",
          u.getHost(),
          u.getPort() < 0 ? 22 : u.getPort());
    }
    if (text.contains("[Interface]") && text.contains("[Peer]")) {
      if (!text.contains("PrivateKey") || !text.contains("PublicKey"))
        throw new IllegalArgumentException("WireGuard keys are required");
      Matcher m = Pattern.compile("(?im)^\\s*Endpoint\\s*=\\s*(.+):([0-9]+)\\s*$").matcher(text);
      if (!m.find()) throw new IllegalArgumentException("WireGuard endpoint is required");
      int port = Integer.parseInt(m.group(2));
      LinkParser.checkPort(port);
      return new Profile(text, "WireGuard · " + m.group(1), "wireguard", m.group(1), port);
    }
    Matcher m = Pattern.compile("(?im)^\\s*remote\\s+(\\S+)\\s+(\\d+).*$").matcher(text);
    if (m.find() && (text.contains("client") || text.contains("dev tun"))) {
      int port = Integer.parseInt(m.group(2));
      LinkParser.checkPort(port);
      return new Profile(text, "OpenVPN · " + m.group(1), "openvpn", m.group(1), port);
    }
    return LinkParser.parse(text);
  }
}
