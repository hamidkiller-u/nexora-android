package ir.nexora.android.core;

import static org.junit.Assert.*;

import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;
import org.junit.Test;

public class ParserTest {
  static final String ID = "11111111-1111-4111-8111-111111111111";

  String vless(String query) {
    return "vless://" + ID + "@example.com:443?" + query + "#Germany%20%2B%20Test";
  }

  String b64(String s) {
    return Base64.getEncoder().withoutPadding().encodeToString(s.getBytes(StandardCharsets.UTF_8));
  }

  @Test
  public void parsesVlessRealityWithoutCorruptingPlus() throws Exception {
    Profile p =
        LinkParser.parse(
            vless("security=reality&pbk=ABC%2BDEF&sid=1234&sni=example.org&fp=chrome"));
    assertEquals("Germany + Test", p.name);
    JSONObject o = LinkParser.outbound(p);
    assertEquals("vless", o.getString("protocol"));
    assertEquals(
        "ABC+DEF",
        o.getJSONObject("streamSettings").getJSONObject("realitySettings").getString("password"));
  }

  @Test
  public void supportsIpv6Host() throws Exception {
    Profile p = LinkParser.parse("trojan://pass@[2001:db8::1]:443?security=tls");
    assertEquals("2001:db8::1", p.host);
    assertEquals(443, p.port);
  }

  @Test
  public void trojanPasswordIsDecodedExactlyOnce() throws Exception {
    Profile p = LinkParser.parse("trojan://a%2Bb%2521@example.org:443?security=tls");
    assertEquals(
        "a+b%21",
        LinkParser.outbound(p)
            .getJSONObject("settings")
            .getJSONArray("servers")
            .getJSONObject(0)
            .getString("password"));
  }

  @Test
  public void shadowsocksSip002() throws Exception {
    Profile p = LinkParser.parse("ss://" + b64("aes-128-gcm:pass+word") + "@example.org:8388#SS");
    JSONObject s =
        LinkParser.outbound(p).getJSONObject("settings").getJSONArray("servers").getJSONObject(0);
    assertEquals("aes-128-gcm", s.getString("method"));
    assertEquals("pass+word", s.getString("password"));
  }

  @Test
  public void legacyShadowsocks() throws Exception {
    Profile p = LinkParser.parse("ss://" + b64("aes-256-gcm:secret@example.org:8388") + "#Legacy");
    assertEquals("example.org", p.host);
    assertEquals("Legacy", p.name);
  }

  @Test
  public void vmessWebsocket() throws Exception {
    JSONObject data =
        new JSONObject()
            .put("add", "example.org")
            .put("port", "443")
            .put("id", ID)
            .put("ps", "VMess")
            .put("net", "ws")
            .put("path", "/tunnel")
            .put("tls", "tls");
    Profile p = LinkParser.parse("vmess://" + b64(data.toString()));
    JSONObject stream = LinkParser.outbound(p).getJSONObject("streamSettings");
    assertEquals("/tunnel", stream.getJSONObject("wsSettings").getString("path"));
    assertFalse(stream.getJSONObject("tlsSettings").getBoolean("allowInsecure"));
  }

  @Test
  public void grpcServiceName() throws Exception {
    Profile p = LinkParser.parse(vless("type=grpc&serviceName=my%2Fservice&mode=multi"));
    assertEquals(
        "my/service",
        LinkParser.outbound(p)
            .getJSONObject("streamSettings")
            .getJSONObject("grpcSettings")
            .getString("serviceName"));
  }

  @Test
  public void xhttpTransport() throws Exception {
    Profile p = LinkParser.parse(vless("type=xhttp&path=%2Fproxy&mode=packet-up"));
    assertEquals(
        "packet-up",
        LinkParser.outbound(p)
            .getJSONObject("streamSettings")
            .getJSONObject("xhttpSettings")
            .getString("mode"));
  }

  @Test
  public void hysteriaAlias() throws Exception {
    Profile p = LinkParser.parse("hy2://password@example.org:443?sni=example.org");
    assertEquals("hysteria2", p.protocol);
    assertEquals("hysteria", LinkParser.outbound(p).getString("protocol"));
  }

  @Test
  public void subscriptionPreservesValidNeighborsAndDeduplicates() throws Exception {
    String valid = vless("security=tls");
    assertEquals(1, LinkParser.parseList(b64(valid + "\ninvalid\n" + valid)).size());
  }

  @Test
  public void jsonArrayImport() throws Exception {
    String one = "{\"remarks\":\"Test\",\"outbounds\":[{\"protocol\":\"freedom\"}]}";
    assertEquals(1, LinkParser.parseList("[" + one + "," + one + "]").size());
    String other = one.replace("Test", "Other");
    assertEquals(2, LinkParser.parseList("[" + one + ",null,\"invalid\"," + other + "," + one + "]").size());
  }

  @Test
  public void localProxyNeverListensOnLan() throws Exception {
    JSONObject config =
        ConfigBuilder.build(LinkParser.parse(vless("security=tls")), false, false, "1.1.1.1", "");
    JSONObject inbound = config.getJSONArray("inbounds").getJSONObject(0);
    assertEquals("127.0.0.1", inbound.getString("listen"));
    assertTrue(inbound.getJSONObject("settings").getBoolean("udp"));
  }

