package ir.nexora.android.core;
interface IProfileProbe {
  int measure(String profile, String config, int httpPort);
  oneway void cancel();
}
