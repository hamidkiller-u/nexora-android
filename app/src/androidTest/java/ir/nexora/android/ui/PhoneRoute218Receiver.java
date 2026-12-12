package ir.nexora.android.ui;
import android.content.*;import android.net.*;import java.net.*;
public final class PhoneRoute218Receiver extends BroadcastReceiver {
 public void onReceive(Context c,Intent i){PendingResult result=goAsync();new Thread(()->{try{
  ConnectivityManager cm=c.getSystemService(ConnectivityManager.class);NetworkCapabilities caps=cm.getNetworkCapabilities(cm.getActiveNetwork());
  if(caps==null||!caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN))throw new Exception("Independent app default route is not VPN");
  HttpURLConnection connection=(HttpURLConnection)new URL("https://www.gstatic.com/generate_204").openConnection();connection.setConnectTimeout(15000);connection.setReadTimeout(15000);connection.setInstanceFollowRedirects(false);
  int status=connection.getResponseCode();connection.disconnect();if(status!=204)throw new Exception("HTTPS status "+status);
  result.setResultCode(-1);result.setResultData("Independent app: VPN default route + HTTPS 204 verified");
 }catch(Throwable e){result.setResultCode(0);result.setResultData(e.toString());}finally{result.finish();}},"phone218-route").start();}
}
