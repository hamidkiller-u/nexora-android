package ir.nexora.android.core;

import android.content.SharedPreferences;
import java.lang.reflect.Proxy;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.Test;
import org.json.JSONObject;
import static org.junit.Assert.*;

/** Export actual client configurations so native executables can validate their schemas. */
public class NativeConfigFixturesTest {
  @Test public void exportSupportedConfigurations() throws Exception {
    String uuid="11111111-1111-4111-8111-111111111111";
    String vmess=Base64.getEncoder().encodeToString(("{\"add\":\"example.org\",\"port\":443,\"id\":\""+uuid+"\",\"net\":\"ws\",\"tls\":\"tls\",\"sni\":\"example.org\",\"path\":\"/test\"}").getBytes(StandardCharsets.UTF_8));
    String[][] fixtures={{"vless-tcp","vless://"+uuid+"@127.0.0.1:443?security=none"},
      {"vless-tls","vless://"+uuid+"@example.org:443?security=tls&type=ws&sni=example.org&path=%2Ftest"},
      {"vless-reality","vless://"+uuid+"@example.org:443?security=reality&pbk=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA&sid=0123456789abcdef&sni=example.org&fp=chrome"},
      {"vmess","vmess://"+vmess},{"trojan","trojan://sample@example.org:443?security=tls"},
      {"ss","ss://YWVzLTI1Ni1nY206c2FtcGxl@example.org:443"},
      {"hysteria2","hysteria2://sample@example.org:443?sni=example.org"},
      {"dnstt","dnstt://0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef@t.example.org?resolver=1.1.1.1:53"},
      {"tuic","tuic://"+uuid+":sample@example.org:443?sni=example.org&alpn=h3"}};
    Path folder=Paths.get("build/native-configs");Files.createDirectories(folder);
    Map<String,Object> values=new HashMap<>();values.put("iran",true);values.put("ads",true);values.put("adult",true);
    values.put("bypass","example.net");values.put("socksPort",12080);values.put("httpPort",12081);
    SharedPreferences prefs=(SharedPreferences)Proxy.newProxyInstance(SharedPreferences.class.getClassLoader(),new Class[]{SharedPreferences.class},(proxy,method,args)->values.getOrDefault(args[0],args[1]));
    for(String[] fixture:fixtures) {
      Profile profile=LinkParser.parse(fixture[1]);
      JSONObject config=profile.protocol.equals("tuic")?SingBoxConfigBuilder.build(profile,prefs):ConfigBuilder.build(profile,prefs);
      assertEquals(2,config.getJSONArray("inbounds").length());
      Files.write(folder.resolve(fixture[0]+".json"),config.toString(2).getBytes(StandardCharsets.UTF_8));
    }
  }
}
