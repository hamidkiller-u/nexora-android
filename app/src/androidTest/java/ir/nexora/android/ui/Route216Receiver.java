package ir.nexora.android.ui;
import android.content.*;import android.net.*;import java.net.*;import java.io.*;
/** Independent application UID reports its actual default network and transferred bytes. */
public final class Route216Receiver extends BroadcastReceiver {
 public void onReceive(Context c,Intent intent){PendingResult pending=goAsync();new Thread(()->{String token=intent.getStringExtra("token");try{
  ConnectivityManager cm=c.getSystemService(ConnectivityManager.class);Network network=cm.getActiveNetwork();NetworkCapabilities caps=cm.getNetworkCapabilities(network);
  boolean vpn=caps!=null&&caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN);boolean expected=intent.getBooleanExtra("vpn",false);if(vpn!=expected)throw new IOException("VPN route expected="+expected+" actual="+vpn);
  HttpURLConnection connection=(HttpURLConnection)new URL(intent.getStringExtra("url")).openConnection();connection.setConnectTimeout(5000);connection.setReadTimeout(5000);
  try(InputStream in=connection.getInputStream()){int count=0,n;byte[] buffer=new byte[4096];while((n=in.read(buffer))!=-1)count+=n;if(count!=131092)throw new IOException("payload "+count);android.util.Log.i("Nexora216",token+" PASS vpn="+vpn+" bytes="+count);}finally{connection.disconnect();}
 }catch(Throwable e){android.util.Log.e("Nexora216",token+" FAIL "+e.getClass().getSimpleName()+" "+e.getMessage());}finally{pending.finish();}},"route216-separate-uid").start();}
}
