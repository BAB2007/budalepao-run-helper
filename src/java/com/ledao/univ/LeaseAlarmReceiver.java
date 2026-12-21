package com.ledao.univ;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/** AlarmManager 兜底：12 小时闹钟到点续期一次，并重定下一个 12 小时闹钟 */
public class LeaseAlarmReceiver extends BroadcastReceiver {
    private static final String TAG = "LedaoTester";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null) return;
        final Context app = context.getApplicationContext();
        final PendingResult pr = goAsync();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    TokenLease.init(app);
                    Log.i(TAG, "[保活] AlarmManager 闹钟到点（距上次 "
                            + TokenLease.spanText(TokenLease.ageMs()) + "）");
                    if (TokenLease.keepAliveDue() && !LeaseKeeper.busy()) {
                        LeaseKeeper.renewBlocking(app, "AlarmManager 定时");
                    }
                } catch (Throwable th) {
                    Log.w(TAG, "[保活] 闹钟续期异常：" + String.valueOf(th));
                }
                try {
                    LeaseKeeper.scheduleAlarm(app);
                } catch (Throwable unused) {
                }
                try {
                    if (pr != null) pr.finish();
                } catch (Throwable unused) {
                }
            }
        }, "lease-alarm").start();
    }
}
