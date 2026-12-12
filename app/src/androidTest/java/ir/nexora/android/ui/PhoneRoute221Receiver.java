package ir.nexora.android.ui;
import android.content.*;
import android.net.*;
import java.net.*;
import javax.net.ssl.HttpsURLConnection;

/** Runs under the separate test APK UID, so requests really traverse Android's VPN route. */
public final class PhoneRoute221Receiver extends BroadcastReceiver {
  public void onReceive(Context c,Intent intent){PendingResult result=goAsync();new Thread(()->{
    StringBuilder report=new StringBuilder();boolean ok=true;
    try{
      ConnectivityManager cm=c.getSystemService(ConnectivityManager.class);
      NetworkCapabilities caps=cm.getNetworkCapabilities(cm.getActiveNetwork());
      if(caps==null||!caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN))throw new Exception("Default route is not VPN");
      report.append("VPN route verified; ");
      for(String host:new String[]{"www.gstatic.com","telegram.org","www.instagram.com"}){
        long start=android.os.SystemClock.elapsedRealtime();
        HttpsURLConnection connection=null;
        try{
          InetAddress[] addresses=InetAddress.getAllByName(host);
          connection=(HttpsURLConnection)new URL("https://"+host+(host.equals("www.gstatic.com")?"/generate_204":"/")).openConnection();
          connection.setConnectTimeout(10000);connection.setReadTimeout(10000);connection.setInstanceFollowRedirects(false);
          int status=connection.getResponseCode();
          report.append(host).append(" DNS=").append(addresses.length).append(" TLS HTTP=").append(status).append(" ").append(android.os.SystemClock.elapsedRealtime()-start).append("ms; ");
          if(status<200||status>499)ok=false;
        }catch(Exception failure){ok=false;report.append(host).append(" ").append(failure.getClass().getSimpleName()).append("; ");}
        finally{if(connection!=null)connection.disconnect();}
      }
      try(DatagramSocket dns=new DatagramSocket()){
        dns.setSoTimeout(8000);
        java.io.ByteArrayOutputStream packet=new java.io.ByteArrayOutputStream();
        java.io.DataOutputStream data=new java.io.DataOutputStream(packet);
        data.writeShort(0x221);data.writeShort(0x100);data.writeShort(1);data.writeShort(0);data.writeShort(0);data.writeShort(0);
        for(String label:"telegram.org".split("\\.")){byte[] bytes=label.getBytes(java.nio.charset.StandardCharsets.US_ASCII);data.writeByte(bytes.length);data.write(bytes);}data.writeByte(0);data.writeShort(1);data.writeShort(1);
        byte[] bytes=packet.toByteArray();dns.send(new DatagramPacket(bytes,bytes.length,InetAddress.getByName("1.1.1.1"),53));
        DatagramPacket reply=new DatagramPacket(new byte[2048],2048);dns.receive(reply);byte[] response=reply.getData();
        if(reply.getLength()<12||response[0]!=2||(response[1]&255)!=0x21||(response[3]&15)!=0)throw new Exception("Invalid UDP DNS reply");
        report.append("UDP DNS verified; ");
      }catch(Exception e){ok=false;report.append("UDP DNS ").append(e.getClass().getSimpleName()).append("; ");}
      java.util.concurrent.ExecutorService bulk=java.util.concurrent.Executors.newFixedThreadPool(4);
      try{
        java.util.List<java.util.concurrent.Future<Integer>> requests=new java.util.ArrayList<>();
        for(int n=0;n<8;n++)requests.add(bulk.submit(()->{
          HttpsURLConnection connection=(HttpsURLConnection)new URL("https://www.gstatic.com/generate_204").openConnection();connection.setConnectTimeout(10000);connection.setReadTimeout(10000);
          try{return connection.getResponseCode();}finally{connection.disconnect();}
        }));
        int passed=0;for(java.util.concurrent.Future<Integer> request:requests)if(request.get(15,java.util.concurrent.TimeUnit.SECONDS)==204)passed++;
        report.append("concurrent HTTPS ").append(passed).append("/8; ");if(passed!=8)ok=false;
      }catch(Exception e){ok=false;report.append("concurrent HTTPS ").append(e.getClass().getSimpleName()).append("; ");}finally{bulk.shutdownNow();}
      result.setResultCode(ok?-1:0);result.setResultData(report.toString());
    }catch(Throwable failure){result.setResultCode(0);result.setResultData(failure.toString());}finally{result.finish();}
    },"phone220-route").start();}
}
