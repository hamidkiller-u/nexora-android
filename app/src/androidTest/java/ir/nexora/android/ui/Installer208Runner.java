package ir.nexora.android.ui;

import android.app.*;
import android.os.*;
import ir.nexora.android.core.*;
import java.io.*;
import java.nio.file.Files;

/** Debug-only synthetic self-update fixture; never downloads or installs a production release. */
public final class Installer208Runner extends Instrumentation {
  public void onCreate(Bundle arguments){super.onCreate(arguments);start();}
  public void onStart(){Bundle result=new Bundle();try{
    File fixture=new File("/data/local/tmp/nexora209-debug.apk");
    File privateApk=new File(getTargetContext().getCacheDir(),"self-update-fixture.apk");
    try(InputStream in=new FileInputStream(fixture);OutputStream out=new FileOutputStream(privateApk)){byte[] block=new byte[65536];int count;while((count=in.read(block))!=-1)out.write(block,0,count);}
    String hash=DeltaPatch.sha256(privateApk);
    UpdatePolicy policy=UpdatePolicy.parse("{\"latestVersionCode\":209,\"versionName\":\"fixture209\",\"downloadUrl\":\"https://nexora.hamidgogoli.ir/test-only-never-download.apk\",\"sha256\":\""+hash+"\"}");
    UpdateInstaller.install(getTargetContext(),privateApk,policy);
    result.putString("stream","PASS verified debug self-update submitted through PackageInstaller; verify installed version and receiver state externally.\n");finish(Activity.RESULT_OK,result);
  }catch(Throwable failure){result.putString("stream","FAIL "+android.util.Log.getStackTraceString(failure));finish(Activity.RESULT_CANCELED,result);}}
}
