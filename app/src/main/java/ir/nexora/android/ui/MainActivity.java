package ir.nexora.android.ui;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.VpnService;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import com.google.zxing.*;
import com.google.zxing.common.BitMatrix;
import ir.nexora.android.core.*;
import ir.nexora.android.BuildConfig;
import ir.nexora.android.vpn.NexoraVpnService;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

public final class MainActivity extends Activity {
  static int BG = 0xFF140F08,
      CARD = 0xFF211B14,
      GOLD = 0xFFFFB52E,
      INK = 0xFFF2ECE1,
      MUTED = 0xFF9D9485,
      LINE = 0xFF413729,
      GREEN = 0xFFA8CA8A;
  private Store store;
  private Palette palette;
  private boolean languagePrompt;
  private String settingsCategory = "";
  private String serverGroup = "all", serverSort = "latency";
  private boolean favoritesOnly, pendingBest;
  private android.app.Dialog activeSheet;
  private int importCountBefore = -1;
  private int serverLoadGeneration;
  private Future<?> serverLoad;
  private ServerListAdapter serverAdapter;
  ConfigEditorDialog configEditor;
  private String serverStatusKey="";
  private TextView pingStatus, pingAction;
  private boolean ownsPing;


  private LinearLayout root, body, serverList;
  private String serverQuery = "";
  private String page = "home";
  private String renderedPage = "";
  private BrandView power;
  private TextView stateLabel, detailLabel, trafficLabel;
  private final ExecutorService io = Executors.newFixedThreadPool(4);
  private final Handler handler = new Handler(Looper.getMainLooper());
  private boolean alive = true, registered;
  private static java.lang.ref.WeakReference<MainActivity> foreground=new java.lang.ref.WeakReference<>(null);
  public static boolean resumeInstallIfVisible(){MainActivity active=foreground.get();return active!=null&&!active.isFinishing()&&UpdateInstaller.resumePendingAction(active);}
  @Override protected void onResume(){super.onResume();foreground=new java.lang.ref.WeakReference<>(this);handler.post(()->{
    if (store != null && updateRequired()) render();
    UpdateInstaller.resumePendingAction(this);
    android.content.SharedPreferences installation=getSharedPreferences(UpdateInstaller.PREFS,MODE_PRIVATE);
    if(installation.contains("lastStatus")){int status=installation.getInt("lastStatus",-1);installation.edit().remove("lastStatus").apply();toast(status==android.content.pm.PackageInstaller.STATUS_SUCCESS?tx("به‌روزرسانی انجام شد","Update completed"):tx("نصب به‌روزرسانی انجام نشد؛ فایل برای تلاش دوباره حفظ شده است","Update not installed; the verified file is kept for retry"));}
  });}
  @Override protected void onPause(){if(foreground.get()==this)foreground.clear();super.onPause();}
  private final BroadcastReceiver receiver =
      new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
          if (i.getBooleanExtra("subscriptionsUpdated", false)) render(); else updateStatus();
        }
      };
  private final Runnable ticker =
      new Runnable() {
        @Override
        public void run() {
          updateStatus();
          if (alive) handler.postDelayed(this, 1000);
        }
      };

  @Override
  public void onCreate(Bundle state) {
    super.onCreate(state);
    getWindow().setStatusBarColor(BG);
    getWindow().setNavigationBarColor(BG);
    if ((getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) == 0)
      getWindow()
          .setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE);
    try {
      store = Store.get(this);
    } catch (Exception e) {
      new AlertDialog.Builder(this)
          .setTitle(Language.t("اطلاعات ذخیره‌شده خوانده نشد"))
          .setMessage(
              "برای جلوگیری از حذف کانفیگ‌ها، برنامه را ببندید و از اطلاعات برنامه نسخه پشتیبان"
                  + " بگیرید.")
          .setPositiveButton(Language.t("بستن"), (d, w) -> finish())
          .setCancelable(false)
          .show();
      return;
    }
    try { updatePolicy = UpdatePolicy.parse(store.prefs.getString("updatePolicy", "{}")); }
    catch (Exception noCachedPolicy) { updatePolicy = null; }
    SubscriptionRefreshJob.schedule(this);
    if (state != null) page = state.getString("page", "home");
    Language.load(this);
    render();
    if (!store.prefs.contains("language") && !updateRequired()) handler.post(this::chooseLanguage);
    else { handleIntent(getIntent()); handler.post(()->offerBatterySetup()); }
    handler.post(() -> checkUpdates(false));
    if (store.prefs.contains("language")) {
      handler.postDelayed(
          () -> {
            if (store.prefs.getBoolean("autoSubscriptions", true)) refreshDueSubscriptions();
            if (store.prefs.getBoolean("connectOnOpen", false)
                && !running()
                && store.selected() != null) toggleVpn();
          },
          1000);
    }
  }

  @Override
  protected void onSaveInstanceState(Bundle b) {
    super.onSaveInstanceState(b);
    b.putString("page", page);
  }

  @Override
  protected void onNewIntent(Intent intent) {
    super.onNewIntent(intent);
    setIntent(intent);
    handleIntent(intent);
  }

  private void handleIntent(Intent i) {
    if (i == null) return;
    if (updateRequired()) { render(); return; }
    String data = i.getDataString();
    if (Intent.ACTION_SEND.equals(i.getAction())) data = i.getStringExtra(Intent.EXTRA_TEXT);
    if (Intent.ACTION_SEND.equals(i.getAction()) && i.hasExtra(Intent.EXTRA_STREAM)) {
      android.net.Uri file = i.getParcelableExtra(Intent.EXTRA_STREAM);
      if (file != null) {
        startActivity(
            new Intent(this, TransferActivity.class)
                .setAction(Intent.ACTION_SEND)
                .putExtra(Intent.EXTRA_STREAM, file)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        return;
      }
    }
    if (data != null) {
      if (data.startsWith("nexora:"))
        startActivity(new Intent(this, TransferActivity.class).putExtra("text", data));
      else importDialog(data);
    }
    if (i.getBooleanExtra("connect", false)) {
      i.removeExtra("connect");
      toggleVpn();
    }
  }

  @android.annotation.SuppressLint(
      "UnspecifiedRegisterReceiverFlag") // Pre-33 overload is only reachable before the flag API
  // exists.
  @Override
  protected void onStart() {
    super.onStart();
    handler.removeCallbacks(ticker);handler.post(ticker);
    IntentFilter f = new IntentFilter(NexoraVpnService.CHANGED);
    if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, f, Context.RECEIVER_NOT_EXPORTED);
    else registerReceiver(receiver, f);
    registered = true;
  }

  @Override
  protected void onStop() {
    handler.removeCallbacks(ticker);
    if (registered) {
      unregisterReceiver(receiver);
      registered = false;
    }
    super.onStop();
  }

  @Override
  protected void onDestroy() {
    alive = false;
    handler.removeCallbacksAndMessages(null);
    if (ownsPing) QuickPing.cancelled = true;


    if (updateDialog != null) updateDialog.dismiss();
    if(configEditor!=null&&configEditor.dialog!=null)configEditor.dialog.dismiss();
    io.shutdownNow();
    super.onDestroy();
  }

  int dp(float n) {
    return Math.round(getResources().getDisplayMetrics().density * n);
  }

  TextView text(String s, int sp, int color, boolean bold) {
    TextView t = new TextView(this);
    t.setText(s);
    t.setTextSize(Math.max(12, sp));
    t.setLineSpacing(dp(2), 1.08f);
    t.setTextColor(color);
    t.setFontFeatureSettings("tnum");
    t.setTextLocale(Language.english ? Locale.ENGLISH : Locale.forLanguageTag("fa"));
    t.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
    if (bold) t.setTypeface(null, Typeface.BOLD);
    return t;
  }

  LinearLayout column() {
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(LinearLayout.VERTICAL);
    return l;
  }

  LinearLayout row() {
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(LinearLayout.HORIZONTAL);
    l.setGravity(Gravity.CENTER_VERTICAL);
    l.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
    return l;
  }

  GradientDrawable shape(int color, int radius) {
    GradientDrawable d = new GradientDrawable();
    d.setColor(color);
    d.setCornerRadius(dp(radius * store.prefs.getFloat("roundness", 1f)));
    d.setStroke(store.prefs.getBoolean("borders", true) ? dp(1) : 0, LINE);
    return d;
  }

  LinearLayout card() {
    LinearLayout c = column();
    int pad = dp(16 * store.prefs.getFloat("density", 1f));
    c.setPadding(pad, pad, pad, pad);
    c.setBackground(shape(CARD, 24));
    return c;
  }

  void gap(LinearLayout l, int height) {
    l.addView(new View(this), new LinearLayout.LayoutParams(1, dp(height)));
  }

  void weighted(LinearLayout row, View v) {
    row.addView(v, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
  }

  void right(TextView t) {
    t.setGravity(Language.english ? Gravity.LEFT : Gravity.RIGHT);
  }

  View icon(String kind, String label, Runnable action) {
    IconView v = new IconView(this, kind, INK);
    v.setBackground(
        new RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x30FFB52E), shape(CARD, 40), null));
    v.setContentDescription(label);
    v.setFocusable(true);
    v.setOnClickListener(w -> action.run());
    v.setLayoutParams(new LinearLayout.LayoutParams(dp(46), dp(46)));
    return v;
  }

  void toast(String s) {
    Toast.makeText(this, s, Toast.LENGTH_LONG).show();
  }

  void ui(Runnable r) {
    handler.post(
        () -> {
          if (alive && !isFinishing()) r.run();
        });
  }

  boolean running() {
    return !Arrays.asList("idle", "error").contains(NexoraVpnService.phase);
  }

  void render() {
    if (store == null) return;
    applyPalette();
    if (updateRequired()) { renderUpdateGate(); return; }
    updateGateVisible=false;
    power = null;
    stateLabel = null;
    detailLabel = null;
    trafficLabel = null;
    root = column();
    root.setBackgroundColor(BG);
    root.setPadding(dp(18), 0, dp(18), 0);
    root.setFitsSystemWindows(true);
    // Target 35 forces edge-to-edge on modern Android. Apply real system bar and keyboard insets.
    root.setOnApplyWindowInsetsListener(
        (v, in) -> {
          int bottom = in.getSystemWindowInsetBottom();
          v.setPadding(dp(18), in.getSystemWindowInsetTop(), dp(18), bottom);
          return in;
        });
    setContentView(root);
    body = column();
    if(page.equals("home")) {
      ScrollView homeScroll=new ScrollView(this);homeScroll.setFillViewport(true);
      homeScroll.addView(body);root.addView(homeScroll,new LinearLayout.LayoutParams(-1,0,1));
    } else root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
    if (page.equals("home")) home();
    else if (page.equals("servers")) servers(serverQuery);
    else settings();
    gap(root, 10);
    LinearLayout nav = row();
    nav.setBackground(shape(CARD, 22));
    navItem(nav, "settings", tx(Language.t("تنظیمات"), "Settings"));
    navItem(nav, "servers", tx(Language.t("سرورها"), "Servers"));
    navItem(nav, "home", tx(Language.t("خانه"), "Home"));
    root.addView(nav, new LinearLayout.LayoutParams(-1, dp(76)));
    gap(root, 8);
    root.requestApplyInsets();
    if (!renderedPage.isEmpty() && !renderedPage.equals(page) && motionEnabled()) {
      body.setAlpha(0);
      body.animate().alpha(1).setDuration(160).start();
    }
    renderedPage = page;
  }

  boolean motionEnabled() {
    return store.prefs.getBoolean("animations",true) && (Build.VERSION.SDK_INT < 26 || android.animation.ValueAnimator.areAnimatorsEnabled());
  }

  void pageForTest(String name) {
    page = name;
    render();
  }

  void navItem(LinearLayout nav, String id, String label) {
    LinearLayout item = column();
    item.setGravity(Gravity.CENTER);
    IconView ic = new IconView(this, id, page.equals(id) ? GOLD : MUTED);
    item.addView(ic, new LinearLayout.LayoutParams(dp(30), dp(30)));
    TextView t = text(label, 14, page.equals(id) ? GOLD : MUTED, true);
    t.setGravity(Gravity.CENTER);
    item.addView(t);
    if (page.equals(id)) item.setBackground(shape(palette.tint(.15f), 18));
    item.setContentDescription(label);
    item.setOnClickListener(
        v -> {
          if (!id.equals("settings")) settingsCategory = "";
          page = id;
          render();
        });
    nav.addView(item, new LinearLayout.LayoutParams(0, -1, 1));
  }

  void header(String title, String subtitle) {
    LinearLayout top = row();
    top.setPadding(0, dp(14), 0, dp(16));
    top.addView(icon("qr", Language.t("اسکن QR"), this::scan));
    View space = new View(this);
    top.addView(space, new LinearLayout.LayoutParams(dp(8), 1));
    top.addView(icon("plus", tx("افزودن اتصال", "Add connection"), () -> importDialog("")));
    LinearLayout names = column();
    TextView name = text(title, 25, INK, true), sub = text(subtitle, 12, MUTED, false);
    right(name);
    right(sub);
    names.addView(name);
    names.addView(sub);
    LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(0, -2, 1);
    np.setMargins(dp(8), 0, dp(12), 0);
    top.addView(names, np);
    BrandView brand = new BrandView(this, false);
    brand.accent = GOLD;
    brand.setBackground(shape(CARD, 16));
    brand.setContentDescription("Nexora");
    top.addView(brand, new LinearLayout.LayoutParams(dp(48), dp(48)));
    body.addView(top);
  }

  void home() {
    header("Nexora", Language.t("حالت VPN"));
    JSONObject g = store.activeGroup();
    JSONObject quotaGroup=g!=null&&!g.optString("url").isEmpty()?g:null;
    Profile selected = store.selected();
    LinearLayout subscription = card(), line = row();
    IconView refresh = new IconView(this, "refresh", GOLD);
    refresh.setContentDescription(Language.t("به‌روزرسانی اشتراک"));
    refresh.setOnClickListener(
        v -> {
          if (g == null) importDialog("");
          else refreshGroup(g);
        });
    line.addView(refresh, new LinearLayout.LayoutParams(dp(38), dp(38)));
    LinearLayout info = column();
    String groupName = g != null ? groupDisplayName(g) : Language.t("اشتراک و کانفیگ‌ها");
    TextView title = text(groupName, 16, INK, true);
    right(title);
    info.addView(title);
    int count = 0;
    for (Profile p : store.snapshot()) if (g == null || p.group.equals(g.optString("id"))) count++;
    String subtitle =
        count == 0
            ? Language.t("برای شروع، اشتراک یا کانفیگ اضافه کنید")
            : count
                + tx(" سرور • ", " servers · ")
                + (quotaGroup == null ? Language.t("کانفیگ شخصی") : relative(g.optLong("updated")));
    TextView summary = text(subtitle, 12, MUTED, false);
    right(summary);
    info.addView(summary);
    weighted(line, info);
    BrandView badge = new BrandView(this, false);
    badge.accent = GOLD;
    badge.setBackground(shape(CARD, 12));
    LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(42), dp(42));
    bp.setMargins(dp(12), 0, 0, 0);
    line.addView(badge, bp);
    subscription.addView(line);
    gap(subscription, 14);
    long total = quotaGroup == null ? 0 : quotaGroup.optLong("total"),
        used = SubscriptionMetadata.used(quotaGroup);
    ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
    bar.setMax(1000);
    bar.setProgress(total > 0 ? (int) Math.min(1000, used * 1000.0 / total) : 0);
    bar.setProgressTintList(android.content.res.ColorStateList.valueOf(GOLD));
    bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(CARD));
    bar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    subscription.addView(bar, new LinearLayout.LayoutParams(-1, dp(7)));
    gap(subscription, 9);
    LinearLayout usage = row();
    String left = quotaGroup==null?"":SubscriptionMetadata.expiry(quotaGroup,System.currentTimeMillis()/1000,Language.english);
    TextView expiry = text(left, 12, MUTED, false);
    expiry.setGravity(Gravity.LEFT);
    weighted(usage, expiry);
    TextView volume =
        text(
            SubscriptionMetadata.volume(quotaGroup,Language.english),
            12,
            INK,
            false);
    right(volume);
    weighted(usage, volume);
    subscription.addView(usage);
    subscription.setOnClickListener(v -> groups());
    body.addView(subscription);
    LinearLayout center = column();
    center.setGravity(Gravity.CENTER);
    body.addView(center, new LinearLayout.LayoutParams(-1, 0, 1));
    power = new BrandView(this, true);
    power.accent = GOLD;
    power.surface = CARD;
    power.ink = INK;
    power.geometry = store.prefs.getString("buttonShape", "circle");
    power.motion = motionEnabled();
    power.setContentDescription(Language.t("اتصال یا قطع VPN"));
    power.setFocusable(true);
    power.setOnClickListener(v -> toggleVpn());
    // Fit shorter screens without pushing the server selector out of view.
    int heightDp =
        (int)
            (getResources().getDisplayMetrics().heightPixels
                / getResources().getDisplayMetrics().density);
    int diameter = Math.min(heightDp < 900 ? 176 : 220, store.prefs.getInt("buttonSize", 238));
    center.addView(power, new LinearLayout.LayoutParams(dp(diameter), dp(diameter)));
    gap(center, 14);
    stateLabel = text(Language.t("برای اتصال بزنید"), 19, INK, true);
    stateLabel.setGravity(Gravity.CENTER);
    center.addView(stateLabel);
    detailLabel = text("", 12, MUTED, false);
    detailLabel.setGravity(Gravity.CENTER);
    detailLabel.setPadding(dp(8), dp(6), dp(8), 0);
    center.addView(detailLabel);
    trafficLabel = text("", 12, MUTED, false);
    trafficLabel.setGravity(Gravity.CENTER);
    center.addView(trafficLabel);
    gap(center, 12);
    TextView best = actionButton(tx("بهترین سرور", "Best server"), this::bestServer);
    center.addView(best, new LinearLayout.LayoutParams(dp(196), -2));
    LinearLayout server = card();
    TextView caption = text(tx("سرور انتخاب‌شده", "Selected server"), 12, MUTED, false);
    right(caption);server.addView(caption);
    TextView name = text(selected == null ? tx("انتخاب سرور", "Choose a server") : displayName(selected), 17, INK, true);
    name.setMaxLines(2);name.setEllipsize(android.text.TextUtils.TruncateAt.END);right(name);server.addView(name);
    gap(server,8);LinearLayout serverRow=row();
    TextView ping=actionButton(qualityText(selected),()->{if(selected==null)importDialog("");else ping(false);});
    weighted(serverRow,ping);
    TextView protocol=text(selected==null?"＋":selected.protocolLabel(),12,GOLD,true);
    protocol.setGravity(Gravity.CENTER);protocol.setPadding(dp(16),dp(10),dp(16),dp(10));serverRow.addView(protocol);
    server.addView(serverRow);
    server.setOnClickListener(v->{page="servers";render();});body.addView(server);
    updateStatus();
  }

  void updateStatus() {
    updateBestProgress();
    if(page.equals("servers")&&serverAdapter!=null){
      String key=NexoraVpnService.phase+":"+NexoraVpnService.connectedProfileId;
      if(!key.equals(serverStatusKey)){serverStatusKey=key;serverAdapter.notifyDataSetChanged();}
    }
    if (power == null) return;
    String phase = NexoraVpnService.phase;
    boolean connected = phase.equals("connected"),
        busy = phase.equals("connecting") || phase.equals("stopping");
    boolean ready = phase.equals("ready");
    boolean proxyMode = NexoraVpnService.proxyMode;
    power.connected = connected;
    power.busy = busy;
    power.invalidate();
    stateLabel.setText(
        connected
            ? tx(proxyMode ? "پروکسی متصل" : "متصل", proxyMode ? "Proxy connected" : "Connected")
            : ready
                ? tx("سرور پاسخ اینترنت نمی‌دهد", "Server internet check failed")
                : phase.equals("connecting")
                    ? Language.t("در حال اتصال…")
                    : phase.equals("stopping")
                        ? Language.t("در حال قطع اتصال…")
                        : phase.equals("error")
                            ? Language.t("اتصال برقرار نشد")
                            : Language.t("برای اتصال بزنید"));
    stateLabel.setTextColor(connected ? GREEN : INK);
    long seconds =
        connected ? (SystemClock.elapsedRealtime() - NexoraVpnService.started) / 1000 : 0;
    detailLabel.setText(
        connected
            ? String.format(
                Locale.US, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
            : phase.equals("error")
                ? NexoraVpnService.message
                : phase.equals("connecting")
                    ? (NexoraVpnService.message.isEmpty() ? Language.t("در حال برقراری اتصال") : NexoraVpnService.message)
                    : ready
                        ? tx(
                            "تلاش دوباره خودکار؛ سرور دیگری را هم امتحان کن",
                            "Retrying automatically; you can also try another server")
                        : Language.t("اتصال خصوصی، با یک لمس"));
    trafficLabel.setText(
        connected
            ? "↓ " + bytes(NexoraVpnService.down) + "     ↑ " + bytes(NexoraVpnService.up)
            : "");
    power.setContentDescription(
        connected
            ? Language.t("قطع اتصال VPN")
            : busy ? Language.t("لغو اتصال VPN") : Language.t("اتصال VPN"));
  }

  void toggleVpn() {
    if (running()) {
      if (store.prefs.getBoolean("confirmDisconnect", false)) {
        disconnectDialog();
        return;
      }
      startService(new Intent(this, NexoraVpnService.class).setAction(NexoraVpnService.STOP));
      return;
    }
    if (QualityTester.ACTIVE.get()) {
      toast(tx("ابتدا تست را متوقف کنید", "Stop the quality test first"));
      return;
    }
    if (store.selected() != null && !store.selected().nativeExecutable()) {
      toast(tx("این قالب کانفیگ هنوز پشتیبانی نمی‌شود", "This profile format is not supported yet"));
      return;
    }
    if (updateRequired()) {
      showUpdate();
      return;
    }
    if (store.selected() == null) {
      importDialog("");
      return;
    }
    Profile selected=store.selected();
    if(offerBatterySetup())return;
    if(selected.protocol.equals("openvpn") && OpenVpnConfigBuilder.needsCredentials(selected)
        && (store.prefs.getString("openvpn-user:"+selected.id,"").isEmpty() || store.prefs.getString("openvpn-pass:"+selected.id,"").isEmpty())) {
      openVpnCredentials(selected); return;
    }
    Intent consent = store.prefs.getString("connectionMode","tun").equals("proxy") ? null : VpnService.prepare(this);
    if (consent != null) startActivityForResult(consent, 10);
    else startVpn();
  }

  void openVpnCredentials(Profile profile) {
    LinearLayout fields=column();fields.setPadding(dp(24),dp(12),dp(24),dp(12));
    EditText user=input(tx("نام کاربری", "Username"),store.prefs.getString("openvpn-user:"+profile.id,""),false),
        password=input(tx("رمز عبور", "Password"),"",false);
    password.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
    fields.addView(user);gap(fields,8);fields.addView(password);
    AlertDialog dialog=new AlertDialog.Builder(this).setTitle(tx("اطلاعات ورود OpenVPN","OpenVPN login")).setView(fields)
        .setPositiveButton(tx("ذخیره و اتصال","Save and connect"),null).setNegativeButton(tx("لغو","Cancel"),null).create();
    dialog.setOnShowListener(d->dialog.getButton(-1).setOnClickListener(v->{
      if(user.getText().toString().trim().isEmpty()||password.getText().length()==0){user.setError(tx("نام کاربری و رمز لازم است","Username and password are required"));return;}
      store.prefs.edit().putString("openvpn-user:"+profile.id,user.getText().toString().trim()).putString("openvpn-pass:"+profile.id,password.getText().toString()).apply();
      dialog.dismiss();toggleVpn();
    }));dialog.show();
  }

  AlertDialog disconnectDialog() {
    CheckBox remember = new CheckBox(this);
    remember.setText(tx("دیگر نپرس", "Don't ask again"));
    remember.setPadding(dp(24), dp(12), dp(24), dp(12));
    return new AlertDialog.Builder(this)
        .setTitle(tx("اتصال قطع شود؟", "Disconnect VPN?"))
        .setView(remember)
        .setNegativeButton(tx("ادامه اتصال", "Stay connected"), null)
        .setPositiveButton(tx("قطع اتصال", "Disconnect"), (d, w) -> {
          if (remember.isChecked()) store.prefs.edit().putBoolean("confirmDisconnect", false).apply();
          startService(new Intent(this, NexoraVpnService.class).setAction(NexoraVpnService.STOP));
        }).show();
  }

  void startVpn() {
    if (updateRequired()) {
      showUpdate();
      return;
    }
    if(offerBatterySetup())return;
    if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED&&!store.prefs.getBoolean("connectionNotificationAsked",false)){
      store.prefs.edit().putBoolean("connectionNotificationAsked",true).apply();requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},213);return;
    }
    Intent intent = new Intent(this, NexoraVpnService.class);
    if (pendingBest) {
      intent.setAction(NexoraVpnService.BEST);
      pendingBest = false;
    }
    if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent);
    else startService(intent);
  }

  @Override
  protected void onActivityResult(int request, int result, Intent data) {
    super.onActivityResult(request, result, data);
    if (updateRequired() && request != 30) { render(); return; }
    if(request==30) { if(Build.VERSION.SDK_INT<26 || getPackageManager().canRequestPackageInstalls())installUpdate(); return; }
    if (request == 14 && result == RESULT_OK) { importComplete(); return; }
    if (result != RESULT_OK) {
      if (request == 10) {
        pendingBest = false;
        toast(Language.t("مجوز VPN داده نشد"));
      }
      return;
    }
    if (request == 10) startVpn();
    if (request == 11 && data != null) {
      String value = data.getStringExtra("text");
      if (value != null && value.startsWith("nexora:"))
        startActivity(new Intent(this, TransferActivity.class).putExtra("text", value));
      else importDialog(value);
    }
    if (request == 12 && data != null && data.getData() != null) {
      android.net.Uri uri = data.getData();
      io.execute(
          () -> {
            try (InputStream in = getContentResolver().openInputStream(uri)) {
              if (in == null) throw new IOException();
              ByteArrayOutputStream out = new ByteArrayOutputStream();
              byte[] b = new byte[4096];
              int n;
              while ((n = in.read(b)) != -1) {
                if (out.size() + n > SubscriptionClient.MAX_BYTES) throw new IOException();
                out.write(b, 0, n);
              }
              String s = new String(out.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
              ui(() -> importDialog(s));
            } catch (Exception e) {
              ui(() -> toast(Language.t("فایل خوانده نشد یا بیش از ۴ مگابایت است")));
            }
          });
    }
  }

  void clipboard() {
    ClipboardManager c = getSystemService(ClipboardManager.class);
    if (!c.hasPrimaryClip() || c.getPrimaryClip() == null) {
      toast(Language.t("کلیپ‌بورد خالی است"));
      return;
    }
    CharSequence value = c.getPrimaryClip().getItemAt(0).coerceToText(this);
    importDialog(value == null ? "" : value.toString());
  }

  void scan() {
    startActivityForResult(new Intent(this, QrActivity.class), 11);
  }

  EditText input(String hint, String value, boolean multiline) {
    EditText e = new EditText(this);
    e.setTextColor(INK);
    e.setHintTextColor(MUTED);
    e.setTextSize(16);
    e.setHint(hint);
    e.setText(value);
    e.setPadding(dp(12), dp(10), dp(12), dp(10));
    GradientDrawable field=shape(CARD,12);field.setStroke(dp(1),LINE);e.setBackground(field);
    e.setSingleLine(!multiline);
    if (multiline) {
      e.setMinLines(3);
      e.setMaxLines(7);
      e.setGravity(Gravity.TOP);
    }
    e.setInputType(
        android.text.InputType.TYPE_CLASS_TEXT
            | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            | (multiline ? android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE : 0));
    return e;
  }

  AlertDialog rawImportDialog(String initial) {
    LinearLayout box = column();
    box.setPadding(dp(20), dp(8), dp(20), dp(4));
    EditText name = input(tx("نام گروه (اختیاری)", "Group name (optional)"), "", false),
        value =
            input(tx("لینک اشتراک یا کانفیگ","Subscription or configuration"), initial == null ? "" : initial, true);
    name.setTag("import:name");value.setTag("import:value");
    box.addView(name);
    gap(box, 10);
    box.addView(value);
    AlertDialog dialog =
        new AlertDialog.Builder(this)
            .setTitle(Language.t("افزودن به Nexora"))
            .setView(box)
            .setPositiveButton(Language.t("افزودن"), null)
            .setNegativeButton(Language.t("انصراف"), null)
            .setNeutralButton(
                Language.t("از فایل"),
                (d, w) -> {
                  Intent i =
                      new Intent(Intent.ACTION_OPEN_DOCUMENT)
                          .setType("*/*")
                          .addCategory(Intent.CATEGORY_OPENABLE);
                  startActivityForResult(i, 12);
                })
            .create();
    dialog.setOnShowListener(
        d ->
            dialog
                .getButton(-1)
                .setOnClickListener(
                    v -> {
                      String raw = ImportText.clean(value.getText().toString());
                      if (!raw.contains("\n") && (raw.startsWith("https://") || raw.startsWith("http://")) && !AdditionalProtocols.authenticatedHttpProxy(raw)) {
                        dialog.dismiss();
                        fetch(raw, name.getText().toString(), null);
                      } else {
                        String groupName = name.getText().toString();
                        dialog.getButton(-1).setEnabled(false);
                        io.execute(() -> {
                          try {
                            java.util.List<Profile> ps = parseImports(raw);
                            int count = store.addBatch(ps, groupName);
                            ui(() -> { dialog.dismiss(); importComplete();
                              toast(count + tx(" کانفیگ به گروه اضافه شد", " configurations added to the group")); });
                          } catch (Exception e) {
                            ui(() -> { dialog.getButton(-1).setEnabled(true);
                              value.setError(tx("کانفیگ معتبر پیدا نشد؛ لینک و پروتکل را بررسی کنید", "No valid configuration found; check the links and protocols")); });
                          }
                        });
                      }
                    }));
    dialog.show();
    return dialog;
  }

  void fetch(String url, String name, String id) {
    toast(Language.t("در حال دریافت اشتراک…"));
    io.execute(
        () -> {
          try {
            SubscriptionClient.Result r = SubscriptionClient.fetch(url, name, id == null ? store.groupIdForUrl(url) : id);
            if(id==null)store.replaceGroup(r.group,r.profiles);
            else if(!store.finishRefresh(r.group,r.profiles,id,url)) {
              ui(()->toast(tx("اشتراک تغییر یا حذف شده؛ نتیجهٔ قبلی اعمال نشد","Subscription changed or removed; stale refresh ignored")));return;
            }
            ui(
                () -> {
                  if (id == null) importComplete(); else render();
                  toast(r.profiles.size() + tx(" سرور دریافت شد", " servers received"));
                });
          } catch (Exception e) {
            ui(
                () ->
                    new AlertDialog.Builder(this)
                        .setTitle(tx("ساب دریافت نشد", "Subscription unavailable"))
                        .setMessage(
                            tx(
                                "سرورهای قبلی حفظ شدند. می‌توانی کانفیگ‌های پنل را کپی کنی و"
                                    + " به‌صورت گروه دستی وارد کنی؛ آدرس ساب هم باقی می‌ماند.",
                                "Cached servers were kept. Copy configurations from your provider"
                                    + " panel and import them as a manual group; keep the original"
                                    + " subscription for later refresh."))
                        .setPositiveButton(
                            tx("ورود کانفیگ‌های کپی‌شده", "Paste configurations"),
                            (d, w) ->
                                startActivity(
                                    new Intent(this, TransferActivity.class)
                                        .putExtra("receive", true)))
                        .setNegativeButton(tx("بعداً", "Later"), null)
                        .show());
          }
        });
  }



  void refreshGroup(JSONObject g) {
    if (g.optString("url").isEmpty()) {
      toast(tx("این گروه دستی است و آدرس ساب ندارد", "This manual group has no subscription URL"));
      return;
    }
    fetch(g.optString("url"), g.optString("name"), g.optString("id"));
  }

  AlertDialog groups() {
    LinearLayout cards = column();
    cards.setPadding(dp(18), dp(8), dp(18), dp(8));
    ScrollView scroll = new ScrollView(this); scroll.addView(cards);
    AlertDialog dialog = new AlertDialog.Builder(this)
        .setTitle(tx("مدیریت لیست‌ها", "Manage lists")).setView(scroll)
        .setNegativeButton(tx("بستن", "Close"), null).create();
    long manual = store.snapshot().stream().filter(p -> p.group.equals("manual")).count();
    setting(cards, tx("کانفیگ‌های دستی", "Manual profiles"), manual + tx(" سرور ذخیره‌شده", " saved servers"), () -> {
      serverGroup="manual";page="servers";dialog.dismiss();render();
    });
    java.util.List<JSONObject> groups;
    synchronized(store) { groups = new ArrayList<>(store.groups); }
    for (JSONObject group : groups) {
      long count = store.snapshot().stream().filter(p -> p.group.equals(group.optString("id"))).count();
      setting(cards, groupDisplayName(group),
          count + tx(" سرور", " servers") + (group.optString("url").isEmpty()?"": " · "+relative(group.optLong("updated"))+"\n"+SubscriptionMetadata.volume(group,Language.english)+" · "+SubscriptionMetadata.expiry(group,System.currentTimeMillis()/1000,Language.english)),
          () -> { dialog.dismiss(); groupActions(group); });
    }
    if (groups.isEmpty()) {
      TextView empty=text(tx("اشتراکی اضافه نشده؛ کانفیگ‌های دستی در کادر بالا هستند.", "No subscriptions yet. Saved manual profiles are listed above."),14,MUTED,false);
      right(empty);cards.addView(empty);gap(cards,12);
    }
    setting(cards,tx("افزودن اشتراک یا کانفیگ", "Add subscription or profile"),
        tx("لینک، کد QR یا فایل", "Link, QR code or file"), () -> {dialog.dismiss();importDialog("");});
    dialog.show();return dialog;
  }

  AlertDialog groupActions(JSONObject g) {
    boolean remote=!g.optString("url").isEmpty();
    java.util.List<String> options=new ArrayList<>();
    java.util.List<Runnable> actions=new ArrayList<>();
    options.add(tx("نمایش سرورها","View servers"));actions.add(()->{serverGroup=g.optString("id");page="servers";render();});
    options.add(remote?tx("ویرایش نام و آدرس ساب","Edit subscription name & URL"):tx("تغییر نام گروه","Rename group"));actions.add(()->editSubscription(g));
    if(remote) {
      options.add(tx("کپی لینک ساب","Copy subscription URL"));actions.add(()->copyText(g.optString("url")));
      options.add(tx("به‌روزرسانی ساب","Refresh subscription"));actions.add(()->refreshGroup(g));
    }
    options.add(tx("کپی همهٔ کانفیگ‌های گروه","Copy all group configurations"));actions.add(()->copyGroupConfigs(g));
    options.add(remote?tx("حذف ساب و سرورهایش","Delete subscription & its servers"):tx("حذف گروه و سرورهایش","Delete group & its servers"));
    actions.add(()->confirm(tx("این گروه و سرورهای آن حذف شوند؟","Delete this group and its servers?"),()->deleteGroup(g)));
    return new AlertDialog.Builder(this).setTitle(groupDisplayName(g))
        .setItems(options.toArray(new String[0]),(d,index)->actions.get(index).run()).setNegativeButton(tx("بستن","Close"),null).show();
  }

  void copyText(String value) {
    if(value==null||value.isEmpty()){toast(tx("موردی برای کپی نیست","Nothing to copy"));return;}
    getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Nexora",value));
    toast(tx("کپی شد","Copied"));
  }
  void copyGroupConfigs(JSONObject group) {
    java.util.List<String> raw=new ArrayList<>();
    for(Profile p:store.snapshot())if(p.group.equals(group.optString("id")))raw.add(p.raw);
    copyText(String.join("\n",raw));
  }
  void deleteGroup(JSONObject group) {
    io.execute(()->{try{
      store.removeGroup(group.optString("id"));
      ui(()->{if(serverGroup.equals(group.optString("id")))serverGroup="all";render();toast(tx("حذف شد","Deleted"));});
    }catch(Exception failure){ui(()->toast(tx("حذف انجام نشد؛ دوباره تلاش کنید","Could not delete; please retry")));}});
  }
  AlertDialog editSubscription(JSONObject group) {
    boolean remote=!group.optString("url").isEmpty();
    LinearLayout box=column();box.setPadding(dp(20),dp(8),dp(20),dp(8));
    EditText name=input(tx("نام گروه","Group name"),group.optString("name"),false);
    EditText address=input(tx("آدرس ساب","Subscription URL"),group.optString("url"),false);
    address.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);
    address.setTextDirection(View.TEXT_DIRECTION_LTR);address.setSingleLine(false);
    box.addView(name);if(remote){box.addView(address);TextView note=text(tx("سرورهای فعلی حفظ می‌شوند؛ پس از ذخیره می‌توانی ساب را تازه‌سازی کنی.","Cached servers stay available. Refresh the subscription after saving."),13,MUTED,false);right(note);box.addView(note);}
    AlertDialog dialog=new AlertDialog.Builder(this).setTitle(remote?tx("ویرایش ساب","Edit subscription"):tx("تغییر نام گروه","Rename group"))
        .setView(box).setPositiveButton(tx("ذخیره","Save"),null).setNegativeButton(tx("انصراف","Cancel"),null).create();
    dialog.setOnShowListener(d->dialog.getButton(-1).setOnClickListener(v->{
      String title=name.getText().toString().trim(),url=remote?address.getText().toString().trim():"";
      if(title.isEmpty()){name.setError(tx("نام وارد کنید","Enter a name"));return;}
      if(remote)try{TransferCodec.subscription(url);}catch(Exception bad){address.setError(tx("آدرس معتبر HTTP یا HTTPS وارد کنید","Enter a valid HTTP or HTTPS URL"));return;}
      dialog.getButton(-1).setEnabled(false);
      io.execute(()->{try{store.editGroup(group.optString("id"),title,url);ui(()->{dialog.dismiss();render();toast(tx("ذخیره شد","Saved"));});}
      catch(Exception failure){ui(()->{dialog.getButton(-1).setEnabled(true);address.setError(tx("ذخیره نشد؛ آدرس تکراری یا گروه حذف شده است","Could not save; duplicate URL or group removed"));});}});
    }));dialog.show();return dialog;
  }

  void servers(String filter) {
    header(Language.t("سرورها"), Language.t("مدیریت اتصال‌ها"));
    LinearLayout actions = row();
    actions.addView(actionButton(tx("＋ افزودن", "＋ Add"), () -> importDialog("")),new LinearLayout.LayoutParams(0,-2,1));
    pingAction=actionButton(QuickPing.ACTIVE.get()?tx("توقف تست","Stop test"):tx("تست پینگ", "Ping list"), () -> ping(false));
    actions.addView(pingAction,new LinearLayout.LayoutParams(0,-2,1));
    actions.addView(actionButton(tx("مدیریت لیست‌ها", "Manage lists"), this::groups),new LinearLayout.LayoutParams(0,-2,1));
    body.addView(actions);gap(body,8);
    pingStatus=text(QuickPing.ACTIVE.get()?tx("سنجش اتصال · ","Testing · ")+QuickPing.completed+" / "+QuickPing.total:tx("پینگ HTTPS از داخل کانفیگ؛ به ترتیب از بالا به پایین", "HTTPS through each profile, from top to bottom"),12,MUTED,false);
    right(pingStatus);body.addView(pingStatus);gap(body,8);
    LinearLayout filters=row();
    filters.addView(actionButton(tx("لیست: ", "List: ")+selectedGroupName(),this::selectServerGroup),new LinearLayout.LayoutParams(0,-2,3));
    filters.addView(actionButton(favoritesOnly?"★":"☆",()->{favoritesOnly=!favoritesOnly;render();}),new LinearLayout.LayoutParams(0,-2,1));
    body.addView(filters);gap(body,8);
    EditText search = input(Language.t("جستجوی نام یا پروتکل"), filter, false);
    search.setSingleLine(true);
    body.addView(search);
    gap(body, 12);
    LinearLayout list = column();
    serverList = list;
    body.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
    Runnable fill = () -> { serverQuery = search.getText().toString(); fillServers(list, serverQuery); };
    fill.run();
    search.addTextChangedListener(
        new android.text.TextWatcher() {
          public void beforeTextChanged(CharSequence s, int st, int count, int after) {}

          public void onTextChanged(CharSequence s, int start, int before, int count) {
                    handler.removeCallbacks(fill);
            handler.postDelayed(fill, 180);
          }

          public void afterTextChanged(android.text.Editable e) {}
        });
  }

  void fillServers(LinearLayout list, String query) {
    if(!(list.getTag() instanceof ServerListAdapter)) {
      list.removeAllViews();serverAdapter=new ServerListAdapter(this,store.prefs.getString("serverLayout","detail"));list.setTag(serverAdapter);
      ListView virtual=new ListView(this);virtual.setDivider(null);virtual.setCacheColorHint(android.graphics.Color.TRANSPARENT);virtual.setClipToPadding(false);virtual.setItemsCanFocus(true);virtual.setAdapter(serverAdapter);
      TextView empty=text(tx("در حال آماده‌سازی فهرست…","Preparing server list…"),15,MUTED,false);empty.setGravity(Gravity.CENTER);list.addView(empty,new LinearLayout.LayoutParams(-1,-2));virtual.setEmptyView(empty);list.addView(virtual,new LinearLayout.LayoutParams(-1,0,1));
    }
    final ServerListAdapter adapter=(ServerListAdapter)list.getTag();final int generation=++serverLoadGeneration;
    final String group=serverGroup;final boolean favorites=favoritesOnly,translate=store.prefs.getBoolean("translateNames",true),english=Language.english;
    if(serverLoad!=null)serverLoad.cancel(false);
    serverLoad=io.submit(()->{
      java.util.List<Profile> found=ServerListQuery.select(store.snapshot(),group,favorites,query,translate,english);
      ui(()->{
        if(generation!=serverLoadGeneration||serverList!=list||!page.equals("servers"))return;
        ((TextView)list.getChildAt(0)).setText(tx("سروری با این فیلتر پیدا نشد؛ سرور اضافه کنید یا فیلتر را تغییر دهید","No matching server; add a profile or change the filter"));
        adapter.submit(found);
      });
    });
  }

  int serverCardBackground(boolean connected){return connected?(palette.light?0xFFE0EFE6:0xFF123A2B):CARD;}
  Profile selectedProfile(){return store.selected();}
  void selectServer(Profile p){store.select(p);if(serverAdapter!=null)serverAdapter.notifyDataSetChanged();}
  void toggleFavorite(Profile p){
    p.favorite=!p.favorite;if(favoritesOnly&&serverList!=null)fillServers(serverList,serverQuery);else if(serverAdapter!=null)serverAdapter.notifyDataSetChanged();
    io.execute(()->{try{store.save();}catch(Exception error){ui(()->toast(tx("ذخیره نشد","Could not save")));}});
  }
  void saveEditedProfile(Profile original,Profile next,Runnable success,Runnable failure){
    io.execute(()->{
      try{store.replaceProfile(original,next);
        if(original.id.equals(NexoraVpnService.connectedProfileId))NexoraVpnService.connectedProfileId=next.id;
        QuickPing.RESULTS.remove(original.id);
        ui(()->{success.run();if(page.equals("servers")&&serverList!=null)fillServers(serverList,serverQuery);toast(tx("ذخیره شد؛ تغییرات در اتصال بعدی اعمال می‌شوند","Saved; changes apply on the next connection"));});
      }catch(Exception error){ui(()->{failure.run();toast(tx("ذخیره نشد؛ ممکن است سرور حذف یا تغییر کرده باشد","Not saved; the profile may have changed or been removed"));});}
    });
  }

  TextView cardIcon(String glyph, String description, Runnable action) {
    TextView icon=text(glyph,19,MUTED,false);icon.setGravity(Gravity.CENTER);
    icon.setContentDescription(description);icon.setOnClickListener(v->action.run());return icon;
  }

  String selectedGroupName() {
    if(serverGroup.equals("all")) return tx("همه سرورها", "All servers");
    if(serverGroup.equals("manual")) return tx("دستی", "Manual");
    synchronized(store){for(JSONObject g:store.groups)if(g.optString("id").equals(serverGroup))return groupDisplayName(g);}
    return tx("همه سرورها", "All servers");
  }

  void selectServerGroup() {
    LinearLayout choices=column();choices.setPadding(dp(18),dp(12),dp(18),dp(12));
    java.util.List<String> ids=new ArrayList<>(Arrays.asList("all","manual"));
    java.util.List<String> names=new ArrayList<>(Arrays.asList(tx("همه سرورها", "All servers"),tx("دستی", "Manual")));
    synchronized(store){for(JSONObject g:store.groups){ids.add(g.optString("id"));names.add(groupDisplayName(g));}}
    ScrollView scroll=new ScrollView(this);scroll.addView(choices);
    AlertDialog dialog=new AlertDialog.Builder(this).setTitle(tx("انتخاب لیست سرورها", "Choose server list")).setView(scroll).setNegativeButton(tx("بستن", "Close"),null).create();
    for(int i=0;i<ids.size();i++){
      String id=ids.get(i);long count=store.snapshot().stream().filter(p->id.equals("all")||p.group.equals(id)).count();
      LinearLayout tile=settingsCard();TextView title=text((id.equals(serverGroup)?"✓  ":"")+names.get(i),16,INK,true);right(title);tile.addView(title);
      TextView size=text(count+tx(" سرور", " servers"),13,MUTED,false);right(size);tile.addView(size);
      if(id.equals(serverGroup)){GradientDrawable border=shape(palette.tint(.15f),18);border.setStroke(dp(2),GOLD);tile.setBackground(border);}
      tile.setOnClickListener(v->{serverGroup=id;dialog.dismiss();render();});choices.addView(tile);gap(choices,10);
    }
    dialog.show();
  }

  String countryLabel(Profile p) {
    String code=CountryNames.country(p.name);
    if(code.isEmpty())return tx("کشور نامشخص", "Unknown country");
    String flag=new String(Character.toChars(0x1F1E6+code.charAt(0)-'A'))+new String(Character.toChars(0x1F1E6+code.charAt(1)-'A'));
    return flag+" "+new Locale("",code).getDisplayCountry(Language.english || !store.prefs.getBoolean("translateNames",true)?Locale.ENGLISH:Locale.forLanguageTag("fa"));
  }

  String pingLabel(Profile p) {
    if(QuickPing.RUNNING.contains(p.id))return p.id.equals(QuickPing.currentId)?tx("در حال سنجش…", "Measuring…"):tx("در صف…", "Queued…");
    if(p.pingStatus>0)return p.pingStatus+" ms";
    return p.pingStatus==-2?tx("قالب پشتیبانی‌نشده", "Unsupported format"):p.pingStatus==-1?tx("بی‌پاسخ ↻", "Timeout ↻"):tx("پینگ ↻", "Ping ↻");
  }

  void pingProfile(Profile p) {
    startPing(Collections.singletonList(p));
  }

  void updateBestProgress() {
    if (pingStatus != null && (QuickPing.ACTIVE.get()||NexoraVpnService.searchingBest)) pingStatus.setText(QuickPing.ACTIVE.get()
        ? tx("سنجش واقعی اتصال · ", "Testing connection · ")+"\u2066"+QuickPing.completed+" / "+QuickPing.total+"\u2069"
        : NexoraVpnService.message);
    if (serverAdapter != null && page.equals("servers")) serverAdapter.notifyDataSetChanged();
  }

  void editConfig(Profile p) {configEditor=new ConfigEditorDialog(this,p);configEditor.show();}

  AlertDialog profileOptions(Profile p) {
    String[] options = {
      p.favorite ? Language.t("حذف از علاقه‌مندی‌ها") : Language.t("افزودن به علاقه‌مندی‌ها"),
      Language.t("تغییر نام"),
      Language.t("ویرایش کانفیگ"),
      tx("کپی کانفیگ", "Copy configuration"),
      Language.t("اشتراک‌گذاری لینک"),
      Language.t("نمایش QR"),
      Language.t("حذف")
    };
    return new AlertDialog.Builder(this)
        .setTitle(p.name)
        .setItems(
            options,
            (d, w) -> {
              try {
                switch (w) {
                  case 0:
                    toggleFavorite(p);
                    break;
                  case 1:
                    editText(
                        Language.t("نام سرور"),
                        p.name,
                        false,
                        s -> {
                          Profile renamed=ExternalProfiles.parseOrV2Ray(p.raw);renamed.name=s;
                          saveEditedProfile(p,renamed,()->{},()->{});
                        });
                    break;
                  case 2:
                    editConfig(p);
                    break;
                  case 3:
                    copyText(p.raw);
                    break;
                  case 4:
                    startActivity(
                        Intent.createChooser(
                            new Intent(Intent.ACTION_SEND)
                                .setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, p.raw),
                            Language.t("اشتراک‌گذاری کانفیگ")));
                    break;
                  case 5:
                    qr(p);
                    break;
                  case 6:
                    confirm(
                        Language.t("این سرور حذف شود؟"),
                        () -> {
                          try {
                            io.execute(()->{try{store.remove(p);ui(()->{if(page.equals("servers")&&serverList!=null)fillServers(serverList,serverQuery);});}catch(Exception error){ui(()->toast(tx("ذخیره نشد","Could not save")));}});
                          } catch (Exception e) {
                            toast(Language.t("ذخیره نشد"));
                          }
                        });
                    break;
                }
              } catch (Exception e) {
                toast(Language.t("تغییرات ذخیره نشد"));
              }
            })
        .show();
  }

  interface SaveText {
    void save(String s) throws Exception;
  }

  void editText(String title, String initial, boolean multiline, SaveText save) {
    EditText input = input(title, initial, multiline);
    LinearLayout box = column();
    box.setPadding(dp(20), dp(8), dp(20), dp(4));
    box.addView(input);
    AlertDialog d =
        new AlertDialog.Builder(this)
            .setTitle(title)
            .setView(box)
            .setPositiveButton(Language.t("ذخیره"), null)
            .setNegativeButton(Language.t("انصراف"), null)
            .create();
    d.setOnShowListener(
        x ->
            d.getButton(-1)
                .setOnClickListener(
                    v -> {
                      try {
                        String s = input.getText().toString().trim();
                        if (s.isEmpty() && !multiline) throw new IllegalArgumentException();
                        save.save(s);
                        d.dismiss();
                      } catch (Exception e) {
                        input.setError(Language.t("مقدار معتبر وارد کنید"));
                      }
                    }));
    d.show();
  }

  void confirm(String question, Runnable action) {
    new AlertDialog.Builder(this)
        .setMessage(question)
        .setPositiveButton(Language.t("بله"), (d, w) -> action.run())
        .setNegativeButton(Language.t("انصراف"), null)
        .show();
  }

  void qr(Profile p) {
    try {
      BitMatrix m = new MultiFormatWriter().encode(p.raw, BarcodeFormat.QR_CODE, 720, 720);
      Bitmap b = Bitmap.createBitmap(720, 720, Bitmap.Config.ARGB_8888);
      for (int y = 0; y < 720; y++)
        for (int x = 0; x < 720; x++) b.setPixel(x, y, m.get(x, y) ? 0xFF000000 : 0xFFFFFFFF);
      ImageView image = new ImageView(this);
      image.setImageBitmap(b);
      image.setAdjustViewBounds(true);
      image.setPadding(dp(24), dp(24), dp(24), dp(24));
      new AlertDialog.Builder(this)
          .setTitle(p.name)
          .setView(image)
          .setPositiveButton(Language.t("بستن"), null)
          .show();
    } catch (Exception e) {
      toast(Language.t("کانفیگ برای QR بیش از حد طولانی است؛ از اشتراک لینک استفاده کنید"));
    }
  }

  boolean translateProfileNames() { return store.prefs.getBoolean("translateNames",true); }

  String groupDisplayName(JSONObject group){return CountryNames.label(group.optString("name",tx("اشتراک بدون نام","Unnamed subscription")),translateProfileNames(),Language.english);}

  String displayName(Profile p) {
    return CountryNames.label(p.name, store.prefs.getBoolean("translateNames", true), Language.english);
  }

  void ping(boolean choose) {
    java.util.List<Profile> profiles = new ArrayList<>();
    for (Profile p : store.snapshot())
      if (!page.equals("servers") || ((serverGroup.equals("all") || p.group.equals(serverGroup)) && (!favoritesOnly || p.favorite)
          && (serverQuery.isEmpty() || (p.name + " " + displayName(p) + " " + p.protocol).toLowerCase(Locale.ROOT).contains(serverQuery.toLowerCase(Locale.ROOT))))) profiles.add(p);
    if(page.equals("servers")&&serverAdapter!=null)profiles=new ArrayList<>(serverAdapter.profiles);
    startPing(profiles);
  }

  void startPing(java.util.List<Profile> profiles) {
    if (QuickPing.ACTIVE.get() || ownsPing) { QuickPing.cancelled=true;return; }
    if (NexoraVpnService.searchingBest) { toast(tx("جستجوی سرور در حال اجراست", "Server search is running"));return; }
    if (profiles.isEmpty()) { toast(tx("ابتدا سرور اضافه کنید", "Add a server first"));return; }
    ownsPing=true;
    io.execute(()->{
      try {
        QuickPing.test(this,profiles,(done,total,p)->ui(()->{
          if(pingStatus!=null)pingStatus.setText(tx("سنجش واقعی اتصال · ","Testing connection · ")+"\u2066"+done+" / "+total+"\u2069");
          if(pingAction!=null)pingAction.setText(tx("توقف تست","Stop test"));
          if(serverAdapter!=null)serverAdapter.notifyDataSetChanged();
        }),()->!alive);
      }catch(Exception error){ui(()->toast(tx("تست پینگ اجرا نشد","Could not run ping test")));}
      finally {
        try{store.save();}catch(Exception ignored){}
        ui(()->{
          ownsPing=false;
          if(pingAction!=null)pingAction.setText(tx("تست پینگ","Ping list"));
          long success=profiles.stream().filter(p->p.pingStatus>0).count();
          if(pingStatus!=null)pingStatus.setText((QuickPing.cancelled?tx("متوقف شد · ","Stopped · "):tx("تمام شد · ","Completed · "))+"\u2066"+success+" / "+profiles.size()+"\u2069"+tx(" اتصال تأیید شد"," connections verified"));
          if(serverAdapter!=null)serverAdapter.notifyDataSetChanged();
        });
      }
    });
  }

  void runQuality(boolean choose, boolean speed) {
    if (running()) {
      toast(
          tx(
              "برای تست فهرست، ابتدا اتصال را قطع کنید؛ تست اتصال فعلی در تنظیمات است",
              "Disconnect before testing the list; use current connection test while connected"));
      return;
    }
    if (QualityTester.ACTIVE.get()) {
      QualityTester.cancelled = true;
      return;
    }
    java.util.List<Profile> profiles = new ArrayList<>();
    for (Profile p : store.snapshot())
      if (p.nativeExecutable()
          && (serverGroup.equals("all") || p.group.equals(serverGroup))
          && (!favoritesOnly || p.favorite)) profiles.add(p);
    if (profiles.isEmpty()) {
      importDialog("");
      return;
    }
    ProgressDialog progress = new ProgressDialog(this);
    progress.setTitle(tx("تست واقعی اتصال", "Real connection test"));
    progress.setMessage("0 / " + profiles.size());
    progress.setCancelable(false);
    progress.setButton(-2, tx("توقف", "Stop"), (d, w) -> QualityTester.cancelled = true);
    progress.show();
    io.execute(
        () -> {
          try {
            Profile best =
                QualityTester.test(
                    this,
                    profiles,
                    speed,
                    (done, total, p) ->
                        ui(() -> progress.setMessage(done + " / " + total + " · " + p.name)));
            ui(
                () -> {
                  progress.dismiss();
                  if (choose && best != null) store.select(best);
                  render();
                  toast(
                      best == null
                          ? tx("اتصال قابل استفاده پیدا نشد", "No working connection found")
                          : choose
                              ? tx(
                                  "بهترین اتصال تأییدشده انتخاب شد",
                                  "Best verified connection selected")
                              : tx("تست تمام شد", "Test completed"));
                });
          } catch (Throwable e) {
            ui(
                () -> {
                  progress.dismiss();
                  toast(
                      tx(
                          "تست روی این دستگاه اجرا نشد؛ موتور ARM لازم است یا اتصال دیگری فعال است",
                          "Cannot test: ARM engine required or another operation is active"));
                });
          }
        });
  }

  void bestServer() {
    if (updateRequired()) { showUpdate(); return; }
    if (QualityTester.ACTIVE.get() || QuickPing.ACTIVE.get() || ownsPing || NexoraVpnService.searchingBest) {
      toast(tx("جستجوی بهترین سرور در حال اجراست", "A server quality test is already running"));
      return;
    }
    if (store.snapshot().isEmpty()) {
      importDialog("");
      return;
    }
    Profile nativeProfile =
        store.snapshot().stream().filter(Profile::nativeExecutable).findFirst().orElse(null);
    if (nativeProfile == null) {
      toast(
          tx(
              "ابتدا کانفیگ قابل اتصال اضافه کنید",
              "Add a supported connection profile first"));
      return;
    }
    if (store.selected() == null || !store.selected().nativeExecutable()) store.select(nativeProfile);
    if (running()) {
      if (updateRequired()) { showUpdate(); return; }
      startService(new Intent(this, NexoraVpnService.class).setAction(NexoraVpnService.BEST));
      toast(tx("در حال تعویض خودکار به بهترین سرور…", "Switching to the best server…"));
      return;
    }
    pendingBest = true;
    toggleVpn();
  }

  void settings() {
    renderSettings();
  }

  static String tx(String fa, String en) {
    return Language.tr(fa, en);
  }

  void applyPalette() {
    Language.load(this);
    boolean systemLight =
        (getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
            != android.content.res.Configuration.UI_MODE_NIGHT_YES;
    palette = new Palette(store.prefs, systemLight);
    setTheme(palette.light ? ir.nexora.android.R.style.AppTheme_Light : ir.nexora.android.R.style.AppTheme);
    BG = palette.bg;
    CARD = palette.card;
    GOLD = palette.accent;
    INK = palette.ink;
    MUTED = palette.muted;
    LINE = palette.line;
    GREEN = palette.light ? 0xff287741 : 0xffa8ca8a;
    getWindow().setStatusBarColor(BG);
    getWindow().setNavigationBarColor(BG);
    getWindow()
        .getDecorView()
        .setSystemUiVisibility(
            palette.light
                ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
                : 0);
  }

  TextView actionButton(String label, Runnable action) {
    TextView t = text(label, 14, GOLD, true);
    t.setGravity(Gravity.CENTER);
    t.setPadding(dp(10), dp(10), dp(10), dp(10));
    t.setBackground(
        new RippleDrawable(
            android.content.res.ColorStateList.valueOf(palette.tint(.18f)), shape(CARD, 14), null));
    GradientDrawable actionBorder=shape(CARD,14);actionBorder.setStroke(dp(1),LINE);
    t.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(palette.tint(.18f)),actionBorder,null));
    t.setMinHeight(dp(48));
    t.setMaxLines(2);
    t.setEllipsize(android.text.TextUtils.TruncateAt.END);
    t.setFocusable(true);
    t.setOnClickListener(
        v -> {
          t.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
          action.run();
        });
    return t;
  }

  void chooseLanguage() {
    new AlertDialog.Builder(this)
        .setTitle("خوش آمدید · Welcome")
        .setMessage("زبان برنامه را انتخاب کنید\nChoose your language")
        .setPositiveButton("فارسی", (d, w) -> setLanguage("fa"))
        .setNegativeButton("English", (d, w) -> setLanguage("en"))
        .setCancelable(store.prefs.contains("language"))
        .show();
  }

  void setLanguage(String lang) {
    store.prefs.edit().putString("language", lang).apply();
    Language.load(this);
    render();
    handleIntent(getIntent());
    handler.post(()->offerBatterySetup());
  }

  String qualityText(Profile p) {
    Quality q = p == null ? null : QualityTester.RESULTS.get(p.id);
    Integer quick = p == null ? null : QuickPing.RESULTS.get(p.id);
    return p == null ? tx("تست پینگ", "Ping test") : pingLabel(p);
  }

  java.util.List<Profile> parseImports(String raw) throws Exception {
    return LinkParser.parseList(raw);
  }

  void importDialog(String initial) {
    if (initial != null && initial.trim().startsWith("nexora:")) {
      startActivity(new Intent(this, TransferActivity.class).putExtra("text", initial));
      return;
    }
    if (initial != null && !initial.trim().isEmpty()) {
      rawImportDialog(initial);
      return;
    }
    if (activeSheet != null && activeSheet.isShowing()) return;
    importCountBefore = store.snapshot().size();
    LinearLayout content = column();
    content.setPadding(dp(22), dp(18), dp(22), dp(24));
    TextView title = text(tx("افزودن اتصال", "Add a connection"), 23, INK, true);
    right(title);
    content.addView(title);
    gap(content, 6);
    TextView hint =
        text(
            tx(
                "اشتراک، کانفیگ یا فایل؛ روش دلخواهت را انتخاب کن",
                "Subscriptions, configurations or files. Choose how to import."),
            12,
            MUTED,
            false);
    right(hint);
    content.addView(hint);
    gap(content, 20);
    addImportChoice(
        content,
        "qr",
        "QR Sync · Nexora",
        tx("انتقال انتخابی بین گوشی و ویندوز", "Selected transfers between Android and Windows"),
        () -> startActivityForResult(new Intent(this, TransferActivity.class), 14));
    addImportChoice(
        content,
        "clipboard",
        tx("از کلیپ‌بورد", "From clipboard"),
        tx("تشخیص خودکار لینک و چند کانفیگ", "Detect links and multiple configurations"),
        this::clipboard);
    addImportChoice(
        content,
        "plus",
        tx("لینک اشتراک یا کانفیگ", "Subscription or configuration"),
        "VLESS · Reality · Hysteria 2 · Trojan · Shadowsocks · TUIC · DNSTT",
        () -> rawImportDialog(""));
    addImportChoice(
        content, "plus", "DNSTT",
        tx("دامنه تونل، کلید عمومی و DNS", "Tunnel domain, public key and DNS"),
        this::dnsttProfile);
    addImportChoice(
        content,
        "qr",
        tx("اسکن کد QR", "Scan QR code"),
        tx("اسکن داخل قاب اختصاصی", "Scan inside the dedicated frame"),
        this::scan);
    addImportChoice(
        content,
        "servers",
        tx("فایل کانفیگ", "Configuration file"),
        tx("فایل کانفیگ یا نسخهٔ پشتیبان","Configuration or backup file"),
        () ->
            startActivityForResult(
                new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .setType("*/*")
                    .addCategory(Intent.CATEGORY_OPENABLE),
                12));
    addImportChoice(
        content,
        "settings",
        tx("ساخت دستی V2Ray", "Manual V2Ray configuration"),
        tx("آدرس، پورت، امنیت و انتقال", "Address, port, security and transport"),
        this::manualProfile);
    addImportChoice(content, "servers", tx("فایل OpenVPN یا WireGuard", "OpenVPN or WireGuard file"),
        tx("واردکردن فایل و اتصال مستقیم در Nexora", "Import and connect directly in Nexora"),
        () -> startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE), 12));
    addImportChoice(content, "settings", "SSH",
        tx("تونل SSH با موتور داخلی Nexora", "SSH tunnel through Nexora’s built-in engine"), this::sshImportDialog);
    ScrollView sheetScroll = new ScrollView(this);
    sheetScroll.addView(content);
    Dialog d = new Dialog(this);
    activeSheet = d;
    d.setContentView(sheetScroll);
    if (d.getWindow() != null) {
      d.getWindow().setBackgroundDrawable(shape(BG, 26));
      d.getWindow().setLayout(-1, -2);
      d.getWindow().setGravity(Gravity.BOTTOM);
    }
    d.show();
    d.getWindow().setLayout(-1, -2);
    if (motionEnabled()) {
      content.setTranslationY(dp(80));
      content.setAlpha(0);
      content.animate().translationY(0).alpha(1).setDuration(280).start();
    }
  }

  void importComplete() {
    if (activeSheet != null) { activeSheet.dismiss(); activeSheet = null; }
    importCountBefore = -1;
    page = "servers"; serverGroup = "all"; serverQuery = ""; favoritesOnly = false;
    render();
  }

  void sshImportDialog() {
    LinearLayout fields=column(); fields.setPadding(dp(20),dp(12),dp(20),dp(12));
    EditText host=input(tx("آدرس سرور", "Server address"),"",false), port=input(tx("پورت", "Port"),"22",false),
        user=input(tx("نام کاربری", "Username"),"",false), password=input(tx("رمز عبور", "Password"),"",false);
    password.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
    fields.addView(host);gap(fields,8);fields.addView(port);gap(fields,8);fields.addView(user);gap(fields,8);fields.addView(password);
    AlertDialog dialog=new AlertDialog.Builder(this).setTitle(tx("ذخیره مشخصات SSH", "Save SSH credentials")).setView(fields)
        .setPositiveButton(tx("ذخیره", "Save"),null).setNegativeButton(tx("بازگشت", "Back"),null).create();
    dialog.setOnShowListener(d -> dialog.getButton(-1).setOnClickListener(v -> {
      try {
        int number=Integer.parseInt(port.getText().toString()); if(number<1 || number>65535)throw new IllegalArgumentException();
        String address=host.getText().toString().trim();
        if(address.isEmpty() || user.getText().toString().trim().isEmpty())throw new IllegalArgumentException();
        String link="ssh://"+encode(user.getText().toString())+":"+encode(password.getText().toString())+"@"+(address.contains(":")?"["+address+"]":address)+":"+number;
        store.add(Collections.singletonList(ExternalProfiles.parseOrV2Ray(link)));dialog.dismiss();importComplete();
      }catch(Exception e){host.setError(tx("آدرس، پورت و نام کاربری را بررسی کن", "Check address, port and username"));}
    }));dialog.show();
  }

  void connectionMode() {
    choice(tx("حالت اتصال", "Connection mode"), new String[]{tx("TUN / VPN · کل دستگاه", "TUN / VPN · entire device"),tx("فقط پروکسی · SOCKS5 / HTTP محلی", "Proxy only · local SOCKS5 / HTTP")}, index -> {
      store.prefs.edit().putString("connectionMode",index==0?"tun":"proxy").apply();render();if(running())toast(tx("حالت انتخاب‌شده در اتصال بعدی اعمال می‌شود","The selected mode applies on the next connection"));
    });
  }

  LinearLayout settingsCard() {
    LinearLayout c=card();GradientDrawable border=shape(CARD,16);
    border.setStroke(dp(1),palette.light ? LINE : palette.tint(.38f));c.setBackground(border);
    c.setPadding(dp(14),dp(16),dp(14),dp(16));
    c.setClipToOutline(true);c.setMinimumHeight(dp(76));return c;
  }

  void addImportChoice(LinearLayout box, String icon, String title, String sub, Runnable action) {
    LinearLayout c = settingsCard(), r = row();
    r.addView(new IconView(this, icon, GOLD), new LinearLayout.LayoutParams(dp(40), dp(42)));
    LinearLayout info = column();
    TextView name = text(title, 15, INK, true), detail = text(sub, 11, MUTED, false);
    right(name);
    right(detail);
    info.addView(name);
    info.addView(detail);
    weighted(r, info);
    c.addView(r);
    c.setOnClickListener(
        v -> {
          action.run();
        });
    box.addView(c);
    gap(box, 8);
  }

  void dnsttProfile() {
    LinearLayout form = column();
    form.setPadding(dp(22), dp(12), dp(22), dp(12));
    EditText domain = input(tx("دامنه تونل", "Tunnel domain"), "", false),
        key = input(tx("کلید عمومی ۶۴ کاراکتری", "64-character public key"), "", false),
        resolver = input(tx("آدرس DNS و پورت", "DNS IP:port"), "1.1.1.1:53", false);
    form.addView(domain); form.addView(key); form.addView(resolver);
    form.addView(text(tx("سرور DNSTT باید به SOCKS5 بدون رمز متصل باشد. انتقال TCP و DNS از TCP؛ UDP عمومی پشتیبانی نمی‌شود.",
        "Your DNSTT server must forward to a SOCKS5 service without authentication. TCP and DNS over TCP; general UDP is unavailable."), 12, MUTED, false));
    AlertDialog dialog = new AlertDialog.Builder(this).setTitle("DNSTT")
        .setView(form).setNegativeButton(tx("لغو", "Cancel"), null)
        .setPositiveButton(tx("افزودن", "Add"), null).create();
    dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
      try {
        String link = "dnstt://" + key.getText().toString().trim() + "@" + domain.getText().toString().trim()
            + "?resolver=" + java.net.URLEncoder.encode(resolver.getText().toString().trim(), "UTF-8");
        LinkParser.parse(link);
        dialog.dismiss(); rawImportDialog(link);
      } catch (Exception error) { toast(tx("دامنه، کلید عمومی یا DNS معتبر نیست", "Invalid domain, public key or DNS")); }
    }));
    dialog.show();
  }

  void manualProfile() {
    LinearLayout form = column();
    form.setPadding(dp(22), dp(8), dp(22), dp(10));
    EditText name = input(tx("نام اتصال", "Connection name"), "", false),
        host = input(tx("آدرس سرور", "Server address"), "", false),
        port = input(tx("پورت", "Port"), "443", false),
        auth = input(tx("شناسه یا رمز عبور", "UUID / Password"), "", false),
        sni = input("SNI", "", false),
        path = input(tx("مسیر یا نام سرویس", "Path / serviceName"), "/", false);
    port.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
    host.setTextDirection(View.TEXT_DIRECTION_LTR);
    auth.setTextDirection(View.TEXT_DIRECTION_LTR);
    Spinner proto = spinner(new String[] {"VLESS", "Trojan", "VMess", "Shadowsocks"}),
        security = spinner(new String[] {"tls", "none"}),
        transport = spinner(new String[] {"tcp", "ws", "grpc", "xhttp"});
    for (View v : new View[] {name, proto, host, port, auth, security, sni, transport, path}) {
      form.addView(v);
      gap(form, 8);
    }
    ScrollView scroll = new ScrollView(this);
    scroll.addView(form);
    AlertDialog d =
        new AlertDialog.Builder(this)
            .setTitle(tx("اتصال دستی", "Manual connection"))
            .setView(scroll)
            .setPositiveButton(tx(Language.t("ذخیره"), "Save"), null)
            .setNegativeButton(tx(Language.t("انصراف"), "Cancel"), null)
            .create();
    d.setOnShowListener(
        x ->
            d.getButton(-1)
                .setOnClickListener(
                    v -> {
                      try {
                        String protocol =
                            new String[] {"vless", "trojan", "vmess", "ss"}
                                [proto.getSelectedItemPosition()];
                        String address = host.getText().toString().trim();
                        int n = Integer.parseInt(port.getText().toString());
                        String raw;
                        if (protocol.equals("vmess")) {
                          JSONObject o =
                              new JSONObject()
                                  .put("v", "2")
                                  .put("ps", name.getText())
                                  .put("add", address)
                                  .put("port", n)
                                  .put("id", auth.getText())
                                  .put("net", transport.getSelectedItem())
                                  .put("tls", security.getSelectedItem().equals("tls") ? "tls" : "")
                                  .put("sni", sni.getText())
                                  .put("path", path.getText());
                          raw =
                              "vmess://"
                                  + android.util.Base64.encodeToString(
                                      o.toString().getBytes("UTF-8"), android.util.Base64.NO_WRAP);
                        } else {
                          String credential = auth.getText().toString();
                          if (protocol.equals("ss")) credential = "aes-256-gcm:" + credential;
                          raw =
                              protocol
                                  + "://"
                                  + encode(credential)
                                  + "@"
                                  + (address.contains(":") ? "[" + address + "]" : address)
                                  + ":"
                                  + n
                                  + "?security="
                                  + security.getSelectedItem()
                                  + "&type="
                                  + transport.getSelectedItem()
                                  + "&sni="
                                  + encode(sni.getText().toString())
                                  + "&path="
                                  + encode(path.getText().toString())
                                  + "&serviceName="
                                  + encode(path.getText().toString())
                                  + "#"
                                  + encode(name.getText().toString());
                        }
                        Profile profile = LinkParser.parse(raw);
                        LinkParser.outbound(profile);
                        store.add(Collections.singletonList(profile));
                        d.dismiss();
                        importComplete();
                      } catch (Exception error) {
                        host.setError(
                            tx(
                                "فیلدها و UUID یا رمز را بررسی کنید",
                                "Check fields, UUID or password"));
                      }
                    }));
    d.show();
  }

  static String encode(String value) throws Exception {
    return java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20");
  }

  Spinner spinner(String[] labels) {
    Spinner s = new Spinner(this);
    ArrayAdapter<String> a =
        new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels);
    s.setAdapter(a);
    return s;
  }

  void renderSettings() {
    header(tx(Language.t("تنظیمات"), "Settings"), tx("تنظیمات برنامه و اتصال", "App and connection preferences"));
    ScrollView scroll = new ScrollView(this);
    LinearLayout list = column();
    scroll.addView(list);
    body.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
    if (settingsCategory.isEmpty()) {
      section(list, tx("اتصال و شبکه", "Connection & network"));
      setting(list, tx("حالت اتصال", "Connection mode"), tx("VPN کامل یا فقط پروکسی", "Full VPN or proxy only"), () -> openSettings("connection"));
      setting(list, tx("مسیریابی و DNS", "Routing & DNS"), tx("برنامه‌ها، دامنه‌ها و فیلترها", "Apps, domains and filters"), () -> openSettings("routing"));
      setting(list, tx("اشتراک‌ها و فایل‌ها", "Subscriptions & files"), tx("مدیریت و تازه‌سازی اشتراک‌ها", "Manage and refresh subscriptions"), () -> openSettings("subscriptions"));
      section(list, tx("برنامه", "Application"));
      setting(list, tx("ظاهر", "Appearance"), tx("تم، رنگ و چیدمان سرورها", "Theme, accent and server layout"), () -> openSettings("appearance"));
      setting(list, tx("عمومی و زبان", "General & language"), tx("زبان و رفتار برنامه", "Language and app behavior"), () -> openSettings("general"));
      setting(list, tx("پس‌زمینه و ویجت", "Background & widget"), tx("باتری و کنترل اتصال از صفحه اصلی", "Battery and home-screen connection controls"), () -> openSettings("background"));
      setting(list, tx("به‌روزرسانی", "Updates"), BuildConfig.VERSION_NAME, () -> openSettings("updates"));
      return;
    }
    list.addView(
        actionButton(
            tx("بازگشت به دسته‌ها ←", "← All settings"),
            () -> {
              settingsCategory = settingsCategory.equals("personalization") ? "appearance" : "";
              render();
            }));
    gap(list, 10);
    switch (settingsCategory) {
      case "general":
        section(list, tx("عمومی", "General"));
        languageCards(list);
        toggle(list, tx("ترجمه نام کانفیگ‌ها", "Translate profile names"),
            tx("ترجمه نمایشی نام کشور و عبارت‌های رایج؛ لینک اصلی تغییر نمی‌کند", "Translate countries and common labels for display; original links stay intact"), "translateNames");

        toggle(
            list,
            tx("اتصال هنگام بازشدن برنامه", "Connect when the app opens"),
            tx(
                "پس از انتخاب زبان و وجود کانفیگ؛ نیازمند مجوز VPN",
                "Requires a saved profile and Android VPN permission"),
            "connectOnOpen");
        toggle(
            list,
            tx("پرسش پیش از قطع اتصال", "Confirm disconnect"),
            tx("جلوگیری از لمس ناخواسته", "Prevent accidental disconnects"),
            "confirmDisconnect");
        break;
      case "personalization":
        personalizationSettings(list);
        break;
      case "appearance":
        appearanceSettings(list);
        break;
      case "connection":
        setting(list, tx("حالت اتصال", "Connection mode"),
            store.prefs.getString("connectionMode", "tun").equals("proxy")
                ? tx("فقط پروکسی · SOCKS5 / HTTP", "Proxy only · SOCKS5 / HTTP")
                : tx("TUN / VPN · ترافیک کل دستگاه", "TUN / VPN · device traffic"), this::connectionMode);
        setting(list, tx("پورت‌های پروکسی", "Proxy ports"), "SOCKS5 / HTTP", () -> openSettings("ports"));
        setting(list, tx("تنظیمات پیشنهادی", "Recommended settings"),
            tx("آماده استفاده؛ نیازی به تغییر نیست", "Ready to use with the standard defaults"),
            () -> { store.prefs.edit().putString("dns","1.1.1.1").putString("dnsStrategy","UseIPv4")
                .putBoolean("fragmentTls",false).putBoolean("lan",false).putInt("socksPort",10808)
                .putInt("httpPort",10809).putBoolean("speedFirst",false).apply();render(); });
        setting(list,tx("تست پینگ", "Ping test"),tx("تأخیر HTTPS از داخل کانفیگ؛ بدون قطع اتصال فعال", "HTTPS through each profile; keeps the active connection"),()->ping(false));
        section(list, tx("تنظیمات اتصال", "Connection settings"));
        toggle(
            list,
            tx("Fragment کردن TLS ClientHello", "Fragment TLS ClientHello"),
            tx(
                "برای VLESS، VMess و Trojan سازگار؛ ممکن است سرعت را کم کند و دورزدن فیلتر را تضمین نمی‌کند",
                "For compatible VLESS, VMess and Trojan profiles; may reduce speed and does not guarantee DPI bypass"),
            "fragmentTls");
        setting(
            list,
            tx("بهترین سرور و اتصال", "Find best server & connect"),
            tx(
                "پینگ گروهی، سپس اتصال از کمترین پینگ؛ با تلاش خودکار برای سرور بعدی",
                "Rank verified latency, connect, and retry the next server on failure"),
            this::bestServer);
        break;
      case "routing":
        setting(list, "DNS", store.prefs.getString("dns", "1.1.1.1"), () -> openSettings("dns"));
        setting(list, tx("فیلتر دامنه‌ها", "Domain filters"), tx("تبلیغات و محتوای بزرگسال", "Ads and adult domains"), () -> openSettings("blocking"));
        section(list, tx("تقسیم تونل", "Split tunneling"));
        toggle(
            list,
            tx("سایت‌های ایران مستقیم باز شوند", "Route Iranian destinations directly"),
            tx("دامنه‌های ir و IPهای ایران", ".ir domains and Iranian IP addresses"),
            "iran");
        setting(
            list,
            tx(Language.t("برنامه‌های خارج از VPN"), "Apps outside VPN"),
            store.prefs.getStringSet("excludedApps", Collections.emptySet()).size()
                + tx(" برنامه", " apps"),
            this::apps);
        setting(
            list,
            tx("سایت‌های خارج از VPN", "Domains outside VPN"),
            tx("دامنه یا لینک سایت را وارد کنید", "Paste a domain or website link"),
            () ->
                editText(
                    tx("دامنه‌ها", "Domains"),
                    store.prefs.getString("bypass", ""),
                    true,
                    value -> {
                      store.prefs.edit().putString("bypass", DomainInput.normalize(value)).apply();
                      render();
                    }));
        setting(
            list,
            tx("جلوگیری از اینترنت بدون VPN", "Block internet without VPN"),
            tx(
                "با قطع VPN، اینترنت هم قطع می‌شود. فعال‌سازی در تنظیمات VPN اندروید.",
                "Stops internet access when VPN disconnects. Enable in Android VPN settings."),
            () -> startActivity(new Intent(Settings.ACTION_VPN_SETTINGS)));
        break;
      case "blocking":
        section(list, tx("فیلتر دامنه در تونل", "Domain filtering inside the tunnel"));
        toggle(
            list,
            tx("مسدودسازی تبلیغات", "Block advertising"),
            tx(
                "بر اساس فهرست دامنه‌ها؛ تضمین حذف همه تبلیغات نیست",
                "Domain lists; some ads may remain"),
            "ads");
        toggle(
            list,
            tx("مسدودسازی محتوای بزرگسال", "Block adult domains"),
            tx("جلوگیری از بازشدن سایت‌های بزرگسال", "Prevent access to adult websites"),
            "adult");
        break;
      case "dns":
        section(list, "DNS");
        setting(
            list,
            tx("DNS تونل", "Tunnel DNS"),
            store.prefs.getString("dns", "1.1.1.1"),
            () ->
                editText(
                    "DNS",
                    store.prefs.getString("dns", "1.1.1.1"),
                    false,
                    value -> {
                      store.prefs.edit().putString("dns", ConnectionSettings.dns(value)).apply();
                      render();
                    }));
        setting(
            list,
            tx("نوع پاسخ DNS", "DNS query strategy"),
            dnsStrategyLabel(),
            () ->
                choice(
                    "DNS",
                    new String[] {"IPv4", "IPv6", "IPv4 + IPv6"},
                    w -> {
                      store
                          .prefs
                          .edit()
                          .putString("dnsStrategy", new String[] {"UseIPv4", "UseIPv6", "UseIP"}[w])
                          .apply();
                      render();
                    }));
        break;
      case "subscriptions":
        section(list, tx(Language.t("اشتراک‌ها"), "Subscriptions"));
        setting(
            list,
            tx("مدیریت اشتراک‌ها", "Manage subscriptions"),
            tx("نام، به‌روزرسانی و حذف", "Rename, update and remove"),
            this::groups);
        setting(
            list,
            tx("افزودن اتصال", "Add connection"),
            tx("کد QR، کلیپ‌بورد و فایل کانفیگ", "QR code, clipboard and profile files"),
            () -> importDialog(""));
        toggle(
            list,
            tx("به‌روزرسانی خودکار اشتراک", "Automatic subscription refresh"),
            tx("در پس‌زمینه و هنگام بازشدن برنامه؛ با اینترنت فعال", "In the background and on app open, when online"),
            "autoSubscriptions");
        setting(
            list,
            tx("بازه تازه‌سازی", "Refresh interval"),
            store.prefs.getInt("subscriptionHours", 6) + tx(" ساعت", " hours"),
            () ->
                choice(
                    tx("بازه تازه‌سازی", "Refresh interval"),
                    new String[] {tx("۱ ساعت", "1 hour"), tx("۶ ساعت", "6 hours"), tx("۱۲ ساعت", "12 hours"), tx("۲۴ ساعت", "24 hours")},
                    w -> {
                      store
                          .prefs
                          .edit()
                          .putInt("subscriptionHours", new int[] {1, 6, 12, 24}[w])
                          .apply();
                      SubscriptionRefreshJob.schedule(this);
                      render();
                    }));
        break;
      case "background":
        section(list, tx("پس‌زمینه", "Background"));
        setting(
            list,
            tx("باتری بدون محدودیت", "Unrestricted battery"),
            tx(
                "برای حفظ اتصال هنگام خاموش‌بودن صفحه",
                "Keep the connection active while the screen is off"),
            this::batterySettings);
        setting(list, tx("ویجت اتصال", "Connection widget"),
            tx("ویجت Nexora را از صفحه اصلی اضافه کنید؛ اتصال، قطع و خطا را نشان می‌دهد", "Add the Nexora home-screen widget for connection controls and status"),
            () -> { if (Build.VERSION.SDK_INT >= 26) {
              android.appwidget.AppWidgetManager manager = android.appwidget.AppWidgetManager.getInstance(this);
              manager.requestPinAppWidget(new ComponentName(this, ir.nexora.android.vpn.ConnectionWidget.class), null, null);
            } else toast(tx("ویجت را از صفحه اصلی گوشی اضافه کن", "Add the widget from your home screen")); });
        break;
      case "ports":
        section(list, tx("پروکسی محلی", "Local proxy"));
        setting(
            list,
            "SOCKS5",
            String.valueOf(store.prefs.getInt("socksPort", 10808)),
            () -> portSetting("socksPort", 10808));
        setting(
            list,
            "HTTP",
            String.valueOf(store.prefs.getInt("httpPort", 10809)),
            () -> portSetting("httpPort", 10809));
        toggle(
            list,
            tx("اشتراک روی شبکه محلی", "Share on local network"),
            tx(
                "دستگاه‌های همین شبکه می‌توانند بدون رمز از پروکسی استفاده کنند؛ فقط شبکه مطمئن",
                "Devices on this LAN can use the proxy without a password. Use a trusted network."),
            "lan");
        break;
      case "updates":
        section(list, tx(Language.t("به‌روزرسانی"), "Updates"));
        if(pendingApk!=null && pendingApk.isFile()) setting(list,tx("نصب به‌روزرسانی دریافت‌شده", "Install downloaded update"),tx("با تأیید نصب‌کننده اندروید", "Confirm with the Android installer"),this::installUpdate);
        setting(
            list,
            tx("بررسی نسخه جدید", "Check for updates"),
            BuildConfig.VERSION_NAME,
            () -> checkUpdates(true));
        break;
    }
    if(!Arrays.asList("connection","routing","blocking","dns","ports").contains(settingsCategory))return;
    TextView foot =
        text(
            tx(
                "تنظیمات اتصال در اتصال بعدی اعمال می‌شوند.",
                "Connection settings apply on the next connection."),
            11,
            MUTED,
            false);
    foot.setPadding(0, dp(20), 0, dp(20));
    list.addView(foot);
  }

  void openSettings(String category) {
    settingsCategory = category;
    render();
  }

  interface Pick {
    void selected(int index);
  }

  void choice(String title, String[] labels, Pick picked) {
    new AlertDialog.Builder(this)
        .setTitle(title)
        .setItems(labels, (d, w) -> picked.selected(w))
        .setNegativeButton(tx(Language.t("انصراف"), "Cancel"), null)
        .show();
  }

  void portSetting(String key, int fallback) {
    editText(
        key,
        String.valueOf(store.prefs.getInt(key, fallback)),
        false,
        v -> {
          int n = Integer.parseInt(v);
          if (n == DnsttConfig.PORT || n < 1024
              || n > 65535
              || n
                  == store.prefs.getInt(
                      key.equals("socksPort") ? "httpPort" : "socksPort",
                      key.equals("socksPort") ? 10809 : 10808))
            throw new IllegalArgumentException();
          store.prefs.edit().putInt(key, n).apply();
          render();
        });
  }

  void appearanceSettings(LinearLayout list) {
    section(
        list,
        tx("پوسته برنامه", "App theme"));
    for (int i = 0; i < Palette.KEYS.length; i += 2) {
      LinearLayout r = row();
      for (int j = i; j < Math.min(i + 2, Palette.KEYS.length); j++) {
        final int index = j;
        LinearLayout sw = settingsCard();
        PreviewView mark = new PreviewView(this, j, "theme");
        sw.addView(mark, new LinearLayout.LayoutParams(-1, dp(100)));
        if (Palette.KEYS[j].equals(store.prefs.getString("theme", "original"))) {
          GradientDrawable selected = shape(palette.tint(.13f), 20); selected.setStroke(dp(2), GOLD); sw.setBackground(selected);
        }
        TextView name =
            text(
                (Palette.KEYS[j].equals(store.prefs.getString("theme", "original")) ? "✓ " : "")
                    + (Language.english ? Palette.EN[j] : Palette.FA[j]),
                12,
                INK,
                true);
        name.setGravity(Gravity.CENTER);
        sw.addView(name);
        sw.setOnClickListener(v -> { store.prefs.edit().putString("theme", Palette.KEYS[index]).remove("accent").apply(); render(); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        r.addView(sw, lp);
      }
      list.addView(r);
    }
    section(list, tx("چیدمان سرورها", "Server layout"));
    layoutCards(list);
    setting(list,tx("شخصی‌سازی و قالب من", "Personalization & my preset"),
        tx("شکل دکمه، فاصله‌ها، گوشه‌ها و ذخیره قالب", "Button shape, spacing, corners and saved appearance"),
        () -> openSettings("personalization"));
    TextView hint = text(tx("رنگ تأکیدی روی دکمه اتصال، انتخاب سرور و نمودارها اعمال می‌شود.", "The accent colors the connect button, selected server and charts."), 14, MUTED, false); right(hint); list.addView(hint);
    setting(
        list,
        tx("حالت روشن و تاریک", "Light & dark mode"),
        appearanceModeLabel(),
        () ->
            choice(
                tx("حالت نمایش", "Appearance mode"),
                new String[] {
                  tx("طبق پوسته", "Theme default"),
                  tx("تاریک", "Dark"),
                  tx("روشن", "Light"),
                  tx("طبق سیستم", "System")
                },
                w -> {
                  store
                      .prefs
                      .edit()
                      .putString(
                          "appearanceMode", new String[] {"theme", "dark", "light", "system"}[w])
                      .apply();
                  render();
                }));
    setting(
        list,
        tx("رنگ دلخواه", "Custom accent"),
        store.prefs.getString("accent", tx("رنگ پوسته", "Theme accent")),
        () ->
            editText(
                tx("کد رنگ؛ مثال #22D3EE", "Color code, e.g. #22D3EE"),
                store.prefs.getString("accent", "#FFB52E"),
                false,
                v -> {
                  if (!v.matches("#[A-Fa-f0-9]{6}")) throw new IllegalArgumentException();
                  store.prefs.edit().putString("accent", v).apply();
                  render();
                }));
  }

  void personalizationSettings(LinearLayout list) {
    setting(
        list,
        tx("بازگشت به رنگ پوسته", "Reset accent"),
        tx("حذف رنگ سفارشی", "Remove custom accent"),
        () -> {
          store.prefs.edit().remove("accent").apply();
          render();
        });
    setting(
        list,
        tx("شکل دکمه اتصال", "Connection button shape"),
        buttonShapeLabel(),
        () ->
            choice(
                tx("شکل دکمه", "Button shape"),
                new String[] {
                  tx("دایره", "Circle"),
                  tx("چهارگوش گرد", "Rounded square"),
                  tx("شش‌ضلعی", "Hexagon"),
                  tx("سپر", "Shield")
                },
                w -> {
                  store
                      .prefs
                      .edit()
                      .putString(
                          "buttonShape", new String[] {"circle", "rounded", "hexagon", "shield"}[w])
                      .apply();
                  render();
                }));
    setting(
        list,
        tx("اندازه دکمه اتصال", "Connection button size"),
        store.prefs.getInt("buttonSize", 238) + " dp",
        () ->
            choice(
                tx("اندازه", "Size"),
                new String[] {tx("کوچک", "Small"), tx("متوسط", "Medium"), tx("بزرگ", "Large")},
                w -> {
                  store.prefs.edit().putInt("buttonSize", new int[] {166, 200, 238}[w]).apply();
                  render();
                }));
    setting(
        list,
        tx("گوشه‌ها", "Corner roundness"),
        tx("قابل تغییر برای همه پوسته‌ها", "Applies across themes"),
        () ->
            choice(
                tx("گوشه‌ها", "Roundness"),
                new String[] {
                  tx("صاف", "Square"), tx("معمولی", "Standard"), tx("گردتر", "Rounded")
                },
                w -> {
                  store.prefs.edit().putFloat("roundness", new float[] {0, .65f, 1.2f}[w]).apply();
                  render();
                }));
    setting(
        list,
        tx("فاصله اجزا", "Spacing"),
        tx("فشرده، معمولی یا آزاد", "Compact, standard or spacious"),
        () ->
            choice(
                tx("فاصله‌ها", "Spacing"),
                new String[] {
                  tx("فشرده", "Compact"), tx("معمولی", "Standard"), tx("آزاد", "Spacious")
                },
                w -> {
                  store.prefs.edit().putFloat("density", new float[] {.8f, 1, 1.2f}[w]).apply();
                  render();
                }));
    setting(
        list,
        tx("ذخیره قالب من", "Save my preset"),
        tx("پوسته و تنظیمات ظاهری با یک نام", "Save appearance with a name"),
        () ->
            editText(
                tx("نام قالب", "Preset name"),
                "",
                false,
                name -> {
                  JSONObject o = new JSONObject();
                  for (String key :
                      new String[] {"theme", "appearanceMode", "accent", "buttonShape"})
                    o.put(key, store.prefs.getString(key, ""));
                  o.put("buttonSize", store.prefs.getInt("buttonSize", 238))
                      .put("roundness", store.prefs.getFloat("roundness", 1))
                      .put("density", store.prefs.getFloat("density", 1));
                  store
                      .prefs
                      .edit()
                      .putString("presetName", name)
                      .putString("preset", o.toString())
                      .apply();
                  render();
                }));
    if (store.prefs.contains("preset"))
      setting(
          list,
          tx("بارگذاری قالب من", "Load my preset"),
          store.prefs.getString("presetName", ""),
          () -> {
            try {
              JSONObject o = new JSONObject(store.prefs.getString("preset", "{}"));
              android.content.SharedPreferences.Editor e = store.prefs.edit();
              for (String key : new String[] {"theme", "appearanceMode", "accent", "buttonShape"})
                e.putString(key, o.optString(key));
              e.putInt("buttonSize", o.optInt("buttonSize", 238))
                  .putFloat("roundness", (float) o.optDouble("roundness", 1))
                  .putFloat("density", (float) o.optDouble("density", 1))
                  .apply();
              render();
            } catch (Exception ex) {
              toast(tx("قالب خوانده نشد", "Cannot read preset"));
            }
          });

  }

  String buttonShapeLabel() {
    switch(store.prefs.getString("buttonShape","circle")){
      case "rounded": return tx("چهارگوش گرد","Rounded square");
      case "hexagon": return tx("شش‌ضلعی","Hexagon");
      case "shield": return tx("سپر","Shield");
      default: return tx("دایره","Circle");
    }
  }

  String dnsStrategyLabel() {
    String key=store.prefs.getString("dnsStrategy","UseIPv4");
    return key.equals("UseIPv4") ? tx("فقط IPv4", "IPv4 only") : key.equals("UseIPv6") ? tx("فقط IPv6", "IPv6 only") : "IPv4 + IPv6";
  }

  String appearanceModeLabel() {
    switch (store.prefs.getString("appearanceMode", "theme")) {
      case "dark": return tx("تاریک", "Dark");
      case "light": return tx("روشن", "Light");
      case "system": return tx("طبق سیستم", "System");
      default: return tx("طبق پوسته", "Theme default");
    }
  }

  void previewTheme(int index) {
    String old = store.prefs.getString("theme", "original");
    store.prefs.edit().putString("theme", Palette.KEYS[index]).apply();
    render();
    new AlertDialog.Builder(this)
        .setTitle(tx("پیش‌نمایش پوسته", "Theme preview"))
        .setMessage(tx("این پوسته ذخیره شود؟", "Keep this theme?"))
        .setPositiveButton(tx("اعمال", "Apply"), (d, w) -> {})
        .setNegativeButton(
            tx("برگشت", "Revert"),
            (d, w) -> {
              store.prefs.edit().putString("theme", old).apply();
              render();
            })
        .setOnCancelListener(
            d -> {
              store.prefs.edit().putString("theme", old).apply();
              render();
            })
        .show();
  }

  void batterySettings() {
    try {
      PowerManager power=getSystemService(PowerManager.class);
      if(power!=null&&!power.isIgnoringBatteryOptimizations(getPackageName())){
        startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,android.net.Uri.parse("package:"+getPackageName())));return;
      }
      startActivity(
          new Intent(
              Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
              android.net.Uri.parse("package:" + getPackageName())));
      toast(tx("در باتری، حالت بدون محدودیت را انتخاب کن", "In Battery, select Unrestricted"));
    } catch (Exception e) {
      startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
    }
  }

  void notificationSettings() {
    Intent i =
        Build.VERSION.SDK_INT >= 26
            ? new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())
            : new Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                android.net.Uri.parse("package:" + getPackageName()));
    startActivity(i);
  }

  boolean offerBatterySetup(){
    if(store.prefs.getBoolean("batteryPromptShown",false)||updateRequired())return false;
    PowerManager power=getSystemService(PowerManager.class);
    if(power!=null&&power.isIgnoringBatteryOptimizations(getPackageName()))return false;
    store.prefs.edit().putBoolean("batteryPromptShown",true).apply();
    new AlertDialog.Builder(this).setTitle(tx("جلوگیری از قطع اتصال","Keep the connection active"))
        .setMessage(tx("برای قطع‌نشدن VPN با خاموش‌شدن صفحه، محدودیت باتری Nexora را بردارید. در تنظیمات باتری گوشی حالت «بدون محدودیت / Unrestricted» را انتخاب کنید.","Allow Nexora to run without battery restrictions so the VPN can stay connected when the screen turns off. Select Unrestricted in your phone's battery settings."))
        .setPositiveButton(tx("تنظیم باتری","Battery settings"),(d,w)->batterySettings())
        .setNegativeButton(tx("بعداً","Later"),null).show();return true;
  }

  void testCurrent() {
    if (!NexoraVpnService.phase.equals("connected")) {
      toast(tx("ابتدا به یک سرور وصل شوید", "Connect to a server first"));
      return;
    }
    toast(tx("در حال سنجش اتصال فعلی…", "Measuring the current connection…"));
    io.execute(
        () -> {
          try {
            QualityTester.cancelled = false;
            Quality q =
                QualityTester.measure(
                    new Proxy(
                        Proxy.Type.HTTP,
                        new InetSocketAddress("127.0.0.1", store.prefs.getInt("httpPort", 10809))),
                    true);
            Profile p = store.selected();
            if (p != null) QualityTester.RESULTS.put(p.id, q);
            ui(
                () ->
                    new AlertDialog.Builder(this)
                        .setTitle(tx("کیفیت اتصال فعلی", "Current connection quality"))
                        .setMessage(
                            q.latency > 0
                                ? "HTTPS: "
                                    + q.latency
                                    + " ms\n"
                                    + tx("نوسان: ", "Variation: ")
                                    + q.jitter
                                    + " ms\n"
                                    + tx("خطای درخواست: ", "Failed requests: ")
                                    + q.loss
                                    + "%\n"
                                    + tx("سرعت دانلود: ", "Download: ")
                                    + (q.mbps > 0
                                        ? String.format(Locale.US, "%.2f Mbps", q.mbps)
                                        : tx("قابل اندازه‌گیری نبود", "Unavailable"))
                                : tx("پاسخ معتبر دریافت نشد", "No valid response received"))
                        .setPositiveButton("OK", null)
                        .show());
          } catch (Exception e) {
            ui(() -> toast(tx("تست ناموفق بود", "Test failed")));
          }
        });
  }

  private UpdatePolicy updatePolicy;
  private File pendingApk;
  private boolean downloadingUpdate, checkingUpdate;
  private AlertDialog updateDialog;

  void downloadUpdate() { downloadUpdate(false); }

  void downloadUpdate(boolean allowFull) {
    if(updatePolicy==null || downloadingUpdate)return;
    downloadingUpdate=true;
    UpdatePolicy policy=updatePolicy;
    ProgressDialog dialog=new ProgressDialog(this);
    dialog.setTitle(tx("دریافت به‌روزرسانی", "Downloading update"));
    dialog.setMessage(tx("در حال دریافت تغییرات…", "Downloading changes…"));
    dialog.setCancelable(false);dialog.show();
    io.execute(()->{
      try {
        File apk=ApkUpdate.download(this,policy,new ApkUpdate.Progress() {
          String label=tx("دریافت تغییرات", "Downloading changes");
          public void stage(String stage) {
            label=stage.equals("applying") ? tx("آماده‌سازی و بررسی به‌روزرسانی…", "Preparing and verifying update…")
                : stage.equals("full") ? tx("دریافت فایل کامل", "Downloading full app") : tx("دریافت تغییرات", "Downloading changes");
            String message=label; ui(()->dialog.setMessage(message));
          }
          public void changed(long bytes,long total) {
            String message=label+"\n"+MainActivity.bytes(bytes)+(total>0?" / "+MainActivity.bytes(total):"");
            ui(()->dialog.setMessage(message));
          }
        },allowFull);
        ui(()->{dialog.dismiss();downloadingUpdate=false;pendingApk=apk;installUpdate();});
      } catch(Exception error) {
        ui(()->{
          dialog.dismiss();downloadingUpdate=false;
          if ("FULL_DOWNLOAD_REQUIRED".equals(error.getMessage())) {
            new AlertDialog.Builder(this).setTitle(tx("بسته تغییرات قابل استفاده نیست", "Changes package unavailable"))
                .setMessage(tx("دریافت کم‌حجم برای نسخه نصب‌شده تأیید نشد. فایل کامل برنامه فقط با انتخاب شما دانلود می‌شود.", "A small update could not be verified for this installed version. Download the complete app only if you choose."))
                .setPositiveButton(tx("دریافت فایل کامل", "Download full app"),(d,w)->downloadUpdate(true))
                .setNegativeButton(tx("تلاش دوباره", "Retry changes"),(d,w)->downloadUpdate(false)).show();
          } else toast(tx("دریافت یا تأیید به‌روزرسانی ناموفق بود؛ دوباره تلاش کنید", "Update download or verification failed; please retry"));
        });
      }
    });
  }

  void installUpdate() {
    installUpdate(false);
  }

  void installUpdate(boolean retrySession) {
    if(pendingApk==null || !pendingApk.isFile())return;
    android.content.SharedPreferences installation=getSharedPreferences(UpdateInstaller.PREFS,MODE_PRIVATE);
    if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED&&!installation.getBoolean("notificationAsked",false)){
      installation.edit().putBoolean("notificationAsked",true).apply();requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},208);return;
    }
    if(Build.VERSION.SDK_INT>=26 && !getPackageManager().canRequestPackageInstalls()) {
      new AlertDialog.Builder(this).setTitle(tx("اجازه نصب به‌روزرسانی", "Allow app updates"))
        .setMessage(tx("اجازه نصب برای Nexora را فعال کنید؛ با بازگشت به برنامه، به‌روزرسانی ادامه پیدا می‌کند.", "Allow Nexora to install updates; the update continues when you return."))
        .setPositiveButton(tx("تنظیمات", "Settings"),(d,w)->startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,android.net.Uri.parse("package:"+getPackageName())),30))
        .setNegativeButton(tx("بعداً", "Later"),null).show();return;
    }
    File apk=pendingApk;UpdatePolicy policy=updatePolicy;
    String previousFailure=UpdateInstaller.lastFailure(this);
    if(!retrySession && policy!=null && !previousFailure.isEmpty() && installation.getInt("targetVersion",0)==policy.latest){
      showInstallerFallback(apk,policy,previousFailure);return;
    }
    ProgressDialog applying=new ProgressDialog(this);applying.setMessage(tx("در حال اعمال به‌روزرسانی…","Applying update…"));applying.setCancelable(false);applying.show();
    io.execute(()->{try{UpdateInstaller.install(this,apk,policy);ui(applying::dismiss);}catch(Exception error){ui(()->{applying.dismiss();
      showInstallerFallback(apk,policy,"");
    });}});
  }

  void showInstallerFallback(File apk,UpdatePolicy policy,String reason){
    new AlertDialog.Builder(this).setTitle(tx("نصب به‌روزرسانی انجام نشد","Update was not installed"))
        .setMessage(tx("فایل تأییدشده حفظ شده است. می‌توانید آن را با نصب‌کنندهٔ خود اندروید دوباره باز کنید.","The verified file is kept. You can reopen it with Android's package installer.")+(reason.isEmpty()?"":"\n\n"+tx("پاسخ اندروید: ","Android response: ")+reason))
        .setPositiveButton(tx("بازکردن نصب‌کنندهٔ اندروید","Open Android installer"),(d,w)->{
          try{UpdateInstaller.installWithSystem(this,apk,policy);}catch(Exception fallback){toast(tx("بازکردن نصب‌کننده ممکن نشد","Could not open the Android installer"));}
        }).setNegativeButton(tx("تلاش دوباره","Retry"),(d,w)->installUpdate(true)).setNeutralButton(tx("بعداً","Later"),null).show();
  }

  @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] grants){
    super.onRequestPermissionsResult(request,permissions,grants);if(request==208)installUpdate();if(request==213)startVpn();
  }

  void checkUpdates(boolean manual) {
    if (checkingUpdate || downloadingUpdate) return;
    checkingUpdate = true;
    io.execute(
        () -> {
          try {
            UpdatePolicy policy = UpdatePolicy.fetch();
            UpdateGate.remember(this,policy);
            File cached = ApkUpdate.cached(this,policy);
            ui(
                () -> {
                  checkingUpdate = false; updatePolicy = policy; pendingApk = cached;
                  if (updateRequired()) render();
                  else if (policy.latest > BuildConfig.VERSION_CODE) showUpdate();
                  else if (manual) toast(tx("نسخه جدیدتری موجود نیست", "You're up to date"));
                });
          } catch (Exception e) {
            ui(() -> checkingUpdate = false);
            if (manual)
              ui(
                  () ->
                      toast(
                          tx(
                              "بررسی به‌روزرسانی ممکن نشد؛ دوباره تلاش کنید",
                              "Could not check for updates; please retry")));
          }
        });
  }

  boolean updateRequired() {
    return UpdateGate.required(this);
  }

  private boolean updateGateVisible;
  void renderUpdateGate() {
    if (activeSheet != null) activeSheet.dismiss();
    if (updateDialog != null) updateDialog.dismiss();
    power=null;stateLabel=null;detailLabel=null;trafficLabel=null;
    if (!updateGateVisible) {
      updateGateVisible=true;
      QuickPing.cancelled = true;
      startService(new Intent(this,NexoraVpnService.class).setAction(NexoraVpnService.STOP));
    }
    LinearLayout gate=column();gate.setBackgroundColor(BG);gate.setGravity(Gravity.CENTER);
    gate.setPadding(dp(28),dp(36),dp(28),dp(36));gate.setFitsSystemWindows(true);
    TextView title=text(tx("به‌روزرسانی الزامی است","Update required"),25,GOLD,true);title.setGravity(Gravity.CENTER);gate.addView(title);
    TextView message=text(tx("تا نصب نسخهٔ جدید، استفاده از برنامه و اتصال غیرفعال است. لغو دانلود یا نصب، این محدودیت را برنمی‌دارد.","The app and connection remain unavailable until the new version is installed. Canceling the download or installation does not unlock the app."),16,INK,false);
    message.setGravity(Gravity.CENTER);message.setPadding(0,dp(22),0,dp(22));gate.addView(message);
    TextView scanNote=text(tx("اندروید یا Google Play Protect ممکن است تأیید یا اسکن فایل را درخواست کند. تا پایان نصب، این صفحه فعال می‌ماند.","Android or Google Play Protect may request confirmation or a file scan. This screen remains active until installation completes."),13,MUTED,false);
    scanNote.setGravity(Gravity.CENTER);gate.addView(scanNote);
    boolean cached=pendingApk!=null&&pendingApk.isFile();
    Button update=new Button(this);update.setText(downloadingUpdate?tx("در حال دریافت…","Downloading…"):cached?tx("نصب نسخه دریافت‌شده","Install downloaded update"):tx("دریافت و نصب","Download and install"));
    update.setEnabled(!downloadingUpdate&&updatePolicy!=null);update.setOnClickListener(v->{if(pendingApk!=null&&pendingApk.isFile())installUpdate();else downloadUpdate();});gate.addView(update,new LinearLayout.LayoutParams(-1,-2));
    Button retry=new Button(this);retry.setText(tx("بررسی دوباره","Check again"));retry.setOnClickListener(v->checkUpdates(true));gate.addView(retry,new LinearLayout.LayoutParams(-1,-2));
    Button close=new Button(this);close.setText(tx("بستن برنامه","Close app"));close.setOnClickListener(v->finish());gate.addView(close,new LinearLayout.LayoutParams(-1,-2));
    setContentView(gate);
  }

  void showUpdate() {
    if (updateRequired()) { render(); return; }
    if (updatePolicy == null || downloadingUpdate || (updateDialog != null && updateDialog.isShowing())) return;
    UpdatePolicy.Delta delta = updatePolicy.deltaFor(BuildConfig.VERSION_CODE);
    boolean cached = pendingApk != null && pendingApk.isFile();
    String size = delta != null && delta.size > 0 ? "\n" + tx("حجم تغییرات: ", "Changes: ") + bytes(delta.size) : "";
    updateDialog = new AlertDialog.Builder(this)
        .setTitle(updateRequired() ? tx("به‌روزرسانی الزامی است", "Update required") : tx("نسخه جدید در دسترس است", "New version available"))
        .setMessage(tx(updatePolicy.notesFa, updatePolicy.notesEn) + size + (cached ? "\n" + tx("فایل دریافت‌شده آماده نصب است", "Downloaded update is ready to install") : ""))
        .setCancelable(!updateRequired())
        .setPositiveButton(
            cached ? tx("نصب نسخه دریافت‌شده", "Install downloaded update") : tx("دریافت و نصب", "Download and install"),
            (d, w) -> { if (cached) installUpdate(); else downloadUpdate(); })
        .setNegativeButton(
            updateRequired() ? tx("بستن برنامه", "Close app") : tx("بعداً", "Later"),
            (d, w) -> {
              if (updateRequired()) finish();
            })
        .show();
  }

  void refreshDueSubscriptions() {
    java.util.List<JSONObject> groups;
    synchronized (store) {
      groups = new ArrayList<>(store.groups);
    }
    long age = store.prefs.getInt("subscriptionHours", 6) * 3600000L;
    for (JSONObject group : groups)
      if (!group.optString("url").isEmpty() && System.currentTimeMillis() - group.optLong("updated") >= age) refreshGroup(group);
  }

  void section(LinearLayout l, String name) {
    TextView t = text(name, 13, GOLD, true);
    right(t);
    t.setPadding(dp(4), dp(16), dp(4), dp(10));
    l.addView(t);
  }

  void setting(LinearLayout l, String name, String sub, Runnable click) {
    LinearLayout c = settingsCard(), row = row();
    IconView arrow = new IconView(this, "back", MUTED);
    row.addView(arrow, new LinearLayout.LayoutParams(dp(30), dp(32)));
    LinearLayout info = column();
    TextView t = text(name, 16, INK, true);
    right(t);
    info.addView(t);
    TextView s = text(sub, 13, MUTED, false);
    right(s);
    info.addView(s);
    weighted(row, info);
    c.addView(row);
    c.setOnClickListener(v -> click.run());
    l.addView(c);
    gap(l, 8);
  }

  void toggle(LinearLayout l, String name, String sub, String key) {
    LinearLayout c = settingsCard(), row = row();
    Switch sw = new Switch(this);
    sw.setChecked(
        store.prefs.getBoolean(
            key, key.equals("animations") || key.equals("borders") || key.equals("translateNames") || key.equals("autoSubscriptions")));
    sw.setMinWidth(dp(60));
    sw.setThumbTintList(new android.content.res.ColorStateList(new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}}, new int[]{GOLD, MUTED}));
    sw.setTrackTintList(new android.content.res.ColorStateList(new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}}, new int[]{palette.tint(.5f), LINE}));
    sw.setContentDescription(name);
    sw.setOnCheckedChangeListener((v, b) -> {store.prefs.edit().putBoolean(key, b).apply();if(key.equals("autoSubscriptions"))SubscriptionRefreshJob.schedule(this);});
    LinearLayout.LayoutParams switchParams=new LinearLayout.LayoutParams(dp(56),-2);
    switchParams.setMargins(0,0,dp(12),0);row.addView(sw,switchParams);
    LinearLayout info = column();
    TextView title = text(name, 16, INK, true);
    right(title);
    info.addView(title);
    TextView summary = text(sub, 13, MUTED, false);
    right(summary);
    info.addView(summary);
    weighted(row, info);
    c.addView(row);
    c.setOnClickListener(v -> sw.setChecked(!sw.isChecked()));
    l.addView(c);
    gap(l, 8);
  }

  void languageCards(LinearLayout list) {
    LinearLayout languages = row();
    String[] labels = {"🇮🇷  فارسی", "🇬🇧  English"};
    for (int i=0;i<2;i++) {
      final String lang = i==0 ? "fa" : "en";
      TextView button = actionButton(labels[i] + ((Language.english == (i==1)) ? "  ✓" : ""), () -> setLanguage(lang));
      if (Language.english == (i==1)) { GradientDrawable selected=shape(palette.tint(.18f),16); selected.setStroke(dp(2),GOLD); button.setBackground(selected); }
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0, dp(64),1); lp.setMargins(dp(4),dp(6),dp(4),dp(10)); languages.addView(button,lp);
    }
    list.addView(languages);
  }

  void layoutCards(LinearLayout list) {
    String[] keys={"compact","detail","grid","readable"};
    String[] labels={tx("فهرست فشرده","Compact list"),tx("فهرست با جزئیات","Detailed list"),tx("کارت‌های دوتایی","Two columns"),tx("کارت خوانا","Readable cards")};
    for(int i=0;i<keys.length;i+=2) {
      LinearLayout line=row();
      for(int j=i;j<i+2;j++) {
        String key=keys[j]; LinearLayout card=settingsCard();
        card.addView(new PreviewView(this, Palette.index(store.prefs.getString("theme","original")),key),new LinearLayout.LayoutParams(-1,dp(78)));
        TextView label=text(labels[j],14,INK,true); label.setGravity(Gravity.CENTER); card.addView(label);
        if(key.equals(store.prefs.getString("serverLayout","detail"))) {GradientDrawable border=shape(palette.tint(.14f),20);border.setStroke(dp(2),GOLD);card.setBackground(border);label.setText("✓ "+labels[j]);}
        card.setOnClickListener(v->{store.prefs.edit().putString("serverLayout",key).apply();render();});
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(4),dp(4),dp(4),dp(4));line.addView(card,lp);
      }
      list.addView(line);
    }
  }

  void apps() {
    toast(tx("در حال خواندن برنامه‌ها…", "Loading apps…"));
    io.execute(() -> {
      PackageManager pm=getPackageManager();
      Map<String, ResolveInfo> unique=new HashMap<>();
      for(ResolveInfo r:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0))
        if(!r.activityInfo.packageName.equals(getPackageName())) unique.put(r.activityInfo.packageName,r);
      java.util.List<ResolveInfo> found=new ArrayList<>(unique.values());
      found.sort(Comparator.comparing(r->r.loadLabel(pm).toString().toLowerCase(Locale.ROOT)));
      Set<String> selected=new HashSet<>(store.prefs.getStringSet("excludedApps",Collections.emptySet()));
      ui(() -> {
        LinearLayout content=column();content.setPadding(dp(16),dp(8),dp(16),0);
        EditText search=input(tx("جستجوی برنامه…", "Search apps…"),"",false);content.addView(search);
        TextView count=text("",14,GOLD,true);content.addView(count);
        ScrollView scroll=new ScrollView(this); LinearLayout items=column();scroll.addView(items);content.addView(scroll,new LinearLayout.LayoutParams(-1,dp(360)));
        Runnable fill=()->{
          items.removeAllViews();String query=search.getText().toString().toLowerCase(Locale.ROOT);
          count.setText(selected.size()+tx(" برنامه خارج از VPN", " apps outside VPN"));
          for(ResolveInfo r:found) {
            String pkg=r.activityInfo.packageName, label=r.loadLabel(pm).toString();
            if(!(label+" "+pkg).toLowerCase(Locale.ROOT).contains(query))continue;
            LinearLayout tile=row();tile.setPadding(dp(10),dp(10),dp(10),dp(10));tile.setBackground(shape(CARD,18));
            ImageView icon=new ImageView(this);icon.setImageDrawable(r.loadIcon(pm));tile.addView(icon,new LinearLayout.LayoutParams(dp(46),dp(46)));
            LinearLayout title=column();title.setPadding(dp(12),0,dp(8),0);title.addView(text(label,15,INK,true));TextView packageText=text(pkg,12,MUTED,false);packageText.setMaxLines(1);packageText.setEllipsize(android.text.TextUtils.TruncateAt.END);title.addView(packageText);weighted(tile,title);
            CheckBox check=new CheckBox(this);check.setButtonTintList(android.content.res.ColorStateList.valueOf(GOLD));check.setChecked(selected.contains(pkg));check.setContentDescription(label);tile.addView(check);
            check.setOnCheckedChangeListener((button,on)->{if(on)selected.add(pkg);else selected.remove(pkg);count.setText(selected.size()+tx(" برنامه خارج از VPN", " apps outside VPN"));});tile.setOnClickListener(v->check.setChecked(!check.isChecked()));items.addView(tile);gap(items,8);
          }
        };
        search.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence t,int a,int c,int d){}public void onTextChanged(CharSequence t,int a,int b,int c){fill.run();}public void afterTextChanged(android.text.Editable t){}});
        fill.run();AlertDialog dialog=new AlertDialog.Builder(this).setTitle(tx("برنامه‌های خارج از VPN", "Apps outside VPN")).setView(content).setPositiveButton(tx("ذخیره","Save"),(d,w)->{store.prefs.edit().putStringSet("excludedApps",selected).apply();render();}).setNegativeButton(tx("لغو","Cancel"),null).show();
        if(dialog.getWindow()!=null)dialog.getWindow().setBackgroundDrawable(shape(BG,24));
      });
    });
  }

  @Override public void onBackPressed() {
    if (updateRequired()) { finish(); return; }
    if(page.equals("settings") && !settingsCategory.isEmpty()) {settingsCategory = settingsCategory.equals("personalization") ? "appearance" : settingsCategory.equals("ports") ? "connection" : Arrays.asList("dns","blocking").contains(settingsCategory) ? "routing" : "";render();return;}
    if(!page.equals("home")) {page="home";settingsCategory="";render();return;}
    new AlertDialog.Builder(this)
        .setTitle(tx("خروج از Nexora؟", "Leave Nexora?"))
        .setMessage(running() ? tx("برنامه بسته می‌شود؛ اتصال در پس‌زمینه فعال می‌ماند.", "The app will close; your connection stays active in the background.")
            : tx("مطمئنی می‌خواهی از برنامه خارج شوی؟", "Are you sure you want to leave the app?"))
        .setPositiveButton(tx("خروج", "Exit"), (d,w) -> finish())
        .setNegativeButton(tx("ماندن", "Stay"), null).show();
  }



  static String bytes(long n) {
    return SubscriptionMetadata.bytes(n);
  }

  static String relative(long time) {
    if (time <= 0) return tx("هنوز تازه‌سازی نشده", "Not refreshed yet");
    long minutes = Math.max(0, (System.currentTimeMillis() - time) / 60000);
    return minutes == 0
        ? Language.t("همین الان")
        : minutes < 60
            ? minutes + tx(" دقیقه پیش", " minutes ago")
            : minutes < 1440
                ? minutes / 60 + tx(" ساعت پیش", " hours ago")
                : minutes / 1440 + tx(" روز پیش", " days ago");
  }
}
