package ir.nexora.android.core;
import android.os.ParcelFileDescriptor;
interface ISingBoxEngine {
  String startEngine(String config);
  String startEngineWithTun(String config,in ParcelFileDescriptor tun);
  void stopEngine();
  boolean isActive();
  long[] traffic();
}
