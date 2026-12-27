package PKG;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public class BlockerService extends Service {

  private static final String CH = "blocker";
  private final Handler handler = new Handler(Looper.getMainLooper());
  private boolean running = false;
  private String cur = "";
  private long lastQuery = 0;
  private long lastKick = 0;
  private View overlay = null;
  private boolean lastBlocking = true;

  private final Runnable loop = new Runnable() {
    @Override
    public void run() {
      boolean again = tick();
      if (again) {
        handler.postDelayed(this, 700);
      } else {
        running = false;
        stopSelf();
      }
    }
  };

  @Override
  public IBinder onBind(Intent intent) {
    return null;
  }

  @Override
  public void onCreate() {
    super.onCreate();
    if (Build.VERSION.SDK_INT >= 26) {
      NotificationChannel ch = new NotificationChannel(CH, "Ilovalarni bloklash", NotificationManager.IMPORTANCE_MIN);
      NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
      nm.createNotificationChannel(ch);
    }
  }

  private Notification buildNote(boolean blocking) {
    Notification.Builder b;
    if (Build.VERSION.SDK_INT >= 26) {
      b = new Notification.Builder(this, CH);
    } else {
      b = new Notification.Builder(this);
    }
    b.setContentTitle("So'z Daftari");
    b.setContentText(blocking ? "Tanlangan ilovalar kunlik maqsad bajarilguncha yopiq." : "Bugungi maqsad bajarilgan. Ilovalar ochiq.");
    b.setSmallIcon(getResources().getIdentifier("ic_stat", "drawable", getPackageName()));
    b.setOngoing(true);
    Intent open = getPackageManager().getLaunchIntentForPackage(getPackageName());
    if (open != null) {
      int fl = Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0;
      b.setContentIntent(PendingIntent.getActivity(this, 0, open, fl));
    }
    return b.build();
  }

  @Override
  public int onStartCommand(Intent intent, int flags, int startId) {
    try {
      Notification n = buildNote(lastBlocking);
      if (Build.VERSION.SDK_INT >= 34) {
        startForeground(7, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
      } else {
        startForeground(7, n);
      }
    } catch (Exception e) {
      stopSelf();
      return START_NOT_STICKY;
    }
    if (!running) {
      running = true;
      lastQuery = System.currentTimeMillis() - 60000;
      handler.post(loop);
    }
    return START_STICKY;
  }

  @Override
  public void onDestroy() {
    handler.removeCallbacks(loop);
    removeOverlay();
    running = false;
    super.onDestroy();
  }

  private boolean tick() {
    SharedPreferences p = getSharedPreferences("blk", Context.MODE_PRIVATE);
    if (!p.getBoolean("enabled", false)) return false;
    Set<String> apps = p.getStringSet("apps", new HashSet<String>());
    if (apps == null || apps.isEmpty()) return false;
    String done = p.getString("doneDay", "");
    String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    boolean blocking = !today.equals(done);
    long now = System.currentTimeMillis();
    if (blocking != lastBlocking) {
      lastBlocking = blocking;
      try {
        ((NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE)).notify(7, buildNote(blocking));
      } catch (Exception ex) {
      }
    }
    try {
      UsageStatsManager usm = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
      UsageEvents ev = usm.queryEvents(lastQuery - 2000, now);
      UsageEvents.Event e = new UsageEvents.Event();
      while (ev.hasNextEvent()) {
        ev.getNextEvent(e);
        if (e.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND) {
          cur = e.getPackageName();
        }
      }
      lastQuery = now;
    } catch (Exception ex) {
      return true;
    }
    p.edit().putString("lastPkg", cur).putLong("lastTick", now).putBoolean("blocking", blocking).apply();
    if (blocking && apps.contains(cur)) {
      showOverlay(cur);
      if (now - lastKick > 1500) {
        lastKick = now;
        kick(cur);
      }
    } else {
      removeOverlay();
    }
    return true;
  }

  private String labelOf(String pkg) {
    try {
      PackageManager pm = getPackageManager();
      return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
    } catch (Exception e) {
      return pkg;
    }
  }

  private void showOverlay(String pkg) {
    if (overlay != null) return;
    try {
      if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) return;
      final String label = labelOf(pkg);
      LinearLayout l = new LinearLayout(this);
      l.setOrientation(LinearLayout.VERTICAL);
      l.setGravity(Gravity.CENTER);
      l.setBackgroundColor(0xF2101528);
      l.setPadding(64, 64, 64, 64);
      TextView t = new TextView(this);
      t.setText(label + " hozircha yopiq.\nAvval kunlik maqsadni bajaring.");
      t.setTextColor(0xFFFFFFFF);
      t.setTextSize(22);
      t.setGravity(Gravity.CENTER);
      Button b = new Button(this);
      b.setText("So'z Daftarini ochish");
      b.setOnClickListener(new View.OnClickListener() {
        @Override
        public void onClick(View v) {
          removeOverlay();
          lastKick = System.currentTimeMillis();
          kick(cur);
        }
      });
      l.addView(t);
      l.addView(b);
      int type = Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE;
      WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
          WindowManager.LayoutParams.MATCH_PARENT,
          WindowManager.LayoutParams.MATCH_PARENT,
          type,
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
          android.graphics.PixelFormat.TRANSLUCENT);
      ((WindowManager) getSystemService(Context.WINDOW_SERVICE)).addView(l, lp);
      overlay = l;
    } catch (Exception e) {
      overlay = null;
    }
  }

  private void removeOverlay() {
    if (overlay == null) return;
    try {
      ((WindowManager) getSystemService(Context.WINDOW_SERVICE)).removeView(overlay);
    } catch (Exception e) {
    }
    overlay = null;
  }

  private void kick(String pkg) {
    try {
      String label = pkg;
      try {
        PackageManager pm = getPackageManager();
        label = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
      } catch (Exception e) {
      }
      Intent i = getPackageManager().getLaunchIntentForPackage(getPackageName());
      if (i == null) return;
      i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP);
      i.putExtra("blocked_name", label);
      startActivity(i);
      cur = getPackageName();
    } catch (Exception e) {
    }
  }
}
