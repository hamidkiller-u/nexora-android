package ir.nexora.android.ui;

import android.app.*;
import android.os.Bundle;
import android.content.*;
import android.content.SharedPreferences;
import ir.nexora.android.core.*;
import io.nekohasekai.libbox.Libbox;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Actual bundled libbox, local protocol peers and HTTP payload verification; no provider credentials. */
public final class Internal211Runner extends Instrumentation {
  int checks;
  static final String WG_KEY="AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAE=";
  static final String WG_SERVER_KEY="AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAI=",WG_SERVER_PUBLIC="rYxIwmdlrqetxTYolgXBq+qVBQCT29IYyWq9JIGgNWU=";
  static final String WG_PUBLIC="/TOE4TKtAqVsePRVR+5AA43HkAK5DSntkOCO7nYq5xU=";
  void check(boolean value,String label){if(!value)throw new AssertionError(label);checks++;Bundle b=new Bundle();b.putString("stream","PASS "+label+"\n");sendStatus(0,b);}
  String asset(String name)throws Exception{try(InputStream in=getContext().getAssets().open(name);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)out.write(b,0,n);return out.toString("UTF-8");}}
  void validate(String json,String label)throws Exception{Libbox.checkConfig(json);check(true,label);}
  public void onCreate(Bundle args){super.onCreate(args);NativeEnvironment.singBox=true;start();}
  public void onStart(){Bundle result=new Bundle();try{
    Context context=getTargetContext();SharedPreferences prefs=context.getSharedPreferences("internal211",0);prefs.edit().clear().putString("dns","1.1.1.1").putInt("socksPort",19180).putInt("httpPort",19181).commit();
    String crt=asset("local211.crt"),key=asset("local211.key");
    String wg="[Interface]\nPrivateKey = "+WG_KEY+"\nAddress = 10.77.0.2/32\n[Peer]\nPublicKey = "+WG_SERVER_PUBLIC+"\nEndpoint = 127.0.0.1:19182\nAllowedIPs = 0.0.0.0/0\nPersistentKeepalive = 1";
    Profile wgProfile=ExternalProfiles.parseOrV2Ray(wg);
    JSONObject wgConfig=SingBoxConfigBuilder.build(wgProfile,prefs);
    SingBoxEngine.start(context,new JSONObject().put("inbounds",new JSONArray()).put("outbounds",new JSONArray().put(new JSONObject().put("type","direct").put("tag","direct"))).toString());
    SingBoxEngine.stop();
    validate(wgConfig.toString(),"native WireGuard endpoint schema and construction");
    JSONObject wgServer=new JSONObject().put("type","wireguard").put("tag","wg-server").put("address",new JSONArray().put("10.77.0.1/32"))
        .put("private_key",WG_SERVER_KEY).put("listen_port",19182).put("peers",new JSONArray().put(new JSONObject().put("public_key",WG_PUBLIC).put("allowed_ips",new JSONArray().put("10.77.0.2/32"))));
    wgConfig.getJSONArray("endpoints").put(wgServer);
    prependDirect(wgConfig,"wg-server");
    validate(wgConfig.toString(),"native WireGuard client and server construction");
    traffic(context,wgConfig,"WireGuard encrypted local traffic");

    String ovpn="client\ndev tun\nproto udp\nremote 127.0.0.1 19183\nauth-user-pass\nremote-cert-tls server\n<ca>\n"+crt+"\n</ca>";
    Profile op=ExternalProfiles.parseOrV2Ray(ovpn);prefs.edit().putString("openvpn-user:"+op.id,"nexora").putString("openvpn-pass:"+op.id,"local-test").commit();
    JSONObject config=SingBoxConfigBuilder.build(op,prefs);
    validate(config.toString(),"native OpenVPN TLS client schema, CA and login");
    JSONObject server=new JSONObject().put("type","openvpn-server").put("tag","ovpn-server").put("listen","127.0.0.1").put("listen_port",19183)
        .put("network","udp").put("address",new JSONArray().put("10.78.0.1/24"))
        .put("users",new JSONArray().put(new JSONObject().put("username","nexora").put("password","local-test")))
        .put("tls",new JSONObject().put("certificate",new JSONArray().put(crt)).put("key",new JSONArray().put(key)).put("verify_client_certificate","none"));
    config.getJSONArray("endpoints").put(server);prependDirect(config,"ovpn-server");
    validate(config.toString(),"native OpenVPN client and server construction");
    traffic(context,config,"OpenVPN authenticated local traffic");

    validate(SingBoxConfigBuilder.build(ExternalProfiles.parseOrV2Ray("ssh://user:password@127.0.0.1:22"),prefs).toString(),"native SSH outbound configuration");
    validate(SingBoxConfigBuilder.build(LinkParser.parse("tuic://11111111-1111-4111-8111-111111111111:secret@example.org:443?alpn=h3"),prefs).toString(),"native TUIC configuration");
    for(String uri:Arrays.asList("anytls://secret@example.org:443?sni=example.org", "hysteria://secret@example.org:443?upmbps=10&downmbps=50", "socks5://user:secret@127.0.0.1:1080", "https://user:secret@example.org:443"))
      validate(SingBoxConfigBuilder.build(ExternalProfiles.parseOrV2Ray(uri),prefs).toString(),"native extra protocol "+uri.substring(0,uri.indexOf(':')));
    validate(SingBoxConfigBuilder.build(LinkParser.parse("{\"remarks\":\"FI FINLAND\",\"name\":\"Display title\",\"outbounds\":[{\"type\":\"socks\",\"tag\":\"proxy\",\"server\":\"127.0.0.1\",\"server_port\":1080}]}"),prefs).toString(),"native imported JSON excludes display metadata");
    check(CountryNames.label("FI FINLAND DE GERMNAY",true,false).equals("فنلاند آلمان"),"Persian country labels on Android");
    check(CountryNames.label("FI FINLAND DE GERMNAY",false,false).equals("FI FINLAND DE GERMNAY"),"translation off preserves exact name on Android");
    result.putString("stream","PASS "+checks+" real native and translation checks\n");finish(Activity.RESULT_OK,result);
  }catch(Throwable failure){result.putString("stream","FAIL "+android.util.Log.getStackTraceString(failure));finish(Activity.RESULT_CANCELED,result);}finally{SingBoxEngine.stop();}}
  void prependDirect(JSONObject config,String inbound)throws Exception{
    JSONArray previous=config.getJSONObject("route").getJSONArray("rules"),rules=new JSONArray().put(new JSONObject().put("inbound",new JSONArray().put(inbound)).put("action","route").put("outbound","direct").put("override_address","127.0.0.1"));
    for(int i=0;i<previous.length();i++)if(!previous.getJSONObject(i).optBoolean("ip_is_private",false))rules.put(previous.get(i));config.getJSONObject("route").put("rules",rules);
  }
  void traffic(Context context,JSONObject config,String label)throws Exception{
    ExecutorService threads=Executors.newSingleThreadExecutor();
    try(ServerSocket server=new ServerSocket(0,8,InetAddress.getByName("127.0.0.1"))){
      server.setSoTimeout(20000);
      threads.submit(()->{try{while(!Thread.currentThread().isInterrupted()){try(Socket socket=server.accept()){
        socket.setSoTimeout(5000);BufferedReader in=new BufferedReader(new InputStreamReader(socket.getInputStream(),StandardCharsets.US_ASCII));String line;
        while((line=in.readLine())!=null&&!line.isEmpty()){}
        byte[] body="nexora-native-payload".getBytes(StandardCharsets.US_ASCII);
        socket.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Length: "+body.length+"\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));socket.getOutputStream().write(body);
      }}}catch(Exception done){}});
      SingBoxEngine.start(context,config.toString());
      Exception last=null;
      for(int attempt=0;attempt<4;attempt++){
        try(Socket socket=new Socket()){
          socket.connect(new InetSocketAddress("127.0.0.1",19181),3000);socket.setSoTimeout(8000);
          // A nonlocal address must traverse the encrypted link. Only the server endpoint
          // can translate it to our loopback listener; the client's stack cannot shortcut it.
          String target="198.18.0.1:"+server.getLocalPort();socket.getOutputStream().write(("GET http://"+target+"/verify HTTP/1.1\r\nHost: "+target+"\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
          ByteArrayOutputStream output=new ByteArrayOutputStream();byte[] bytes=new byte[1024];int n;while((n=socket.getInputStream().read(bytes))!=-1){output.write(bytes,0,n);if(output.toString("UTF-8").contains("nexora-native-payload"))break;}
          if(!output.toString("UTF-8").contains("nexora-native-payload"))throw new IOException("Payload was not delivered");check(true,label);return;
        }catch(Exception failure){last=failure;android.os.SystemClock.sleep(300);}
      }
      throw last;
    }finally{SingBoxEngine.stop();threads.shutdownNow();}
  }
}
