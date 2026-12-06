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
      applyTransferredFeatures();
      String selected = prefs.getString("selected", "");
      for (Profile p : profiles)
        if (Profile.hash(p.raw).equals(selected)) {
          select(p);
          break;
        }
    }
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
    Set<String> ids = new HashSet<>();
    for (Profile p : profiles) ids.add(p.id);
    for (Profile p : added) if (ids.add(p.id)) profiles.add(p);
    save();
  }

  public synchronized void replaceGroup(JSONObject group, List<Profile> incoming) throws Exception {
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
      if(cached!=null){p.latency=cached.latency;p.pingAt=cached.pingAt;p.pingStatus=cached.pingStatus;}
    }
    Set<String> existing = new HashSet<>();
    for (Profile p : profiles) existing.add(p.id);
    for (Profile p : incoming) if (existing.add(p.id)) profiles.add(p);
    if (previous != null
        && profiles.stream().noneMatch(p -> p.id.equals(previous.id))
        && !incoming.isEmpty()) select(incoming.get(0));
    save();
  }

  public synchronized void remove(Profile p) throws Exception {
    profiles.remove(p);
    save();
  }

  public synchronized void removeGroup(String id) throws Exception {
    profiles.removeIf(p -> p.group.equals(id));
    groups.removeIf(g -> g.optString("id").equals(id));
    save();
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
          String name = source.name.isEmpty() ? "Imported" : source.name;
          String id = "import-" + Profile.hash(name);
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
