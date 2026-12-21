package com.ledao.univ;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Map;

/**
 * 令牌租约（v5.0.25 起；v5.0.37 按用户要求恢复旧方案）。
 *
 * 旧方案的核心：refresh_token 是轮换制，助手自己调用 Login/RefreshToken 续期，
 * 成功之后把新的一对立刻落盘（SharedPreferences "ledao" → ident），
 * 并由 AutoLock 自动锁死步道乐跑，防止它自己也去刷令牌把会话顶成 102。
 *
 * 时间线：
 *   - FRESH_MS=20 分钟：开跑前 ensureFresh 判断令牌是否还新
 *   - KEEPALIVE_MS=12 小时：后台保活周期（LeaseKeeper / JobScheduler / AlarmManager）
 *   - RETRY_MS=2 分钟：续期失败后的冷却
 *   - RENEW_LOCK：后台任务 / 开跑前 ensureFresh / 请求撞 101-102 自救 串行化，防轮换冲突
 */
public final class TokenLease {
    public static final long FRESH_MS = 20 * 60 * 1000L;          // 1200000
    public static final long KEEPALIVE_MS = 12 * 60 * 60 * 1000L;  // 43200000
    public static final long RETRY_MS = 2 * 60 * 1000L;            // 120000

    private static final String SP = "ledao";
    private static final String SP_STATE = "ledao_lease";
    private static final String K_IDENT = "ident";

    /** 续期要一起落盘的字段（顺序与旧版一致） */
    private static final String[] SAVE_KEYS = {
            "uid", "token", "access_token", "refresh_token", "school_id", "student_num",
            "mobileDeviceId", "mobileModel", "mobileOsVersion", "ostype", "version",
            "version_name", "refresh_expire", "user_id", "role", "card_id", "duid",
            "psid", "oaid", "newMobileDeviceId", "umid", "sim_sign", "sim_code"
    };

    /** 串行锁：所有 Login/RefreshToken 都要进这个锁 */
    public static final Object RENEW_LOCK = new Object();

    private static volatile Context app;
    public static volatile long extractAt = 0L;
    public static volatile long renewedAt = 0L;
    public static volatile long renewFailAt = 0L;
    public static volatile String renewFailWhy = "";
    public static volatile int renewCount = 0;
    public static volatile long refreshExpireAt = 0L;
    /* ★ v5.0.46：登录态（首页绿/红那个点）—— 服务端回 101/102 判失效；提取到新令牌 / 任意接口 status=1 判保活 */
    public static volatile boolean sessionDead = false;
    public static volatile long sessionDeadAt = 0L;
    public static volatile int sessionDeadCode = 0;
    public static volatile String sessionDeadWhy = "";

    private TokenLease() {
    }

    public static void init(Context context) {
        if (context != null) {
            app = context.getApplicationContext();
            restore();
        }
    }

    public static Context appContext() {
        return app;
    }

    private static void restore() {
        try {
            Context c = app;
            if (c == null) return;
            SharedPreferences sp = c.getSharedPreferences(SP_STATE, 0);
            long renewed = sp.getLong("renewed_at", 0L);
            long extracted = sp.getLong("extract_at", 0L);
            int count = sp.getInt("renew_count", 0);
            long expire = sp.getLong("refresh_expire_at", 0L);
            if (expire > 0 && refreshExpireAt == 0) {
                refreshExpireAt = expire;
            }
            if (renewed > renewedAt) renewedAt = renewed;
            if (extracted > extractAt) extractAt = extracted;
            if (count > renewCount) renewCount = count;
            if (sp.getBoolean("session_dead", false)) {
                sessionDead = true;
                sessionDeadAt = sp.getLong("session_dead_at", 0L);
                sessionDeadCode = sp.getInt("session_dead_code", 0);
            }
        } catch (Throwable unused) {
        }
    }

    public static boolean hasIdent(Context c) {
        try {
            String s = c.getSharedPreferences(SP, 0).getString(K_IDENT, "");
            return s != null && s.trim().length() > 0;
        } catch (Throwable unused) {
            return false;
        }
    }

    /** 登录态是否保活：手上有身份，且最近没有被服务端判过 101/102 */
    public static boolean loginAlive(Context c) {
        return c != null && hasIdent(c) && !sessionDead;
    }

    /** 任意接口回了 status=1 / 提取到新令牌 / 续期成功 → 登录态 = 保活（绿） */
    public static void markAlive(String why) {
        boolean changed = sessionDead || sessionDeadAt != 0L || sessionDeadCode != 0;
        sessionDead = false;
        sessionDeadAt = 0L;
        sessionDeadCode = 0;
        sessionDeadWhy = "";
        if (!changed) {
            return;
        }
        Context c = app;
        if (c != null) {
            try {
                c.getSharedPreferences(SP_STATE, 0).edit()
                        .putBoolean("session_dead", false)
                        .putLong("session_dead_at", 0L)
                        .putInt("session_dead_code", 0)
                        .apply();
            } catch (Throwable unused) {
            }
        }
        MainActivity.onLoginStateChanged();
    }

