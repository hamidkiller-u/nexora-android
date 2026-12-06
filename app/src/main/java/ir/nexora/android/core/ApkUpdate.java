package ir.nexora.android.core;

import android.content.Context;
import android.content.pm.*;
import android.os.Build;
import java.io.*;
import java.net.*;
import java.util.*;

/** Download to private cache and verify package, version and signing key before installation. */
public final class ApkUpdate {
  public interface Progress {
    void changed(long bytes,long total);
    default void stage(String stage) { }
  }
  public static File cached(Context context, UpdatePolicy policy) {
    File apk = new File(new File(context.getCacheDir(), "exports"), "Nexora-update.apk");
    if (!apk.isFile() || policy.sha256.isEmpty()) return null;
    try {
      if (!DeltaPatch.sha256(apk).equals(policy.sha256)) return null;
      verify(context, apk, policy.latest);
      return apk;
    } catch (Exception invalid) { return null; }
  }
  public static File download(Context context, UpdatePolicy policy, Progress progress) throws Exception {
    return download(context, policy, progress, false);
  }
  public static File download(Context context, UpdatePolicy policy, Progress progress, boolean allowFull) throws Exception {
    File cached = cached(context, policy);
    if (cached != null) return cached;
    File dir=new File(context.getCacheDir(),"exports");
    if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("CACHE_WRITE");
    File temp=new File(dir,"update.part"), apk=new File(dir,"Nexora-update.apk");
    temp.delete(); apk.delete();
    File patch=new File(dir,"update.nxd");
    try {
      PackageInfo installed = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
      long installedVersion = android.os.Build.VERSION.SDK_INT >= 28 ? installed.getLongVersionCode() : installed.versionCode;
      UpdatePolicy.Delta delta=policy.deltaFor((int) installedVersion);
      if(delta!=null) {
        try {
          progress.stage("delta");
          receive(delta.url,patch,progress);
          if(!DeltaPatch.sha256(patch).equals(delta.sha256))throw new IOException("PATCH_HASH");
          progress.stage("applying");
          DeltaPatch.apply(new File(context.getApplicationInfo().sourceDir),patch,temp);
          verify(context,temp,policy.latest);
          if(!policy.sha256.isEmpty() && !DeltaPatch.sha256(temp).equals(policy.sha256))throw new IOException("APK_HASH");
          if(!temp.renameTo(apk))throw new IOException("CACHE_WRITE");
          return apk;
        } catch(Exception failedPatch) {
          temp.delete();
          if(Thread.currentThread().isInterrupted() || failedPatch instanceof InterruptedIOException)throw failedPatch;
          if (!allowFull) throw new IOException("FULL_DOWNLOAD_REQUIRED", failedPatch);
        } finally { patch.delete(); }
      }
      if (!allowFull) throw new IOException("FULL_DOWNLOAD_REQUIRED");
      progress.stage("full");
      receive(policy.url,temp,progress);
      if(!policy.sha256.isEmpty() && !DeltaPatch.sha256(temp).equals(policy.sha256))throw new IOException("APK_HASH");
      verify(context,temp,policy.latest);
      if(!temp.renameTo(apk))throw new IOException("CACHE_WRITE");
      return apk;
    } finally { temp.delete(); patch.delete(); }
  }
  private static void receive(String address,File destination,Progress progress) throws Exception {
    URL url=new URL(UpdatePolicy.trustedUrl(address));
    HttpURLConnection connection=null;
    try {
      for(int redirects=0;redirects<6;redirects++) {
        if(!"https".equalsIgnoreCase(url.getProtocol()) || url.getUserInfo()!=null) throw new IOException("HTTPS_REQUIRED");
        connection=(HttpURLConnection)url.openConnection();connection.setUseCaches(false);connection.setConnectTimeout(10000);connection.setReadTimeout(15000);connection.setInstanceFollowRedirects(false);
        int status=connection.getResponseCode();
        if(status==200)break;
        if(!Arrays.asList(301,302,303,307,308).contains(status))throw new IOException("HTTP_"+status);
        String location=connection.getHeaderField("Location"); if(location==null)throw new IOException("REDIRECT");
        URL next=new URL(url,location);
        String host=next.getHost().toLowerCase(Locale.ROOT);
        if(!(host.equals("nexora.hamidgogoli.ir") || host.equals("github.com") || host.endsWith(".githubusercontent.com")))throw new IOException("REDIRECT_ORIGIN");
        connection.disconnect(); connection=null;url=next;
      }
      if(connection==null || connection.getResponseCode()!=200)throw new IOException("REDIRECT_LIMIT");
      long length=connection.getContentLengthLong(),count=0,last=0;
      if(length>250L*1024*1024)throw new IOException("TOO_LARGE");
      try(InputStream in=connection.getInputStream();OutputStream out=new FileOutputStream(destination)) {
        byte[] buffer=new byte[32768];int n;
        while((n=in.read(buffer))!=-1){
          if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
          count+=n;if(count>250L*1024*1024)throw new IOException("TOO_LARGE");out.write(buffer,0,n);
          if(System.currentTimeMillis()-last>150){progress.changed(count,length);last=System.currentTimeMillis();}
        }
      }
      if(length>=0 && count!=length)throw new IOException("TRUNCATED");
      progress.changed(count,length);
    } finally {if(connection!=null)connection.disconnect();}
  }
  @SuppressWarnings("deprecation")
  public static void verify(Context context,File apk,int expectedVersion)throws Exception {
    PackageManager pm=context.getPackageManager();int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
    PackageInfo candidate=pm.getPackageArchiveInfo(apk.getAbsolutePath(),flags),installed=pm.getPackageInfo(context.getPackageName(),flags);
    if(candidate==null || !context.getPackageName().equals(candidate.packageName))throw new IOException("PACKAGE_MISMATCH");
    long next=Build.VERSION.SDK_INT>=28?candidate.getLongVersionCode():candidate.versionCode;
    long current=Build.VERSION.SDK_INT>=28?installed.getLongVersionCode():installed.versionCode;
    if(next!=expectedVersion || next<=current)throw new IOException("VERSION_MISMATCH");
    Signature[] a=Build.VERSION.SDK_INT>=28?candidate.signingInfo.getApkContentsSigners():candidate.signatures;
    Signature[] b=Build.VERSION.SDK_INT>=28?installed.signingInfo.getApkContentsSigners():installed.signatures;
    if(a==null || b==null || !new HashSet<>(Arrays.asList(a)).equals(new HashSet<>(Arrays.asList(b))))throw new IOException("SIGNATURE_MISMATCH");
  }
}
