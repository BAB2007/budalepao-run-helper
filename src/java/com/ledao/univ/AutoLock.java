package com.ledao.univ;

import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/**
 * 自动锁死步道乐跑（v5.0.25 起；v5.0.37 按用户要求恢复旧方案）。
 *
 * 为什么需要锁：步道乐跑自己冷启动会调 Login/RefreshToken，refresh_token 是轮换制；
 * 助手这边也续期时，谁后刷新谁有效、另一边的 refresh_token 立刻作废（102）。
 * 所以旧方案是「助手续期 + 续期验证成功后把步道乐跑停用，需要重新提取时再解锁」。
 *
 * 锁死能力优先级：
 *   1. Device Owner（一次性 ADB：dpm set-device-owner com.ledao.univ/.LedaoDeviceAdminReceiver）
 *   2. root（su 可用 → pm disable-user / pm enable）
 *   3. 都没有 → 不自动锁，提示手动命令
 */
public final class AutoLock {
    private static final String TAG = "LedaoTester";
    private static final String PKG = "com.lptiyu.tanke";
    private static final String SP = "ledao";
    private static final String SP_STATE = "ledao_lease";
    private static final String K_AUTO = "auto_lock";
    private static final Object LOCK = new Object();

    /** 0=还没探测，1=root 可用，-1=不可用 */
    private static volatile int rootState = 0;
    private static volatile boolean noCapLog = false;

    private AutoLock() {
    }

