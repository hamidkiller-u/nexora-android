package ir.nexora.android.core;

import org.json.*;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class Audit212Test {
  @Test public void realityNormalizesProviderKeyAndDefaultsBlankFingerprint()throws Exception{
    String raw="vless://11111111-1111-4111-8111-111111111111@example.org:443?security=reality&fp=&pbk=rYxIwmdlrqetxTYolgXBq%2BqVBQCT29IYyWq9JIGgNWU%3D&sid=aabbccdd";
    JSONObject settings=LinkParser.outbound(LinkParser.parse(raw)).getJSONObject("streamSettings").getJSONObject("realitySettings");
    assertEquals("rYxIwmdlrqetxTYolgXBq-qVBQCT29IYyWq9JIGgNWU",settings.getString("password"));assertEquals("chrome",settings.getString("fingerprint"));
  }
  @Test public void quotaDistinguishesMissingUnlimitedAndExpired()throws Exception{
    JSONObject group=new JSONObject();assertEquals("Quota not provided",SubscriptionMetadata.volume(group,true));assertEquals("Expiry not provided",SubscriptionMetadata.expiry(group,100,true));
    SubscriptionMetadata.apply(group,"upload=1073741824; download=2147483648; total=10737418240; expire=200");
    assertEquals(3221225472L,SubscriptionMetadata.used(group));assertTrue(SubscriptionMetadata.volume(group,true).contains("3.00 GB"));assertTrue(SubscriptionMetadata.volume(group,true).contains("10.00 GB"));
    assertEquals("1 day left",SubscriptionMetadata.expiry(group,100,true));assertEquals("Expired",SubscriptionMetadata.expiry(group,200,true));
    group.put("total",0).put("expire",0);assertTrue(SubscriptionMetadata.volume(group,true).contains("Unlimited"));assertEquals("No expiry",SubscriptionMetadata.expiry(group,100,true));
    SubscriptionMetadata.apply(group,"total=-1; upload=broken; expire=overflow999999999999999999999; ignored=50");assertEquals(0,group.getLong("total"));assertFalse(group.has("ignored"));
  }
  @Test public void usageDoesNotOverflowAndLargeQuotaUsesReadableUnits()throws Exception{
    JSONObject group=new JSONObject().put("upload",Long.MAX_VALUE).put("download",1);assertEquals(Long.MAX_VALUE,SubscriptionMetadata.used(group));assertTrue(SubscriptionMetadata.bytes(Long.MAX_VALUE).endsWith("EB"));
  }
  @Test public void unnamedImportsCleanMessengerMarksAndChooseUsefulTitles()throws Exception{
    String link="vless://11111111-1111-4111-8111-111111111111@example.org:443?security=none#";
    Profile p=LinkParser.parse("\uFEFF\u2066"+link+"\u2069\u200B");assertEquals("example.org",p.name);assertEquals(link,p.raw);
    assertEquals("DE GERMNAY",SubscriptionMetadata.title("","base64:REUgR0VSTU5BWQ==","https://provider.example/sub"));assertEquals("provider.example",SubscriptionMetadata.title("","","https://provider.example/sub"));
    assertEquals("My title",SubscriptionMetadata.title("My title","Other","https://provider.example/sub"));
  }
  @Test public void mixedArrayKeepsProtocolsAndIgnoresInvalidNeighbors()throws Exception{
    JSONArray values=new JSONArray().put("ssh://user:pass@example.org:22").put("invalid").put("socks5://user:pass@example.org:1080").put("trojan://pass@example.org:443#DE");
    List<Profile> parsed=LinkParser.parseList(values.toString());assertEquals(3,parsed.size());for(Profile p:parsed)assertTrue(p.nativeExecutable());
  }
  @Test public void proxyImportsWithEmptyNamesAndAnyTlsQueryCredentials()throws Exception{
    for(String scheme:new String[]{"socks5","socks4","http","https","anytls","hysteria"}){
      Profile profile=AdditionalProtocols.parse(scheme+"://secret@example.org:443#");
      assertEquals("example.org",profile.name);
    }
    Profile profile=AdditionalProtocols.parse("anytls://example.org:443?auth=query-secret#");
    assertEquals("query-secret",AdditionalProtocols.outbound(profile).getString("password"));
  }
}
