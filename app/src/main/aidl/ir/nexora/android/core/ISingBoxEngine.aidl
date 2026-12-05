package ir.nexora.android.core;
interface ISingBoxEngine {
  String startEngine(String config);
  void stopEngine();
  boolean isActive();
}
