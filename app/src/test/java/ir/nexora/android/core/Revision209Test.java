package ir.nexora.android.core;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;

public class Revision209Test {
  Profile p(String name){return new Profile("test-"+name,name,"vless","example.invalid",443);}
  @Test public void publishesInSourceOrderAndFailedProbeCannotReuseOldSuccess() throws Exception {
    List<Profile> list=Arrays.asList(p("one"),p("two"),p("three"));list.get(1).latency=1;
    List<String> published=new ArrayList<>();
    QuickPing.test(list,(done,total,p)->{if(p!=null)published.add(p.name);},()->false,p->p.name.equals("two")?-1:42);
    assertTrue(published.isEmpty());
    assertEquals(-1,list.get(1).pingStatus);
    assertEquals(Arrays.asList(list.get(0),list.get(2)),BestServerPlan.rank(list,QuickPing.RESULTS));
    assertEquals(Arrays.asList(list.get(0),list.get(2),list.get(1)),ServerListQuery.select(list,"all",false,"",false,false));
  }
  @Test public void stopDuringMeasurementDiscardsLateSuccessAndReleasesBatch() throws Exception {
    AtomicBoolean stop=new AtomicBoolean();Profile item=p("late");
    QuickPing.test(Collections.singletonList(item),(d,t,p)->{},stop::get,p->{stop.set(true);return 5;});
    assertFalse(QuickPing.RESULTS.containsKey(item.id));assertFalse(QuickPing.ACTIVE.get());assertTrue(QuickPing.RUNNING.isEmpty());
  }
  @Test public void bestFallsBackWhenAllPreviousPingsFailAndExcludesExternalClients() {
    Profile a=p("a"),b=p("b"),external=new Profile("external","external","unsupported","host",1);
    assertEquals(Arrays.asList(a,b),BestServerPlan.withFallback(Arrays.asList(a,external,b),Collections.singletonMap(a.id,-1)));
  }
  @Test public void identifiersAreProtectedAndWindowsOperatorVocabularyWorksBothDirections() {
    assertEquals("آلمان ایرانسل نیم‌بها @DE_Free https://us.example/free DE.example",CountryNames.label("DE Irancell half-price @DE_Free https://us.example/free DE.example",true,false));
    assertEquals("Germany Irancell Half price",CountryNames.label("آلمان ایرانسل نیم‌بها",true,true));
    assertEquals("بدون تبلیغات",CountryNames.label("NO ADS",true,false));
    assertEquals("",CountryNames.country("NO ADS @US_Free https://de.example"));
    assertEquals("Provider in 2",CountryNames.label("Provider in 2",true,false));
    assertEquals("🇩🇪 DE Irancell",CountryNames.label("🇩🇪 DE Irancell",false,false));
    assertEquals("آلمان ویژه",CountryNames.label("DE Germany Premium",true,false));
    assertEquals("ایرانسل",CountryNames.label("ايرانسل",true,false));
  }
  @Test public void legacyTcpMeasurementCannotBecomeAVerifiedBestServer() throws Exception {
    Profile legacy=LinkParser.parse("trojan://password@example.invalid:443?security=tls#US");
    org.json.JSONObject data=legacy.json().put("pingStatus",8).put("pingAt",System.currentTimeMillis()).put("latency",8);
    Profile migrated=Profile.fromJson(data);assertEquals(0,migrated.pingStatus);assertFalse(migrated.pingVerified);
    data.put("pingVerified",true);Profile verified=Profile.fromJson(data);assertEquals(8,verified.pingStatus);assertTrue(verified.pingVerified);
  }
  @Test public void qrJsonRetainsGroupNameAndIdenticalConfigsInDifferentGroupsStaySeparate() throws Exception {
    String raw="trojan://password@example.invalid:443?security=tls#US";
    TransferCodec.Source first=new TransferCodec.Source("configs","First",raw),second=new TransferCodec.Source("configs","Second",raw);
    assertNotEquals(TransferCodec.groupId(first),TransferCodec.groupId(second));
    assertEquals(TransferCodec.groupId(first),TransferCodec.groupId(new TransferCodec.Source("configs","First",raw)));
    TransferCodec.Envelope e=new TransferCodec.Envelope();
    e.sources.add(new TransferCodec.Source("configs","Named JSON","{\"outbounds\":[{\"protocol\":\"vless\",\"settings\":{\"vnext\":[{\"address\":\"example.invalid\",\"port\":443,\"users\":[{\"id\":\"00000000-0000-0000-0000-000000000001\"}]}]}}]}"));
    String share=TransferCodec.shareText(e);assertTrue(share.startsWith("nexora://"));
    assertEquals("Named JSON",TransferCodec.decode(share).sources.get(0).name);
  }
  @Test public void blockedMeasurementHostDoesNotDelayAnotherWorkingDestination() throws Exception {
    try(ServerSocket server=new ServerSocket(0,4,InetAddress.getLoopbackAddress())) {
      ExecutorService threads=Executors.newCachedThreadPool();
      Future<?> accept=threads.submit(()->{try{for(int i=0;i<2;i++){Socket socket=server.accept();threads.submit(()->{try(Socket s=socket){BufferedReader in=new BufferedReader(new InputStreamReader(s.getInputStream(),StandardCharsets.US_ASCII));String request=in.readLine(),line;while((line=in.readLine())!=null&&!line.isEmpty()){}if(request.contains("slow.invalid"))Thread.sleep(1800);s.getOutputStream().write("HTTP/1.1 204 No Content\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".getBytes(StandardCharsets.US_ASCII));}catch(Exception ignored){}});}}catch(Exception ignored){}});
      try {
        long start=System.nanoTime();
        int latency=ConnectivityProbe.verify(new Proxy(Proxy.Type.HTTP,new InetSocketAddress("127.0.0.1",server.getLocalPort())),new String[]{"http://slow.invalid/check","http://fast.invalid/check"});
        assertTrue(latency>0);assertTrue(TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start)<1500);accept.get(3,TimeUnit.SECONDS);
      }finally{threads.shutdownNow();}
    }
  }
}
