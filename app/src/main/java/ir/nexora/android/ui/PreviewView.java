package ir.nexora.android.ui;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Miniature app surfaces show the actual theme colors and server geometry. */
public final class PreviewView extends View {
  private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  private final int index;
  private final String layout;
  public PreviewView(Context c,int index,String layout){super(c);this.index=index;this.layout=layout;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
  private void box(Canvas c,float x,float y,float w,float h,int color,float radius){p.setColor(color);c.drawRoundRect(x,y,x+w,y+h,radius,radius,p);}
  protected void onDraw(Canvas c){
    c.save();float scale=Math.min(getWidth()/180f,getHeight()/105f);c.translate((getWidth()-180*scale)/2,(getHeight()-105*scale)/2);c.scale(scale,scale);
    int bg=Palette.color(index,0),card=Palette.color(index,1),accent=Palette.accent(index),ink=Palette.color(index,3),muted=Palette.color(index,4);
    box(c,0,0,180,105,bg,10);
    if(layout.equals("theme")){
      box(c,10,10,50,5,ink,2);box(c,10,20,34,3,muted,1);
      p.setColor(accent);c.drawCircle(90,51,20,p);
      p.setColor(bg);p.setStrokeWidth(4);p.setStrokeCap(Paint.Cap.ROUND);
      c.drawLine(83,60,83,42,p);c.drawLine(83,42,97,60,p);c.drawLine(97,60,97,42,p);
      box(c,12,80,156,17,card,5);box(c,23,86,40,4,accent,2);box(c,78,86,30,4,muted,2);box(c,126,86,30,4,muted,2);
    }else{
      int cols=layout.equals("grid")?2:1, rows=layout.equals("compact")?4:layout.equals("readable")?2:3;
      float width=(160-(cols-1)*6f)/cols,height=(85-(rows-1)*5f)/rows;
      for(int r=0;r<rows;r++)for(int col=0;col<cols;col++){
        float x=10+col*(width+6),y=10+r*(height+5);box(c,x,y,width,height,card,4);
        box(c,x+7,y+6,width*.54f,3,ink,1);box(c,x+7,y+height-7,width*.3f,2,accent,1);
        p.setColor(accent);c.drawCircle(x+width-8,y+8,2,p);
      }
    }
    c.restore();
  }
}
