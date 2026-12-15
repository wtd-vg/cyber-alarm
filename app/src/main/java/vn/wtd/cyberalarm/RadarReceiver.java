package vn.wtd.cyberalarm;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 8h sáng mỗi ngày: nhắc hạn chót của tin đã lưu, rồi hẹn lần sau. */
public class RadarReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (!RadarNotifier.ACTION_MORNING.equals(intent.getAction())) return;
        PendingResult pr = goAsync();
        Context app = ctx.getApplicationContext();
        new Thread(() -> {
            try {
                RadarNotifier.remindDeadlines(app);
                RadarNotifier.scheduleMorningCheck(app);
                CyberWidget.refresh(app);
            } finally {
                pr.finish();
            }
        }).start();
    }
}
