package ir.nexora.android.core;

import android.content.Context;
import java.io.File;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** Owns an isolated native executable, avoiding incompatible gomobile JNI runtimes. */
public final class DnsttRuntime {
  private static Process process;
  private DnsttRuntime() {}

  public static synchronized void start(Context context, Profile profile) throws Exception {
    start(context, profile, DnsttConfig.PORT);
  }
  public static synchronized void start(Context context, Profile profile, int localPort) throws Exception {
    stop();
    DnsttConfig.parse(profile.raw);
    URI uri = new URI(profile.raw);
    Map<String, String> query = LinkParser.query(uri);
    File executable = new File(context.getApplicationInfo().nativeLibraryDir, "libdnstt.so");
    if (!executable.isFile()) throw new IllegalStateException("DNSTT_ENGINE_MISSING");
    ProcessBuilder builder = new ProcessBuilder(executable.getAbsolutePath(), "-udp",
        DnsttConfig.resolver(query.getOrDefault("resolver", "1.1.1.1:53")), "-pubkey",
        uri.getRawUserInfo(), profile.host, "127.0.0.1:" + localPort);
    builder.redirectErrorStream(true);
    builder.environment().put("NEXORA_CHILD_PROCESS", "1");
    builder.environment().put("GOMEMLIMIT", "64MiB");
    Process child = builder.start();
    process = child;
    // Consume native diagnostics without persisting endpoints or configuration data.
    Thread drain = new Thread(() -> {
      try (InputStream stream = child.getInputStream()) {
        byte[] buffer = new byte[2048];
        while (stream.read(buffer) != -1) {}
      } catch (Exception ignored) {}
    }, "nexora-dnstt-output");
    drain.setDaemon(true); drain.start();
    try {
      long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
      while (System.nanoTime() < deadline) {
        try { child.exitValue(); throw new IllegalStateException("DNSTT_ENGINE_EXITED"); }
        catch (IllegalThreadStateException running) { /* alive */ }
        try (Socket socket = new Socket()) {
          socket.connect(new InetSocketAddress("127.0.0.1", localPort), 100);
          return;
        } catch (java.io.IOException notReady) { Thread.sleep(50); }
      }
      throw new IllegalStateException("DNSTT_START_TIMEOUT");
    } catch (Exception error) { stop(); throw error; }
  }

  public static synchronized boolean isRunning() {
    if (process == null) return false;
    try { process.exitValue(); return false; }
    catch (IllegalThreadStateException running) { return true; }
  }

  public static synchronized void stop() {
    if (process == null) return;
    process.destroy();
    if (android.os.Build.VERSION.SDK_INT >= 26) {
      try {
        if (!process.waitFor(500, TimeUnit.MILLISECONDS)) process.destroyForcibly();
      } catch (InterruptedException error) { process.destroyForcibly(); Thread.currentThread().interrupt(); }
    }
    process = null;
  }
}
