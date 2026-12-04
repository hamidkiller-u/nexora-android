package ir.nexora.android.vpn;

import android.app.*;
import android.content.*;
import android.net.VpnService;
import android.os.*;
import go.Seq;
import ir.nexora.android.R;
import ir.nexora.android.core.*;
import ir.nexora.android.ui.MainActivity;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.JSONObject;
import tunnel.Tunnel;

public final class NexoraVpnService extends VpnService {
  public static final String STOP = "ir.nexora.android.STOP", CHANGED = "ir.nexora.android.STATE";
  public static volatile String phase = "idle", message = "";
  public static volatile long started = 0, up = 0, down = 0;
  public static volatile String diagnostic = "";
  private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor();
  private final AtomicInteger generation = new AtomicInteger();
  private boolean nativeReady;
  private int detachedFd = -1;
  private ScheduledFuture<?> monitor;

  @Override
  public void onCreate() {
    super.onCreate();
    if (Build.VERSION.SDK_INT >= 26)
      getSystemService(NotificationManager.class)
          .createNotificationChannel(
              new NotificationChannel("vpn", "اتصال Nexora", NotificationManager.IMPORTANCE_LOW));
  }

  @Override
  public int onStartCommand(Intent intent, int flags, int startId) {
    if (intent != null && STOP.equals(intent.getAction())) {
      int token = generation.incrementAndGet();
      state("stopping", "");
      worker.execute(
          () -> {
            cleanup();
            if (token == generation.get()) {
              state("idle", "");
              finish();
            }
          });
      return START_NOT_STICKY;
    }
    if (phase.equals("connecting") || phase.equals("connected")) return START_NOT_STICKY;
    startForeground(10, notification("در حال اتصال…"));
    int token = generation.incrementAndGet();
    state("connecting", "");
    worker.execute(() -> connect(token));
    return START_NOT_STICKY;
  }

