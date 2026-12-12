package ir.nexora.android.core;
import org.junit.Test;import org.json.JSONObject;import static org.junit.Assert.*;
public class Subscription219Test {
 @Test public void providerAndAliasStaySeparate()throws Exception{JSONObject g=new JSONObject().put("url","https://example.com/sub").put("providerName","Provider 8").put("alias","گوگولی");assertEquals("Provider 8 (گوگولی)",SubscriptionMetadata.displayName(g));g.put("alias","");assertEquals("Provider 8",SubscriptionMetadata.displayName(g));}
 @Test public void oldPlaceholderIsNotAnAlias()throws Exception{JSONObject g=new JSONObject().put("url","https://example.com/sub").put("name","اشتراک من").put("customName",true);assertEquals("اشتراک من",SubscriptionMetadata.displayName(g));}
}
