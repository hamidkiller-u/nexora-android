package ir.nexora.android.core;

import java.io.*;
import java.net.*;
import org.json.JSONObject;
import org.json.JSONArray;
import java.util.*;

/**
 * Version policy is HTTPS-only, bounded and fails open when unreachable. No silent APK installs.
 */
public final class UpdatePolicy {
  public int latest, minimum;
  public String url, notesFa, notesEn, sha256, serialized;
  public static final class Delta {
    public int from;
    public String url, sha256;
    public long size;
  }
  public final List<Delta> deltas=new ArrayList<>();
  public Delta deltaFor(int installed) { for(Delta delta:deltas)if(delta.from==installed)return delta;return null; }
  public static String trustedUrl(String value) throws Exception {
    URI uri=new URI(value);
    if(!"https".equals(uri.getScheme()) || uri.getUserInfo()!=null || uri.getFragment()!=null
        || !(uri.getPort()==-1 || uri.getPort()==443)
        || !("nexora.hamidgogoli.ir".equals(uri.getHost()) || "github.com".equals(uri.getHost())))
      throw new IOException("INVALID_ORIGIN");
    return uri.toString();
  }
  private static String hash(String value) throws IOException {
    if(!value.matches("[0-9a-fA-F]{64}"))throw new IOException("INVALID_HASH");
    return value.toLowerCase(Locale.ROOT);
  }

  public static UpdatePolicy parse(String value) throws Exception {
    JSONObject o = new JSONObject(value);
    UpdatePolicy p = new UpdatePolicy();
    p.serialized = value;
    p.latest = o.getInt("latestVersionCode");
    p.minimum = o.optInt("minimumVersionCode", 0);
    if (p.minimum > p.latest || p.minimum < 0 || p.latest < 1)
      throw new IOException("INVALID_VERSION");
    p.url=trustedUrl(o.getString("downloadUrl"));
    p.sha256=o.has("sha256")?hash(o.getString("sha256")):"";
    JSONArray deltas=o.optJSONArray("deltas");
    if(deltas!=null) {
      if(deltas.length()>32)throw new IOException("TOO_MANY_DELTAS");
      for(int i=0;i<deltas.length();i++) {
        JSONObject item=deltas.getJSONObject(i);Delta delta=new Delta();
        delta.from=item.getInt("fromVersionCode");
        if(delta.from<1 || delta.from>=p.latest)throw new IOException("INVALID_DELTA_VERSION");
        delta.url=trustedUrl(item.getString("url"));delta.sha256=hash(item.getString("sha256"));
        delta.size=item.optLong("size",0);
        if(delta.size<0 || delta.size>DeltaPatch.MAX_APK)throw new IOException("INVALID_DELTA_SIZE");
        if(p.deltaFor(delta.from)!=null)throw new IOException("DUPLICATE_DELTA_VERSION");
        p.deltas.add(delta);
      }
    }
    p.notesFa = o.optString("notesFa", "نسخه جدید Nexora آماده است.");
    p.notesEn = o.optString("notesEn", "A new Nexora release is available.");
    return p;
  }

  public static UpdatePolicy fetch() throws Exception {
    HttpURLConnection c =
        (HttpURLConnection)
            new URL("https://nexora.hamidgogoli.ir/android-update.json").openConnection();
    c.setUseCaches(false);
    c.setRequestProperty("Cache-Control", "no-cache");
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
