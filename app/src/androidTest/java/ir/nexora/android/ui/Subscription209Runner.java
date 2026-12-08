package ir.nexora.android.ui;
import android.app.*;import android.content.*;import android.os.*;import android.view.*;import android.widget.*;
import ir.nexora.android.core.*;import java.util.*;import org.json.*;
public final class Subscription209Runner extends Instrumentation {
 MainActivity a;Store store;int checks;
 public void onCreate(Bundle b){super.onCreate(b);start();}
 void check(boolean v,String label)throws Exception{if(!v)throw new Exception(label);checks++;Bundle b=new Bundle();b.putString("stream","PASS "+label+"\n");sendStatus(0,b);}
 JSONObject group(){synchronized(store){for(JSONObject g:store.groups)if(g.optString("id").equals("sub-test"))return g;}return null;}
 void fields(View v,List<EditText> items){if(v instanceof EditText)items.add((EditText)v);if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++)fields(((ViewGroup)v).getChildAt(i),items);}
 String clip(){return getTargetContext().getSystemService(ClipboardManager.class).getPrimaryClip().getItemAt(0).getText().toString();}
 public void onStart(){Bundle result=new Bundle();try{
  store=Store.get(getTargetContext());store.prefs.edit().putString("language","en").putBoolean("autoSubscriptions",false).putBoolean("connectOnOpen",false).commit();
  synchronized(store){store.profiles.clear();store.groups.clear();}
  String url="https://example.invalid/Sub?token=MiXeD",next="https://example.invalid/Edited?token=NewCase";
  JSONObject original=new JSONObject().put("id","sub-test").put("name","My source").put("url",url).put("updated",123);
  Profile p=LinkParser.parse("trojan://SynthetiC@example.invalid:443?security=tls#DE");store.replaceGroup(original,Collections.singletonList(p));store.select(p);
  a=(MainActivity)startActivitySync(new Intent(getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();SystemClock.sleep(350);
  AlertDialog[] menu={null};runOnMainSync(()->{menu[0]=a.profileOptions(p);menu[0].getListView().performItemClick(null,3,3);});waitForIdleSync();
  check(clip().equals(p.raw),"Copy configuration menu copies exact raw text");
  runOnMainSync(()->{menu[0]=a.groupActions(group());menu[0].getListView().performItemClick(null,2,2);});waitForIdleSync();check(clip().equals(url),"Copy subscription URL preserves case and token");
  runOnMainSync(()->menu[0]=a.editSubscription(group()));waitForIdleSync();List<EditText> inputs=new ArrayList<>();fields(menu[0].getWindow().getDecorView(),inputs);
  check(inputs.size()==2&&inputs.get(1).getText().toString().equals(url),"Editor displays name and original URL");
  runOnMainSync(()->{inputs.get(1).setText("invalid");menu[0].getButton(-1).performClick();});waitForIdleSync();check(menu[0].isShowing()&&inputs.get(1).getError()!=null,"Invalid URL rejected without closing editor");
  runOnMainSync(()->{inputs.get(0).setText("Renamed source");inputs.get(1).setText(next);menu[0].getButton(-1).performClick();});
  long end=SystemClock.elapsedRealtime()+8000;while(menu[0].isShowing()&&SystemClock.elapsedRealtime()<end)SystemClock.sleep(50);waitForIdleSync();
  check(!menu[0].isShowing()&&group().optString("url").equals(next)&&group().optString("name").equals("Renamed source"),"Editor saves both name and URL");
  check(store.snapshot().size()==1&&store.selected().id.equals(p.id)&&group().optLong("updated")==0,"Edit retains cached profiles and selection");
  check(!store.finishRefresh(new JSONObject(original.toString()),Collections.emptyList(),"sub-test",url),"Stale refresh cannot overwrite edited URL");
  runOnMainSync(()->a.copyGroupConfigs(group()));waitForIdleSync();check(clip().equals(p.raw),"Copy all group configurations preserves raw text");
  JSONObject incoming=new JSONObject(group().toString()).put("name","old name");
  check(store.finishRefresh(incoming,Collections.singletonList(p),"sub-test",next)&&group().optString("name").equals("Renamed source"),"Refresh preserves edited name");
  runOnMainSync(()->a.deleteGroup(group()));end=SystemClock.elapsedRealtime()+8000;while(group()!=null&&SystemClock.elapsedRealtime()<end)SystemClock.sleep(50);
  check(group()==null&&store.snapshot().isEmpty(),"Delete removes subscription and its profiles");
  check(!store.finishRefresh(incoming,Collections.singletonList(p),"sub-test",next),"Late refresh cannot restore deleted subscription");
  result.putString("stream","PASS "+checks+" subscription checks\n");finish(Activity.RESULT_OK,result);
 }catch(Throwable error){result.putString("stream","FAIL "+android.util.Log.getStackTraceString(error));finish(Activity.RESULT_CANCELED,result);}}
}
