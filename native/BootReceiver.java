package PKG;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import androidx.core.content.ContextCompat;

public class BootReceiver extends BroadcastReceiver {

  @Override
  public void onReceive(Context context, Intent intent) {
    try {
      SharedPreferences p = context.getSharedPreferences("blk", Context.MODE_PRIVATE);
      if (p.getBoolean("enabled", false)) {
        ContextCompat.startForegroundService(context, new Intent(context, BlockerService.class));
      }
    } catch (Exception e) {
    }
  }
}
