package ir.nexora.android.core;

import java.net.URI;
import java.util.*;
import org.json.*;

/** Standard wg-quick documents and wireguard:// share links, without executing scripts. */
public final class WireGuardConfig {
  private WireGuardConfig() {}
  public static boolean document(String text) {
    return text.matches("(?is).*\\[interface\\].*") && text.matches("(?is).*\\[peer\\].*");
  }
  public static String fromLink(String raw) throws Exception {
    URI uri=new URI(LinkParser.normalize(raw));
    Map<String,String> q=LinkParser.query(uri);
    String privateKey=LinkParser.decode(uri.getRawUserInfo()==null?"":uri.getRawUserInfo());
    String publicKey=q.getOrDefault("publickey",q.getOrDefault("public_key",""));
    String address=q.getOrDefault("address",q.getOrDefault("ip",""));
    String host=uri.getHost();int port=uri.getPort();LinkParser.checkPort(port);
    if(privateKey.isEmpty()||publicKey.isEmpty()||address.isEmpty()||host==null)throw new IllegalArgumentException("WIREGUARD_LINK_INCOMPLETE");
    for(String value:q.values())if(value.contains("\n")||value.contains("\r"))throw new IllegalArgumentException("WIREGUARD_LINK_INVALID");
    if(privateKey.contains("\n")||privateKey.contains("\r"))throw new IllegalArgumentException("WIREGUARD_LINK_INVALID");
    StringBuilder text=new StringBuilder("[Interface]\nPrivateKey = ").append(privateKey).append("\nAddress = ").append(address);
    if(q.containsKey("dns"))text.append("\nDNS = ").append(q.get("dns"));
    if(q.containsKey("mtu"))text.append("\nMTU = ").append(q.get("mtu"));
    text.append("\n[Peer]\nPublicKey = ").append(publicKey).append("\nEndpoint = ").append(host).append(':').append(port)
        .append("\nAllowedIPs = ").append(q.getOrDefault("allowedips","0.0.0.0/0, ::/0"));
    String psk=q.getOrDefault("presharedkey",q.getOrDefault("pre_shared_key",""));
    if(!psk.isEmpty())text.append("\nPresharedKey = ").append(psk);
    if(q.containsKey("keepalive"))text.append("\nPersistentKeepalive = ").append(q.get("keepalive"));
    return text.toString();
  }
  public static JSONObject endpoint(Profile profile) throws Exception {
    String text=profile.raw.matches("(?is)^(wireguard|wg)://.*")?fromLink(profile.raw):profile.raw;
    Map<String,String> iface=new LinkedHashMap<>(),current=null;
    List<Map<String,String>> peers=new ArrayList<>();
    for(String raw:text.split("\\r?\\n")){
      String line=raw.replaceFirst("\\s*[#;].*$","").trim();
      if(line.isEmpty())continue;
      if(line.equalsIgnoreCase("[Interface]")){current=iface;continue;}
      if(line.equalsIgnoreCase("[Peer]")){current=new LinkedHashMap<>();peers.add(current);continue;}
      if(line.startsWith("["))throw new IllegalArgumentException("WIREGUARD_SECTION_UNSUPPORTED");
      int equals=line.indexOf('=');if(current==null||equals<1)throw new IllegalArgumentException("WIREGUARD_DOCUMENT_INVALID");
      String key=line.substring(0,equals).trim().toLowerCase(Locale.ROOT),value=line.substring(equals+1).trim();
      if(Arrays.asList("address","dns","allowedips").contains(key)&&current.containsKey(key))value=current.get(key)+","+value;
      current.put(key,value);
    }
    if(peers.isEmpty())throw new IllegalArgumentException("WIREGUARD_PEER_REQUIRED");
    JSONObject endpoint=new JSONObject().put("type","wireguard").put("tag","wg-ep").put("system",false)
        .put("private_key",key(required(iface,"privatekey"))).put("address",prefixes(required(iface,"address"),true));
    int mtu=Integer.parseInt(iface.getOrDefault("mtu","1408"));if(mtu<576||mtu>65535)throw new IllegalArgumentException("WIREGUARD_MTU_INVALID");endpoint.put("mtu",mtu);
    JSONArray results=new JSONArray();
    for(Map<String,String> peer:peers){
      String endpointText=required(peer,"endpoint");
      int colon=endpointText.lastIndexOf(':');
      if(colon<=0)throw new IllegalArgumentException("WIREGUARD_ENDPOINT_INVALID");
      String host=endpointText.substring(0,colon).trim();
      if(host.startsWith("[")&&host.endsWith("]"))host=host.substring(1,host.length()-1);
      int port=Integer.parseInt(endpointText.substring(colon+1).trim());LinkParser.checkPort(port);
      JSONObject item=new JSONObject().put("address",host).put("port",port).put("public_key",key(required(peer,"publickey")))
          .put("allowed_ips",prefixes(required(peer,"allowedips"),false));
      if(peer.containsKey("presharedkey"))item.put("pre_shared_key",key(peer.get("presharedkey")));
      if(peer.containsKey("persistentkeepalive")){
        String raw=peer.get("persistentkeepalive");int keepalive=raw.equalsIgnoreCase("off")?0:Integer.parseInt(raw);
        if(keepalive<0||keepalive>65535)throw new IllegalArgumentException("WIREGUARD_KEEPALIVE_INVALID");item.put("persistent_keepalive_interval",keepalive);
      }
      results.put(item);
    }
    return endpoint.put("peers",results);
  }
  private static String required(Map<String,String> values,String field){String value=values.get(field);if(value==null||value.isEmpty())throw new IllegalArgumentException("WIREGUARD_"+field.toUpperCase(Locale.ROOT)+"_MISSING");return value;}
  private static String key(String value){
    // A Curve25519 key is 32 bytes (43 base64 characters plus padding).
    if(!value.matches("[A-Za-z0-9+/]{43}="))throw new IllegalArgumentException("WIREGUARD_KEY_INVALID");return value;
  }
  private static JSONArray prefixes(String text,boolean local){
    JSONArray result=new JSONArray();
    for(String value:text.split(",")){
      value=value.trim();if(value.isEmpty())continue;
      if(local&&!value.contains("/"))value+="/"+(value.contains(":")?128:32);
      if(!value.matches("[0-9A-Fa-f:.]+/[0-9]{1,3}"))throw new IllegalArgumentException("WIREGUARD_PREFIX_INVALID");
      String[] fields=value.split("/");int size=Integer.parseInt(fields[1]);
      if(size<0||size>(fields[0].contains(":")?128:32))throw new IllegalArgumentException("WIREGUARD_PREFIX_INVALID");
      result.put(value);
    }
    if(result.length()==0)throw new IllegalArgumentException("WIREGUARD_PREFIX_REQUIRED");return result;
  }
}
