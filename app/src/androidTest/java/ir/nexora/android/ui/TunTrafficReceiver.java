package ir.nexora.android.ui;

import android.content.*;
import java.net.*;
import java.io.*;

/** Runs under the test APK UID, which is deliberately included in Android's real VPN routes. */
public final class TunTrafficReceiver extends BroadcastReceiver {
  public void onReceive(Context context,Intent intent){
    PendingResult result=goAsync();String url=intent.getStringExtra("url"),token=intent.getStringExtra("token");
    new Thread(()->{try{
      android.net.ConnectivityManager manager=context.getSystemService(android.net.ConnectivityManager.class);android.net.Network vpn=null;
      for(android.net.Network n:manager.getAllNetworks()){android.net.NetworkCapabilities caps=manager.getNetworkCapabilities(n);if(caps!=null&&caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN))vpn=n;}
      if(vpn==null)throw new IOException("No VPN visible to test UID "+android.os.Process.myUid());
      URL address=new URL(url);
      android.util.Log.i("NexoraTun212",token+" START uid="+android.os.Process.myUid()+" net="+vpn+" destination="+address.getHost());
      try(Socket socket=vpn.getSocketFactory().createSocket()){
        socket.connect(new InetSocketAddress(address.getHost(),address.getPort()),5000);socket.setSoTimeout(5000);
        socket.getOutputStream().write(("GET / HTTP/1.1\r\nHost: "+address.getHost()+"\r\nConnection: close\r\n\r\n").getBytes("US-ASCII"));
        try(InputStream in=socket.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)out.write(b,0,n);String response=out.toString("UTF-8");int offset=response.indexOf("\r\n\r\n")+4;android.util.Log.i("NexoraTun212",token+" PASS bytes="+(out.size()-offset)+" "+response.substring(offset,offset+19));}
      }
    }catch(Throwable e){android.util.Log.e("NexoraTun212",token+" FAIL "+e.getClass().getSimpleName()+": "+e.getMessage());}finally{result.finish();}},"tun-client-separate-uid").start();
  }
}
