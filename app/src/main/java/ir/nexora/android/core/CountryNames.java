package ir.nexora.android.core;

import java.util.*;
import java.util.regex.*;

/** Presentation only: original names, links and exports remain untouched. */
public final class CountryNames {
  private static final Locale FA = Locale.forLanguageTag("fa");
  private static final Map<String,String> NAMES = new HashMap<>();
  private static final Map<String,String> CACHE = Collections.synchronizedMap(
      new LinkedHashMap<String,String>(256,.75f,true) {
        protected boolean removeEldestEntry(Map.Entry<String,String> entry) { return size()>4096; }
      });
  private static final Map<String,String> LABEL_CACHE=Collections.synchronizedMap(new LinkedHashMap<String,String>(256,.75f,true){
    protected boolean removeEldestEntry(Map.Entry<String,String> entry){return size()>4096;}
  });
  public static String flag(String name) {
    String code=country(name);if(code.length()!=2)return "";
    return new String(Character.toChars(0x1F1E6+code.charAt(0)-'A'))+new String(Character.toChars(0x1F1E6+code.charAt(1)-'A'));
  }
  public static String withoutFlags(String name){return name.replaceAll("[\\x{1F1E6}-\\x{1F1FF}]", "").trim();}
  private static final Pattern NAME_PATTERN, CODE_PATTERN;
  static {
    List<String> names = new ArrayList<>();
    for (String code : Locale.getISOCountries()) {
      Locale locale = new Locale("", code);
      for (Locale language : new Locale[]{Locale.ENGLISH, FA})
        NAMES.put(locale.getDisplayCountry(language).toLowerCase(Locale.ROOT), code);
    }
    String[][] aliases = {{"UK","GB"},{"USA","US"},{"UAE","AE"},{"Russia","RU"},
        {"Turkey","TR"},{"Türkiye","TR"},{"South Korea","KR"},{"London","GB"},
        {"Frankfurt","DE"},{"Berlin","DE"},{"Amsterdam","NL"},{"Paris","FR"},
        {"Helsinki","FI"},{"Istanbul","TR"},{"Dubai","AE"},{"Singapore","SG"},
        {"New York","US"},{"Los Angeles","US"},{"Toronto","CA"},{"Tokyo","JP"}};
    for (String[] alias : aliases) NAMES.put(alias[0].toLowerCase(Locale.ROOT),alias[1]);
    names.addAll(NAMES.keySet()); names.sort(Comparator.comparingInt(String::length).reversed());
    List<String> escaped = new ArrayList<>(); for (String name : names) escaped.add(Pattern.quote(name));
    NAME_PATTERN = Pattern.compile("(?<![\\p{L}])("+String.join("|",escaped)+")(?![\\p{L}])",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
    CODE_PATTERN = Pattern.compile("(?<![a-zA-Z])("+String.join("|",Locale.getISOCountries())+")(?![a-zA-Z])",Pattern.CASE_INSENSITIVE);
  }
  public static String country(String name) {
    String cached=CACHE.get(name); if(cached!=null)return cached;
    String result="";
    int[] points=name.codePoints().toArray();
    for(int i=0;i+1<points.length;i++)
      if(points[i]>=0x1F1E6 && points[i]<=0x1F1FF && points[i+1]>=0x1F1E6 && points[i+1]<=0x1F1FF) {
        result=""+(char)('A'+points[i]-0x1F1E6)+(char)('A'+points[i+1]-0x1F1E6); break;
      }
    if(result.isEmpty()) { Matcher match=NAME_PATTERN.matcher(name); if(match.find())result=NAMES.get(match.group().toLowerCase(Locale.ROOT)); }
    if(result.isEmpty()) { Matcher match=CODE_PATTERN.matcher(name); if(match.find())result=match.group().toUpperCase(Locale.ROOT); }
    CACHE.put(name,result); return result;
  }
  public static String title(String name) {
    String code=country(name);
    String clean=name.replaceAll("[\\x{1F1E6}-\\x{1F1FF}]", "");
    if(!code.isEmpty()) {
      Locale locale=new Locale("",code);
      clean=clean.replace(locale.getDisplayCountry(FA), "");
      clean=clean.replaceAll("(?i)(?<![a-z])"+Pattern.quote(locale.getDisplayCountry(Locale.ENGLISH))+"(?![a-z])", "");
      clean=clean.replaceAll("(?i)(?<![a-z])"+code+"(?![a-z])", "");
      Matcher alias=NAME_PATTERN.matcher(clean);
      StringBuffer stripped=new StringBuffer();
      while(alias.find()) alias.appendReplacement(stripped,code.equals(NAMES.get(alias.group().toLowerCase(Locale.ROOT)))?"":Matcher.quoteReplacement(alias.group()));
      alias.appendTail(stripped);clean=stripped.toString();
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

  /** Translate the actual title; raw profile/export text is never changed. */
  public static String label(String name, boolean translate, boolean english) {
    if (!translate) return name;
    String key=(english?"en:":"fa:")+name;String cached=LABEL_CACHE.get(key);if(cached!=null)return cached;
    String result=translatedLabel(name,english);LABEL_CACHE.put(key,result);return result;
  }
  private static String translatedLabel(String name,boolean english) {
    Locale language = english ? Locale.ENGLISH : FA;
    Matcher match = NAME_PATTERN.matcher(name);
    StringBuffer translated = new StringBuffer();
    while (match.find()) {
      String code = NAMES.get(match.group().toLowerCase(Locale.ROOT));
      match.appendReplacement(translated, Matcher.quoteReplacement(new Locale("", code).getDisplayCountry(language)));
    }
    match.appendTail(translated);
    match = CODE_PATTERN.matcher(translated.toString());
    translated = new StringBuffer();
    while (match.find()) {
      String code = match.group();
      // Only uppercase standalone codes are country labels, never ordinary words like "in".
      match.appendReplacement(translated, Matcher.quoteReplacement(code.equals(code.toUpperCase(Locale.ROOT))
          ? new Locale("", code).getDisplayCountry(language) : code));
    }
    match.appendTail(translated);
    String result = translated.toString();
    result = result.replaceAll("\\s+", " ").trim();
    String country = country(name);
    if (!country.isEmpty()) {
      String local = new Locale("", country).getDisplayCountry(language);
      result = result.replaceAll("(?:" + Pattern.quote(local) + "[\\s—-]+){2,}", java.util.regex.Matcher.quoteReplacement(local + " "));
    }
    if (english) return result;
    String[][] words = {{"half-price", "نیم‌بها"}, {"half price", "نیم‌بها"}, {"server", "سرور"}, {"premium", "ویژه"}, {"free", "رایگان"},
        {"direct", "مستقیم"}, {"automatic", "خودکار"}, {"auto", "خودکار"},
        {"backup", "پشتیبان"}, {"unlimited", "نامحدود"}, {"stable", "پایدار"}, {"recommended", "پیشنهادی"}, {"mobile", "موبایل"}, {"private", "خصوصی"}, {"public", "عمومی"}, {"secure", "امن"}, {"speed", "سرعت"}, {"gaming", "بازی"}, {"fast", "سریع"}, {"test", "تست"}};
    for (String[] word : words)
      result = result.replaceAll("(?i)(?<![\\p{L}])" + word[0] + "(?![\\p{L}])", word[1]);
    return result;
  }
}
