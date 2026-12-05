package ir.nexora.android.ui;

import android.app.Instrumentation;
import android.app.Activity;
import android.os.Bundle;
import ir.nexora.android.core.*;
import java.net.*;

/** Checks actual native sing-box lifecycle; no VPN or external server required. */
public final class EngineRunner extends Instrumentation {
  private boolean freeFeed;
  private String dnsttPublicKey;
  public void onCreate(Bundle args) { super.onCreate(args); freeFeed="true".equals(args.getString("freeFeed")); dnsttPublicKey=args.getString("dnsttPublicKey"); start(); }
  public void onStart() {
    Bundle result = new Bundle();
    try {
      Profile p=LinkParser.parse("tuic://11111111-1111-4111-8111-111111111111:synthetic@example.invalid:443?alpn=h3");
      String config=SingBoxConfigBuilder.build(p,"1.1.1.1","").toString();
      for(int i=0;i<2;i++) {
        SingBoxRuntime.start(getTargetContext(),config);
        try(Socket socket=new Socket()) { socket.connect(new InetSocketAddress("127.0.0.1",10808),2000); }
        if(!SingBoxRuntime.isActive()) throw new Exception("Runtime not active");
        SingBoxRuntime.stop();
        if(SingBoxRuntime.isActive()) throw new Exception("Runtime not stopped");
      }
      if (dnsttPublicKey != null) {
        Profile d=LinkParser.parse("dnstt://"+dnsttPublicKey+"@t.example.org?resolver=10.0.2.2:15353");
        try {
          DnsttRuntime.start(getTargetContext(),d);
          try(Socket socket=new Socket("127.0.0.1",DnsttConfig.PORT)) {
            socket.setSoTimeout(30000);
            byte[] sent=new byte[8192]; for(int i=0;i<sent.length;i++) sent[i]=(byte)(i%251);
            socket.getOutputStream().write(sent);
            byte[] got=new byte[sent.length]; new java.io.DataInputStream(socket.getInputStream()).readFully(got);
            if(!java.util.Arrays.equals(sent,got)) throw new Exception("DNSTT payload mismatch");
          }
          if(!DnsttRuntime.isRunning()) throw new Exception("DNSTT exited early");
        } finally { DnsttRuntime.stop(); }
        if(DnsttRuntime.isRunning()) throw new Exception("DNSTT failed to stop");
      }
      if (!freeFeed) System.out.println("Native lifecycle verified without external DNS");
      if (freeFeed && SubscriptionClient.fetch("https://radarhub.top/v2ray.txt","Public test",null).profiles.isEmpty()) throw new Exception("Empty free feed");
      result.putString("stream","PASS native sing-box start, local SOCKS listener, stop and restart\n");
      finish(Activity.RESULT_OK,result);
    } catch(Throwable error) {
      SingBoxRuntime.stop(); result.putString("stream","FAILED "+error.toString()+"\n");
      finish(Activity.RESULT_CANCELED,result);
    }
  }
}
