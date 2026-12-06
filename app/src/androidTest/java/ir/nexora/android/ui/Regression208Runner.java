package ir.nexora.android.ui;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.graphics.Bitmap;
import ir.nexora.android.core.*;
import ir.nexora.android.vpn.NexoraVpnService;
import java.io.*;
import java.util.*;

/** Synthetic data in the separate debug package, never the user's installed release. */
public final class Regression208Runner extends Instrumentation {
  MainActivity a;Store store;int checks;
  public void onCreate(Bundle args){super.onCreate(args);start();}
  void check(boolean value,String label)throws Exception{if(!value)throw new Exception(label);checks++;Bundle b=new Bundle();b.putString("stream","PASS "+label+"\n");sendStatus(0,b);}
  <T extends View> T view(View root,Class<T> type){if(type.isInstance(root))return type.cast(root);if(root instanceof ViewGroup)for(int i=0;i<((ViewGroup)root).getChildCount();i++){T found=view(((ViewGroup)root).getChildAt(i),type);if(found!=null)return found;}return null;}
  ListView list(){return view(a.getWindow().getDecorView(),ListView.class);}
  void settled(int size)throws Exception{long end=SystemClock.elapsedRealtime()+12000;while(SystemClock.elapsedRealtime()<end){waitForIdleSync();ListView list=list();if(list!=null&&list.getAdapter()!=null&&list.getAdapter().getCount()==size)return;SystemClock.sleep(80);}throw new Exception("list result timeout: "+size);}
  void shot(String name)throws Exception{waitForIdleSync();SystemClock.sleep(250);try(OutputStream out=new FileOutputStream(new File(getTargetContext().getFilesDir(),name+".png"))){getUiAutomation().takeScreenshot().compress(Bitmap.CompressFormat.PNG,100,out);}}
  void saved(ConfigEditorDialog editor)throws Exception{long end=SystemClock.elapsedRealtime()+10000;while(editor.dialog.isShowing()&&SystemClock.elapsedRealtime()<end)SystemClock.sleep(60);check(!editor.dialog.isShowing(),"save completes without blocking the UI");waitForIdleSync();}
  public void onStart(){Bundle result=new Bundle();try{
    getTargetContext().getSharedPreferences(UpdateInstaller.PREFS,0).edit().clear().commit();
    store=Store.get(getTargetContext());store.prefs.edit().putString("language","fa").putBoolean("autoSubscriptions",false).putBoolean("connectOnOpen",false).putString("serverLayout","detail").putBoolean("translateNames",true).putString("connectionMode","tun").commit();
    synchronized(store){store.profiles.clear();store.groups.clear();}
    List<Profile> added=new ArrayList<>();for(int i=0;i<2000;i++)added.add(LinkParser.parse("trojan://synthetic@example.org:443?security=tls&sni=example.org&custom=keep#"+(i%2==0?"DE":"US")+"%20%E2%9A%A1%20Provider-"+String.format(java.util.Locale.ROOT,"%04d",i)));
    store.addBatch(added,"Synthetic208");store.select(added.get(0));
    a=(MainActivity)startActivitySync(new Intent(getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();
    long start=SystemClock.elapsedRealtime();runOnMainSync(()->a.pageForTest("servers"));long render=SystemClock.elapsedRealtime()-start;settled(2000);
    check(render<2000,"opening2000-profile screen returns within2s: "+render+"ms");
    check(list().getChildCount()<40,"native list creates only visible rows");
    ServerListAdapter.Card card=(ServerListAdapter.Card)((ViewGroup)list().getChildAt(0)).getChildAt(0);Profile selected=card.profile;
    check(card.flag.getText().length()>0&&card.flag.getLeft()>=card.title.getRight(),"flag occupies a separate slot at the right of translated title");
    check(card.title.getText().toString().contains("⚡")&&card.title.getText().toString().contains("Provider"),"translation preserves provider and original symbols");
    shot("208-servers-fa");runOnMainSync(card::performClick);waitForIdleSync();
    check(list()!=null&&store.selected().id.equals(selected.id),"selecting a server stays on the server page");
    NexoraVpnService.phase="connected";NexoraVpnService.connectedProfileId=selected.id;String oldHost=selected.host;
    runOnMainSync(()->a.editConfig(selected));waitForIdleSync();ConfigEditorDialog editor=a.configEditor;
    check(editor.dialog.isShowing()&&editor.fields.containsKey("host")&&editor.fields.containsKey("credential")&&editor.fields.containsKey("q:security"),"connected editor exposes real fields instead of only a link");
    shot("208-editor-connected-fa");
    runOnMainSync(()->{editor.fields.get("host").setText("edited.example");editor.fields.get("name").setText("DE ⚡ Edited Provider");editor.dialog.getButton(-1).performClick();});saved(editor);Profile next=store.selected();
    check(next.host.equals("edited.example")&&selected.host.equals(oldHost),"saved draft does not mutate the profile used by the running engine");
    check(NexoraVpnService.phase.equals("connected")&&NexoraVpnService.connectedProfileId.equals(next.id),"saving a connected profile keeps the connection active");
    check(next.raw.contains("custom=keep")&&store.snapshot().size()==2000&&store.snapshot().get(0)==next,"editing preserves hidden parameters, list position and list size");
    Profile other=store.snapshot().get(1);String chosen=next.id;
    runOnMainSync(()->a.editConfig(other));waitForIdleSync();ConfigEditorDialog second=a.configEditor;
    runOnMainSync(()->{second.fields.get("host").setText("other.example");second.dialog.getButton(-1).performClick();});saved(second);
    check(store.selected().id.equals(chosen),"editing a different profile does not change the selected server");
    check(list()!=null,"saving returns to the current server list");
    runOnMainSync(()->list().setSelection(1900));waitForIdleSync();SystemClock.sleep(200);check(list().getFirstVisiblePosition()>1800&&list().getChildCount()<40,"deep scrolling reuses views across2000 profiles");
    store.prefs.edit().putString("serverLayout","grid").commit();runOnMainSync(()->a.pageForTest("servers"));settled(1000);check(((ViewGroup)list().getChildAt(0)).getChildCount()==2,"two-column layout remains virtualized");shot("208-grid-fa");
    NexoraVpnService.phase="idle";NexoraVpnService.connectedProfileId="";
    result.putString("stream","PASS "+checks+" checks; no live ARM connection is claimed.\n");finish(Activity.RESULT_OK,result);
  }catch(Throwable error){result.putString("stream","FAIL "+android.util.Log.getStackTraceString(error));finish(Activity.RESULT_CANCELED,result);}}
}
