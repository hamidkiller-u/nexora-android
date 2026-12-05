package ir.nexora.android.core;

import static org.junit.Assert.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.GZIPOutputStream;
import org.json.*;
import org.junit.Test;

public class TransferCodecTest {
  String config = "trojan://Synthetic%2BPassword@example.invalid:443?security=tls#US%201.3";

  @Test
  public void decodesIndependentWindowsHandoffVector() throws Exception {
    String json =
        new String(
            getClass().getResourceAsStream("/transfer-v1-vectors.json").readAllBytes(),
            StandardCharsets.UTF_8);
    JSONObject vector = new JSONObject(json);
    TransferCodec.Envelope e = TransferCodec.decode(vector.getString("link"));
    assertEquals(vector.getInt("expectedSourceCount"), e.sources.size());
    assertEquals(
        "https://subscription.example.invalid/CaseSensitive?token=MiXeD", e.sources.get(0).value);
    assertEquals(config, e.sources.get(1).value);
    assertTrue(e.features.getBoolean("blockAds"));
  }

  @Test
  public void exactCredentialsNamesAndFeaturesRoundTrip() throws Exception {
    TransferCodec.Envelope e = new TransferCodec.Envelope();
    e.sources.add(new TransferCodec.Source("configs", "گروه 1.3", config));
    e.features.put("routeIranDirect", true);
    TransferCodec.Envelope copy = TransferCodec.decode(TransferCodec.link(e));
    assertEquals(config, copy.sources.get(0).value);
    assertEquals("گروه 1.3", copy.sources.get(0).name);
    assertTrue(copy.features.getBoolean("routeIranDirect"));
  }

  @Test(expected = Exception.class)
  public void invalidNexoraNeverFallsBackToGenericParser() throws Exception {
    TransferCodec.decode("nexora://import?v=1&data=broken");
  }

  @Test(expected = Exception.class)
  public void rejectsNewVersion() throws Exception {
    TransferCodec.decode("{\"kind\":\"nexora-sync\",\"version\":2,\"sources\":[]}");
  }

  @Test(expected = Exception.class)
  public void rejectsBadSourceInTailBeforeImport() throws Exception {
    TransferCodec.decode(
        "{\"kind\":\"nexora-sync\",\"version\":1,\"sources\":[{\"kind\":\"configs\",\"value\":\""
            + config
            + "\"},{\"kind\":\"subscription\",\"value\":\"file:///etc/config\"}]}");
  }

  @Test(expected = Exception.class)
  public void boundedDecompressionRejectsBomb() throws Exception {
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (GZIPOutputStream gzip = new GZIPOutputStream(bytes)) {
      byte[] block = new byte[8192];
      for (int i = 0; i <= TransferCodec.MAX_JSON / block.length; i++) gzip.write(block);
    }
    TransferCodec.decode(
        "nexora://import?v=1&data="
            + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray()));
  }

  @Test
  public void canStoreSubscriptionOfflineWithoutFetch() throws Exception {
    TransferCodec.Envelope e = TransferCodec.decode("https://example.invalid/Sensitive?token=AbCd");
    assertEquals(0, e.sources.get(0).profiles.size());
    assertEquals("subscription", e.sources.get(0).kind);
  }

  @Test
  public void groupIdentityKeepsSameLinkInTwoGroups() throws Exception {
    Profile a = LinkParser.parse(config), b = LinkParser.parse(config);
    a.assignGroup("one");
    b.assignGroup("two");
    assertNotEquals(a.id, b.id);
    assertEquals(a.raw, b.raw);
  }
}
