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
  @Test public void countryTranslationKeepsPersianAndOriginalData() {
    assertEquals("🇨🇭 سوئیس · ایرانسل",CountryNames.display("CH ایرانسل",true,false));
    assertEquals("🇳🇱 هلند · ایرانسل",CountryNames.display("NL ایرانسل",true,false));
    assertEquals("🇩🇪 آلمان · نیم بها",CountryNames.display("🇩🇪 آلمان Germany3 نیم بها",true,false));
    assertEquals("🇨🇭 Switzerland · ایرانسل",CountryNames.display("CH ایرانسل",true,true));
    assertEquals("CH ✦ ایرانسل",CountryNames.display("CH ✦ ایرانسل",false,false));
    assertEquals("Custom name",CountryNames.display("Custom name",true,false));
  }
  @Test public void quickPingMeasuresEndpointAndMarksUdpUnsupported() throws Exception {
    try(ServerSocket server=new ServerSocket(0)) {
      Profile reachable=new Profile("fixture","Local","vless","127.0.0.1",server.getLocalPort());
      Profile udp=new Profile("udp","UDP","tuic","127.0.0.1",server.getLocalPort());
      java.util.concurrent.atomic.AtomicInteger progress=new java.util.concurrent.atomic.AtomicInteger();
      QuickPing.test(Arrays.asList(reachable,udp),(done,total,p)->progress.incrementAndGet());
      assertTrue(QuickPing.RESULTS.get(reachable.id)>0);
      assertEquals(Integer.valueOf(-2),QuickPing.RESULTS.get(udp.id));
      assertEquals(3,progress.get());assertFalse(QuickPing.ACTIVE.get());
    }
  }
}
