package ir.nexora.android.core;
/** Dedicated native engine and ports for one parallel measurement worker. */
public final class ProbeServiceThree extends ProbeService {
  public void onCreate() { super.onCreate(); NativeEnvironment.probeSlot=2; }
}
