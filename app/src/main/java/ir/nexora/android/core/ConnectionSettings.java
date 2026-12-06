package ir.nexora.android.core;

import java.net.*;

public final class ConnectionSettings {
  private ConnectionSettings() {}
  /** Validate locally; never resolve arbitrary text while editing settings. */
  public static String dns(String value) {
    String text=value.trim();
    try {
      if(text.contains(":")) {
        if(!text.matches("[0-9a-fA-F:]+") || !(InetAddress.getByName(text) instanceof Inet6Address))throw new IllegalArgumentException();
      } else {
        String[] parts=text.split("\\.",-1);if(parts.length!=4)throw new IllegalArgumentException();
        for(String part:parts)if(!part.matches("[0-9]{1,3}") || Integer.parseInt(part)>255)throw new IllegalArgumentException();
      }
      return InetAddress.getByName(text).getHostAddress();
    } catch(Exception error) { throw new IllegalArgumentException("INVALID_DNS",error); }
  }
}
