package ir.nexora.android.core;

import android.app.*;
import android.content.*;
import android.content.pm.PackageInstaller;
import android.os.Build;
import ir.nexora.android.ui.UpdateInstallReceiver;
import java.io.*;

/** System-managed self update; the OS may still require explicit confirmation. */
public final class UpdateInstaller {
  public static final String PREFS="update-installation",ACTION="ir.nexora.android.INSTALL_RESULT";
  private UpdateInstaller(){}
  public static String lastFailure(Context context) {
    return context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).getString("lastFailure","");
  }
  /** Use the phone's visible APK installer as a retry path after session installation fails. */
  public static void installWithSystem(Activity activity,File apk,UpdatePolicy policy)throws Exception {
    if(policy==null||!DeltaPatch.sha256(apk).equals(policy.sha256))throw new IOException("APK_HASH");
    ApkUpdate.verify(activity,apk,policy.latest);
    android.net.Uri uri=android.net.Uri.parse("content://"+activity.getPackageName()+".profiles/Nexora-update.apk");
    Intent intent=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    intent.setClipData(ClipData.newRawUri("Nexora update",uri));
    activity.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit().putInt("targetVersion",policy.latest).putBoolean("reopen",true).commit();
    activity.startActivityForResult(intent,31);
  }
  public static void install(Context context,File apk,UpdatePolicy policy)throws Exception {
    if(policy==null||policy.sha256.isEmpty()||!DeltaPatch.sha256(apk).equals(policy.sha256))throw new IOException("APK_HASH");
    ApkUpdate.verify(context,apk,policy.latest);
    PackageInstaller installer=context.getPackageManager().getPackageInstaller();
    for(PackageInstaller.SessionInfo previous:installer.getMySessions())
      if(context.getPackageName().equals(previous.getAppPackageName())) {
        if(previous.isActive() || (Build.VERSION.SDK_INT >= 26 && previous.isSealed())) throw new IOException("INSTALL_ALREADY_RUNNING");
        installer.abandonSession(previous.getSessionId());
      }
    PackageInstaller.SessionParams params=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
    params.setAppPackageName(context.getPackageName());params.setSize(apk.length());
    if(Build.VERSION.SDK_INT>=33)params.setPackageSource(PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE);
    if(Build.VERSION.SDK_INT>=31)params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED);
    int id=installer.createSession(params);boolean committed=false;
    try(PackageInstaller.Session session=installer.openSession(id)) {
      try(InputStream input=new FileInputStream(apk);OutputStream output=session.openWrite("base.apk",0,apk.length())){
        byte[] buffer=new byte[65536];int count;while((count=input.read(buffer))!=-1)output.write(buffer,0,count);session.fsync(output);
      }
      context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit().putInt("session",id).putInt("targetVersion",policy.latest).putBoolean("reopen",true).remove("pendingAction").commit();
      Intent result=new Intent(context,UpdateInstallReceiver.class).setAction(ACTION);
      int flags=PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0);
      session.commit(PendingIntent.getBroadcast(context,id,result,flags).getIntentSender());committed=true;
    }finally{if(!committed)installer.abandonSession(id);}
  }
  public static boolean resumePendingAction(Activity activity){
    android.content.SharedPreferences prefs=activity.getSharedPreferences(PREFS,Context.MODE_PRIVATE);String encoded=prefs.getString("pendingAction","");
    if(encoded.isEmpty())return false;
    try{Intent action=Intent.parseUri(encoded,Intent.URI_INTENT_SCHEME);activity.startActivity(action);prefs.edit().remove("pendingAction").apply();return true;}
    catch(Exception unavailable){return false;}
  }
}
