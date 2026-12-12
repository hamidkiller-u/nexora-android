package ir.nexora.android.ui;
import android.app.*;import android.content.*;import android.os.*;import android.net.VpnService;import android.view.accessibility.*;
import ir.nexora.android.core.*;import ir.nexora.android.vpn.*;import java.io.*;import java.util.*;import org.json.*;
import com.google.zxing.*;import com.google.zxing.common.*;import com.google.zxing.qrcode.*;import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

public final class Revision216Runner extends Instrumentation {
 Context c;Store store;int checks;
 public void onCreate(Bundle args){super.onCreate(args);start();}
 void check(boolean ok,String label){if(!ok)throw new AssertionError(label);checks++;Bundle b=new Bundle();b.putString("stream","PASS "+label+"\n");sendStatus(0,b);}
 String shell(String command)throws Exception{try(InputStream in=new ParcelFileDescriptor.AutoCloseInputStream(getUiAutomation().executeShellCommand(command));ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] bytes=new byte[4096];int n;while((n=in.read(bytes))!=-1)out.write(bytes,0,n);return out.toString("UTF-8");}}
 void phase(String expected)throws Exception{long end=SystemClock.elapsedRealtime()+20000;while(SystemClock.elapsedRealtime()<end){if(NexoraVpnService.phase.equals(expected))return;if(NexoraVpnService.phase.equals("error")&&!expected.equals("error")&&!expected.equals("idle"))throw new IOException(NexoraVpnService.diagnostic);SystemClock.sleep(100);}throw new IOException("Expected "+expected+" got "+NexoraVpnService.phase);}
 void startVpn() {c.startForegroundService(new Intent(c,NexoraVpnService.class));}
 void stop()throws Exception{c.startService(new Intent(c,NexoraVpnService.class).setAction(NexoraVpnService.STOP));phase("idle");}
 void payload(boolean vpn)throws Exception{
  String token="route216-"+System.nanoTime();c.sendBroadcast(new Intent().setComponent(new ComponentName("ir.nexora.android.debug.test","ir.nexora.android.ui.Route216Receiver")).putExtra("token",token).putExtra("vpn",vpn).putExtra("url",vpn?"http://93.184.216.34:19445/":"http://10.0.2.2:19445/"));
  long end=SystemClock.elapsedRealtime()+12000;String log="";while(SystemClock.elapsedRealtime()<end){log=shell("logcat -d -s Nexora216:I '*:S'");if(log.contains(token+" FAIL"))throw new IOException(log);if(log.contains(token+" PASS"))break;SystemClock.sleep(100);}check(log.contains(token+" PASS"),"independent UID transfers 128 KiB with default VPN route="+vpn);
 }
 String qr(String value)throws Exception{
  Map<EncodeHintType,Object> hints=new EnumMap<>(EncodeHintType.class);hints.put(EncodeHintType.ERROR_CORRECTION,ErrorCorrectionLevel.L);hints.put(EncodeHintType.CHARACTER_SET,"UTF-8");
  BitMatrix matrix=new QRCodeWriter().encode(value,BarcodeFormat.QR_CODE,1200,1200,hints);int[] pixels=new int[1200*1200];for(int y=0;y<1200;y++)for(int x=0;x<1200;x++)pixels[y*1200+x]=matrix.get(x,y)?0xff000000:0xffffffff;
  return new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(1200,1200,pixels)))).getText();
 }
 public void onStart(){Bundle result=new Bundle();try{
  c=getTargetContext();store=Store.get(c);store.prefs.edit().clear().putString("language","en").putBoolean("autoSubscriptions",false).putBoolean("batteryPromptShown",true).putBoolean("widgetSetup214",true).commit();synchronized(store){store.profiles.clear();store.groups.clear();}store.save();
  MainActivity main=(MainActivity)startActivitySync(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();check(VpnService.prepare(c)==null,"VPN permission already granted");
  Profile good=ExternalProfiles.parseOrV2Ray("socks5://test:password@10.0.2.2:19680#local216");store.add(Collections.singletonList(good));store.select(good);
  store.prefs.edit().putBoolean("appsOnlySelected",true).putStringSet("includedApps",new HashSet<>(Arrays.asList("ir.nexora.android.debug.test"))).commit();runOnMainSync(this::startVpn);phase("connected");payload(true);stop();
  store.prefs.edit().putStringSet("includedApps",new HashSet<>(Arrays.asList("com.android.settings"))).commit();runOnMainSync(this::startVpn);phase("connected");payload(false);stop();
  check(true,"selection change takes effect on reconnect and unselected app keeps ordinary internet");
  store.prefs.edit().putStringSet("includedApps",Collections.emptySet()).commit();runOnMainSync(this::startVpn);phase("error");check(!EngineRuntime.isRunning(),"empty allowlist fails closed instead of routing every app");stop();
  Profile unreachable=ExternalProfiles.parseOrV2Ray("socks5://test:wrong-password@10.0.2.2:19680#no-working-internet");store.add(Collections.singletonList(unreachable));store.select(unreachable);store.prefs.edit().putBoolean("appsOnlySelected",false).commit();runOnMainSync(this::startVpn);phase("connected");SystemClock.sleep(7500);check(NexoraVpnService.phase.equals("connected")&&EngineRuntime.isRunning(),"failed outbound internet check does not tear down manually established VPN");stop();
  List<Profile> pingProfiles=new ArrayList<>();for(int i=0;i<6;i++)pingProfiles.add(ExternalProfiles.parseOrV2Ray("socks5://test:password@10.0.2.2:19680#batch-"+i));pingProfiles.add(unreachable);List<Integer> events=new ArrayList<>();long started=SystemClock.elapsedRealtime();QuickPing.test(c,pingProfiles,(done,total,p)->events.add(done),()->false);
  check(events.equals(Arrays.asList(0,7)),"group ping publishes start and a single completed result set");for(int i=0;i<6;i++)check(pingProfiles.get(i).pingStatus>0,"actual authenticated outbound HTTPS ping "+i);check(unreachable.pingStatus<0,"wrong credentials never produce successful ping");
  Bundle timing=new Bundle();timing.putString("stream","MEASURE seven native profiles batch elapsed="+(SystemClock.elapsedRealtime()-started)+" ms\n");sendStatus(0,timing);
  String id="11111111-1111-4111-8111-111111111111";String[] links={"vless://"+id+"@example.org:443?security=none","trojan://p@example.org:443","ss://YWVzLTEyOC1nY206cGFzcw@example.org:443","hy2://p@example.org:443","tuic://"+id+":p@example.org:443","ssh://u:p@example.org:22","anytls://p@example.org:443","hysteria://p@example.org:443","socks5://u:p@example.org:1080","socks4://u@example.org:1080","http://u:p@example.org:8080","https://u:p@example.org:443","dnstt://"+"ab".repeat(32)+"@t.example.org"};
  List<String> all=new ArrayList<>(Arrays.asList(links));all.add("vmess://"+Base64Url.encode(new JSONObject().put("add","example.org").put("port",443).put("id",id).put("aid",0).put("net","tcp").put("tls","tls").toString().getBytes("UTF-8")));
  all.add("[Interface]\nPrivateKey = "+Internal211Runner.WG_KEY+"\nAddress = 10.77.0.2/32\n[Peer]\nPublicKey = "+Internal211Runner.WG_SERVER_PUBLIC+"\nEndpoint = example.org:51820\nAllowedIPs = 0.0.0.0/0");
  all.add("client\ndev tun\nremote example.org 1194\nproto udp");all.add("{\"outbounds\":[{\"protocol\":\"socks\",\"tag\":\"proxy\",\"settings\":{\"servers\":[{\"address\":\"example.org\",\"port\":1080}]}}]}");all.add("{\"outbounds\":[{\"type\":\"socks\",\"tag\":\"proxy\",\"server\":\"example.org\",\"server_port\":1080}]}");all.add("socks://u:p@example.org:1080");
  for(String link:all){TransferCodec.Envelope envelope=new TransferCodec.Envelope();envelope.sources.add(new TransferCodec.Source("configs","QR",link));String value=TransferCodec.link(envelope);check(TransferCodec.decode(qr(value)).sources.get(0).value.equals(link),"real QR pixel encode/decode preserves "+ExternalProfiles.parseOrV2Ray(link).protocol);}
  TransferCodec.Envelope envelope=new TransferCodec.Envelope();envelope.sources.add(new TransferCodec.Source("configs","QR confirmed",links[0]));String value=qr(TransferCodec.link(envelope));int before=store.snapshot().size();
  TransferActivity transfer=(TransferActivity)startActivitySync(new Intent(c,TransferActivity.class).putExtra("text",value).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();runOnMainSync(()->transfer.previewImport(value));
  boolean clicked=false;long end=SystemClock.elapsedRealtime()+8000;while(!clicked&&SystemClock.elapsedRealtime()<end){AccessibilityNodeInfo root=getUiAutomation().getRootInActiveWindow();if(root!=null)for(AccessibilityNodeInfo node:root.findAccessibilityNodeInfosByText("Confirm & add"))if(node.isClickable())clicked=node.performAction(AccessibilityNodeInfo.ACTION_CLICK);SystemClock.sleep(100);}check(clicked,"QR transfer requires explicit import confirmation");
  end=SystemClock.elapsedRealtime()+8000;while(store.snapshot().size()==before&&SystemClock.elapsedRealtime()<end)SystemClock.sleep(100);check(store.snapshot().size()==before+1,"decoded QR is imported through actual preview screen");
  result.putString("stream","PASS "+checks+" actual route, weak-network, group-ping and QR checks\n");finish(Activity.RESULT_OK,result);
 }catch(Throwable e){result.putString("stream","FAIL "+android.util.Log.getStackTraceString(e));finish(Activity.RESULT_CANCELED,result);}finally{try{stop();}catch(Exception ignored){}}}
}
