package ir.nexora.android.core;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.AtomicFile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

/** One process-wide owner prevents stale screens overwriting subscription updates. */
public final class Store {
  private static Store instance;

  public static synchronized Store get(Context c) throws Exception {
    if (instance == null) instance = new Store(c.getApplicationContext());
    return instance;
  }

  public final List<Profile> profiles = new ArrayList<>();
  public final List<JSONObject> groups = new ArrayList<>();
  public final SharedPreferences prefs;
  private final AtomicFile file;
  private JSONObject pendingFeatures = new JSONObject();
  private String transferRevision = "";

  private Store(Context c) throws Exception {
    prefs = c.getSharedPreferences("settings", Context.MODE_PRIVATE);
    file = new AtomicFile(new File(c.getFilesDir(), "profiles.json"));
    if (file.getBaseFile().exists()) {
      JSONObject root = new JSONObject(new String(file.readFully(), StandardCharsets.UTF_8));
      JSONArray ps = root.optJSONArray("profiles"), gs = root.optJSONArray("groups");
      if (ps != null)
        for (int i = 0; i < ps.length(); i++) profiles.add(Profile.fromJson(ps.getJSONObject(i)));
      if (gs != null) for (int i = 0; i < gs.length(); i++) groups.add(gs.getJSONObject(i));
      pendingFeatures = root.optJSONObject("transferFeatures");
      if (pendingFeatures == null) pendingFeatures = new JSONObject();
      transferRevision = root.optString("transferRevision");
      repairManualGroups();
      applyTransferredFeatures();
      String selected = prefs.getString("selected", "");
      for (Profile p : profiles)
        if (Profile.hash(p.raw).equals(selected)) {
          select(p);
          break;
        }
    }
    prefs.edit().putString("connectionMode","tun").putBoolean("connectOnOpen",false)
        .putBoolean("lan",false).putInt("socksPort",10808).putInt("httpPort",10809)
        .putString("serverLayout","detail").putString("appearanceMode","theme")
        .remove("accent").remove("buttonShape").remove("buttonSize").remove("spacing")
        .remove("roundness").remove("density").remove("borders").remove("animations")
        .remove("preset").remove("presetName").remove("myPreset").apply();
  }

  private void repairManualGroups() throws Exception {
    List<Profile> orphan=new ArrayList<>(), fragments=new ArrayList<>();
    Set<String> singletons=new HashSet<>();
    Map<String,Integer> sizes=new HashMap<>();
    for(Profile p:profiles)sizes.put(p.group,sizes.getOrDefault(p.group,0)+1);
    for(JSONObject group:groups)
      if(group.optString("id").startsWith("import-") && group.optString("url").isEmpty()
          && sizes.getOrDefault(group.optString("id"),0)==1)singletons.add(group.optString("id"));
    for(Profile p:profiles) {
      if(p.group.equals("manual"))orphan.add(p);
      if(singletons.contains(p.group))fragments.add(p);
    }
    if(orphan.size()<2 && fragments.size()<2)return;
    String selected=prefs.getString("selected","");Profile active=null;
    for(Profile p:profiles)if(p.id.equals(selected)||Profile.hash(p.raw).equals(selected))active=p;
    if(orphan.size()>1) {
      String id=ImportBatch.id(orphan);
      if(groups.stream().noneMatch(g->id.equals(g.optString("id"))))
        groups.add(new JSONObject().put("id",id).put("kind","configs").put("name","کانفیگ‌های ذخیره‌شده"));
      for(Profile p:orphan)p.assignGroup(id);
    }
    if(fragments.size()>1) {
      String id=ImportBatch.id(fragments);
      groups.removeIf(g->singletons.contains(g.optString("id")));
      if(groups.stream().noneMatch(g->id.equals(g.optString("id"))))
        groups.add(new JSONObject().put("id",id).put("kind","configs").put("name","کانفیگ‌های واردشده"));
      for(Profile p:fragments)p.assignGroup(id);
    }
    Map<String,Profile> unique=new LinkedHashMap<>();
    for(Profile p:profiles) {
      Profile duplicate=unique.get(p.id);
      if(duplicate==null)unique.put(p.id,p);
      else {duplicate.favorite|=p.favorite;if(p.pingAt>duplicate.pingAt){duplicate.latency=p.latency;duplicate.pingAt=p.pingAt;duplicate.pingStatus=p.pingStatus;}}
    }
    profiles.clear();profiles.addAll(unique.values());
    // Persist before selecting the new identity, so a failed write keeps the old selection valid.
    save(); if(active!=null)select(active);
  }

