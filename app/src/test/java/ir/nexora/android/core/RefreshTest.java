package ir.nexora.android.core;

import org.junit.Test;
import static org.junit.Assert.*;
import java.net.*;
import java.util.*;

public class RefreshTest {
  @Test public void pastedUrlsBecomeUniqueDomains() {
    assertEquals("example.com\nxn--mgbh0fb.xn--kgbechtv",DomainInput.normalize("https://EXAMPLE.com:443/path?q=x, *.example.com\nمثال.إختبار"));
    assertEquals("example.com",DomainInput.normalize("http://example.com/path"));
  }
  @Test public void invalidDomainsCannotBecomeRoutingRules() {
    for(String bad: new String[]{"https://evil.test@safe.test","example..com","bad_domain.test","file:///tmp/file","-bad.test","example.com:bogus"}) {
      try {DomainInput.normalize(bad);fail(bad);}catch(IllegalArgumentException expected){}
    }
  }
  @Test public void countryTranslationPreservesTheFullTitle() {
    assertEquals("سوئیس ایرانسل",CountryNames.display("CH ایرانسل",true,false));
    assertEquals("Switzerland Irancell",CountryNames.display("CH ایرانسل",true,true));
    assertEquals("Custom name",CountryNames.display("Custom name",true,false));
  }
}
