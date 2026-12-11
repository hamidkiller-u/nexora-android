package ir.nexora.android.core;
import org.junit.Test;
import org.json.*;
import java.util.*;
import static org.junit.Assert.*;
public class ProtocolFiles212Test {
 @Test public void fileKeepsAuthenticatedProxyAndMixedProtocols()throws Exception {
  String proxy="https://test:secret@example.org:443#";
  TransferCodec.Envelope e=TransferCodec.decode(proxy);
  assertEquals("configs",e.sources.get(0).kind);assertEquals("https",e.sources.get(0).profiles.get(0).protocol);
  String mixed="\uFEFF# mixed file\n"+proxy+" socks5://test:secret@example.org:1080# anytls://secret@example.org:443#\nSSH://user:pass@example.org:22#";
  assertEquals(4,TransferCodec.decode(mixed).sources.get(0).profiles.size());
  assertEquals(4,LinkParser.parseList(mixed).size());
  assertEquals("subscription",TransferCodec.decode("https://example.org/sub?token=abc").sources.get(0).kind);
 }
 @Test public void lowerCaseWireGuardDocumentAndEndpointOnlyFileImport()throws Exception {
  String wg="[interface]\nPrivateKey = AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAE=\nAddress = 10.0.0.2/32\n[peer]\nPublicKey = AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAI=\nEndpoint = example.org:51820\nAllowedIPs = 0.0.0.0/0";
  assertEquals("wireguard",TransferCodec.decode(wg).sources.get(0).profiles.get(0).protocol);
  String endpoint="{\"endpoints\":[{\"type\":\"wireguard\",\"tag\":\"wg\",\"address\":[\"10.0.0.2/32\"]}]}";
  assertEquals("singbox-json",TransferCodec.decode(endpoint).sources.get(0).profiles.get(0).protocol);
 }
 @Test public void blankSshAndWireguardNamesAndPorts()throws Exception {
  assertEquals("example.org",ExternalProfiles.parseOrV2Ray("SSH://user:pass@example.org:22#").name);
  assertThrows(IllegalArgumentException.class,()->ExternalProfiles.parseOrV2Ray("ssh://user:pass@example.org:65536#"));
  String wg="wireguard://AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAE%3D@example.org:51820?publickey=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAI%3D&address=10.0.0.2%2F32#";
  assertEquals("example.org",ExternalProfiles.parseOrV2Ray(wg).name);
 }
 @Test public void subscriptionBase64AndFilesAcceptAllUriProtocols()throws Exception {
  String id="11111111-1111-4111-8111-111111111111";
  String[] links={"vless://"+id+"@example.org:443?security=none#DE","trojan://pass@example.org:443#DE","ss://YWVzLTEyOC1nY206cGFzcw@example.org:443#DE","hy2://pass@example.org:443#DE","tuic://"+id+":pass@example.org:443#DE","dnstt://"+"ab".repeat(32)+"@t.example.org#DE","ssh://user:pass@example.org:22#DE","anytls://pass@example.org:443#DE","hysteria://pass@example.org:443#DE","socks5://u:p@example.org:1080#DE","socks4://u@example.org:1080#DE","http://u:p@example.org:8080#DE","https://u:p@example.org:443#DE"};
  String text=String.join("\n",links),encoded=Base64Url.encode(text.getBytes("UTF-8"));
  assertEquals(links.length,LinkParser.parseList(encoded).size());
  assertEquals(links.length,TransferCodec.decode(encoded).sources.get(0).profiles.size());
  assertEquals(links.length,TransferCodec.decode(new JSONArray(Arrays.asList(links)).toString()).sources.get(0).profiles.size());
 }
}
