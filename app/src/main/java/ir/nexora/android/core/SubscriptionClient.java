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
    address=ImportText.clean(address);
    URL url = new URL(address);
    boolean requireHttps=url.getProtocol().equalsIgnoreCase("https");
    HttpURLConnection c = null;
    try {
      for (int redirects = 0; ; redirects++) {
        if ((!url.getProtocol().equals("https") && !url.getProtocol().equals("http")) || (requireHttps&&!url.getProtocol().equals("https")))
          throw new IOException("لینک اشتراک باید HTTPS باشد");
        c = (HttpURLConnection) url.openConnection();
        c.setInstanceFollowRedirects(false);
        c.setConnectTimeout(12000);
        c.setReadTimeout(15000);
        c.setRequestProperty("User-Agent", "Nexora/"+ir.nexora.android.BuildConfig.VERSION_NAME+" (Android)");
        c.setRequestProperty("Accept-Encoding", "gzip");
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
      try (InputStream source = c.getInputStream(); InputStream in = "gzip".equalsIgnoreCase(c.getContentEncoding())?new java.util.zip.GZIPInputStream(source):source) {
        int n;
        while ((n = in.read(buffer)) != -1) {
          if (output.size() + n > MAX_BYTES) throw new IOException("حجم اشتراک بیش از حد مجاز است");
          output.write(buffer, 0, n);
        }
      }
      Result r = new Result();
      String body=new String(output.toByteArray(),StandardCharsets.UTF_8);
      r.profiles = LinkParser.parseList(body);
      String providerTitle=SubscriptionNames.resolve(c,body,r.profiles);

      r.group =
          new JSONObject()
              .put("id", id == null ? UUID.randomUUID().toString() : id)
              .put("url", address)
              .put("name", SubscriptionMetadata.title("",providerTitle,address))
              .put("providerName", SubscriptionMetadata.title("",providerTitle,address))
              .put("alias",name==null?"":name.trim())
              .put("nameVersion",221)
              .put("updated", System.currentTimeMillis()).put("customName",name!=null&&!name.trim().isEmpty());
      String info = c.getHeaderField("subscription-userinfo");
      SubscriptionMetadata.apply(r.group,info);
      return r;
    } finally {
      if (c != null) c.disconnect();
    }
  }
}
