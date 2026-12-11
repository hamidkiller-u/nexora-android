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
    for(String[] row:LabelDictionary.COUNTRIES){String code=row[0].toUpperCase(Locale.ROOT);EN.put(code,row[1]);FA.put(code,row[2]);ALIASES.put(normal(row[1]),code);ALIASES.put(normal(row[2]),code);}
    for(String code:Locale.getISOCountries())for(Locale language:new Locale[]{Locale.ENGLISH,Locale.forLanguageTag("fa")})ALIASES.putIfAbsent(normal(new Locale("",code).getDisplayCountry(language)),code);
    for(String[] row:LabelDictionary.HINTS)ALIASES.put(normal(row[0]),row[1].toUpperCase(Locale.ROOT));
    for(String alias:new String[]{"germnay","germay","germanyy","deutschland"})ALIASES.put(normal(alias),"DE");
    for(String alias:new String[]{"finland","suomi"})ALIASES.put(normal(alias),"FI");
    for(String[] row:new String[][]{{"UK","GB"},{"USA","US"},{"UAE","AE"}})ALIASES.put(normal(row[0]),row[1]);
    for(String[] row:LabelDictionary.WORDS){TO_FA.putIfAbsent(normal(row[0]),row[1]);TO_EN.putIfAbsent(normal(row[1]),row[0]);}
    for(String[] row:new String[][]{{"half price","نیم‌بها"},{"half traffic","نیم‌بها"},{"gaming","بازی"},{"test","تست"},{"private","خصوصی"},{"public","عمومی"},{"secure","امن"},{"automatic","خودکار"},{"auto","خودکار"},{"speed","سرعت"}})TO_FA.put(normal(row[0]),row[1]);
    TO_EN.put(normal("ایرانسل"),"Irancell");TO_EN.put(normal("همراه اول"),"MCI");TO_EN.put(normal("نیم‌بها"),"Half price");TO_EN.put(normal("بدون تبلیغات"),"No ads");
    COUNTRY=pattern(ALIASES.keySet());WORDS_FA=pattern(TO_FA.keySet());WORDS_EN=pattern(TO_EN.keySet());
    DUPLICATE_FA=duplicatePattern(FA);DUPLICATE_EN=duplicatePattern(EN);
    CODES=Pattern.compile("(?<![\\p{L}])("+String.join("|",EN.keySet())+")(?![\\p{L}])",Pattern.CASE_INSENSITIVE);
  }
  private static String normal(String s){return s.replace('ي','ی').replace('ك','ک').replaceAll("[\\s_\\-\u200c]+"," ").trim().toLowerCase(Locale.ROOT);}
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
    return !Arrays.asList("IN","IS","IT","AS","AT","BE","BY","TO","DO","SO","ME","AM","ID","AD").contains(code) || (m.group().equals(code) && part.substring(0,m.start()).trim().isEmpty());
  }
  private static String flagCode(String name){int[] points=name.codePoints().toArray();for(int i=0;i+1<points.length;i++)if(points[i]>=0x1F1E6&&points[i]<=0x1F1FF&&points[i+1]>=0x1F1E6&&points[i+1]<=0x1F1FF){String code=""+(char)('A'+points[i]-0x1F1E6)+(char)('A'+points[i+1]-0x1F1E6);if(EN.containsKey(code))return code;}return "";}
  public static String country(String name){
    if(name==null)return "";name=java.text.Normalizer.normalize(ImportText.clean(name),java.text.Normalizer.Form.NFKC);String flag=flagCode(name);if(!flag.isEmpty())return flag;
    String clean=PROTECTED.matcher(name).replaceAll(" ");Matcher code=CODES.matcher(clean);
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
  public static String label(String name,boolean translate,boolean english){
    if(!translate||name==null)return name;String key=(english?"en:":"fa:")+name,cached=CACHE.get(key);if(cached!=null)return cached;
    String result=unprotected(name,part->translatePart(part,english));CACHE.put(key,result);return result;
  }
  private static String translatePart(String part,boolean english){
    part=java.text.Normalizer.normalize(part,java.text.Normalizer.Form.NFKC).replace('ي','ی').replace('ك','ک');
    Map<String,String> words=english?TO_EN:TO_FA;Pattern pattern=english?WORDS_EN:WORDS_FA;
    // Match country names and codes once; never re-interpret a translated output as a code.
    Matcher m=COUNTRY.matcher(part);StringBuffer out=new StringBuffer();
    while(m.find())m.appendReplacement(out,Matcher.quoteReplacement((english?EN:FA).get(ALIASES.get(normal(m.group())))));m.appendTail(out);
    String named=out.toString();m=CODES.matcher(named);out=new StringBuffer();
    while(m.find())m.appendReplacement(out,Matcher.quoteReplacement(codeAllowed(named,m)?(english?EN:FA).get(m.group().toUpperCase(Locale.ROOT)):m.group()));m.appendTail(out);
    m=pattern.matcher(out.toString());out=new StringBuffer();
    while(m.find())m.appendReplacement(out,Matcher.quoteReplacement(words.get(normal(m.group()))));m.appendTail(out);
    return (english?DUPLICATE_EN:DUPLICATE_FA).matcher(out.toString()).replaceAll("$1");
  }
  private static Pattern duplicatePattern(Map<String,String> names){
    List<String> values=new ArrayList<>(new HashSet<>(names.values()));values.sort(Comparator.comparingInt(String::length).reversed());
    List<String> escaped=new ArrayList<>();for(String value:values)escaped.add(Pattern.quote(value));
    return Pattern.compile("("+String.join("|",escaped)+")(?:[\\s|·—_-]+\\1)+(?![\\p{L}])");
  }
}
