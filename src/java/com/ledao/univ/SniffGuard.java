package com.ledao.univ;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

/* loaded from: classes.dex */
public class SniffGuard extends Service {
    public static final String CHANNEL = "ledao_sniff";
    public static final int NOTI_ID = 8801;
    public static volatile boolean alive = false;
    private static volatile SniffGuard inst = null;
    private static volatile String notiText = "抓包进行中，跑步期间请勿关闭本应用";
    public static volatile boolean runMode = false;

    private void goForeground() {
        NotificationManager notificationManager;
        if (Build.VERSION.SDK_INT >= 26 && (notificationManager = (NotificationManager) getSystemService("notification")) != null && notificationManager.getNotificationChannel(CHANNEL) == null) {
            NotificationChannel notificationChannel = new NotificationChannel(CHANNEL, "跑步守护", 2);
            notificationChannel.setShowBadge(false);
            notificationChannel.enableVibration(false);
            notificationChannel.setSound(null, null);
            notificationManager.createNotificationChannel(notificationChannel);
        }
        PendingIntent activity = PendingIntent.getActivity(this, 0, new Intent(this, (Class<?>) MainActivity.class), 201326592);
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        builder.setContentTitle(runMode ? "跑步进行中 · 助手在后台记录" : "正在记录跑步数据").setContentText(notiText).setSmallIcon(android.R.drawable.stat_sys_download_done).setOngoing(true).setOnlyAlertOnce(true).setContentIntent(activity);
        startForegroundCompat(builder.build());
    }

    public static void setText(Context context, String str) {
        if (str == null || str.length() == 0) {
            str = runMode ? "跑步进行中 —— 请让屏幕保持亮着，别退出助手" : "抓包进行中，跑步期间请勿关闭本应用";
        }
        notiText = str;
        SniffGuard sniffGuard = inst;
        if (sniffGuard != null) {
            try {
                sniffGuard.goForeground();
            } catch (Throwable unused) {
            }
        }
    }

    public static void start(Context context) {
        try {
            Intent intent = new Intent(context, (Class<?>) SniffGuard.class);
            if (Build.VERSION.SDK_INT >= 26) {
                context.startForegroundService(intent);
            } else {
                context.startService(intent);
            }
        } catch (Throwable th) {
            Log.e("LedaoTester", "[后台] ❌ 起前台服务失败：" + String.valueOf(th));
            RunLog.append("[后台] ❌ 起前台服务失败（" + String.valueOf(th) + "）");
        }
    }

    private void startForegroundCompat(Notification notification) {
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTI_ID, notification, 1);
        } else {
            startForeground(NOTI_ID, notification);
        }
    }

    public static void stop(Context context) {
        alive = false;
        try {
            context.stopService(new Intent(context, (Class<?>) SniffGuard.class));
        } catch (Throwable unused) {
        }
    }

    @Override // android.app.Service
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override // android.app.Service
    public void onCreate() {
        super.onCreate();
        inst = this;
    }

    @Override // android.app.Service
    public void onDestroy() {
        alive = false;
        inst = null;
        try {
            stopForeground(true);
        } catch (Throwable unused) {
        }
        super.onDestroy();
    }

    @Override // android.app.Service
    public int onStartCommand(Intent intent, int i, int i2) {
        alive = true;
        inst = this;
        try {
            goForeground();
        } catch (Throwable th) {
            Log.e("LedaoTester", "[后台] ❌ 前台服务没起来：" + String.valueOf(th));
            RunLog.append("[后台] ❌ 前台服务没起来（" + String.valueOf(th) + "）—— 没有它，切走以后系统随时可能把助手冻住；到首页把「📌 迷你小窗」开上，能顶很大一部分");
        }
        return 1;
    }

    @Override // android.app.Service
    public void onTaskRemoved(Intent intent) {
        Log.i("LedaoTester", "[后台] 任务被划掉了 —— 跑步线程与前台服务继续（这是设计好的，重新打开 App 就能看见它还在跑）");
        super.onTaskRemoved(intent);
    }
}
