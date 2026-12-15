package vn.wtd.cyberalarm;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;

/**
 * Dịch vụ chạy nền khi báo thức reo: phát chuông (to dần), rung, giữ màn hình quiz luôn ở trên.
 * Chỉ dừng khi AlarmActivity gọi stop() sau khi trả lời đúng đủ số câu.
 */
public class AlarmService extends Service {
    public static final String CHANNEL_ID = "ringing";
    private static final int NOTIF_ID = 42;
    private static final long MAX_RING_MS = 60L * 60 * 1000; // an toàn: tự dừng sau 60 phút
    private static final long DUCK_MS = 15000;                // đang thao tác: hạ chuông 15 giây

    public static volatile boolean ringing = false;
    public static volatile long ringStartedAt = 0;
    public static volatile int ringingAlarmId = -1;
    private static volatile long lastInteraction = 0;

    private MediaPlayer player;
    private Vibrator vibrator;
    private PowerManager.WakeLock wakeLock;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int savedVolume = -1;
    private float rampVolume = 0.25f;

    public static void start(Context ctx, int alarmId) {
        Intent i = new Intent(ctx, AlarmService.class);
        i.putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId);
        ctx.startForegroundService(i);
    }

    public static void stop(Context ctx) {
        ringing = false;
        ctx.stopService(new Intent(ctx, AlarmService.class));
    }

    /** Người dùng đang bấm/gõ: hạ nhỏ chuông một lúc để đọc câu hỏi. */
    public static void userActive() {
        lastInteraction = System.currentTimeMillis();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        int id = intent != null ? intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, -1) : -1;
        boolean already = ringing;
        if (!already) {
            // Đặt cờ trước khi hiện thông báo, để màn hình quiz mở ra thấy ngay là đang reo
            ringing = true;
            ringStartedAt = System.currentTimeMillis();
            ringingAlarmId = id;
            lastInteraction = 0;
        }
        try {
            Notification n = buildNotification();
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            } else {
                startForeground(NOTIF_ID, n);
            }
        } catch (Exception e) {
            ringing = false;
            stopSelf();
            return START_NOT_STICKY;
        }
        if (already) {
            launchAlarmScreen();
            return START_STICKY;
        }

        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (pm != null) {
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "CyberAlarm:ring");
            wakeLock.acquire(MAX_RING_MS + 60000);
        }
        maxAlarmVolume();
        startSound();
        startVibration();
        launchAlarmScreen();
        handler.post(tick);
        return START_STICKY;
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!ringing) return;
            long now = System.currentTimeMillis();
            if (now - ringStartedAt > MAX_RING_MS) {
                if (ringingAlarmId != AlarmScheduler.TEST_ALARM_ID) StatsStore.recordMissed(AlarmService.this);
                ringing = false;
                stopSelf();
                return;
            }
            float target = (now - lastInteraction < DUCK_MS) ? 0.35f : 1.0f;
            if (rampVolume < target) rampVolume = Math.min(target, rampVolume + 0.05f);
            else rampVolume = target;
            if (player != null) {
                try {
                    player.setVolume(rampVolume, rampVolume);
                } catch (Exception ignored) {
                }
            }
            // Thoát khỏi màn hình quiz (Home, tắt màn hình...) thì mở lại
            if (!AlarmActivity.visible && now - ringStartedAt > 3000) launchAlarmScreen();
            handler.postDelayed(this, 1000);
        }
    };

    private void launchAlarmScreen() {
        Intent i = new Intent(this, AlarmActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        try {
            startActivity(i);
        } catch (Exception ignored) {
            // Không có quyền mở từ nền: thông báo toàn màn hình vẫn giữ nguyên
        }
    }

    private Notification buildNotification() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "Báo thức đang reo",
                    NotificationManager.IMPORTANCE_HIGH);
            ch.setSound(null, null);
            ch.enableVibration(false);
            ch.setBypassDnd(true);
            ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            nm.createNotificationChannel(ch);
        }
        Intent open = new Intent(this, AlarmActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi = PendingIntent.getActivity(this, 1, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("Dậy thôi! ⏰")
                .setContentText("Làm xong " + AlarmActivity.PARTS + " phần đọc và gõ đáp án để tắt báo thức")
                .setCategory(Notification.CATEGORY_ALARM)
                .setOngoing(true)
                .setAutoCancel(false)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(pi)
                .setFullScreenIntent(pi, true)
                .build();
    }

    private void maxAlarmVolume() {
        try {
            AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
            savedVolume = am.getStreamVolume(AudioManager.STREAM_ALARM);
            am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0);
        } catch (Exception e) {
            savedVolume = -1;
        }
    }

    private void restoreVolume() {
        if (savedVolume < 0) return;
        try {
            AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
            am.setStreamVolume(AudioManager.STREAM_ALARM, savedVolume, 0);
        } catch (Exception ignored) {
        }
    }

    private AudioAttributes alarmAttrs() {
        return new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
    }

    private void startSound() {
        Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (uri == null) uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
        try {
            if (uri == null) throw new IllegalStateException("no ringtone");
            player = new MediaPlayer();
            player.setAudioAttributes(alarmAttrs());
            player.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
            player.setDataSource(this, uri);
            player.setLooping(true);
            player.setVolume(rampVolume, rampVolume);
            player.prepare();
            player.start();
        } catch (Exception e) {
            // Chuông mặc định của máy lỗi hoặc không đọc được: dùng còi có sẵn trong app
            if (player != null) {
                try {
                    player.release();
                } catch (Exception ignored) {
                }
            }
            try {
                player = new MediaPlayer();
                player.setAudioAttributes(alarmAttrs());
                player.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
                AssetFileDescriptor afd = getResources().openRawResourceFd(R.raw.beep);
                player.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
                afd.close();
                player.setLooping(true);
                player.setVolume(rampVolume, rampVolume);
                player.prepare();
                player.start();
            } catch (Exception e2) {
                player = null;
            }
        }
    }

    private void startVibration() {
        vibrator = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        if (vibrator == null || !vibrator.hasVibrator()) return;
        long[] pattern = {0, 800, 600};
        AudioAttributes attrs = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build();
        vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0), attrs);
    }

    @Override
    public void onDestroy() {
        ringing = false;
        handler.removeCallbacksAndMessages(null);
        if (player != null) {
            try {
                player.stop();
            } catch (Exception ignored) {
            }
            player.release();
            player = null;
        }
        if (vibrator != null) vibrator.cancel();
        restoreVolume();
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
}
