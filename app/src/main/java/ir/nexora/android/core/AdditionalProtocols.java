package ir.nexora.android.core;

import java.net.URI;
import java.util.*;
import org.json.*;

/** URI formats executed by the bundled sing-box runtime rather than an external application. */
public final class AdditionalProtocols {
  private AdditionalProtocols(){}
  public static boolean authenticatedHttpProxy(String raw){
    try{URI uri=new URI(LinkParser.normalize(raw));return ("http".equalsIgnoreCase(uri.getScheme())||"https".equalsIgnoreCase(uri.getScheme()))&&uri.getRawUserInfo()!=null;}catch(Exception invalid){return false;}
  }
  public static boolean supports(String scheme){return Arrays.asList("anytls","hysteria","socks","socks5","socks4","http","https").contains(scheme);}
  public static Profile parse(String raw)throws Exception{
    URI uri=new URI(LinkParser.normalize(raw));String type=uri.getScheme().toLowerCase(Locale.ROOT);
    if(!supports(type)||uri.getHost()==null)throw new IllegalArgumentException("PROFILE_URI_INVALID");
    int port=uri.getPort();if(port<0)port=type.equals("https")?443:type.equals("http")?80:type.startsWith("socks")?1080:443;LinkParser.checkPort(port);
    String auth=uri.getRawUserInfo()==null?"":LinkParser.decode(uri.getRawUserInfo());
    if(Arrays.asList("anytls","hysteria").contains(type)&&auth.isEmpty()&&!LinkParser.query(uri).containsKey("auth"))throw new IllegalArgumentException("PROFILE_AUTH_REQUIRED");
    String title=uri.getRawFragment()==null?"":ImportText.clean(LinkParser.decode(uri.getRawFragment()));
    return new Profile(raw,title.isEmpty()?uri.getHost():title,type,uri.getHost(),port);
  }
  public static JSONObject outbound(Profile p)throws Exception{
    URI uri=new URI(LinkParser.normalize(p.raw));Map<String,String> q=LinkParser.query(uri);
    String auth=uri.getRawUserInfo()==null?"":LinkParser.decode(uri.getRawUserInfo());
    String type=p.protocol.startsWith("socks")?"socks":p.protocol.equals("https")?"http":p.protocol;
    JSONObject out=new JSONObject().put("type",type).put("tag","proxy").put("server",p.host).put("server_port",p.port);
    if(type.equals("socks")||type.equals("http")){
      if(!auth.isEmpty()){String[] parts=auth.split(":",2);out.put("username",parts[0]);if(parts.length>1)out.put("password",parts[1]);}
      if(type.equals("socks"))out.put("version",p.protocol.equals("socks4")?"4":"5");
    }else if(type.equals("anytls"))out.put("password",auth.isEmpty()?q.getOrDefault("auth",""):auth);
    else if(type.equals("hysteria")){
      out.put("auth_str",q.getOrDefault("auth",auth));
      out.put("up_mbps",Integer.parseInt(q.getOrDefault("upmbps",q.getOrDefault("up","10"))));
      out.put("down_mbps",Integer.parseInt(q.getOrDefault("downmbps",q.getOrDefault("down","50"))));
      if(q.containsKey("obfsParam"))out.put("obfs",q.get("obfsParam"));
    }
    if(type.equals("anytls")||type.equals("hysteria")||p.protocol.equals("https")){
      if(q.getOrDefault("insecure",q.getOrDefault("allowInsecure","0")).matches("(?i)1|true"))throw new IllegalArgumentException("TLS_INSECURE_UNSUPPORTED");
      JSONObject tls=new JSONObject().put("enabled",true).put("server_name",q.getOrDefault("sni",q.getOrDefault("peer",p.host)));
      if(q.containsKey("alpn"))tls.put("alpn",new JSONArray(Arrays.asList(q.get("alpn").split(","))));
      out.put("tls",tls);
    }
    return out;
  }
}
