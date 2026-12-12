package ir.nexora.android.ui;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import ir.nexora.android.R;

/** Original brand artwork, with animation driven only while the view is visible. */
public final class BrandView extends View {
  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
  private final Bitmap logo;
  public boolean power, connected, busy, motion = true;
  public int accent = 0xffffb52e, surface = 0xff211b14, ink = 0xfff2ece1;
  public String geometry = "circle";

  public BrandView(Context c, boolean power) {
    super(c);
    this.power = power;
    logo = BitmapFactory.decodeResource(getResources(), R.drawable.nexora_mark);
  }

  @Override
  protected void onDraw(Canvas c) {
    super.onDraw(c);
    float x = getWidth() / 2f, y = getHeight() / 2f, r = Math.min(x, y) * .80f;
    long now = android.os.SystemClock.uptimeMillis();
    float wave = motion && (busy || connected) ? (float) ((Math.sin(now / 850.0) + 1) / 2) : .35f;
    int color = connected ? (Palette.contrast(0xff287741,surface)>=3?0xff287741:0xff83d3a0) : accent;
    if (power) {
      paint.setStyle(Paint.Style.FILL);
      paint.setShader(
          new RadialGradient(
              x,
              y,
              r * 1.24f,
              new int[] {(Math.round((.07f + .08f * wave) * 255) << 24) | (color & 0xffffff), 0},
              null,
              Shader.TileMode.CLAMP));
      c.drawCircle(x, y, r * 1.24f, paint);
      paint.setShader(null);
      Path face = face(x, y, r);
      paint.setColor(surface);
      c.drawPath(face, paint);
      paint.setStyle(Paint.Style.STROKE);
      paint.setStrokeWidth(r * .018f);
      paint.setColor((0x80 << 24) | (color & 0xffffff));
      c.drawPath(face, paint);
      if (busy) {
        paint.setStrokeWidth(r * .036f);
        paint.setColor(color);
        c.drawArc(x - r, y - r, x + r, y + r, (now % 1800) / 5f, 95, false, paint);
      }
      if (connected) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2);
        paint.setColor(0x4053D3A0);
        c.drawCircle(x, y, r * (1.06f+.06f*wave), paint);
      }
    }
    paint.setStyle(Paint.Style.FILL);
    paint.setColor(Color.WHITE);
    float size = power ? r * .84f : Math.min(getWidth(), getHeight()) * .83f;
    c.drawBitmap(
        logo, null, new RectF(x - size / 2, y - size / 2, x + size / 2, y + size / 2), paint);
    if (power && (busy || connected) && motion && isShown() && getWindowVisibility() == VISIBLE)
      postInvalidateDelayed(24);
  }

  private Path face(float x, float y, float r) {
    Path p = new Path();
    switch (geometry) {
      case "rounded":
        p.addRoundRect(x - r, y - r, x + r, y + r, r * .3f, r * .3f, Path.Direction.CW);
        break;
      case "hexagon":
        for (int i = 0; i < 6; i++) {
          double a = Math.PI / 3 * i - Math.PI / 2;
          float px = x + (float) Math.cos(a) * r, py = y + (float) Math.sin(a) * r;
          if (i == 0) p.moveTo(px, py);
          else p.lineTo(px, py);
        }
        p.close();
        break;
      case "shield":
        p.moveTo(x, y - r);
        p.lineTo(x + r, y - r * .6f);
        p.lineTo(x + r * .85f, y + r * .35f);
        p.quadTo(x + r * .6f, y + r * .8f, x, y + r);
        p.quadTo(x - r * .6f, y + r * .8f, x - r * .85f, y + r * .35f);
        p.lineTo(x - r, y - r * .6f);
        p.close();
        break;
      default:
        p.addCircle(x, y, r, Path.Direction.CW);
    }
    return p;
  }

  @Override
  public boolean onTouchEvent(MotionEvent event) {
    if (power && motion) {
      if (event.getAction() == MotionEvent.ACTION_DOWN)
        animate().scaleX(.94f).scaleY(.94f).setDuration(100).start();
      else if (event.getAction() == MotionEvent.ACTION_UP
          || event.getAction() == MotionEvent.ACTION_CANCEL)
        animate()
            .scaleX(1)
            .scaleY(1)
            .setDuration(230)
            .setInterpolator(new android.view.animation.OvershootInterpolator())
            .start();
    }
    return super.onTouchEvent(event);
  }
}
