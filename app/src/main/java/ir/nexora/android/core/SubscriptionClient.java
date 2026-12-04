package ir.nexora.android.core;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.JSONObject;

public final class SubscriptionClient {
  public static final int MAX_BYTES = 4 * 1024 * 1024;

  public static final class Result {
    public List<Profile> profiles;
    public JSONObject group;
  }

  public static Result fetch(String address, String name, String id) throws Exception {
    URL url = new URL(address);
    HttpURLConnection c = null;
    try {
      for (int redirects = 0; ; redirects++) {
        if (!url.getProtocol().equals("https"))
          throw new IOException("لینک اشتراک باید HTTPS باشد");
        c = (HttpURLConnection) url.openConnection();
        c.setInstanceFollowRedirects(false);
        c.setConnectTimeout(12000);
        c.setReadTimeout(15000);
        c.setRequestProperty("User-Agent", "Nexora/2.0 (Android)");
        c.setRequestProperty("Accept", "text/plain, application/json");
        int status = c.getResponseCode();
        if (status >= 300 && status < 400) {
          if (redirects >= 4) throw new IOException("تعداد تغییر مسیر زیاد است");
          String location = c.getHeaderField("Location");
          if (location == null) throw new IOException("تغییر مسیر نامعتبر");
          url = new URL(url, location);
          c.disconnect();
          continue;
        }
        if (status != 200) throw new IOException("خطای دریافت اشتراک: HTTP " + status);
        break;
      }
      ByteArrayOutputStream output = new ByteArrayOutputStream();
      byte[] buffer = new byte[8192];
      try (InputStream in = c.getInputStream()) {
        int n;
        while ((n = in.read(buffer)) != -1) {
          if (output.size() + n > MAX_BYTES) throw new IOException("حجم اشتراک بیش از حد مجاز است");
          output.write(buffer, 0, n);
        }
      }
      Result r = new Result();
      r.profiles = LinkParser.parseList(new String(output.toByteArray(), StandardCharsets.UTF_8));
      r.group =
          new JSONObject()
              .put("id", id == null ? UUID.randomUUID().toString() : id)
              .put("url", address)
              .put("name", name.trim().isEmpty() ? "اشتراک من" : name)
              .put("updated", System.currentTimeMillis());
      String info = c.getHeaderField("subscription-userinfo");
      if (info != null)
        for (String part : info.split(";")) {
          String[] kv = part.trim().split("=", 2);
          if (kv.length == 2
              && Arrays.asList("upload", "download", "total", "expire").contains(kv[0]))
            try {
              r.group.put(kv[0], Math.max(0, Long.parseLong(kv[1].trim())));
            } catch (NumberFormatException ignored) {
            }
        }
      return r;
    } finally {
      if (c != null) c.disconnect();
    }
  }
}