    /** 服务端回 101/102（被顶下线 / 令牌失效）→ 登录态 = 失效（红） */
    public static void markDead(int code, String why) {
        long now = System.currentTimeMillis();
        boolean changed = !sessionDead || sessionDeadCode != code;
        sessionDead = true;
        sessionDeadAt = now;
        sessionDeadCode = code;
        sessionDeadWhy = why == null ? "" : why;
        Context c = app;
        if (c != null) {
            try {
                c.getSharedPreferences(SP_STATE, 0).edit()
                        .putBoolean("session_dead", true)
                        .putLong("session_dead_at", now)
                        .putInt("session_dead_code", code)
                        .apply();
            } catch (Throwable unused) {
            }
        }
        if (changed) {
            MainActivity.onLoginStateChanged();
        }
    }

    /** Map → 落盘用的 ident 串（key=value&...） */
    public static String flat(Map<String, String> ident) {
        if (ident == null) return "";
        StringBuilder sb = new StringBuilder();
        for (String k : SAVE_KEYS) {
            String v = ident.get(k);
            if (v != null && v.length() > 0) {
                if (sb.length() > 0) sb.append('&');
                sb.append(k).append('=').append(v);
            }
        }
        return sb.toString();
    }

    /** 立刻 commit 写 SharedPreferences("ledao").ident，并读回校验 */
    public static boolean persistNow(Map<String, String> ident) {
        try {
            Context c = app;
            if (c == null || ident == null) return false;
            String s = flat(ident);
            if (s.length() == 0) return false;
            SharedPreferences sp = c.getSharedPreferences(SP, 0);
            boolean ok = sp.edit().putString(K_IDENT, s).commit();
            String back = sp.getString(K_IDENT, "");
            return ok && s.equals(back);
        } catch (Throwable unused) {
            return false;
        }
    }

