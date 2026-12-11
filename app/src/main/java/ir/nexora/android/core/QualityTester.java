package ir.nexora.android.core;

import android.content.Context;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import tunnel.Tunnel;

public final class QualityTester {
  public static final String TEST_URL = "https://www.gstatic.com/generate_204";
  public static final AtomicBoolean ACTIVE = new AtomicBoolean();
  public static volatile boolean cancelled;
  public static final Map<String, Quality> RESULTS = new java.util.concurrent.ConcurrentHashMap<>();

  public interface Progress {
    void changed(int done, int total, Profile p);
  }

  public static Profile test(
      Context context, List<Profile> profiles, boolean speed, Progress progress) throws Exception {
    if (!ACTIVE.compareAndSet(false, true)) throw new IOException("BUSY");
    boolean leased = false;
    try {
      if (!(leased = CoreRuntime.LEASE.tryAcquire())) throw new IOException("BUSY");
      cancelled = false;
      CoreRuntime.prepareAssets(context);
      Store store = Store.get(context);
      Profile best = null;
      double bestScore = Double.MAX_VALUE;
      RESULTS.clear();
      int done = 0;
      List<Profile> candidates=new ArrayList<>(profiles);
      candidates.sort(Comparator.comparingInt((Profile p)->p.latency>0?p.latency:Integer.MAX_VALUE));
      for (Profile p : candidates) {
        if (cancelled || Thread.currentThread().isInterrupted()) break;
        if (!p.nativeExecutable()) {
          progress.changed(++done, profiles.size(), p);
          continue;
        }
        Quality q;
        try {
          if(!p.usesSingBox())CoreRuntime.initialize(context);
          EngineRuntime.start(context, p, store.prefs);
          q =
              measure(
                  new Proxy(
                      Proxy.Type.HTTP,
                      new InetSocketAddress("127.0.0.1", store.prefs.getInt("httpPort", 10809))),
                  speed);
        } catch (Throwable error) {
          q = Quality.samples(Collections.emptyList(), 3);
          q.error = "UNREACHABLE";
        } finally {
          EngineRuntime.stop();
        }
        if (cancelled) break;
        RESULTS.put(p.id, q);
        if (q.latency > 0) {
          p.latency = q.latency;
          p.pingStatus = q.latency;
          p.pingAt = System.currentTimeMillis();
          p.pingVerified=true;
        }
        double score = q.score(speed);
        if (score < bestScore) {
          bestScore = score;
          best = p;
        }
        progress.changed(++done, profiles.size(), p);
      }
      return best;
    } finally {
      if (leased) CoreRuntime.LEASE.release();
      ACTIVE.set(false);
    }
  }

  public static Quality measure(Proxy proxy, boolean speed) throws IOException {
    List<Integer> samples = new ArrayList<>();
    for (int i = 0; i < 3 && !cancelled; i++) {
      long start = System.nanoTime();
      try { samples.add(ConnectivityProbe.verify(proxy)); }
      catch (IOException ignored) { if (samples.isEmpty()) break; }

    }
    Quality q = Quality.samples(samples, 3);
    if (speed && q.latency > 0 && !cancelled) {
      int size = 1024 * 1024;
      HttpURLConnection c = open("https://speed.cloudflare.com/__down?bytes=" + size, proxy, 8000);
      long bytes = 0, start = 0;
      try {
        if (c.getResponseCode() == 200) {
          start = System.nanoTime();
          try (InputStream in = c.getInputStream()) {
            byte[] b = new byte[16384];
            int n;
            while (bytes < size
                && (n = in.read(b, 0, (int) Math.min(b.length, size - bytes))) > 0
                && !cancelled) {
              bytes += n;
              if (System.nanoTime() - start > 8_000_000_000L) break;
            }
          }
        }
        if (bytes >= 65536 && start > 0)
          q.mbps = bytes * 8.0 / ((System.nanoTime() - start) / 1e9) / 1e6;
      } catch (IOException ignored) {
      } finally {
        c.disconnect();
      }
    }
    return q;
  }

  private static HttpURLConnection open(String url, Proxy proxy, int timeout) throws IOException {
    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection(proxy);
    c.setConnectTimeout(timeout);
    c.setReadTimeout(timeout);
    c.setUseCaches(false);
    c.setInstanceFollowRedirects(false);
    c.setRequestProperty("Connection", "close");
    return c;
  }
}
