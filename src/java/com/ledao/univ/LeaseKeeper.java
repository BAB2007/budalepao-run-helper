package com.ledao.univ;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;

import org.json.JSONObject;

import java.util.List;

/**
 * 令牌保活常驻前台服务（v5.0.24 起；v5.0.37 按用户要求恢复旧方案）。
 *
 * 三路兜底：
 *   1. 本服务每 15 分钟巡检一次，距上次提取/续期超过 12 小时就续
 *   2. JobScheduler（LeaseJobService，jobId 8101，12 小时周期，persisted）
 *   3. AlarmManager（LeaseAlarmReceiver，12 小时 setAndAllowWhileIdle）
 * 续期成功 → TokenLease.afterRenew 落盘 + AutoLock 锁死步道乐跑；101/102 → 解锁。
 */
public class LeaseKeeper extends Service {
    private static final String TAG = "LedaoTester";
    public static final String CHANNEL = "ledao_lease";
    public static final int NOTI_ID = 8802;
    public static final int JOB_ID = 8101;
    public static final String PKG_LEDAO = "com.lptiyu.tanke";
    private static final String SP = "ledao";
    private static final long TICK_MS = 15 * 60 * 1000L;     // 900000
    private static final long FIRST_DELAY_MS = 10000L;
    private static final long KEEPALIVE_MS = 12 * 60 * 60 * 1000L;  // 43200000

    static final Ledao.Log BG_LOG = new Ledao.Log() {
        @Override
        public void log(String s) {
            try {
                MainActivity.onLeaseLog(s);
            } catch (Throwable unused) {
            }
        }

        @Override
        public void onFaceDone(double d, boolean z, int i, String s) {
        }

        @Override
        public void onFaceInvalid(double d, double d2) {
        }

        @Override
        public void onFacePre(boolean z, int i, String s) {
        }

        @Override
        public void onFaceScan(double d) {
        }

        @Override
        public void onFlash(String s, boolean z) {
        }

        @Override
        public void onKeyPoints(List<double[]> list, List<String> list2) {
        }

        @Override
        public void onPlan(List<double[]> list, List<double[]> list2) {
        }

        @Override
        public void onRoute(List<double[]> list, List<double[]> list2, double d, double d2, int i) {
        }

        @Override
        public void onRoute(List<double[]> list, List<double[]> list2, double d, double d2, int i, double d3) {
        }

        @Override
        public void onTermStats(int i, int i2) {
        }

        @Override
        public void onTick(double d, double d2, long j, int i) {
        }
    };

