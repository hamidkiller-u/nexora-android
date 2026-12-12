package ir.nexora.android.ui;
import android.app.*;import android.content.*;import android.os.*;import android.view.*;import android.widget.*;import ir.nexora.android.core.*;import org.json.*;import java.util.*;
public final class Subscription219Runner extends Instrumentation {
 int checks;MainActivity a;Store store;
 public void onCreate(Bundle b){super.onCreate(b);start();}
 void check(boolean ok,String label){if(!ok)throw new AssertionError(label);checks++;Bundle b=new Bundle();b.putString("stream","PASS "+label+"\n");sendStatus(0,b);}
 boolean has(View v,String text){if(v instanceof TextView&&((TextView)v).getText().toString().contains(text))return true;if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++)if(has(((ViewGroup)v).getChildAt(i),text))return true;return false;}
 public void onStart(){Bundle result=new Bundle();try{
 store=Store.get(getTargetContext());int before=store.snapshot().size();
 for(JSONObject g:new ArrayList<>(store.groups))if(!g.optString("url").isEmpty()){
  SubscriptionClient.Result r=SubscriptionClient.fetch(g.optString("url"),SubscriptionMetadata.alias(g),g.optString("id"));check(store.finishRefresh(r.group,r.profiles,g.optString("id"),g.optString("url")),"provider title refreshed without losing alias");check(!SubscriptionMetadata.providerName(r.group).equals("اشتراک من"),"provider title replaces placeholder");
 }
 a=(MainActivity)startActivitySync(new Intent(getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
 for(JSONObject g:new ArrayList<>(store.groups))if(!g.optString("url").isEmpty()){
  final JSONObject group=g;
  runOnMainSync(()->{Dialog dummy=new Dialog(a);LinearLayout tile=a.subscriptionTile(group,dummy);check(!has(tile,group.optString("url")),"URL absent from subscription card");check(has(tile,SubscriptionMetadata.providerName(group)),"provider title visible");AlertDialog menu=a.groupActions(group);for(String option:new String[]{MainActivity.tx("سنجاق کردن","Pin"),MainActivity.tx("به‌روزرسانی","Update"),MainActivity.tx("اشتراک‌گذاری","Share"),MainActivity.tx("ویرایش","Edit"),MainActivity.tx("حذف","Delete")})check(java.util.stream.IntStream.range(0,menu.getListView().getAdapter().getCount()).anyMatch(index->option.equals(menu.getListView().getAdapter().getItem(index).toString())),"menu option "+option);menu.dismiss();});
  String alias=SubscriptionMetadata.alias(g);JSONObject edited=store.editGroup(g.optString("id"),"گوگولی",g.optString("url"));check(SubscriptionMetadata.displayName(edited).endsWith(" (گوگولی)"),"edited alias in parentheses");store.editGroup(g.optString("id"),alias,g.optString("url"));
  boolean pinned=g.optBoolean("pinned");store.togglePinned(g.optString("id"));store.togglePinned(g.optString("id"));
 }
 runOnMainSync(()->{a.pageForTest("home");a.selectServerGroup();});result.putString("stream","PASS "+checks+" subscription checks\n");finish(Activity.RESULT_OK,result);
 }catch(Throwable e){result.putString("stream","FAIL "+android.util.Log.getStackTraceString(e));finish(Activity.RESULT_CANCELED,result);}}
}

