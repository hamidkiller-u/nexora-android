package ir.nexora.android.ui;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import com.google.zxing.*;
import com.google.zxing.common.*;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import ir.nexora.android.core.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Explicit, offline, additive transfer. This activity never calls VpnService. */
public final class TransferActivity extends Activity {
  private Store store;
  private Palette palette;
  private LinearLayout root, body;
  private boolean receive;
  private final java.util.List<TransferCodec.Source> options = new ArrayList<>();
  private final Set<Integer> selected = new HashSet<>();
  private final ExecutorService io = Executors.newSingleThreadExecutor();
  private CheckBox includeSettings;
  private EditText receiveText;
  private String outputFile = "";
  private TransferCodec.Envelope lastExport;

  private String displayLabel(String name){return CountryNames.label(name,store.prefs.getBoolean("translateNames",true),Language.english);}

  private String tr(String fa, String en) {
    return Language.tr(fa, en);
  }

  int dp(float v) {
    return Math.round(v * getResources().getDisplayMetrics().density);
  }

  @Override
  public void onCreate(Bundle b) {
    super.onCreate(b);
    if (ir.nexora.android.core.UpdateGate.redirect(this)) return;
    Language.load(this);
    try {
      store = Store.get(this);
      palette = new Palette(store.prefs, (getResources().getConfiguration().uiMode & 48) != 32);
      setTheme(palette.light ? ir.nexora.android.R.style.AppTheme_Light : ir.nexora.android.R.style.AppTheme);
      receive =
          getIntent().getBooleanExtra("receive", false)
              || getIntent().hasExtra("text")
              || getIntent().getData() != null
              || Intent.ACTION_SEND.equals(getIntent().getAction());
      render();
      handle(getIntent());
    } catch (Exception e) {
      Toast.makeText(this, tr("انتقال باز نشد", "Cannot open transfer"), Toast.LENGTH_LONG).show();
      finish();
    }
  }

  @Override
  protected void onNewIntent(Intent i) {
    super.onNewIntent(i);
    setIntent(i);
    receive = true;
    render();
    handle(i);
  }

  @Override
  public void onDestroy() {
    io.shutdownNow();
    super.onDestroy();
  }

  private void handle(Intent i) {
    String text = i.getStringExtra("text");
    if (text == null && i.getData() != null) {
      if ("content".equals(i.getData().getScheme())) {
        readFile(i.getData());
        return;
      }
      text = i.getDataString();
    }
    if (text == null && Intent.ACTION_SEND.equals(i.getAction()))
      text = i.getStringExtra(Intent.EXTRA_TEXT);
    if (text != null) {
      receive = true;
      render();
      receiveText.setText(text);
    } else if (Intent.ACTION_SEND.equals(i.getAction())) {
      Uri stream = i.getParcelableExtra(Intent.EXTRA_STREAM);
      if (stream != null) readFile(stream);
    }
  }

  LinearLayout column() {
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(LinearLayout.VERTICAL);
    return l;
  }

  TextView label(String text, int size, int color) {
    TextView t = new TextView(this);
    t.setText(text);
    t.setTextSize(Math.max(14, size+2));
    t.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
    t.setTextDirection(Language.english ? View.TEXT_DIRECTION_LTR : View.TEXT_DIRECTION_RTL);
    t.setTextColor(color);
    t.setGravity(Language.english ? Gravity.LEFT : Gravity.RIGHT);
    return t;
  }

  void button(LinearLayout l, String text, Runnable run) {
    TextView b = label(text, 14, palette.accent);
    b.setGravity(Gravity.CENTER);
    b.setPadding(dp(12), dp(12), dp(12), dp(12));
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(palette.card);
    bg.setCornerRadius(dp(14));
    bg.setStroke(dp(1), palette.line);
    b.setBackground(bg);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.setMargins(0, dp(6), 0, dp(6));
    l.addView(b, lp);
    b.setOnClickListener(v -> run.run());
  }