  @Test
  public void dnsRulesPrecedeBypass() throws Exception {
    JSONObject c =
        ConfigBuilder.build(
            LinkParser.parse(vless("security=tls")), true, true, "9.9.9.9", "example.org");
    JSONArray r = c.getJSONObject("routing").getJSONArray("rules");
    assertEquals("dns-out", r.getJSONObject(0).getString("outboundTag"));
    assertEquals("9.9.9.9", c.getJSONObject("dns").getJSONArray("servers").getString(0));
    assertTrue(r.toString().contains("domain:example.org"));
  }

  @Test
  public void tlsFragmentUsesDirectDialerOnlyForSupportedTlsProxy() throws Exception {
    Profile p = LinkParser.parse(vless("security=tls"));
    JSONObject c = ConfigBuilder.build(p, false, false, "1.1.1.1", "", true);
    JSONArray outbounds = c.getJSONArray("outbounds");
    JSONObject proxy = outbounds.getJSONObject(0);
    assertEquals(
        "nexora-fragment",
        proxy.getJSONObject("streamSettings").getJSONObject("sockopt").getString("dialerProxy"));
    JSONObject fragment = outbounds.getJSONObject(outbounds.length() - 1);
    assertEquals("freedom", fragment.getString("protocol"));
    assertEquals(
        "tlshello",
        fragment.getJSONObject("settings").getJSONObject("fragment").getString("packets"));
    assertFalse(
        ConfigBuilder.build(p, false, false, "1.1.1.1", "", false)
            .getJSONArray("outbounds")
            .toString()
            .contains("nexora-fragment"));
  }

  @Test
  public void tlsFragmentDoesNotApplyToHysteria2() throws Exception {
    Profile p = LinkParser.parse("hysteria2://secret@example.org:443?sni=example.org");
    JSONObject c = ConfigBuilder.build(p, false, false, "1.1.1.1", "", true);
    assertFalse(c.getJSONArray("outbounds").toString().contains("nexora-fragment"));
  }

  @Test
  public void parsesTuicAndBuildsSingBoxConfig() throws Exception {
    Profile p =
        LinkParser.parse(
            "tuic://123e4567-e89b-12d3-a456-426614174000:secret@example.org:443?congestion_control=bbr&udp_relay_mode=native&alpn=h3&sni=example.org#Free%20TUIC");
    assertEquals("tuic", p.protocol);
    assertEquals("Free TUIC", p.name);
    JSONObject config = SingBoxConfigBuilder.build(p, "1.1.1.1", "example.net");
    JSONObject outbound = config.getJSONArray("outbounds").getJSONObject(0);
    assertEquals("tuic", outbound.getString("type"));
    assertEquals("bbr", outbound.getString("congestion_control"));
    assertEquals("h3", outbound.getJSONObject("tls").getJSONArray("alpn").getString(0));
    assertEquals("example.net", config.getJSONObject("route").getJSONArray("rules").getJSONObject(1).getJSONArray("domain_suffix").getString(0));
  }

  @Test(expected = IllegalArgumentException.class)
  public void rejectsInsecureTuicTls() throws Exception {
    Profile p =
        LinkParser.parse(
            "tuic://123e4567-e89b-12d3-a456-426614174000:secret@example.org:443?insecure=1");
    SingBoxConfigBuilder.build(p, "1.1.1.1", "");
  }

  @Test
  public void importedJsonKeepsCustomRoutesButReplacesExposedInbounds() throws Exception {
    String raw =
        "{\"inbounds\":[{\"listen\":\"0.0.0.0\"}],\"outbounds\":[{\"protocol\":\"freedom\",\"tag\":\"custom\"}],\"routing\":{\"rules\":[{\"outboundTag\":\"custom\",\"domain\":[\"example.net\"]}]}}";
    JSONObject c = ConfigBuilder.build(LinkParser.parse(raw), false, false, "1.1.1.1", "");
    assertEquals("127.0.0.1", c.getJSONArray("inbounds").getJSONObject(0).getString("listen"));
    assertTrue(c.getJSONObject("routing").toString().contains("example.net"));
  }

  @Test
  public void stableIdentity() throws Exception {
    assertEquals(LinkParser.parse(vless("")).id, LinkParser.parse(vless("")).id);
    assertNotEquals(LinkParser.parse(vless("")).id, LinkParser.parse(vless("type=ws")).id);
  }

  @Test(expected = IllegalArgumentException.class)
  public void rejectsOutOfRangePort() throws Exception {
    LinkParser.parse("trojan://pass@example.org:65536");
  }

  @Test(expected = IllegalArgumentException.class)
  public void rejectsInvalidVlessUuid() throws Exception {
    LinkParser.parse("vless://not-a-uuid@example.org:443");
  }

  @Test(expected = IllegalArgumentException.class)
  public void rejectsUnsupportedProtocol() throws Exception {
    LinkParser.parse("unknown://pass@example.org:443");
  }

  @Test(expected = IllegalArgumentException.class)
  public void rejectsEmptyRealityKey() throws Exception {
    LinkParser.outbound(LinkParser.parse(vless("security=reality")));
  }

  @Test(expected = IllegalArgumentException.class)
  public void rejectsUnsupportedTransport() throws Exception {
    LinkParser.outbound(LinkParser.parse(vless("type=typo")));
  }

  @Test(expected = IllegalArgumentException.class)
  public void rejectsEmptySubscription() throws Exception {
    LinkParser.parseList("\n");
  }

  @Test
  public void urlsafeBase64() {
    String s = "سلام Nexora";
    String encoded =
        Base64.getUrlEncoder().withoutPadding().encodeToString(s.getBytes(StandardCharsets.UTF_8));
    assertEquals(s, LinkParser.unbase64(encoded));
  }
}
