package ir.nexora.android.core;
import java.util.*;

/** No view creation, disk I/O or network operations: safe to run off the UI thread. */
public final class ServerListQuery {
  public static List<Profile> select(List<Profile> snapshot,String group,boolean favorites,String query,boolean translate,boolean english) {
    String search=DisplayText.clean(query).toLowerCase(Locale.ROOT);List<Profile> result=new ArrayList<>();
    for(Profile p:snapshot) {
      if(!group.equals("all")&&!group.equals(p.group)||favorites&&!p.favorite)continue;
      if(!search.isEmpty()&&!(p.name+" "+p.protocol+" "+CountryNames.profileLabel(p,translate,english)).toLowerCase(Locale.ROOT).contains(search))continue;
      result.add(p);
    }
    sortByPing(result);
    return result;
  }
  public static void sortByPing(List<Profile> profiles) {
    // Stable ties retain subscription order; only verified HTTPS responses rank as successes.
    // Measurements publish concurrently; freeze sort keys so the comparator stays consistent.
    Map<Profile,int[]> scores=new IdentityHashMap<>();
    for(Profile p:profiles){int ping=p.pingStatus;boolean verified=p.pingVerified;scores.put(p,new int[]{ping>0&&verified?0:ping==0?1:2,ping>0&&verified?ping:Integer.MAX_VALUE});}
    profiles.sort(Comparator.comparingInt((Profile p)->scores.get(p)[0]).thenComparingInt(p->scores.get(p)[1]));
  }
}
