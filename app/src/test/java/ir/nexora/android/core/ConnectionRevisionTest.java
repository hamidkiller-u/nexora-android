package ir.nexora.android.core;

import org.junit.Test;
import static org.junit.Assert.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

public class ConnectionRevisionTest {
  private Profile profile(int port) throws Exception {
    return LinkParser.parse("trojan://test@127.0.0.1:"+port+"?security=tls#US-test");
  }
  @Test public void countryChipDoesNotDuplicateCountryInTitle() { assertEquals("Provider",CountryNames.title("DE Germany | Provider")); }
  @Test public void lastPingSurvivesDiskSerialization() throws Exception {
    Profile original=profile(443);original.latency=87;original.pingAt=1234567L;original.pingStatus=-1;
    Profile restored=Profile.fromJson(original.json());
    assertEquals(87,restored.latency);assertEquals(1234567L,restored.pingAt);assertEquals(-1,restored.pingStatus);
    assertEquals(original.raw,restored.raw);
  }
  @Test public void connectivityFallsBackAndUsesExplicitHttpProxy() throws Exception {
    try(ServerSocket proxy=new ServerSocket(0,4,InetAddress.getByName("127.0.0.1"))){
      ExecutorService worker=Executors.newSingleThreadExecutor();
      Future<List<String>> requests=worker.submit(()->{
        List<String> lines=new ArrayList<>();
        for(int i=0;i<2;i++)try(Socket socket=proxy.accept()){
          socket.setSoTimeout(3000);BufferedReader in=new BufferedReader(new InputStreamReader(socket.getInputStream(),StandardCharsets.US_ASCII));
          lines.add(in.readLine());String line;while((line=in.readLine())!=null&&!line.isEmpty()){}
          String response=i==0?"HTTP/1.1 503 Unavailable\r\nContent-Length: 0\r\nConnection: close\r\n\r\n":"HTTP/1.1 204 No Content\r\nContent-Length: 0\r\nConnection: close\r\n\r\n";
          socket.getOutputStream().write(response.getBytes(StandardCharsets.US_ASCII));
        }return lines;
      });
      try{
        int ping=ConnectivityProbe.verify(new Proxy(Proxy.Type.HTTP,new InetSocketAddress("127.0.0.1",proxy.getLocalPort())),new String[]{"http://first.invalid/check","http://second.invalid/check"});
        assertTrue(ping>0);List<String> lines=requests.get(5,TimeUnit.SECONDS);
        assertTrue(lines.stream().anyMatch(l->l.contains("first.invalid")));assertTrue(lines.stream().anyMatch(l->l.contains("second.invalid")));
      }finally{worker.shutdownNow();}
    }
  }
}
