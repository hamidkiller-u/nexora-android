package ir.nexora.android.ui;
import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.os.*;
import android.view.*;
import android.widget.*;
import ir.nexora.android.core.*;
import java.util.*;
import java.io.*;

/** Actual QR Sync interface with synthetic, non-working fixture profiles. */
public final class PromoQrRunner extends Instrumentation {
  void marker(String name){Bundle b=new Bundle();b.putString("stream",name+"\n");sendStatus(0,b);}
  void dismissSystemAnr()throws Exception{
    for(int i=0;i<3;i++){
      android.view.accessibility.AccessibilityNodeInfo root=getUiAutomation().getRootInActiveWindow();
      if(root==null)return;
      java.util.List<android.view.accessibility.AccessibilityNodeInfo> close=root.findAccessibilityNodeInfosByText("Close app");
      if(close.isEmpty())return;
      boolean clicked=close.get(0).performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK);
      if(!clicked){android.view.accessibility.AccessibilityNodeInfo parent=close.get(0).getParent();if(parent!=null)parent.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK);}
      SystemClock.sleep(2000);
    }
  }
  void shot(String name)throws Exception{dismissSystemAnr();SystemClock.sleep(500);waitForIdleSync();android.view.accessibility.AccessibilityNodeInfo root=getUiAutomation().getRootInActiveWindow();if(root!=null&&!root.findAccessibilityNodeInfosByText("isn't responding").isEmpty())throw new Exception("System ANR obscures capture");Bitmap b=getUiAutomation().takeScreenshot();try(OutputStream out=new FileOutputStream(new File(getTargetContext().getFilesDir(),name+".png"))){b.compress(Bitmap.CompressFormat.PNG,100,out);}b.recycle();}
  CheckBox checkbox(View v){if(v instanceof CheckBox)return (CheckBox)v;if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){CheckBox b=checkbox(((ViewGroup)v).getChildAt(i));if(b!=null)return b;}return null;}
  public void onCreate(Bundle b){super.onCreate(b);start();}
  public void onStart(){Bundle result=new Bundle();try{
    getTargetContext().getSharedPreferences("settings",0).edit().putString("language","fa").putString("theme","original").putBoolean("animations",true).commit();
    Store store=Store.get(getTargetContext());synchronized(store){store.profiles.clear();store.groups.clear();}
    Profile profile=LinkParser.parse("vless://11111111-1111-4111-8111-111111111111@example.invalid:443?security=tls#CH%20%D8%A7%DB%8C%D8%B1%D8%A7%D9%86%D8%B3%D9%84");store.add(Collections.singletonList(profile));store.select(profile);
    MainActivity main=(MainActivity)startActivitySync(new Intent(getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    dismissSystemAnr();
    marker("RECORD_BEGIN");SystemClock.sleep(3000);
    TransferActivity transfer=(TransferActivity)startActivitySync(new Intent(getTargetContext(),TransferActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    SystemClock.sleep(2500);dismissSystemAnr();runOnMainSync(()->{transfer.getWindow().getDecorView().invalidate();CheckBox c=checkbox(transfer.getWindow().getDecorView());if(c!=null)c.setChecked(true);});shot("promo-qr-send");SystemClock.sleep(1600);
    runOnMainSync(()->transfer.showQr(profile.raw));shot("promo-qr-show");SystemClock.sleep(2800);sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);
    runOnMainSync(transfer::finish);
    TransferActivity receive=(TransferActivity)startActivitySync(new Intent(getTargetContext(),TransferActivity.class).putExtra("text",profile.raw).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));shot("promo-qr-receive");SystemClock.sleep(1800);
    runOnMainSync(()->receive.previewImport(profile.raw));shot("promo-qr-preview");SystemClock.sleep(2000);sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);runOnMainSync(receive::finish);marker("RECORD_END");result.putString("stream","PASS actual QR Sync send, QR, receive and preview captured\n");finish(Activity.RESULT_OK,result);
  }catch(Throwable error){result.putString("stream","FAILED "+error+"\n");finish(Activity.RESULT_CANCELED,result);}}
}
