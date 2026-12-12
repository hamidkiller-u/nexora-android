package ir.nexora.android.core;

import java.util.*;
import org.json.*;

/** One Xray instance with isolated inbound routing for every profile in a batch. */
public final class BatchProbeConfig {
  private BatchProbeConfig() {}
  public static JSONObject build(List<Profile> profiles,List<Integer> ports)throws Exception {
    if(profiles.size()!=ports.size()||profiles.isEmpty()||profiles.size()>32)throw new IllegalArgumentException("BATCH_SIZE");
    JSONObject root=new JSONObject().put("log",new JSONObject().put("loglevel","none"));
    JSONArray inbounds=new JSONArray(),outbounds=new JSONArray(),rules=new JSONArray();
    for(int i=0;i<profiles.size();i++){
      Profile p=profiles.get(i);if(p.usesSingBox()||p.protocol.equals("dnstt"))throw new IllegalArgumentException("BATCH_ENGINE");
      String prefix="probe-"+i+"-",in=prefix+"in";
      JSONObject config=ConfigBuilder.build(p,false,false,"1.1.1.1","",false);
      JSONArray outs=config.getJSONArray("outbounds");Map<String,String> tags=new HashMap<>();
      for(int j=0;j<outs.length();j++){JSONObject o=outs.getJSONObject(j);String tag=o.optString("tag","out-"+j);tags.put(tag,prefix+tag);o.put("tag",prefix+tag);}
      for(int j=0;j<outs.length();j++){
        JSONObject o=outs.getJSONObject(j);JSONObject proxy=o.optJSONObject("proxySettings");if(proxy!=null&&tags.containsKey(proxy.optString("tag")))proxy.put("tag",tags.get(proxy.optString("tag")));
        JSONObject stream=o.optJSONObject("streamSettings"),sock=stream==null?null:stream.optJSONObject("sockopt");if(sock!=null&&tags.containsKey(sock.optString("dialerProxy")))sock.put("dialerProxy",tags.get(sock.optString("dialerProxy")));
        outbounds.put(o);
      }
      inbounds.put(new JSONObject().put("tag",in).put("listen","127.0.0.1").put("port",ports.get(i)).put("protocol","http"));
      // Test the profile's real outbound. Provider direct/block rules cannot manufacture a success.
      String target=outs.getJSONObject(0).getString("tag");
      rules.put(new JSONObject().put("type","field").put("inboundTag",new JSONArray().put(in)).put("outboundTag",target));
    }
    return root.put("inbounds",inbounds).put("outbounds",outbounds).put("dns",new JSONObject().put("servers",new JSONArray().put("1.1.1.1")))
      .put("routing",new JSONObject().put("domainStrategy","AsIs").put("rules",rules));
  }
}