    /**
     * RefreshToken 调用结束后统一走这里：
     *   成功 → 更新 renewedAt/renewCount，立刻落盘新 ident，异步让 AutoLock 锁死步道乐跑
     *   失败 → 记 renewFailAt / renewFailWhy（冷却 2 分钟；101/102 由调用方解锁）
     */
    public static boolean afterRenew(Map<String, String> ident, boolean ok) {
        long now = System.currentTimeMillis();
        if (ok) {
            renewedAt = now;
            renewCount = renewCount + 1;
            renewFailAt = 0L;
            renewFailWhy = "";
            final Context c = app;
            if (c != null) {
                try {
                    c.getSharedPreferences(SP_STATE, 0).edit()
                            .putLong("renewed_at", now)
                            .putInt("renew_count", renewCount)
                            .apply();
                } catch (Throwable unused) {
                }
            }
            boolean persisted = persistNow(ident);
            if (ident != null) {
                noteRefreshExpire(ident.get("refresh_expire"));
            }
            try {
                if (c != null) {
                    new Thread(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                AutoLock.lockInternal(c, "续期成功");
                            } catch (Throwable unused) {
                            }
                        }
                    }, "auto-lock-renew").start();
                }
            } catch (Throwable unused) {
            }
            return persisted;
        } else {
            renewFailAt = now;
            renewFailWhy = "Login/RefreshToken 没回 status=1";
            return false;
        }
    }

    public static void noteExtract() {
        extractAt = System.currentTimeMillis();
        renewFailAt = 0L;
        renewFailWhy = "";
        try {
            Context c = app;
            if (c != null) {
                c.getSharedPreferences(SP_STATE, 0).edit().putLong("extract_at", extractAt).apply();
            }
        } catch (Throwable unused) {
        }
    }

    /** refresh_expire 可能是「剩余秒数 / unix 秒 / unix 毫秒」三种，统一换算成毫秒时间戳 */
    public static void noteRefreshExpire(String raw) {
        try {
            if (raw == null || raw.trim().length() == 0) return;
            long v = Long.parseLong(raw.trim());
            if (v <= 0) return;
            long now = System.currentTimeMillis();
            if (v < 100000000000L) {
                if (v < 1000000000L) {
                    v = now + v * 1000L;
                } else {
                    v = v * 1000L;
                }
            }
            refreshExpireAt = v;
            Context c = app;
            if (c != null) {
                c.getSharedPreferences(SP_STATE, 0).edit().putLong("refresh_expire_at", v).apply();
            }
        } catch (Throwable unused) {
        }
    }

    /** 最近一次「拿到/续到」新令牌的时间 */
    public static long freshAt() {
        return renewedAt > extractAt ? renewedAt : extractAt;
    }

    public static long ageMs() {
        long f = freshAt();
        if (f > 0) return Math.max(0L, System.currentTimeMillis() - f);
        return Long.MAX_VALUE;
    }

    /** 开跑前够不够新（20 分钟内算新）；失败冷却期内不重复试 */
    public static boolean due() {
        long now = System.currentTimeMillis();
        if (now - renewFailAt < RETRY_MS) return false;
        long f = freshAt();
        return f == 0 || now - f > FRESH_MS;
    }

    /** 后台保活到点没有（12 小时内不用续）；失败冷却 2 分钟；从未成功过且刚失败 1 小时内也不重复 */
    public static boolean keepAliveDue() {
        long now = System.currentTimeMillis();
        if (renewFailAt > 0 && now - renewFailAt < RETRY_MS) return false;
        long f = freshAt();
        if (f != 0) return now - f > KEEPALIVE_MS;
        return !(renewFailAt > 0 && now - renewFailAt < 3600000L);
    }

    /** 开跑前主动续一次（仅当 refresh_token 存在且 due） */
    public static void ensureFresh(Ledao ledao, Ledao.Log log) {
        if (ledao == null) return;
        String rt = ledao.ident().get("refresh_token");
        if (rt == null || rt.length() == 0) {
            if (log != null) {
                log.log("   [令牌] 手上没有 refresh_token —— 这一场只能用这一次，跑完记得重新提取");
            }
            return;
        }
        if (!due()) {
            if (log != null) {
                log.log("   [令牌] 还很新（" + ago(freshAt()) + "前刚拿到/续过），不重复续");
            }
            return;
        }
        long start = System.currentTimeMillis();
        JSONObject r = null;
        try {
            r = ledao.refreshToken();
        } catch (Throwable th) {
            if (log != null) {
                log.log("   [令牌] 主动续期抛异常：" + Err.one(th));
            }
        }
        int status = r != null ? r.optInt("status") : -1;
        long ms = System.currentTimeMillis() - start;
        if (log != null) {
            if (status == 1) {
                log.log("   [令牌] 主动续期成功 ✅（" + ms + " ms，新令牌已落盘，累计续 " + renewCount + " 次）");
            } else {
                log.log("   [令牌] 主动续期失败（status=" + status + "，" + ms + " ms）—— 冷却 120 秒；这一场照样能跑，但跑完请重新提取一次");
            }
        }
    }

    private static String ago(long t) {
        if (t <= 0) return "很";
        long d = Math.max(0L, System.currentTimeMillis() - t);
        if (d >= 3600000L) return (d / 3600000L) + " 小时";
        if (d >= 60000L) return (d / 60000L) + " 分钟";
        return (d / 1000L) + " 秒";
    }

    public static String spanText(long ms) {
        if (ms == Long.MAX_VALUE) return "—";
        if (ms < 0) ms = 0;
        if (ms >= 86400000L) return (ms / 86400000L) + " 天";
        if (ms >= 3600000L) return (ms / 3600000L) + " 小时";
        if (ms >= 60000L) return (ms / 60000L) + " 分钟";
        return (ms / 1000L) + " 秒";
    }

    public static String expireDate() {
        if (refreshExpireAt > 0) {
            try {
                return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date(refreshExpireAt));
            } catch (Throwable unused) {
                return "-";
            }
        }
        return "-";
    }

    /** 首页 / 弹窗里的一行租约状态 */
    public static String statusLine() {
        StringBuilder sb = new StringBuilder();
        sb.append("提取 ");
        if (extractAt != 0) {
            sb.append(ago(extractAt)).append("前");
        } else {
            sb.append("（还没成功过）");
        }
        sb.append(" · 续期 ");
        if (renewedAt != 0) {
            sb.append(ago(renewedAt)).append("前 ×").append(renewCount);
        } else {
            sb.append("（还没续过）");
        }
        if (renewFailAt > 0) {
            sb.append(" · 上次续期失败 ").append(ago(renewFailAt)).append("前（").append(renewFailWhy).append("）");
        }
        if (refreshExpireAt > 0) {
            long remain = refreshExpireAt - System.currentTimeMillis();
            sb.append(" · 续期链有效至 ").append(expireDate()).append("（剩 ");
            sb.append(remain > 0 ? spanText(remain) : "已过期").append("）");
            if (remain > 0 && remain <= 172800000L) {
                sb.append(" ⚠ 临期：请去步道乐跑重新登录后提取令牌");
            }
        }
        return sb.toString();
    }
}
