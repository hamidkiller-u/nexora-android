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
  private String serverGroup = "all", serverSort = "name";
  private boolean favoritesOnly, pendingBest;
  private android.app.Dialog activeSheet;

  private LinearLayout root, body;
  private String page = "home";
  private BrandView power;
  private TextView stateLabel, detailLabel, trafficLabel;
  private final ExecutorService io = Executors.newFixedThreadPool(4);
  private final Handler handler = new Handler(Looper.getMainLooper());
  private boolean alive = true, registered;
  private final BroadcastReceiver receiver =
      new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
          updateStatus();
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
    if (state != null) page = state.getString("page", "home");
    Language.load(this);
    render();
    if (!store.prefs.contains("language")) handler.post(this::chooseLanguage);
    else handleIntent(getIntent());
    handler.post(() -> checkUpdates(false));
    handler.post(ticker);
    if (store.prefs.contains("language")) {
      handler.postDelayed(
          () -> {
            if (store.prefs.getBoolean("autoSubscriptions", false)) refreshDueSubscriptions();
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
    IntentFilter f = new IntentFilter(NexoraVpnService.CHANGED);
    if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, f, Context.RECEIVER_NOT_EXPORTED);
    else registerReceiver(receiver, f);
    registered = true;
  }

  @Override
  protected void onStop() {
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
    io.shutdownNow();
    super.onDestroy();
  }

  int dp(float n) {
    return Math.round(getResources().getDisplayMetrics().density * n);
  }

  TextView text(String s, int sp, int color, boolean bold) {
    TextView t = new TextView(this);
    t.setText(s);
    t.setTextSize(sp);
    t.setTextColor(color);
    t.setFontFeatureSettings("tnum");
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
    root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
    if (page.equals("home")) home();
    else if (page.equals("servers")) servers("");
    else settings();
    gap(root, 10);
    LinearLayout nav = row();
    nav.setBackground(shape(CARD, 22));
    navItem(nav, "settings", tx(Language.t("تنظیمات"), "Settings"));
    navItem(nav, "servers", tx(Language.t("سرورها"), "Servers"));
    navItem(nav, "home", tx(Language.t("خانه"), "Home"));
    root.addView(nav, new LinearLayout.LayoutParams(-1, dp(58)));
    gap(root, 8);
    root.requestApplyInsets();
    if (store.prefs.getBoolean("animations", true)) {
      body.setAlpha(.82f);
      body.setTranslationY(dp(9));
      body.animate().alpha(1).translationY(0).setDuration(230).start();
    }
  }

  void pageForTest(String name) {
    page = name;
    render();
  }

  void navItem(LinearLayout nav, String id, String label) {
    LinearLayout item = column();
    item.setGravity(Gravity.CENTER);
    IconView ic = new IconView(this, id, page.equals(id) ? GOLD : MUTED);
    item.addView(ic, new LinearLayout.LayoutParams(dp(27), dp(27)));
    TextView t = text(label, 11, page.equals(id) ? GOLD : MUTED, false);
    t.setGravity(Gravity.CENTER);
    item.addView(t);
    item.setContentDescription(label);
    item.setOnClickListener(
        v -> {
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
    String groupName = g != null ? g.optString("name") : Language.t("اشتراک و کانفیگ‌ها");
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
                + (g == null ? Language.t("کانفیگ شخصی") : relative(g.optLong("updated")));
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
    long total = g == null ? 0 : g.optLong("total"),
        used = g == null ? 0 : g.optLong("upload") + g.optLong("download");
    ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
    bar.setMax(1000);
    bar.setProgress(total > 0 ? (int) Math.min(1000, used * 1000.0 / total) : 0);
    bar.setProgressTintList(android.content.res.ColorStateList.valueOf(GOLD));
    bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(CARD));
    bar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    subscription.addView(bar, new LinearLayout.LayoutParams(-1, dp(7)));
    gap(subscription, 9);
    LinearLayout usage = row();
    long expire = g == null ? 0 : g.optLong("expire");
    String left =
        expire == 0
            ? Language.t("بدون تاریخ انقضا")
            : Math.max(0, (expire - System.currentTimeMillis() / 1000 + 86399) / 86400)
                + tx(" روز مانده", " days left");
    TextView expiry = text(left, 12, MUTED, false);
    expiry.setGravity(Gravity.LEFT);
    weighted(usage, expiry);
    TextView volume =
        text(
            total > 0
                ? "\u2066" + bytes(used) + "\u2069 از \u2066" + bytes(total) + "\u2069"
                : Language.t("حجم اعلام نشده"),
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
    power.motion = store.prefs.getBoolean("animations", true);
    power.setContentDescription(Language.t("اتصال یا قطع VPN"));
    power.setFocusable(true);
    power.setOnClickListener(v -> toggleVpn());
    // Fit shorter screens without pushing the server selector out of view.
    int heightDp =
        (int)
            (getResources().getDisplayMetrics().heightPixels
                / getResources().getDisplayMetrics().density);
    int diameter = Math.min(heightDp < 700 ? 196 : 238, store.prefs.getInt("buttonSize", 238));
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
    center.addView(best, new LinearLayout.LayoutParams(dp(180), dp(44)));
    LinearLayout server = card(), serverRow = row();
    server.setPadding(dp(14), dp(14), dp(14), dp(14));
    IconView bolt = new IconView(this, "bolt", 0xFF231A0B);
    bolt.setBackground(shape(GOLD, 40));
    bolt.setContentDescription(tx("بهترین سرور", "Best server"));
    bolt.setOnClickListener(v -> bestServer());
    serverRow.addView(bolt, new LinearLayout.LayoutParams(dp(44), dp(44)));
    TextView ping = text(qualityText(selected), 11, MUTED, true);
    ping.setOnClickListener(
        v -> {
          if (selected == null) importDialog("");
          else if (running()) testCurrent();
          else runQuality(false, false);
        });
    ping.setPadding(dp(10), dp(9), dp(10), dp(9));
    ping.setBackground(shape(CARD, 20));
    LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-2, -2);
    pp.setMargins(dp(9), 0, dp(9), 0);
    serverRow.addView(ping, pp);
    LinearLayout chosen = column();
    TextView caption = text(tx("سرور انتخاب‌شده", "Selected server"), 11, MUTED, false);
    right(caption);
    chosen.addView(caption);
    TextView sn = text(selected == null ? Language.t("انتخاب سرور") : selected.name, 15, INK, true);
    sn.setMaxLines(1);
    sn.setEllipsize(android.text.TextUtils.TruncateAt.END);
    right(sn);
    chosen.addView(sn);
    weighted(serverRow, chosen);
    TextView protocol =
        text(selected == null ? "＋" : selected.protocol.toUpperCase(Locale.ROOT), 10, GOLD, true);
    protocol.setPadding(dp(8), dp(13), dp(8), dp(13));
    protocol.setBackground(shape(CARD, 10));
    LinearLayout.LayoutParams pr = new LinearLayout.LayoutParams(-2, -2);
    pr.setMargins(dp(10), 0, 0, 0);
    serverRow.addView(protocol, pr);
    server.addView(serverRow);
    server.setOnClickListener(
        v -> {
          page = "servers";
          render();
        });
    body.addView(server);
    updateStatus();
  }

  void updateStatus() {
    if (power == null) return;
    String phase = NexoraVpnService.phase;
    boolean connected = phase.equals("connected"),
        busy = phase.equals("connecting") || phase.equals("stopping");
    boolean ready = phase.equals("ready");
    power.connected = connected;
    power.busy = busy;
    power.invalidate();
    stateLabel.setText(
        connected
            ? Language.t("متصل و امن")
            : ready
                ? tx("تونل آماده؛ اینترنت تأیید نشده", "Tunnel ready; internet unverified")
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
                    ? Language.t("در حال بررسی دسترسی واقعی به اینترنت")
                    : ready
                        ? tx(
                            "تست مقصد پاسخ نداد؛ می‌توانید اتصال را بررسی کنید",
                            "Test destination did not respond; check your connection")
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
        confirm(
            tx("اتصال قطع شود؟", "Disconnect VPN?"),
            () ->
                startService(
                    new Intent(this, NexoraVpnService.class).setAction(NexoraVpnService.STOP)));
        return;
      }
      startService(new Intent(this, NexoraVpnService.class).setAction(NexoraVpnService.STOP));
      return;
    }
    if (QualityTester.ACTIVE.get()) {
      toast(tx("ابتدا تست را متوقف کنید", "Stop the quality test first"));
      return;
    }
    if (store.selected() != null && store.selected().external()) {
      openExternal(store.selected());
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
    if (Build.VERSION.SDK_INT >= 33
        && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED)
      requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 5);
    Intent consent = VpnService.prepare(this);
    if (consent != null) startActivityForResult(consent, 10);
    else startVpn();
  }

  void startVpn() {
    if (updateRequired()) {
      showUpdate();
      return;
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
    e.setTextSize(14);
    e.setHint(hint);
    e.setText(value);
    e.setPadding(dp(12), dp(10), dp(12), dp(10));
    e.setBackground(shape(CARD, 12));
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

  void rawImportDialog(String initial) {
    LinearLayout box = column();
    box.setPadding(dp(20), dp(8), dp(20), dp(4));
    EditText name = input(Language.t("نام اشتراک (اختیاری)"), "", false),
        value =
            input(Language.t("لینک اشتراک، کانفیگ یا JSON"), initial == null ? "" : initial, true);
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
                      String raw = value.getText().toString().trim();
                      if (raw.startsWith("https://") || raw.startsWith("http://")) {
                        if (!raw.startsWith("https://")) {
                          value.setError(Language.t("اشتراک باید HTTPS باشد"));
                          return;
                        }
                        dialog.dismiss();
                        fetch(raw, name.getText().toString(), null);
                      } else
                        try {
                          java.util.List<Profile> ps = parseImports(raw);
                          store.add(ps);
                          dialog.dismiss();
                          render();
                          toast(ps.size() + tx(" کانفیگ پردازش شد", " configurations processed"));
                        } catch (Exception e) {
                          value.setError(
                              Language.t("کانفیگ معتبر پیدا نشد؛ لینک و پروتکل را بررسی کنید"));
                        }
                    }));
    dialog.show();
  }

  void fetch(String url, String name, String id) {
    toast(Language.t("در حال دریافت اشتراک…"));
    io.execute(
        () -> {
          try {
            SubscriptionClient.Result r = SubscriptionClient.fetch(url, name, id);
            store.replaceGroup(r.group, r.profiles);
            ui(
                () -> {
                  render();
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

  void addFreeConfigurations() {
    new AlertDialog.Builder(this)
        .setTitle(tx("منبع رایگان و عمومی", "Free public source"))
        .setMessage(
            tx(
                "Free Nodes Radar یک منبع مستقل جامعه‌محور است و توسط Nexora اداره نمی‌شود. سرورهای رایگان ممکن است قطع شوند و گرداننده سرور می‌تواند مقصدهای اتصال را ببیند. برای کار بانکی، ایمیل یا حساب‌های حساس از آن‌ها استفاده نکن.",
                "Free Nodes Radar is an independent community source, not operated by Nexora. Free servers may go offline, and their operators can see connection destinations. Avoid banking, email, and sensitive accounts on them."))
        .setPositiveButton(
            tx("افزودن اشتراک", "Add subscription"),
            (dialog, which) ->
                fetch("https://radarhub.top/v2ray.txt", "Free Nodes Radar", null))
        .setNeutralButton(
            tx("بازکردن منبع", "Open source"),
            (dialog, which) ->
                startActivity(
                    new Intent(
                        Intent.ACTION_VIEW,
                        android.net.Uri.parse("https://github.com/nodesradar/nodesradar-en"))))
        .setNegativeButton(tx("انصراف", "Cancel"), null)
        .show();
  }

  void refreshGroup(JSONObject g) {
    if (g.optString("url").isEmpty()) {
      toast(tx("این گروه دستی است و آدرس ساب ندارد", "This manual group has no subscription URL"));
      return;
    }
    fetch(g.optString("url"), g.optString("name"), g.optString("id"));
  }

  void groups() {
    java.util.List<JSONObject> list;
    synchronized (store) {
      list = new ArrayList<>(store.groups);
    }
    String[] names = new String[list.size() + 1];
    for (int i = 0; i < list.size(); i++) names[i] = list.get(i).optString("name");
    names[list.size()] = Language.t("＋ افزودن اشتراک یا کانفیگ");
    new AlertDialog.Builder(this)
        .setTitle(Language.t("اشتراک‌ها"))
        .setItems(
            names,
            (d, w) -> {
              if (w == list.size()) {
                importDialog("");
                return;
              }
              JSONObject g = list.get(w);
              new AlertDialog.Builder(this)
                  .setTitle(g.optString("name"))
                  .setItems(
                      new String[] {
                        Language.t("به‌روزرسانی"),
                        Language.t("تغییر نام"),
                        Language.t("حذف اشتراک و سرورها")
                      },
                      (a, k) -> {
                        if (k == 0) refreshGroup(g);
                        if (k == 1)
                          editText(
                              Language.t("نام اشتراک"),
                              g.optString("name"),
                              false,
                              s -> {
                                synchronized (store) {
                                  g.put("name", s);
                                  store.save();
                                }
                                render();
                              });
                        if (k == 2)
                          confirm(
                              Language.t("اشتراک و سرورهایش حذف شوند؟"),
                              () -> {
                                try {
                                  store.removeGroup(g.optString("id"));
                                  render();
                                } catch (Exception e) {
                                  toast(Language.t("ذخیره نشد"));
                                }
                              });
                      })
                  .show();
            })
        .show();
  }

  void servers(String filter) {
    header(Language.t("سرورها"), Language.t("مدیریت اتصال‌ها"));
    LinearLayout actions = row();
    TextView add = text(Language.t("＋ افزودن"), 14, GOLD, true),
        test = text(tx("تست اتصال", "Test connection"), 14, GOLD, true),
        subscriptions = text(Language.t("اشتراک‌ها"), 14, MUTED, false);
    add.setPadding(dp(4), dp(10), dp(4), dp(10));
    test.setPadding(dp(4), dp(10), dp(4), dp(10));
    subscriptions.setPadding(dp(4), dp(10), dp(4), dp(10));
    add.setOnClickListener(v -> importDialog(""));
    test.setOnClickListener(v -> ping(false));
    subscriptions.setOnClickListener(v -> groups());
    weighted(actions, add);
    weighted(actions, test);
    weighted(actions, subscriptions);
    body.addView(
        actionButton(
            "QR Sync · Nexora", () -> startActivity(new Intent(this, TransferActivity.class))));
    body.addView(actions);
    LinearLayout filters = row();
    filters.addView(
        actionButton(tx("گروه‌ها", "Groups"), this::selectServerGroup),
        new LinearLayout.LayoutParams(0, dp(44), 1));
    filters.addView(
        actionButton(
            favoritesOnly ? "★" : "☆",
            () -> {
              favoritesOnly = !favoritesOnly;
              render();
            }),
        new LinearLayout.LayoutParams(0, dp(44), 1));
    filters.addView(
        actionButton(
            tx("مرتب‌سازی", "Sort"),
            () ->
                choice(
                    tx("مرتب‌سازی", "Sort"),
                    new String[] {
                      tx("نام", "Name"),
                      tx("تأخیر واقعی", "Real latency"),
                      tx("سرعت دانلود", "Download speed")
                    },
                    w -> {
                      serverSort = new String[] {"name", "latency", "speed"}[w];
                      render();
                    })),
        new LinearLayout.LayoutParams(0, dp(44), 1));
    body.addView(filters);

    EditText search = input(Language.t("جستجوی نام یا پروتکل"), filter, false);
    search.setSingleLine(true);
    body.addView(search);
    gap(body, 12);
    ScrollView scroll = new ScrollView(this);
    scroll.setFillViewport(true);
    LinearLayout list = column();
    scroll.addView(list);
    body.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
    Runnable fill = () -> fillServers(list, search.getText().toString());
    fill.run();
    search.addTextChangedListener(
        new android.text.TextWatcher() {
          public void beforeTextChanged(CharSequence s, int st, int count, int after) {}

          public void onTextChanged(CharSequence s, int start, int before, int count) {
            fill.run();
          }

          public void afterTextChanged(android.text.Editable e) {}
        });
  }

  void fillServers(LinearLayout list, String query) {
    list.removeAllViews();
    Profile selected = store.selected();
    java.util.List<Profile> all = store.snapshot();
    all.sort(
        Comparator.comparing((Profile p) -> !p.favorite)
            .thenComparingDouble(
                p -> {
                  Quality q = QualityTester.RESULTS.get(p.id);
                  return serverSort.equals("latency")
                      ? (q != null && q.valid() ? q.latency : Double.MAX_VALUE)
                      : serverSort.equals("speed")
                          ? (q != null && q.valid() ? -q.mbps : Double.MAX_VALUE)
                          : 0;
                })
            .thenComparing(p -> p.name));
    int matches = 0;
    for (Profile p : all) {
      if ((!serverGroup.equals("all") && !p.group.equals(serverGroup))
          || (favoritesOnly && !p.favorite)) continue;
      if (!query.trim().isEmpty()
          && !(p.name + " " + p.protocol)
              .toLowerCase(Locale.ROOT)
              .contains(query.toLowerCase(Locale.ROOT))) continue;
      matches++;
      LinearLayout card = card();
      card.setPadding(dp(14), dp(12), dp(14), dp(12));
      LinearLayout row = row();
      TextView more = text("⋮", 24, MUTED, false);
      more.setGravity(Gravity.CENTER);
      more.setContentDescription("گزینه‌های " + p.name);
      more.setOnClickListener(v -> profileOptions(p));
      row.addView(more, new LinearLayout.LayoutParams(dp(40), dp(48)));
      LinearLayout info = column();
      TextView title = text((p.favorite ? "★ " : "") + p.name, 15, INK, true);
      right(title);
      title.setMaxLines(1);
      title.setEllipsize(android.text.TextUtils.TruncateAt.END);
      info.addView(title);
      Quality result = QualityTester.RESULTS.get(p.id);
      String detail =
          p.external()
              ? tx("کلاینت خارجی", "External client")
              : result == null
                  ? tx("تست نشده", "Not tested")
                  : !result.valid()
                      ? tx("پاسخ معتبر ندارد یا تست منقضی شده", "No valid response or test expired")
                      : result.latency
                          + " ms HTTPS · "
                          + result.loss
                          + "% "
                          + tx("خطا", "failed")
                          + (result.mbps > 0
                              ? String.format(Locale.US, " · %.2f Mbps", result.mbps)
                              : "");
      TextView subtitle =
          text(
              p.protocol.toUpperCase(Locale.ROOT) + " · " + detail,
              11,
              result != null && result.valid() ? GREEN : MUTED,
              false);
      right(subtitle);
      info.addView(subtitle);
      weighted(row, info);
      TextView check =
          text(selected != null && selected.id.equals(p.id) ? "●" : "○", 22, GOLD, false);
      check.setPadding(dp(12), 0, 0, 0);
      row.addView(check);
      card.addView(row);
      card.setOnClickListener(
          v -> {
            store.select(p);
            page = "home";
            render();
          });
      list.addView(card);
      gap(list, 9);
    }
    if (matches == 0) {
      TextView empty =
          text(
              all.isEmpty()
                  ? "هنوز سروری اضافه نکرده‌اید\nلینک اشتراک یا کانفیگ را وارد کنید"
                  : Language.t("سروری با این نام پیدا نشد"),
              16,
              MUTED,
              false);
      empty.setGravity(Gravity.CENTER);
      empty.setPadding(dp(12), dp(50), dp(12), dp(50));
      list.addView(empty);
    }
  }

  void selectServerGroup() {
    java.util.List<JSONObject> groups;
    synchronized (store) {
      groups = new ArrayList<>(store.groups);
    }
    String[] names = new String[groups.size() + 2];
    names[0] = tx("همه", "All");
    names[1] = tx("دستی", "Manual");
    for (int i = 0; i < groups.size(); i++) names[i + 2] = groups.get(i).optString("name");
    choice(
        tx("گروه سرورها", "Server group"),
        names,
        w -> {
          serverGroup = w == 0 ? "all" : w == 1 ? "manual" : groups.get(w - 2).optString("id");
          render();
        });
  }

  void profileOptions(Profile p) {
    String[] options = {
      p.favorite ? Language.t("حذف از علاقه‌مندی‌ها") : Language.t("افزودن به علاقه‌مندی‌ها"),
      Language.t("تغییر نام"),
      Language.t("ویرایش کانفیگ"),
      Language.t("اشتراک‌گذاری لینک"),
      Language.t("نمایش QR"),
      Language.t("حذف")
    };
    new AlertDialog.Builder(this)
        .setTitle(p.name)
        .setItems(
            options,
            (d, w) -> {
              try {
                switch (w) {
                  case 0:
                    p.favorite = !p.favorite;
                    store.save();
                    render();
                    break;
                  case 1:
                    editText(
                        Language.t("نام سرور"),
                        p.name,
                        false,
                        s -> {
                          p.name = s;
                          store.save();
                          render();
                        });
                    break;
                  case 2:
                    if (running()) {
                      toast(Language.t("ابتدا اتصال را قطع کنید"));
                      return;
                    }
                    editText(
                        Language.t("ویرایش کانفیگ"),
                        p.raw,
                        true,
                        s -> {
                          Profile next = ExternalProfiles.parseOrV2Ray(s);
                          next.name = p.name;
                          next.favorite = p.favorite;
                          next.assignGroup(p.group);
                          synchronized (store) {
                            store.profiles.remove(p);
                            store.profiles.add(next);
                            store.select(next);
                            store.save();
                          }
                          render();
                        });
                    break;
                  case 3:
                    startActivity(
                        Intent.createChooser(
                            new Intent(Intent.ACTION_SEND)
                                .setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, p.raw),
                            Language.t("اشتراک‌گذاری کانفیگ")));
                    break;
                  case 4:
                    qr(p);
                    break;
                  case 5:
                    confirm(
                        Language.t("این سرور حذف شود؟"),
                        () -> {
                          try {
                            store.remove(p);
                            render();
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

  void ping(boolean choose) {
    runQuality(choose, false);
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
      if (!p.external()
          && (serverGroup.equals("all") || p.group.equals(serverGroup))
          && (!favoritesOnly || p.favorite)) profiles.add(p);
    if (profiles.isEmpty()) {
      importDialog("");
      return;
    }
    ProgressDialog progress = new ProgressDialog(this);
    progress.setTitle(tx("تست واقعی اتصال", "Real connection test"));
    progress.setMessage(tx("در حال آماده‌سازی…", "Preparing…"));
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
    if (running()) {
      toast(tx("ابتدا اتصال فعلی را قطع کنید", "Disconnect the current connection first"));
      return;
    }
    if (store.snapshot().isEmpty()) {
      importDialog("");
      return;
    }
    Profile nativeProfile =
        store.snapshot().stream().filter(p -> !p.external()).findFirst().orElse(null);
    if (nativeProfile == null) {
      toast(
          tx(
              "برای بهترین سرور، کانفیگ V2Ray اضافه کنید",
              "Add a V2Ray profile to find the best server"));
      return;
    }
    if (store.selected() == null || store.selected().external()) store.select(nativeProfile);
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
    t.setPadding(dp(12), dp(10), dp(12), dp(10));
    t.setBackground(
        new RippleDrawable(
            android.content.res.ColorStateList.valueOf(palette.tint(.18f)), shape(CARD, 14), null));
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
  }

  String qualityText(Profile p) {
    Quality q = p == null ? null : QualityTester.RESULTS.get(p.id);
    return q != null && q.valid() ? q.latency + " ms" : tx("تست اتصال", "Test connection");
  }

  java.util.List<Profile> parseImports(String raw) throws Exception {
    String t = raw.trim();
    if (t.startsWith("ssh://") || t.contains("[Interface]") || t.matches("(?s).*\\bremote\\s+.*"))
      return new ArrayList<>(Collections.singletonList(ExternalProfiles.parseOrV2Ray(t)));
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
        () -> startActivity(new Intent(this, TransferActivity.class)));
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
        "servers",
        tx("کانفیگ رایگان", "Free configurations"),
        tx("افزودن منبع عمومی", "Add public source"), this::addFreeConfigurations);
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
        "JSON · .ovpn · WireGuard .conf",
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
    addImportChoice(
        content,
        "servers",
        tx("OpenVPN، WireGuard و SSH", "OpenVPN, WireGuard & SSH"),
        tx(
            "ورود و مدیریت؛ اتصال با کلاینت سازگار",
            "Import and manage; connect with a compatible client"),
        () -> rawImportDialog(""));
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
    if (store.prefs.getBoolean("animations", true)) {
      content.setTranslationY(dp(80));
      content.setAlpha(0);
      content.animate().translationY(0).alpha(1).setDuration(280).start();
    }
  }

  void addImportChoice(LinearLayout box, String icon, String title, String sub, Runnable action) {
    LinearLayout c = card(), r = row();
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
          if (activeSheet != null) activeSheet.dismiss();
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
        resolver = input("DNS IP:port", "1.1.1.1:53", false);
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
        auth = input("UUID / Password", "", false),
        sni = input("SNI", "", false),
        path = input("Path / serviceName", "/", false);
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
                        render();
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

  void openExternal(Profile p) {
    new AlertDialog.Builder(this)
        .setTitle(p.protocol.toUpperCase(Locale.ROOT))
        .setMessage(
            tx(
                "این کانفیگ در Nexora ذخیره شده است. برای اجرای این پروتکل، آن را با کلاینت سازگار"
                    + " نصب‌شده باز کن. موتور داخلی این نسخه مخصوص V2Ray است.",
                "This profile is saved in Nexora. Open it with an installed compatible client. This"
                    + " release's built-in engine runs V2Ray protocols."))
        .setPositiveButton(
            tx("باز کردن با…", "Open with…"),
            (d, w) -> {
              try {
                if (p.protocol.equals("ssh")) {
                  startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(p.raw)));
                  return;
                }
                File dir = new File(getCacheDir(), "exports");
                dir.mkdirs();
                String name = p.protocol.equals("wireguard") ? "Nexora.conf" : "Nexora.ovpn";
                try (FileOutputStream out = new FileOutputStream(new File(dir, name))) {
                  out.write(p.raw.getBytes("UTF-8"));
                }
                android.net.Uri uri =
                    android.net.Uri.parse("content://" + getPackageName() + ".profiles/" + name);
                startActivity(
                    Intent.createChooser(
                        new Intent(Intent.ACTION_VIEW)
                            .setDataAndType(
                                uri,
                                p.protocol.equals("openvpn")
                                    ? "application/x-openvpn-profile"
                                    : "application/octet-stream")
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                        tx("انتخاب کلاینت", "Choose client")));
              } catch (Exception e) {
                toast(tx("کلاینت سازگار نصب نیست", "No compatible client is installed"));
              }
            })
        .setNegativeButton(tx(Language.t("انصراف"), "Cancel"), null)
        .show();
  }

  void renderSettings() {
    header(tx(Language.t("تنظیمات"), "Settings"), tx("به سبک خودت تنظیمش کن", "Make Nexora yours"));
    ScrollView scroll = new ScrollView(this);
    LinearLayout list = column();
    scroll.addView(list);
    body.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
    if (settingsCategory.isEmpty()) {
      setting(
          list,
          tx("عمومی و زبان", "General & language"),
          tx("فارسی / English، رفتار برنامه", "Language and app behavior"),
          () -> openSettings("general"));
      setting(
          list,
          tx("ظاهر و شخصی‌سازی", "Appearance"),
          tx(
              "تم اصلی، پوسته‌ها، روشن و تاریک، انیمیشن",
              "Original theme, palettes, light/dark and motion"),
          () -> openSettings("appearance"));
      setting(
          list,
          tx("اتصال و کیفیت", "Connection & quality"),
          tx("بهترین سرور، تأخیر واقعی و سرعت", "Best server, real latency and throughput"),
          () -> openSettings("connection"));
      setting(
          list,
          tx("مسیریابی و تقسیم تونل", "Routing & split tunneling"),
          tx("ایران، دامنه‌ها و برنامه‌ها", "Iran, domains and apps"),
          () -> openSettings("routing"));
      setting(
          list,
          tx("مسدودسازی", "Blocking"),
          tx("تبلیغات، سایت‌های مخرب و بزرگسال", "Ads, malicious and adult domains"),
          () -> openSettings("blocking"));
      setting(
          list,
          "DNS",
          tx("DNS تونل و نحوه پاسخ", "Tunnel DNS and query strategy"),
          () -> openSettings("dns"));
      setting(
          list,
          tx("اشتراک‌ها و فایل‌ها", "Subscriptions & files"),
          tx("مدیریت، ورود و تازه‌سازی خودکار", "Manage, import and refresh"),
          () -> openSettings("subscriptions"));
      setting(
          list,
          tx("پس‌زمینه و اعلان‌ها", "Background & notifications"),
          tx("باتری، وضعیت اتصال و قطع امن", "Battery, status and always-on VPN"),
          () -> openSettings("background"));
      setting(
          list,
          tx("پروکسی و پورت‌ها", "Proxy & ports"),
          tx("SOCKS، HTTP و اشتراک در شبکه", "SOCKS, HTTP and LAN sharing"),
          () -> openSettings("ports"));
      setting(
          list,
          tx("به‌روزرسانی و درباره", "Updates & about"),
          "Nexora 2.1.0",
          () -> openSettings("updates"));
      return;
    }
    list.addView(
        actionButton(
            tx("بازگشت به دسته‌ها ←", "← All settings"),
            () -> {
              settingsCategory = "";
              render();
            }));
    gap(list, 10);
    switch (settingsCategory) {
      case "general":
        section(list, tx("عمومی", "General"));
        setting(
            list,
            tx("زبان برنامه", "App language"),
            Language.english ? "English" : "فارسی",
            this::chooseLanguage);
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
      case "appearance":
        appearanceSettings(list);
        break;
      case "connection":
        section(
            list, tx("تست کیفیت اینترنت از داخل اتصال", "Quality measured through the connection"));
        toggle(
            list,
            tx("Fragment کردن TLS ClientHello", "Fragment TLS ClientHello"),
            tx(
                "برای VLESS، VMess و Trojan سازگار؛ ممکن است سرعت را کم کند و دورزدن فیلتر را تضمین نمی‌کند",
                "For compatible VLESS, VMess and Trojan profiles; may reduce speed and does not guarantee DPI bypass"),
            "fragmentTls");
        setting(
            list,
            tx("معیار بهترین سرور", "Best server criterion"),
            store.prefs.getBoolean("speedFirst", false)
                ? tx("سرعت دانلود + پایداری", "Download speed + stability")
                : tx("تأخیر HTTPS + پایداری", "HTTPS latency + stability"),
            () ->
                choice(
                    tx("معیار انتخاب", "Selection criterion"),
                    new String[] {
                      tx("تأخیر و پایداری", "Latency & stability"),
                      tx(
                          "سرعت و پایداری؛ مصرف حدود ۱ مگابایت برای هر سرور",
                          "Speed & stability; about 1 MB per server")
                    },
                    w -> {
                      store.prefs.edit().putBoolean("speedFirst", w == 1).apply();
                      render();
                    }));
        setting(
            list,
            tx("تست فهرست سرورها", "Test server list"),
            tx(
                "سه پاسخ HTTPS؛ میانۀ تأخیر، نوسان و خطای درخواست",
                "Three HTTPS requests: median latency, variation and failed requests"),
            () -> runQuality(false, store.prefs.getBoolean("speedFirst", false)));
        setting(
            list,
            tx("تست اتصال فعلی", "Test current connection"),
            tx(
                "هنگام اتصال؛ تأخیر واقعی و دانلود حدود ۱ مگابایت",
                "While connected: real response time and about 1 MB download"),
            this::testCurrent);
        setting(
            list,
            tx("بهترین سرور و اتصال", "Find best server & connect"),
            tx(
                "انتخاب تأییدشده؛ تلاش با حداکثر سه گزینه",
                "Verified selection; up to three connection attempts"),
            this::bestServer);
        break;
      case "routing":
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
            tx("هر دامنه در یک خط؛ بدون https://", "One domain per line, without https://"),
            () ->
                editText(
                    tx("دامنه‌ها", "Domains"),
                    store.prefs.getString("bypass", ""),
                    true,
                    value -> {
                      String clean = value.trim();
                      for (String d : clean.split("[\\n,]"))
                        if (!d.trim().isEmpty() && !d.trim().matches("[A-Za-z0-9.-]+"))
                          throw new IllegalArgumentException();
                      store.prefs.edit().putString("bypass", clean).apply();
                      render();
                    }));
        setting(
            list,
            tx("VPN دائمی و قطع امن", "Always-on & block without VPN"),
            tx(
                "این قابلیت را اندروید در تنظیمات VPN کنترل می‌کند",
                "Managed by Android's VPN settings"),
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
        setting(
            list,
            tx("مسدودسازی دامنه‌های مخرب", "Block malicious domains"),
            tx(
                "فهرست معتبر در موتور فعلی موجود نیست؛ فعلاً غیرفعال",
                "The current engine has no compatible domain list; unavailable"),
            () ->
                toast(
                    tx(
                        "پس از افزودن فهرست معتبر فعال می‌شود",
                        "Available after a compatible domain list is added")));
        toggle(
            list,
            tx("مسدودسازی محتوای بزرگسال", "Block adult domains"),
            tx("فیلتر دامنه‌های دسته‌بندی‌شده", "Filter categorized domains"),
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
                      if (!value.matches("[0-9a-fA-F:.]+")) throw new IllegalArgumentException();
                      store.prefs.edit().putString("dns", value).apply();
                      render();
                    }));
        setting(
            list,
            tx("نوع پاسخ DNS", "DNS query strategy"),
            store.prefs.getString("dnsStrategy", "UseIPv4"),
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
            "QR · Clipboard · JSON · OpenVPN · WireGuard · SSH",
            () -> importDialog(""));
        setting(
            list,
            tx("منبع کانفیگ رایگان", "Free configuration source"),
            tx("Free Nodes Radar · اشتراک عمومی جامعه‌محور", "Free Nodes Radar · public community feed"),
            this::addFreeConfigurations);
        toggle(
            list,
            tx("به‌روزرسانی خودکار هنگام بازشدن", "Refresh subscriptions on app open"),
            tx("در صورت گذشت زمان تنظیم‌شده", "When the selected interval has elapsed"),
            "autoSubscriptions");
        setting(
            list,
            tx("بازه تازه‌سازی", "Refresh interval"),
            store.prefs.getInt("subscriptionHours", 6) + tx(" ساعت", " hours"),
            () ->
                choice(
                    tx("بازه تازه‌سازی", "Refresh interval"),
                    new String[] {"1 h", "6 h", "12 h", "24 h"},
                    w -> {
                      store
                          .prefs
                          .edit()
                          .putInt("subscriptionHours", new int[] {1, 6, 12, 24}[w])
                          .apply();
                      render();
                    }));
        break;
      case "background":
        section(list, tx("پس‌زمینه", "Background"));
        setting(
            list,
            tx("باتری بدون محدودیت", "Unrestricted battery"),
            tx(
                "تنظیمات باتری این برنامه در اندروید؛ تأیید با خودت",
                "Android battery settings for Nexora; requires your confirmation"),
            this::batterySettings);
        setting(
            list,
            tx("اعلان‌های اتصال", "Connection notifications"),
            tx("نمایش وضعیت و دکمه قطع/اتصال", "Status and connect/disconnect action"),
            this::notificationSettings);
        toggle(
            list,
            tx("اعلان تغییر وضعیت", "Connection status alerts"),
            tx(
                "اعلان هنگام اتصال، قطع و خطا؛ تابع تنظیمات اندروید",
                "Connection and error alerts; subject to Android settings"),
            "statusAlerts");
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
        setting(
            list,
            tx("بررسی نسخه جدید", "Check for updates"),
            "Nexora 2.1.0",
            () -> checkUpdates(true));
        setting(
            list,
            tx("درباره Nexora", "About Nexora"),
            tx("اندروید و ویندوز، یک خانواده", "Android and Windows, one product"),
            () ->
                new AlertDialog.Builder(this)
                    .setTitle("Nexora 2.1.0")
                    .setMessage(
                        tx(
                            "کانفیگ‌ها روی دستگاه ذخیره می‌شوند. پروتکل‌های V2Ray با موتور داخلی و"
                                + " OpenVPN، WireGuard و SSH با کلاینت خارجی اجرا می‌شوند. اتصال"
                                + " گوشی ARM همچنان باید تست شود.",
                            "Profiles stay on your device. V2Ray uses the built-in engine; OpenVPN,"
                                + " WireGuard and SSH use external clients. Physical ARM"
                                + " connectivity still needs testing."))
                    .setPositiveButton("OK", null)
                    .show());
        break;
    }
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
        tx("پوسته‌ها؛ تم اصلی همیشه در دسترس است", "Themes; your original theme stays available"));
    for (int i = 0; i < Palette.KEYS.length; i += 2) {
      LinearLayout r = row();
      for (int j = i; j < Math.min(i + 2, Palette.KEYS.length); j++) {
        final int index = j;
        LinearLayout sw = card();
        BrandView mark = new BrandView(this, true);
        mark.accent = Palette.accent(j);
        mark.surface = CARD;
        sw.addView(mark, new LinearLayout.LayoutParams(-1, dp(74)));
        TextView name =
            text(
                (Palette.KEYS[j].equals(store.prefs.getString("theme", "original")) ? "✓ " : "")
                    + (Language.english ? Palette.EN[j] : Palette.FA[j]),
                12,
                INK,
                true);
        name.setGravity(Gravity.CENTER);
        sw.addView(name);
        sw.setOnClickListener(v -> previewTheme(index));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        r.addView(sw, lp);
      }
      list.addView(r);
    }
    setting(
        list,
        tx("حالت روشن و تاریک", "Light & dark mode"),
        store.prefs.getString("appearanceMode", "theme"),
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
        store.prefs.getString("buttonShape", "circle"),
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
                new String[] {"Small", "Medium", "Large"},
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
    toggle(
        list,
        tx("خط دور کارت‌ها", "Card borders"),
        tx("مرز ظریف بین کارت‌ها", "Subtle card outlines"),
        "borders");
    toggle(
        list,
        tx("انیمیشن‌ها", "Animations"),
        tx(
            "حرکت رابط، تنفس دکمه و حلقه اتصال",
            "Transitions, breathing button and connection ring"),
        "animations");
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
                        Proxy.Type.SOCKS,
                        new InetSocketAddress("127.0.0.1", store.prefs.getInt("socksPort", 10808))),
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

  void checkUpdates(boolean manual) {
    io.execute(
        () -> {
          try {
            UpdatePolicy policy = UpdatePolicy.fetch();
            updatePolicy = policy;
            ui(
                () -> {
                  if (policy.latest > 201) showUpdate();
                  else if (manual) toast(tx("نسخه جدیدتری موجود نیست", "You're up to date"));
                });
          } catch (Exception e) {
            if (manual)
              ui(
                  () ->
                      toast(
                          tx(
                              "بررسی به‌روزرسانی ممکن نشد؛ نسخه فعلی حفظ شد",
                              "Could not check for updates; current app remains usable")));
          }
        });
  }

  boolean updateRequired() {
    return updatePolicy != null && updatePolicy.minimum > 201;
  }

  void showUpdate() {
    if (updatePolicy == null) return;
    new AlertDialog.Builder(this)
        .setTitle(tx("به‌روزرسانی Nexora", "Nexora update"))
        .setMessage(tx(updatePolicy.notesFa, updatePolicy.notesEn))
        .setCancelable(!updateRequired())
        .setPositiveButton(
            tx("دریافت نسخه جدید", "Download update"),
            (d, w) ->
                startActivity(
                    new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(updatePolicy.url))))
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
      if (System.currentTimeMillis() - group.optLong("updated") >= age) refreshGroup(group);
  }

  void section(LinearLayout l, String name) {
    TextView t = text(name, 13, GOLD, true);
    right(t);
    t.setPadding(dp(4), dp(16), dp(4), dp(10));
    l.addView(t);
  }

  void setting(LinearLayout l, String name, String sub, Runnable click) {
    LinearLayout c = card(), row = row();
    IconView arrow = new IconView(this, "back", MUTED);
    row.addView(arrow, new LinearLayout.LayoutParams(dp(30), dp(32)));
    LinearLayout info = column();
    TextView t = text(name, 15, INK, false);
    right(t);
    info.addView(t);
    TextView s = text(sub, 11, MUTED, false);
    right(s);
    info.addView(s);
    weighted(row, info);
    c.addView(row);
    c.setOnClickListener(v -> click.run());
    l.addView(c);
    gap(l, 8);
  }

  void toggle(LinearLayout l, String name, String sub, String key) {
    LinearLayout c = card(), row = row();
    Switch sw = new Switch(this);
    sw.setChecked(
        store.prefs.getBoolean(
            key, key.equals("animations") || key.equals("borders") || key.equals("statusAlerts")));
    sw.setContentDescription(name);
    sw.setOnCheckedChangeListener((v, b) -> store.prefs.edit().putBoolean(key, b).apply());
    row.addView(sw);
    LinearLayout info = column();
    TextView title = text(name, 15, INK, false);
    right(title);
    info.addView(title);
    TextView summary = text(sub, 11, MUTED, false);
    right(summary);
    info.addView(summary);
    weighted(row, info);
    c.addView(row);
    c.setOnClickListener(v -> sw.setChecked(!sw.isChecked()));
    l.addView(c);
    gap(l, 8);
  }

  void apps() {
    toast(Language.t("در حال خواندن فهرست برنامه‌ها…"));
    io.execute(
        () -> {
          java.util.List<ResolveInfo> found =
              getPackageManager()
                  .queryIntentActivities(
                      new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
          Map<String, String> names = new TreeMap<>();
          for (ResolveInfo r : found)
            if (!r.activityInfo.packageName.equals(getPackageName()))
              names.put(r.activityInfo.packageName, r.loadLabel(getPackageManager()).toString());
          java.util.List<String> packages = new ArrayList<>(names.keySet());
          packages.sort(Comparator.comparing(names::get));
          String[] labels = new String[packages.size()];
          boolean[] checks = new boolean[packages.size()];
          Set<String> selected =
              new HashSet<>(store.prefs.getStringSet("excludedApps", Collections.emptySet()));
          for (int i = 0; i < packages.size(); i++) {
            labels[i] = names.get(packages.get(i));
            checks[i] = selected.contains(packages.get(i));
          }
          ui(
              () ->
                  new AlertDialog.Builder(this)
                      .setTitle(Language.t("برنامه‌های خارج از VPN"))
                      .setMultiChoiceItems(
                          labels,
                          checks,
                          (d, w, checked) -> {
                            if (checked) selected.add(packages.get(w));
                            else selected.remove(packages.get(w));
                          })
                      .setPositiveButton(
                          Language.t("ذخیره"),
                          (d, w) -> {
                            store.prefs.edit().putStringSet("excludedApps", selected).apply();
                            render();
                          })
                      .setNegativeButton(Language.t("انصراف"), null)
                      .show());
        });
  }

  static String bytes(long n) {
    double v = Math.max(0, n);
    String[] units = {"B", "KB", "MB", "GB", "TB"};
    int i = 0;
    while (v >= 1024 && i < 4) {
      v /= 1024;
      i++;
    }
    return String.format(Locale.US, i == 0 ? "%.0f %s" : "%.2f %s", v, units[i]);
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