  private void connect(int token) {
    try {
      cleanup();
      Store store = Store.get(this);
      Profile p = store.selected();
      if (p == null) throw new IOException("ابتدا یک سرور اضافه کنید");
      if (Build.SUPPORTED_ABIS.length > 0 && Build.SUPPORTED_ABIS[0].startsWith("x86"))
        throw new UnsatisfiedLinkError(
            "ARM engine cannot run under this emulator's native translation");
      if (!nativeReady) {
        Seq.setContext(getApplicationContext());
        prepareAssets();
        Tunnel.setAssetPath(new File(getFilesDir(), "core").getAbsolutePath());
        nativeReady = true;
      }
      String config =
          ConfigBuilder.build(
                  p,
                  store.prefs.getBoolean("iran", false),
                  store.prefs.getBoolean("ads", false),
                  store.prefs.getString("dns", "1.1.1.1"),
                  store.prefs.getString("bypass", ""))
              .toString();
      Tunnel.start(config);
      if (cancelled(token)) return;
      Builder builder =
          new Builder()
              .setSession(p.name)
              .setMtu(1500)
              .addAddress("10.0.0.2", 32)
              .addRoute("0.0.0.0", 0)
              .addDnsServer("1.1.1.1");
      // Capture IPv6 too, so IPv4-only proxy configurations cannot leak it through the physical
      // interface.
      builder.addAddress("fd00:1:fd00:1::2", 128).addRoute("::", 0);
      builder.addDisallowedApplication(getPackageName());
      for (String pkg : store.prefs.getStringSet("excludedApps", java.util.Collections.emptySet()))
        try {
          builder.addDisallowedApplication(pkg);
        } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {
        }
      if (Build.VERSION.SDK_INT >= 29) builder.setMetered(false);
      builder.setConfigureIntent(
          PendingIntent.getActivity(
              this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));
      ParcelFileDescriptor tun = builder.establish();
      if (tun == null) throw new IOException("مجوز VPN داده نشده است");
      detachedFd = tun.detachFd();
      Tunnel.startTunnel(detachedFd, "127.0.0.1", ConfigBuilder.SOCKS_PORT, 1500);
      detachedFd = -1; // Successful start transfers ownership to the native tunnel.
      if (cancelled(token)) return;
      // A running core alone does not prove that the remote server works.
      verifyProxy();
      if (cancelled(token)) return;
      started = SystemClock.elapsedRealtime();
      state("connected", "");
      getSystemService(NotificationManager.class).notify(10, notification(p.name));
      monitor =
          worker.scheduleWithFixedDelay(
              () -> {
                try {
                  if (!Tunnel.isRunning() || !Tunnel.isTunnelRunning())
                    throw new IOException("موتور اتصال متوقف شد");
                  JSONObject traffic = new JSONObject(Tunnel.traffic());
                  up = traffic.optLong("up", traffic.optLong("uplink"));
                  down = traffic.optLong("down", traffic.optLong("downlink"));
                  sendBroadcast(new Intent(CHANGED).setPackage(getPackageName()));
                } catch (Throwable e) {
                  generation.incrementAndGet();
                  cleanup();
                  state("error", "اتصال متوقف شد؛ دوباره تلاش کنید");
                  finish();
                }
              },
              1,
              1,
              TimeUnit.SECONDS);
    } catch (Throwable e) {
      if ((getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0)
        diagnostic = e.getClass().getName() + ": " + e.getMessage();
      cleanup();
      if (token == generation.get()) {
        String text =
            e instanceof UnsatisfiedLinkError
                ? "موتور اتصال برای معماری این دستگاه موجود نیست"
                : e instanceof SocketTimeoutException
                    ? "سرور پاسخ نداد"
                    : e instanceof IOException
                        ? "سرور در دسترس نیست یا تأیید اتصال ناموفق بود"
                        : "کانفیگ یا موتور اتصال خطا دارد";
        state("error", text);
        finish();
      }
    }
  }

  private boolean cancelled(int token) {
    if (token == generation.get()) return false;
    cleanup();
    return true;
  }

  private void prepareAssets() throws IOException {
    File dir = new File(getFilesDir(), "core");
    if (!dir.exists() && !dir.mkdirs()) throw new IOException("Storage unavailable");
    for (String name : new String[] {"geoip.dat", "geosite.dat"}) {
      File target = new File(dir, name);
      if (target.exists()) continue;
      File temp = new File(dir, name + ".tmp");
      try (InputStream in = getAssets().open(name);
          OutputStream out = new FileOutputStream(temp)) {
        byte[] b = new byte[16384];
        int n;
        while ((n = in.read(b)) != -1) out.write(b, 0, n);
      }
      if (!temp.renameTo(target)) throw new IOException("Cannot prepare assets");
    }
  }

  private static void verifyProxy() throws Exception {
    Proxy proxy =
        new Proxy(Proxy.Type.SOCKS, new InetSocketAddress("127.0.0.1", ConfigBuilder.SOCKS_PORT));
    HttpURLConnection c =
        (HttpURLConnection) new URL("https://www.gstatic.com/generate_204").openConnection(proxy);
    c.setConnectTimeout(10000);
    c.setReadTimeout(10000);
    c.setInstanceFollowRedirects(false);
    try {
      if (c.getResponseCode() != 204) throw new IOException("Connectivity verification failed");
    } finally {
      c.disconnect();
    }
  }

  private void cleanup() {
    if (monitor != null) {
      monitor.cancel(false);
      monitor = null;
    }
    if (nativeReady) {
      try {
        Tunnel.stopTunnel();
      } catch (Throwable ignored) {
      }
      try {
        Tunnel.stop();
      } catch (Throwable ignored) {
      }
    }
    if (detachedFd >= 0) {
      try {
        ParcelFileDescriptor.adoptFd(detachedFd).close();
      } catch (IOException ignored) {
      }
      detachedFd = -1;
    }
    started = 0;
    up = 0;
    down = 0;
  }

  private void state(String next, String text) {
    phase = next;
    message = text;
    sendBroadcast(new Intent(CHANGED).setPackage(getPackageName()));
    QuickTile.refresh(this);
  }

  private void finish() {
    stopForeground(true);
    stopSelf();
  }

  private Notification notification(String text) {
    PendingIntent open =
        PendingIntent.getActivity(
            this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
    PendingIntent stop =
        PendingIntent.getService(
            this,
            1,
            new Intent(this, NexoraVpnService.class).setAction(STOP),
            PendingIntent.FLAG_IMMUTABLE);
    Notification.Builder b =
        Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(this, "vpn")
            : new Notification.Builder(this);
    return b.setSmallIcon(R.drawable.ic_notification)
        .setContentTitle("Nexora VPN")
        .setContentText(text)
        .setContentIntent(open)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .addAction(new Notification.Action.Builder(null, "قطع اتصال", stop).build())
        .build();
  }

  @Override
  public void onRevoke() {
    generation.incrementAndGet();
    worker.execute(
        () -> {
          cleanup();
          state("idle", "");
          finish();
        });
  }

  @Override
  public void onDestroy() {
    generation.incrementAndGet();
    worker.execute(
        () -> {
          cleanup();
          if (!phase.equals("error")) state("idle", "");
        });
    worker.shutdown();
    super.onDestroy();
  }
}
