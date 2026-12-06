package ir.nexora.android.core;

import java.io.IOException;
import java.net.*;

/** HTTPS through Android's supported HTTP CONNECT proxy, with independent destinations. */
public final class ConnectivityProbe {
  private ConnectivityProbe() {}
  private static final String[] ENDPOINTS = {
    "https://cp.cloudflare.com/generate_204",
    "https://www.gstatic.com/generate_204",
    "https://connectivitycheck.android.com/generate_204"
  };
  public static int verify(Proxy proxy) throws IOException {
    return verify(proxy, ENDPOINTS);
  }
  static int verify(Proxy proxy, String[] endpoints) throws IOException {
    IOException last = new IOException("No connectivity response");
    for (String endpoint : endpoints) {
      if (Thread.currentThread().isInterrupted()) throw new IOException("Cancelled");
      long start = System.nanoTime();
      HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection(proxy);
      connection.setConnectTimeout(3000); connection.setReadTimeout(3000);
      connection.setUseCaches(false); connection.setInstanceFollowRedirects(false);
      connection.setRequestProperty("Connection", "close");
      try {
        if (connection.getResponseCode() == 204) return Math.max(1, (int)((System.nanoTime()-start)/1000000));
        last = new IOException("Unexpected connectivity response");
      } catch (IOException failure) { last = failure; }
      finally { connection.disconnect(); }
    }
    throw last;
  }
}
