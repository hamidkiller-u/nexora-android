package ir.nexora.android.core;

import java.net.IDN;
import java.net.URI;
import java.util.LinkedHashSet;

/** Accept pasted URLs, domains, wildcard domains and international domain names. */
public final class DomainInput {
  public static String normalize(String input) {
    LinkedHashSet<String> domains = new LinkedHashSet<>();
    for (String item : input.trim().split("[\\s,،;]+")) {
      if (item.isEmpty()) continue;
      try {
        String value = item.replaceFirst("^\\*\\.", "");
        URI uri = new URI(value.contains("://") ? value : "https://" + value);
        if (!("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
            || uri.getRawUserInfo() != null) throw new IllegalArgumentException();
        String host = uri.getHost();
        if (host == null) host = uri.getRawAuthority();
        if (host == null || host.contains("@") || host.contains(":")) throw new IllegalArgumentException();
        host = IDN.toASCII(host, IDN.USE_STD3_ASCII_RULES).toLowerCase(java.util.Locale.ROOT);
        if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
        if (host.length() > 253 || !host.contains(".")) throw new IllegalArgumentException();
        for (String label : host.split("\\.", -1))
          if (label.isEmpty() || label.length() > 63 || label.startsWith("-") || label.endsWith("-"))
            throw new IllegalArgumentException();
        domains.add(host);
      } catch (Exception e) { throw new IllegalArgumentException("INVALID_DOMAIN", e); }
    }
    return String.join("\n", domains);
  }
}
