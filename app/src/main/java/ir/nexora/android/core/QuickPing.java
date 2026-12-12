package ir.nexora.android.core;

import android.content.Context;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

/** Bounded parallel HTTPS measurements using independent native engines. */
public final class QuickPing {
  public static final AtomicBoolean ACTIVE=new AtomicBoolean();
  public static final Map<String,Integer> RESULTS=new ConcurrentHashMap<>();
  public static final Set<String> RUNNING=ConcurrentHashMap.newKeySet();
  public static volatile boolean cancelled;
  public static volatile int completed,total;
  public static volatile String currentId="";
  public interface Progress { void changed(int done,int total,Profile p); }
  public interface Measurement { int measure(Profile profile) throws Exception; }
  public static void test(Context context,List<Profile> profiles,Progress progress,BooleanSupplier abort) throws Exception {
    if(!profiles.isEmpty()&&profiles.stream().allMatch(p->p.nativeExecutable()&&!p.usesSingBox()&&!p.protocol.equals("dnstt"))){testNativeBatch(context,profiles,progress,abort);return;}
    AtomicInteger slots=new AtomicInteger();
    Set<ProfileProbe> probes=ConcurrentHashMap.newKeySet();
    ThreadLocal<ProfileProbe> local=new ThreadLocal<>();
    ThreadLocal<Integer> slot=new ThreadLocal<Integer>() { protected Integer initialValue(){return slots.getAndIncrement();} };
    try {
      testParallel(profiles,progress,abort,p->{
        if(!p.nativeExecutable())return -2;
        ProfileProbe probe=local.get();
        try {
          if(probe==null){probe=new ProfileProbe(context,()->cancelled||abort.getAsBoolean(),slot.get());local.set(probe);probes.add(probe);}
          return probe.measure(p);
        }catch(Exception failure){if(probe!=null){probe.close();probes.remove(probe);local.remove();}throw failure;}
      },3);
    }finally{for(ProfileProbe probe:probes)probe.close();}
  }
  private static void testNativeBatch(Context context,List<Profile> profiles,Progress progress,BooleanSupplier abort)throws Exception {
    if(!ACTIVE.compareAndSet(false,true))throw new IllegalStateException("PING_BUSY");
    cancelled=false;completed=0;total=profiles.size();RESULTS.clear();
    Map<Profile,Integer> pending=new LinkedHashMap<>();
    try {
      for(Profile p:profiles)RUNNING.add(p.id);progress.changed(0,total,null);
      // Each profile races three TLS handshakes. Small batches avoid starving the live VPN.
      for(int start=0;start<profiles.size();start+=6){
        if(cancelled||abort.getAsBoolean()||Thread.currentThread().isInterrupted())return;
        List<Profile> batch=profiles.subList(start,Math.min(start+6,profiles.size()));
        try(ProfileProbe probe=new ProfileProbe(context,()->cancelled||abort.getAsBoolean(),0)){
          measureGroup(probe,batch,pending,abort);
        }
      }
      if(cancelled||abort.getAsBoolean()||Thread.currentThread().isInterrupted())return;
      for(Map.Entry<Profile,Integer> entry:pending.entrySet())publish(entry.getKey(),entry.getValue());
      completed=total;RUNNING.clear();progress.changed(total,total,null);
    }finally{currentId="";RUNNING.clear();ACTIVE.set(false);}
  }
  private static void measureGroup(ProfileProbe probe,List<Profile> profiles,Map<Profile,Integer> pending,BooleanSupplier abort)throws Exception{
    if(cancelled||abort.getAsBoolean()||Thread.currentThread().isInterrupted())return;
    int[] values;
    try{values=probe.measureBatch(profiles);}catch(java.io.InterruptedIOException interrupted){throw interrupted;}catch(Exception malformed){values=new int[profiles.size()];Arrays.fill(values,-3);}
    // Isolate a malformed provider entry so it cannot make every neighbor fail to start.
    if(values.length>0&&values[0]==-3&&profiles.size()>1){int middle=profiles.size()/2;measureGroup(probe,profiles.subList(0,middle),pending,abort);measureGroup(probe,profiles.subList(middle,profiles.size()),pending,abort);return;}
    for(int i=0;i<profiles.size();i++)pending.put(profiles.get(i),values[i]==-3?-1:values[i]);
  }
  private static void publish(Profile p,int value){RESULTS.put(p.id,value);p.pingStatus=value;p.pingAt=System.currentTimeMillis();p.pingVerified=value>0;if(value>0)p.latency=value;}
  public static void test(List<Profile> profiles,Progress progress,BooleanSupplier abort,Measurement measurement) throws Exception {
    testParallel(profiles,progress,abort,measurement,1);
  }
  static void testParallel(List<Profile> profiles,Progress progress,BooleanSupplier abort,Measurement measurement,int count) throws Exception {
    if(!ACTIVE.compareAndSet(false,true))throw new IllegalStateException("PING_BUSY");
    cancelled=false;completed=0;total=profiles.size();
    ExecutorService workers=Executors.newFixedThreadPool(Math.max(1,Math.min(count,profiles.size())),r->{Thread t=new Thread(r,"nexora-profile-ping");t.setDaemon(true);return t;});
    CompletionService<Result> results=new ExecutorCompletionService<>(workers);
    List<Future<Result>> calls=new ArrayList<>();
    try {
      RESULTS.clear();
      for(Profile p:profiles)RUNNING.add(p.id);
      progress.changed(0,total,null);
      List<Result> pending=new ArrayList<>();
      for(Profile p:profiles)calls.add(results.submit(()->{
        if(cancelled||abort.getAsBoolean()||Thread.currentThread().isInterrupted())return new Result(p,-1);
        int value;try{value=measurement.measure(p);}catch(Exception failure){value=-1;}
        return new Result(p,value);
      }));
      while(completed<total){
        if(cancelled||abort.getAsBoolean()||Thread.currentThread().isInterrupted())break;
        Future<Result> done=results.poll(100,TimeUnit.MILLISECONDS);if(done==null)continue;
        Result result=done.get();
        if(cancelled||abort.getAsBoolean()||Thread.currentThread().isInterrupted())break;
        pending.add(result);completed++;
      }
      if(completed==total&&!cancelled&&!abort.getAsBoolean()&&!Thread.currentThread().isInterrupted()){
        for(Result result:pending)publish(result.profile,result.value);RUNNING.clear();progress.changed(total,total,null);
      }
    }finally{
      for(Future<?> call:calls)call.cancel(true);workers.shutdownNow();
      try { workers.awaitTermination(2,TimeUnit.SECONDS); }
      catch(InterruptedException interrupted){Thread.currentThread().interrupt();}
      finally {currentId="";RUNNING.clear();ACTIVE.set(false);}
    }
  }
  private static final class Result {final Profile profile;final int value;Result(Profile p,int v){profile=p;value=v;}}
}
