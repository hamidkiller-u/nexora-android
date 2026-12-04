package tunnel;

import go.Seq;

/* JADX INFO: loaded from: classes2.dex */
public abstract class Tunnel {
  private static native void _init();

  public static native boolean isRunning();

  public static native boolean isTunnelRunning();

  public static native long measureDelay(String str, long j);

  public static native void setAssetPath(String str);

  public static native void start(String str) throws Exception;

  public static native void startTunnel(long j, String str, long j2, long j3) throws Exception;

  public static native void stop();

  public static native void stopTunnel();

  public static void touch() {}

  public static native String traffic();

  public static native String version();

  static {
    Seq.touch();
    _init();
  }

  private Tunnel() {}
}
