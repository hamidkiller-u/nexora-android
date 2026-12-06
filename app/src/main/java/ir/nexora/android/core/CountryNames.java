package ir.nexora.android.core;

import java.util.*;
import java.util.regex.*;

/** Presentation only: original names, links and exports remain untouched. */
public final class CountryNames {
  private static final Locale FA = Locale.forLanguageTag("fa");
  public static String country(String name) {
    int[] points = name.codePoints().toArray();
    for (int i=0;i+1<points.length;i++)
      if (points[i]>=0x1F1E6 && points[i]<=0x1F1FF && points[i+1]>=0x1F1E6 && points[i+1]<=0x1F1FF)
        return ""+(char)('A'+points[i]-0x1F1E6)+(char)('A'+points[i+1]-0x1F1E6);
    if (Pattern.compile("(?i)(?<![a-z])UK(?![a-z])").matcher(name).find()) return "GB";
    for (String code : Locale.getISOCountries())
      if (Pattern.compile("(?i)(?<![a-z])"+code+"(?![a-z])").matcher(name).find()) return code;
    for (String code : Locale.getISOCountries())
      if (Pattern.compile("(?i)(?<![a-z])"+Pattern.quote(new Locale("",code).getDisplayCountry(Locale.ENGLISH))+"(?![a-z])").matcher(name).find()) return code;
    for (String code : Locale.getISOCountries())
      if (Pattern.compile("(?<![\\p{L}])"+Pattern.quote(new Locale("",code).getDisplayCountry(FA))+"(?![\\p{L}])").matcher(name).find()) return code;
    return "";
  }
  public static String title(String name) {
    String code=country(name);
    String clean=name.replaceAll("[\\x{1F1E6}-\\x{1F1FF}]", "");
    if(!code.isEmpty()) {
      Locale locale=new Locale("",code);
      clean=clean.replace(locale.getDisplayCountry(FA), "");
      clean=clean.replaceAll("(?i)(?<![a-z])"+Pattern.quote(locale.getDisplayCountry(Locale.ENGLISH))+"(?![a-z])", "");
      clean=clean.replaceAll("(?i)(?<![a-z])"+code+"(?![a-z])", "");
    }
    clean=clean.replaceAll("^[\\s·•|:—-]+|[\\s·•|:—-]+$", "").replaceAll("\\s+", " ").trim();
    return clean.isEmpty() ? "Server" : clean;
  }
  public static String display(String name, boolean translate, boolean english) {
    if (!translate) return name;
    String code = country(name);
    if (code.isEmpty()) return name;
    Locale locale = new Locale("", code);
    String local = locale.getDisplayCountry(english ? Locale.ENGLISH : FA);
    String persian = name.replace(locale.getDisplayCountry(FA), "")
        .replaceAll("[^\\p{InArabic}\\s‌]", " ").replaceAll("\\s+", " ").trim();
    String flag = new String(Character.toChars(0x1F1E6+code.charAt(0)-'A'))
        + new String(Character.toChars(0x1F1E6+code.charAt(1)-'A'));
    return flag+" "+local+(persian.isEmpty()?"":" · "+persian);
  }

  /** Country stays in its own badge; translating a label never changes the saved profile. */
  public static String label(String name, boolean translate, boolean english) {
    String result = title(name);
    if (result.equals("Server")) return english ? "Server" : "سرور";
    if (!translate || english) return result;
    String[][] words = {{"server", "سرور"}, {"premium", "ویژه"}, {"free", "رایگان"},
        {"direct", "مستقیم"}, {"automatic", "خودکار"}, {"auto", "خودکار"},
        {"backup", "پشتیبان"}, {"gaming", "بازی"}, {"fast", "سریع"}, {"test", "تست"}};
    for (String[] word : words)
      result = result.replaceAll("(?i)(?<![\\p{L}])" + word[0] + "(?![\\p{L}])", word[1]);
    return result;
  }
}
