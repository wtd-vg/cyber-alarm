package vn.wtd.cyberalarm;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/**
 * Mỗi giờ (khi có mạng) tải bài học mới và feed Radar, để sáng ra có sẵn kể cả khi mất mạng,
 * và tin gấp được báo trong vòng khoảng một giờ.
 */
public class FetchJobService extends JobService {
    private static final int OLD_JOB_ID = 4242; // bản cũ chạy mỗi 4 giờ
    private static final int JOB_ID = 4243;

    public static void ensureScheduled(Context ctx) {
        JobScheduler js = ctx.getSystemService(JobScheduler.class);
        if (js == null) return;
        if (js.getPendingJob(OLD_JOB_ID) != null) js.cancel(OLD_JOB_ID);
        if (js.getPendingJob(JOB_ID) != null) return;
        JobInfo job = new JobInfo.Builder(JOB_ID, new ComponentName(ctx, FetchJobService.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(60L * 60 * 1000)
                .setPersisted(true)
                .build();
        try {
            js.schedule(job);
        } catch (Exception ignored) {
        }
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        new Thread(() -> {
            Context app = getApplicationContext();
            try {
                DailyFetcher.fetch(app);
                RadarFetcher.fetch(app);
                CyberWidget.refresh(app);
            } finally {
                jobFinished(params, false);
            }
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }
}
