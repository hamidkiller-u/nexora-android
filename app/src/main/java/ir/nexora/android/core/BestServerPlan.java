package ir.nexora.android.core;

import java.util.*;

/** Rank this batch's successful pings. UDP requires a real connection attempt. */
public final class BestServerPlan {
  private BestServerPlan() {}
  public static List<Profile> rank(List<Profile> profiles, Map<String,Integer> results) {
    List<Profile> candidates = new ArrayList<>();
    for (Profile p : profiles) {
      Integer ping = results.get(p.id);
      if (!p.external() && ping != null && (ping > 0 || ping == -2)) candidates.add(p);
    }
    candidates.sort(Comparator.comparingInt(p -> results.get(p.id) > 0 ? results.get(p.id) : Integer.MAX_VALUE));
    return candidates;
  }
}
