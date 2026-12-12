package ir.nexora.android.core;

import android.app.job.*;
import android.content.*;
import ir.nexora.android.vpn.NexoraVpnService;
import java.util.*;
import java.util.concurrent.*;
import org.json.JSONObject;

/** Android schedules this while the app is closed, when network and battery policy allow it. */
public final class SubscriptionRefreshJob extends JobService {
  private static final int ID = 2046;
  private ExecutorService worker;
  private volatile boolean stopped;
  public static void schedule(Context context) {
    try {
      Store store=Store.get(context);JobScheduler scheduler=context.getSystemService(JobScheduler.class);
      if(!store.prefs.getBoolean("autoSubscriptions",true)){scheduler.cancel(ID);return;}
      long period=store.prefs.getInt("subscriptionHours",6)*3600000L;
      JobInfo existing=scheduler.getPendingJob(ID);
      if(existing!=null && existing.getIntervalMillis()==period)return;
      scheduler.schedule(new JobInfo.Builder(ID,new ComponentName(context,SubscriptionRefreshJob.class))
          .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(period).setPersisted(true).build());
    }catch(Exception ignored){}
  }
  @Override public boolean onStartJob(JobParameters params) {
    stopped=false;worker=Executors.newSingleThreadExecutor();worker.execute(()->{
      boolean retry=false;
      try {
        Store store=Store.get(this);
        if(store.prefs.getBoolean("autoSubscriptions",true)){
          List<JSONObject> groups; synchronized(store){groups=new ArrayList<>(store.groups);}
          long age=store.prefs.getInt("subscriptionHours",6)*3600000L;
          for(JSONObject group:groups){
            if(stopped)break;
            String url=group.optString("url");
            if(!url.isEmpty() && System.currentTimeMillis()-group.optLong("updated")>=age){
              try{
                SubscriptionClient.Result result=SubscriptionClient.fetch(url,SubscriptionMetadata.alias(group),group.optString("id"));
                if(!stopped)store.finishRefresh(result.group,result.profiles,group.optString("id"),url);
              }catch(Exception failure){retry=true;}
            }
          }
          if(!stopped)sendBroadcast(new Intent(NexoraVpnService.CHANGED).setPackage(getPackageName()).putExtra("subscriptionsUpdated",true));
        }
      }catch(Exception failure){retry=true;}
      finally{if(!stopped)jobFinished(params,retry);worker.shutdown();}
    });return true;
  }
  @Override public boolean onStopJob(JobParameters params){stopped=true;if(worker!=null)worker.shutdownNow();return true;}
}
