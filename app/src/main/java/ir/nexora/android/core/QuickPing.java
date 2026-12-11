package ir.nexora.android.core;

import android.content.Context;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

/** Configuration HTTPS latency, published in visible order; no TCP-only success. */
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
    final ProfileProbe[] probe={null};
    try {
      test(profiles,progress,abort,p->{
        if(!p.nativeExecutable())return -2;
        try {
          if(probe[0]==null)probe[0]=new ProfileProbe(context,()->cancelled||abort.getAsBoolean());
          return probe[0].measure(p);
        }catch(Exception failure){if(probe[0]!=null){probe[0].close();probe[0]=null;}throw failure;}
      });
    }finally{if(probe[0]!=null)probe[0].close();}
  }
  public static void test(List<Profile> profiles,Progress progress,BooleanSupplier abort,Measurement measurement) throws Exception {
    if(!ACTIVE.compareAndSet(false,true))throw new IllegalStateException("PING_BUSY");
    cancelled=false;completed=0;total=profiles.size();
    try {
      RESULTS.clear();
      for(Profile p:profiles){p.pingStatus=0;p.pingVerified=false;RUNNING.add(p.id);}
      progress.changed(0,total,null);
      for(Profile p:profiles){
        if(cancelled||abort.getAsBoolean()||Thread.currentThread().isInterrupted())break;
        currentId=p.id;
        int value;
        try{value=measurement.measure(p);}catch(Exception failure){value=-1;}
        if(cancelled||abort.getAsBoolean()||Thread.currentThread().isInterrupted())break;
        RESULTS.put(p.id,value);p.pingStatus=value;p.pingAt=System.currentTimeMillis();
        p.pingVerified=value>0;
        if(value>0)p.latency=value;
        RUNNING.remove(p.id);progress.changed(++completed,total,p);
      }
    }finally{currentId="";RUNNING.clear();ACTIVE.set(false);}
  }
}
