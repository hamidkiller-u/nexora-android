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
  public static final String PROFILE_ID = "profileId";
  private boolean coreLeased;
  private int latestStartId;
  private final Handler lifecycle = new Handler(Looper.getMainLooper());
  private boolean bestMode;
  private volatile boolean attemptExpired;
  public static volatile boolean searchingBest;
  private final ScheduledExecutorService watchdog = Executors.newSingleThreadScheduledExecutor();
  public static volatile boolean proxyMode;
  public static volatile String connectedProfileId="";
  private volatile String currentName = "";
  private int bestAttempts;
  private int recoveryAttempts;
  public static final String STOP = "ir.nexora.android.STOP", REFRESH = "ir.nexora.android.REFRESH", CHANGED = "ir.nexora.android.STATE";
  public static volatile String phase = "idle", message = "";
  public static volatile long started = 0, up = 0, down = 0;
  public static volatile String diagnostic = "";
  private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor();
  private static final AtomicInteger generation = new AtomicInteger();
  private boolean nativeReady;
  private int detachedFd = -1;
  private ScheduledFuture<?> monitor;
  private boolean singBoxConnection;

  @Override
  public void onCreate() {
    super.onCreate();
    Language.load(this);
    if (Build.VERSION.SDK_INT >= 26)
      getSystemService(NotificationManager.class)
          .createNotificationChannel(
              new NotificationChannel(
                  "vpn-status-v4", "Nexora connection", NotificationManager.IMPORTANCE_LOW));
  }

  @Override
  public int onStartCommand(Intent intent, int flags, int startId) {
    latestStartId = startId;
    if (intent != null && STOP.equals(intent.getAction())) {
      if(phase.equals("stopping")||phase.equals("idle"))return START_NOT_STICKY;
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
    if (intent != null && REFRESH.equals(intent.getAction())) {
      if(!phase.equals("idle")&&!phase.equals("error")&&!phase.equals("stopping"))startForeground(10, notification(currentName.isEmpty() ? Language.tr("در حال اتصال…", "Connecting…") : currentName));
      return START_NOT_STICKY;
    }
    if (UpdateGate.required(this)) {
      startForeground(10, notification(Language.tr("به‌روزرسانی الزامی است", "Update required")));
      generation.incrementAndGet();QualityTester.cancelled=true;
      worker.execute(()->{cleanup();state("idle", "");finish();});
      return START_NOT_STICKY;
    }
    boolean findingBest = intent != null && BEST.equals(intent.getAction());
    Profile selectedAtStart=null;
    try {
      Store source=Store.get(this);
      if(intent!=null&&intent.hasExtra(PROFILE_ID)){
        String id=intent.getStringExtra(PROFILE_ID);
        for(Profile p:source.snapshot())if(p.id.equals(id)){selectedAtStart=p;break;}
      }else selectedAtStart=source.selected();
    } catch(Exception ignored) {}
    final Profile requested=selectedAtStart;
    if (findingBest && searchingBest && phase.equals("connecting")) return START_NOT_STICKY;
    if (!findingBest && (phase.equals("connecting") || phase.equals("connected") || phase.equals("ready")))
      return START_NOT_STICKY;
    // Invalidate the old connection before queuing a replacement on the same worker.
    // Its core and TUN are released before the quality tester acquires the engine lease.
    QualityTester.cancelled = true;
    getSystemService(NotificationManager.class).cancel(11);
    proxyMode = false;
    startForeground(10, notification(Language.tr("در حال اتصال…", "Connecting…")));
    int token = generation.incrementAndGet();
    recoveryAttempts=0;
    searchingBest = findingBest;
    state("connecting", "");
    worker.execute(() -> {
      if (token != generation.get()) return;
      bestAttempts = 0;
      bestMode = findingBest;
      connect(token,requested);
    });
    return START_NOT_STICKY;
  }

  private void connect(int token,Profile requested) {
    ScheduledFuture<?> searchLimit = null;
    try {
      if (!bestMode) cleanup();
      Store store = Store.get(this);
      java.util.List<Profile> candidates = new java.util.ArrayList<>();
      if (bestMode) {
        java.util.List<Profile> profiles = new java.util.ArrayList<>();
        for (Profile p : store.snapshot()) if (p.nativeExecutable()) profiles.add(p);
        java.util.Map<String,Integer> fresh=new java.util.HashMap<>();
        long now=System.currentTimeMillis();
        for(Profile p:profiles)if(p.pingVerified && p.pingStatus>0 && now-p.pingAt<300_000 && now>=p.pingAt)fresh.put(p.id,p.pingStatus);
        if(fresh.isEmpty()) {
          long scanDeadline=SystemClock.elapsedRealtime()+45_000;
          QuickPing.test(this,profiles,(done,total,profile)->{
            if(token==generation.get())state("connecting",Language.tr("سنجش اتصال… ","Testing connection… ")+done+" / "+total);
          },()->token!=generation.get() || SystemClock.elapsedRealtime()>=scanDeadline || QuickPing.RESULTS.values().stream().filter(v->v>0).count()>=3);
          if(cancelled(token))return;
          fresh.putAll(QuickPing.RESULTS);
          try { store.save(); } catch(Exception storageFailure) { /* Measurement still remains valid in memory. */ }
        }
        candidates=BestServerPlan.withFallback(profiles,fresh);
        if(candidates.isEmpty())throw new IOException("No native profile");
      } else {
        Profile selected = requested;
        if (selected == null || !selected.nativeExecutable()) throw new IOException("No native profile");
        candidates.add(selected);
        candidates.add(selected); // One bounded retry handles a transient startup/network failure.
      }
      long searchDeadline = SystemClock.elapsedRealtime() + 90_000;
      Thread connectionThread = Thread.currentThread();
      searchLimit = watchdog.schedule(() -> {
        if (phase.equals("connecting") && generation.compareAndSet(token, token + 1)) {
          state("error", Language.tr("زمان جستجوی اتصال تمام شد؛ دوباره تلاش کنید", "Connection search timed out; please retry"));
          connectionThread.interrupt();
        }
      }, 90, TimeUnit.SECONDS);
      Throwable last = new IOException("No working server");
      String selectionOwner=requested==null?"":requested.id;
      for (int index = 0; index < candidates.size(); index++) {
        if (cancelled(token)) return;
        if (SystemClock.elapsedRealtime() >= searchDeadline) break;
        Profile p = candidates.get(index);
        if(bestMode&&store.selectIfCurrent(selectionOwner,p))selectionOwner=p.id;
        bestAttempts = index + 1;
        String name = CountryNames.profileLabel(p, store.prefs.getBoolean("translateNames", true), Language.english);
        state("connecting", Language.tr("تلاش اتصال ", "Connecting ") + bestAttempts + " / " + candidates.size() + " · " + name);
        attemptExpired = false;
        java.util.concurrent.atomic.AtomicBoolean waiting = new java.util.concurrent.atomic.AtomicBoolean(true);
        ScheduledFuture<?> limit = watchdog.schedule(() -> {
          if (phase.equals("connecting") && token == generation.get() && waiting.compareAndSet(true, false)) {
            attemptExpired = true;
            connectionThread.interrupt();
          }
        }, Math.min(25_000, Math.max(1, searchDeadline - SystemClock.elapsedRealtime())), TimeUnit.MILLISECONDS);
        try {
          connectCandidate(token, p, store);
          return;
        } catch (Throwable failure) {
          last = failure;
          cleanup();
          if (failure instanceof LinkageError || "ARM_REQUIRED".equals(failure.getMessage()) || "Core busy".equals(failure.getMessage())) break;
        } finally {
          waiting.set(false);
          limit.cancel(false);
          attemptExpired = false;
          Thread.interrupted();
        }
      }
      throw last;
    } catch (Throwable e) {
      if ((getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0)
        diagnostic = e.getClass().getName() + ": " + e.getMessage();
      cleanup();
      searchingBest = false;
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
                            ? ("NO_SELECTED_APPS".equals(e.getMessage())?Language.tr("حداقل یک برنامه برای عبور از VPN انتخاب کنید","Select at least one app to use the VPN"):Language.tr("موتور یا تونل راه‌اندازی نشد؛ دوباره تلاش کنید","VPN engine or tunnel could not start; please retry"))
                            : "کانفیگ یا موتور اتصال خطا دارد";
        state("error", text);
        finish();
      }
    } finally {
      if (searchLimit != null) searchLimit.cancel(false);
      Thread.interrupted();
      if (phase.equals("error") && token != generation.get()) finish();
    }
  }

  private void connectCandidate(int token, Profile p, Store store) throws Exception {
      cleanup();
      if (!(coreLeased = CoreRuntime.LEASE.tryAcquire(3, TimeUnit.SECONDS))) throw new IOException("Core busy");
      singBoxConnection=p.usesSingBox();
      if(singBoxConnection)CoreRuntime.prepareAssets(this);else CoreRuntime.initialize(this);
      nativeReady = true;
      connectedProfileId=p.id;
      proxyMode = false;
      if(singBoxConnection&&!proxyMode){
        try(ParcelFileDescriptor tun=establishTun(p,store)){EngineRuntime.start(this,p,store.prefs,tun);}
      }else EngineRuntime.start(this, p, store.prefs);
      long deadline = SystemClock.elapsedRealtime() + 5000;
      while (!isSocksListening(store.prefs.getInt("socksPort",10808))) {
        if (cancelled(token)) return;
        if (SystemClock.elapsedRealtime() >= deadline) throw new IOException("Proxy listener unavailable");
        Thread.sleep(100);
      }
      if (cancelled(token)) return;

      proxyMode = false;
      currentName = p.name;
      if (!proxyMode&&!singBoxConnection) {
      ParcelFileDescriptor tun = establishTun(p,store);
      detachedFd = tun.detachFd();
      Tunnel.startTunnel(detachedFd, "127.0.0.1", store.prefs.getInt("socksPort", 10808), 1500);
      detachedFd = -1; // Successful start transfers ownership to the native tunnel.
      }
      if (cancelled(token)) return;
      // A manual connection must survive blocked probe sites and temporary loss of internet.
      // "connected" denotes an established local VPN; ping remains an independent measurement.
      if (cancelled(token)) return;
      started = SystemClock.elapsedRealtime();
      searchingBest = false;
      state("connected", "");
      startForeground(10, notification(p.name));
      monitor =
          worker.scheduleWithFixedDelay(
              () -> {
                if (token != generation.get()) return;
                try {
                  if (!EngineRuntime.isRunning() || (!proxyMode && !singBoxConnection && !Tunnel.isTunnelRunning()))
                    throw new IOException("موتور اتصال متوقف شد");
                  // The recovered Xray stats API is unavailable while TUIC owns the proxy.
                  // A counter failure must not tear down an otherwise healthy VPN.
                  if (SingBoxRuntime.isActive()) {
                    long[] counters=SingBoxRuntime.traffic();if(counters.length==2){up=counters[0];down=counters[1];}
                    if (!isSocksListening(store.prefs.getInt("socksPort", 10808)))
                      throw new IOException("Proxy listener stopped");
                  } else {
                    try {
                      JSONObject traffic = new JSONObject(Tunnel.traffic());
                      up = traffic.optLong("up", traffic.optLong("uplink"));
                      down = traffic.optLong("down", traffic.optLong("downlink"));
                    } catch (Exception unavailableCounters) { up = 0; down = 0; }
                  }
                  sendBroadcast(new Intent(CHANGED).setPackage(getPackageName()));
                  NotificationManager notifications=getSystemService(NotificationManager.class);boolean visible=false;
                  for(android.service.notification.StatusBarNotification item:notifications.getActiveNotifications())if(item.getId()==10)visible=true;
                  if(!visible)startForeground(10,notification(currentName));
                } catch (Throwable e) {
                  if (token != generation.get()) return;
                  if (recoveryAttempts++ < 2) {
                    int recoveryToken=generation.incrementAndGet();
                    cleanup();
                    bestMode=false;
                    state("connecting",Language.tr("بازیابی اتصال…", "Reconnecting…"));
                    worker.execute(()->connect(recoveryToken,p));
                    return;
                  }
                  generation.incrementAndGet();
                  cleanup();
                  state("error", "اتصال متوقف شد؛ دوباره تلاش کنید");
                  finish();
                }
              },
              1,
              1,
              TimeUnit.SECONDS);
  }

  private boolean cancelled(int token) throws SocketTimeoutException {
    if (token == generation.get()) {
      if (attemptExpired) throw new SocketTimeoutException("Connection attempt timed out");
      return false;
    }
    cleanup();
    return true;
  }

  private ParcelFileDescriptor establishTun(Profile profile,Store store)throws Exception{
    Builder builder=new Builder().setSession(profile.name).setMtu(1500).addAddress("10.0.0.2",32).addRoute("0.0.0.0",0)
        .addDnsServer(store.prefs.getString("dns","1.1.1.1")).addAddress("fd00:1:fd00:1::2",128).addRoute("::",0);
    if(store.prefs.getBoolean("appsOnlySelected",false)){
      int allowed=0;
      for(String pkg:store.prefs.getStringSet("includedApps",java.util.Collections.emptySet()))if(!pkg.equals(getPackageName()))try{builder.addAllowedApplication(pkg);allowed++;}catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
      if(allowed==0)throw new IOException("NO_SELECTED_APPS");
    }else{
      builder.addDisallowedApplication(getPackageName());
      for(String pkg:store.prefs.getStringSet("excludedApps",java.util.Collections.emptySet()))try{builder.addDisallowedApplication(pkg);}catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
    }
    if(Build.VERSION.SDK_INT>=29)builder.setMetered(false);
    builder.setConfigureIntent(PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE));
    ParcelFileDescriptor descriptor=builder.establish();if(descriptor==null)throw new IOException("VPN permission not granted");return descriptor;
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
        if(!singBoxConnection)Tunnel.stopTunnel();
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
    nativeReady=false;
    singBoxConnection=false;
    connectedProfileId="";
    started = 0;
    up = 0;
    down = 0;
  }

  private void state(String next, String text) {
    if (!next.equals("connecting")) searchingBest = false;
    phase = next;
    message = Language.t(text);
    sendBroadcast(new Intent(CHANGED).setPackage(getPackageName()));
    QuickTile.refresh(this);
    ConnectionWidget.refresh(this);
  }

  private void finish() {
    int completedGeneration = generation.get();
    lifecycle.post(() -> {
      // Serialize shutdown with onStartCommand: an old stop must not cancel a new connect.
      if (completedGeneration != generation.get() || (!phase.equals("idle") && !phase.equals("error"))) return;
      stopForeground(true);
      getSystemService(NotificationManager.class).cancel(11);
      stopSelfResult(latestStartId);
    });
  }

  private Notification notification(String text) {
    text=CountryNames.profileLabel(new Profile("",text,"","",0),getSharedPreferences("settings",MODE_PRIVATE).getBoolean("translateNames",true),Language.english);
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
            ? new Notification.Builder(this, "vpn-status-v4")
            : new Notification.Builder(this);
    if (Build.VERSION.SDK_INT >= 31) b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
    Notification result=b.setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(proxyMode ? "Nexora Proxy" : "Nexora VPN")
        .setContentText(text)
        .setContentIntent(open)
        .setOngoing(true)
        .setAutoCancel(false)
        .setOnlyAlertOnce(true)
        .setCategory(Notification.CATEGORY_SERVICE)
        .setShowWhen(false)
        .setVisibility(Notification.VISIBILITY_PUBLIC)
        .setDeleteIntent(PendingIntent.getBroadcast(this, 3,
            new Intent(this, NotificationDismissReceiver.class).setAction(NotificationDismissReceiver.ACTION),
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT))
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
    result.flags|=Notification.FLAG_ONGOING_EVENT|Notification.FLAG_NO_CLEAR;return result;
  }

  @Override
  public void onRevoke() {
    QualityTester.cancelled = true;
    int token=generation.incrementAndGet();
    worker.execute(
        () -> {
          cleanup();
          if(token==generation.get()) {
            state("idle", "");
            finish();
          }
        });
  }

  @Override
  public void onDestroy() {
    QualityTester.cancelled = true;
    int token=generation.incrementAndGet();
    worker.execute(
        () -> {
          cleanup();
          if (token==generation.get() && !phase.equals("error")) state("idle", "");
        });
    worker.shutdown();
    watchdog.shutdownNow();
    super.onDestroy();
  }
}
