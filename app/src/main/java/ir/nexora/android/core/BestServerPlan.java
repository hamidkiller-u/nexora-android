package ir.nexora.android.core;

import java.util.*;

/** Only verified configuration measurements count as successful pings. */
public final class BestServerPlan {
  private BestServerPlan() {}
  public static List<Profile> rank(List<Profile> profiles, Map<String,Integer> results) {
    List<Profile> candidates = new ArrayList<>();
    for (Profile p : profiles) {
      Integer ping = results.get(p.id);
      if (p.nativeExecutable() && ping != null && ping > 0) candidates.add(p);
    }
    candidates.sort(Comparator.comparingInt(p -> results.get(p.id) > 0 ? results.get(p.id) : Integer.MAX_VALUE));
    return candidates;
  }
  public static List<Profile> withFallback(List<Profile> profiles, Map<String,Integer> results) {
    List<Profile> candidates=rank(profiles,results);
    for(Profile p:profiles)if(p.nativeExecutable()&&!candidates.contains(p))candidates.add(p);
    return candidates;
  }
}
