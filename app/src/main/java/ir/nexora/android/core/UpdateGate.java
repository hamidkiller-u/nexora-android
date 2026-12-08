package ir.nexora.android.core;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import ir.nexora.android.BuildConfig;
import ir.nexora.android.ui.MainActivity;

/** A known mandatory minimum survives canceled installs, restarts and policy-fetch failures. */
public final class UpdateGate {
  private UpdateGate() {}
  public static int minimum(Context context) {
    SharedPreferences prefs=context.getSharedPreferences("settings",Context.MODE_PRIVATE);
    int minimum=prefs.getInt("requiredUpdateMinimum",0);
    try { minimum=Math.max(minimum,UpdatePolicy.parse(prefs.getString("updatePolicy","{}")).minimum); }
    catch(Exception unavailable) { /* Keep the persisted minimum when policy parsing fails. */ }
    return minimum;
  }
  public static void remember(Context context,UpdatePolicy policy) {
    SharedPreferences prefs=context.getSharedPreferences("settings",Context.MODE_PRIVATE);
    prefs.edit().putInt("requiredUpdateMinimum",Math.max(minimum(context),policy.minimum))
        .putString("updatePolicy",policy.serialized).commit();
  }
  public static boolean required(Context context) { return minimum(context)>BuildConfig.VERSION_CODE; }
  public static boolean redirect(Activity activity) {
    if(!required(activity))return false;
    activity.startActivity(new Intent(activity,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP));
    activity.finish();return true;
  }
}
