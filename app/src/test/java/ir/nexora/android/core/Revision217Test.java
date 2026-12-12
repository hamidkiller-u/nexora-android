package ir.nexora.android.core;
import org.junit.Test;import static org.junit.Assert.*;import java.util.*;import java.util.concurrent.*;import java.util.concurrent.atomic.*;
public class Revision217Test {
 @Test public void countryOnlyTitlesLeavePlanRowsAndDisabledTranslationUntouched(){
  Profile p=new Profile("raw","🇩🇪 Germany 2 | Premium TLS","trojan","example.invalid",443);
  assertEquals("🇩🇪 آلمان 2 | Premium TLS",CountryNames.profileLabel(p,true,false));assertEquals("🇩🇪 Germany 2 | Premium TLS",CountryNames.profileLabel(p,true,true));assertEquals(p.name,CountryNames.profileLabel(p,false,false));
  for(String name:Arrays.asList("MyProvider v2.5","77 GB ∞","📅 30 days","حجم باقی‌مانده 41 گیگابایت")){p.name=name;assertEquals(name,CountryNames.profileLabel(p,true,false));}
 }
 @Test public void allIsoCountriesRenderInBothLanguages(){
  for(String code:Locale.getISOCountries()){
   String flag=new String(Character.toChars(0x1F1E6+code.charAt(0)-'A'))+new String(Character.toChars(0x1F1E6+code.charAt(1)-'A'));
   Profile p=new Profile("raw",flag+" "+new Locale("",code).getDisplayCountry(Locale.ENGLISH)+" TLS", "trojan","example.invalid",443);
   assertEquals(code,flag+" "+CountryNames.countryName(code,false)+" TLS",CountryNames.profileLabel(p,true,false));assertEquals(code,flag+" "+CountryNames.countryName(code,true)+" TLS",CountryNames.profileLabel(p,true,true));
  }
 }
 @Test public void rapidStopAndRestartNeverPoisonNextBatch()throws Exception{
  Profile p=new Profile("raw","test","trojan","example.invalid",443);
  for(int i=0;i<12;i++){
   CountDownLatch entered=new CountDownLatch(1);AtomicBoolean stop=new AtomicBoolean();AtomicReference<Throwable> failure=new AtomicReference<>();
   Thread owner=new Thread(()->{try{QuickPing.test(Collections.singletonList(p),(d,t,x)->{},stop::get,x->{entered.countDown();Thread.sleep(2000);return 90;});}catch(Throwable e){failure.set(e);}});
   owner.start();assertTrue(entered.await(3,TimeUnit.SECONDS));stop.set(true);QuickPing.cancelled=true;owner.join(3000);
   assertFalse(owner.isAlive());assertNull(failure.get());assertFalse(QuickPing.ACTIVE.get());assertTrue(QuickPing.RUNNING.isEmpty());assertTrue(QuickPing.RESULTS.isEmpty());
   QuickPing.test(Collections.singletonList(p),(d,t,x)->{},()->false,x->42);assertEquals(42,p.pingStatus);assertFalse(QuickPing.cancelled);
  }
 }
 @Test public void readsNamesFromProviderHeaderUrlAndWebPage()throws Exception{
  assertEquals("Provider ∞",SubscriptionMetadata.title("","base64:"+Base64Url.encode("Provider ∞".getBytes("UTF-8")),"https://example.org/sub/123"));
  assertEquals("My plan",SubscriptionMetadata.title("","","https://example.org/sub/123#My%20plan"));
  assertEquals("Plan 77 GB",SubscriptionMetadata.title("","","https://example.org/sub/123?name=Plan%2077%20GB"));
  assertEquals("Custom",SubscriptionMetadata.title("Custom","Provider","https://example.org"));
  assertEquals("Provider & Plan",SubscriptionMetadata.documentTitle("<html><title>Provider &amp; Plan</title></html>"));
  String html="<html><a href=\"https://example.org\">web</a><button data-config=\"trojan://password@example.invalid:443#Germany\">copy</button></html>";
  List<Profile> profiles=LinkParser.parseList(html);assertEquals(1,profiles.size());assertEquals("Germany",profiles.get(0).name);
 }
}
