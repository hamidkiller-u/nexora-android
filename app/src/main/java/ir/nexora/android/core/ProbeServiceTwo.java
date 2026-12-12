package ir.nexora.android.core;
/** Dedicated native engine and ports for one parallel measurement worker. */
public final class ProbeServiceTwo extends ProbeService {
  public void onCreate() { super.onCreate(); NativeEnvironment.probeSlot=1; }
}
