package ir.nexora.android.core;
import org.junit.Test;import static org.junit.Assert.*;import java.util.*;
public class Translation222Test {
  String flag(String code){return new String(Character.toChars(0x1F1E6+code.charAt(0)-'A'))+new String(Character.toChars(0x1F1E6+code.charAt(1)-'A'));}
  String styled(String code,int start){StringBuilder s=new StringBuilder();for(char c:code.toCharArray())s.appendCodePoint(start+c-'A');return s.toString();}
  String label(String name,boolean english){return CountryNames.profileLabel(new Profile("raw",name,"trojan","example.invalid",443),true,english);}
  @Test public void actualProviderDecoratedCountryCodesTranslate(){
    for(String code:Arrays.asList("GB","NO","CH","IT","DE","FR","BG","NL","CA","US","AL","AT","CZ","FI")){
      String alias=code.equals("GB")?"UK":code;
      String name="⥽"+styled(alias,0x1F170)+"⥼"+flag(code);
      assertEquals(code,CountryNames.country(name));
      assertEquals("⥽"+CountryNames.countryName(code,false)+"⥼"+flag(code),label(name,false));
      assertEquals("⥽"+CountryNames.countryName(code,true)+"⥼"+flag(code),label(name,true));
    }
  }
  @Test public void everyIsoCountryWorksInActualProfileDisplayForEnclosedLetters(){
    for(String code:Locale.getISOCountries())for(int style:new int[]{0x1F170,0x1F150,0x1F130}){
      String name=styled(code,style)+" "+flag(code)+" 12 TLS (2.5) Half-price";
      assertEquals(code,CountryNames.countryName(code,false)+" "+flag(code)+" 12 TLS (ضریب 2.5) نیم بها",label(name,false));
      assertEquals(code,CountryNames.countryName(code,true)+" "+flag(code)+" 12 TLS (Factor 2.5) Half price",label(name,true));
      Profile p=new Profile("secret",name,"trojan","example.invalid",443);assertEquals(name,CountryNames.profileLabel(p,false,false));assertEquals("secret",p.raw);
    }
  }
  @Test public void providerAndTechnicalTextStayUntouched(){
    assertEquals("آلمان 2 Premium NEW TLS @DE_Free",label("Germany 2 Premium NEW TLS @DE_Free",false));
    assertEquals("⥽آلمان⥼🇩🇪",label("⥽🅳🅴⥼🇩🇪",false));
    assertEquals("🧍🏻: user | 77 GB",label("🧍🏻: user | 77 GB",false));
  }
}
