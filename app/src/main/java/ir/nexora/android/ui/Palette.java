package ir.nexora.android.ui;

import android.content.SharedPreferences;
import android.graphics.Color;

/** The original Android palette is always the default; Windows palettes are additional choices. */
public final class Palette {
  public static final String[] KEYS = {
    "original",
    "ocean",
    "gold",
    "violet",
    "cedar",
    "ember",
    "magenta",
    "lime",
    "daylight",
    "linen",
    "chalk"
  };
  public static final String[] FA = {
    "اصلی Nexora",
    "اقیانوس",
    "طلایی",
    "بنفشه",
    "سرو",
    "اخگر",
    "ارغوانی",
    "لیمویی",
    "روشنای روز",
    "کتان",
    "گچی"
  };
  public static final String[] EN = {
    "Nexora original",
    "Ocean",
    "Gold",
    "Violet",
    "Cedar",
    "Ember",
    "Magenta",
    "Lime",
    "Daylight",
    "Linen",
    "Chalk"
  };
  private static final String[][] COLORS = {
    {"#140F08", "#211B14", "#FFB52E", "#F2ECE1", "#9D9485", "#413729"},
    {"#0B1220", "#111A2B", "#22D3EE", "#E6EDF7", "#8B9BB4", "#22304A"},
    {"#08090B", "#131619", "#F0B90B", "#EAECEF", "#8A939C", "#333A42"},
    {"#100D1C", "#1A162E", "#A78BFA", "#EDE9FE", "#9C93B8", "#352C57"},
    {"#0A120D", "#111B15", "#5FCB86", "#E4F1E8", "#87A18F", "#22352A"},
    {"#0A0908", "#141110", "#FB923C", "#F7F1EC", "#9A8E86", "#2E2622"},
    {"#120A14", "#1D0F21", "#F472B6", "#FBE8F3", "#AE90A5", "#3A2340"},
    {"#0B0D08", "#141810", "#A3E635", "#EDF3E4", "#93A084", "#2A3320"},
    {"#F5F7FB", "#FFFFFF", "#0E7490", "#111827", "#5A6678", "#D7DEE9"},
    {"#FAF6EF", "#FFFDF8", "#B45309", "#2A2318", "#6E6353", "#E4DAC7"},
    {"#F3F4F6", "#FFFFFF", "#3F4C5E", "#171A20", "#5C6675", "#CFD4DC"}
  };
  public final int bg, card, accent, ink, muted, line;
  public final boolean light;

  public Palette(SharedPreferences prefs, boolean systemLight) {
    int index = index(prefs.getString("theme", "original"));
    String mode = prefs.getString("appearanceMode", "theme");
    boolean forceLight = mode.equals("light") || (mode.equals("system") && systemLight);
    boolean forceDark = mode.equals("dark") || (mode.equals("system") && !systemLight);
    int surface = forceLight ? 8 : forceDark && index >= 8 ? 0 : index;
    String[] c = COLORS[surface];
    bg = Color.parseColor(c[0]);
    card = Color.parseColor(c[1]);
    ink = Color.parseColor(c[3]);
    muted = Color.parseColor(c[4]);
    line = Color.parseColor(c[5]);
    int chosen = Color.parseColor(COLORS[index][2]);
    try {
      if (!prefs.getString("accent", "").isEmpty())
        chosen = Color.parseColor(prefs.getString("accent", ""));
    } catch (IllegalArgumentException ignored) {
    }
    if (surface >= 8 && (index < 8) && prefs.getString("accent", "").isEmpty())
      chosen = Color.parseColor(COLORS[8][2]);
    // Accents are also used for text and outlines on both surfaces.
    accent = readableAccent(chosen,bg,card,surface>=8);
    light = surface >= 8;
  }

  public static int index(String key) {
    for (int i = 0; i < KEYS.length; i++) if (KEYS[i].equals(key)) return i;
    return 0;
  }

  public static int accent(int index) {
    return Color.parseColor(COLORS[index][2]);
  }

  public static int color(int index, int role) {
    return Color.parseColor(COLORS[index][role]);
  }

  public int tint(float alpha) {
    return (Math.round(alpha * 255) << 24) | (accent & 0xffffff);
  }
  public static double contrast(int a,int b){double x=luminance(a),y=luminance(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
  private static double luminance(int color){double sum=0;double[] weights={.2126,.7152,.0722};int[] channels={Color.red(color),Color.green(color),Color.blue(color)};for(int i=0;i<3;i++){double value=channels[i]/255.0;sum+=weights[i]*(value<=.04045?value/12.92:Math.pow((value+.055)/1.055,2.4));}return sum;}
  private static int readableAccent(int color,int bg,int card,boolean light){
    int result=color;
    for(int i=0;i<30&&(contrast(result,bg)<4.5||contrast(result,card)<4.5);i++){
      int target=light?0:255;result=Color.rgb(Math.round(Color.red(result)*.92f+target*.08f),Math.round(Color.green(result)*.92f+target*.08f),Math.round(Color.blue(result)*.92f+target*.08f));
    }
    return result;
  }
}