  void render() {
    root = column();
    root.setPadding(dp(22), dp(16), dp(22), dp(12));
    root.setBackgroundColor(palette.bg);
    root.setFitsSystemWindows(true);
    root.setOnApplyWindowInsetsListener(
        (view, insets) -> {
          view.setPadding(
              dp(22),
              insets.getSystemWindowInsetTop() + dp(16),
              dp(22),
              insets.getSystemWindowInsetBottom() + dp(12));
          return insets;
        });
    setContentView(root);
    root.requestApplyInsets();
    root.addView(label("QR Sync · Nexora", 24, palette.ink));
    root.addView(
        label(
            tr(
                "گوشی ⇄ ویندوز؛ انتقال انتخابی، حتی روی دو اینترنت متفاوت",
                "Android ⇄ Windows. Selected transfers across different networks."),
            12,
            palette.muted));
    LinearLayout tabs = new LinearLayout(this);
    tabs.setOrientation(LinearLayout.HORIZONTAL);
    TextView send = label(tr("ارسال", "Send"), 16, receive ? palette.muted : palette.accent),
        get = label(tr("دریافت", "Receive"), 16, receive ? palette.accent : palette.muted);
    send.setGravity(Gravity.CENTER);
    get.setGravity(Gravity.CENTER);
    send.setPadding(10, dp(18), 10, dp(18));
    get.setPadding(10, dp(18), 10, dp(18));
    tabs.addView(send, new LinearLayout.LayoutParams(0, -2, 1));
    tabs.addView(get, new LinearLayout.LayoutParams(0, -2, 1));
    send.setOnClickListener(
        v -> {
          receive = false;
          render();
        });
    get.setOnClickListener(
        v -> {
          receive = true;
          render();
        });
    root.addView(tabs);
    ScrollView scroll = new ScrollView(this);
    body = column();
    scroll.addView(body, new ScrollView.LayoutParams(-1, -2));
    root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
    if (receive) receivePage();
    else sendPage();
    button(root, tr("بازگشت", "Back"), this::finish);
  }

  void sendPage() {
    options.clear();
    selected.clear();
    try {
      synchronized (store) {
        for (JSONObject g : store.groups) {
          String url = g.optString("url");
          if (!url.isEmpty())
            options.add(new TransferCodec.Source("subscription", g.optString("name"), url));
          else {
            JSONArray values = new JSONArray();
            for (Profile p : store.profiles)
              if (p.group.equals(g.optString("id"))) {
                values.put(p.raw);
              }
            if (values.length() > 0)
              options.add(
                  new TransferCodec.Source("configs", g.optString("name"), values.toString()));
          }
        }
      }
      for (Profile p : store.snapshot())
        options.add(new TransferCodec.Source("configs", p.name, p.raw));
    } catch (Exception error) {
      message(tr("بعضی منابع قابل انتقال نبودند", "Some sources could not be prepared"));
    }
    body.addView(
        label(
            tr(
                "هیچ موردی خودکار انتخاب نمی‌شود. اشتراک، آدرس اصلی را می‌فرستد؛ کانفیگ، خودِ متن"
                    + " را.",
                "Nothing is selected automatically. A subscription sends its original URL; a"
                    + " configuration sends its exact content."),
            12,
            palette.muted));
    EditText search = new EditText(this);
    search.setHint(tr("جستجوی اشتراک یا کانفیگ", "Search subscriptions or configurations"));
    search.setTextColor(palette.ink);
    search.setHintTextColor(palette.muted);
    body.addView(search);
    LinearLayout choices = column();
    body.addView(choices);
    Runnable populate =
        () -> {
          choices.removeAllViews();
          String q = search.getText().toString().toLowerCase(Locale.ROOT);
          for (int i = 0; i < options.size(); i++) {
            int index = i;
            TransferCodec.Source source = options.get(i);
            if (!(source.name+" "+displayLabel(source.name)).toLowerCase(Locale.ROOT).contains(q)) continue;
            CheckBox box = new CheckBox(this);
            box.setText(
                (source.kind.equals("subscription")
                        ? tr("اشتراک: ", "Subscription: ")
                        : tr("کانفیگ / گروه: ", "Config / group: "))
                    + displayLabel(source.name));
            box.setTextColor(palette.ink);
            box.setButtonTintList(android.content.res.ColorStateList.valueOf(palette.accent));
            box.setChecked(selected.contains(index));
            box.setOnCheckedChangeListener(
                (v, b) -> {
                  if (b) selected.add(index);
                  else selected.remove(index);
                });
            choices.addView(box);
          }
        };
    populate.run();
    search.addTextChangedListener(
        new android.text.TextWatcher() {
          public void beforeTextChanged(CharSequence s, int a, int c, int f) {}

          public void onTextChanged(CharSequence s, int a, int b, int c) {
            populate.run();
          }

          public void afterTextChanged(android.text.Editable e) {}
        });
    includeSettings = new CheckBox(this);
    includeSettings.setText(
        tr("تنظیمات مشترک هم ارسال شوند (اختیاری)", "Include shared settings (optional)"));
    includeSettings.setTextColor(palette.ink);
    includeSettings.setChecked(false);
    body.addView(includeSettings);
    button(
        body,
        tr("آماده‌کردن موارد انتخاب‌شده", "Prepare selected items"),
        () -> {
          try {
            TransferCodec.Envelope e = new TransferCodec.Envelope();
            for (int index : new TreeSet<>(selected)) e.sources.add(options.get(index));
            if (e.sources.isEmpty()) throw new IOException();
            if (includeSettings.isChecked()) {
              e.features
                  .put("blockAds", store.prefs.getBoolean("ads", false))
                  .put("blockAdultContent", store.prefs.getBoolean("adult", false))
                  .put("routeIranDirect", store.prefs.getBoolean("iran", false));
            }
            lastExport = e;
            outputFile = TransferCodec.file(e);
            showExport(e);
          } catch (Exception error) {
            message(tr("حداقل یک مورد معتبر انتخاب کن", "Select at least one valid item"));
          }
        });
    body.addView(
        label(
            tr(
                "داده انتقال رمزنگاری نشده است؛ QR و فایل را فقط به دستگاه مورد اعتماد بده.",
                "Transfer data is not encrypted. Share its QR or file only with a trusted device."),
            12,
            palette.muted));
  }

