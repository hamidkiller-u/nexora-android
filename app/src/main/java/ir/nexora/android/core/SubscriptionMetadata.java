package ir.nexora.android.core;

import java.net.URI;
import java.util.Locale;
import org.json.JSONObject;

/** Provider metadata is optional; an absent quota must not be shown as zero or unlimited. */
public final class SubscriptionMetadata {
  private SubscriptionMetadata() {}
  public static String title(String supplied,String header,String address) {
    String value=ImportText.clean(supplied);
    if(!value.isEmpty())return value;
    value=ImportText.clean(header);
    if(value.regionMatches(true,0,"base64:",0,7))try{value=LinkParser.unbase64(value.substring(7));}catch(Exception invalid){value="";}
    if(!value.isEmpty())return value;
    try{String host=new URI(address).getHost();if(host!=null&&!host.isEmpty())return host;}catch(Exception ignored){}
    return "اشتراک من";
  }
  public static void apply(JSONObject group,String header)throws Exception {
    if(header==null)return;
    for(String item:header.split(";")){
      String[] pair=item.trim().split("=",2);if(pair.length!=2)continue;
      String key=pair[0].trim().toLowerCase(Locale.ROOT);
      if(!java.util.Arrays.asList("upload","download","total","expire").contains(key))continue;
      try{long number=Long.parseLong(pair[1].trim());if(number>=0)group.put(key,number);}catch(NumberFormatException ignored){}
    }
  }
  public static long used(JSONObject group){
    if(group==null)return 0;
    long up=Math.max(0,group.optLong("upload")),down=Math.max(0,group.optLong("download"));
    return Long.MAX_VALUE-up<down?Long.MAX_VALUE:up+down;
  }
  public static boolean usageKnown(JSONObject group){return group!=null&&(group.has("upload")||group.has("download"));}
  public static String bytes(long number){
    double value=Math.max(0,number);String[] units={"B","KB","MB","GB","TB","PB","EB"};int unit=0;
    while(value>=1024&&unit<units.length-1){value/=1024;unit++;}
    return String.format(Locale.US,unit==0?"%.0f %s":"%.2f %s",value,units[unit]);
  }
  public static String volume(JSONObject group,boolean english){
    if(group==null)return english?"Personal profiles":"کانفیگ‌های شخصی";
    if(!group.has("total"))return (usageKnown(group)?bytes(used(group))+(english?" used · ":" مصرف‌شده · "):"")+(english?"Quota not provided":"حجم اعلام نشده");
    long total=Math.max(0,group.optLong("total"));
    String quota=total==0?(english?"Unlimited":"نامحدود"):bytes(total);
    return usageKnown(group)?"\u2066"+bytes(used(group))+"\u2069"+(english?" of ":" از ")+"\u2066"+quota+"\u2069":quota;
  }
  public static String expiry(JSONObject group,long nowSeconds,boolean english){
    if(group==null||!group.has("expire"))return english?"Expiry not provided":"انقضا اعلام نشده";
    long expire=group.optLong("expire");if(expire<=0)return english?"No expiry":"بدون تاریخ انقضا";
    if(expire<=nowSeconds)return english?"Expired":"منقضی شده";
    long seconds=expire-nowSeconds,days=seconds/86400+(seconds%86400==0?0:1);
    return days+(english?(days==1?" day left":" days left"):" روز مانده");
  }
}
