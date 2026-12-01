package com.ledao.univ;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.util.Map;

/**
 * TokenLease —— 令牌租约：一对 access_token + refresh_token 的**唯一持有者**。
 *
 * 为什么要有它（通用版「提取不稳、延续易断」的真正原因）
 * ====================================================
 * 1) **续期成功后不落盘**：`Ledao.refreshToken()` 只改内存里的 ident，落盘要等
 *    `MainActivity.persistIdent()` 被某处顺手调到。而 refresh_token 是**轮换的** ——
 *    服务端换发新的那一刻旧的立刻作废。进程在这之间死掉（被杀 / 闪退 / 划掉），
 *    新的没写盘、旧的已作废 ⇒ 下次启动必然 102，只能回本体重新登录重抓。
 *
 * 2) **本体是令牌杀手**：本体只要活着，任何时候（自启、用户点开、开屏广告回来）
 *    都可能用它自己的 refresh_token 刷一次，我们手里这对当场变 102。
 *    所以「提取/续期成功」之后必须立刻把它 force-stop，而且不能只是跑前杀一次。
 *
 * 3) **只在挨打之后才续期**：`Ledao.call()` 要等 101/102 才想起续期；跑动途中撞上
 *    就等于这一场断了。应该在**开跑前**主动续一次（20 分钟算新鲜）。
 *
 * 这个类就把这三件事收口：谁改令牌谁立刻落盘；谁能续期谁负责冷却；什么时候新鲜一目了然。
 */
public final class TokenLease {

    /** 与 MainActivity.persistIdent() 完全一致的键序 —— 换实现也不破坏老存档 */
    private static final String[] SAVE_KEYS = {
            "uid", "token", "access_token", "refresh_token", "school_id", "student_num",
            "mobileDeviceId", "mobileModel", "mobileOsVersion", "ostype", "version", "version_name"};

    private static final String SP = "ledao";
    private static final String K_IDENT = "ident";

    /** 多少毫秒算「令牌还新鲜」（超过就该主动续一次） */
    public static final long FRESH_MS = 20L * 60L * 1000L;
    /** 续期失败后的冷却（避免一次次往服务端撞） */
    public static final long RETRY_MS = 120L * 1000L;

    private static volatile Context app;

    /** 上次「提取」拿到令牌的时刻 */
    public static volatile long extractAt = 0L;
    /** 上次续期成功的时刻 */
    public static volatile long renewedAt = 0L;
    /** 上次续期失败的时刻 + 原因 */
    public static volatile long renewFailAt = 0L;
    public static volatile String renewFailWhy = "";
    /** 一共续成功过几次（界面/日志用来判断「这条链还活着」） */
    public static volatile int renewCount = 0;

    private TokenLease() {
    }

    public static void init(Context c) {
        if (c != null) {
            app = c.getApplicationContext();
        }
    }

    /** 把 ident 拼成持久串（键序与老版本一致） */
    public static String flat(Map<String, String> ident) {
        if (ident == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < SAVE_KEYS.length; i++) {
            String v = ident.get(SAVE_KEYS[i]);
            if (v != null && v.length() > 0) {
                if (sb.length() > 0) {
                    sb.append('&');
                }
                sb.append(SAVE_KEYS[i]).append('=').append(v);
            }
        }
        return sb.toString();
    }

    /**
     * 立刻落盘并**读回校验**。
     * 用 commit() 而不是 apply()：这里要的就是「这一行返回时磁盘上已经有了」。
     */
    public static boolean persistNow(Map<String, String> ident) {
        Context c = app;
        if (c == null || ident == null) {
            return false;
        }
        try {
            String s = flat(ident);
            if (s.length() == 0) {
                return false;
            }
            SharedPreferences sp = c.getSharedPreferences(SP, 0);
            boolean ok = sp.edit().putString(K_IDENT, s).commit();
            String back = sp.getString(K_IDENT, "");
            return ok && s.equals(back);
        } catch (Throwable th) {
            return false;
        }
    }

    /** 刚提取完（身份到手）时调一次 */
    public static void noteExtract() {
        extractAt = System.currentTimeMillis();
        renewFailAt = 0L;
        renewFailWhy = "";
    }

    /**
     * 续期结束后**必须**调（由 Ledao.refreshToken() 直接调，不依赖任何调用方）。
     * 成功 → 立刻落盘；失败 → 记冷却，别让下一次请求又撞一遍。
     */
    public static boolean afterRenew(Map<String, String> ident, boolean ok) {
        long now = System.currentTimeMillis();
        if (!ok) {
            renewFailAt = now;
            renewFailWhy = "Login/RefreshToken 没回 status=1";
            return false;
        }
        renewedAt = now;
        renewCount++;
        renewFailAt = 0L;
        renewFailWhy = "";
        return persistNow(ident);
    }

    /** 现在这条链有多新（毫秒时间戳：续期和提取取晚的那个） */
    public static long freshAt() {
        return renewedAt > extractAt ? renewedAt : extractAt;
    }

    /** 该不该主动续一次 */
    public static boolean due() {
        long now = System.currentTimeMillis();
        if (now - renewFailAt < RETRY_MS) {
            return false;
        }
        long last = freshAt();
        return last == 0L || now - last > FRESH_MS;
    }

    /**
     * 主动续期：开跑前调（在后台/工作线程里，内部就是一次同步请求）。
     * 失败**不拦**跑动 —— 只是把原因写进日志，让用户知道这一场之后要重提取。
     */
    public static void ensureFresh(Ledao ledao, Ledao.Log log) {
        if (ledao == null) {
            return;
        }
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
        long t0 = System.currentTimeMillis();
        JSONObject r = null;
        try {
            r = ledao.refreshToken();   // 成功后由 afterRenew() 立刻落盘
        } catch (Throwable th) {
            if (log != null) {
                log.log("   [令牌] 主动续期抛异常：" + Err.one(th));
            }
            return;
        }
        int st = r == null ? -1 : r.optInt("status");
        long ms = System.currentTimeMillis() - t0;
        if (log != null) {
            if (st == 1) {
                log.log("   [令牌] 主动续期成功 ✅（" + ms + " ms，新令牌已落盘，累计续 " + renewCount + " 次）");
            } else {
                log.log("   [令牌] 主动续期失败（status=" + st + "，" + ms + " ms）—— 冷却 "
                        + (RETRY_MS / 1000) + " 秒；这一场照样能跑，但跑完请重新提取一次");
            }
        }
    }

    /** 一行状态（塞进日志/界面） */
    public static String statusLine() {
        StringBuilder sb = new StringBuilder();
        sb.append("提取 ").append(extractAt == 0L ? "（还没成功过）" : ago(extractAt) + "前");
        sb.append(" · 续期 ").append(renewedAt == 0L ? "（还没续过）" : (ago(renewedAt) + "前 ×" + renewCount));
        if (renewFailAt > 0L) {
            sb.append(" · 上次续期失败 ").append(ago(renewFailAt)).append("前（").append(renewFailWhy).append('）');
        }
        return sb.toString();
    }

    private static String ago(long t) {
        if (t <= 0L) {
            return "很";
        }
        long d = System.currentTimeMillis() - t;
        if (d < 0) {
            d = 0;
        }
        if (d < 60000L) {
            return (d / 1000L) + " 秒";
        }
        if (d < 3600000L) {
            return (d / 60000L) + " 分钟";
        }
        return (d / 3600000L) + " 小时";
    }
}
