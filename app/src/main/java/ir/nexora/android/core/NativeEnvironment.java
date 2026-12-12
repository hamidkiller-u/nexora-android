package ir.nexora.android.core;
/** Set once by the isolated service before any gomobile class is initialized. */
public final class NativeEnvironment {
  public static boolean singBox;
  public static boolean probe;
  public static int probeSlot;
  private NativeEnvironment() {}
}
