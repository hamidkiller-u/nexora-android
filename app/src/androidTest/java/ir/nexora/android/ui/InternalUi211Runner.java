package ir.nexora.android.ui;

import android.app.*;
import android.content.*;
import android.os.*;
import android.text.InputType;
import ir.nexora.android.core.*;
import java.util.*;
import org.json.*;

/** Synthetic UI regression: credential correction must survive a profile ID change. */
public final class InternalUi211Runner extends Instrumentation {
  int checks;
  MainActivity activity;
  ConfigEditorDialog editor;
  void check(boolean ok,String label){if(!ok)throw new AssertionError(label);checks++;Bundle b=new Bundle();b.putString("stream","PASS "+label+"\n");sendStatus(0,b);}
  public void onCreate(Bundle b){super.onCreate(b);start();}
  public void onStart(){Bundle result=new Bundle();try{
    Context context=getTargetContext();Store store=Store.get(context);
    store.prefs.edit().putString("language","en").putBoolean("autoSubscriptions",false).putBoolean("connectOnOpen",false).remove("requiredUpdateMinimum").remove("updatePolicy").commit();
    String raw="client\ndev tun\nremote vpn.example.org 1194\nauth-user-pass\n<ca>\nSYNTHETIC CERTIFICATE\n</ca>";
    Profile original=ExternalProfiles.parseOrV2Ray(raw);original.name="FI FINLAND DE GERMNAY";store.add(Collections.singletonList(original));
    store.prefs.edit().putString("openvpn-user:"+original.id,"old-user").putString("openvpn-pass:"+original.id,"wrong-password").commit();
    activity=(MainActivity)startActivitySync(new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();
    check(activity.parseImports("ssh://user:password@example.org:22\ntrojan://secret@example.org:443").size()==2,"mixed subscription starting with SSH keeps its other profiles");
    runOnMainSync(()->{editor=new ConfigEditorDialog(activity,original);editor.show();});
    check(editor.value("openvpn-user").equals("old-user"),"OpenVPN editor loads saved username");
    check(editor.value("openvpn-pass").equals("wrong-password"),"OpenVPN editor loads saved password for correction");
    check((editor.fields.get("openvpn-pass").getInputType()&InputType.TYPE_TEXT_VARIATION_PASSWORD)!=0,"OpenVPN password field masks credentials");
    runOnMainSync(()->{editor.fields.get("openvpn-user").setText("");editor.save();});
    check(editor.dialog.isShowing()&&editor.fields.get("openvpn-user").getError()!=null,"incomplete credential pair keeps editor open");
    String updated=raw.replace("vpn.example.org","vpn2.example.org");
    runOnMainSync(()->{editor.fields.get("openvpn-user").setText("correct-user");editor.fields.get("openvpn-pass").setText("correct-password");editor.raw.setText(updated);editor.save();});
    Profile saved=null;long deadline=SystemClock.elapsedRealtime()+10000;
    while(SystemClock.elapsedRealtime()<deadline){for(Profile candidate:store.snapshot())if(candidate.raw.equals(updated)&&store.prefs.getString("openvpn-pass:"+candidate.id,"").equals("correct-password"))saved=candidate;if(saved!=null)break;SystemClock.sleep(100);}
    check(saved!=null&&!saved.id.equals(original.id),"edited OpenVPN document is saved under its new profile ID");
    JSONObject endpoint=SingBoxConfigBuilder.build(saved,store.prefs).getJSONArray("endpoints").getJSONObject(0);
    check(endpoint.getString("username").equals("correct-user")&&endpoint.getString("password").equals("correct-password"),"next connection uses corrected credentials after ID change");
    check(original.raw.equals(raw),"editing does not mutate the original running profile");
    Language.english=false;store.prefs.edit().putBoolean("translateNames",true).commit();
    check(activity.displayName(saved).equals("فنلاند آلمان"),"server display translates country codes and misspellings to Persian");
    store.prefs.edit().putBoolean("translateNames",false).commit();
    check(activity.displayName(saved).equals("FI FINLAND DE GERMNAY"),"translation toggle restores the exact original display name");
    result.putString("stream","PASS "+checks+" internal protocol UI checks\n");finish(Activity.RESULT_OK,result);
  }catch(Throwable failure){result.putString("stream","FAIL "+android.util.Log.getStackTraceString(failure));finish(Activity.RESULT_CANCELED,result);}}
}
