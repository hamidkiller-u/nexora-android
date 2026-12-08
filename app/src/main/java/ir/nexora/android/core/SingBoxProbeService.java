package ir.nexora.android.core;
/** TUIC probe owns a different native process from the active TUIC connection. */
public final class SingBoxProbeService extends SingBoxService {
  public void onCreate(){super.onCreate();NativeEnvironment.probe=true;}
}
