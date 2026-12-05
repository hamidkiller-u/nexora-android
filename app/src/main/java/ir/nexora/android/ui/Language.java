package ir.nexora.android.ui;

import android.content.Context;

public final class Language {
  public static volatile boolean english;
  private static org.json.JSONObject dictionary = new org.json.JSONObject();

  public static void load(Context context) {
    try (java.io.InputStream in = context.getAssets().open("en.json")) {
      java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
      byte[] b = new byte[4096];
      int n;
      while ((n = in.read(b)) != -1) out.write(b, 0, n);
      dictionary = new org.json.JSONObject(out.toString("UTF-8"));
    } catch (Exception ignored) {
    }
    english = "en".equals(context.getSharedPreferences("settings", 0).getString("language", "fa"));
  }

  public static String t(String fa) {
    if (!english) return fa;
    String key = fa.trim().replaceAll("\\s+", " ");
    return dictionary.optString(fa, dictionary.optString(key, fa));
  }

  public static String tr(String fa, String en) {
    return english ? en : fa;
  }
}
