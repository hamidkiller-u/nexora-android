package ir.nexora.android.ui;

import android.app.*;
import android.content.*;
import android.content.pm.PackageInstaller;
import android.os.Build;
import ir.nexora.android.R;
import ir.nexora.android.core.UpdateInstaller;

/** Private session callback and package-replacement recovery survive the old process being killed. */
public final class UpdateInstallReceiver extends BroadcastReceiver {
  @Override public void onReceive(Context context,Intent result){
    Language.load(context);
    android.content.SharedPreferences prefs=context.getSharedPreferences(UpdateInstaller.PREFS,Context.MODE_PRIVATE);
    boolean replaced=Intent.ACTION_MY_PACKAGE_REPLACED.equals(result.getAction());
    if(replaced){
      if(!prefs.getBoolean("reopen",false))return;
      try{if(context.getPackageManager().getPackageInfo(context.getPackageName(),0).versionCode<prefs.getInt("targetVersion",Integer.MAX_VALUE))return;}catch(Exception unavailable){return;}
    }else if(!UpdateInstaller.ACTION.equals(result.getAction())||result.getIntExtra(PackageInstaller.EXTRA_SESSION_ID,-1)!=prefs.getInt("session",-2))return;
    int status=replaced?PackageInstaller.STATUS_SUCCESS:result.getIntExtra(PackageInstaller.EXTRA_STATUS,PackageInstaller.STATUS_FAILURE);
    if(status==PackageInstaller.STATUS_PENDING_USER_ACTION){
      Intent action=result.getParcelableExtra(Intent.EXTRA_INTENT);
      if(action==null)return;prefs.edit().putString("pendingAction",action.toUri(Intent.URI_INTENT_SCHEME)).apply();
      if(MainActivity.resumeInstallIfVisible())return;
      notify(context,Language.tr("تأیید به‌روزرسانی","Confirm update"),Language.tr("برای ادامه نصب بزنید","Tap to continue installation"),action);return;
    }
    String detail=result.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
    String reason=status==PackageInstaller.STATUS_SUCCESS?"":"status="+status+"; "+(detail==null?"Android did not provide a reason":detail);
    prefs.edit().remove("session").remove("pendingAction").putBoolean("reopen",false).putInt("lastStatus",status).putString("lastFailure",reason).apply();
    if(status!=PackageInstaller.STATUS_SUCCESS) {
      int id=result.getIntExtra(PackageInstaller.EXTRA_SESSION_ID,-1);
      if(id>=0)try{context.getPackageManager().getPackageInstaller().abandonSession(id);}catch(RuntimeException alreadyFinished){}
    }
    if(status==PackageInstaller.STATUS_SUCCESS){
      Intent open=new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("updated",true);
      // Some Android versions allow reopening after the foreground update; notification is the fallback.
      try{context.startActivity(open);}catch(RuntimeException restricted){}
      notify(context,Language.tr("به‌روزرسانی انجام شد","Update completed"),Language.tr("باز کردن Nexora","Open Nexora"),open);
    }else{
      notify(context,Language.tr("به‌روزرسانی نصب نشد","Update was not installed"),Language.tr("برای مشاهده علت و نصب دوباره بزنید","Tap to view the reason and retry installation"),new Intent(context,MainActivity.class));
    }
  }
  private static void notify(Context c,String title,String text,Intent action){
    NotificationManager manager=c.getSystemService(NotificationManager.class);
    if(Build.VERSION.SDK_INT>=26)manager.createNotificationChannel(new NotificationChannel("app-updates","Nexora updates",NotificationManager.IMPORTANCE_DEFAULT));
    PendingIntent tap=PendingIntent.getActivity(c,208,action.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    Notification.Builder notification=Build.VERSION.SDK_INT>=26?new Notification.Builder(c,"app-updates"):new Notification.Builder(c);
    notification.setSmallIcon(R.drawable.ic_notification).setContentTitle(title).setContentText(text).setContentIntent(tap).setAutoCancel(true);
    try{manager.notify(208,notification.build());}catch(SecurityException permissionDenied){}
  }
}
