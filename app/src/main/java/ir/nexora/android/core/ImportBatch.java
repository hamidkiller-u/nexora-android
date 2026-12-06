package ir.nexora.android.core;

import java.util.*;

/** One stable manual group per pasted batch, independent of individual link labels. */
public final class ImportBatch {
  private ImportBatch() {}
  public static String id(List<Profile> profiles) {
    SortedSet<String> raw = new TreeSet<>();
    for (Profile p : profiles) raw.add(p.raw);
    return "batch-" + Profile.hash(String.join("\n", raw));
  }
}