  public synchronized List<Profile> snapshot() {
    return new ArrayList<>(profiles);
  }

  public synchronized Profile selected() {
    String id = prefs.getString("selected", "");
    for (Profile p : profiles) if (p.id.equals(id)) return p;
    return profiles.isEmpty() ? null : profiles.get(0);
  }

  public synchronized void select(Profile p) {
    prefs.edit().putString("selected", p.id).apply();
  }

  public synchronized void add(List<Profile> added) throws Exception {
    if (added.size() > 1) { addBatch(added, ""); return; }
    Set<String> ids = new HashSet<>();
    for (Profile p : profiles) ids.add(p.id);
    for (Profile p : added) if (ids.add(p.id)) profiles.add(p);
    save();
  }

  public synchronized int addBatch(List<Profile> added, String name) throws Exception {
    if (added.isEmpty()) throw new IllegalArgumentException("EMPTY_CONFIGS");
    String id = ImportBatch.id(added);
    List<Profile> previous = new ArrayList<>(profiles);
    List<JSONObject> previousGroups = new ArrayList<>(groups);
    int count = 0;
    try {
      if (groups.stream().noneMatch(g -> id.equals(g.optString("id"))))
        groups.add(new JSONObject().put("id", id).put("kind", "configs")
            .put("name", name.trim().isEmpty() ? "کانفیگ‌های واردشده" : name.trim()));
      Set<String> seen = new HashSet<>();
      for (Profile p : profiles) seen.add(p.id);
      for (Profile p : added) {
        p.assignGroup(id);
        if (seen.add(p.id)) { profiles.add(p); count++; }
      }
      save();
      return count;
    } catch (Exception e) {
      profiles.clear(); profiles.addAll(previous);
      groups.clear(); groups.addAll(previousGroups);
      throw e;
    }
  }

  public synchronized void replaceGroup(JSONObject group, List<Profile> incoming) throws Exception {
    if(incoming.isEmpty())throw new IllegalArgumentException("EMPTY_SUBSCRIPTION");
    List<Profile> previousProfiles=new ArrayList<>(profiles);List<JSONObject> previousGroups=new ArrayList<>(groups);
    String existingGroup=group.optString("url").isEmpty()?null:groupIdForUrl(group.optString("url"));
    if(existingGroup!=null)group.put("id",existingGroup);
    String id = group.getString("id");
    Profile previous = selected();
    Map<String, Profile> old = new HashMap<>();
    for (Profile p : profiles) old.put(p.id,p);
    Set<String> favorites = new HashSet<>();
    for (Profile p : profiles) if (p.favorite) favorites.add(p.id);
    profiles.removeIf(p -> p.group.equals(id));
    groups.removeIf(g -> g.optString("id").equals(id));
    groups.add(group);
    for (Profile p : incoming) {
      p.assignGroup(id);
      p.favorite = favorites.contains(p.id);
      Profile cached=old.get(p.id);
      if(cached!=null){p.latency=cached.latency;p.pingAt=cached.pingAt;p.pingStatus=cached.pingStatus;p.pingVerified=cached.pingVerified;}
    }
    Set<String> existing = new HashSet<>();
    for (Profile p : profiles) existing.add(p.id);
    for (Profile p : incoming) if (existing.add(p.id)) profiles.add(p);
    try{save();}catch(Exception failure){profiles.clear();profiles.addAll(previousProfiles);groups.clear();groups.addAll(previousGroups);throw failure;}
    if (previous != null
        && profiles.stream().noneMatch(p -> p.id.equals(previous.id))
        && !incoming.isEmpty()) select(incoming.get(0));
  }

