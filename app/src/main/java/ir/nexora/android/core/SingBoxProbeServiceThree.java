package ir.nexora.android.core;
/** Keeps parallel sing-box measurements separate from each other and the active VPN. */
public final class SingBoxProbeServiceThree extends SingBoxService {
  public void onCreate() { super.onCreate(); NativeEnvironment.probe=true; NativeEnvironment.probeSlot=2; }
}
