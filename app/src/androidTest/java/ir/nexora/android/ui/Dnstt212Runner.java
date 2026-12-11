package ir.nexora.android.ui;
import android.app.*;import android.content.*;import android.os.*;import ir.nexora.android.core.*;import java.net.*;import java.io.*;
public final class Dnstt212Runner extends Instrumentation {
 public void onCreate(Bundle b){super.onCreate(b);start();}
 public void onStart(){Bundle b=new Bundle();try{
 String key;try(InputStream in=getContext().getAssets().open("dnstt212.pub")){ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[256];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);key=out.toString("UTF-8").trim();}
 Profile p=ExternalProfiles.parseOrV2Ray("dnstt://"+key+"@t.nexora.test?resolver=10.0.2.2:19553#DE");
 DnsttRuntime.start(getTargetContext(),p,19554);
 try(Socket s=new Socket("127.0.0.1",19554)){
 s.setSoTimeout(30000);InputStream in=s.getInputStream();OutputStream out=s.getOutputStream();
 out.write(new byte[]{5,1,0});out.flush();if(in.read()!=5||in.read()!=0)throw new IOException("SOCKS greeting");
 out.write(new byte[]{5,1,0,1,93,(byte)184,(byte)216,34,75,(byte)245});out.flush();
 byte[] response=new byte[10];new DataInputStream(in).readFully(response);if(response[1]!=0)throw new IOException("SOCKS connect");
 out.write("GET / HTTP/1.1\r\nHost: nexora.test\r\nConnection: close\r\n\r\n".getBytes("US-ASCII"));out.flush();
 ByteArrayOutputStream payload=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)payload.write(buf,0,n);
 String text=payload.toString("UTF-8");int offset=text.indexOf("\r\n\r\n")+4;if(payload.size()-offset!=131092||!text.substring(offset).startsWith("nexora-real-tun-212"))throw new IOException("Payload mismatch");
 }
 if(!DnsttRuntime.isRunning())throw new IOException("Process stopped");DnsttRuntime.stop();if(DnsttRuntime.isRunning())throw new IOException("Process leaked");
 b.putString("stream","PASS bundled x86 DNSTT encrypted DNS tunnel transfers 128 KiB and stops cleanly\n");finish(Activity.RESULT_OK,b);
 }catch(Throwable e){b.putString("stream","FAIL "+android.util.Log.getStackTraceString(e));finish(Activity.RESULT_CANCELED,b);}finally{DnsttRuntime.stop();}}
}
