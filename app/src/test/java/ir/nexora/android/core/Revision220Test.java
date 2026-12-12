package ir.nexora.android.core;
import org.junit.Test;
import static org.junit.Assert.*;
import org.json.JSONObject;

public class Revision220Test {
  private String label(String name){return CountryNames.profileLabel(new Profile("original",name,"trojan","example.invalid",443),true,false);}
  @Test public void preservesProviderTextAndOnlyTranslatesCountryAndBilling(){
    assertEquals("🇩🇪 آلمان 12 | Premium NEW TLS (ضریب 2.5) نیم بها",label("🇩🇪 Germany 12 | Premium NEW TLS (2.5) Half-price"));
    assertEquals("فنلاند 7 (ضریب 1.2) نیم بها",label("Finland 7 (1.2) half traffic"));
    assertEquals("ژاپن نیم بها",label("Japan نیم‌بها"));
    assertEquals("فرانسه ضریب 2.5",label("France x2.5"));
    assertEquals("فرانسه ضریب 2.5",label("France multiplier 2.5"));
    assertEquals("Provider v2.5 @DE_Free https://de.example/half-price",label("Provider v2.5 @DE_Free https://de.example/half-price"));
    assertEquals("77 GB ∞",label("77 GB ∞"));
  }
  @Test public void subscriptionNameNeverAppendsAnAliasOrUsesTheDomain()throws Exception{
    JSONObject g=new JSONObject().put("url","https://provider.example/secret").put("providerName","Provider").put("alias","اشتراک شخصی");
    assertEquals("Provider (اشتراک شخصی)",SubscriptionMetadata.displayName(g));
    g.put("alias","");assertEquals("Provider",SubscriptionMetadata.displayName(g));
    g.remove("providerName");assertEquals("اشتراک من",SubscriptionMetadata.displayName(g));
    g.put("providerName","provider.example");assertEquals("اشتراک من",SubscriptionMetadata.displayName(g));
  }
}
