package ir.nexora.android.vpn;

import android.app.*;
import android.content.*;
import android.net.VpnService;
import android.os.*;
import ir.nexora.android.R;
import ir.nexora.android.core.*;
import ir.nexora.android.ui.Language;
import ir.nexora.android.ui.MainActivity;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.JSONObject;
import tunnel.Tunnel;

public final class NexoraVpnService extends VpnService {
  public static final String BEST = "ir.nexora.android.BEST";
  private boolean coreLeased;
  private boolean bestMode;
  public static volatile boolean proxyMode;
  private volatile String currentName = "";
  private int probeTick;
  private int bestAttempts;
  private final java.util.Set<String> attempted = new java.util.HashSet<>();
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
    Language.load(this);
    if (Build.VERSION.SDK_INT >= 26)
      getSystemService(NotificationManager.class)
          .createNotificationChannel(
              new NotificationChannel(
                  "vpn-status-v3", "Nexora connection", NotificationManager.IMPORTANCE_HIGH));
  }

  @Override
  public int onStartCommand(Intent intent, int flags, int startId) {
    if (intent != null && "ir.nexora.android.RESTORE_NOTIFICATION".equals(intent.getAction())) {
      if (phase.equals("connecting") || phase.equals("connected") || phase.equals("ready"))
        getSystemService(NotificationManager.class).notify(10, notification(currentName));
      return START_NOT_STICKY;
    }
    if (intent != null && STOP.equals(intent.getAction())) {
      QualityTester.cancelled = true;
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
    boolean findingBest = intent != null && BEST.equals(intent.getAction());
    if (!findingBest && (phase.equals("connecting") || phase.equals("connected") || phase.equals("ready")))
      return START_NOT_STICKY;
    // Invalidate the old connection before queuing a replacement on the same worker.
    // Its core and TUN are released before the quality tester acquires the engine lease.
    QualityTester.cancelled = true;
    getSystemService(NotificationManager.class).cancel(11);
    startForeground(10, notification(Language.tr("در حال اتصال…", "Connecting…")));
    int token = generation.incrementAndGet();
    state("connecting", "");
    worker.execute(() -> {
      if (token != generation.get()) return;
      bestAttempts = 0;
      attempted.clear();
      bestMode = findingBest;
      connect(token);
    });
    return START_NOT_STICKY;
  }

  private void connect(int token) {
    try {
      cleanup();
      Store store = Store.get(this);
      Profile p = store.selected();
      if (p == null) throw new IOException("ابتدا یک سرور اضافه کنید");
      if (p.external() && !bestMode) throw new IOException("External client required");
      if (bestMode && bestAttempts == 0) {
        Profile best =
            QualityTester.test(
                this,
                store.snapshot(),
                store.prefs.getBoolean("speedFirst", false),
                (done, total, profile) ->
                    getSystemService(NotificationManager.class)
                        .notify(
                            10,
                            notification(
                                Language.tr("بررسی بهترین سرور ", "Finding best server ")
                                    + done
                                    + "/"
                                    + total)));
        if (cancelled(token)) return;
        if (best == null) {
          // Restore the previous profile when the search finds no working alternative.
          if (p.external()) throw new IOException("No verified server");
          bestMode = false;
        } else {
          store.select(best);
          p = best;
        }
        store.save();
      }
      if (bestMode) {
        attempted.add(p.id);
        bestAttempts++;
      }
      if (!(coreLeased = CoreRuntime.LEASE.tryAcquire())) throw new IOException("Core busy");
      CoreRuntime.initialize(this);
      nativeReady = true;
      EngineRuntime.start(this, p, store.prefs);
      if (cancelled(token)) return;

      proxyMode = store.prefs.getString("connectionMode", "tun").equals("proxy");
      currentName = p.name;
      probeTick = 0;
      if (!proxyMode) {
      Builder builder =
          new Builder()
              .setSession(p.name)
              .setMtu(1500)
              .addAddress("10.0.0.2", 32)
              .addRoute("0.0.0.0", 0)
              .addDnsServer(store.prefs.getString("dns", "1.1.1.1"));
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
      Tunnel.startTunnel(detachedFd, "127.0.0.1", store.prefs.getInt("socksPort", 10808), 1500);
      detachedFd = -1; // Successful start transfers ownership to the native tunnel.
      }
      if (cancelled(token)) return;
      // A running core alone does not prove that the remote server works.
      state("connecting", "");
      boolean verified = false;
      try {
        verifyProxy(store.prefs.getInt("httpPort", 10809));
        verified = true;
      } catch (Exception probe) {
        if (bestMode) throw probe;
      }
      if (cancelled(token)) return;
      started = SystemClock.elapsedRealtime();
      state(verified ? "connected" : "ready", "");
      getSystemService(NotificationManager.class).notify(10, notification(p.name));
      monitor =
          worker.scheduleWithFixedDelay(
              () -> {
                if (token != generation.get()) return;
                try {
                  if (!EngineRuntime.isRunning() || (!proxyMode && !Tunnel.isTunnelRunning()))
                    throw new IOException("موتور اتصال متوقف شد");
                  // The recovered Xray stats API is unavailable while TUIC owns the proxy.
                  // A counter failure must not tear down an otherwise healthy VPN.
                  if (SingBoxRuntime.isActive()) {
                    if (!isSocksListening(store.prefs.getInt("socksPort", 10808)))
                      throw new IOException("Proxy listener stopped");
                  } else {
                    try {
                      JSONObject traffic = new JSONObject(Tunnel.traffic());
                      up = traffic.optLong("up", traffic.optLong("uplink"));
                      down = traffic.optLong("down", traffic.optLong("downlink"));
                    } catch (Exception unavailableCounters) { up = 0; down = 0; }
                  }
                  // A failed destination check is retried; it never leaves the UI stuck forever.
                  if (phase.equals("ready") && ++probeTick >= 15) {
                    probeTick = 0;
                    try {
                      verifyProxy(store.prefs.getInt("httpPort", 10809));
                      if (token == generation.get()) state("connected", "");
                    } catch (Exception ignored) { }
                  }
                  sendBroadcast(new Intent(CHANGED).setPackage(getPackageName()));
                } catch (Throwable e) {
                  if (token != generation.get()) return;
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
      if (bestMode && bestAttempts > 0 && bestAttempts < 3 && token == generation.get()) {
        try {
          Store data = Store.get(this);
          Profile next =
              data.snapshot().stream()
                  .filter(
                      candidate ->
                          !attempted.contains(candidate.id)
                              && QualityTester.RESULTS.containsKey(candidate.id)
                              && QualityTester.RESULTS.get(candidate.id).valid())
                  .min(
                      java.util.Comparator.comparingDouble(
                          candidate ->
                              QualityTester.RESULTS
                                  .get(candidate.id)
                                  .score(data.prefs.getBoolean("speedFirst", false))))
                  .orElse(null);
          if (next != null) {
            data.select(next);
            connect(token);
            return;
          }
        } catch (Exception ignored) {
        }
      }
      if (token == generation.get()) {
        String text =
            e instanceof UnsatisfiedLinkError
                ? "موتور اتصال برای معماری این دستگاه موجود نیست"
                : "ARM_REQUIRED".equals(e.getMessage())
                    ? Language.tr(
                        "موتور اتصال برای این معماری موجود نیست",
                        "Connection engine requires an ARM device")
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

  private static void verifyProxy(int port) throws Exception {
    Proxy proxy = new Proxy(Proxy.Type.HTTP, new InetSocketAddress("127.0.0.1", port));
    ConnectivityProbe.verify(proxy);
  }

  private static boolean isSocksListening(int port) {
    try (Socket socket = new Socket()) {
      socket.connect(new InetSocketAddress("127.0.0.1", port), 500);
      return true;
    } catch (IOException ignored) {
      return false;
    }
  }

  private void cleanup() {
    if (monitor != null) {
      monitor.cancel(false);
      monitor = null;
    }
    if (nativeReady && coreLeased) {
      try {
        Tunnel.stopTunnel();
      } catch (Throwable ignored) {
      }
      try {
        EngineRuntime.stop();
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
    if (coreLeased) {
      coreLeased = false;
      CoreRuntime.LEASE.release();
    }
    started = 0;
    up = 0;
    down = 0;
  }

  private void state(String next, String text) {
    phase = next;
    message = Language.t(text);
    sendBroadcast(new Intent(CHANGED).setPackage(getPackageName()));
    QuickTile.refresh(this);
  }

  private void finish() {
    stopForeground(true);
    try {
      Store store = Store.get(this);
      if (store.prefs.getBoolean("statusAlerts", true)) {
        PendingIntent open =
            PendingIntent.getActivity(
                this,
                2,
                new Intent(this, MainActivity.class).putExtra("connect", true),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b =
            Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, "vpn-status-v3")
                : new Notification.Builder(this);
        getSystemService(NotificationManager.class)
            .notify(
                11,
                b.setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle("Nexora")
                    .setContentText(
                        phase.equals("error")
                            ? Language.tr("اتصال برقرار نشد", "Connection failed")
                            : Language.tr("اتصال قطع شد", "Disconnected"))
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .addAction(
                        new Notification.Action.Builder(
                                android.graphics.drawable.Icon.createWithResource(
                                    this, R.drawable.ic_notification),
                                Language.tr("اتصال", "Connect"),
                                open)
                            .build())
                    .build());
      }
    } catch (Exception ignored) {
    }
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
            ? new Notification.Builder(this, "vpn-status-v3")
            : new Notification.Builder(this);
    if (Build.VERSION.SDK_INT >= 31) b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
    return b.setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(proxyMode ? "Nexora Proxy" : "Nexora VPN")
        .setContentText(text)
        .setContentIntent(open)
        .setOngoing(true)
        .setAutoCancel(false)
        .setDeleteIntent(PendingIntent.getService(this, 4,
            new Intent(this, NexoraVpnService.class).setAction("ir.nexora.android.RESTORE_NOTIFICATION"),
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT))
        .setOnlyAlertOnce(true)
        .setCategory(Notification.CATEGORY_SERVICE)
        .setShowWhen(false)
        .setVisibility(Notification.VISIBILITY_PUBLIC)
        .setStyle(
            new Notification.BigTextStyle()
                .bigText(
                    text
                        + " · "
                        + Language.tr("برای مدیریت اتصال بزنید", "Tap to manage connection")))
        .addAction(
            new Notification.Action.Builder(
                    android.graphics.drawable.Icon.createWithResource(
                        this, R.drawable.ic_notification),
                    Language.tr("قطع اتصال", "Disconnect"),
                    stop)
                .build())
        .build();
  }

  @Override
  public void onRevoke() {
    QualityTester.cancelled = true;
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
    QualityTester.cancelled = true;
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
