package ir.nexora.android.core;

import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Endpoint TCP latency only. Never starts/stops an engine or modifies VPN state. */
public final class QuickPing {
  public static final AtomicBoolean ACTIVE = new AtomicBoolean();
  public static final Map<String, Integer> RESULTS = new ConcurrentHashMap<>();
  public static volatile boolean cancelled;
  public static final Set<String> RUNNING = ConcurrentHashMap.newKeySet();
  public interface Progress { void changed(int done, int total, Profile p); }
  public static void test(List<Profile> profiles, Progress progress) throws Exception {
    if (!ACTIVE.compareAndSet(false, true)) throw new IllegalStateException("PING_BUSY");
    cancelled = false;
    ExecutorService workers = Executors.newFixedThreadPool(12);
    CompletionService<Profile> completion = new ExecutorCompletionService<>(workers);
    try {
      for (Profile p : profiles) RUNNING.add(p.id);
      for (Profile p : profiles) completion.submit(() -> {
        if (cancelled || Thread.currentThread().isInterrupted()) return p;
        int latency = -1;
        // UDP-only protocols cannot be honestly measured by a TCP handshake.
        if (!Arrays.asList("tuic", "hysteria2", "dnstt", "wireguard").contains(p.protocol)
            && !(p.protocol.equals("openvpn") && !p.raw.matches("(?s).*\\bproto\\s+tcp.*"))) {
          try (Socket socket = new Socket()) {
            InetSocketAddress address = new InetSocketAddress(p.host, p.port);
            long start = System.nanoTime();
            socket.connect(address, 1200);
            latency = Math.max(1, (int)((System.nanoTime() - start) / 1000000));
          } catch (Exception ignored) {}
        } else latency = -2;
        if (!cancelled) { RESULTS.put(p.id, latency); p.pingStatus=latency; p.pingAt=System.currentTimeMillis(); if(latency>0)p.latency=latency; }
        RUNNING.remove(p.id);
        return p;
      });
      for (int done = 1; done <= profiles.size() && !cancelled; done++) {
        Future<Profile> result = completion.poll(2, TimeUnit.SECONDS);
        if (result == null) { done--; continue; }
        progress.changed(done, profiles.size(), result.get());
      }
    } finally { workers.shutdownNow(); RUNNING.clear(); ACTIVE.set(false); }
  }
}
