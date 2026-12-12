package ir.nexora.android.core;

import java.net.HttpURLConnection;
import java.net.URLDecoder;
import java.util.*;
import java.util.regex.*;

/** Same account-name sources as the Windows client; never infer an account from its hostname. */
public final class SubscriptionNames {
  private SubscriptionNames() {}
  private static final Pattern ACCOUNT=Pattern.compile("(?iu)(?:^|[;\\s])(?:#\\s*)?(?:profile[-_ ]?title|subscription[-_ ]?(?:name|title)|account[-_ ]?name|username|user)\\s*[:=]\\s*([^;|\\r\\n]+)");
  public static String clean(String value){
    if(value==null||value.length()>1024||value.codePoints().anyMatch(Character::isISOControl))return "";
    String result=DisplayText.clean(value).replaceAll("^[\"']+|[\"']+$","").trim();
    if(result.length()>128||result.matches("(?iu)(?:subscription|subscribe|profile|default|اشتراک|اشتراک من)"))return "";
    return result;
  }
  public static String decode(String value){
    if(value==null||value.length()>1024||value.codePoints().anyMatch(Character::isISOControl))return "";
    String title=value.trim().replaceAll("^[\"']+|[\"']+$","");
    boolean encoded=title.regionMatches(true,0,"base64:",0,7);
    String candidate=encoded?title.substring(7).trim():title;
    try{
      String decoded=LinkParser.unbase64(candidate);
      if(!decoded.isEmpty()&&!decoded.contains("\uFFFD")&&decoded.codePoints().noneMatch(Character::isISOControl)&&decoded.codePoints().anyMatch(Character::isLetterOrDigit))return clean(decoded);
    }catch(Exception ignored){}
    return encoded?"":clean(title);
  }
  public static String fileName(String disposition){
    if(disposition==null)return "";
    Matcher m=Pattern.compile("(?i)(?:^|;)\\s*filename\\*\\s*=\\s*([^;]+)").matcher(disposition);
    if(m.find())try{
      String value=m.group(1).trim().replaceAll("^[\"']|[\"']$","");
      int first=value.indexOf('\''),second=first<0?-1:value.indexOf('\'',first+1);
      if(second>=0)value=value.substring(second+1);
      String name=decode(URLDecoder.decode(value.replace("+","%2B"),"UTF-8"));if(!name.isEmpty())return name;
    }catch(Exception ignored){}
    m=Pattern.compile("(?i)(?:^|;)\\s*filename\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^;]*))").matcher(disposition);
    return m.find()?decode(m.group(1)!=null?m.group(1):m.group(2)!=null?m.group(2):m.group(3)):"";
  }
  private static String account(String label){Matcher m=ACCOUNT.matcher(label);return m.find()?decode(m.group(1)):"";}
  public static String fromLabels(Iterable<String> labels){
    for(String label:labels){
      String found=account(label);if(!found.isEmpty())return found;
      String text=DisplayText.clean(label);
      Matcher m=Pattern.compile("(?:🧍|👤|🧑)(?:[\\x{1F3FB}-\\x{1F3FF}\\u200D\\uFE0F])*\\s*[:：]\\s*([^|]+)").matcher(text);
      if(m.find()){found=clean(m.group(1));if(!found.isEmpty())return found;}
      m=Pattern.compile("(?:🧍|👤|🧑)[^|]*\\|\\s*([^|]+)$").matcher(text);
      if(m.find()){found=clean(m.group(1));if(!found.isEmpty())return found;}
    }
    return "";
  }
  public static String resolve(HttpURLConnection response,String body,List<Profile> profiles){
    for(String header:new String[]{"profile-title","x-profile-title","x-subscription-name","x-subscription-title"}){
      String name=decode(response.getHeaderField(header));if(!name.isEmpty())return name;
    }
    String name=fileName(response.getHeaderField("Content-Disposition"));if(!name.isEmpty())return name;
    List<String> labels=new ArrayList<>();for(Profile p:profiles)labels.add(p.name);
    String metadata=body.trim();if(!metadata.contains("://"))try{metadata=LinkParser.unbase64(metadata);}catch(Exception ignored){}
    for(String line:metadata.split("[\\r\\n]+"))if(!line.contains("://"))labels.add(line);
    name=fromLabels(labels);if(!name.isEmpty())return name;
    name=account(Optional.ofNullable(response.getHeaderField("subscription-userinfo")).orElse(""));
    return name.isEmpty()?decode(SubscriptionMetadata.documentTitle(body)):name;
  }
}
