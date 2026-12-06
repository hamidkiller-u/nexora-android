package ir.nexora.android.core;

import static org.junit.Assert.*;
import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;
import java.io.*;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.zip.GZIPOutputStream;

public class DeltaPatchTest {
  @Rule public TemporaryFolder folder=new TemporaryFolder();
  byte[] base="UNCHANGED-LIBRARY-BYTES".getBytes(java.nio.charset.StandardCharsets.UTF_8);
  byte[] result="NEW-UNCHANGED-LIBRARY-BYTES-END".getBytes(java.nio.charset.StandardCharsets.UTF_8);
  File make(boolean invalidRange) throws Exception {
    File patch=folder.newFile();
    try(DataOutputStream out=new DataOutputStream(new GZIPOutputStream(new FileOutputStream(patch)))) {
      out.writeInt(0x4e584431);out.writeLong(result.length);
      out.write(MessageDigest.getInstance("SHA-256").digest(base));
      out.write(MessageDigest.getInstance("SHA-256").digest(result));out.writeInt(3);
      out.writeByte(1);out.writeInt(4);out.writeBytes("NEW-");
      out.writeByte(0);out.writeLong(invalidRange?9999:0);out.writeInt(base.length);
      out.writeByte(1);out.writeInt(4);out.writeBytes("-END");
    }
    return patch;
  }
  @Test public void reconstructsExactTargetBytes() throws Exception {
    File original=folder.newFile(),target=folder.newFile();Files.write(original.toPath(),base);
    DeltaPatch.apply(original,make(false),target);assertArrayEquals(result,Files.readAllBytes(target.toPath()));
  }
  @Test public void rejectsDifferentInstalledApkAndDeletesOutput() throws Exception {
    File original=folder.newFile(),target=folder.newFile();Files.write(original.toPath(),new byte[]{1});
    try {DeltaPatch.apply(original,make(false),target);fail();}catch(IOException expected){}assertFalse(target.exists());
  }
  @Test public void rejectsOutOfBoundsCopyAndDeletesOutput() throws Exception {
    File original=folder.newFile(),target=folder.newFile();Files.write(original.toPath(),base);
    try {DeltaPatch.apply(original,make(true),target);fail();}catch(IOException expected){}assertFalse(target.exists());
  }
  @Test public void rejectsTruncatedPatchAndDeletesOutput() throws Exception {
    File original=folder.newFile(),target=folder.newFile(),patch=make(false);Files.write(original.toPath(),base);
    try(RandomAccessFile file=new RandomAccessFile(patch,"rw")){file.setLength(file.length()/2);}
    try {DeltaPatch.apply(original,patch,target);fail();}catch(IOException expected){}assertFalse(target.exists());
  }
  @Test public void onlySelectsPatchForExactInstalledVersion() throws Exception {
    String hash="0".repeat(64);
    UpdatePolicy policy=UpdatePolicy.parse("{\"latestVersionCode\":207,\"downloadUrl\":\"https://nexora.hamidgogoli.ir/new.apk\",\"deltas\":[{\"fromVersionCode\":206,\"url\":\"https://nexora.hamidgogoli.ir/update.nxd\",\"sha256\":\""+hash+"\"}]}");
    assertNotNull(policy.deltaFor(206));assertNull(policy.deltaFor(205));
  }
}
