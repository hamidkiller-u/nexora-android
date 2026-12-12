package ir.nexora.android.core;
import org.junit.Test;import static org.junit.Assert.*;
import java.net.*;import java.util.*;import org.json.JSONObject;
import java.io.*;import java.nio.charset.StandardCharsets;import java.util.concurrent.atomic.AtomicReference;

public class Subscription221Test {
  @Test public void dnsUsesTcpInsideTheProxyEvenForUdpRequests()throws Exception{
    Profile p=LinkParser.parse("trojan://secret@example.invalid:443#Germany");
    JSONObject config=ConfigBuilder.build(p,false,false,"1.1.1.1","");
    org.json.JSONArray outs=config.getJSONArray("outbounds");JSONObject dns=null;
    for(int i=0;i<outs.length();i++)if(outs.getJSONObject(i).optString("tag").equals("dns-out"))dns=outs.getJSONObject(i);
    assertNotNull(dns);assertEquals("tcp",dns.getJSONObject("settings").getString("network"));assertEquals("proxy",dns.getJSONObject("proxySettings").getString("tag"));
  }
  @Test public void decodesWindowsAccountFormats(){
    for(String value:new String[]{"hamid2","aGFtaWQy","base64:aGFtaWQy"})assertEquals("hamid2",SubscriptionNames.decode(value));
    assertEquals("",SubscriptionNames.decode("base64:U3Vic2NyaXB0aW9u"));
    assertEquals("",SubscriptionNames.decode("name\r\nforged"));
    assertEquals("",SubscriptionNames.decode(String.join("",Collections.nCopies(129,"x"))));
    assertEquals("hamid2",SubscriptionNames.fromLabels(Arrays.asList("👤️ (v2.0.6) | hamid2")));
    assertEquals("5319956038_6737",SubscriptionNames.fromLabels(Arrays.asList("🧍🏻: 5319956038_6737 | ⏳: 83 𝐃𝐀𝐘 | 🔋: 41.11 GB")));
    assertEquals("hamid2",SubscriptionNames.fromLabels(Arrays.asList("# profile-title: hamid2")));
    assertEquals("",SubscriptionNames.fromLabels(Arrays.asList("Germany1 نیم بها","77 GB")));
    assertEquals("hamidand",SubscriptionNames.fileName("attachment; filename*=UTF-8''hamidand"));
    assertEquals("حمید",SubscriptionNames.fileName("attachment; filename*=UTF-8''%D8%AD%D9%85%DB%8C%D8%AF"));
  }
  @Test public void realFetchUsesFilenameAlternateHeaderAndAccountSummary()throws Exception{
    ServerSocket server=new ServerSocket(0,8,InetAddress.getByName("127.0.0.1"));
    AtomicReference<Throwable> failure=new AtomicReference<>();
    Thread worker=new Thread(()->{try{for(int i=0;i<5;i++)try(Socket socket=server.accept()){
      BufferedReader reader=new BufferedReader(new InputStreamReader(socket.getInputStream(),StandardCharsets.UTF_8));
      String mode=reader.readLine().split(" ")[1].substring(1);String line;while((line=reader.readLine())!=null&&!line.isEmpty()){}
      String raw="trojan://secret@example.invalid:443#Germany";
      String body=mode.equals("summary")?raw+"\ntrojan://secret@example.invalid:444#"+URLEncoder.encode("👤️ (v2.0.6) | hamid2","UTF-8").replace("+","%20"):mode.equals("comment")?"# profile-title: hamid2\n"+raw:raw;
      byte[] bytes=body.getBytes(StandardCharsets.UTF_8);
      String headers="HTTP/1.1 200 OK\r\nConnection: close\r\nprofile-title: base64:U3Vic2NyaXB0aW9u\r\nContent-Length: "+bytes.length+"\r\n";
      if(mode.equals("file"))headers+="Content-Disposition: attachment; filename*=UTF-8''hamid2\r\n";
      if(mode.equals("header"))headers+="X-Subscription-Name: aGFtaWQy\r\n";
      if(mode.equals("userinfo"))headers+="subscription-userinfo: upload=1; username=hamid2\r\n";
      socket.getOutputStream().write((headers+"\r\n").getBytes(StandardCharsets.UTF_8));socket.getOutputStream().write(bytes);
    }}catch(Throwable e){failure.set(e);}},"subscription221-http");worker.setDaemon(true);worker.start();
    try{for(String mode:new String[]{"file","header","summary","comment","userinfo"}){
      SubscriptionClient.Result result=SubscriptionClient.fetch("http://127.0.0.1:"+server.getLocalPort()+"/"+mode,"hh",null);
      assertEquals(mode,"hamid2",result.group.getString("providerName"));assertEquals("hamid2 (hh)",SubscriptionMetadata.displayName(result.group));assertFalse(result.profiles.isEmpty());
    }}finally{server.close();worker.join(3000);}assertNull(failure.get());
  }
}
