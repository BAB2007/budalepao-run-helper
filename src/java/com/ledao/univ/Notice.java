package com.ledao.univ;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.service.notification.StatusBarNotification;
import android.util.Log;

/* loaded from: classes.dex */
public final class Notice {
    /** ★ v5.0.49：换新频道 id —— 老频道已被系统记成「高优先级 + 震动」，同 id 改不动 */
    private static final String CH_ID = "ledao_run_alert_silent";
    private static final CharSequence CH_NAME = "跑步提醒";
    private static final int NOTIFY_ID = 8801;
    private static volatile boolean channelReady = false;

    private Notice() {
    }

    public static void clear(Context context) {
        if (context == null) {
            return;
        }
        try {
            NotificationManager notificationManager = (NotificationManager) context.getSystemService("notification");
            if (notificationManager != null) {
                notificationManager.cancel(8801);
            }
        } catch (Throwable unused) {
        }
    }

    public static void ensureChannel(Context context) {
        if (channelReady || context == null) {
            return;
        }
        if (Build.VERSION.SDK_INT < 26) {
            channelReady = true;
            return;
        }
        try {
            NotificationManager notificationManager = (NotificationManager) context.getSystemService("notification");
            if (notificationManager == null) {
                return;
            }
            /* ★ v5.0.49：静默频道 —— 低优先级、无提示音、不震动、不亮灯 */
            NotificationChannel notificationChannel = new NotificationChannel(CH_ID, CH_NAME, NotificationManager.IMPORTANCE_LOW);
            notificationChannel.setDescription("跑步过程中出错时提醒你（静默：不响不震，不影响正在跑的记录）");
            notificationChannel.setLockscreenVisibility(0);
            notificationChannel.setSound(null, null);
            notificationChannel.enableVibration(false);
            notificationChannel.enableLights(false);
            notificationManager.createNotificationChannel(notificationChannel);
            channelReady = true;
        } catch (Throwable unused) {
        }
    }

    public static void error(Context context, String str, String str2, String str3) {
        if (context == null) {
            return;
        }
        try {
            ensureChannel(context);
            NotificationManager notificationManager = (NotificationManager) context.getSystemService("notification");
            if (notificationManager == null) {
                return;
            }
            Notification.Builder builder = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(context, CH_ID) : new Notification.Builder(context);
            builder.setSmallIcon(R.drawable.ic_notify_alert);
            builder.setContentTitle(str == null ? "跑步出错了" : str);
            builder.setContentText(firstLine(str2));
            builder.setStyle(new Notification.BigTextStyle().bigText("发生了什么：\n" + safe(str2) + "\n\n下一步该做什么：\n" + safe(str3)));
            builder.setAutoCancel(true);
            builder.setShowWhen(true);
            builder.setCategory("err");
            /* ★ v5.0.49：通知保持静默 —— 新系统由上面的静默频道控制，老系统显式清掉声音/震动 */
            builder.setDefaults(0);
            builder.setSound(null);
            builder.setVibrate(null);
            if (Build.VERSION.SDK_INT < 26) {
                builder.setPriority(-1);
            }
            builder.setContentIntent(open(context, 0, "showError"));
            builder.addAction(android.R.drawable.ic_menu_save, "复制日志", open(context, 1, "copyLog"));
            builder.addAction(android.R.drawable.ic_menu_info_details, "看看详情", open(context, 0, "showError"));
            notificationManager.notify(8801, builder.build());
            Log.i("LedaoTester", "[通知] 已发出 —— " + safe(str) + " / " + firstLine(str2));
            verifyPosted(context);
        } catch (Throwable unused) {
        }
    }

    private static String firstLine(String str) {
        String trim = safe(str).trim();
        int indexOf = trim.indexOf(10);
        if (indexOf > 0) {
            trim = trim.substring(0, indexOf).trim();
        }
        if (trim.length() <= 80) {
            return trim;
        }
        return trim.substring(0, 80) + "…";
    }

    static /* synthetic */ void lambda$verifyPosted$0(Context context) {
        NotificationManager notificationManager;
        try {
            Thread.sleep(700L);
            if (Build.VERSION.SDK_INT >= 23 && (notificationManager = (NotificationManager) context.getSystemService("notification")) != null) {
                for (StatusBarNotification statusBarNotification : notificationManager.getActiveNotifications()) {
                    if (statusBarNotification.getId() == 8801) {
                        return;
                    }
                }
                Log.w("LedaoTester", "[通知] ⚠ 系统把这条通知拦掉了（NotificationService: blocked by assistant） —— MIUI 的「通知过滤」会拦新装应用的通知，用户什么都看不到");
                Alerts.noteNotifyBlocked(context);
            }
        } catch (Throwable unused) {
        }
    }

    private static PendingIntent open(Context context, int i, String str) {
        Intent intent = new Intent(context, (Class<?>) MainActivity.class);
        intent.setFlags(805306368);
        intent.putExtra(str, true);
        return PendingIntent.getActivity(context, i, intent, Build.VERSION.SDK_INT >= 23 ? 201326592 : 134217728);
    }

    private static String safe(String str) {
        return str == null ? "" : str;
    }

    private static void verifyPosted(Context context) {
        final Context applicationContext = context.getApplicationContext();
        Thread thread = new Thread(new Runnable() { // from class: com.ledao.univ.Notice$$ExternalSyntheticLambda0
            @Override // java.lang.Runnable
            public final void run() {
                Notice.lambda$verifyPosted$0(applicationContext);
            }
        }, "notice-verify");
        thread.setDaemon(true);
        thread.start();
    }
}
