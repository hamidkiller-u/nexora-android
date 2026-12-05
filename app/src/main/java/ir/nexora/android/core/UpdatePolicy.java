package ir.nexora.android.core;

import java.io.*;
import java.net.*;
import org.json.JSONObject;

/**
 * Version policy is HTTPS-only, bounded and fails open when unreachable. No silent APK installs.
 */
public final class UpdatePolicy {
  public int latest, minimum;
  public String url, notesFa, notesEn;

  public static UpdatePolicy parse(String value) throws Exception {
    JSONObject o = new JSONObject(value);
    UpdatePolicy p = new UpdatePolicy();
    p.latest = o.getInt("latestVersionCode");
    p.minimum = o.optInt("minimumVersionCode", 0);
    if (p.minimum > p.latest || p.minimum < 0 || p.latest < 1)
      throw new IOException("INVALID_VERSION");
    URI uri = new URI(o.getString("downloadUrl"));
    if (!"https".equals(uri.getScheme())
        || uri.getUserInfo() != null
        || !("nexora.hamidgogoli.ir".equals(uri.getHost()) || "github.com".equals(uri.getHost())))
      throw new IOException("INVALID_ORIGIN");
    p.url = uri.toString();
    p.notesFa = o.optString("notesFa", "نسخه جدید Nexora آماده است.");
    p.notesEn = o.optString("notesEn", "A new Nexora release is available.");
    return p;
  }

  public static UpdatePolicy fetch() throws Exception {
    HttpURLConnection c =
        (HttpURLConnection)
            new URL("https://nexora.hamidgogoli.ir/android-update.json").openConnection();
    c.setConnectTimeout(6000);
    c.setReadTimeout(6000);
    c.setInstanceFollowRedirects(false);
    try {
      if (c.getResponseCode() != 200) throw new IOException("HTTP");
      try (InputStream in = c.getInputStream();
          ByteArrayOutputStream out = new ByteArrayOutputStream()) {
        byte[] b = new byte[2048];
        int n;
        while ((n = in.read(b)) != -1) {
          if (out.size() + n > 32768) throw new IOException("TOO_LARGE");
          out.write(b, 0, n);
        }
        return parse(out.toString("UTF-8"));
      }
    } finally {
      c.disconnect();
    }
  }
}
