package PKG;

import android.app.AppOpsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.os.Process;
import android.provider.Settings;
import androidx.core.content.ContextCompat;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONObject;

@CapacitorPlugin(name = "AppBlocker")
public class AppBlockerPlugin extends Plugin {

  private boolean usageGranted(Context c) {
    try {
      AppOpsManager ops = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
      int mode = ops.checkOpNoThrow("android:get_usage_stats", Process.myUid(), c.getPackageName());
      return mode == AppOpsManager.MODE_ALLOWED;
    } catch (Exception e) {
      return false;
    }
  }

  private boolean overlayGranted(Context c) {
    return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(c);
  }

  private boolean batteryOk(Context c) {
    try {
      PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
      return pm.isIgnoringBatteryOptimizations(c.getPackageName());
    } catch (Exception e) {
      return false;
    }
  }

  @PluginMethod
  public void status(PluginCall call) {
    Context c = getContext();
    JSObject o = new JSObject();
    o.put("usage", usageGranted(c));
    o.put("overlay", overlayGranted(c));
    o.put("battery", batteryOk(c));
    SharedPreferences sp = c.getSharedPreferences("blk", Context.MODE_PRIVATE);
    o.put("lastPkg", sp.getString("lastPkg", ""));
    o.put("ago", sp.getLong("lastTick", 0) == 0 ? -1 : (System.currentTimeMillis() - sp.getLong("lastTick", 0)) / 1000);
    o.put("blocking", sp.getBoolean("blocking", false));
    o.put("enabled", sp.getBoolean("enabled", false));
    o.put("nApps", sp.getStringSet("apps", new HashSet<String>()).size());
    call.resolve(o);
  }

  @PluginMethod
  public void getApps(PluginCall call) {
    Context c = getContext();
    PackageManager pm = c.getPackageManager();
    Intent main = new Intent(Intent.ACTION_MAIN, null);
    main.addCategory(Intent.CATEGORY_LAUNCHER);
    List<ResolveInfo> list = pm.queryIntentActivities(main, 0);
    final List<String[]> apps = new ArrayList<String[]>();
    Set<String> seen = new HashSet<String>();
    for (ResolveInfo ri : list) {
      String pkg = ri.activityInfo.packageName;
      if (pkg.equals(c.getPackageName()) || seen.contains(pkg)) continue;
      seen.add(pkg);
      String label = pkg;
      try {
        label = ri.loadLabel(pm).toString();
      } catch (Exception e) {
      }
      apps.add(new String[] { pkg, label });
    }
    Collections.sort(apps, new Comparator<String[]>() {
      @Override
      public int compare(String[] a, String[] b) {
        return a[1].compareToIgnoreCase(b[1]);
      }
    });
    JSArray arr = new JSArray();
    for (String[] a : apps) {
      JSObject o = new JSObject();
      o.put("id", a[0]);
      o.put("name", a[1]);
      arr.put(o);
    }
    JSObject res = new JSObject();
    res.put("apps", arr);
    call.resolve(res);
  }

  @PluginMethod
  public void setConfig(PluginCall call) {
    Context c = getContext();
    SharedPreferences.Editor ed = c.getSharedPreferences("blk", Context.MODE_PRIVATE).edit();
    Set<String> set = new HashSet<String>();
    try {
      JSArray arr = call.getArray("apps");
      if (arr != null) {
        for (int i = 0; i < arr.length(); i++) {
          set.add(arr.getString(i));
        }
      }
    } catch (Exception e) {
    }
    Boolean en = call.getBoolean("enabled", false);
    String done = call.getString("doneDay", "");
    ed.putStringSet("apps", set);
    ed.putBoolean("enabled", en != null && en);
    ed.putString("doneDay", done == null ? "" : done);
    ed.apply();
    Intent svc = new Intent(c, BlockerService.class);
    try {
      if (en != null && en && !set.isEmpty() && usageGranted(c) && overlayGranted(c)) {
        ContextCompat.startForegroundService(c, svc);
      } else {
        c.stopService(svc);
      }
    } catch (Exception e) {
      call.reject("Xizmat ishga tushmadi: " + e.getMessage());
      return;
    }
    JSObject o = new JSObject();
    o.put("running", en != null && en && !set.isEmpty());
    call.resolve(o);
  }

  private void open(PluginCall call, Intent i) {
    try {
      i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
      getContext().startActivity(i);
      call.resolve();
    } catch (Exception e) {
      call.reject("Sozlamalar ochilmadi: " + e.getMessage());
    }
  }

  @PluginMethod
  public void openUsageSettings(PluginCall call) {
    open(call, new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
  }

  @PluginMethod
  public void openOverlaySettings(PluginCall call) {
    open(call, new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getContext().getPackageName())));
  }

  @PluginMethod
  public void openBatterySettings(PluginCall call) {
    open(call, new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getContext().getPackageName())));
  }

  @PluginMethod
  public void openMiuiSettings(PluginCall call) {
    String pkg = getContext().getPackageName();
    try {
      Intent i = new Intent("miui.intent.action.APP_PERM_EDITOR");
      i.setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity");
      i.putExtra("extra_pkgname", pkg);
      i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
      getContext().startActivity(i);
      call.resolve();
    } catch (Exception e) {
      open(call, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg)));
    }
  }
}
