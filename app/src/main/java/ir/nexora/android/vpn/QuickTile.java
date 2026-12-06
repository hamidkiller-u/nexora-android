package ir.nexora.android.vpn;

import android.app.PendingIntent;
import android.content.*;
import android.os.Build;
import android.service.quicksettings.*;
import ir.nexora.android.ui.MainActivity;

public final class QuickTile extends TileService {
  public static void refresh(Context c) {
    requestListeningState(c, new ComponentName(c, QuickTile.class));
  }

  @Override
  public void onStartListening() {
    Tile t = getQsTile();
    if (t != null) {
      t.setState(
          (NexoraVpnService.phase.equals("connected") || NexoraVpnService.phase.equals("ready"))
              ? Tile.STATE_ACTIVE
              : Tile.STATE_INACTIVE);
      t.updateTile();
    }
  }

  @android.annotation.SuppressLint(
      "StartActivityAndCollapseDeprecated") // Legacy overload only used below API 34.
  @Override
  public void onClick() {
    if (NexoraVpnService.phase.equals("connected")
        || NexoraVpnService.phase.equals("ready")
        || NexoraVpnService.phase.equals("connecting")) {
      startService(new Intent(this, NexoraVpnService.class).setAction(NexoraVpnService.STOP));
      onStartListening();
      return;
    }
    Intent intent = new Intent(this, MainActivity.class).putExtra("connect",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    if (Build.VERSION.SDK_INT >= 34)
      startActivityAndCollapse(
          PendingIntent.getActivity(this, 8, intent, PendingIntent.FLAG_IMMUTABLE));
    else startActivityAndCollapse(intent);
  }
}