    /** 探测能力（后台线程；只跑一次 su -c id，结果缓存） */
    public static void probeAsync(Context context) {
        if (context == null) return;
        final Context app = context.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    boolean doOwner = isDeviceOwner(app);
                    boolean root = rootAvailable(app);
                    String cap = capabilityText(app);
                    Log.i(TAG, "[自动锁] 能力检测：设备所有者=" + doOwner + " root=" + root + " → " + cap);
                } catch (Throwable th) {
                    Log.w(TAG, "[自动锁] 能力检测出错：" + String.valueOf(th));
                }
                MainActivity.onLeaseStateChanged();
            }
        }, "auto-lock-probe").start();
    }

    public static boolean isDeviceOwner(Context context) {
        try {
            DevicePolicyManager dpm = (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
            return dpm != null && dpm.isDeviceOwnerApp(context.getPackageName());
        } catch (Throwable unused) {
            return false;
        }
    }

    public static boolean rootAvailable(Context context) {
        if (rootState == 0) {
            boolean ok = false;
            try {
                String out = runSu("id");
                ok = out != null && out.contains("uid=0");
            } catch (Throwable unused) {
                ok = false;
            }
            rootState = ok ? 1 : -1;
            return ok;
        }
        return rootState == 1;
    }

    public static String capabilityText(Context context) {
        if (isDeviceOwner(context)) {
            return "设备所有者 ✅（可自动锁 / 解锁）";
        }
        if (rootState == 1) {
            return "root ✅（su 可用，可自动锁 / 解锁）";
        }
        if (rootState == -1) {
            return "未启用（普通非 root 手机：一次性 ADB 设设备所有者，或用手动命令）";
        }
        return "检测中…（设备所有者 / root）";
    }

    /** v5.0.34：弹窗里的短版能力文字 */
    public static String capabilityShortText(Context context) {
        if (isDeviceOwner(context)) return "设备所有者 ✅";
        if (rootState == 1) return "root ✅";
        if (rootState == -1) return "未启用";
        return "检测中…";
    }

    public static boolean isAutoEnabled(Context context) {
        try {
            return context.getSharedPreferences(SP, 0).getBoolean(K_AUTO, true);
        } catch (Throwable unused) {
            return true;
        }
    }

    public static void setAutoEnabled(Context context, boolean enabled) {
        try {
            context.getSharedPreferences(SP, 0).edit().putBoolean(K_AUTO, enabled).apply();
        } catch (Throwable unused) {
        }
    }

    /**
     * 步道乐跑当前状态：
     *   2 = 已锁死（隐藏 / 停用）
     *   1 = 可启动
     *   0 = 没装
     *  -1 = 未知
     */
    public static int ledaoState(Context context) {
        if (context == null) return -1;
        try {
            if (isDeviceOwner(context)) {
                DevicePolicyManager dpm = (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
                ComponentName admin = new ComponentName(context, LedaoDeviceAdminReceiver.class);
                if (dpm != null && dpm.isApplicationHidden(admin, PKG)) {
                    return 2;
                }
            }
        } catch (Throwable unused) {
        }
        try {
            PackageManager pm = context.getPackageManager();
            try {
                pm.getPackageInfo(PKG, 0);
            } catch (PackageManager.NameNotFoundException e) {
                return 0;
            }
            int setting = pm.getApplicationEnabledSetting(PKG);
            if (setting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                    || setting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
                    || setting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED) {
                return 2;
            }
            return 1;
        } catch (Throwable unused) {
            return -1;
        }
    }

    /** 锁死步道乐跑（受 auto_lock 开关控制；已锁直接算成功） */
    public static boolean lockInternal(Context context, String reason) {
        if (context == null) return false;
        Context app = context.getApplicationContext();
        if (!isAutoEnabled(app)) {
            Log.i(TAG, "[自动锁] 自动锁死开关是关的 —— 不锁（" + reason + "）");
            return false;
        }
        int state = ledaoState(app);
        if (state == 0) {
            Log.i(TAG, "[自动锁] 本机没装步道乐跑 —— 不用锁（" + reason + "）");
            return false;
        }
        if (state == 2) {
            return true;
        }
        boolean ok;
        if (isDeviceOwner(app)) {
            ok = doSetHidden(app, true);
        } else if (rootAvailable(app)) {
            ok = runSu("pm disable-user --user 0 " + PKG) != null;
        } else {
            logNoCapability(app, "锁死");
            return false;
        }
        if (!ok) {
            MainActivity.onLeaseLog("   [自动锁] ⚠ 锁死步道乐跑没成功（" + reason + "）—— 详见 logcat LedaoTester");
            return false;
        }
        MainActivity.onLeaseLog("   [自动锁] 🔒 已自动锁死步道乐跑（" + reason + "）—— 防误触，它不会再自己刷令牌把会话顶掉");
        try {
            app.getSharedPreferences(SP_STATE, 0).edit()
                    .putBoolean("auto_locked", true)
                    .putLong("auto_locked_at", System.currentTimeMillis())
                    .apply();
        } catch (Throwable unused) {
        }
        LeaseKeeper.updateNoti(app);
        MainActivity.onLeaseStateChanged();
        return true;
    }

    /** 解开步道乐跑（提取令牌 / 重新登录前用；本来没锁也算成功） */
    public static boolean unlockInternal(Context context, String reason) {
        if (context == null) return false;
        Context app = context.getApplicationContext();
        int state = ledaoState(app);
        if (state != 2) {
            return true;
        }
        boolean ok;
        if (isDeviceOwner(app)) {
            ok = doSetHidden(app, false);
        } else if (rootAvailable(app)) {
            ok = runSu("pm enable " + PKG) != null;
        } else {
            logNoCapability(app, "解锁");
            return false;
        }
        if (!ok) {
            MainActivity.onLeaseLog("   [自动锁] ⚠ 解锁步道乐跑没成功（" + reason + "）");
            return false;
        }
        MainActivity.onLeaseLog("   [自动锁] 🔓 已解开步道乐跑（" + reason + "）");
        try {
            app.getSharedPreferences(SP_STATE, 0).edit().putBoolean("auto_locked", false).apply();
        } catch (Throwable unused) {
        }
        LeaseKeeper.updateNoti(app);
        MainActivity.onLeaseStateChanged();
        return true;
    }

    /** 异步解锁（提取令牌入口调） */
    public static void unlockAsync(Context context, final String reason) {
        if (context == null) return;
        final Context app = context.getApplicationContext();
        if (ledaoState(app) != 2) return;
        new Thread(new Runnable() {
            @Override
            public void run() {
                unlockInternal(app, reason);
            }
        }, "auto-unlock").start();
    }

    /** 先解锁再执行（自动打开步道乐跑前用；没锁就直接回调） */
    public static void unlockThen(Context context, final Runnable onMain) {
        if (context == null) {
            if (onMain != null) onMain.run();
            return;
        }
        final Context app = context.getApplicationContext();
        final Handler main = new Handler(Looper.getMainLooper());
        if (ledaoState(app) == 2) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    unlockInternal(app, "自动打开步道乐跑前先解锁");
                    if (onMain != null) main.post(onMain);
                }
            }, "auto-unlock-open").start();
        } else if (onMain != null) {
            main.post(onMain);
        }
    }

    /** 延迟一会儿再验证续期并决定锁/解锁（后台线程） */
    public static void verifyThenLock(Context context, final String reason, final long delayMs, final Runnable onDone) {
        if (context == null) return;
        final Context app = context.getApplicationContext();
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (delayMs > 0) {
                        Thread.sleep(delayMs);
                    }
                } catch (Throwable unused) {
                }
                try {
                    verifyAndAct(app, reason);
                } catch (Throwable th) {
                    Log.w(TAG, "[自动锁] 验证续期异常：" + String.valueOf(th));
                }
                if (onDone != null) {
                    main.post(onDone);
                }
            }
        }, "auto-lock-verify").start();
    }

    /**
     * 续期验证：拿当前身份调一次 Login/RefreshToken。
     *   status=1     → 能续：落盘新令牌 + 自动锁死步道乐跑
     *   status=101/2 → 续不了：解锁（方便重新登录），并尝试恢复提取前的备份
     *   其他         → 暂时无法确认：这次不新增锁
     */
    private static void verifyAndAct(Context context, String reason) {
        TokenLease.init(context);
        Ledao ledao = new Ledao(LeaseKeeper.BG_LOG);
        ledao.parseIdentity(readSpIdent(context));
        boolean restored = false;
        if (!ledao.ident().containsKey("refresh_token") && restorePreExtractBackup(context)) {
            restored = true;
            MainActivity.onLeaseLog("   [自动锁] 这次只截到半份（没 refresh_token）—— 已把「提取令牌」之前那份身份恢复回来");
        }
        if (restored) {
            ledao = new Ledao(LeaseKeeper.BG_LOG);
            ledao.parseIdentity(readSpIdent(context));
        }
        if (!ledao.ident().containsKey("refresh_token")) {
            TokenLease.noteExtract();
            MainActivity.onLeaseLog("   [自动锁] 没有 refresh_token —— 续不了期 → 不锁死步道乐跑（" + reason + "）");
            unlockInternal(context, "没有续期令牌");
            return;
        }
        long renewed = TokenLease.renewedAt;
        if (renewed > 0 && System.currentTimeMillis() - renewed < 10000L && TokenLease.renewFailAt == 0) {
            MainActivity.onLeaseLog("   [自动锁] 刚续过（10 秒内）—— 不再重复续，直接确认锁死");
            lockInternal(context, "续期令牌可用（刚续过）");
            LeaseKeeper.updateNoti(context);
            return;
        }
        long start = System.currentTimeMillis();
        JSONObject r = null;
        try {
            r = ledao.refreshToken();
        } catch (Throwable th) {
            MainActivity.onLeaseLog("   [自动锁] 续期验证抛异常：" + Err.one(th));
        }
        int status = r != null ? r.optInt("status") : -1;
        long ms = System.currentTimeMillis() - start;
        if (status == 1) {
            String newIdent = TokenLease.flat(ledao.ident());
            TokenLease.noteExtract();
            clearPreExtractBackup(context);
            MainActivity.onLeaseRenewed(newIdent);
            MainActivity.onLeaseLog("   [自动锁] 续期验证成功 ✅（" + reason + "，" + ms + " ms）—— 这个 refresh_token 可以沿用续期 → 自动锁死步道乐跑");
            lockInternal(context, "续期验证成功");
        } else if (status == 101 || status == 102) {
            MainActivity.onLeaseLog("   [自动锁] 续期返回 " + status + "：令牌已失效/被顶掉，续不了 → 不锁死（已解开，方便重新登录步道乐跑）");
            if (restorePreExtractBackup(context)) {
                MainActivity.onLeaseLog("   [自动锁] 这次截到的其实是本体手里的旧令牌 —— 已把「提取令牌」之前那份身份恢复回来，好链没丢");
            }
            unlockInternal(context, "续期失败 status=" + status);
        } else {
            MainActivity.onLeaseLog("   [自动锁] 续期验证未成功（status=" + status + "，" + ms + " ms）—— 无法确认能不能续 → 这次不锁死");
            LeaseKeeper.updateNoti(context);
            return;
        }
        LeaseKeeper.updateNoti(context);
    }

    private static boolean doSetHidden(Context context, boolean hidden) {
        try {
            DevicePolicyManager dpm = (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
            ComponentName admin = new ComponentName(context, LedaoDeviceAdminReceiver.class);
            boolean ok = dpm != null && dpm.setApplicationHidden(admin, PKG, hidden);
            Log.i(TAG, "[自动锁] setApplicationHidden(" + PKG + "," + hidden + ") → " + ok);
            return ok;
        } catch (Throwable th) {
            Log.e(TAG, "[自动锁] setApplicationHidden 失败：" + String.valueOf(th));
            return false;
        }
    }

    private static String runSu(String cmd) {
        Process p = null;
        try {
            p = new ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start();
            StringBuilder sb = new StringBuilder();
            BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream(), "UTF-8"));
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
            int code = p.waitFor();
            String out = sb.toString().trim();
            Log.i(TAG, "[自动锁] su -c " + cmd + " → exit=" + code + " out=" + out);
            return code == 0 ? sb.toString() : null;
        } catch (Throwable th) {
            Log.i(TAG, "[自动锁] su 不可用：" + String.valueOf(th));
            return null;
        } finally {
            if (p != null) {
                try {
                    p.destroy();
                } catch (Throwable unused) {
                }
            }
        }
    }

    private static void logNoCapability(Context context, String what) {
        if (!noCapLog) {
            noCapLog = true;
            MainActivity.onLeaseLog("   [自动锁] 没有自动" + what + "能力：已 root 的手机授权 su 后自动生效；普通手机需先设为设备所有者");
        }
    }

    private static String readSpIdent(Context context) {
        try {
            String s = context.getSharedPreferences(SP, 0).getString("ident", "");
            return s == null ? "" : s;
        } catch (Throwable unused) {
            return "";
        }
    }

    private static void clearPreExtractBackup(Context context) {
        try {
            context.getSharedPreferences(SP_STATE, 0).edit().remove("pre_extract_ident").apply();
        } catch (Throwable unused) {
        }
    }

    /** 提取失败（只截到旧令牌/半份身份）时，把提取前那份好链恢复回来 */
    private static boolean restorePreExtractBackup(Context context) {
        try {
            String rawBackup = context.getSharedPreferences(SP_STATE, 0).getString("pre_extract_ident", "");
            String rawCur = context.getSharedPreferences(SP, 0).getString("ident", "");
            String backup = Ledao.sanitizeIdent(rawBackup);
            String cur = Ledao.sanitizeIdent(rawCur);
            if (backup.length() == 0) {
                return false;
            }
            if (!backup.equals(cur)) {
                context.getSharedPreferences(SP, 0).edit().putString("ident", backup).apply();
                MainActivity.onLeaseRenewed(backup);
                clearPreExtractBackup(context);
                return true;
            }
            clearPreExtractBackup(context);
            return false;
        } catch (Throwable unused) {
            return false;
        }
    }
}
