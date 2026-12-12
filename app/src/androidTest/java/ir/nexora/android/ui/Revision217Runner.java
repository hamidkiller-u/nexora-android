package ir.nexora.android.ui;
import android.app.*;import android.content.*;import android.os.*;import android.view.*;import android.widget.*;import ir.nexora.android.core.*;import java.util.*;import org.json.*;
public final class Revision217Runner extends Instrumentation {
 int checks; MainActivity a;Store store;
 public void onCreate(Bundle b){super.onCreate(b);start();}
 void check(boolean value,String label){if(!value)throw new AssertionError(label);checks++;Bundle b=new Bundle();b.putString("stream","PASS "+label+"\n");sendStatus(0,b);}
 boolean has(View v,String text){if(v instanceof TextView&&((TextView)v).getText().toString().contains(text))return true;if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++)if(has(((ViewGroup)v).getChildAt(i),text))return true;return false;}
 java.lang.reflect.Field field(String name)throws Exception{java.lang.reflect.Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f;}
 public void onStart(){Bundle result=new Bundle();try{
  Context c=getTargetContext();store=Store.get(c);store.prefs.edit().putString("language","fa").putBoolean("translateNames",true).putBoolean("autoSubscriptions",false).putBoolean("batteryPromptShown",true).putBoolean("widgetSetup214",true).commit();
  synchronized(store){store.profiles.clear();store.groups.clear();}
  Profile de=LinkParser.parse("trojan://demo@127.0.0.1:9#Germany"),fr=LinkParser.parse("trojan://demo@127.0.0.1:9#France");
  store.replaceGroup(new JSONObject().put("id","de").put("name","Provider v2 77 GB ∞").put("url","https://example.invalid/a"),Collections.singletonList(de));store.replaceGroup(new JSONObject().put("id","fr").put("name","Second plan").put("url","https://example.invalid/b"),Collections.singletonList(fr));store.select(de);
  a=(MainActivity)startActivitySync(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();
  runOnMainSync(()->{a.pageForTest("servers");check(has(a.getWindow().getDecorView(),"Provider v2 77 GB ∞"),"provider name and quota symbols preserved");check(!has(a.getWindow().getDecorView(),"مدیریت لیست")&&!has(a.getWindow().getDecorView(),"همه سرورها"),"removed list management and all servers controls");check(a.displayName(de).equals("آلمان"),"Persian country only");});
  runOnMainSync(()->a.chooseSubscription("fr"));check(store.selected().group.equals("fr"),"subscription selects its own server");
  runOnMainSync(()->{Language.english=true;check(a.displayName(fr).equals("France"),"English country only");store.prefs.edit().putBoolean("translateNames",false).commit();check(a.displayName(fr).equals(fr.name),"disabled translation preserves original");store.prefs.edit().putBoolean("translateNames",true).commit();a.pageForTest("home");});
  for(int i=0;i<4;i++){
   runOnMainSync(()->{a.startPing(Collections.singletonList(fr));try{check(((TextView)field("homePing").get(a)).getText().toString().contains("تست"),"home shows running ping immediately");}catch(Exception e){throw new RuntimeException(e);}a.startPing(Collections.singletonList(fr));a.startPing(Collections.singletonList(fr));});
   long end=SystemClock.elapsedRealtime()+25000;while(SystemClock.elapsedRealtime()<end){waitForIdleSync();if(!field("ownsPing").getBoolean(a)&&!QuickPing.ACTIVE.get())break;SystemClock.sleep(100);}
   check(!field("ownsPing").getBoolean(a)&&!QuickPing.ACTIVE.get()&&QuickPing.RUNNING.isEmpty(),"rapid start stop restart releases state "+i);
  }
  runOnMainSync(()->a.pageForTest("servers"));result.putString("stream","PASS "+checks+" subscription, translation and ping lifecycle checks\n");finish(Activity.RESULT_OK,result);
 }catch(Throwable e){result.putString("stream","FAIL "+android.util.Log.getStackTraceString(e));finish(Activity.RESULT_CANCELED,result);}}
}
