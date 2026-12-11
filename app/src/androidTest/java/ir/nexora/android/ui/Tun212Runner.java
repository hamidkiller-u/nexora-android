package ir.nexora.android.ui;

import android.app.*;
import android.content.*;
import android.net.VpnService;
import android.os.*;
import android.widget.*;
import android.view.*;
import ir.nexora.android.core.*;
import ir.nexora.android.vpn.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Full Android VPN service; payload is requested by a separate APK UID included in the TUN. */
public final class Tun212Runner extends Instrumentation {
  int checks,connections; boolean checkReuse; ISingBoxEngine peer; ServiceConnection binding; Context context; Store store;
  MainActivity a; String[] destinations,originalDestinations; String only="";
  void check(boolean ok,String label){if(!ok)throw new AssertionError(label);checks++;Bundle b=new Bundle();b.putString("stream","PASS "+label+"\n");sendStatus(0,b);}
  public void onCreate(Bundle args){super.onCreate(args);only=args==null?"":args.getString("protocol","");checkReuse=args!=null&&args.getString("checkReuse","").equals("true");start();}
  String asset(String name)throws Exception{try(InputStream in=getContext().getAssets().open(name);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)out.write(b,0,n);return out.toString("UTF-8");}}
  String shell(String command)throws Exception{try(InputStream in=new ParcelFileDescriptor.AutoCloseInputStream(getUiAutomation().executeShellCommand(command));ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)out.write(b,0,n);return out.toString("UTF-8");}}
  void phase(String expected)throws Exception{long end=SystemClock.elapsedRealtime()+35000;while(SystemClock.elapsedRealtime()<end){if(NexoraVpnService.phase.equals(expected))return;if(!expected.equals("idle")&&NexoraVpnService.phase.equals("error"))throw new IOException("VPN "+NexoraVpnService.diagnostic);SystemClock.sleep(100);}throw new IOException("Expected "+expected+", actual "+NexoraVpnService.phase+" "+NexoraVpnService.diagnostic);}
  JSONObject rule(String inbound)throws Exception{return new JSONObject().put("inbound",new JSONArray().put(inbound)).put("ip_cidr",new JSONArray().put("93.184.216.34/32")).put("action","route").put("outbound","direct").put("override_address","127.0.0.1");}
  void server(JSONObject config)throws Exception{String error=peer.startEngine(config.toString());check(error.isEmpty(),"isolated local peer starts: "+error);}
  void payload(String label)throws Exception{
    String token="tun212-"+System.nanoTime();
    context.sendBroadcast(new Intent().setComponent(new ComponentName("ir.nexora.android.debug.test","ir.nexora.android.ui.TunTrafficReceiver")).putExtra("token",token).putExtra("url","http://93.184.216.34:"+(label.contains("reconnect")?19447:19445)+"/"));
    long end=SystemClock.elapsedRealtime()+12000;String log="";while(SystemClock.elapsedRealtime()<end){log=shell("logcat -d -s NexoraTun212:I '*:S'");if(log.contains(token+" PASS"))break;if(log.contains(token+" FAIL"))throw new IOException(label+" separate UID request failed: "+log);SystemClock.sleep(200);}
    check(log.contains(token+" PASS bytes=131092 nexora-real-tun-212"),label+" routes 128 KiB payload from separate application UID through actual Android TUN");
  }
  void connection(Profile profile,String label,boolean reconnect)throws Exception{
    if(only.equals("internal")&&!profile.usesSingBox())return;
    if(!only.isEmpty()&&!only.equals("internal")&&!only.equals(profile.protocol)&&!only.equalsIgnoreCase(label)&&!(only.equals("reality")&&profile.raw.contains("security=reality")))return;
    connections++;store.add(Collections.singletonList(profile));store.select(profile);
    runOnMainSync(()->context.startForegroundService(new Intent(context,NexoraVpnService.class)));phase("connected");
    check(!NexoraVpnService.proxyMode&&NexoraVpnService.connectedProfileId.equals(profile.id),label+" enters verified VPN mode");
    payload(label);
    if(profile.usesSingBox()){SystemClock.sleep(1500);check(NexoraVpnService.up>0&&NexoraVpnService.down>0,label+" reports actual traffic counters");}
    NotificationManager nm=context.getSystemService(NotificationManager.class);android.service.notification.StatusBarNotification found=null;for(android.service.notification.StatusBarNotification n:nm.getActiveNotifications())if(n.getId()==10)found=n;
    check(found!=null&&(found.getNotification().flags&Notification.FLAG_ONGOING_EVENT)!=0&&(found.getNotification().flags&Notification.FLAG_NO_CLEAR)!=0,label+" connection notification is ongoing and protected from clear-all");
    check(found.getNotification().actions.length==1&&found.getNotification().actions[0].title.toString().equals("قطع اتصال"),label+" notification provides Disconnect");
    nm.cancel(10);SystemClock.sleep(1500);boolean restored=false;for(android.service.notification.StatusBarNotification n:nm.getActiveNotifications())if(n.getId()==10)restored=true;
    check(restored,label+" removed notification is restored while connected");
    RemoteViews widget=ConnectionWidget.views(context);android.widget.FrameLayout parent=new android.widget.FrameLayout(context);final android.view.View[] view=new android.view.View[1];runOnMainSync(()->view[0]=widget.apply(context,parent));
    check(((TextView)view[0].findViewById(ir.nexora.android.R.id.widget_action)).getText().toString().equals("قطع اتصال"),label+" widget provides Disconnect while connected");
    found.getNotification().actions[0].actionIntent.send();phase("idle");check(!EngineRuntime.isRunning(),label+" notification disconnect releases engine and tunnel");
    if(reconnect){
      RemoteViews disconnected=ConnectionWidget.views(context);runOnMainSync(()->view[0]=disconnected.apply(context,parent));check(((TextView)view[0].findViewById(ir.nexora.android.R.id.widget_action)).getText().toString().equals("اتصال"),label+" disconnected widget provides Connect");
      runOnMainSync(()->view[0].findViewById(ir.nexora.android.R.id.widget_action).performClick());phase("connected");SystemClock.sleep(1000);payload(label+" widget reconnect");
      if(checkReuse&&profile.protocol.equals("openvpn")){SystemClock.sleep(70000);payload(label+" same destination after TCP expiry");}
      context.startService(new Intent(context,NexoraVpnService.class).setAction(NexoraVpnService.STOP));phase("idle");
    }
  }
  public void onStart(){Bundle result=new Bundle();try{
    context=getTargetContext();store=Store.get(context);store.prefs.edit().clear().putString("language","fa").putBoolean("batteryPromptShown",true).putBoolean("autoSubscriptions",false).putBoolean("disconnectConfirm",false).putString("connectionMode","tun").commit();
    synchronized(store){store.profiles.clear();store.groups.clear();}store.save();
    a=(MainActivity)startActivitySync(new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();
    check(VpnService.prepare(context)==null,"Android VPN permission granted for the test package");
    java.lang.reflect.Field field=ConnectivityProbe.class.getDeclaredField("ENDPOINTS");field.setAccessible(true);destinations=(String[])field.get(null);originalDestinations=destinations.clone();Arrays.fill(destinations,"http://93.184.216.34:19446/generate_204");
    CountDownLatch ready=new CountDownLatch(1);binding=new ServiceConnection(){public void onServiceConnected(ComponentName n,IBinder b){peer=ISingBoxEngine.Stub.asInterface(b);ready.countDown();}public void onServiceDisconnected(ComponentName n){peer=null;}};
    runOnMainSync(()->context.bindService(new Intent(context,SingBoxProbeService.class),binding,Context.BIND_AUTO_CREATE));check(ready.await(10,TimeUnit.SECONDS)&&peer!=null,"local peer bound in its own Go runtime process");
    JSONObject wgServer=new JSONObject().put("type","wireguard").put("tag","wg-server").put("address",new JSONArray().put("10.77.0.1/32")).put("private_key",Internal211Runner.WG_SERVER_KEY).put("listen_port",19182).put("peers",new JSONArray().put(new JSONObject().put("public_key",Internal211Runner.WG_PUBLIC).put("allowed_ips",new JSONArray().put("10.77.0.2/32"))));
    JSONObject base=new JSONObject().put("log",new JSONObject().put("level","debug")).put("outbounds",new JSONArray().put(new JSONObject().put("type","direct").put("tag","direct"))).put("route",new JSONObject().put("rules",new JSONArray().put(rule("wg-server"))).put("final","direct"));
    server(new JSONObject(base.toString()).put("endpoints",new JSONArray().put(wgServer)));
    Profile wg=ExternalProfiles.parseOrV2Ray("[Interface]\nPrivateKey = "+Internal211Runner.WG_KEY+"\nAddress = 10.77.0.2/32\n[Peer]\nPublicKey = "+Internal211Runner.WG_SERVER_PUBLIC+"\nEndpoint = 127.0.0.1:19182\nAllowedIPs = 0.0.0.0/0\nPersistentKeepalive = 1");wg.name="DE WireGuard";
    connection(wg,"WireGuard",true);peer.stopEngine();
    connection(ExternalProfiles.parseOrV2Ray("ssh://test:local-test-212@127.0.0.1:19522?host_key="+java.net.URLEncoder.encode(asset("ssh212.pub").trim(),"UTF-8").replace("+","%20")+"#DE"),"SSH",true);
    JSONObject vless=new JSONObject().put("type","vless").put("tag","reality-server").put("listen","127.0.0.1").put("listen_port",19184).put("users",new JSONArray().put(new JSONObject().put("uuid","11111111-1111-4111-8111-111111111111").put("flow","xtls-rprx-vision")))
      .put("tls",new JSONObject().put("enabled",true).put("server_name","nexora.test").put("reality",new JSONObject().put("enabled",true).put("private_key",Internal211Runner.WG_SERVER_KEY.replace("=","")).put("short_id",new JSONArray().put("aabbccdd")).put("handshake",new JSONObject().put("server","127.0.0.1").put("server_port",19444))));
    JSONObject reality=new JSONObject(base.toString());reality.getJSONObject("route").put("rules",new JSONArray().put(rule("reality-server")));server(reality.put("inbounds",new JSONArray().put(vless)));
    Profile p=LinkParser.parse("vless://11111111-1111-4111-8111-111111111111@127.0.0.1:19184?type=tcp&security=reality&sni=nexora.test&fp=chrome&pbk="+Internal211Runner.WG_SERVER_PUBLIC+"&sid=aabbccdd&flow=xtls-rprx-vision#DE%20GERMNAY");
    connection(p,"VLESS Reality Vision",true);
    peer.stopEngine();
    String uuid="11111111-1111-4111-8111-111111111111";
    for(String type:new String[]{"vless","vmess","shadowsocks","socks","http"}){
      JSONObject inbound=new JSONObject().put("type",type).put("tag","protocol-server").put("listen","127.0.0.1").put("listen_port",19185);
      Profile client;
      if(type.equals("vless")){inbound.put("users",new JSONArray().put(new JSONObject().put("uuid",uuid)));client=LinkParser.parse("vless://"+uuid+"@127.0.0.1:19185?security=none#DE");}
      else if(type.equals("vmess")){inbound.put("users",new JSONArray().put(new JSONObject().put("uuid",uuid)));client=LinkParser.parse("vmess://"+Base64Url.encode(new JSONObject().put("add","127.0.0.1").put("port",19185).put("id",uuid).put("aid",0).put("net","tcp").put("tls","").put("ps","DE VMess").toString().getBytes("UTF-8")));}
      else if(type.equals("shadowsocks")){inbound.put("method","aes-128-gcm").put("password","local-test-212");client=LinkParser.parse("ss://"+Base64Url.encode("aes-128-gcm:local-test-212".getBytes("UTF-8"))+"@127.0.0.1:19185#DE");}
      else {inbound.put("users",new JSONArray().put(new JSONObject().put("username","test").put("password","local-test-212")));client=ExternalProfiles.parseOrV2Ray((type.equals("socks")?"socks5":"http")+"://test:local-test-212@127.0.0.1:19185#DE");}
      JSONObject config=new JSONObject(base.toString()).put("inbounds",new JSONArray().put(inbound));config.getJSONObject("route").put("rules",new JSONArray().put(rule("protocol-server")));server(config);
      connection(client,type,true);peer.stopEngine();
    }
    String crt=asset("local212.crt"),key=asset("local212.key");
    for(String type:new String[]{"anytls","tuic","hysteria","hysteria2","https"}){
      JSONObject tls=new JSONObject().put("enabled",true).put("certificate",new JSONArray().put(crt)).put("key",new JSONArray().put(key));
      JSONObject inbound=new JSONObject().put("type",type.equals("https")?"http":type).put("tag","tls-server").put("listen","127.0.0.1").put("listen_port",19186).put("tls",tls);
      String uri;
      if(type.equals("tuic")){tls.put("alpn",new JSONArray().put("h3"));inbound.put("users",new JSONArray().put(new JSONObject().put("uuid",uuid).put("password","local-test-212")));uri="tuic://"+uuid+":local-test-212@127.0.0.1:19186?sni=nexora.test&alpn=h3";}
      else if(type.equals("hysteria")){tls.put("alpn",new JSONArray().put("hysteria"));inbound.put("up_mbps",10).put("down_mbps",50).put("users",new JSONArray().put(new JSONObject().put("auth_str","local-test-212")));uri="hysteria://local-test-212@127.0.0.1:19186?sni=nexora.test&alpn=hysteria";}
      else if(type.equals("hysteria2")){tls.put("alpn",new JSONArray().put("h3"));inbound.put("users",new JSONArray().put(new JSONObject().put("password","local-test-212")));uri="hy2://local-test-212@127.0.0.1:19186?sni=nexora.test";}
      else if(type.equals("anytls")){inbound.put("users",new JSONArray().put(new JSONObject().put("password","local-test-212")));uri="anytls://local-test-212@127.0.0.1:19186?sni=nexora.test";}
      else {inbound.put("users",new JSONArray().put(new JSONObject().put("username","test").put("password","local-test-212")));uri="https://test:local-test-212@127.0.0.1:19186?sni=nexora.test";}
      JSONObject config=new JSONObject(base.toString()).put("inbounds",new JSONArray().put(inbound));config.getJSONObject("route").put("rules",new JSONArray().put(rule("tls-server")));server(config);
      Profile parsed=ExternalProfiles.parseOrV2Ray(uri);
      JSONObject client;
      if(type.equals("hysteria2")){
        client=SingBoxConfigBuilder.build(ExternalProfiles.parseOrV2Ray("anytls://local-test-212@127.0.0.1:19186?sni=nexora.test"),store.prefs);
        client.getJSONArray("outbounds").getJSONObject(0).put("type","hysteria2");
      }else client=SingBoxConfigBuilder.build(parsed,store.prefs);
      // Trust only this fixture certificate; TLS verification remains enabled.
      client.getJSONArray("outbounds").getJSONObject(0).getJSONObject("tls").put("certificate",new JSONArray().put(crt));
      connection(ExternalProfiles.parseOrV2Ray(client.toString()),type,true);peer.stopEngine();
    }
    crt=asset("local211.crt");key=asset("local211.key");
    JSONObject ovpnServer=new JSONObject().put("type","openvpn-server").put("tag","ovpn-server").put("listen","127.0.0.1").put("listen_port",19183).put("network","udp").put("address",new JSONArray().put("10.78.0.1/24"))
      .put("users",new JSONArray().put(new JSONObject().put("username","nexora").put("password","local-test")))
      .put("tls",new JSONObject().put("certificate",new JSONArray().put(crt)).put("key",new JSONArray().put(key)).put("verify_client_certificate","none"));
    JSONObject ovpnConfig=new JSONObject(base.toString()).put("endpoints",new JSONArray().put(ovpnServer));ovpnConfig.getJSONObject("route").put("rules",new JSONArray().put(rule("ovpn-server")));server(ovpnConfig);
    Profile ovpn=ExternalProfiles.parseOrV2Ray("client\ndev tun\nproto udp\nremote 127.0.0.1 19183\nauth-user-pass\nremote-cert-tls server\n<ca>\n"+crt+"\n</ca>");store.prefs.edit().putString("openvpn-user:"+ovpn.id,"nexora").putString("openvpn-pass:"+ovpn.id,"local-test").commit();
    connection(ovpn,"OpenVPN TLS",true);
    check(connections>0,"selected protocol executed at least one VPN connection");
    result.putString("stream","PASS "+checks+" actual Android TUN, encrypted protocol, notification and widget checks\n");finish(Activity.RESULT_OK,result);
  }catch(Throwable e){result.putString("stream","FAIL "+android.util.Log.getStackTraceString(e));finish(Activity.RESULT_CANCELED,result);
  }finally{if(destinations!=null&&originalDestinations!=null)System.arraycopy(originalDestinations,0,destinations,0,destinations.length);try{context.startService(new Intent(context,NexoraVpnService.class).setAction(NexoraVpnService.STOP));if(peer!=null)peer.stopEngine();if(binding!=null)context.unbindService(binding);}catch(Exception ignored){}}}
}
