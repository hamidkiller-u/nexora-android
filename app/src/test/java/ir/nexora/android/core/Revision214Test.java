package ir.nexora.android.core;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

public class Revision214Test {
  Profile p(String name,int ping,boolean verified){Profile p=new Profile(name,name,"trojan","example.invalid",443);p.pingStatus=ping;p.pingVerified=verified;return p;}
  @Test public void ranksOnlyVerifiedSuccessAndPreservesTiesAndSourceData(){
    Profile slow=p("slow",300,true),fast=p("fast",20,true),tie=p("tie",20,true),unknown=p("unknown",0,false),failed=p("failed",-1,false),legacy=p("legacy",1,false);
    List<Profile> source=Arrays.asList(failed,slow,unknown,fast,tie,legacy);
    assertEquals(Arrays.asList(fast,tie,slow,unknown,failed,legacy),ServerListQuery.select(source,"all",false,"",true,false));
    assertSame(failed,source.get(0));fast.favorite=true;slow.favorite=true;
    assertEquals(Arrays.asList(fast,slow),ServerListQuery.select(source,"all",true,"",false,false));
  }
  @Test public void translatesExactDecoratedExamplesAndKeepsSecurityMarker(){
    assertEquals("🇫🇮 فنلاند جدید",CountryNames.label("🇫🇮 𝐅𝐢𝐧𝐥𝐚𝐧𝐝 | 𝑵𝑬𝑾",true,false));
    assertEquals("🇩🇪🇮🇷 آلمان تانل نیم بها",CountryNames.label("🇩🇪🇮🇷 𝐆𝐞𝐫𝐦𝐚𝐧𝐲³ | 𝑵𝒊𝒎𝒃𝒂𝒉𝒂",true,false));
    assertEquals("🇩🇪 آلمان TLS",CountryNames.label("🇩🇪 𝐆𝐞𝐫𝐦𝐚𝐧𝐲¹ | 𝑻𝑳𝑺",true,false));
    String original="🇩🇪 𝐆𝐞𝐫𝐦𝐚𝐧𝐲¹ | 𝑻𝑳𝑺";assertEquals(original,CountryNames.label(original,false,false));
    assertTrue(CountryNames.label("Finland NEW @NEW https://new.example/TLS",true,false).endsWith("@NEW https://new.example/TLS"));
  }
  @Test public void batchRunsThreeAtOnceAndDiscardsCancelledResults()throws Exception{
    List<Profile> list=Arrays.asList(p("a",0,false),p("b",0,false),p("c",0,false),p("d",0,false));
    CountDownLatch wave=new CountDownLatch(3);AtomicInteger active=new AtomicInteger(),peak=new AtomicInteger();List<Integer> steps=new ArrayList<>();
    QuickPing.testParallel(list,(d,t,p)->steps.add(d),()->false,p->{int n=active.incrementAndGet();peak.accumulateAndGet(n,Math::max);wave.countDown();assertTrue(wave.await(2,TimeUnit.SECONDS));active.decrementAndGet();return 25;},3);
    assertEquals(3,peak.get());assertEquals(Arrays.asList(0,4),steps);assertEquals(4,QuickPing.RESULTS.size());assertFalse(QuickPing.ACTIVE.get());
    AtomicBoolean stop=new AtomicBoolean();
    QuickPing.testParallel(list,(d,t,p)->{},stop::get,p->{stop.set(true);return 1;},3);
    assertTrue(QuickPing.RESULTS.isEmpty());assertTrue(QuickPing.RUNNING.isEmpty());assertFalse(QuickPing.ACTIVE.get());
  }
  @Test public void interruptedOwnerAlwaysReleasesBatchState()throws Exception{
    CountDownLatch measuring=new CountDownLatch(1);AtomicReference<Throwable> unexpected=new AtomicReference<>();
    Thread owner=new Thread(()->{try{
      QuickPing.testParallel(Collections.singletonList(p("interrupted",0,false)),(d,t,p)->{},()->false,p->{measuring.countDown();Thread.sleep(5000);return 1;},1);
    }catch(InterruptedException expected){}catch(Throwable error){unexpected.set(error);}});
    owner.start();assertTrue(measuring.await(2,TimeUnit.SECONDS));owner.interrupt();owner.join(3000);
    assertFalse(owner.isAlive());assertNull(unexpected.get());assertFalse(QuickPing.ACTIVE.get());assertTrue(QuickPing.RUNNING.isEmpty());
  }
}
