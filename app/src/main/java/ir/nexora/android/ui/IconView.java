package ir.nexora.android.ui;

import android.content.Context;
import android.graphics.*;
import android.view.View;

public final class IconView extends View {
  private final String type;
  private final Paint p = new Paint(3);
  private final int color;

  public IconView(Context c, String type, int color) {
    super(c);
    this.type = type;
    this.color = color;
  }

  @Override
  protected void onDraw(Canvas c) {
    float s = Math.min(getWidth(), getHeight()) * .49f;
    c.save();
    c.translate((getWidth() - s) / 2, (getHeight() - s) / 2);
    c.scale(s / 24, s / 24);
    p.setColor(color);
    p.setStrokeWidth(1.8f);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeJoin(Paint.Join.ROUND);
    p.setStrokeCap(Paint.Cap.ROUND);
    Path path = new Path();
    switch (type) {
      case "close":
        c.drawLine(6,6,18,18,p);c.drawLine(18,6,6,18,p);break;
      case "more":
        p.setStyle(Paint.Style.FILL);for(int y:new int[]{5,12,19})c.drawCircle(12,y,1.5f,p);break;
      case "link":
        c.save();c.rotate(-35,12,12);c.drawRoundRect(2,7,14,17,5,5,p);c.drawRoundRect(10,7,22,17,5,5,p);c.restore();break;
      case "file":
        path.moveTo(5,2);path.lineTo(14,2);path.lineTo(20,8);path.lineTo(20,22);path.lineTo(5,22);path.close();c.drawPath(path,p);c.drawLine(14,2,14,8,p);c.drawLine(14,8,20,8,p);break;
      case "terminal":
        c.drawRoundRect(2,3,22,21,3,3,p);c.drawLine(6,8,10,12,p);c.drawLine(10,12,6,16,p);c.drawLine(13,16,18,16,p);break;
      case "globe":
        c.drawCircle(12,12,10,p);c.drawOval(7,2,17,22,p);c.drawLine(2,12,22,12,p);break;
      case "sync":
        c.drawArc(3,3,21,21,215,135,false,p);c.drawArc(3,3,21,21,35,135,false,p);c.drawLine(21,3,21,8,p);c.drawLine(21,8,16,8,p);c.drawLine(3,21,3,16,p);c.drawLine(3,16,8,16,p);break;
      case "back":
        c.drawLine(16,5,8,12,p);c.drawLine(8,12,16,19,p);break;
      case "qr":
        c.drawRect(2, 2, 9, 9, p);
        c.drawRect(15, 2, 22, 9, p);
        c.drawRect(2, 15, 9, 22, p);
        c.drawLine(15, 15, 18, 15, p);
        c.drawLine(18, 15, 18, 22, p);
        c.drawLine(22, 18, 22, 22, p);
        c.drawLine(15, 22, 18, 22, p);
        break;
      case "clipboard":
        c.drawRoundRect(5, 4, 20, 22, 2, 2, p);
        p.setStyle(Paint.Style.FILL);
        c.drawRoundRect(9, 1, 15, 7, 2, 2, p);
        break;
      case "refresh":
        c.drawArc(3, 3, 21, 21, 40, 285, false, p);
        path.moveTo(21, 3);
        path.lineTo(21, 9);
        path.lineTo(15, 9);
        c.drawPath(path, p);
        break;
      case "bolt":
        p.setStyle(Paint.Style.FILL);
        path.moveTo(14, 1);
        path.lineTo(5, 14);
        path.lineTo(11, 14);
        path.lineTo(9, 23);
        path.lineTo(20, 9);
        path.lineTo(13, 9);
        path.close();
        c.drawPath(path, p);
        break;
      case "plus":
        c.drawLine(12, 4, 12, 20, p);
        c.drawLine(4, 12, 20, 12, p);
        break;
      case "home":
        path.moveTo(2, 11);
        path.lineTo(12, 3);
        path.lineTo(22, 11);
        path.moveTo(5, 10);
        path.lineTo(5, 21);
        path.lineTo(19, 21);
        path.lineTo(19, 10);
        c.drawPath(path, p);
        break;
      case "servers":
        c.drawRoundRect(3, 3, 21, 10, 2, 2, p);
        c.drawRoundRect(3, 14, 21, 21, 2, 2, p);
        c.drawCircle(7, 6.5f, .6f, p);
        c.drawCircle(7, 17.5f, .6f, p);
        break;
      case "settings":
        c.drawCircle(12, 12, 4, p);
        c.drawCircle(12, 12, 9, p);
        for (int i = 0; i < 8; i++) {
          c.save();
          c.rotate(i * 45, 12, 12);
          c.drawLine(12, 0, 12, 3, p);
          c.restore();
        }
        break;
      default:
        c.drawLine(7, 4, 16, 12, p);
        c.drawLine(16, 12, 7, 20, p);
    }
    c.restore();
  }
}
