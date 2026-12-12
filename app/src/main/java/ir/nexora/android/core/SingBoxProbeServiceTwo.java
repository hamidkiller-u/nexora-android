package ir.nexora.android.core;
/** Keeps parallel sing-box measurements separate from each other and the active VPN. */
public final class SingBoxProbeServiceTwo extends SingBoxService {
  public void onCreate() { super.onCreate(); NativeEnvironment.probe=true; NativeEnvironment.probeSlot=1; }
}
