package ir.nexora.android.core;

import android.content.SharedPreferences;
import java.util.*;
import java.util.regex.*;
import org.json.*;

/** Converts standard TLS-mode .ovpn profiles to the bundled sing-box OpenVPN endpoint. */
public final class OpenVpnConfigBuilder {
  private static final Pattern INLINE = Pattern.compile("(?is)<(ca|cert|key|tls-auth|tls-crypt|tls-crypt-v2)>\\s*(.*?)\\s*</\\1>");
  private OpenVpnConfigBuilder() {}

  public static boolean needsCredentials(Profile profile) {
    return directives(profile.raw).containsKey("auth-user-pass");
  }

  public static JSONObject build(Profile profile, SharedPreferences prefs) throws Exception {
    Map<String,List<String>> options = directives(profile.raw);
    Map<String,String> inline = inline(profile.raw);
    List<String> remotes = options.get("remote");
    if (remotes == null || remotes.isEmpty()) throw new IllegalArgumentException("OPENVPN_REMOTE_MISSING");
    JSONArray servers = new JSONArray();
    for (String remote : remotes) {
      List<String> values = words(remote);
      if (values.isEmpty() || values.size() > 3) throw new IllegalArgumentException("OPENVPN_REMOTE_INVALID");
      String host = values.get(0), port = values.size() > 1 ? values.get(1) : "1194";
      LinkParser.checkPort(Integer.parseInt(port));
      String transport = values.size() > 2 ? values.get(2) : first(options, "proto", "udp");
      transport = transport.toLowerCase(Locale.ROOT);
      String network;
      if (transport.startsWith("tcp")) network = "tcp";
      else if (transport.startsWith("udp")) network = "udp";
      else throw new IllegalArgumentException("OPENVPN_TRANSPORT_UNSUPPORTED");
      servers.put(new JSONObject().put("server", host).put("server_port", Integer.parseInt(port)).put("network", network));
    }

    JSONObject tls = new JSONObject().put("remote_certificate_tls", "server");
    String ca = inline.get("ca");
    List<String> fingerprints = options.get("peer-fingerprint");
    if (ca != null) tls.put("certificate", new JSONArray().put(ca));
    else if (fingerprints != null && !fingerprints.isEmpty()) {
      JSONArray values = new JSONArray();
      for (String fingerprint : fingerprints) {
        String normalized = fingerprint.replace(":", "").trim().toLowerCase(Locale.ROOT);
        if (!normalized.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("OPENVPN_FINGERPRINT_INVALID");
        values.put(normalized);
      }
      tls.put("peer_fingerprint", values);
    } else if (has(options,"ca") || has(options,"capath") || has(options,"pkcs12")) {
      throw new IllegalArgumentException("OPENVPN_EXTERNAL_CERTIFICATE_FILE_UNSUPPORTED");
    } else throw new IllegalArgumentException("OPENVPN_CA_REQUIRED");

    String verifyName = first(options,"verify-x509-name", "");
    if (!verifyName.isEmpty()) {
      List<String> fields = words(verifyName);
      tls.put("server_name", fields.get(0));
      if (fields.size() > 1 && Arrays.asList("subject","name","name-prefix").contains(fields.get(1))) tls.put("server_name_type", fields.get(1));
    }
    if (has(options,"remote-cert-tls") && !first(options,"remote-cert-tls","").equalsIgnoreCase("server")) throw new IllegalArgumentException("OPENVPN_CERT_PURPOSE_UNSUPPORTED");
    if (has(options,"remote-cert-ku")) tls.put("remote_certificate_ku", new JSONArray(words(String.join(" ",options.get("remote-cert-ku")))));
    if (has(options,"tls-version-min")) tls.put("version_min", first(options,"tls-version-min","1.2"));
    if (has(options,"tls-version-max")) tls.put("version_max", first(options,"tls-version-max",""));
    String clientCert = inline.get("cert"), clientKey = inline.get("key");
    if ((clientCert == null) != (clientKey == null)) throw new IllegalArgumentException("OPENVPN_CLIENT_CERTIFICATE_PAIR_REQUIRED");
    if (clientCert != null) tls.put("client_certificate",new JSONArray().put(clientCert)).put("client_key",new JSONArray().put(clientKey));
    if (has(options,"cert") || has(options,"key")) {
      if (clientCert == null) throw new IllegalArgumentException("OPENVPN_EXTERNAL_CLIENT_KEY_UNSUPPORTED");
    }
    String wrappedKey = inline.get("tls-auth");
    String wrapType = "tls_auth";
    if (inline.containsKey("tls-crypt-v2")) { wrappedKey=inline.get("tls-crypt-v2"); wrapType="tls_crypt_v2"; }
    else if (inline.containsKey("tls-crypt")) { wrappedKey=inline.get("tls-crypt"); wrapType="tls_crypt"; }
    String wrapDirective = first(options,"tls-auth",first(options,"tls-crypt",first(options,"tls-crypt-v2","")));
    if (!wrapDirective.isEmpty() && wrappedKey == null) throw new IllegalArgumentException("OPENVPN_EXTERNAL_CONTROL_KEY_UNSUPPORTED");
    if (wrappedKey != null) {
      JSONObject control = new JSONObject().put("type",wrapType).put("key",new JSONArray().put(wrappedKey));
      String direction = first(options,"key-direction","");
      List<String> args = words(wrapDirective);
      if (args.size() > 1) direction=args.get(1);
      if (wrapType.equals("tls_auth") && !direction.isEmpty()) {
        if (!direction.equals("0") && !direction.equals("1")) throw new IllegalArgumentException("OPENVPN_KEY_DIRECTION_INVALID");
        control.put("direction",direction.equals("1")?"client":"server");
      }
      tls.put("control_wrap", control);
    }

    JSONObject endpoint = new JSONObject().put("type","openvpn-client").put("tag","ovpn-ep")
        .put("mode","tls").put("network",servers.getJSONObject(0).getString("network"))
        .put("servers",servers).put("tls",tls).put("redirect_gateway",true).put("mtu",Integer.parseInt(first(options,"tun-mtu","1500")));
    if (has(options,"auth-user-pass")) {
      String username=prefs.getString("openvpn-user:"+profile.id,"");
      String password=prefs.getString("openvpn-pass:"+profile.id,"");
      if (username.isEmpty() || password.isEmpty()) throw new IllegalArgumentException("OPENVPN_CREDENTIALS_REQUIRED");
      endpoint.put("username",username).put("password",password);
    }
    if (has(options,"auth")) endpoint.put("auth",first(options,"auth","SHA1"));
    if (has(options,"data-ciphers")) endpoint.put("data_ciphers",new JSONArray(Arrays.asList(first(options,"data-ciphers","").split("[:,]"))));
    if (has(options,"cipher")) endpoint.put("data_ciphers_fallback",first(options,"cipher",""));
    if (has(options,"compress")) endpoint.put("compression",first(options,"compress",""));
    if (has(options,"comp-lzo")) endpoint.put("compression_lzo",first(options,"comp-lzo",""));
    if (has(options,"mssfix")) {
      String mss=first(options,"mssfix","").split("\\s+")[0];
      if (!mss.isEmpty()) endpoint.put("mss_fix",Integer.parseInt(mss));
    }

    JSONArray rules=new JSONArray().put(new JSONObject().put("port",53).put("action","hijack-dns"));
    JSONArray bypass=new JSONArray();
    for(String value:prefs.getString("bypass","").split("[\\n,]")) {
      String domain=value.trim().replaceFirst("^domain:",""); if(!domain.isEmpty()) bypass.put(domain);
    }
    if(bypass.length()>0)rules.put(new JSONObject().put("domain_suffix",bypass).put("outbound","direct"));
    JSONObject dnsServer=new JSONObject().put("type","udp").put("tag","remote").put("server",prefs.getString("dns","1.1.1.1")).put("detour","ovpn-ep");
    JSONObject config=new JSONObject().put("endpoints",new JSONArray().put(endpoint))
        .put("inbounds",new JSONArray().put(new JSONObject().put("type","socks").put("tag","socks-in").put("listen","127.0.0.1").put("listen_port",prefs.getInt("socksPort",ConfigBuilder.SOCKS_PORT))))
        .put("outbounds",new JSONArray().put(new JSONObject().put("type","direct").put("tag","direct")))
        .put("dns",new JSONObject().put("servers",new JSONArray().put(new JSONObject().put("type","udp").put("tag","bootstrap").put("server",prefs.getString("dns","1.1.1.1"))).put(dnsServer)).put("final","remote"))
        .put("route",new JSONObject().put("rules",rules).put("final","ovpn-ep").put("default_domain_resolver","bootstrap").put("auto_detect_interface",false));
    return config;
  }

  private static boolean has(Map<String,List<String>> options,String key){return options.containsKey(key);}
  private static String first(Map<String,List<String>> options,String key,String fallback){List<String> values=options.get(key);return values==null||values.isEmpty()?fallback:values.get(0);}
  private static Map<String,String> inline(String input){Map<String,String> values=new HashMap<>();Matcher matcher=INLINE.matcher(input);while(matcher.find())values.put(matcher.group(1).toLowerCase(Locale.ROOT),matcher.group(2).trim()+"\n");return values;}
  private static Map<String,List<String>> directives(String input){
    String source=INLINE.matcher(input).replaceAll(" "); Map<String,List<String>> result=new LinkedHashMap<>();
    for(String line:source.split("\\r?\\n")){
      String text=line.trim(); if(text.isEmpty()||text.startsWith("#")||text.startsWith(";"))continue;
      List<String> parts=words(text); if(parts.isEmpty())continue;
      String key=parts.remove(0).toLowerCase(Locale.ROOT);
      result.computeIfAbsent(key,k->new ArrayList<>()).add(String.join(" ",parts));
    }
    return result;
  }
  private static List<String> words(String line){
    List<String> result=new ArrayList<>();Matcher matcher=Pattern.compile("(?:\\\"((?:\\\\.|[^\\\"])*)\\\"|'((?:\\\\.|[^'])*)'|(\\S+))").matcher(line);
    while(matcher.find()){String value=matcher.group(1)!=null?matcher.group(1):matcher.group(2)!=null?matcher.group(2):matcher.group(3);result.add(value.replace("\\\\\"","\"").replace("\\\\'","'").replace("\\\\\\\\","\\\\"));}
    return result;
  }
}
