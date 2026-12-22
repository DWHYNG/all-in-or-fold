package com.dwhyng.allinorfold;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

public class PriceJob extends JobService {
    static final int PERIODIC = 4101, NOW = 4102;

    static void schedule(Context c) {
        try {
            JobScheduler js = c.getSystemService(JobScheduler.class);
            if (js.getPendingJob(PERIODIC) != null) return;
            js.schedule(new JobInfo.Builder(PERIODIC, new ComponentName(c, PriceJob.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(30 * 60 * 1000L)
                    .setPersisted(true)
                    .build());
        } catch (Exception ignored) { }
    }

    static void runNow(Context c) {
        try {
            JobScheduler js = c.getSystemService(JobScheduler.class);
            js.schedule(new JobInfo.Builder(NOW, new ComponentName(c, PriceJob.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .build());
        } catch (Exception ignored) { }
    }

    static void cancelAll(Context c) {
        try { c.getSystemService(JobScheduler.class).cancelAll(); } catch (Exception ignored) { }
    }

    @Override
    public boolean onStartJob(final JobParameters params) {
        new Thread(() -> {
            try { Updater.refresh(getApplicationContext()); } catch (Exception ignored) { }
            jobFinished(params, false);
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) { return true; }
}
