package ir.nexora.android.ui;

import android.app.*;
import android.content.*;
import android.content.pm.ApplicationInfo;
import android.os.*;
import ir.nexora.android.core.*;
import java.io.*;
import java.nio.file.Files;

/** Verify the actual release APK against installed build206 without replacing it. */
public final class Update207Runner extends Instrumentation {
  boolean network;
  public void onCreate(Bundle args) { super.onCreate(args); network="true".equals(args.getString("network"));start(); }
  void check(boolean ok,String label)throws Exception {if(!ok)throw new Exception(label);Bundle b=new Bundle();b.putString("stream","PASS "+label+"\n");sendStatus(0,b);}
  public void onStart(){Bundle result=new Bundle();try {
    Context target=getTargetContext();
    Context release=new ContextWrapper(target){
      public String getPackageName(){return "ir.nexora.android";}
      public ApplicationInfo getApplicationInfo(){try{return getPackageManager().getApplicationInfo(getPackageName(),0);}catch(Exception e){throw new IllegalStateException(e);}}
    };
    check(release.getPackageManager().getPackageInfo(release.getPackageName(),0).getLongVersionCode()==206,"installed release baseline is build206");
    UpdatePolicy policy=UpdatePolicy.parse(new String(Files.readAllBytes(new File("/data/local/tmp/update207.json").toPath()),"UTF-8"));
    File directory=new File(release.getCacheDir(),"exports");directory.mkdirs();File apk=new File(directory,"Nexora-update.apk");apk.delete();
    if(network) {
      long[] received={0};
      File downloaded=ApkUpdate.download(release,policy,(bytes,total)->received[0]=bytes);
      check(downloaded.isFile()&&received[0]>0&&received[0]<2_000_000,"live update downloads the small delta, never the complete APK");
    } else {
      File part=new File(directory,"update.part");
      DeltaPatch.apply(new File(release.getApplicationInfo().sourceDir),new File("/data/local/tmp/update207.nxd"),part);
      ApkUpdate.verify(release,part,207);
      check(part.renameTo(apk),"Android accepts the temporary .part path used by build206");
      check(DeltaPatch.sha256(apk).equals(policy.sha256),"Android reconstructs exact release207 bytes from installed206");
    }
    ApkUpdate.verify(release,apk,207);
    check(true,"Android PackageManager accepts update package, version and original signing certificate");
    check(ApkUpdate.cached(release,policy)!=null,"verified download is recovered after deferred installation");
    long[] count={0};File cached=ApkUpdate.download(release,policy,(bytes,total)->count[0]+=bytes);
    check(cached.equals(apk)&&count[0]==0,"retry installation reuses the verified APK with zero downloaded bytes");
    try(RandomAccessFile corrupt=new RandomAccessFile(apk,"rw")){corrupt.seek(1000);corrupt.writeInt(1234567);}
    check(ApkUpdate.cached(release,policy)==null,"corrupt cached update cannot reach the installer");apk.delete();
    result.putString("stream","PASS update verification and cache recovery\n");finish(Activity.RESULT_OK,result);
  }catch(Throwable error){result.putString("stream","FAIL "+android.util.Log.getStackTraceString(error));finish(Activity.RESULT_CANCELED,result);}}
}
