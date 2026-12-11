package ir.nexora.android.vpn;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** Reposts the VPN notification if an OEM launcher removes it while the service is active. */
public final class NotificationDismissReceiver extends BroadcastReceiver {
  public static final String ACTION = "ir.nexora.android.NOTIFICATION_DISMISSED";
  @Override public void onReceive(Context context, Intent intent) {
    if (!ACTION.equals(intent.getAction())) return;
    String phase = NexoraVpnService.phase;
    if (phase.equals("idle") || phase.equals("error")) return;
    Intent refresh = new Intent(context, NexoraVpnService.class).setAction(NexoraVpnService.REFRESH);
    try {
      if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(refresh); else context.startService(refresh);
    } catch (IllegalStateException | SecurityException systemRestriction) {
      // The connection service remains alive even when an OEM rejects a background refresh.
    }
  }
}
