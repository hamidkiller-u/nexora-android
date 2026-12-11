package ir.nexora.android.core;

import android.content.SharedPreferences;
import java.lang.reflect.Proxy;
import java.util.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class InternalProtocols211Test {
  static final String KEY="AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAE=";
  static final String WG="[Interface]\nPrivateKey = "+KEY+"\nAddress = 10.7.0.2/32, fd00::2/128\nMTU = 1380\n[Peer]\nPublicKey = "+KEY+"\nEndpoint = [2001:db8::1]:51820\nAllowedIPs = 0.0.0.0/0, ::/0\nPersistentKeepalive = 25";
  static final String OVPN="client\ndev tun\nproto udp\nremote vpn.example.org 1194\nremote vpn2.example.org 443 tcp\nauth-user-pass\nremote-cert-tls server\n<ca>\n-----BEGIN CERTIFICATE-----\nSAMPLE\n-----END CERTIFICATE-----\n</ca>\n<cert>\nCLIENT CERTIFICATE\n</cert>\n<key>\nCLIENT PRIVATE KEY\n</key>\nkey-direction 1\n<tls-auth>\nCONTROL KEY\n</tls-auth>\n";
  static SharedPreferences prefs(Map<String,Object> values){
    return (SharedPreferences)Proxy.newProxyInstance(SharedPreferences.class.getClassLoader(),new Class[]{SharedPreferences.class},(proxy,method,args)->values.getOrDefault(args[0],args[1]));
  }
  @Test public void wireguardMultilineAndBase64SubscriptionsUseNativeEngine()throws Exception{
    for(String input:Arrays.asList(WG,Base64.getEncoder().encodeToString(WG.getBytes(StandardCharsets.UTF_8)))){
      List<Profile> profiles=LinkParser.parseList(input);assertEquals(1,profiles.size());Profile p=profiles.get(0);
      assertEquals("wireguard",p.protocol);assertFalse(p.external());assertTrue(p.usesSingBox());
      JSONObject config=SingBoxConfigBuilder.build(p,prefs(Collections.emptyMap()));
      JSONObject endpoint=config.getJSONArray("endpoints").getJSONObject(0),peer=endpoint.getJSONArray("peers").getJSONObject(0);
      assertEquals(1380,endpoint.getInt("mtu"));assertEquals(2,endpoint.getJSONArray("address").length());
      assertEquals("2001:db8::1",peer.getString("address"));assertEquals(51820,peer.getInt("port"));assertEquals(25,peer.getInt("persistent_keepalive_interval"));
      assertEquals("wg-ep",config.getJSONObject("route").getString("final"));assertEquals("bootstrap",config.getJSONObject("route").getString("default_domain_resolver"));
    }
  }
  @Test public void wireguardMultiplePeersAreNotOverwrittenAndMissingRoutesAreRejected()throws Exception{
    Profile p=ExternalProfiles.parseOrV2Ray(WG+"\n[Peer]\nPublicKey = "+KEY+"\nEndpoint = other.example.org:51821\nAllowedIPs = 10.9.0.0/16");
    assertEquals(2,WireGuardConfig.endpoint(p).getJSONArray("peers").length());
    try{WireGuardConfig.endpoint(ExternalProfiles.parseOrV2Ray(WG.replace("AllowedIPs = 0.0.0.0/0, ::/0\n","")));fail("Missing routes silently accepted");}catch(IllegalArgumentException expected){}
  }
  @Test public void wireguardLinkAndMixedSubscriptionPreserveRaw()throws Exception{
    String link="wireguard://"+KEY+"@vpn.example.org:51820?publickey="+KEY+"&address=10.9.0.2%2F32#FI%20FINLAND";
    List<Profile> profiles=LinkParser.parseList(link+"\ntrojan://secret@example.org:443?security=tls#DE");assertEquals(2,profiles.size());
    Profile p=profiles.get(0);assertEquals(link,Profile.fromJson(p.json()).raw);assertEquals("FI FINLAND",p.name);assertEquals(1,WireGuardConfig.endpoint(p).getJSONArray("peers").length());
  }
  @Test public void openvpnKeepsMultipleRemotesCertificatesWrappingAndCredentials()throws Exception{
    Profile p=LinkParser.parseList(OVPN).get(0);assertEquals("openvpn",p.protocol);assertTrue(p.nativeExecutable());assertTrue(p.usesSingBox());
    Map<String,Object> values=new HashMap<>();values.put("openvpn-user:"+p.id,"user");values.put("openvpn-pass:"+p.id,"secret");values.put("socksPort",12080);values.put("httpPort",12081);
    JSONObject config=SingBoxConfigBuilder.build(p,prefs(values)),endpoint=config.getJSONArray("endpoints").getJSONObject(0),tls=endpoint.getJSONObject("tls");
    assertEquals(2,endpoint.getJSONArray("servers").length());assertEquals("tcp",endpoint.getJSONArray("servers").getJSONObject(1).getString("network"));
    assertEquals("user",endpoint.getString("username"));assertEquals("secret",endpoint.getString("password"));
    assertTrue(tls.getJSONArray("certificate").getString(0).contains("BEGIN CERTIFICATE"));assertTrue(tls.has("client_key"));
    assertEquals("tls_auth",tls.getJSONObject("control_wrap").getString("type"));assertEquals("client",tls.getJSONObject("control_wrap").getString("direction"));
    assertEquals(12080,config.getJSONArray("inbounds").getJSONObject(0).getInt("listen_port"));assertEquals(12081,config.getJSONArray("inbounds").getJSONObject(1).getInt("listen_port"));
  }
  @Test public void openvpnCredentialsAndTrustAreRequiredWithoutChangingOriginal()throws Exception{
    Profile p=ExternalProfiles.parseOrV2Ray(OVPN);String original=p.raw;assertTrue(OpenVpnConfigBuilder.needsCredentials(p));
    try{SingBoxConfigBuilder.build(p,prefs(Collections.emptyMap()));fail("Missing credentials accepted");}catch(IllegalArgumentException expected){assertEquals("OPENVPN_CREDENTIALS_REQUIRED",expected.getMessage());}
    Profile noCa=ExternalProfiles.parseOrV2Ray("client\ndev tun\nremote vpn.example.org\nca file.pem");
    assertEquals(1194,noCa.port);
    try{SingBoxConfigBuilder.build(noCa,prefs(Collections.emptyMap()));fail("Unavailable certificate path accepted");}catch(IllegalArgumentException expected){assertTrue(expected.getMessage().contains("CERTIFICATE"));}
    assertEquals(original,p.raw);
  }
  @Test public void sshAndAllExistingProtocolsParticipateInBestServerPlan()throws Exception{
    Profile ssh=ExternalProfiles.parseOrV2Ray("ssh://user:secret@example.org:2222#FI"),wg=ExternalProfiles.parseOrV2Ray(WG),ovpn=ExternalProfiles.parseOrV2Ray(OVPN);
    JSONObject config=SingBoxConfigBuilder.build(ssh,prefs(Collections.emptyMap())),out=config.getJSONArray("outbounds").getJSONObject(0);
    assertEquals("ssh",out.getString("type"));assertEquals("secret",out.getString("password"));assertFalse(ssh.external());
    Map<String,Integer> results=new HashMap<>();results.put(wg.id,20);results.put(ovpn.id,10);results.put(ssh.id,30);
    assertEquals(Arrays.asList(ovpn,wg,ssh),BestServerPlan.rank(Arrays.asList(wg,ssh,ovpn),results));
  }
  @Test public void translatesUserExamplesAndPreservesOffModeExactly(){
    for(String name:Arrays.asList("FI FINLAND", "FI Finland", "فنلاند FINLAND", "FI-finland"))assertEquals("فنلاند",CountryNames.label(name,true,false));
    for(String name:Arrays.asList("DE GERMNAY", "DE GERMANY", "DE Germany", "آلمان GERMNAY"))assertEquals("آلمان",CountryNames.label(name,true,false));
    assertEquals("فنلاند آلمان",CountryNames.label("FI FINLAND DE GERMNAY",true,false));
    assertEquals("FI FINLAND DE GERMNAY",CountryNames.label("FI FINLAND DE GERMNAY",false,false));
    assertEquals("آلمان @DE_GERMNAY https://fi.example.org/FI",CountryNames.label("DE @DE_GERMNAY https://fi.example.org/FI",true,false));
    assertEquals("فنلاند آلمان",CountryNames.label("fi finland de germnay",true,false));
    assertEquals("فنلاند",CountryNames.label("ＦＩ ＦＩＮＬＡＮＤ",true,false));
    assertEquals("المان",CountryNames.label("المان",false,false));
    assertEquals("آلمان",CountryNames.label("المان",true,false));
  }
  @Test public void additionalNativeUriFormatsAndSingBoxJsonKeepRouting()throws Exception{
    for(String uri:Arrays.asList("anytls://secret@example.org:443?sni=example.org#FI", "hysteria://secret@example.org:443?upmbps=20&downmbps=50", "socks5://user:pass@example.org:1080", "https://user:pass@example.org:443")){
      Profile p=ExternalProfiles.parseOrV2Ray(uri);assertTrue(p.nativeExecutable());assertTrue(p.usesSingBox());
      JSONObject config=SingBoxConfigBuilder.build(p,prefs(Collections.emptyMap()));assertEquals("proxy",config.getJSONObject("route").getString("final"));
      assertFalse(config.getJSONArray("outbounds").getJSONObject(0).getString("type").equals("direct"));
    }
    String raw="{\"remarks\":\"FI FINLAND\",\"outbounds\":[{\"type\":\"anytls\",\"tag\":\"node\",\"server\":\"example.org\",\"server_port\":443,\"password\":\"secret\",\"tls\":{\"enabled\":true}}],\"route\":{\"final\":\"node\",\"rules\":[{\"domain_suffix\":[\"test.example\"],\"outbound\":\"node\"}]}}";
    Profile p=LinkParser.parse(raw);assertEquals("singbox-json",p.protocol);assertTrue(p.usesSingBox());
    JSONObject c=SingBoxConfigBuilder.build(p,prefs(Collections.emptyMap()));assertEquals("node",c.getJSONObject("route").getString("final"));assertEquals(1,c.getJSONObject("route").getJSONArray("rules").length());assertEquals(2,c.getJSONArray("inbounds").length());assertFalse(c.has("remarks"));
    assertEquals(raw,p.raw);
  }
  @Test public void authenticatedHttpProxyIsNotTreatedAsSubscription(){
    assertTrue(AdditionalProtocols.authenticatedHttpProxy("https://user:pass@example.org:443"));
    assertTrue(AdditionalProtocols.authenticatedHttpProxy("http://user:pass@example.org:8080"));
    assertFalse(AdditionalProtocols.authenticatedHttpProxy("https://example.org/subscription"));
    assertFalse(AdditionalProtocols.authenticatedHttpProxy("socks5://user:pass@example.org:1080"));
  }
}
