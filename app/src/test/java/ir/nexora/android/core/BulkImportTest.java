package ir.nexora.android.core;

import static org.junit.Assert.*;
import org.junit.Test;
import org.json.*;
import java.util.*;

public class BulkImportTest {
  static String link(int i) { return "trojan://sample@server"+i+".invalid:443?security=tls#DE%20Premium%20"+i; }
  @Test public void thousandsOfConfigsStayOneBatchAndDeduplicate() throws Exception {
    StringBuilder text=new StringBuilder();
    for(int i=0;i<5000;i++)text.append(link(i)).append(i%2==0?' ':'\n');
    text.append(link(0)).append("\ninvalid line\n");
    List<Profile> profiles=LinkParser.parseList(text.toString());
    assertEquals(5000,profiles.size());String id=ImportBatch.id(profiles);
    Collections.reverse(profiles);assertEquals(id,ImportBatch.id(profiles));
    for(Profile p:profiles)p.assignGroup(id);
    assertEquals(1,profiles.stream().map(p->p.group).distinct().count());
    assertEquals(5000,profiles.stream().map(p->p.id).distinct().count());
  }
  @Test public void mixedJsonAndLinksTransferAsOneLosslessArray() throws Exception {
    String json="{\"outbounds\":[{\"protocol\":\"trojan\",\"settings\":{\"servers\":[{\"address\":\"example.invalid\",\"port\":443,\"password\":\"sample\"}]}}]}";
    String value=new JSONArray().put(link(1)).put(json).toString();
    List<Profile> profiles=TransferCodec.strictProfiles(value);
    assertEquals(2,profiles.size());assertEquals(json,profiles.get(1).raw);
    assertEquals(2,LinkParser.parseList(value).size());
  }
  @Test public void readableLinkLabelsDoNotBreakConnectionConfig() throws Exception {
    Profile p=LinkParser.parse("trojan://sample@example.invalid:443#Germany Premium");
    assertEquals("Germany Premium",p.name);
    assertEquals("trojan",LinkParser.outbound(p).getString("protocol"));
  }
  @Test public void countriesPreferNamesOverIncidentalCodes() {
    assertEquals("DE",CountryNames.country("Server in Germany"));
    assertEquals("US",CountryNames.country("USA Premium"));
    assertEquals("GB",CountryNames.country("London Backup"));
    assertEquals("بریتانیا پشتیبان",CountryNames.label("London Backup",true,false));
  }
  @Test public void invalidDnsCannotBeSaved() {
    assertEquals("1.1.1.1",ConnectionSettings.dns(" 1.1.1.1 "));
    assertTrue(ConnectionSettings.dns("2606:4700:4700::1111").contains(":"));
    for(String value:new String[]{"999.1.1.1","abc","1.1","....","1::2::3","127.0.0.1:53","example.com"})
      try {ConnectionSettings.dns(value);fail(value);}catch(IllegalArgumentException expected){}
  }
  @Test(expected=Exception.class) public void emptyBase64CannotRecurseForever() throws Exception {
    TransferCodec.strictProfiles("====");
  }
}
