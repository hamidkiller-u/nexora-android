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
  private boolean decoding, finished;
  private final ExecutorService decoder = Executors.newSingleThreadExecutor();

  @Override
  public void onCreate(Bundle b) {
    super.onCreate(b);
    LinearLayout root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(MainActivity.BG);
    TextView title = new TextView(this);
    title.setText("QR کانفیگ را مقابل دوربین بگیرید");
    title.setTextColor(MainActivity.INK);
    title.setTextSize(18);
    title.setGravity(Gravity.CENTER);
    title.setPadding(16, 24, 16, 24);
    root.addView(title);
    preview = new SurfaceView(this);
    root.addView(preview, new LinearLayout.LayoutParams(-1, 0, 1));
    Button back = new Button(this);
    back.setText("انصراف");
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
              this, "بدون مجوز دوربین می‌توانید لینک را از کلیپ‌بورد وارد کنید", Toast.LENGTH_LONG)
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
      Toast.makeText(this, "دوربین در دسترس نیست", Toast.LENGTH_LONG).show();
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
                    copy, size.width, size.height, 0, 0, size.width, size.height, false);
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
