package ir.nexora.android.core;

import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;

public class QualityAndImportTest {
  @Test
  public void measuresMedianVariationAndFailedRequests() {
    Quality q = Quality.samples(Arrays.asList(500, 100, 150), 4);
    assertEquals(150, q.latency);
    assertEquals(400, q.jitter);
    assertEquals(25, q.loss);
  }

  @Test
  public void failedConnectionCannotRankAheadOfWorking() {
    Quality bad = Quality.samples(Collections.emptyList(), 3),
        good = Quality.samples(Arrays.asList(200, 220, 210), 3);
    assertFalse(bad.valid());
    assertTrue(good.valid());
    assertTrue(good.score(false) < bad.score(false));
  }

  @Test
  public void throughputOnlyWinsWhenMeasured() {
    Quality fast = Quality.samples(Arrays.asList(300, 300, 300), 3),
        slow = Quality.samples(Arrays.asList(100, 100, 100), 3);
    fast.mbps = 20;
    slow.mbps = 1;
    assertTrue(fast.score(true) < slow.score(true));
    assertTrue(slow.score(false) < fast.score(false));
  }

  @Test
  public void staleResultsCannotBecomeBest() {
    Quality q = Quality.samples(Arrays.asList(100), 1);
    q.measuredAt -= 11 * 60 * 1000;
    assertFalse(q.valid());
  }

  @Test
  public void importsWireguardWithoutClaimingNativeSupport() throws Exception {
    Profile p =
        ExternalProfiles.parseOrV2Ray(
            "[Interface]\n"
                + "PrivateKey = example\n"
                + "Address = 10.0.0.2/32\n"
                + "[Peer]\n"
                + "PublicKey = example\n"
                + "Endpoint = example.invalid:51820\n"
                + "AllowedIPs = 0.0.0.0/0");
    assertEquals("wireguard", p.protocol);
    assertTrue(p.external());
    assertEquals(51820, p.port);
    assertTrue(Profile.fromJson(p.json()).external());
  }

  @Test
  public void importsOpenvpn() throws Exception {
    Profile p =
        ExternalProfiles.parseOrV2Ray("client\ndev tun\nremote example.invalid 1194\nproto udp");
    assertEquals("openvpn", p.protocol);
    assertTrue(p.external());
  }

  @Test
  public void importsSsh() throws Exception {
    Profile p = ExternalProfiles.parseOrV2Ray("ssh://user@example.invalid:2222#Test");
    assertEquals("ssh", p.protocol);
    assertEquals(2222, p.port);
  }

  @Test
  public void validUpdatePolicy() throws Exception {
    UpdatePolicy p =
        UpdatePolicy.parse(
            "{\"latestVersionCode\":202,\"minimumVersionCode\":201,\"downloadUrl\":\"https://nexora.hamidgogoli.ir/downloads/app.apk\"}");
    assertEquals(201, p.minimum);
  }

  @Test(expected = Exception.class)
  public void rejectsUntrustedUpdateUrl() throws Exception {
    UpdatePolicy.parse(
        "{\"latestVersionCode\":202,\"downloadUrl\":\"https://untrusted.example/app.apk\"}");
  }

  @Test(expected = Exception.class)
  public void rejectsImpossibleMinimum() throws Exception {
    UpdatePolicy.parse(
        "{\"latestVersionCode\":201,\"minimumVersionCode\":999,\"downloadUrl\":\"https://nexora.hamidgogoli.ir/app.apk\"}");
  }
}
