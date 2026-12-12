package ir.nexora.android.core;

import android.content.Context;
import ir.nexora.android.BuildConfig;
import io.nekohasekai.libbox.CommandServer;
import io.nekohasekai.libbox.CommandServerHandler;
import io.nekohasekai.libbox.Libbox;
import io.nekohasekai.libbox.OverrideOptions;
import io.nekohasekai.libbox.PlatformInterface;
import io.nekohasekai.libbox.SetupOptions;
import io.nekohasekai.libbox.SystemProxyStatus;
import java.io.File;
import java.lang.reflect.Proxy;

/** Runs the bundled proxy engine and, when supplied, the Android VPN tunnel. */
public final class SingBoxEngine {
  private static CommandServer server;
  private static boolean initialized;
  private static volatile boolean active;
  private static android.os.ParcelFileDescriptor tunDescriptor;
  private static io.nekohasekai.libbox.CommandClient statsClient;
  private static volatile long uploaded,downloaded;
  private static SingBoxNetworkMonitor networkMonitor;

  private SingBoxEngine() {}

  public static synchronized void start(Context context, String config) throws Exception {
    start(context,config,null);
  }

  public static synchronized void start(Context context,String config,android.os.ParcelFileDescriptor tun) throws Exception {
    if (active) stop();
    tunDescriptor=tun;uploaded=0;downloaded=0;
    if (!initialized) {
      File base = context.getFilesDir();
      if(NativeEnvironment.probe)base=new File(base,"ping-engine-"+NativeEnvironment.probeSlot);
      if(!base.isDirectory()&&!base.mkdirs()&&!base.isDirectory())throw new IllegalStateException("SINGBOX_STORAGE");
      // Cache databases and native reports must be private to each measurement engine too.
      File working = new File(base, "core");
      if (!working.isDirectory() && !working.mkdirs() && !working.isDirectory()) throw new IllegalStateException("SINGBOX_STORAGE");
      SetupOptions setup = new SetupOptions();
      setup.setBasePath(base.getAbsolutePath());
      setup.setWorkingPath(working.getAbsolutePath());
      setup.setTempPath(context.getCacheDir().getAbsolutePath());
      setup.setFixAndroidStack(true);
      setup.setAppVersion(String.valueOf(BuildConfig.VERSION_CODE));
      setup.setAppMarketingVersion(BuildConfig.VERSION_NAME);
      Libbox.setup(setup);
      initialized = true;
    }
    org.json.JSONObject content=new org.json.JSONObject(config);
    org.json.JSONObject route=content.optJSONObject("route");
    org.json.JSONArray rules=route==null?null:route.optJSONArray("rule_set");
    if(rules!=null)for(int i=0;i<rules.length();i++){
      org.json.JSONObject rule=rules.getJSONObject(i);String path=rule.optString("path");
      if(java.util.Arrays.asList("ir.srs","ads.srs","adult.srs").contains(path))
        rule.put("path",new File(context.getFilesDir(),"core/"+path).getAbsolutePath());
    }
    config=content.toString();
    networkMonitor=new SingBoxNetworkMonitor(context);
    PlatformInterface platform =
        (PlatformInterface)
            Proxy.newProxyInstance(
                PlatformInterface.class.getClassLoader(),
                new Class<?>[] {PlatformInterface.class},
                (proxy, method, args) -> {
                  if(method.getName().equals("startDefaultInterfaceMonitor")){networkMonitor.start((io.nekohasekai.libbox.InterfaceUpdateListener)args[0]);return null;}
                  if(method.getName().equals("closeDefaultInterfaceMonitor")){networkMonitor.close();return null;}
                  if(method.getName().equals("getInterfaces"))return networkMonitor.interfaces();
                  if (method.getName().equals("openTun")){
                    if(tunDescriptor==null)throw new java.io.IOException("Android VPN permission is required");
                    return tunDescriptor.getFd();
                  }
                  // libbox dereferences a successful result. A missing owner must be an error,
                  // because proxy sockets do not identify the original app behind our TUN bridge.
                  if (method.getName().equals("findConnectionOwner"))
                    throw new java.io.IOException("Connection owner unavailable for the local proxy bridge");
                  if (method.getReturnType() == boolean.class) return false;
                  if (method.getReturnType() == int.class) return 0;
                  return null;
                });
    CommandServerHandler handler =
        (CommandServerHandler)
            Proxy.newProxyInstance(
                CommandServerHandler.class.getClassLoader(),
                new Class<?>[] {CommandServerHandler.class},
                (proxy, method, args) -> {
                  if (method.getName().equals("getSystemProxyStatus"))
                    return new SystemProxyStatus();
                  if (method.getReturnType() == int.class) return -1;
                  return null;
                });
    server = Libbox.newCommandServer(handler, platform);
    try {
      server.start();
      server.startOrReloadService(config, new OverrideOptions());
      active = true;
      try{
        io.nekohasekai.libbox.CommandClientOptions options=new io.nekohasekai.libbox.CommandClientOptions();
        options.addCommand(1);if(BuildConfig.DEBUG)options.addCommand(0);options.setStatusInterval(1_000_000_000L);
        io.nekohasekai.libbox.CommandClientHandler statsHandler=(io.nekohasekai.libbox.CommandClientHandler)Proxy.newProxyInstance(
            io.nekohasekai.libbox.CommandClientHandler.class.getClassLoader(),new Class<?>[]{io.nekohasekai.libbox.CommandClientHandler.class},(proxy,method,args)->{
              if(method.getName().equals("writeStatus")&&args!=null){io.nekohasekai.libbox.StatusMessage status=(io.nekohasekai.libbox.StatusMessage)args[0];uploaded=Math.max(0,status.getUplinkTotal());downloaded=Math.max(0,status.getDownlinkTotal());}
              if(BuildConfig.DEBUG&&method.getName().equals("writeLogs")&&args!=null){io.nekohasekai.libbox.LogIterator logs=(io.nekohasekai.libbox.LogIterator)args[0];while(logs.hasNext())android.util.Log.d("NexoraEngine",logs.next().getMessage());}return null;
            });
        statsClient=Libbox.newCommandClient(statsHandler,options);statsClient.connect();
      }catch(Exception unavailableStats){statsClient=null;}
    } catch (Exception error) {
      stop();
      throw error;
    }
  }

  public static synchronized void stop() {
    active = false;
    if(statsClient!=null){try{statsClient.disconnect();}catch(Exception ignored){}statsClient=null;}
    if(tunDescriptor!=null){try{tunDescriptor.close();}catch(java.io.IOException ignored){}tunDescriptor=null;}
    if (server == null) {if(networkMonitor!=null){networkMonitor.close();networkMonitor=null;}return;}
    try {
      server.closeService();
    } catch (Exception ignored) {
    }
    try {
      server.close();
    } catch (Exception ignored) {
    }
    server = null;
    if(networkMonitor!=null){networkMonitor.close();networkMonitor=null;}
  }

  public static boolean isActive() {
    return active;
  }
  public static long[] traffic(){return new long[]{uploaded,downloaded};}
}
