package ir.nexora.android.core;
interface IProfileProbe {
  int measure(String profile, String config, int httpPort);
  int[] measureBatch(String config, in int[] httpPorts);
  oneway void cancel();
}
