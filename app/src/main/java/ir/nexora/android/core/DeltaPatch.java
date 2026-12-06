package ir.nexora.android.core;

import java.io.*;
import java.security.*;
import java.util.Arrays;
import java.util.zip.GZIPInputStream;

/** Bounded binary copy/insert patch. Reconstructs the original signed APK byte for byte. */
public final class DeltaPatch {
  public static final long MAX_APK=250L*1024*1024;
  private DeltaPatch() {}
  public static byte[] digest(File file) throws IOException {
    try {
      MessageDigest hash=MessageDigest.getInstance("SHA-256");
      try(InputStream in=new FileInputStream(file)) { byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1)hash.update(b,0,n); }
      return hash.digest();
    } catch(NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
  }
  public static String sha256(File file) throws IOException {
    StringBuilder s=new StringBuilder();for(byte b:digest(file))s.append(String.format(java.util.Locale.ROOT,"%02x",b));return s.toString();
  }
  public static void apply(File base, File patch, File target) throws IOException {
    boolean complete=false;
    try(DataInputStream in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(new FileInputStream(patch))));
        RandomAccessFile original=new RandomAccessFile(base,"r")) {
      if(in.readInt()!=0x4e584431)throw new IOException("PATCH_FORMAT");
      long size=in.readLong();
      if(size<1 || size>MAX_APK)throw new IOException("PATCH_SIZE");
      byte[] baseHash=new byte[32],targetHash=new byte[32];in.readFully(baseHash);in.readFully(targetHash);
      if(!Arrays.equals(baseHash,digest(base)))throw new IOException("PATCH_BASE");
      int count=in.readInt();if(count<1 || count>100000)throw new IOException("PATCH_OPERATIONS");
      long written=0;byte[] buffer=new byte[32768];
      try(OutputStream out=new BufferedOutputStream(new FileOutputStream(target))) {
        for(int i=0;i<count;i++) {
          if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
          int kind=in.readUnsignedByte();long offset=kind==0?in.readLong():0;
          int length=in.readInt();
          if(kind>1 || length<=0 || length>size-written)throw new IOException("PATCH_OPERATION");
          if(kind==0) {
            if(offset<0 || offset>original.length()-length)throw new IOException("PATCH_RANGE");
            original.seek(offset);
          }
          int left=length;
          while(left>0) {
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            int n=Math.min(buffer.length,left);
            if(kind==0)original.readFully(buffer,0,n);else in.readFully(buffer,0,n);
            out.write(buffer,0,n);left-=n;
          }
          written+=length;
        }
      }
      if(written!=size || in.read()!=-1 || !Arrays.equals(targetHash,digest(target)))throw new IOException("PATCH_INTEGRITY");
      complete=true;
    } finally { if(!complete)target.delete(); }
  }
}
