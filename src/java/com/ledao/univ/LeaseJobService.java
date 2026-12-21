package com.ledao.univ;

import android.app.job.JobParameters;
import android.app.job.JobService;
import android.content.Context;
import android.util.Log;

/** JobScheduler 兜底：每 12 小时叫醒续期一次（进程被杀/重启后也能被系统拉起） */
public class LeaseJobService extends JobService {
    private static final String TAG = "LedaoTester";

    @Override
    public boolean onStartJob(final JobParameters params) {
        final Context c = getApplicationContext();
        try {
            TokenLease.init(c);
        } catch (Throwable unused) {
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    LeaseKeeper.renewBlocking(c, "JobScheduler 定时");
                } catch (Throwable th) {
                    Log.w(TAG, "[保活] JobScheduler 续期异常：" + String.valueOf(th));
                }
                try {
                    jobFinished(params, false);
                } catch (Throwable unused) {
                }
            }
        }, "lease-job").start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return false;
    }
}
