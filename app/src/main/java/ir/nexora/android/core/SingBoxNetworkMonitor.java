package ir.nexora.android.core;

import android.content.Context;
import android.net.*;
import io.nekohasekai.libbox.*;
import java.util.*;

/** Android supplies network availability to libbox; a missing callback pauses UDP engines. */
final class SingBoxNetworkMonitor {
  private final ConnectivityManager manager;
  private ConnectivityManager.NetworkCallback callback;
  private InterfaceUpdateListener listener;
  SingBoxNetworkMonitor(Context context){manager=context.getSystemService(ConnectivityManager.class);}
  synchronized void start(InterfaceUpdateListener next){
    close();listener=next;
    callback=new ConnectivityManager.NetworkCallback(){
      public void onAvailable(Network n){update();}
      public void onLost(Network n){update();}
      public void onCapabilitiesChanged(Network n,NetworkCapabilities c){update();}
      public void onLinkPropertiesChanged(Network n,LinkProperties p){update();}
    };
    manager.registerNetworkCallback(new NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build(),callback);
    update();
  }
  private synchronized void update(){
    if(listener==null)return;
    Network chosen=manager.getActiveNetwork();NetworkCapabilities capabilities=chosen==null?null:manager.getNetworkCapabilities(chosen);
    if(capabilities==null||capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)){
      chosen=null;for(Network n:manager.getAllNetworks()){NetworkCapabilities c=manager.getNetworkCapabilities(n);if(c!=null&&c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)&&c.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)){chosen=n;if(c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))break;}}
    }
    try{
      LinkProperties link=chosen==null?null:manager.getLinkProperties(chosen);String name=link==null?null:link.getInterfaceName();
      java.net.NetworkInterface network=name==null?null:java.net.NetworkInterface.getByName(name);
      NetworkCapabilities c=chosen==null?null:manager.getNetworkCapabilities(chosen);
      listener.updateDefaultInterface(network==null?"":name,network==null?-1:network.getIndex(),c!=null&&!c.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),false);
    }catch(java.net.SocketException unavailable){listener.updateDefaultInterface("",-1,false,false);}
  }
  synchronized void close(){if(callback!=null){try{manager.unregisterNetworkCallback(callback);}catch(IllegalArgumentException ignored){}callback=null;}listener=null;}
  static StringIterator strings(List<String> values){return new StringIterator(){int at;public boolean hasNext(){return at<values.size();}public String next(){return values.get(at++);}public int len(){return values.size()-at;}};}
  NetworkInterfaceIterator interfaces()throws java.net.SocketException{
    List<io.nekohasekai.libbox.NetworkInterface> result=new ArrayList<>();
    for(java.net.NetworkInterface item:Collections.list(java.net.NetworkInterface.getNetworkInterfaces())){
      if(!item.isUp())continue;
      io.nekohasekai.libbox.NetworkInterface entry=new io.nekohasekai.libbox.NetworkInterface();entry.setName(item.getName());entry.setIndex(item.getIndex());entry.setMTU(item.getMTU());
      entry.setFlags(1|64|(item.isLoopback()?8:0)|(item.isPointToPoint()?16:0)|(item.supportsMulticast()?4096:0));
      List<String> addresses=new ArrayList<>(),dns=new ArrayList<>(),gateways=new ArrayList<>();
      for(java.net.InterfaceAddress address:item.getInterfaceAddresses())addresses.add(address.getAddress().getHostAddress().split("%",2)[0]+"/"+address.getNetworkPrefixLength());
      for(Network n:manager.getAllNetworks()){
        LinkProperties link=manager.getLinkProperties(n);if(link==null||!item.getName().equals(link.getInterfaceName()))continue;
        for(java.net.InetAddress address:link.getDnsServers())dns.add(address.getHostAddress().split("%",2)[0]);
        for(RouteInfo route:link.getRoutes()){java.net.InetAddress gateway=route.getGateway();if(gateway!=null&&!gateway.isAnyLocalAddress())gateways.add(gateway.getHostAddress().split("%",2)[0]);}
        NetworkCapabilities c=manager.getNetworkCapabilities(n);if(c!=null){entry.setType(c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)?0:c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)?1:c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)?2:3);entry.setMetered(!c.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED));}
      }
      entry.setAddresses(strings(addresses));entry.setDNSServer(strings(dns));entry.setGateway(strings(gateways));result.add(entry);
    }
    return new NetworkInterfaceIterator(){int at;public boolean hasNext(){return at<result.size();}public io.nekohasekai.libbox.NetworkInterface next(){return result.get(at++);}};
  }
}
