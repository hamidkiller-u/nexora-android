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

  private Store(Context c) throws Exception {
    prefs = c.getSharedPreferences("settings", Context.MODE_PRIVATE);
    file = new AtomicFile(new File(c.getFilesDir(), "profiles.json"));
    if (file.getBaseFile().exists()) {
      JSONObject root = new JSONObject(new String(file.readFully(), StandardCharsets.UTF_8));
      JSONArray ps = root.optJSONArray("profiles"), gs = root.optJSONArray("groups");
      if (ps != null)
        for (int i = 0; i < ps.length(); i++) profiles.add(Profile.fromJson(ps.getJSONObject(i)));
      if (gs != null) for (int i = 0; i < gs.length(); i++) groups.add(gs.getJSONObject(i));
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
    Set<String> favorites = new HashSet<>();
    for (Profile p : profiles) if (p.favorite) favorites.add(p.id);
    profiles.removeIf(p -> p.group.equals(id));
    groups.removeIf(g -> g.optString("id").equals(id));
    groups.add(group);
    for (Profile p : incoming) {
      p.group = id;
      p.favorite = favorites.contains(p.id);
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

  public synchronized void save() throws Exception {
    JSONArray ps = new JSONArray(), gs = new JSONArray();
    for (Profile p : profiles) ps.put(p.json());
    for (JSONObject g : groups) gs.put(g);
    byte[] data =
        new JSONObject()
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
