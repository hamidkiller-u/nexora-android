package ir.nexora.android.core;

import java.util.*;

public final class Quality {
  public int latency = -1, jitter = 0, loss = 0;
  public double mbps = 0;
  public long measuredAt = 0;
  public String error = "";

  public boolean valid() {
    return latency > 0
        && measuredAt > 0
        && System.currentTimeMillis() - measuredAt < 10 * 60 * 1000;
  }

  public static Quality samples(List<Integer> responses, int attempts) {
    Quality q = new Quality();
    q.measuredAt = System.currentTimeMillis();
    q.loss = attempts == 0 ? 100 : Math.round(100f * (attempts - responses.size()) / attempts);
    if (responses.isEmpty()) return q;
    List<Integer> sorted = new ArrayList<>(responses);
    Collections.sort(sorted);
    q.latency = sorted.get(sorted.size() / 2);
    q.jitter = sorted.get(sorted.size() - 1) - sorted.get(0);
    return q;
  }

  public double score(boolean speedFirst) {
    return !valid()
        ? Double.MAX_VALUE
        : (speedFirst ? (mbps > 0 ? 10000 / (mbps + 0.1) : 10000000) : latency)
            + jitter * .5
            + loss * 50;
  }
}
