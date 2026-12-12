package ir.nexora.android.core;

import java.util.*;
import java.util.regex.*;
import java.util.function.UnaryOperator;

/** Display-only translation, using Windows vocabulary and protected identifiers. */
public final class CountryNames {
  private static final Map<String,String> ALIASES=new HashMap<>(),FA=new HashMap<>(),EN=new HashMap<>(),TO_FA=new LinkedHashMap<>(),TO_EN=new LinkedHashMap<>();
  private static final Pattern PROTECTED=Pattern.compile("[a-zA-Z][a-zA-Z0-9+.-]*://\\S+|@[^\\s|]+|(?<![\\p{L}0-9])[a-zA-Z0-9][a-zA-Z0-9.-]*\\.[a-zA-Z]{2,}(?::[0-9]+)?(?:/\\S*)?");
  private static final Pattern COUNTRY,WORDS_FA,WORDS_EN,CODES,DUPLICATE_FA,DUPLICATE_EN;
  private static final Map<String,String> CACHE=Collections.synchronizedMap(new LinkedHashMap<String,String>(256,.75f,true){
    protected boolean removeEldestEntry(Map.Entry<String,String> e){return size()>4096;}
  });
  static {
    for(String[] row:LabelDictionary.COUNTRIES){String code=row[0].toUpperCase(Locale.ROOT);EN.put(code,row[1]);FA.put(code,row[2].replace("\\u200c","\u200c"));ALIASES.put(normal(row[1]),code);ALIASES.put(normal(row[2]),code);}
    for(String code:Locale.getISOCountries()){
      Locale country=new Locale("",code);
      EN.putIfAbsent(code,country.getDisplayCountry(Locale.ENGLISH));FA.putIfAbsent(code,country.getDisplayCountry(Locale.forLanguageTag("fa")));
      for(Locale language:new Locale[]{Locale.ENGLISH,Locale.forLanguageTag("fa")})ALIASES.putIfAbsent(normal(country.getDisplayCountry(language)),code);
      try{String iso3=country.getISO3Country().toLowerCase(Locale.ROOT);if(!iso3.equals("tls"))ALIASES.putIfAbsent(iso3,code);}catch(MissingResourceException ignored){}
    }
    for(String[] row:LabelDictionary.HINTS)ALIASES.putIfAbsent(normal(row[0]),row[1].toUpperCase(Locale.ROOT));
    for(String alias:new String[]{"germnay","germay","germanyy","deutschland"})ALIASES.put(normal(alias),"DE");
    for(String alias:new String[]{"finland","suomi"})ALIASES.put(normal(alias),"FI");
    for(String[] row:new String[][]{{"UK","GB"},{"USA","US"},{"UAE","AE"}})ALIASES.put(normal(row[0]),row[1]);
    for(String[] row:new String[][]{{"United States of America","US"},{"Russian Federation","RU"},{"Republic of Korea","KR"},{"Korea Republic of","KR"},{"South Korea","KR"},{"North Korea","KP"},{"Türkiye","TR"},{"Turkiye","TR"},{"Viet Nam","VN"},{"Czech Republic","CZ"},{"The Netherlands","NL"},{"Macao","MO"},{"United Kingdom of Great Britain and Northern Ireland","GB"},{"Great Britain","GB"},{"England","GB"},{"Holy See","VA"},{"Congo Kinshasa","CD"},{"Congo Brazzaville","CG"}})ALIASES.put(normal(row[0]),row[1]);
    FA.put("UN","سازمان ملل");
    for(String[] row:LabelDictionary.WORDS){String persian=row[1].replace("\\u200c","\u200c");TO_FA.putIfAbsent(normal(row[0]),persian);TO_EN.putIfAbsent(normal(persian),row[0]);}
    for(String[] row:new String[][]{{"half price","نیم‌بها"},{"half traffic","نیم‌بها"},{"gaming","بازی"},{"test","تست"},{"private","خصوصی"},{"public","عمومی"},{"secure","امن"},{"automatic","خودکار"},{"auto","خودکار"},{"speed","سرعت"}})TO_FA.put(normal(row[0]),row[1]);
    for(String[] row:new String[][]{{"new","جدید"},{"updated","به‌روز"},{"update","به‌روزرسانی"},{"recommended","پیشنهادی"},{"gaming","بازی"},{"low ping","پینگ کم"},{"high speed","سرعت بالا"},{"free server","سرور رایگان"},{"unlimited","نامحدود"},{"online","آنلاین"},{"offline","آفلاین"},{"connected","متصل"},{"disconnected","قطع"},{"expired","منقضی"},{"remaining","باقی‌مانده"},{"days","روز"},{"day","روز"}})TO_FA.put(normal(row[0]),row[1]);
    TO_EN.put(normal("ایرانسل"),"Irancell");TO_EN.put(normal("همراه اول"),"MCI");TO_EN.put(normal("نیم‌بها"),"Half price");TO_EN.put(normal("بدون تبلیغات"),"No ads");
    COUNTRY=pattern(ALIASES.keySet());WORDS_FA=pattern(TO_FA.keySet());WORDS_EN=pattern(TO_EN.keySet());
    DUPLICATE_FA=duplicatePattern(FA);DUPLICATE_EN=duplicatePattern(EN);
    CODES=Pattern.compile("(?<![\\p{L}])("+String.join("|",EN.keySet())+")(?![\\p{L}])",Pattern.CASE_INSENSITIVE);
  }
  private static String normal(String s){return s.replace('ي','ی').replace('ك','ک').replaceAll("[\\s_\\-\u200c]+"," ").trim().toLowerCase(Locale.ROOT);}
  private static String displayText(String value){
    if(value==null)return "";
    StringBuilder out=new StringBuilder();
    value.codePoints().forEach(cp->{
      // NFKC leaves negative squared/circled Latin letters unchanged (🅳🅴, 🅰...).
      if(cp>=0x1F170&&cp<=0x1F189)out.append((char)('A'+cp-0x1F170));
      else if(cp>=0x1F150&&cp<=0x1F169)out.append((char)('A'+cp-0x1F150));
      else out.appendCodePoint(cp);
    });
    return DisplayText.clean(out.toString());
  }
  private static Pattern pattern(Collection<String> keys){
    List<String> sorted=new ArrayList<>(keys);sorted.sort(Comparator.comparingInt(String::length).reversed());
    List<String> terms=new ArrayList<>();for(String key:sorted){List<String> parts=new ArrayList<>();for(String part:key.split(" "))parts.add(Pattern.quote(part));terms.add(String.join("[\\s_\\-\u200c]+",parts));}
    return Pattern.compile("(?<![\\p{L}])(?:"+String.join("|",terms)+")(?![\\p{L}])",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
  }
  private static String unprotected(String value,UnaryOperator<String> transform){
    Matcher m=PROTECTED.matcher(value);StringBuilder out=new StringBuilder();int start=0;
    while(m.find()){out.append(transform.apply(value.substring(start,m.start()))).append(m.group());start=m.end();}
    return out.append(transform.apply(value.substring(start))).toString();
  }
  private static boolean codeAllowed(String part,Matcher m){
    String code=m.group().toUpperCase(Locale.ROOT);
    // NO ADS is a qualifier, never Norway. Generic English words must not become countries.
    if(code.equals("NO")&&part.substring(m.end()).matches("(?is)^[\\s_-]+ads?\\b.*"))return false;
    if(code.equals("AD")&&part.substring(m.end()).matches("(?is)^[\\s_-]+free\\b.*"))return false;
    if(flagCode(part).equals(code))return true;
    return !Arrays.asList("IN","IS","IT","AS","AT","BE","BY","TO","DO","SO","ME","AM","ID","AD").contains(code) || (m.group().equals(code) && part.substring(0,m.start()).trim().isEmpty());
  }
  private static String flagCode(String name){int[] points=name.codePoints().toArray();for(int i=0;i+1<points.length;i++)if(points[i]>=0x1F1E6&&points[i]<=0x1F1FF&&points[i+1]>=0x1F1E6&&points[i+1]<=0x1F1FF){String code=""+(char)('A'+points[i]-0x1F1E6)+(char)('A'+points[i+1]-0x1F1E6);if(EN.containsKey(code))return code;}return "";}
  public static String country(String name){
    if(name==null)return "";
    String key="country:"+name,cached=CACHE.get(key);if(cached!=null)return cached;
    String result=findCountry(name);CACHE.put(key,result);return result;
  }
  private static String findCountry(String name){
    if(name==null)return "";name=displayText(name);String flag=flagCode(name);if(!flag.isEmpty())return flag;
    String clean=PROTECTED.matcher(name).replaceAll(" ");Matcher full=COUNTRY.matcher(clean);
    if(full.find())return ALIASES.get(normal(full.group()));
    Matcher code=CODES.matcher(clean);
    if(code.find()&&clean.substring(0,code.start()).trim().isEmpty()&&codeAllowed(clean,code))return code.group().toUpperCase(Locale.ROOT);
    Matcher m=COUNTRY.matcher(clean);if(m.find())return ALIASES.get(normal(m.group()));
    code.reset();while(code.find())if(codeAllowed(clean,code))return code.group().toUpperCase(Locale.ROOT);return "";
  }
  public static String flag(String name){String code=country(name);return code.isEmpty()?"":new String(Character.toChars(0x1F1E6+code.charAt(0)-'A'))+new String(Character.toChars(0x1F1E6+code.charAt(1)-'A'));}
  public static String withoutFlags(String name){return name.replaceAll("[\\x{1F1E6}-\\x{1F1FF}]","").trim();}
  public static String title(String name){
    String code=country(name);String clean=withoutFlags(name);Matcher m=COUNTRY.matcher(clean);StringBuffer out=new StringBuffer();
    while(m.find())m.appendReplacement(out,Matcher.quoteReplacement(code.equals(ALIASES.get(normal(m.group())))?"":m.group()));m.appendTail(out);
    clean=out.toString().replaceAll("(?<![\\p{L}])"+Pattern.quote(code)+"(?![\\p{L}])","").replaceAll("^[\\s·•|:—-]+|[\\s·•|:—-]+$","").replaceAll("\\s+"," ").trim();return clean.isEmpty()?"Server":clean;
  }
  public static String display(String name,boolean translate,boolean english){return label(name,translate,english);}
  public static String profileLabel(Profile profile,boolean translate,boolean english){
    if(!translate)return profile.name;
    if(metadataLabel(profile.name))return profile.name;
    String cacheKey="profile:"+(english?"en:":"fa:")+profile.name;
    String cached=CACHE.get(cacheKey);if(cached!=null)return cached;
    String clean=displayText(profile.name);
    if(clean.isEmpty())return english?"Unnamed server":"سرور بدون نام";
    // Translate countries and billing markers only; provider labels and technical terms stay intact.
    String translated=unprotected(clean,part->{
      Matcher m=COUNTRY.matcher(part);StringBuffer out=new StringBuffer();
      while(m.find())m.appendReplacement(out,Matcher.quoteReplacement(countryName(ALIASES.get(normal(m.group())),english)));m.appendTail(out);
      String named=out.toString();m=CODES.matcher(named);out=new StringBuffer();
      while(m.find())m.appendReplacement(out,Matcher.quoteReplacement(codeAllowed(named,m)||m.group().equalsIgnoreCase(flagCode(clean))?countryName(m.group(),english):m.group()));m.appendTail(out);
      String result=out.toString().replaceAll("(?iu)(?<![\\p{L}])(?:half[\\s_\u200c-]*(?:price|traffic)|نیم[\\s_\u200c-]*بها)(?![\\p{L}])",english?"Half price":"نیم بها");
      // Bare decimal factors are used by providers in parentheses, e.g. (2.5).
      String number="[0-9۰-۹]+(?:[.٫][0-9۰-۹]+)?";
      String factor=english?"Factor ":"ضریب ";
      result=result.replaceAll("(?iu)(?<![\\p{L}0-9])(?:factor|multiplier|ضریب)\\s*[:=x×]?\\s*("+number+")",factor+"$1");
      result=result.replaceAll("(?iu)(?<![\\p{L}0-9])(?:x|×)\\s*("+number+")(?![\\p{L}0-9])",factor+"$1");
      result=result.replaceAll("(?iu)(?<![\\p{L}0-9])("+number+")\\s*(?:x|×)(?![\\p{L}0-9])",factor+"$1");
      result=result.replaceAll("\\(\\s*([0-9۰-۹]+[.٫][0-9۰-۹]+)\\s*\\)","("+factor+"$1)");
      return (english?DUPLICATE_EN:DUPLICATE_FA).matcher(result).replaceAll("$1");
    });
    CACHE.put(cacheKey,translated);return translated;
  }
  public static boolean metadataLabel(String name){
    String clean=DisplayText.clean(name).replaceAll("(?iu)half[\\s_-]*traffic", "");
    return clean.matches("(?is).*(?:[0-9۰-۹]+(?:[.,][0-9۰-۹]+)?\\s*(?:[KMGT]i?B|گیگابایت|مگابایت|روز|days?)\\b|∞|نامحدود|unlimited|expire|remaining|traffic|حجم|انقضا|باقی.?مانده).*" );
  }
  public static String countryName(String code,boolean english){return (english?EN:FA).getOrDefault(code.toUpperCase(Locale.ROOT),"");}
  public static String label(String name,boolean translate,boolean english){
    if(!translate||name==null)return name;String key=(english?"en:":"fa:")+name,cached=CACHE.get(key);if(cached!=null)return cached;
    String cleaned=displayText(name.replaceAll("[⁰¹²³⁴⁵⁶⁷⁸⁹]", ""));
    String result=unprotected(cleaned,part->translatePart(part,english)).trim();
    String code=country(cleaned);
    if(!code.isEmpty()&&withoutFlags(result).isEmpty())result=flag(cleaned)+" "+(english?EN:FA).get(code);
    if(result.isEmpty())result=english?"Unnamed server":"سرور بدون نام";
    if(!english && name.contains("🇮🇷") && !"IR".equals(country(name)) && result.contains("نیم بها") && !result.contains("تانل"))
      result=result.replace("نیم بها","تانل نیم بها");
    CACHE.put(key,result);return result;
  }
  private static String translatePart(String part,boolean english){
    part=part.replaceAll("[⁰¹²³⁴⁵⁶⁷⁸⁹]", "").replace('|',' ');
    part=java.text.Normalizer.normalize(part,java.text.Normalizer.Form.NFKC).replace('ي','ی').replace('ك','ک');
    Map<String,String> words=english?TO_EN:TO_FA;Pattern pattern=english?WORDS_EN:WORDS_FA;
    // Match country names and codes once; never re-interpret a translated output as a code.
    Matcher m=COUNTRY.matcher(part);StringBuffer out=new StringBuffer();
    while(m.find())m.appendReplacement(out,Matcher.quoteReplacement((english?EN:FA).get(ALIASES.get(normal(m.group())))));m.appendTail(out);
    m=pattern.matcher(out.toString());out=new StringBuffer();
    while(m.find())m.appendReplacement(out,Matcher.quoteReplacement(words.get(normal(m.group()))));m.appendTail(out);
    String named=out.toString();m=CODES.matcher(named);out=new StringBuffer();
    while(m.find())m.appendReplacement(out,Matcher.quoteReplacement(codeAllowed(named,m)?(english?EN:FA).get(m.group().toUpperCase(Locale.ROOT)):m.group()));m.appendTail(out);
    return (english?DUPLICATE_EN:DUPLICATE_FA).matcher(out.toString()).replaceAll("$1").replaceAll("[ \t]+"," ");
  }
  private static Pattern duplicatePattern(Map<String,String> names){
    List<String> values=new ArrayList<>(new HashSet<>(names.values()));values.sort(Comparator.comparingInt(String::length).reversed());
    List<String> escaped=new ArrayList<>();for(String value:values)escaped.add(Pattern.quote(value));
    return Pattern.compile("("+String.join("|",escaped)+")(?:[\\s|·—_-]+\\1)+(?![\\p{L}])");
  }
}
