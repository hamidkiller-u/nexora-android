package ir.nexora.android.ui;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.hardware.Camera;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import com.google.zxing.*;
import com.google.zxing.common.HybridBinarizer;
import java.util.*;
import java.util.concurrent.*;

/** Camera frames never leave the device. Camera permission is requested only on this screen. */
@SuppressWarnings("deprecation")
public final class QrActivity extends Activity
    implements SurfaceHolder.Callback, Camera.PreviewCallback {
  private Camera camera;
  private SurfaceView preview;
  private volatile boolean decoding, finished;
  private final ExecutorService decoder = Executors.newSingleThreadExecutor();

  @Override
  public void onCreate(Bundle b) {
    super.onCreate(b);
    if (ir.nexora.android.core.UpdateGate.redirect(this)) return;
    Language.load(this);
    LinearLayout root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setGravity(Gravity.CENTER);
    root.setBackgroundColor(MainActivity.BG);
    root.setPadding(24, 24, 24, 24);
    root.setFitsSystemWindows(true);
    TextView title = new TextView(this);
    title.setText(Language.tr("اسکن کانفیگ", "Scan configuration"));
    title.setTextSize(23);
    title.setTextColor(MainActivity.INK);
    title.setGravity(Gravity.CENTER);
    root.addView(title);
    TextView help = new TextView(this);
    help.setText(Language.tr("کد QR را درون قاب قرار دهید", "Place the QR code inside the frame"));
    help.setTextColor(MainActivity.MUTED);
    help.setGravity(Gravity.CENTER);
    help.setPadding(12, 18, 12, 24);
    root.addView(help);
    FrameLayout frame = new FrameLayout(this);
    int side =
        Math.min(
            getResources().getDisplayMetrics().widthPixels - 72,
            (int) (300 * getResources().getDisplayMetrics().density));
    preview = new SurfaceView(this);
    frame.addView(preview, new FrameLayout.LayoutParams(-1, -1));
    frame.addView(new ScannerFrame(this), new FrameLayout.LayoutParams(-1, -1));
    root.addView(frame, new LinearLayout.LayoutParams(side, side));
    TextView privateNote = new TextView(this);
    privateNote.setText(
        Language.tr(
            "تصویر دوربین فقط روی دستگاه پردازش می‌شود",
            "Camera frames are processed only on your device"));
    privateNote.setTextColor(MainActivity.MUTED);
    privateNote.setGravity(Gravity.CENTER);
    privateNote.setPadding(12, 24, 12, 24);
    root.addView(privateNote);
    Button back = new Button(this);
    back.setText(Language.tr(Language.t("انصراف"), "Cancel"));
    back.setOnClickListener(v -> finish());
    root.addView(back);
    setContentView(root);
    preview.getHolder().addCallback(this);
    if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED)
      requestPermissions(new String[] {Manifest.permission.CAMERA}, 1);
  }

  @Override
  public void onRequestPermissionsResult(int req, String[] permissions, int[] result) {
    super.onRequestPermissionsResult(req, permissions, result);
    if (result.length > 0 && result[0] == PackageManager.PERMISSION_GRANTED) open();
    else {
      Toast.makeText(
              this,
              Language.t("بدون مجوز دوربین می‌توانید لینک را از کلیپ‌بورد وارد کنید"),
              Toast.LENGTH_LONG)
          .show();
      finish();
    }
  }

  private void open() {
    if (camera != null
        || !preview.getHolder().getSurface().isValid()
        || checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED)
      return;
    try {
      camera = Camera.open();
      Camera.Parameters p = camera.getParameters();
      if (p.getSupportedFocusModes().contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE))
        p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
      java.util.List<Camera.Size> sizes = p.getSupportedPreviewSizes();
      Camera.Size best = sizes.get(0);
      for (Camera.Size s : sizes)
        if (s.width >= 640
            && s.width <= 1280
            && Math.abs(s.width - 960) < Math.abs(best.width - 960)) best = s;
      p.setPreviewSize(best.width, best.height);
      camera.setParameters(p);
      camera.setDisplayOrientation(90);
      camera.setPreviewDisplay(preview.getHolder());
      camera.setPreviewCallback(this);
      camera.startPreview();
    } catch (Exception e) {
      release();
      Toast.makeText(this, Language.t("دوربین در دسترس نیست"), Toast.LENGTH_LONG).show();
      finish();
    }
  }

  @Override
  public void onPreviewFrame(byte[] data, Camera cam) {
    if (decoding || finished) return;
    decoding = true;
    Camera.Size size = cam.getParameters().getPreviewSize();
    byte[] copy = data.clone();
    decoder.execute(
        () -> {
          try {
            PlanarYUVLuminanceSource source =
                new PlanarYUVLuminanceSource(
                    copy,
                    size.width,
                    size.height,
                    (size.width - Math.min(size.width, size.height)) / 2,
                    (size.height - Math.min(size.width, size.height)) / 2,
                    Math.min(size.width, size.height),
                    Math.min(size.width, size.height),
                    false);
            MultiFormatReader reader = new MultiFormatReader();
            Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
            hints.put(
                DecodeHintType.POSSIBLE_FORMATS, Collections.singletonList(BarcodeFormat.QR_CODE));
            hints.put(DecodeHintType.TRY_HARDER, true);
            Result result = reader.decode(new BinaryBitmap(new HybridBinarizer(source)), hints);
            finished = true;
            runOnUiThread(
                () -> {
                  setResult(RESULT_OK, new Intent().putExtra("text", result.getText()));
                  finish();
                });
          } catch (Exception ignored) {
          } finally {
            decoding = false;
          }
        });
  }

  private static final class ScannerFrame extends View {
    private final android.graphics.Paint p = new android.graphics.Paint(3);

    ScannerFrame(Context c) {
      super(c);
    }

    @Override
    protected void onDraw(android.graphics.Canvas c) {
      float w = getWidth(), h = getHeight(), m = 5, len = w * .16f;
      p.setColor(MainActivity.GOLD);
      p.setStrokeWidth(5);
      p.setStyle(android.graphics.Paint.Style.STROKE);
      for (int i = 0; i < 4; i++) {
        c.save();
        c.rotate(i * 90, w / 2, h / 2);
        c.drawLine(m, m, m + len, m, p);
        c.drawLine(m, m, m, m + len, p);
        c.restore();
      }
      p.setStrokeWidth(2);
      float y = 20 + (android.os.SystemClock.uptimeMillis() % 2400) / 2400f * (h - 40);
      c.drawLine(15, y, w - 15, y, p);
      postInvalidateDelayed(32);
    }
  }

  private void release() {
    if (camera != null) {
      camera.setPreviewCallback(null);
      camera.stopPreview();
      camera.release();
      camera = null;
    }
  }

  @Override
  protected void onResume() {
    super.onResume();
    if (preview != null) open();
  }

  @Override
  protected void onPause() {
    release();
    super.onPause();
  }

  @Override
  protected void onDestroy() {
    finished = true;
    decoder.shutdownNow();
    super.onDestroy();
  }

  @Override
  public void surfaceCreated(SurfaceHolder h) {
    open();
  }

  @Override
  public void surfaceChanged(SurfaceHolder h, int f, int w, int v) {}

  @Override
  public void surfaceDestroyed(SurfaceHolder h) {
    release();
  }
}
