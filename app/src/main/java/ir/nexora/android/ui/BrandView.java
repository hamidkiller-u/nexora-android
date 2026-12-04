package ir.nexora.android.ui;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Vector drawing stays sharp at every density; no screenshot is embedded in the UI. */
public final class BrandView extends View {
  private final Paint paint = new Paint(3);
  public boolean power, connected, busy;
  public int accent = 0xFFFFB52E;

  public BrandView(Context c, boolean power) {
    super(c);
    this.power = power;
    setLayerType(View.LAYER_TYPE_SOFTWARE, null);
  }

  @Override
  protected void onDraw(Canvas canvas) {
    super.onDraw(canvas);
    float w = getWidth(), h = getHeight(), cx = w / 2, cy = h / 2, r = Math.min(w, h) * .40f;
    int gold = connected ? Color.rgb(131, 211, 160) : accent;
    if (power) {
      paint.setShader(
          new RadialGradient(
              cx,
              cy,
              r * 1.28f,
              new int[] {0x002F200A, connected ? 0x2447A86D : 0x306B4D10, 0x002F200A},
              new float[] {0, .72f, 1},
              Shader.TileMode.CLAMP));
      canvas.drawCircle(cx, cy, r * 1.28f, paint);
      paint.setShader(null);
      paint.setStyle(Paint.Style.FILL);
      paint.setColor(0xFF221C13);
      canvas.drawCircle(cx, cy, r, paint);
      paint.setStyle(Paint.Style.STROKE);
      paint.setStrokeWidth(r * .035f);
      paint.setColor(connected ? 0x4048B479 : 0x405E471B);
      canvas.drawCircle(cx, cy, r, paint);
      paint.setStrokeWidth(r * .012f);
      paint.setColor(connected ? 0xFF54795B : 0xFF8B6527);
      canvas.drawCircle(cx, cy, r * .87f, paint);
      if (busy) {
        paint.setColor(gold);
        paint.setStrokeWidth(r * .025f);
        float start = (android.os.SystemClock.uptimeMillis() % 1800) / 5f;
        canvas.drawArc(cx - r, cy - r, cx + r, cy + r, start, 75, false, paint);
        postInvalidateDelayed(24);
      }
    }
    float size = power ? r * .85f : Math.min(w, h) * .7f;
    canvas.save();
    canvas.translate(cx - size / 2, cy - size * .55f);
    canvas.scale(size / 64, size / 64);
    Path shield = new Path();
    shield.moveTo(32, 3);
    shield.lineTo(58, 14);
    shield.lineTo(58, 36);
    shield.lineTo(32, 65);
    shield.lineTo(6, 36);
    shield.lineTo(6, 14);
    shield.close();
    paint.setShader(null);
    paint.setStyle(Paint.Style.STROKE);
    paint.setColor(gold);
    paint.setStrokeWidth(3.4f);
    paint.setStrokeJoin(Paint.Join.ROUND);
    paint.setStrokeCap(Paint.Cap.ROUND);
    canvas.drawPath(shield, paint);
    Path n = new Path();
    n.moveTo(18, 45);
    n.lineTo(18, 21);
    n.lineTo(45, 47);
    n.lineTo(45, 21);
    paint.setStrokeWidth(5.2f);
    canvas.drawPath(n, paint);
    canvas.restore();
    paint.setStyle(Paint.Style.FILL);
  }
}
