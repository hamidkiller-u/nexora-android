package ir.nexora.android.ui;
import android.content.*;
import android.net.*;
import java.net.*;
import javax.net.ssl.HttpsURLConnection;

/** Runs under the separate test APK UID, so requests really traverse Android's VPN route. */
public final class PhoneRoute220Receiver extends BroadcastReceiver {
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
      result.setResultCode(ok?-1:0);result.setResultData(report.toString());
    }catch(Throwable failure){result.setResultCode(0);result.setResultData(failure.toString());}finally{result.finish();}
    },"phone220-route").start();}
}
