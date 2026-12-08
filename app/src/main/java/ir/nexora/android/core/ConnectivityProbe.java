package ir.nexora.android.core;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/** Race independent HTTPS 204 destinations; a blocked host cannot reject a working tunnel. */
public final class ConnectivityProbe {
  private ConnectivityProbe() {}
  private static final String[] ENDPOINTS={"https://cp.cloudflare.com/generate_204","https://www.gstatic.com/generate_204","https://www.google.com/generate_204"};
  public static int verify(Proxy proxy) throws IOException { return verify(proxy,ENDPOINTS); }
  static int verify(Proxy proxy,String[] endpoints) throws IOException {
    if(endpoints.length==0)throw new IOException("No connectivity destinations");
    ExecutorService workers=Executors.newFixedThreadPool(endpoints.length,r->{Thread t=new Thread(r,"nexora-connectivity");t.setDaemon(true);return t;});
    Set<HttpURLConnection> connections=ConcurrentHashMap.newKeySet();
    List<Future<Integer>> calls=new ArrayList<>();
    CompletionService<Integer> results=new ExecutorCompletionService<>(workers);
    try {
      for(String endpoint:endpoints)calls.add(results.submit(()->{
        long start=System.nanoTime();
        HttpURLConnection c=(HttpURLConnection)new URL(endpoint).openConnection(proxy);
        connections.add(c);
        try {
          c.setConnectTimeout(3500);c.setReadTimeout(3500);c.setUseCaches(false);c.setInstanceFollowRedirects(false);
          c.setRequestProperty("Connection","close");c.setRequestProperty("Cache-Control","no-cache");
          return c.getResponseCode()==204?Math.max(1,(int)((System.nanoTime()-start)/1_000_000)):-1;
        }finally{connections.remove(c);c.disconnect();}
      }));
      long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(6);
      for(int left=endpoints.length;left>0;){
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelled");
        if(System.nanoTime()>=deadline)throw new SocketTimeoutException("Connectivity timeout");
        Future<Integer> done=results.poll(100,TimeUnit.MILLISECONDS);
        if(done==null)continue;
        left--;
        try{int latency=done.get();if(latency>0)return latency;}catch(ExecutionException failed){}
      }
      throw new IOException("No verified connectivity response");
    }catch(InterruptedException cancelled){Thread.currentThread().interrupt();throw new InterruptedIOException("Cancelled");}
    finally{for(Future<?> call:calls)call.cancel(true);for(HttpURLConnection c:connections)c.disconnect();workers.shutdownNow();}
  }
}