  /** A late refresh cannot restore a deleted subscription or overwrite an edited URL/name. */
  public synchronized boolean finishRefresh(JSONObject group,List<Profile> incoming,String id,String expectedUrl) throws Exception {
    JSONObject current=null;
    for(JSONObject value:groups)if(id.equals(value.optString("id")))current=value;
    if(current==null||!expectedUrl.equals(current.optString("url")))return false;
    group.put("name",current.optString("name"));
    replaceGroup(group,incoming);return true;
  }

  public synchronized JSONObject editGroup(String id,String name,String url) throws Exception {
    String label=name.trim(),address=url.trim();
    if(label.isEmpty())throw new IllegalArgumentException("EMPTY_NAME");
    int index=-1;for(int i=0;i<groups.size();i++)if(id.equals(groups.get(i).optString("id")))index=i;
    if(index<0)throw new IllegalStateException("GROUP_REMOVED");
    JSONObject original=groups.get(index);
    if(!original.optString("url").isEmpty()) {
      TransferCodec.subscription(address);
      for(JSONObject other:groups)if(!id.equals(other.optString("id"))&&address.equals(other.optString("url")))throw new IllegalArgumentException("DUPLICATE_URL");
    }else if(!address.isEmpty())throw new IllegalArgumentException("MANUAL_GROUP");
    JSONObject edited=new JSONObject(original.toString()).put("name",label).put("url",address);
    if(!address.equals(original.optString("url"))) {
      for(String key:new String[]{"updated","used","total","expire","upload","download","subscription-userinfo"})edited.remove(key);
      edited.put("updated",0);
    }
    groups.set(index,edited);
    try{save();}catch(Exception failure){groups.set(index,original);throw failure;}
    return edited;
  }

  public synchronized void replaceProfile(Profile original,Profile next) throws Exception {
    int index=-1;for(int i=0;i<profiles.size();i++)if(profiles.get(i).id.equals(original.id)){index=i;break;}
    if(index<0)throw new IllegalStateException("PROFILE_CHANGED");
    Profile existing=profiles.get(index);Profile selected=selected();boolean wasSelected=selected!=null&&selected.id.equals(existing.id);
    next.assignGroup(existing.group);next.favorite=existing.favorite;
    for(int i=0;i<profiles.size();i++)if(i!=index&&profiles.get(i).id.equals(next.id))throw new IllegalArgumentException("DUPLICATE_PROFILE");
    if(next.raw.equals(existing.raw)){next.latency=existing.latency;next.pingStatus=existing.pingStatus;next.pingAt=existing.pingAt;next.pingVerified=existing.pingVerified;}
    profiles.set(index,next);
    try{save();}catch(Exception error){profiles.set(index,existing);throw error;}
    if(wasSelected)select(next);
  }

  public synchronized void remove(Profile p) throws Exception {
    profiles.remove(p);
    save();
  }

  public synchronized void removeGroup(String id) throws Exception {
    List<Profile> oldProfiles=new ArrayList<>(profiles);
    List<JSONObject> oldGroups=new ArrayList<>(groups);
    profiles.removeIf(p -> p.group.equals(id));
    groups.removeIf(g -> g.optString("id").equals(id));
    try{save();}catch(Exception failure){profiles.clear();profiles.addAll(oldProfiles);groups.clear();groups.addAll(oldGroups);throw failure;}
  }

  public synchronized String groupIdForUrl(String url) {
    for (JSONObject group : groups) if (url.equals(group.optString("url"))) return group.optString("id");
    return null;
  }

