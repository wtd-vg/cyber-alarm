package vn.wtd.cyberalarm;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Nhận sự kiện đến giờ: đặt lịch lần sau rồi bật dịch vụ reo. */
public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        int id = intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, -1);
        if (AlarmScheduler.ACTION_RESCUE.equals(intent.getAction())) {
            if (!AlarmService.ringing && AlarmService.unfinished(ctx)) AlarmService.start(ctx, id);
            return;
        }
        if (id != AlarmScheduler.TEST_ALARM_ID) {
            Alarm a = AlarmStore.get(ctx, id);
            if (a == null || !a.enabled) return;
            if (a.days == 0) {
                a.enabled = false;
                AlarmStore.put(ctx, a);
            } else {
                AlarmScheduler.schedule(ctx, a);
            }
        }
        AlarmService.start(ctx, id);
    }
}
