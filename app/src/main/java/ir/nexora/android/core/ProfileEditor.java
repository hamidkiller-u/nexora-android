package ir.nexora.android.core;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.JSONObject;

/** Lossless draft: edits never mutate the profile used by a running engine. */
public final class ProfileEditor {
  public String name, host, port, credential, password = "", cipher = "";
  public final String protocol;
  public final LinkedHashMap<String,String> parameters = new LinkedHashMap<>();
  private JSONObject vmess;
  private String uriPath = "";
  public final boolean structured;
  public ProfileEditor(Profile profile) throws Exception {
    name=profile.name;host=profile.host;port=String.valueOf(profile.port);protocol=profile.protocol;
    structured=!Arrays.asList("json","singbox-json","openvpn","wireguard").contains(protocol);
    if (!structured) return;
    if (protocol.equals("vmess")) {
      vmess=new JSONObject(LinkParser.unbase64(profile.raw.substring(8).split("#",2)[0]));
      credential=vmess.optString("id");
      for (String key:Arrays.asList("net","tls","host","path","sni","fp","alpn","type","scy","aid"))
        parameters.put(key,vmess.optString(key));
    } else {
      URI uri=new URI(LinkParser.normalize(profile.raw));
      credential=uri.getRawUserInfo()==null?"":LinkParser.decode(uri.getRawUserInfo());
      uriPath=uri.getRawPath()==null?"":uri.getRawPath();parameters.putAll(LinkParser.query(uri));
      if(protocol.equals("ss")) {
        String auth=credential.contains(":")?credential:LinkParser.unbase64(credential);
        String[] parts=auth.split(":",2);cipher=parts[0];password=parts[1];credential="";
      } else if(protocol.equals("tuic")||protocol.equals("ssh")) {
        String[] parts=credential.split(":",2);credential=parts[0];password=parts.length>1?parts[1]:"";
      }
    }
  }
  public String get(String key,String fallback) { return parameters.getOrDefault(key,fallback); }
  public String link() throws Exception {
    if(!structured)throw new IllegalStateException("Use the complete document editor");
    String server=host.trim();
    if(server.isEmpty()||server.matches(".*[\\s/@?#].*"))throw new IllegalArgumentException("HOST_INVALID");
    if(!protocol.equals("dnstt"))LinkParser.checkPort(number(port));
    if(protocol.equals("vmess")) {
      JSONObject result=new JSONObject(vmess.toString());
      result.put("ps",name).put("add",server).put("port",number(port)).put("id",credential.trim());
      for(Map.Entry<String,String> entry:parameters.entrySet())result.put(entry.getKey(),entry.getValue());
      return "vmess://"+Base64Url.encode(result.toString().getBytes(StandardCharsets.UTF_8)).replace('-','+').replace('_','/');
    }
    String auth=credential;
    if(protocol.equals("ss"))auth=Base64Url.encode((cipher+":"+password).getBytes(StandardCharsets.UTF_8));
    else if(protocol.equals("tuic")||protocol.equals("ssh"))auth=credential+":"+password;
    if(server.contains(":")&&!server.startsWith("["))server="["+server+"]";
    StringBuilder link=new StringBuilder(protocol+"://"+encode(auth)+"@"+server);
    if(!protocol.equals("dnstt"))link.append(':').append(number(port));
    link.append(uriPath);
    boolean first=true;
    for(Map.Entry<String,String> entry:parameters.entrySet()) {
      // Keep empty and unknown parameters too: blank transport/header options can be meaningful.
      link.append(first?'?':'&').append(encode(entry.getKey())).append('=').append(encode(entry.getValue()));first=false;
    }
    return link.append('#').append(encode(name)).toString();
  }
  public Profile profile() throws Exception {
    Profile next=ExternalProfiles.parseOrV2Ray(link());next.name=name;
    if(!next.external()&&!next.protocol.equals("json")&&!next.usesSingBox())LinkParser.outbound(next);
    return next;
  }
  private static int number(String value) {
    StringBuilder normalized=new StringBuilder();
    for(char ch:value.trim().toCharArray()){int digit=Character.digit(ch,10);normalized.append(digit>=0?(char)('0'+digit):ch);}
    return Integer.parseInt(normalized.toString());
  }
  private static String encode(String value)throws Exception {return URLEncoder.encode(value,"UTF-8").replace("+","%20");}
}
