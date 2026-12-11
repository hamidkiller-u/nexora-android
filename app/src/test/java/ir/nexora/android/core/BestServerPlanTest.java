package ir.nexora.android.core;

import org.junit.Test;
import static org.junit.Assert.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class BestServerPlanTest {
  Profile profile(String name, String protocol) { return new Profile("test-"+name,name,protocol,"127.0.0.1",443); }
  @Test public void currentBatchRanksLowestFirstAndIgnoresOldSuccess() {
    Profile slow=profile("slow","trojan"),fast=profile("fast","vless"),stale=profile("stale","vmess"),udp=profile("udp","tuic"),untested=profile("untested","trojan");
    stale.latency=1;untested.latency=2;
    Map<String,Integer> results=new HashMap<>();results.put(slow.id,90);results.put(fast.id,12);results.put(stale.id,-1);results.put(udp.id,-2);
    assertEquals(Arrays.asList(fast,slow),BestServerPlan.rank(Arrays.asList(slow,stale,udp,untested,fast),results));
  }
  @Test public void nativeProtocolsOnlyAndNoWorkingServerReturnsEmpty() {
    Profile external=profile("external","unsupported"),failed=profile("failed","vless");
    Map<String,Integer> results=new HashMap<>();results.put(external.id,1);results.put(failed.id,-1);
    assertTrue(BestServerPlan.rank(Arrays.asList(external,failed),results).isEmpty());
  }
  @Test public void batchPublishesStartAndEveryResultAndClearsRunning() throws Exception {
    try(ServerSocket listener=new ServerSocket(0,128,InetAddress.getLoopbackAddress())) {
      List<Profile> profiles=new ArrayList<>();for(int i=0;i<48;i++)profiles.add(new Profile("test-"+i,"Server "+i,"trojan","127.0.0.1",listener.getLocalPort()));
      List<Integer> steps=new ArrayList<>();
      QuickPing.test(profiles,(done,total,p)->{
        steps.add(done);assertEquals(48,total);
        if(done==0)assertEquals(48,QuickPing.RUNNING.size());
      },()->false,p->23);
      assertEquals(49,steps.size());assertEquals(Integer.valueOf(48),steps.get(48));
      for(Profile p:profiles)assertTrue(QuickPing.RESULTS.get(p.id)>0);
      assertFalse(QuickPing.ACTIVE.get());assertTrue(QuickPing.RUNNING.isEmpty());
    }
  }
  @Test public void cancellationPreventsLateResultsAndAllowsAnotherRun() throws Exception {
    Profile p=profile("cancel","vless");QuickPing.RESULTS.put(p.id,15);
    AtomicBoolean stop=new AtomicBoolean();long start=System.nanoTime();
    QuickPing.test(Collections.singletonList(p),(done,total,item)->stop.set(true),stop::get,item->15);
    assertFalse(QuickPing.RESULTS.containsKey(p.id));assertFalse(QuickPing.ACTIVE.get());
    assertTrue((System.nanoTime()-start)/1_000_000<1000);
    QuickPing.test(Collections.singletonList(p),(done,total,item)->{},()->false,item->-1);
    assertEquals(Integer.valueOf(-1),QuickPing.RESULTS.get(p.id));
  }
}
