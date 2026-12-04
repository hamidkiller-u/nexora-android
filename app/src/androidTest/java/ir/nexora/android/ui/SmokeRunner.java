package ir.nexora.android.ui;

import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.os.*;
import ir.nexora.android.core.*;
import ir.nexora.android.vpn.NexoraVpnService;
import java.io.*;
import java.util.*;
import org.json.JSONObject;

/** Isolated emulator only: requires ACTIVATE_VPN appop and the documented local Xray fixture. */
public final class SmokeRunner extends Instrumentation {
  private Bundle args;
  private int checks;

  @Override
  public void onCreate(Bundle args) {
    super.onCreate(args);
    this.args = args;
    start();
  }

  void check(boolean b, String message) throws Exception {
    if (!b) throw new Exception(message + "; diagnostic=" + NexoraVpnService.diagnostic);
    checks++;
    Bundle status = new Bundle();
    status.putString("stream", "PASS " + message + "\n");
    sendStatus(0, status);
  }

  void shot(String name) throws Exception {
    SystemClock.sleep(600);
    waitForIdleSync();
    Bitmap b = getUiAutomation().takeScreenshot();
    try (OutputStream out =
        new FileOutputStream(new File(getTargetContext().getFilesDir(), name + ".png"))) {
      b.compress(Bitmap.CompressFormat.PNG, 100, out);
    }
  }

  @Override
  public void onStart() {
    Bundle result = new Bundle();
    MainActivity activity = null;
    try {
      Intent i =
          new Intent(getTargetContext(), MainActivity.class)
              .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
      activity = (MainActivity) startActivitySync(i);
      final MainActivity a = activity;
      Store store = Store.get(getTargetContext());
      check(store.snapshot().isEmpty(), "fresh install has no fabricated servers");
      runOnMainSync(
          () -> {
            a.pageForTest("servers");
          });
      waitForIdleSync();
      shot("servers-empty");
      runOnMainSync(
          () -> {
            a.pageForTest("settings");
          });
      waitForIdleSync();
      shot("settings");
      Profile p =
          LinkParser.parse(
              "vless://11111111-1111-4111-8111-111111111111@10.0.2.2:18443?encryption=none&type=tcp&security=none#Local%20VPN%20test");
      JSONObject g =
          new JSONObject()
              .put("id", "fixture")
              .put("name", "اشتراک آزمایشی")
              .put("updated", System.currentTimeMillis())
              .put("total", 53687091200L)
              .put("download", 19327352832L)
              .put("expire", System.currentTimeMillis() / 1000 + 22 * 86400);
      store.replaceGroup(g, new ArrayList<>(Collections.singletonList(p)));
      store.select(p);
      store.save();
      check(
          new JSONObject(
                      new String(
                          java.nio.file.Files.readAllBytes(
                              new File(getTargetContext().getFilesDir(), "profiles.json").toPath()),
                          "UTF-8"))
                  .getJSONArray("profiles")
                  .length()
              == 1,
          "configuration persisted on disk");
      runOnMainSync(() -> a.pageForTest("home"));
      waitForIdleSync();
      shot("home-fixture");
      if ("ui".equals(args.getString("mode"))) {
        runOnMainSync(a::startVpn);
        long until = SystemClock.elapsedRealtime() + 10000;
        while (SystemClock.elapsedRealtime() < until && !NexoraVpnService.phase.equals("error"))
          SystemClock.sleep(100);
        check(
            NexoraVpnService.phase.equals("error"),
            "unsupported x86 engine reports failure without a native crash");
      } else {
        runOnMainSync(a::startVpn);
        long deadline = SystemClock.elapsedRealtime() + 45000;
        while (SystemClock.elapsedRealtime() < deadline
            && !NexoraVpnService.phase.equals("connected")
            && !NexoraVpnService.phase.equals("error")) SystemClock.sleep(200);
        check(
            NexoraVpnService.phase.equals("connected"),
            "native VPN and end-to-end HTTPS verification");
        SystemClock.sleep(2000);
        shot("connected");
        getTargetContext()
            .startService(
                new Intent(getTargetContext(), NexoraVpnService.class)
                    .setAction(NexoraVpnService.STOP));
        deadline = SystemClock.elapsedRealtime() + 10000;
        while (SystemClock.elapsedRealtime() < deadline && !NexoraVpnService.phase.equals("idle"))
          SystemClock.sleep(100);
        check(NexoraVpnService.phase.equals("idle"), "disconnect releases VPN and core");
        // The same endpoint with a wrong credential must never display connected.
        Profile bad =
            LinkParser.parse(
                "vless://22222222-2222-4222-8222-222222222222@10.0.2.2:18443?security=none#Invalid%20credential");
        store.add(Collections.singletonList(bad));
        store.select(bad);
        runOnMainSync(a::startVpn);
        deadline = SystemClock.elapsedRealtime() + 45000;
        while (SystemClock.elapsedRealtime() < deadline
            && !NexoraVpnService.phase.equals("error")
            && !NexoraVpnService.phase.equals("connected")) SystemClock.sleep(200);
        check(
            NexoraVpnService.phase.equals("error"),
            "invalid remote credential cannot report connected");
      }
      runOnMainSync(
          () -> {
            try {
              synchronized (store) {
                store.profiles.clear();
                store.groups.clear();
                store.save();
              }
              a.pageForTest("home");
            } catch (Exception e) {
              throw new RuntimeException(e);
            }
          });
      waitForIdleSync();
      shot("home-empty");
      result.putString("stream", "Passed " + checks + " emulator checks.\n");
      finish(Activity.RESULT_OK, result);
    } catch (Throwable e) {
      result.putString("stream", "FAILED " + e.toString() + "\n");
      finish(Activity.RESULT_CANCELED, result);
    }
  }
}