    public static volatile boolean alive = false;
    private static volatile LeaseKeeper inst = null;
    private static volatile String notiText = "令牌保活已开启";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (!alive) return;
            try {
                ensureKeepAlive(LeaseKeeper.this, "15 分钟巡检");
            } catch (Throwable th) {
                Log.w(TAG, "[保活] 巡检出错：" + String.valueOf(th));
            }
            handler.postDelayed(this, TICK_MS);
        }
    };

    public static String statusLine(Context context) {
        if (context == null) return "";
        TokenLease.init(context);
        StringBuilder sb = new StringBuilder("令牌保活：");
        if (hasRefreshToken(context)) {
            sb.append(alive ? "常驻中" : "未常驻");
            long fresh = TokenLease.freshAt();
            if (fresh > 0) {
                sb.append(" · 上次").append(TokenLease.renewedAt < TokenLease.extractAt ? "提取 " : "续期 ");
                sb.append(TokenLease.spanText(TokenLease.ageMs())).append("前");
            }
            if (TokenLease.renewCount > 0) {
                sb.append(" · 累计续 ").append(TokenLease.renewCount).append(" 次");
            }
            if (TokenLease.renewFailAt > 0) {
                sb.append(" · 上次续期失败(")
                        .append(TokenLease.spanText(System.currentTimeMillis() - TokenLease.renewFailAt))
                        .append("前)");
            }
        } else {
            sb.append(alive ? "常驻中" : "未常驻");
            sb.append(" · 没有续期令牌（点「提取令牌」）");
        }
        sb.append("\n自动锁死：").append(AutoLock.isAutoEnabled(context) ? "开" : "关");
        sb.append(" · 步道乐跑：").append(ledaoLockText(context));
        sb.append("（点这里查看）");
        return sb.toString();
    }

    public static String buildStatusText(Context context) {
        TokenLease.init(context);
        if (hasRefreshToken(context)) {
            StringBuilder sb = new StringBuilder();
            long fresh = TokenLease.freshAt();
            if (fresh > 0) {
                sb.append("保活中 · 上次").append(TokenLease.renewedAt < TokenLease.extractAt ? "提取 " : "续期 ");
                sb.append(TokenLease.spanText(TokenLease.ageMs())).append("前");
                if (TokenLease.renewCount > 0) {
                    sb.append(" · 累计续 ").append(TokenLease.renewCount).append(" 次");
                }
                sb.append(" · 每 12 小时自动续");
            } else {
                sb.append("刚开启 · 还没续过 · 每 12 小时自动续一次");
            }
            if (TokenLease.renewFailAt > 0) {
                sb.append(" · 上次续期失败（")
                        .append(TokenLease.spanText(System.currentTimeMillis() - TokenLease.renewFailAt))
                        .append("前）");
            }
            return sb.toString();
        }
        return "还没有续期令牌 —— 点「提取令牌」取一次完整身份";
    }

    public static boolean hasRefreshToken(Context context) {
        try {
            String ident = context.getSharedPreferences(SP, 0).getString("ident", "");
            return ident != null && ident.contains("refresh_token=");
        } catch (Throwable unused) {
            return false;
        }
    }

    public static String ledaoLockText(Context context) {
        int state = ledaoState(context);
        if (state == 2) return "已停用（不会再自己刷令牌）";
        if (state == 1) return "仍可启动（可能把令牌顶成 102）";
        if (state == 0) return "本机没装";
        return "状态未知";
    }

    public static int ledaoState(Context context) {
        return AutoLock.ledaoState(context);
    }

    /** 当前在跑步 / 抓包（这两段时间不后台续期，避免轮换冲突） */
    static boolean busy() {
        try {
            return MainActivity.isRunActive() || LocalProxy.listening();
        } catch (Throwable unused) {
            return false;
        }
    }

    public static void ensureKeepAlive(Context context, String reason) {
        if (context == null) return;
        Context app = context.getApplicationContext();
        TokenLease.init(app);
        if (!hasRefreshToken(app)) {
            updateNoti(app);
            return;
        }
        if (!TokenLease.keepAliveDue()) {
            updateNoti(app);
            return;
        }
        if (busy()) {
            Log.i(TAG, "[保活] 正在跑步/抓包，跳过本轮续期（" + reason + "）");
            return;
        }
        renewAsync(app, reason);
    }

    public static void renewAsync(Context context, final String reason) {
        if (context == null) return;
        final Context app = context.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                renewBlocking(app, reason);
            }
        }, "lease-renew").start();
    }

    /** 同步续期一次（Job / Alarm / 手动都会走到这里）；成功返回 true */
    public static boolean renewBlocking(Context context, String reason) {
        if (context == null) return false;
        Context app = context.getApplicationContext();
        TokenLease.init(app);
        try {
            if (busy()) {
                MainActivity.onLeaseLog("   [保活] 正在跑步/抓包，跳过这次续期（" + reason + "）");
                return false;
            }
            String rawIdent;
            try {
                rawIdent = app.getSharedPreferences(SP, 0).getString("ident", "");
            } catch (Throwable unused) {
                rawIdent = "";
            }
            if (rawIdent == null || rawIdent.trim().length() == 0) {
                MainActivity.onLeaseLog("   [保活] 还没有身份 —— 先去点「📲 提取令牌」（" + reason + "）");
                updateNoti(app);
                return false;
            }
            Ledao ledao = new Ledao(BG_LOG);
            ledao.parseIdentity(rawIdent);
            if (!ledao.ident().containsKey("refresh_token")) {
                MainActivity.onLeaseLog("   [保活] 这份身份里没有 refresh_token —— 这一场用完就得重新提取（" + reason + "）");
                updateNoti(app);
                return false;
            }
            long start = System.currentTimeMillis();
            JSONObject r = null;
            try {
                r = ledao.refreshToken();
            } catch (Throwable th) {
                MainActivity.onLeaseLog("   [令牌] 后台续期异常：" + Err.one(th));
            }
            int status = r != null ? r.optInt("status") : -1;
            long ms = System.currentTimeMillis() - start;
            if (status == 1) {
                MainActivity.onLeaseRenewed(TokenLease.flat(ledao.ident()));
                MainActivity.onLeaseLog("   [令牌] 后台自动续期成功 ✅（" + reason + "，" + ms
                        + " ms，新令牌已落盘，累计续 " + TokenLease.renewCount + " 次）");
                AutoLock.lockInternal(app, "后台续期成功");
                updateNoti(app);
                MainActivity.onLeaseStateChanged();
                return true;
            }
            String tail = (status == 101 || status == 102) ? " —— 令牌已被顶掉/失效，请重新提取一次" : "";
            MainActivity.onLeaseLog("   [令牌] 后台自动续期失败（" + reason + "，status=" + status + "，" + ms + " ms）" + tail);
            if (status == 101 || status == 102) {
                AutoLock.unlockInternal(app, "续期失败 status=" + status);
            }
            updateNoti(app);
            MainActivity.onLeaseStateChanged();
            return false;
        } catch (Throwable th) {
            Log.e(TAG, "[保活] 续期异常：" + String.valueOf(th));
            return false;
        }
    }

    public static void schedule(Context context) {
        if (context == null) return;
        Context app = context.getApplicationContext();
        try {
            scheduleAlarm(app);
            JobScheduler js = (JobScheduler) app.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js != null) {
                List<JobInfo> jobs = js.getAllPendingJobs();
                if (jobs != null) {
                    for (JobInfo j : jobs) {
                        if (j.getId() == JOB_ID) return;
                    }
                }
                js.schedule(new JobInfo.Builder(JOB_ID, new ComponentName(app, LeaseJobService.class))
                        .setPeriodic(KEEPALIVE_MS)
                        .setPersisted(true)
                        .build());
            }
        } catch (Throwable th) {
            Log.e(TAG, "[保活] ❌ JobScheduler 登记失败：" + String.valueOf(th));
        }
    }

    public static void scheduleAlarm(Context context) {
        if (context == null) return;
        try {
            Context app = context.getApplicationContext();
            AlarmManager am = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            PendingIntent pi = PendingIntent.getBroadcast(app, 0,
                    new Intent(app, LeaseAlarmReceiver.class), 201326592);
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + KEEPALIVE_MS, pi);
        } catch (Throwable th) {
            Log.e(TAG, "[保活] ❌ 闹钟登记失败：" + String.valueOf(th));
        }
    }

    public static void start(Context context) {
        if (context == null) return;
        try {
            Context app = context.getApplicationContext();
            Intent i = new Intent(app, LeaseKeeper.class);
            if (Build.VERSION.SDK_INT >= 26) {
                app.startForegroundService(i);
            } else {
                app.startService(i);
            }
        } catch (Throwable th) {
            Log.e(TAG, "[保活] ❌ 起前台服务失败：" + String.valueOf(th));
        }
    }

    public static void stop(Context context) {
        alive = false;
        try {
            if (context != null) {
                Context app = context.getApplicationContext();
                app.stopService(new Intent(app, LeaseKeeper.class));
            }
        } catch (Throwable unused) {
        }
    }

    public static void notifyStateChanged(Context context) {
        if (context != null) {
            TokenLease.init(context);
            updateNoti(context);
        }
    }

    static void updateNoti(Context context) {
        try {
            notiText = buildStatusText(context.getApplicationContext());
            refreshNotification();
        } catch (Throwable unused) {
        }
    }

    public static void refreshNotification() {
        try {
            LeaseKeeper s = inst;
            if (s != null) {
                s.goForeground();
            }
        } catch (Throwable unused) {
        }
    }

    private void goForeground() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (Build.VERSION.SDK_INT >= 26 && nm != null && nm.getNotificationChannel(CHANNEL) == null) {
                NotificationChannel ch = new NotificationChannel(CHANNEL, "令牌保活", NotificationManager.IMPORTANCE_LOW);
                ch.setShowBadge(false);
                ch.enableVibration(false);
                ch.setSound(null, null);
                nm.createNotificationChannel(ch);
            }
            PendingIntent pi = PendingIntent.getActivity(this, 0,
                    new Intent(this, MainActivity.class), 201326592);
            Notification.Builder b;
            if (Build.VERSION.SDK_INT >= 26) {
                b = new Notification.Builder(this, CHANNEL);
            } else {
                b = new Notification.Builder(this);
            }
            b.setContentTitle("令牌保活 · 步道乐跑助手")
                    .setContentText(notiText)
                    .setSmallIcon(17301634)
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setContentIntent(pi);
            Notification n = b.build();
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTI_ID, n, 1);
            } else {
                startForeground(NOTI_ID, n);
            }
        } catch (Throwable th) {
            Log.e(TAG, "[保活] ❌ 前台通知没起来：" + String.valueOf(th));
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        inst = this;
        TokenLease.init(this);
        try {
            notiText = buildStatusText(this);
            goForeground();
        } catch (Throwable th) {
            Log.e(TAG, "[保活] ❌ onCreate 前台通知没起来：" + String.valueOf(th));
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        alive = true;
        inst = this;
        TokenLease.init(this);
        try {
            notiText = buildStatusText(this);
            goForeground();
        } catch (Throwable th) {
            Log.e(TAG, "[保活] ❌ 常驻通知没起来：" + String.valueOf(th));
        }
        handler.removeCallbacks(ticker);
        handler.postDelayed(ticker, TICK_MS);
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                try {
                    ensureKeepAlive(LeaseKeeper.this, "服务启动");
                } catch (Throwable th) {
                    Log.w(TAG, "[保活] 启动巡检出错：" + String.valueOf(th));
                }
            }
        }, FIRST_DELAY_MS);
        schedule(this);
        MainActivity.onLeaseStateChanged();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        alive = false;
        inst = null;
        handler.removeCallbacksAndMessages(null);
        try {
            stopForeground(true);
        } catch (Throwable unused) {
        }
        super.onDestroy();
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        Log.i(TAG, "[保活] 任务被划掉了 —— 常驻服务继续（令牌照样自动续期）");
        super.onTaskRemoved(rootIntent);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
