package ir.nexora.android.core;
import org.junit.Test;
import static org.junit.Assert.*;
import java.net.URI;
import java.util.*;

public class Editor208Test {
  static final String ID="07316bd7-302f-4a56-811d-8c45fa1ee9cd";
  @Test public void realityFormRetainsUnknownParametersAndUsesEditedFields() throws Exception {
    Profile p=LinkParser.parse("vless://"+ID+"@example.org:443?security=reality&pbk=abc&sid=0123&type=ws&path=%2Fa%3Fb%3D1&custom=x%2By#DE%20Provider");
    ProfileEditor edit=new ProfileEditor(p);edit.host="next.example";edit.port="۸۴۴۳";edit.name="آلمان Provider ۲";edit.parameters.put("sni","new.example");
    Profile next=edit.profile();Map<String,String> q=LinkParser.query(new URI(next.raw));
    assertEquals("next.example",next.host);assertEquals(8443,next.port);assertEquals("x+y",q.get("custom"));assertEquals("/a?b=1",q.get("path"));assertEquals("abc",q.get("pbk"));assertEquals("new.example",q.get("sni"));
    assertEquals("example.org",p.host);assertEquals("DE Provider",p.name);
  }
  @Test public void shadowsocksKeepsColonAndUnicodeInPassword() throws Exception {
    Profile p=LinkParser.parse("ss://YWVzLTEyOC1nY206cGFzcw@example.org:443#test");
    ProfileEditor edit=new ProfileEditor(p);edit.password="a:b+#/رمز";
    ProfileEditor reopened=new ProfileEditor(edit.profile());assertEquals(edit.password,reopened.password);assertEquals("aes-128-gcm",reopened.cipher);
  }
  @Test public void vmessUnknownJsonFieldsSurvive() throws Exception {
    String json="{\"add\":\"example.org\",\"port\":443,\"id\":\""+ID+"\",\"net\":\"tcp\",\"custom\":{\"a\":1}}";
    ProfileEditor edit=new ProfileEditor(LinkParser.parse("vmess://"+Base64.getEncoder().encodeToString(json.getBytes("UTF-8"))));edit.host="new.example";
    String raw=edit.profile().raw;org.json.JSONObject obj=new org.json.JSONObject(LinkParser.unbase64(raw.substring(8)));
    assertEquals(1,obj.getJSONObject("custom").getInt("a"));assertEquals("new.example",obj.getString("add"));
  }
  @Test public void tuicPasswordAndOtherOptionsSurvive()throws Exception {
    ProfileEditor edit=new ProfileEditor(LinkParser.parse("tuic://"+ID+":secret@example.org:443?sni=site.example&congestion_control=bbr#GB"));
    edit.password="new:secret";ProfileEditor reopened=new ProfileEditor(edit.profile());assertEquals("new:secret",reopened.password);assertEquals("bbr",reopened.parameters.get("congestion_control"));
  }
  @Test public void titlePreservesProviderSymbolsAndGetsCountryFlag() {
    assertTrue(CountryNames.label("DE ⚡ MyProvider 1 half-price",true,false).contains("⚡ MyProvider"));assertEquals("🇩🇪",CountryNames.flag("DE MyProvider"));assertEquals("آلمان ⚡ MyProvider",CountryNames.withoutFlags("🇩🇪 آلمان ⚡ MyProvider"));
  }
  @Test public void listFiltersAndRanksWithoutDroppingProfiles()throws Exception {
    List<Profile> list=new ArrayList<>();for(int i=0;i<2000;i++){Profile p=LinkParser.parse("trojan://pw@e.example:443#DE-"+i);p.pingStatus=2000-i;p.favorite=i%2==0;list.add(p);}
    List<Profile> result=ServerListQuery.select(list,"all",true,"",true,false);assertEquals(1000,result.size());assertEquals(2000,result.get(0).pingStatus);assertEquals(2000,list.get(0).pingStatus);
    assertEquals(2000,ServerListQuery.select(list,"all",false,"آلمان",true,false).size());
  }
}
