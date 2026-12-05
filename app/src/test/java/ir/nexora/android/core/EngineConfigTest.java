package ir.nexora.android.core;

import static org.junit.Assert.*;
import org.junit.Test;
import org.json.*;
import android.content.SharedPreferences;
import java.lang.reflect.Proxy;
import java.util.*;

public class EngineConfigTest {
  private static final String KEY = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
  private static final String DNSTT = "dnstt://" + KEY + "@t.example.org?resolver=9.9.9.9%3A5353#DNS%20tunnel";
  @Test public void dnsttImportPreservesRawAndUsesLocalForwarder() throws Exception {
    Profile p = LinkParser.parse(DNSTT);
    assertEquals(DNSTT, Profile.fromJson(p.json()).raw);
    assertEquals("DNS tunnel", p.name);
    JSONObject config = ConfigBuilder.build(p, false, false, "1.1.1.1", "");
    assertEquals("tcp://1.1.1.1", config.getJSONObject("dns").getJSONArray("servers").getString(0));
    JSONObject server = config.getJSONArray("outbounds").getJSONObject(0).getJSONObject("settings").getJSONArray("servers").getJSONObject(0);
    assertEquals("127.0.0.1", server.getString("address"));
    assertEquals(10953, server.getInt("port"));
    assertEquals("block", config.getJSONObject("routing").getJSONArray("rules").getJSONObject(1).getString("outboundTag"));
  }
  @Test public void rejectsMalformedDnsttWithoutDiscardingNeighbors() throws Exception {
    for (String raw : Arrays.asList(DNSTT.replace(KEY, "bad"), DNSTT.replace("t.example.org", "-bad.example.org"),
        DNSTT.replace("9.9.9.9%3A5353", "999.0.0.1:53"), DNSTT.replace("9.9.9.9%3A5353", "resolver.example.org"),
        DNSTT.replace("9.9.9.9%3A5353", "1.1.1.1:0"), DNSTT.replace("?resolver", "?mode=doh&resolver"))) {
      try { LinkParser.parse(raw); fail("Accepted malformed DNSTT"); }
      catch (IllegalArgumentException expected) {}
    }
    assertEquals(1, LinkParser.parseList("dnstt://bad@bad.example.org\n" + DNSTT).size());
  }
  @Test public void tuicKeepsPortsDnsAndRoutingSettings() throws Exception {
    Map<String,Object> values = new HashMap<>();
    values.put("socksPort", 12080); values.put("httpPort",12081); values.put("iran",true);
    values.put("ads",true); values.put("adult",true); values.put("bypass","example.net\nexample.com");
    SharedPreferences prefs = (SharedPreferences) Proxy.newProxyInstance(SharedPreferences.class.getClassLoader(), new Class[]{SharedPreferences.class},
        (proxy,method,args) -> values.getOrDefault(args[0],args[1]));
    Profile p = LinkParser.parse("tuic://11111111-1111-4111-8111-111111111111:secret@example.org:443?alpn=h3");
    JSONObject c = SingBoxConfigBuilder.build(p,prefs);
    assertEquals(12080,c.getJSONArray("inbounds").getJSONObject(0).getInt("listen_port"));
    assertEquals(12081,c.getJSONArray("inbounds").getJSONObject(1).getInt("listen_port"));
    JSONObject route = c.getJSONObject("route");
    assertEquals(3,route.getJSONArray("rule_set").length());
    assertEquals("bootstrap",route.getString("default_domain_resolver"));
    assertEquals("bootstrap",c.getJSONObject("dns").getJSONArray("servers").getJSONObject(0).getString("tag"));
    assertEquals("reject",route.getJSONArray("rules").getJSONObject(1).getString("action"));
    assertEquals(2,route.getJSONArray("rules").getJSONObject(3).getJSONArray("domain_suffix").length());
    java.nio.file.Path path = java.nio.file.Paths.get("build/tuic-validation.json");
    java.nio.file.Files.createDirectories(path.getParent());
    java.nio.file.Files.write(path,c.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));
  }
  @Test(expected=IllegalArgumentException.class) public void rejectsInvalidTuicCongestion() throws Exception {
    Profile p=LinkParser.parse("tuic://11111111-1111-4111-8111-111111111111:secret@example.org:443?congestion_control=typo");
    SingBoxConfigBuilder.build(p,"1.1.1.1","");
  }
}
