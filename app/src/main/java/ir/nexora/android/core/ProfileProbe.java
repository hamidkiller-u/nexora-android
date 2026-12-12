package ir.nexora.android.core;

import android.content.*;
import android.os.*;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import org.json.*;

/** Private core and ports, independent of the live connection. */
public final class ProfileProbe implements AutoCloseable {
  private final Context app;
  private final BooleanSupplier aborted;
  private final ExecutorService ipc=Executors.newSingleThreadExecutor();
  private final CountDownLatch ready=new CountDownLatch(1);
  private volatile IProfileProbe remote;
  private boolean bound;
  private final ServiceConnection connection=new ServiceConnection() {
    public void onServiceConnected(ComponentName name,IBinder binder){remote=IProfileProbe.Stub.asInterface(binder);ready.countDown();}
    public void onServiceDisconnected(ComponentName name){remote=null;}
    public void onNullBinding(ComponentName name){ready.countDown();}
    public void onBindingDied(ComponentName name){remote=null;ready.countDown();}
  };
  public ProfileProbe(Context context,BooleanSupplier abort) throws Exception {
    this(context,abort,0);
  }
  public ProfileProbe(Context context,BooleanSupplier abort,int slot) throws Exception {
    app=context.getApplicationContext();aborted=abort;
    if(Looper.myLooper()==Looper.getMainLooper())throw new IllegalStateException("PROBE_ON_MAIN");
    bound=app.bindService(new Intent(app,slot==1?ProbeServiceTwo.class:slot==2?ProbeServiceThree.class:ProbeService.class),connection,Context.BIND_AUTO_CREATE|Context.BIND_IMPORTANT);
    try {
      long limit=System.nanoTime()+TimeUnit.SECONDS.toNanos(8);
      while(bound&&!ready.await(100,TimeUnit.MILLISECONDS)) {
        if(abort.getAsBoolean()||System.nanoTime()>limit)throw new IOException("PROBE_BIND_TIMEOUT");
      }
      if(remote==null)throw new IOException("PROBE_BIND_FAILED");
    }catch(Exception failure){close();throw failure;}
  }
  public int measure(Profile p) throws Exception {
    if(!p.nativeExecutable())return -2;
    int socks,http;
    try(ServerSocket first=new ServerSocket(0,1,InetAddress.getLoopbackAddress());ServerSocket second=new ServerSocket(0,1,InetAddress.getLoopbackAddress())) {
      socks=first.getLocalPort();http=second.getLocalPort();
    }
    String dns=Store.get(app).prefs.getString("dns","1.1.1.1");
    JSONObject config;
    if(p.usesSingBox()) {
      config=SingBoxConfigBuilder.build(p,Store.get(app).prefs);
      config.getJSONArray("inbounds").getJSONObject(0).put("listen","127.0.0.1").put("listen_port",socks);
      config.getJSONArray("inbounds").getJSONObject(1).put("listen","127.0.0.1").put("listen_port",http);
    }else {
      config=ConfigBuilder.build(p,false,false,dns,"",Store.get(app).prefs.getBoolean("fragmentTls",false));
      if(p.protocol.equals("dnstt"))try(ServerSocket local=new ServerSocket(0,1,InetAddress.getLoopbackAddress())) {
        config.getJSONArray("outbounds").getJSONObject(0).getJSONObject("settings").getJSONArray("servers").getJSONObject(0).put("port",local.getLocalPort());
      }
      config.getJSONArray("inbounds").getJSONObject(0).put("port",socks);
      config.getJSONArray("inbounds").put(new JSONObject().put("protocol","http").put("tag","http-in").put("listen","127.0.0.1").put("port",http));
    }
    final String payload=p.json().toString(),json=config.toString();
    IProfileProbe engine=remote;
    if(engine==null)throw new IOException("PROBE_DISCONNECTED");
    Future<Integer> call=ipc.submit(()->engine.measure(payload,json,http));
    long limit=System.nanoTime()+TimeUnit.SECONDS.toNanos(p.protocol.equals("openvpn")?15:9);
    try {
      while(true){
        if(aborted.getAsBoolean()||Thread.currentThread().isInterrupted())throw new InterruptedIOException();
        try{return call.get(100,TimeUnit.MILLISECONDS);}
        catch(TimeoutException pending){if(System.nanoTime()>limit)throw new IOException("PROBE_TIMEOUT");}
      }
    }catch(Exception failure){try{engine.cancel();}catch(RemoteException ignored){}call.cancel(true);throw failure;}
  }
  public int[] measureBatch(java.util.List<Profile> profiles)throws Exception {
    java.util.List<ServerSocket> reservations=new java.util.ArrayList<>();java.util.List<Integer> ports=new java.util.ArrayList<>();
    String config;
    try {
      for(Profile p:profiles){ServerSocket socket=new ServerSocket(0,1,InetAddress.getLoopbackAddress());reservations.add(socket);ports.add(socket.getLocalPort());}
      config=BatchProbeConfig.build(profiles,ports).toString();
    }finally{for(ServerSocket socket:reservations)socket.close();}
    IProfileProbe engine=remote;if(engine==null)throw new IOException("PROBE_DISCONNECTED");
    int[] numbers=new int[ports.size()];for(int i=0;i<numbers.length;i++)numbers[i]=ports.get(i);
    Future<int[]> call=ipc.submit(()->engine.measureBatch(config,numbers));long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(16);
    try{while(true){if(aborted.getAsBoolean()||Thread.currentThread().isInterrupted())throw new InterruptedIOException();try{return call.get(100,TimeUnit.MILLISECONDS);}catch(TimeoutException pending){if(System.nanoTime()>deadline)throw new IOException("PROBE_TIMEOUT");}}}
    catch(Exception failure){try{engine.cancel();}catch(RemoteException ignored){}call.cancel(true);throw failure;}
  }
  public void close(){ipc.shutdownNow();if(bound){app.unbindService(connection);bound=false;}remote=null;}
}
