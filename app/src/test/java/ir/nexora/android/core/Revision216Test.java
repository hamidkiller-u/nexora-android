package ir.nexora.android.core;
import org.junit.Test;import static org.junit.Assert.*;import org.json.*;import java.util.*;import java.util.concurrent.*;import java.util.concurrent.atomic.*;import java.nio.file.*;

public class Revision216Test {
  @Test public void batchRoutesEachProfileToItsOwnOutbound()throws Exception{
    Profile a=LinkParser.parse("vless://11111111-1111-4111-8111-111111111111@example.invalid:443?security=none#one");
    Profile b=LinkParser.parse("trojan://secret@example.invalid:443#two");
    JSONObject config=BatchProbeConfig.build(Arrays.asList(a,b),Arrays.asList(23101,23102));
    JSONArray rules=config.getJSONObject("routing").getJSONArray("rules");
    assertEquals(2,rules.length());assertNotEquals(rules.getJSONObject(0).getString("outboundTag"),rules.getJSONObject(1).getString("outboundTag"));
    Set<String> tags=new HashSet<>();JSONArray outs=config.getJSONArray("outbounds");for(int i=0;i<outs.length();i++)assertTrue(tags.add(outs.getJSONObject(i).getString("tag")));
    for(int i=0;i<2;i++)assertEquals("127.0.0.1",config.getJSONArray("inbounds").getJSONObject(i).getString("listen"));
  }
  @Test public void resultsStayUnchangedUntilWholeBatchCompletes()throws Exception{
    Profile a=new Profile("a","a","trojan","example.invalid",443),b=new Profile("b","b","trojan","example.invalid",443);a.pingStatus=99;b.pingStatus=88;
    List<Integer> events=new ArrayList<>();CountDownLatch fast=new CountDownLatch(1);
    QuickPing.testParallel(Arrays.asList(a,b),(done,total,p)->events.add(done),()->false,p->{if(p==a){fast.countDown();return 10;}assertTrue(fast.await(2,TimeUnit.SECONDS));Thread.sleep(100);assertEquals(99,a.pingStatus);assertEquals(88,b.pingStatus);assertTrue(QuickPing.RESULTS.isEmpty());return 20;},2);
    assertEquals(Arrays.asList(0,2),events);assertEquals(10,a.pingStatus);assertEquals(20,b.pingStatus);
  }
  @Test public void deeplyEncodedQrInputIsRejectedWithoutStackOverflow()throws Exception{
    String value="trojan://secret@example.invalid:443";for(int i=0;i<12;i++)value=Base64Url.encode(value.getBytes("UTF-8"));final String input=value;
    assertThrows(Exception.class,()->TransferCodec.strictProfiles(input));
  }
  @Test public void allSupportedProtocolFixturesSurviveQrCompression()throws Exception{
    String id="11111111-1111-4111-8111-111111111111";
    String[] links={"vless://"+id+"@example.org:443?security=none","trojan://p@example.org:443","ss://YWVzLTEyOC1nY206cGFzcw@example.org:443","hy2://p@example.org:443","tuic://"+id+":p@example.org:443","ssh://u:p@example.org:22","anytls://p@example.org:443","hysteria://p@example.org:443","socks5://u:p@example.org:1080","socks4://u@example.org:1080","http://u:p@example.org:8080","https://u:p@example.org:443","dnstt://"+"ab".repeat(32)+"@t.example.org"};
    for(String link:links){TransferCodec.Envelope envelope=new TransferCodec.Envelope();envelope.sources.add(new TransferCodec.Source("configs","test",link));assertEquals(link,TransferCodec.decode(TransferCodec.link(envelope)).sources.get(0).value);}
  }
  @Test public void suppliedPrivateSubscriptionParsesAndBuildsBatch()throws Exception{
    String file=System.getenv("NEXORA_SUB_FIXTURE");if(file==null)return;
    List<Profile> profiles=LinkParser.parseList(new String(Files.readAllBytes(Paths.get(file)),"UTF-8"));assertEquals(18,profiles.size());
    List<Integer> ports=new ArrayList<>();for(int i=0;i<profiles.size();i++)ports.add(24100+i);
    JSONObject config=BatchProbeConfig.build(profiles,ports);assertEquals(18,config.getJSONArray("inbounds").length());
    Files.write(Paths.get(file).resolveSibling("batch-private.json"),config.toString().getBytes("UTF-8"));
    List<Profile> local=new ArrayList<>();List<Integer> localPorts=new ArrayList<>();
    for(int i=0;i<8;i++){local.add(LinkParser.parse("vless://"+(i==7?"22222222-2222-4222-8222-222222222222":"11111111-1111-4111-8111-111111111111")+"@127.0.0.1:19284?security=none#local"+i));localPorts.add(25200+i);}
    Files.write(Paths.get(file).resolveSibling("batch-local.json"),BatchProbeConfig.build(local,localPorts).toString().getBytes("UTF-8"));
  }
}
