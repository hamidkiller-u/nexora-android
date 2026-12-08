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

/** Runs sing-box in SOCKS mode for TUIC while Nexora's existing bridge owns Android's TUN. */
public final class SingBoxEngine {
  private static CommandServer server;
  private static boolean initialized;
  private static volatile boolean active;

  private SingBoxEngine() {}

  public static synchronized void start(Context context, String config) throws Exception {
    if (active) stop();
    if (!initialized) {
      File base = context.getFilesDir();
      if(NativeEnvironment.probe)base=new File(base,"ping-engine");
      if(!base.isDirectory()&&!base.mkdirs())throw new IllegalStateException("SINGBOX_STORAGE");
      File working = new File(base, "core");
      if (!working.isDirectory() && !working.mkdirs()) throw new IllegalStateException("SINGBOX_STORAGE");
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
    PlatformInterface platform =
        (PlatformInterface)
            Proxy.newProxyInstance(
                PlatformInterface.class.getClassLoader(),
                new Class<?>[] {PlatformInterface.class},
                (proxy, method, args) -> {
                  if (method.getName().equals("openTun"))
                    throw new UnsupportedOperationException("TUIC uses Nexora's Android TUN bridge");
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
    } catch (Exception error) {
      stop();
      throw error;
    }
  }

  public static synchronized void stop() {
    active = false;
    if (server == null) return;
    try {
      server.closeService();
    } catch (Exception ignored) {
    }
    try {
      server.close();
    } catch (Exception ignored) {
    }
    server = null;
  }

  public static boolean isActive() {
    return active;
  }
}
