package ir.nexora.android.core;
import org.junit.Test;import static org.junit.Assert.*;import java.util.*;

/** Every catalog country, not a selection of examples. */
public class Translation215Test {
  String flag(String code){return new String(Character.toChars(0x1F1E6+Character.toUpperCase(code.charAt(0))-'A'))+new String(Character.toChars(0x1F1E6+Character.toUpperCase(code.charAt(1))-'A'));}
  String bold(String value){StringBuilder out=new StringBuilder();for(char c:value.toCharArray())out.appendCodePoint(c>='A'&&c<='Z'?0x1D400+c-'A':c>='a'&&c<='z'?0x1D41A+c-'a':c);return out.toString();}
  String hidden(String value){return value.replaceAll("(?<=[A-Za-z])(?=[A-Za-z])","\u200B\u200C\u2063");}
  String fa(String[] row){return row[0].equals("un")?"سازمان ملل":row[2].replace("\\u200c","\u200c");}
  @Test public void everyCatalogCountryTranslatesPlainBoldAndObfuscated(){
    List<String> failures=new ArrayList<>();
    for(String[] row:LabelDictionary.COUNTRIES)for(String form:new String[]{row[1],bold(row[1]),hidden(row[1]),row[1].toUpperCase(Locale.ROOT)}){
      String actual=CountryNames.label(form+" NEW TLS",true,false),expected=fa(row)+" جدید TLS";
      if(!expected.equals(actual))failures.add(row[0]+": "+form+" => "+actual+" expected "+expected);
    }
    assertTrue(String.join("\n",failures),failures.isEmpty());
  }
  @Test public void everyIsoCountryHasPersianNameAndFlagsAndCodesWork(){
    List<String> failures=new ArrayList<>();
    for(String code:Locale.getISOCountries()){
      String expected=CountryNames.countryName(code,false);if(expected.isEmpty()||!expected.matches(".*[\u0600-\u06FF].*"))failures.add("Missing Persian "+code);
      for(String form:new String[]{code,code.toLowerCase(Locale.ROOT),new Locale("",code).getISO3Country()}){
        if(form.equals("TLS"))continue; // TLS remains a security marker; TL and Timor-Leste cover this country.
        String actual=CountryNames.label(flag(code)+" "+form+" NEW",true,false);
        if(!actual.equals(flag(code)+" "+expected+" جدید"))failures.add(code+" "+form+" => "+actual);
      }
      assertEquals(code,CountryNames.country(hidden(new Locale("",code).getDisplayCountry(Locale.ENGLISH))));
    }
    assertTrue(String.join("\n",failures),failures.isEmpty());
  }
  @Test public void preservesSecurityTermsIdentifiersAndPersianWordJoiners(){
    assertEquals("بدون تبلیغات",CountryNames.label("AD free",true,false));
    assertEquals("بدون تبلیغات",CountryNames.label("NO ads",true,false));
    assertEquals("",CountryNames.country("AD free"));
    assertEquals("منطقه‌ای",CountryNames.label("regional",true,false));
    assertEquals("ژاپن TLS TCP UDP SSH HTTP HTTPS VLESS VMess TUIC",CountryNames.label("Japan TLS TCP UDP SSH HTTP HTTPS VLESS VMess TUIC",true,false));
    assertEquals("سرور نیم‌بها",DisplayText.clean("سرور نیم‌بها"));
    assertEquals("Canada",DisplayText.clean("C\u200Ba\u200Cn\u2063a\uFEFFd\u200Da"));
    String identifier="@US_Free https://de.example/NEW?key=TLS";
    assertTrue(CountryNames.label("Canada NEW "+identifier,true,false).endsWith(identifier));
    String original="🇯🇵 "+hidden(bold("Japan"))+" TLS";assertEquals(original,CountryNames.label(original,false,false));
  }
  @Test public void hiddenOnlyLabelsNeverProduceAnEmptyRow(){
    String sample="\u2063\u200B\u200B\u200C\u200C\u200C\u200B\u200C\u200B\u200B\u200C\u200C\u200B\u200C\u200C\u200B\u200B\u200C\u200C\u200C\u200C\u200B\u200C\u200B\u200B\u200C\u200B\u200B\u200C\u200C\u200C\u200B\u200B\u200C\u200B\u200B\u200B\u200B\u200B\u200C\u200C\u200C\u200B\u200B\u200C\u200C\u200B\u2063";
    assertEquals("",DisplayText.clean(sample));assertEquals("سرور بدون نام",CountryNames.label(sample,true,false));
    assertEquals(sample,CountryNames.label(sample,false,false));
  }
  @Test public void everySupportedProtocolUsesTheSameTranslationWithoutMutatingConfig(){
    for(String protocol:Arrays.asList("vless","vmess","trojan","ss","hysteria2","tuic","dnstt","json","wireguard","openvpn","ssh","singbox-json","anytls","hysteria","socks","socks5","socks4","http","https")){
      String raw="original-exact-key-"+protocol;Profile p=new Profile(raw,hidden(bold("Japan"))+" NEW TLS",protocol,"example.invalid",443);
      assertTrue(p.nativeExecutable());assertEquals("ژاپن جدید TLS",CountryNames.profileLabel(p,true,false));assertEquals(raw,p.raw);assertNotEquals("ژاپن جدید TLS",p.name);
    }
  }
}
