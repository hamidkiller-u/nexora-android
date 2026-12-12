package ir.nexora.android.ui;
import android.app.*;import android.content.*;import android.os.*;import android.view.*;import android.widget.*;
import ir.nexora.android.core.*;import java.util.*;import org.json.JSONObject;
public final class Translation222Runner extends Instrumentation {
  MainActivity a;Store store;Profile original;Map<String,?> saved;int checks;
  public void onCreate(Bundle b){super.onCreate(b);start();}
  void log(String value){Bundle b=new Bundle();b.putString("stream",value+"\n");sendStatus(0,b);}
  void check(boolean value,String text){if(!value)throw new AssertionError(text);checks++;log("PASS "+text);}
  Object field(String name)throws Exception{java.lang.reflect.Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(a);}
  public void onStart(){Bundle result=new Bundle();try{
    Context c=getTargetContext();store=Store.get(c);original=store.selected();saved=store.prefs.getAll();
    store.prefs.edit().putString("language","fa").putBoolean("translateNames",true).putBoolean("autoSubscriptions",false).putBoolean("batteryPromptShown",true).putBoolean("widgetSetup214",true).commit();
    JSONObject target=null;for(JSONObject g:new ArrayList<>(store.groups))if(SubscriptionMetadata.providerName(g).equalsIgnoreCase("0ambuh"))target=g;
    check(target!=null,"requested subscription 0ambuh is present");final JSONObject group=target;
    a=(MainActivity)startActivitySync(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    runOnMainSync(()->{a.chooseSubscription(group.optString("id"));a.pageForTest("servers");});
    ServerListAdapter adapter=(ServerListAdapter)field("serverAdapter");check(adapter.getCount()>0,"actual subscription server rows loaded");int countries=0;
    for(Profile p:adapter.profiles){
      String fa=CountryNames.profileLabel(p,true,false),en=CountryNames.profileLabel(p,true,true),code=CountryNames.country(p.name);
      log("LABEL "+p.name+" => "+fa+" | "+en+" country="+code);
      check(p.name.equals(CountryNames.profileLabel(p,false,false)),"translation off keeps original label");
      if(CountryNames.metadataLabel(p.name))continue;
      check(!code.isEmpty(),"country detected for provider server");countries++;
      check(fa.contains(CountryNames.countryName(code,false)),"Persian profile title contains its country");
      check(en.contains(CountryNames.countryName(code,true)),"English profile title contains its country");
      check(!fa.codePoints().anyMatch(cp->cp>=0x1F150&&cp<=0x1F189),"decorated Latin letters translated");
    }
    check(countries>0,"all server country rows inspected");
    runOnMainSync(()->{for(int i=0;i<adapter.getCount();i++){
      Profile p=adapter.profiles.get(i);ServerListAdapter.Card row=(ServerListAdapter.Card)adapter.getView(i,null,null);
      check(row.title.getText().toString().equals(CountryNames.withoutFlags(CountryNames.profileLabel(p,true,false))),"actual card title matches translation");
      if(!CountryNames.metadataLabel(p.name))check(row.flag.getText().toString().equals(CountryNames.flag(p.name)),"actual card flag matches country");
    }});
    Object before=field("serverAdapter");runOnMainSync(()->{for(int i=0;i<300;i++)a.selectServer(adapter.profiles.get(i%adapter.getCount()));});
    check(field("serverAdapter")==before,"repeated selections preserve loaded list");
    result.putString("stream","PASS "+checks+" translation and card checks\n");
  }catch(Throwable failure){log("FAIL "+android.util.Log.getStackTraceString(failure));result.putString("stream","FAIL "+failure);}
  finally{try{if(saved!=null){android.content.SharedPreferences.Editor e=store.prefs.edit();for(String key:new String[]{"language","translateNames","autoSubscriptions","batteryPromptShown","widgetSetup214"}){Object value=saved.get(key);if(value==null)e.remove(key);else if(value instanceof Boolean)e.putBoolean(key,(Boolean)value);else e.putString(key,(String)value);}e.commit();}if(original!=null)store.select(original);if(a!=null)runOnMainSync(()->a.pageForTest("servers"));}catch(Exception ignored){}}
  finish(result.getString("stream","").startsWith("PASS")?Activity.RESULT_OK:Activity.RESULT_CANCELED,result);}
}
