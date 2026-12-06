package ir.nexora.android.ui;

import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.os.*;
import android.view.*;
import android.widget.*;
import ir.nexora.android.core.*;
import ir.nexora.android.vpn.NexoraVpnService;
import java.io.*;
import java.util.*;

/** Isolated emulator: synthetic data only. Transfer tests never start a VPN. */
public final class RevisionRunner extends Instrumentation {
  int checks;
  MainActivity activity;

  void check(boolean value, String name) throws Exception {
    if (!value) throw new Exception(name);
    checks++;
    Bundle b = new Bundle();
    b.putString("stream", "PASS " + name + "\n");
    sendStatus(0, b);
  }

  void shot(String name) throws Exception {
    SystemClock.sleep(500);
    waitForIdleSync();
    Bitmap b = getUiAutomation().takeScreenshot();
    try (OutputStream out =
        new FileOutputStream(new File(getTargetContext().getFilesDir(), name + ".png"))) {
      b.compress(Bitmap.CompressFormat.PNG, 100, out);
    }
  }

  TextView find(View v, String text) {
    if (v instanceof TextView && text.equals(((TextView) v).getText().toString()))
      return (TextView) v;
    if (v instanceof ViewGroup) {
      ViewGroup g = (ViewGroup) v;
      for (int i = 0; i < g.getChildCount(); i++) {
        TextView t = find(g.getChildAt(i), text);
        if (t != null) return t;
      }
    }
    return null;
  }

  public void onCreate(Bundle args) {
    super.onCreate(args);
    start();
  }

  public void onStart() {
    Bundle result = new Bundle();
    try {
      android.content.SharedPreferences prefs =
          getTargetContext().getSharedPreferences("settings", 0);
      prefs.edit().putString("language", "en").commit();
      activity =
          (MainActivity)
              startActivitySync(
                  new Intent(getTargetContext(), MainActivity.class)
                      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
      Store store = Store.get(getTargetContext());
      check(store.snapshot().isEmpty(), "fresh install has no fabricated profiles");
      waitForIdleSync();
      shot("revision-home-en");
      TextView home = find(activity.getWindow().getDecorView(), "Home"),
          settings = find(activity.getWindow().getDecorView(), "Settings"),
          servers = find(activity.getWindow().getDecorView(), "Servers");
      int[] hp = new int[2], sp = new int[2], vp = new int[2];
      home.getLocationOnScreen(hp);
      settings.getLocationOnScreen(sp);
      servers.getLocationOnScreen(vp);
      check(
          hp[0] > vp[0] && vp[0] > sp[0],
          "English navigation keeps Home right, Servers middle, Settings left");
      check(
          prefs.getString("theme", "original").equals("original"), "original theme is the default");
      runOnMainSync(() -> activity.pageForTest("settings"));
      shot("revision-settings-en");
      runOnMainSync(() -> activity.openSettings("appearance"));
      shot("revision-themes-en");
      runOnMainSync(
          () -> {
            prefs.edit().putString("appearanceMode", "light").commit();
            activity.pageForTest("home");
          });
      shot("revision-light-en");
      check(
          MainActivity.BG == android.graphics.Color.parseColor("#F5F7FB"),
          "light appearance uses a light surface");
      runOnMainSync(
          () -> {
            prefs.edit().putString("language", "fa").putString("appearanceMode", "theme").commit();
            activity.pageForTest("home");
          });
      shot("revision-home-fa");
      check(
          find(activity.getWindow().getDecorView(), "خانه") != null,
          "Persian navigation is localized");
      String raw = "trojan://Synthetic%2BPassword@example.invalid:443?security=tls#US%201.3";
      TransferCodec.Envelope envelope = new TransferCodec.Envelope();
      envelope.sources.add(
          new TransferCodec.Source(
              "subscription", "اشتراک من", "https://example.invalid/CaseSensitive?token=MiXeD"));
      envelope.sources.add(new TransferCodec.Source("configs", "گروه یک", raw));
      envelope.features.put("blockAds", true);
      String phase = NexoraVpnService.phase;
      int count = store.importTransfer(envelope, false);
      check(
          count == 2 && store.snapshot().size() == 1,
          "offline transfer adds subscription URL and exact configuration");
      check(!prefs.getBoolean("ads", false), "shared settings stay unchanged without opt in");
      check(
          store.importTransfer(envelope, false) == 0 && store.snapshot().size() == 1,
          "repeated transfer does not duplicate profiles or subscriptions");
      TransferCodec.Envelope other = new TransferCodec.Envelope();
      other.sources.add(new TransferCodec.Source("configs", "گروه دو", raw));
      store.importTransfer(other, false);
      check(store.snapshot().size() == 2, "same raw configuration survives in different groups");
      store.importTransfer(envelope, true);
      check(prefs.getBoolean("ads", false), "confirmed shared settings commit with imported data");
      check(phase.equals(NexoraVpnService.phase), "transfer never starts or stops VPN");
      runOnMainSync(() -> activity.pageForTest("servers"));
      shot("revision-servers-fa");
      runOnMainSync(
          () -> {
            TextView row = find(activity.getWindow().getDecorView(), activity.displayName(store.snapshot().get(0)));
            View parent = (View) row.getParent().getParent().getParent();
            parent.performClick();
          });
      check(phase.equals(NexoraVpnService.phase), "selecting a server never connects VPN");
      TransferActivity transfer =
          (TransferActivity)
              startActivitySync(
                  new Intent(getTargetContext(), TransferActivity.class)
                      .putExtra("text", TransferCodec.link(envelope))
                      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
      shot("revision-transfer-receive-fa");
      runOnMainSync(transfer::finish);
      runOnMainSync(() -> activity.importDialog(""));
      shot("revision-add-fa");
      sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);
      runOnMainSync(() -> activity.dnsttProfile());
      shot("revision-dnstt-fa");
      check(activity.parseImports("dnstt://" + "0101010101010101010101010101010101010101010101010101010101010101" + "@t.example.org?resolver=1.1.1.1:53").get(0).protocol.equals("dnstt"), "DNSTT uses the normal import path");
      check(activity.parseImports("tuic://11111111-1111-4111-8111-111111111111:secret@example.org:443").get(0).protocol.equals("tuic"), "TUIC uses the normal import path");
      result.putString("stream", "Passed " + checks + " revision checks.\n");
      finish(Activity.RESULT_OK, result);
    } catch (Throwable error) {
      result.putString("stream", "FAILED " + error.toString() + "\n");
      finish(Activity.RESULT_CANCELED, result);
    }
  }
}
