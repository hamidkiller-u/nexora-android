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
  static final int BG = 0xFF140F08,
      CARD = 0xFF211B14,
      GOLD = 0xFFFFB52E,
      INK = 0xFFF2ECE1,
      MUTED = 0xFF9D9485,
      LINE = 0xFF413729,
      GREEN = 0xFFA8CA8A;
  private Store store;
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
          .setTitle("اطلاعات ذخیره‌شده خوانده نشد")
          .setMessage(
              "برای جلوگیری از حذف کانفیگ‌ها، برنامه را ببندید و از اطلاعات برنامه نسخه پشتیبان"
                  + " بگیرید.")
          .setPositiveButton("بستن", (d, w) -> finish())
          .setCancelable(false)
          .show();
      return;
    }
    if (state != null) page = state.getString("page", "home");
    render();
    handleIntent(getIntent());
    handler.post(ticker);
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
    if (data != null) importDialog(data);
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
    d.setCornerRadius(dp(radius));
    d.setStroke(dp(1), LINE);
    return d;
  }

  LinearLayout card() {
    LinearLayout c = column();
    c.setPadding(dp(16), dp(16), dp(16), dp(16));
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
    t.setGravity(Gravity.RIGHT);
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
    nav.setBackground(shape(0xFF1C170F, 22));
    navItem(nav, "home", "خانه");
    navItem(nav, "servers", "سرورها");
    navItem(nav, "settings", "تنظیمات");
    root.addView(nav, new LinearLayout.LayoutParams(-1, dp(58)));
    gap(root, 8);
    root.requestApplyInsets();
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
    top.addView(icon("qr", "اسکن QR", this::scan));
    View space = new View(this);
    top.addView(space, new LinearLayout.LayoutParams(dp(8), 1));
    top.addView(icon("clipboard", "وارد کردن از کلیپ‌بورد", this::clipboard));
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
    brand.accent = 0xFF28CAE8;
    brand.setBackground(shape(0xFF101A20, 16));
    brand.setContentDescription("Nexora");
    top.addView(brand, new LinearLayout.LayoutParams(dp(48), dp(48)));
    body.addView(top);
  }

  void home() {
    header("Nexora", "حالت VPN");
    JSONObject g = store.activeGroup();
    Profile selected = store.selected();
    LinearLayout subscription = card(), line = row();
    IconView refresh = new IconView(this, "refresh", GOLD);
    refresh.setContentDescription("به‌روزرسانی اشتراک");
    refresh.setOnClickListener(
        v -> {
          if (g == null) importDialog("");
          else refreshGroup(g);
        });
    line.addView(refresh, new LinearLayout.LayoutParams(dp(38), dp(38)));
    LinearLayout info = column();
    String groupName = g != null ? g.optString("name") : "اشتراک و کانفیگ‌ها";
    TextView title = text(groupName, 16, INK, true);
    right(title);
    info.addView(title);
    int count = 0;
    for (Profile p : store.snapshot()) if (g == null || p.group.equals(g.optString("id"))) count++;
    String subtitle =
        count == 0
            ? "برای شروع، اشتراک یا کانفیگ اضافه کنید"
            : count + " سرور • " + (g == null ? "کانفیگ شخصی" : relative(g.optLong("updated")));
    TextView summary = text(subtitle, 12, MUTED, false);
    right(summary);
    info.addView(summary);
    weighted(line, info);
    BrandView badge = new BrandView(this, false);
    badge.setBackground(shape(0xFF30230B, 12));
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
    bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF30271C));
    bar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    subscription.addView(bar, new LinearLayout.LayoutParams(-1, dp(7)));
    gap(subscription, 9);
    LinearLayout usage = row();
    long expire = g == null ? 0 : g.optLong("expire");
    String left =
        expire == 0
            ? "بدون تاریخ انقضا"
            : Math.max(0, (expire - System.currentTimeMillis() / 1000 + 86399) / 86400)
                + " روز مانده";
    TextView expiry = text(left, 12, MUTED, false);
    expiry.setGravity(Gravity.LEFT);
    weighted(usage, expiry);
    TextView volume =
        text(
            total > 0
                ? "\u2066" + bytes(used) + "\u2069 از \u2066" + bytes(total) + "\u2069"
                : "حجم اعلام نشده",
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
    power.setContentDescription("اتصال یا قطع VPN");
    power.setFocusable(true);
    power.setOnClickListener(v -> toggleVpn());
    // Fit shorter screens without pushing the server selector out of view.
    int heightDp =
        (int)
            (getResources().getDisplayMetrics().heightPixels
                / getResources().getDisplayMetrics().density);
    int diameter = heightDp < 700 ? 196 : 238;
    center.addView(power, new LinearLayout.LayoutParams(dp(diameter), dp(diameter)));
    gap(center, 14);
    stateLabel = text("برای اتصال بزنید", 19, INK, true);
    stateLabel.setGravity(Gravity.CENTER);
    center.addView(stateLabel);
    detailLabel = text("", 12, MUTED, false);
    detailLabel.setGravity(Gravity.CENTER);
    detailLabel.setPadding(dp(8), dp(6), dp(8), 0);
    center.addView(detailLabel);
    trafficLabel = text("", 12, MUTED, false);
    trafficLabel.setGravity(Gravity.CENTER);
    center.addView(trafficLabel);
    LinearLayout server = card(), serverRow = row();
    server.setPadding(dp(14), dp(14), dp(14), dp(14));
    IconView bolt = new IconView(this, "bolt", 0xFF231A0B);
    bolt.setBackground(shape(GOLD, 40));
    bolt.setContentDescription("انتخاب سریع‌ترین سرور با تست TCP");
    bolt.setOnClickListener(v -> ping(true));
    serverRow.addView(bolt, new LinearLayout.LayoutParams(dp(44), dp(44)));
    TextView ping =
        text(
            selected != null && selected.latency >= 0 ? selected.latency + " ms" : "— ms",
            12,
            GREEN,
            true);
    ping.setPadding(dp(10), dp(9), dp(10), dp(9));
    ping.setBackground(shape(0xFF2C3422, 20));
    LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-2, -2);
    pp.setMargins(dp(9), 0, dp(9), 0);
    serverRow.addView(ping, pp);
    LinearLayout chosen = column();
    TextView caption = text("سرور فعال", 11, MUTED, false);
    right(caption);
    chosen.addView(caption);
    TextView sn = text(selected == null ? "انتخاب سرور" : selected.name, 15, INK, true);
    sn.setMaxLines(1);
    sn.setEllipsize(android.text.TextUtils.TruncateAt.END);
    right(sn);
    chosen.addView(sn);
    weighted(serverRow, chosen);
    TextView protocol =
        text(selected == null ? "＋" : selected.protocol.toUpperCase(Locale.ROOT), 10, GOLD, true);
    protocol.setPadding(dp(8), dp(13), dp(8), dp(13));
    protocol.setBackground(shape(0xFF30230C, 10));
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
    power.connected = connected;
    power.busy = busy;
    power.invalidate();
    stateLabel.setText(
        connected
            ? "متصل و امن"
            : phase.equals("connecting")
                ? "در حال اتصال…"
                : phase.equals("stopping")
                    ? "در حال قطع اتصال…"
                    : phase.equals("error") ? "اتصال برقرار نشد" : "برای اتصال بزنید");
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
                    ? "در حال بررسی دسترسی واقعی به اینترنت"
                    : "اتصال خصوصی، با یک لمس");
    trafficLabel.setText(
        connected
            ? "↓ " + bytes(NexoraVpnService.down) + "     ↑ " + bytes(NexoraVpnService.up)
            : "");
    power.setContentDescription(connected ? "قطع اتصال VPN" : busy ? "لغو اتصال VPN" : "اتصال VPN");
  }

  void toggleVpn() {
    if (running()) {
      startService(new Intent(this, NexoraVpnService.class).setAction(NexoraVpnService.STOP));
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
    Intent intent = new Intent(this, NexoraVpnService.class);
    if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent);
    else startService(intent);
  }

  @Override
  protected void onActivityResult(int request, int result, Intent data) {
    super.onActivityResult(request, result, data);
    if (result != RESULT_OK) {
      if (request == 10) toast("مجوز VPN داده نشد");
      return;
    }
    if (request == 10) startVpn();
    if (request == 11 && data != null) importDialog(data.getStringExtra("text"));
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
              ui(() -> toast("فایل خوانده نشد یا بیش از ۴ مگابایت است"));
            }
          });
    }
  }

  void clipboard() {
    ClipboardManager c = getSystemService(ClipboardManager.class);
    if (!c.hasPrimaryClip() || c.getPrimaryClip() == null) {
      toast("کلیپ‌بورد خالی است");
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
    e.setBackground(shape(0xFF19140F, 12));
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

  void importDialog(String initial) {
    LinearLayout box = column();
    box.setPadding(dp(20), dp(8), dp(20), dp(4));
    EditText name = input("نام اشتراک (اختیاری)", "", false),
        value = input("لینک اشتراک، کانفیگ یا JSON", initial == null ? "" : initial, true);
    box.addView(name);
    gap(box, 10);
    box.addView(value);
    AlertDialog dialog =
        new AlertDialog.Builder(this)
            .setTitle("افزودن به Nexora")
            .setView(box)
            .setPositiveButton("افزودن", null)
            .setNegativeButton("انصراف", null)
            .setNeutralButton(
                "از فایل",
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
                          value.setError("اشتراک باید HTTPS باشد");
                          return;
                        }
                        dialog.dismiss();
                        fetch(raw, name.getText().toString(), null);
                      } else
                        try {
                          java.util.List<Profile> ps = LinkParser.parseList(raw);
                          store.add(ps);
                          dialog.dismiss();
                          render();
                          toast(ps.size() + " کانفیگ پردازش شد");
                        } catch (Exception e) {
                          value.setError("کانفیگ معتبر پیدا نشد؛ لینک و پروتکل را بررسی کنید");
                        }
                    }));
    dialog.show();
  }

  void fetch(String url, String name, String id) {
    toast("در حال دریافت اشتراک…");
    io.execute(
        () -> {
          try {
            SubscriptionClient.Result r = SubscriptionClient.fetch(url, name, id);
            store.replaceGroup(r.group, r.profiles);
            ui(
                () -> {
                  render();
                  toast(r.profiles.size() + " سرور دریافت شد");
                });
          } catch (Exception e) {
            ui(
                () ->
                    toast(
                        "دریافت اشتراک ناموفق بود؛ آدرس و اینترنت را بررسی کنید. سرورهای قبلی حفظ"
                            + " شدند."));
          }
        });
  }

  void refreshGroup(JSONObject g) {
    fetch(g.optString("url"), g.optString("name"), g.optString("id"));
  }

  void groups() {
    java.util.List<JSONObject> list;
    synchronized (store) {
      list = new ArrayList<>(store.groups);
    }
    String[] names = new String[list.size() + 1];
    for (int i = 0; i < list.size(); i++) names[i] = list.get(i).optString("name");
    names[list.size()] = "＋ افزودن اشتراک یا کانفیگ";
    new AlertDialog.Builder(this)
        .setTitle("اشتراک‌ها")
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
                      new String[] {"به‌روزرسانی", "تغییر نام", "حذف اشتراک و سرورها"},
                      (a, k) -> {
                        if (k == 0) refreshGroup(g);
                        if (k == 1)
                          editText(
                              "نام اشتراک",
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
                              "اشتراک و سرورهایش حذف شوند؟",
                              () -> {
                                try {
                                  store.removeGroup(g.optString("id"));
                                  render();
                                } catch (Exception e) {
                                  toast("ذخیره نشد");
                                }
                              });
                      })
                  .show();
            })
        .show();
  }

  void servers(String filter) {
    header("سرورها", "مدیریت اتصال‌ها");
    LinearLayout actions = row();
    TextView add = text("＋ افزودن", 14, GOLD, true),
        test = text("تست TCP", 14, GOLD, true),
        subscriptions = text("اشتراک‌ها", 14, MUTED, false);
    add.setPadding(dp(4), dp(10), dp(4), dp(10));
    test.setPadding(dp(4), dp(10), dp(4), dp(10));
    subscriptions.setPadding(dp(4), dp(10), dp(4), dp(10));
    add.setOnClickListener(v -> importDialog(""));
    test.setOnClickListener(v -> ping(false));
    subscriptions.setOnClickListener(v -> groups());
    weighted(actions, add);
    weighted(actions, test);
    weighted(actions, subscriptions);
    body.addView(actions);
    EditText search = input("جستجوی نام یا پروتکل", filter, false);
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
    all.sort(Comparator.comparing((Profile p) -> !p.favorite));
    int matches = 0;
    for (Profile p : all) {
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
      TextView subtitle =
          text(
              p.protocol.toUpperCase(Locale.ROOT)
                  + "  •  "
                  + (p.latency == -1
                      ? "تست نشده"
                      : p.latency == -2 ? "در دسترس نیست" : p.latency + " ms TCP"),
              11,
              p.latency > 0 ? GREEN : MUTED,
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
            if (running()) {
              toast("برای تغییر سرور ابتدا اتصال را قطع کنید");
              return;
            }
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
                  : "سروری با این نام پیدا نشد",
              16,
              MUTED,
              false);
      empty.setGravity(Gravity.CENTER);
      empty.setPadding(dp(12), dp(50), dp(12), dp(50));
      list.addView(empty);
    }
  }

  void profileOptions(Profile p) {
    String[] options = {
      p.favorite ? "حذف از علاقه‌مندی‌ها" : "افزودن به علاقه‌مندی‌ها",
      "تغییر نام",
      "ویرایش کانفیگ",
      "اشتراک‌گذاری لینک",
      "نمایش QR",
      "حذف"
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
                        "نام سرور",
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
                      toast("ابتدا اتصال را قطع کنید");
                      return;
                    }
                    editText(
                        "ویرایش کانفیگ",
                        p.raw,
                        true,
                        s -> {
                          Profile next = LinkParser.parse(s);
                          next.name = p.name;
                          next.favorite = p.favorite;
                          next.group = p.group;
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
                            "اشتراک‌گذاری کانفیگ"));
                    break;
                  case 4:
                    qr(p);
                    break;
                  case 5:
                    confirm(
                        "این سرور حذف شود؟",
                        () -> {
                          try {
                            store.remove(p);
                            render();
                          } catch (Exception e) {
                            toast("ذخیره نشد");
                          }
                        });
                    break;
                }
              } catch (Exception e) {
                toast("تغییرات ذخیره نشد");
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
            .setPositiveButton("ذخیره", null)
            .setNegativeButton("انصراف", null)
            .create();
    d.setOnShowListener(
        x ->
            d.getButton(-1)
                .setOnClickListener(
                    v -> {
                      try {
                        String s = input.getText().toString().trim();
                        if (s.isEmpty()) throw new IllegalArgumentException();
                        save.save(s);
                        d.dismiss();
                      } catch (Exception e) {
                        input.setError("مقدار معتبر وارد کنید");
                      }
                    }));
    d.show();
  }

  void confirm(String question, Runnable action) {
    new AlertDialog.Builder(this)
        .setMessage(question)
        .setPositiveButton("بله", (d, w) -> action.run())
        .setNegativeButton("انصراف", null)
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
          .setPositiveButton("بستن", null)
          .show();
    } catch (Exception e) {
      toast("کانفیگ برای QR بیش از حد طولانی است؛ از اشتراک لینک استفاده کنید");
    }
  }

  void ping(boolean choose) {
    if (running()) {
      toast("برای تست مستقیم سرورها، ابتدا VPN را قطع کنید");
      return;
    }
    java.util.List<Profile> profiles = store.snapshot();
    if (profiles.isEmpty()) {
      importDialog("");
      return;
    }
    toast("در حال تست TCP؛ این عدد تأیید اتصال VPN نیست");
    io.execute(
        () -> {
          ExecutorService pool = Executors.newFixedThreadPool(8);
          try {
            java.util.List<Callable<Void>> tasks = new ArrayList<>();
            for (Profile p : profiles)
              tasks.add(
                  () -> {
                    if (p.port <= 0) {
                      p.latency = -2;
                      return null;
                    }
                    long start = System.nanoTime();
                    try (java.net.Socket socket = new java.net.Socket()) {
                      socket.connect(new InetSocketAddress(p.host, p.port), 1800);
                      p.latency = Math.max(1, (int) ((System.nanoTime() - start) / 1000000));
                    } catch (Exception e) {
                      p.latency = -2;
                    }
                    return null;
                  });
            pool.invokeAll(tasks, 45, TimeUnit.SECONDS);
            Profile best =
                profiles.stream()
                    .filter(p -> p.latency > 0)
                    .min(Comparator.comparingInt(p -> p.latency))
                    .orElse(null);
            if (choose && best != null && !running()) store.select(best);
            ui(
                () -> {
                  render();
                  toast(
                      best == null
                          ? "سرور پاسخ‌گو پیدا نشد"
                          : choose ? "سریع‌ترین پاسخ TCP انتخاب شد" : "تست TCP تمام شد");
                });
          } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
          } finally {
            pool.shutdownNow();
          }
        });
  }

  void settings() {
    header("تنظیمات", "اتصال، حریم خصوصی و برنامه‌ها");
    ScrollView scroll = new ScrollView(this);
    LinearLayout list = column();
    scroll.addView(list);
    body.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
    section(list, "مسیریابی");
    toggle(
        list,
        "اتصال مستقیم سایت‌های ایران",
        "دامنه‌های .ir و IPهای ایران از تونل عبور نمی‌کنند",
        "iran");
    toggle(list, "مسدودسازی تبلیغات", "فیلتر DNS و دامنه بر اساس geosite", "ads");
    setting(
        list,
        "DNS تونل",
        store.prefs.getString("dns", "1.1.1.1"),
        () ->
            new AlertDialog.Builder(this)
                .setTitle("DNS تونل")
                .setItems(
                    new String[] {"1.1.1.1", "8.8.8.8", "9.9.9.9"},
                    (d, w) -> {
                      store
                          .prefs
                          .edit()
                          .putString("dns", new String[] {"1.1.1.1", "8.8.8.8", "9.9.9.9"}[w])
                          .apply();
                      render();
                    })
                .show());
    setting(
        list,
        "سایت‌های خارج از VPN",
        "هر دامنه در یک خط",
        () ->
            editText(
                "دامنه‌ها",
                store.prefs.getString("bypass", ""),
                true,
                s -> {
                  for (String domain : s.split("[\\n,]"))
                    if (!domain.trim().matches("[A-Za-z0-9.-]+"))
                      throw new IllegalArgumentException();
                  store.prefs.edit().putString("bypass", s).apply();
                  render();
                }));
    setting(
        list,
        "برنامه‌های خارج از VPN",
        store.prefs.getStringSet("excludedApps", Collections.emptySet()).size()
            + " برنامه انتخاب شده",
        this::apps);
    setting(
        list,
        "VPN دائمی و قطع امن",
        "تنظیمات رسمی اندروید برای جلوگیری از نشت هنگام قطع",
        () -> {
          try {
            startActivity(new Intent(Settings.ACTION_VPN_SETTINGS));
          } catch (Exception e) {
            toast("تنظیمات VPN دستگاه را باز کنید");
          }
        });
    section(list, "کانفیگ‌ها");
    setting(list, "مدیریت اشتراک‌ها", "افزودن، به‌روزرسانی و حذف", this::groups);
    setting(
        list,
        "وارد کردن از فایل",
        "لینک متنی یا کانفیگ JSON",
        () ->
            startActivityForResult(
                new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .setType("*/*")
                    .addCategory(Intent.CATEGORY_OPENABLE),
                12));
    section(list, "درباره Nexora");
    setting(
        list,
        "نسخه 2.0.0",
        "رابط اندروید بازسازی‌شده • تیره و طلایی",
        () ->
            new AlertDialog.Builder(this)
                .setTitle("Nexora 2.0")
                .setMessage(
                    "اطلاعات کانفیگ‌ها فقط روی این دستگاه ذخیره می‌شوند. اتصال از طریق سرویس VPN"
                        + " اندروید برقرار می‌شود. برای تغییر تنظیمات مسیر، اتصال را دوباره برقرار"
                        + " کنید. موتور ARM از نسخه قبلی بازیابی شده است.")
                .setPositiveButton("باشه", null)
                .show());
    TextView hint = text("تغییر تنظیمات در اتصال بعدی اعمال می‌شود.", 12, MUTED, false);
    hint.setGravity(Gravity.CENTER);
    hint.setPadding(0, dp(20), 0, dp(16));
    list.addView(hint);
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
    sw.setChecked(store.prefs.getBoolean(key, false));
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
    toast("در حال خواندن فهرست برنامه‌ها…");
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
                      .setTitle("برنامه‌های خارج از VPN")
                      .setMultiChoiceItems(
                          labels,
                          checks,
                          (d, w, checked) -> {
                            if (checked) selected.add(packages.get(w));
                            else selected.remove(packages.get(w));
                          })
                      .setPositiveButton(
                          "ذخیره",
                          (d, w) -> {
                            store.prefs.edit().putStringSet("excludedApps", selected).apply();
                            render();
                          })
                      .setNegativeButton("انصراف", null)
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
    long minutes = Math.max(0, (System.currentTimeMillis() - time) / 60000);
    return minutes == 0
        ? "همین الان"
        : minutes < 60
            ? minutes + " دقیقه پیش"
            : minutes < 1440 ? minutes / 60 + " ساعت پیش" : minutes / 1440 + " روز پیش";
  }
}