  public synchronized JSONObject activeGroup() {
    Profile p = selected();
    if (p != null) for (JSONObject g : groups) if (g.optString("id").equals(p.group)) return g;
    return null;
  }

  private void applyTransferredFeatures() {
    if (transferRevision.isEmpty()
        || transferRevision.equals(prefs.getString("transferRevision", ""))) return;
    SharedPreferences.Editor e = prefs.edit();
    String[]
        names = {"blockAds", "blockMalware", "blockAdultContent", "fragmentTls", "routeIranDirect"},
        keys = {"ads", "malware", "adult", "fragment", "iran"};
    for (int i = 0; i < names.length; i++)
      if (i != 1 && i != 3 && pendingFeatures.has(names[i]) && !pendingFeatures.isNull(names[i]))
        e.putBoolean(keys[i], pendingFeatures.optBoolean(names[i]));
    e.putString("transferRevision", transferRevision).commit();
  }

  public synchronized int importTransfer(TransferCodec.Envelope envelope, boolean includeSettings)
      throws Exception {
    // Serialize before mutating and validate every source, so a bad tail cannot cause partial
    // import.
    TransferCodec.Envelope validated = TransferCodec.decode(TransferCodec.file(envelope));
    List<Profile> oldProfiles = new ArrayList<>(profiles);
    List<JSONObject> oldGroups = new ArrayList<>(groups);
    JSONObject oldFeatures = pendingFeatures;
    String oldRevision = transferRevision;
    int added = 0;
    try {
      Set<String> seen = new HashSet<>();
      for (Profile p : profiles) seen.add(p.id);
      for (TransferCodec.Source source : validated.sources) {
        if (source.kind.equals("subscription")) {
          boolean exists = groups.stream().anyMatch(g -> source.value.equals(g.optString("url")));
          if (!exists) {
            groups.add(
                new JSONObject()
                    .put("id", UUID.randomUUID().toString())
                    .put("kind", "subscription")
                    .put("url", source.value)
                    .put("name", source.name.isEmpty() ? "Subscription" : source.name)
                    .put("updated", 0));
            added++;
          }
        } else {
            String name = source.name.isEmpty() ? "کانفیگ‌های واردشده" : source.name;
            String id = TransferCodec.groupId(source);
          if (groups.stream().noneMatch(g -> id.equals(g.optString("id"))))
            groups.add(new JSONObject().put("id", id).put("kind", "configs").put("name", name));
          for (Profile p : source.profiles) {
            p.assignGroup(id);
            if (seen.add(p.id)) {
              profiles.add(p);
              added++;
            }
          }
        }
      }
      if (includeSettings) {
        pendingFeatures = validated.features;
        transferRevision = UUID.randomUUID().toString();
      }
      save();
      if (includeSettings) applyTransferredFeatures();
      return added;
    } catch (Exception error) {
      profiles.clear();
      profiles.addAll(oldProfiles);
      groups.clear();
      groups.addAll(oldGroups);
      pendingFeatures = oldFeatures;
      transferRevision = oldRevision;
      throw error;
    }
  }

  public synchronized void save() throws Exception {
    JSONArray ps = new JSONArray(), gs = new JSONArray();
    for (Profile p : profiles) ps.put(p.json());
    for (JSONObject g : groups) gs.put(g);
    byte[] data =
        new JSONObject()
            .put("transferFeatures", pendingFeatures)
            .put("transferRevision", transferRevision)
            .put("profiles", ps)
            .put("groups", gs)
            .toString()
            .getBytes(StandardCharsets.UTF_8);
    FileOutputStream stream = null;
    try {
      stream = file.startWrite();
      stream.write(data);
      file.finishWrite(stream);
    } catch (Exception e) {
      if (stream != null) file.failWrite(stream);
      throw e;
    }
  }
}
