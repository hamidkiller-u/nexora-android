package ir.nexora.android.vpn;

import android.app.PendingIntent;
import android.appwidget.*;
import android.content.*;
import android.widget.RemoteViews;
import ir.nexora.android.R;
import ir.nexora.android.ui.Language;
import ir.nexora.android.ui.MainActivity;

/** Launcher control remains available after disconnects without an extra notification. */
public final class ConnectionWidget extends AppWidgetProvider {
  public static void refresh(Context context) {
    AppWidgetManager manager=AppWidgetManager.getInstance(context);
    int[] ids=manager.getAppWidgetIds(new ComponentName(context,ConnectionWidget.class));
    render(context,manager,ids);
  }
  @Override public void onUpdate(Context context,AppWidgetManager manager,int[] ids) { render(context,manager,ids); }
  private static void render(Context context,AppWidgetManager manager,int[] ids) {
    for(int id:ids)manager.updateAppWidget(id,views(context));
  }
  public static RemoteViews views(Context context) {
    Language.load(context);
    String phase=NexoraVpnService.phase;
    boolean stopping=phase.equals("stopping"),running=phase.equals("connected")||phase.equals("ready")||phase.equals("connecting")||stopping;
    String status=phase.equals("connected")?Language.tr("متصل", "Connected")
        :phase.equals("connecting")?Language.tr("در حال اتصال…", "Connecting…")
        :stopping?Language.tr("در حال قطع اتصال…","Disconnecting…"):phase.equals("error")?Language.tr("اتصال برقرار نشد", "Connection failed")
        :Language.tr("قطع است", "Disconnected");
    PendingIntent action=running
        ?PendingIntent.getService(context,61,new Intent(context,NexoraVpnService.class).setAction(NexoraVpnService.STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT)
        :PendingIntent.getActivity(context,62,new Intent(context,MainActivity.class).putExtra("connect",true),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    RemoteViews views=new RemoteViews(context.getPackageName(),R.layout.connection_widget);
      views.setTextViewText(R.id.widget_status,status);
      views.setTextViewText(R.id.widget_action,stopping?Language.tr("در حال قطع…","Disconnecting…"):phase.equals("connecting")?Language.tr("لغو اتصال","Cancel connection"):running?Language.tr("قطع اتصال", "Disconnect"):Language.tr("اتصال", "Connect"));
      views.setBoolean(R.id.widget_action,"setEnabled",!stopping);
      views.setOnClickPendingIntent(R.id.widget_action,action);
      views.setOnClickPendingIntent(R.id.widget_status,PendingIntent.getActivity(context,63,new Intent(context,MainActivity.class),PendingIntent.FLAG_IMMUTABLE));
    return views;
  }
}
