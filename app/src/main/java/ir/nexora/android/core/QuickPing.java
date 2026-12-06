package ir.nexora.android.core;

import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

/** Concurrent endpoint latency. Does not start an engine or change the VPN. */
public final class QuickPing {
  public static final AtomicBoolean ACTIVE = new AtomicBoolean();
  public static final Map<String, Integer> RESULTS = new ConcurrentHashMap<>();
  public static final Set<String> RUNNING = ConcurrentHashMap.newKeySet();
  public static volatile boolean cancelled;
  public interface Progress { void changed(int done, int total, Profile p); }
  public static void test(List<Profile> profiles, Progress progress) throws Exception {
    test(profiles, progress, () -> false);
  }
  public static void test(List<Profile> profiles, Progress progress, BooleanSupplier abort) throws Exception {
    if (!ACTIVE.compareAndSet(false, true)) throw new IllegalStateException("PING_BUSY");
    cancelled = false;
    AtomicBoolean closed = new AtomicBoolean();
    Set<Socket> sockets = ConcurrentHashMap.newKeySet();
    ExecutorService workers = Executors.newFixedThreadPool(Math.max(1, Math.min(64, profiles.size())));
    // System DNS can ignore interruption. Keep it off the coordinator and socket workers.
    ExecutorService dns = Executors.newFixedThreadPool(8, task -> {
      Thread thread = new Thread(task, "nexora-ping-dns"); thread.setDaemon(true); return thread;
    });
    Map<String, Future<InetAddress[]>> addresses = new ConcurrentHashMap<>();
    CompletionService<Map.Entry<Profile,Integer>> completion = new ExecutorCompletionService<>(workers);
    try {
      for (Profile p : profiles) { RESULTS.remove(p.id); RUNNING.add(p.id); }
      progress.changed(0, profiles.size(), null);
      for (Profile p : profiles) completion.submit(() -> {
        int latency = -1;
        if (udpOnly(p)) latency = -2;
        else if (!closed.get()) {
          try {
            InetAddress[] resolved = addresses.computeIfAbsent(p.host,
                host -> dns.submit(() -> InetAddress.getAllByName(host))).get(1200, TimeUnit.MILLISECONDS);
            long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(1200);
            for (InetAddress address : resolved) {
              if (closed.get()) break;
              int remaining = (int) TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime());
              if (remaining <= 0) break;
              try (Socket socket = new Socket()) {
                sockets.add(socket);
                try {
                  long start = System.nanoTime();
                  socket.connect(new InetSocketAddress(address, p.port), remaining);
                  latency = Math.max(1, (int) ((System.nanoTime() - start) / 1_000_000));
                  break;
                } finally { sockets.remove(socket); }
              } catch (Exception ignored) { }
            }
          } catch (Exception ignored) { }
        }
        // Only the coordinator publishes: late DNS cannot overwrite a newer run.
        return new AbstractMap.SimpleImmutableEntry<>(p, latency);
      });
      for (int done = 0; done < profiles.size();) {
        if (cancelled || abort.getAsBoolean() || Thread.currentThread().isInterrupted()) break;
        Future<Map.Entry<Profile,Integer>> future = completion.poll(100, TimeUnit.MILLISECONDS);
        if (future == null) continue;
        Map.Entry<Profile,Integer> result = future.get();
        Profile p = result.getKey(); int latency = result.getValue();
        RESULTS.put(p.id, latency); p.pingStatus = latency; p.pingAt = System.currentTimeMillis();
        if (latency > 0) p.latency = latency;
        RUNNING.remove(p.id);
        progress.changed(++done, profiles.size(), p);
      }
    } finally {
      closed.set(true);
      for (Socket socket : sockets) try { socket.close(); } catch (Exception ignored) { }
      workers.shutdownNow(); dns.shutdownNow(); RUNNING.clear(); ACTIVE.set(false);
    }
  }
  static boolean udpOnly(Profile p) {
    return Arrays.asList("tuic", "hysteria2", "dnstt", "wireguard").contains(p.protocol)
        || (p.protocol.equals("openvpn") && !p.raw.matches("(?s).*\\bproto\\s+tcp.*"));
  }
}
