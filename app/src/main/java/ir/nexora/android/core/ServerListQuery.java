package ir.nexora.android.core;
import java.util.*;

/** No view creation, disk I/O or network operations: safe to run off the UI thread. */
public final class ServerListQuery {
  public static List<Profile> select(List<Profile> snapshot,String group,boolean favorites,String query,boolean translate,boolean english) {
    String search=query.trim().toLowerCase(Locale.ROOT);List<Profile> result=new ArrayList<>();
    for(Profile p:snapshot) {
      if(!group.equals("all")&&!group.equals(p.group)||favorites&&!p.favorite)continue;
      if(!search.isEmpty()&&!(p.name+" "+p.protocol+" "+CountryNames.label(p.name,translate,english)).toLowerCase(Locale.ROOT).contains(search))continue;
      result.add(p);
    }
    result.sort(Comparator.comparingInt((Profile p)->p.pingStatus>0?p.pingStatus:Integer.MAX_VALUE).thenComparing(p->p.name));
    return result;
  }
}
