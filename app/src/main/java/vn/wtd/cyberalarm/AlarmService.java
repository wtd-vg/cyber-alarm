package vn.wtd.cyberalarm;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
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
    private static final String CHANNEL_QUIET = "ringing_quiet";
    private static final int NOTIF_ID = 42;
    private static final long MAX_RING_MS = 60L * 60 * 1000; // an toàn: tự dừng sau 60 phút
    private static final long DUCK_MS = 15000;                // đang thao tác: hạ chuông 15 giây

    public static volatile boolean ringing = false;
    public static volatile long ringStartedAt = 0;
    public static volatile int ringingAlarmId = -1;
    private static volatile long lastInteraction = 0;

    // Lần reo đang dở, ghi xuống máy để app bị hệ thống tắt hay máy khởi động lại vẫn reo tiếp
    private static final String KEY_SINCE = "since";
    private static final String KEY_ID = "id";
    private static final String KEY_VOLUME = "volume";
    static final String KEY_PART = "part";
    private static final long RESCUE_MS = 75000;

    private MediaPlayer player;
    private Vibrator vibrator;
    private PowerManager.WakeLock wakeLock;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int savedVolume = -1;
    private float rampVolume = 0.25f;
    private int ticks = 0;
    private boolean quietNotif = false;

    public static void start(Context ctx, int alarmId) {
        Intent i = new Intent(ctx, AlarmService.class);
        i.putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId);
        ctx.startForegroundService(i);
    }

    static SharedPreferences state(Context ctx) {
        return ctx.getSharedPreferences("ring", Context.MODE_PRIVATE);
    }

    /** Có lần reo nào chưa giải xong và còn trong 60 phút không. */
    static boolean unfinished(Context ctx) {
        long since = state(ctx).getLong(KEY_SINCE, 0);
        long age = System.currentTimeMillis() - since;
        return since > 0 && age >= 0 && age < MAX_RING_MS;
    }

    /** Gọi khi máy vừa khởi động lại hoặc app vừa cập nhật: đang reo dở thì reo tiếp, tắt nguồn không phải cách thoát. */
    static void resumeIfUnfinished(Context ctx) {
        if (ringing) return;
        if (unfinished(ctx)) AlarmScheduler.rescueIn(ctx, state(ctx).getInt(KEY_ID, -1), 3000);
        else clearState(ctx);
    }

    private static void clearState(Context ctx) {
        AlarmScheduler.cancelRescue(ctx);
        state(ctx).edit().remove(KEY_SINCE).remove(KEY_ID).remove(KEY_PART).apply();
    }

    public static void stop(Context ctx) {
        ringing = false;
        clearState(ctx);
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
            if (unfinished(this) && (id == -1 || id == state(this).getInt(KEY_ID, -1))) {
                // Reo tiếp lần đang dở: giữ giờ bắt đầu cũ
                ringStartedAt = state(this).getLong(KEY_SINCE, 0);
                ringingAlarmId = state(this).getInt(KEY_ID, -1);
            } else {
                ringStartedAt = System.currentTimeMillis();
                ringingAlarmId = id;
                state(this).edit().putLong(KEY_SINCE, ringStartedAt).putInt(KEY_ID, id).remove(KEY_PART).commit();
            }
            lastInteraction = 0;
            AlarmScheduler.rescueIn(this, ringingAlarmId, RESCUE_MS);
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
                clearState(AlarmService.this);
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
            if (++ticks % 20 == 0) {
                // Còn sống thì đẩy lùi chuông cứu hộ; app bị tắt ngang thì nó nổ và reo lại
                AlarmScheduler.rescueIn(AlarmService.this, ringingAlarmId, RESCUE_MS);
            }
            keepVolume();
            // Đang làm bài thì hạ thông báo xuống im lặng, kẻo nó đè lên đầu bài; rời màn hình thì lại nổi lên
            if (AlarmActivity.visible != quietNotif) {
                quietNotif = AlarmActivity.visible;
                NotificationManager nm = getSystemService(NotificationManager.class);
                if (nm != null) nm.notify(NOTIF_ID, buildNotification());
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
        if (nm.getNotificationChannel(CHANNEL_QUIET) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_QUIET, "Báo thức, đang làm bài",
                    NotificationManager.IMPORTANCE_LOW);
            ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            nm.createNotificationChannel(ch);
        }
        Intent open = new Intent(this, AlarmActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi = PendingIntent.getActivity(this, 1, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = new Notification.Builder(this, quietNotif ? CHANNEL_QUIET : CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("Dậy thôi!")
                .setContentText("Làm xong " + AlarmActivity.PARTS + " phần đọc và gõ đáp án để tắt báo thức")
                .setCategory(Notification.CATEGORY_ALARM)
                .setOngoing(true)
                .setAutoCancel(false)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(pi);
        if (!quietNotif) b.setFullScreenIntent(pi, true);
        return b.build();
    }

    private void maxAlarmVolume() {
        try {
            AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
            // Bị tắt ngang ở lần trước thì mức cũ còn nằm trong máy, đừng lấy nhầm mức to nhất làm mức cũ
            savedVolume = state(this).getInt(KEY_VOLUME, -1);
            if (savedVolume < 0) {
                savedVolume = am.getStreamVolume(AudioManager.STREAM_ALARM);
                state(this).edit().putInt(KEY_VOLUME, savedVolume).apply();
            }
            am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0);
        } catch (Exception e) {
            savedVolume = -1;
        }
    }

    /** Ai đó vặn nhỏ chuông từ thanh cài đặt nhanh thì vặn lại mức to nhất. */
    private void keepVolume() {
        try {
            AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
            int max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM);
            if (am.getStreamVolume(AudioManager.STREAM_ALARM) < max) am.setStreamVolume(AudioManager.STREAM_ALARM, max, 0);
        } catch (Exception ignored) {
        }
    }

    private void restoreVolume() {
        if (savedVolume < 0) return;
        state(this).edit().remove(KEY_VOLUME).apply();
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