  void showExport(TransferCodec.Envelope e) throws Exception {
    String result;
    try { result=TransferCodec.shareText(e); }
    catch(IOException tooLarge) { result=null; }
    final String text = result;
    java.util.List<String> actions = new ArrayList<>();
    if (text != null) {
      actions.add(tr("نمایش QR", "Show QR"));
      actions.add(tr("کپی لینک", "Copy link"));
      actions.add(tr("اشتراک‌گذاری لینک", "Share link"));
    }
    actions.add(tr("ذخیره فایل Nexora", "Save Nexora file"));
    new AlertDialog.Builder(this)
        .setTitle(tr("ارسال به Nexora ویندوز یا گوشی", "Send to Nexora on Windows or Android"))
        .setItems(
            actions.toArray(new String[0]),
            (d, w) -> {
              if (text == null || w == 3) saveFile();
              else if (w == 0) showQr(text);
              else if (w == 1) {
                getSystemService(ClipboardManager.class)
                    .setPrimaryClip(ClipData.newPlainText("Nexora transfer", text));
                message(tr("کپی شد", "Copied"));
              } else
                startActivity(
                    Intent.createChooser(
                        new Intent(Intent.ACTION_SEND)
                            .setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, text),
                        "Nexora"));
            })
        .setNegativeButton(tr("بستن", "Close"), null)
        .show();
  }

  void showQr(String text) {
    if (text.getBytes(StandardCharsets.UTF_8).length > TransferCodec.MAX_QR) {
      message(
          tr(
              "این بسته برای QR بزرگ است؛ فایل Nexora را ذخیره و منتقل کن",
              "Too large for QR. Save and transfer a Nexora file."));
      saveFile();
      return;
    }
    try {
      Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
      hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
      hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
      hints.put(EncodeHintType.MARGIN, 2);
      BitMatrix matrix =
          new MultiFormatWriter().encode(text, BarcodeFormat.QR_CODE, 700, 700, hints);
      Bitmap b = Bitmap.createBitmap(700, 700, Bitmap.Config.ARGB_8888);
      int[] pixels = new int[700 * 700];
      for (int y = 0; y < 700; y++)
        for (int x = 0; x < 700; x++)
          pixels[y * 700 + x] = matrix.get(x, y) ? Color.BLACK : Color.WHITE;
      b.setPixels(pixels, 0, 700, 0, 0, 700, 700);
      ImageView image = new ImageView(this);
      image.setImageBitmap(b);
      image.setAdjustViewBounds(true);
      image.setPadding(dp(18), dp(18), dp(18), dp(18));
      new AlertDialog.Builder(this)
          .setTitle(tr("در Nexora مقصد اسکن کن", "Scan inside Nexora on the receiving device"))
          .setView(image)
          .setPositiveButton(tr("تمام", "Done"), null)
          .show();
    } catch (Exception e) {
      message(tr("QR ساخته نشد؛ از فایل استفاده کن", "Cannot create QR; use a file"));
    }
  }

  void saveFile() {
    startActivityForResult(
        new Intent(Intent.ACTION_CREATE_DOCUMENT)
            .setType("application/json")
            .addCategory(Intent.CATEGORY_OPENABLE)
            .putExtra(Intent.EXTRA_TITLE, "Nexora-transfer.nexora"),
        33);
  }

  void receivePage() {
    body.addView(
        label(
            tr(
                "اسکن در Nexora، چسباندن لینک یا ورود فایل؛ پیش از افزودن همه موارد را می‌بینی.",
                "Scan in Nexora, paste a link or import a file. Review everything before adding."),
            12,
            palette.muted));
    button(
        body,
        tr("اسکن QR از Nexora ویندوز / گوشی", "Scan QR from Nexora Windows / Android"),
        () -> startActivityForResult(new Intent(this, QrActivity.class), 31));
    button(
        body,
        tr("خواندن QR از تصویر", "Read QR from image"),
        () ->
            startActivityForResult(
                new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .setType("image/*")
                    .addCategory(Intent.CATEGORY_OPENABLE),
                34));
    button(
        body,
        tr("ورود فایل پشتیبان یا کانفیگ", "Import backup or configuration file"),
        () ->
            startActivityForResult(
                new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .setType("*/*")
                    .addCategory(Intent.CATEGORY_OPENABLE),
                32));
    receiveText = new EditText(this);
    receiveText.setTextSize(13);
    receiveText.setPadding(dp(12), dp(12), dp(12), dp(12));
    receiveText.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
    receiveText.setMinLines(4);
    receiveText.setMaxLines(5);
    receiveText.setGravity(Gravity.TOP);
    receiveText.setTextColor(palette.ink);
    receiveText.setHintTextColor(palette.muted);
    receiveText.setHint(
        tr(
            "لینک، بسته Nexora یا متن کانفیگ‌ها را اینجا بچسبان",
            "Paste a link, Nexora transfer or configuration text"));
    receiveText.setTextDirection(View.TEXT_DIRECTION_LTR);
    body.addView(receiveText);
    button(
        body,
        tr("چسباندن از کلیپ‌بورد", "Paste from clipboard"),
        () -> {
          ClipboardManager c = getSystemService(ClipboardManager.class);
          if (c.hasPrimaryClip())
            receiveText.setText(c.getPrimaryClip().getItemAt(0).coerceToText(this));
        });
    button(
        body,
        tr("بررسی و پیش‌نمایش", "Validate & preview"),
        () -> previewImport(receiveText.getText().toString()));
    body.addView(
        label(
            tr(
                "ساب فیلتر است؟ متن کانفیگ‌ها را از پنل کپی و اینجا وارد کن. لینک ساب را هم جدا"
                    + " ذخیره کن تا بعداً تازه‌سازی شود.",
                "Subscription blocked? Copy configurations from the provider panel and paste them"
                    + " here. Save the original subscription URL separately for later refresh."),
            12,
            palette.muted));
  }

  void previewImport(String raw) {
    final String snapshot = raw;
    io.execute(
        () -> {
          try {
            TransferCodec.Envelope e;
            try {
              e = TransferCodec.decode(snapshot);
            } catch (Exception error) {
              if (snapshot.trim().startsWith("nexora:") || snapshot.trim().startsWith("{"))
                throw error;
              TransferCodec.Envelope wrapped = new TransferCodec.Envelope();
              wrapped.sources.add(
                  new TransferCodec.Source(
                      "configs", tr("کانفیگ‌های کپی‌شده", "Pasted configurations"), snapshot));
              e = wrapped;
            }
            final TransferCodec.Envelope envelope = e;
            StringBuilder summary = new StringBuilder();
            int subscriptions = 0, profiles = 0;
            for (TransferCodec.Source source : e.sources) {
              if (source.kind.equals("subscription")) subscriptions++;
              else profiles += source.profiles.size();
              summary
                  .append(
                      source.kind.equals("subscription")
                          ? tr("اشتراک: ", "Subscription: ")
                          : tr("گروه: ", "Group: "))
                  .append(displayLabel(source.name))
                  .append('\n');
            }
            summary.insert(
                0,
                subscriptions
                    + tr(" اشتراک، ", " subscriptions, ")
                    + profiles
                    + tr(" کانفیگ\n\n", " configurations\n\n"));
            runOnUiThread(
                () -> {
                  LinearLayout box = column();
                  box.setPadding(dp(22), dp(8), dp(22), dp(8));
                  ScrollView preview=new ScrollView(this);
                  preview.addView(label(summary.toString(),14,palette.ink));
                  box.addView(preview,new LinearLayout.LayoutParams(-1,dp(180)));
                  CheckBox settings = new CheckBox(this);
                  settings.setText(
                      tr(
                          "تنظیمات مشترک هم اعمال شوند (اختیاری)",
                          "Apply shared settings (optional)"));
                  settings.setTextColor(palette.ink);
                  settings.setChecked(false);
                  settings.setEnabled(envelope.features.length() > 0);
                  box.addView(settings);
                  box.addView(
                      label(
                          tr(
                              "ورود، افزایشی است؛ VPN و اطلاعات قبلی تغییر نمی‌کنند. تنظیمات"
                                  + " پشتیبانی‌نشده فعال نمی‌شوند.",
                              "Import adds data. It does not change the active VPN or delete"
                                  + " existing profiles. Unsupported settings are not enabled."),
                          11,
                          palette.muted));
                  new AlertDialog.Builder(this)
                      .setTitle(tr("پیش‌نمایش انتقال", "Transfer preview"))
                      .setView(box)
                      .setPositiveButton(
                          tr("تأیید و افزودن", "Confirm & add"),
                          (d, w) -> {
                            if (!receiveText.getText().toString().equals(snapshot)) {
                              message(tr("متن تغییر کرده؛ دوباره پیش‌نمایش بگیر", "Input changed; preview it again"));return;
                            }
                            boolean apply=settings.isChecked();
                            io.execute(() -> {
                              try {
                                int count=store.importTransfer(envelope,apply);
                                runOnUiThread(() -> { setResult(RESULT_OK);finish();
                                  message(count+tr(" مورد به گروه اضافه شد", " items added to the group")); });
                              } catch(Exception error) {
                                runOnUiThread(() -> message(tr("ورود انجام نشد؛ بسته یا متن را دوباره بررسی کن", "Import failed; review the package and try again")));
                              }
                            });
                          })
                      .setNegativeButton(tr("انصراف", "Cancel"), null)
                      .show();
                });
          } catch (Exception error) {
            runOnUiThread(
                () ->
                    message(
                        tr(
                            "بسته معتبر نیست یا نسخه و اندازه پشتیبانی نمی‌شود",
                            "Invalid transfer, unsupported version or size limit exceeded")));
          }
        });
  }

  void readFile(Uri uri) {
    io.execute(
        () -> {
          try (InputStream in = getContentResolver().openInputStream(uri)) {
            String text = TransferCodec.utf8(TransferCodec.read(in, TransferCodec.MAX_JSON));
            runOnUiThread(
                () -> {
                  receive = true;
                  render();
                  receiveText.setText(text);
                });
          } catch (Exception e) {
            runOnUiThread(
                () ->
                    message(
                        tr(
                            "فایل خوانده نشد یا بزرگ است",
                            "Cannot read file or size limit exceeded")));
          }
        });
  }

  void readImage(Uri uri) {
    io.execute(
        () -> {
          try {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
              BitmapFactory.decodeStream(in, null, options);
            }
            int sample = 1;
            while (Math.max(options.outWidth, options.outHeight) / sample > 1600) sample *= 2;
            options.inJustDecodeBounds = false;
            options.inSampleSize = sample;
            Bitmap bitmap;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
              bitmap = BitmapFactory.decodeStream(in, null, options);
            }
            if (bitmap == null) throw new IOException();
            int[] pixels = new int[bitmap.getWidth() * bitmap.getHeight()];
            bitmap.getPixels(
                pixels, 0, bitmap.getWidth(), 0, 0, bitmap.getWidth(), bitmap.getHeight());
            Result result =
                new MultiFormatReader()
                    .decode(
                        new BinaryBitmap(
                            new HybridBinarizer(
                                new RGBLuminanceSource(
                                    bitmap.getWidth(), bitmap.getHeight(), pixels))));
            bitmap.recycle();
            runOnUiThread(() -> receiveText.setText(result.getText()));
          } catch (Exception e) {
            runOnUiThread(
                () -> message(tr("QR معتبری در تصویر پیدا نشد", "No valid QR found in the image")));
          }
        });
  }

  @Override
  protected void onActivityResult(int request, int result, Intent data) {
    super.onActivityResult(request, result, data);
    if (result != RESULT_OK || data == null) return;
    if (request == 31) {
      receiveText.setText(data.getStringExtra("text"));
    } else if (request == 32 && data.getData() != null) readFile(data.getData());
    else if (request == 34 && data.getData() != null) readImage(data.getData());
    else if (request == 33 && data.getData() != null) {
      final String file = outputFile;
      io.execute(
          () -> {
            try (OutputStream out = getContentResolver().openOutputStream(data.getData())) {
              out.write(file.getBytes(StandardCharsets.UTF_8));
              runOnUiThread(
                  () ->
                      message(tr("فایل ذخیره شد؛ خصوصی نگهش دار", "File saved; keep it private")));
            } catch (Exception e) {
              runOnUiThread(() -> message(tr("فایل ذخیره نشد", "Could not save file")));
            }
          });
    }
  }

  void message(String value) {
    Toast.makeText(this, value, Toast.LENGTH_LONG).show();
  }
}
