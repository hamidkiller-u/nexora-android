package ir.nexora.android.core;

import android.content.Context;
import android.os.Build;
import go.Seq;
import java.io.*;
import java.util.concurrent.Semaphore;
import tunnel.Tunnel;

/** A single native core is shared by the VPN and isolated proxy quality tests. */
public final class CoreRuntime {
  public static final Semaphore LEASE = new Semaphore(1);
  private static boolean initialized;

  public static synchronized void initialize(Context c) throws IOException {
    // Go's ARM CPU feature instructions cannot run under Android's x86 ARM translator.
    if (Build.SUPPORTED_ABIS.length == 0 || !Build.SUPPORTED_ABIS[0].startsWith("arm"))
      throw new IOException("ARM_REQUIRED");
    if (initialized) return;
    Seq.setContext(c.getApplicationContext());
    File dir = prepareAssets(c);
    Tunnel.setAssetPath(dir.getAbsolutePath());
    initialized = true;
  }

  public static synchronized File prepareAssets(Context c)throws IOException{
    File dir = new File(c.getFilesDir(), "core");
    if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) throw new IOException("STORAGE");
    for (String name : new String[] {"geoip.dat", "geosite.dat", "ir.srs", "ads.srs", "adult.srs"}) {
      File target = new File(dir, name);
      if (target.exists()) continue;
      File temp = new File(dir, name + "." + android.os.Process.myPid() + ".tmp");
      try (InputStream in = c.getAssets().open(name);
          OutputStream out = new FileOutputStream(temp)) {
        byte[] buffer = new byte[16384];
        int n;
        while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
      }
      if (!temp.renameTo(target)) {
        if (target.exists()) temp.delete(); else throw new IOException("STORAGE");
      }
    }
    return dir;
  }
}
