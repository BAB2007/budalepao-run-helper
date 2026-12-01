package com.ledao.univ;

import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.Charset;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Stat —— 使用统计（学校名称 + 设备指纹哈希）。
 *
 * 设计约束，一条一条对齐需求：
 *   1) **静默**：不写日志、不弹提示、不改任何界面状态。失败一律吞掉，下次启动再试。
 *      （整个类里没有一处 AppLog / log() / Toast / setStatus。）
 *   2) **只报两样**：学校名称 + 设备指纹哈希。uid / token / 学号 / 手机号 / 身份证
 *      一个字节都不出手机 —— 那些是身份，跟「有多少人在用」无关。
 *   3) **指纹是哈希**：安卓 ID + 安装 ID + 固定盐 → SHA-256，只取前 24 位十六进制。
 *      服务端手里是一串随机串，反推不出手机，也反推不出人。
 *   4) **一天最多一次**：同设备同一天只发一条；跨天再发（要能统计「每天多少人在用」）。
 *      身份是当天才提取出来的，那一天会补发一条（把学校补上）。
 *   5) **域名固定、路径隔离**：https://kadir.skin/stat/ —— 后端是独立服务、独立目录、
 *      独立数据库，跟 /api/（广告那套）不共用进程。换服务器只改 DNS，APP 不用重发版。
 */
public final class Stat {

    /** 生产地址。隔离目录 /stat/，与广告的 /api/ 完全分开 */
    public static final String BASE = "https://kadir.skin/stat/v1/report";

    /**
     * 联调开关：留空就是生产地址。
     * 要验「payload 到底长什么样」，把它填成本机监听地址（配 adb reverse）重打一版即可，
     * 验完必须留空 —— 正式包不允许指向任何本机地址。
     */
    private static final String BASE_OVERRIDE = "";

    /** 指纹盐。改这个值，全体设备的指纹会集体变一次 —— 没事别动 */
    private static final String SALT = "kadir-stat-2026";

    private static final String SP = "ledao_stat";
    private static final String K_DAY = "last";      /* 上次成功上报的日期 yyyy-MM-dd */
    private static final String K_SID = "last_sid";  /* 那次带上去的 school_id（用来判断要不要补发） */

    private static final int TIMEOUT_MS = 6000;

    private static final Pattern P_NAME = Pattern.compile("\"school_name\"\\s*:\\s*\"([^\"]{1,40})\"");
    private static final Pattern P_ZONE = Pattern.compile("\"run_zone_name\"\\s*:\\s*\"([^\"]{1,60})\"");
    private static final Pattern P_SID = Pattern.compile("\"school_id\"\\s*:\\s*\"?(\\d{1,12})\"?");

    private Stat() {
    }

    /** 主入口：随便调，永远不抛、永远不阻塞调用线程 */
    public static void kick(Context context) {
        if (context == null) {
            return;
        }
        try {
            final Context app = context.getApplicationContext();
            Thread t = new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        report(app);
                    } catch (Throwable ignored) {
                        /* 静默：统计失败不影响任何功能 */
                    }
                }
            }, "stat");
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY);
            t.start();
        } catch (Throwable ignored) {
        }
    }

    private static void report(Context ctx) {
        SharedPreferences sp;
        try {
            sp = ctx.getSharedPreferences(SP, 0);
        } catch (Throwable th) {
            return;
        }

        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        String lastDay = sp.getString(K_DAY, "");
        String lastSid = sp.getString(K_SID, "");

        String ident = "";
        try {
            ident = Ledao.sanitizeIdent(ctx.getSharedPreferences("ledao", 0).getString("ident", ""));
        } catch (Throwable ignored) {
        }
        String sid = field(ident, "school_id");
        String school = schoolName(ctx, sid);

        /* 今天已经报过、而且那次已经把学校带上了 → 不再发。
           那次没带学校（身份是后来才提取的）→ 补发一条，服务端按 (设备, 日期) 合并。 */
        boolean reportedToday = today.equals(lastDay);
        if (reportedToday && (lastSid.length() > 0 || sid.length() == 0)) {
            return;
        }

        String base = BASE_OVERRIDE != null && BASE_OVERRIDE.trim().length() > 0
                ? BASE_OVERRIDE.trim() : BASE;

        StringBuilder u = new StringBuilder(base);
        u.append(base.indexOf('?') < 0 ? '?' : '&');
        u.append("d=").append(esc(deviceHash(ctx)));
        u.append("&i=").append(esc(installHash(ctx)));
        u.append("&sid=").append(esc(sid));
        u.append("&s=").append(esc(school));
        u.append("&v=").append(esc(ver(ctx)));

        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(u.toString()).openConnection();
            c.setConnectTimeout(TIMEOUT_MS);
            c.setReadTimeout(TIMEOUT_MS);
            c.setInstanceFollowRedirects(false);
            c.setUseCaches(false);
            c.setRequestMethod("POST");
            c.setDoOutput(false);
            c.setRequestProperty("User-Agent", "ledao-helper/" + ver(ctx));
            int code = c.getResponseCode();
            if (code >= 200 && code < 300) {
                sp.edit().putString(K_DAY, today).putString(K_SID, sid).apply();
            }
            /* 错误流也要读掉并关掉，否则这条连接在 keep-alive 池里挂着 */
            try {
                InputStream es = code >= 400 ? c.getErrorStream() : c.getInputStream();
                if (es != null) {
                    byte[] buf = new byte[256];
                    int guard = 0;
                    while (es.read(buf) > 0 && guard++ < 16) {
                        /* 丢弃 */
                    }
                    es.close();
                }
            } catch (Throwable ignored) {
            }
        } catch (Throwable ignored) {
            /* 静默 */
        } finally {
            if (c != null) {
                try {
                    c.disconnect();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    /** 设备指纹：安卓 ID 优先（同签名重装不变），拿不到才退回安装 ID */
    static String deviceHash(Context ctx) {
        String aid = "";
        try {
            aid = Settings.Secure.getString(ctx.getContentResolver(), Settings.Secure.ANDROID_ID);
        } catch (Throwable ignored) {
        }
        if (aid != null && aid.trim().length() > 0) {
            return cut(sha256(aid.trim() + "|" + SALT), 24);
        }
        return cut(sha256("ins|" + installId(ctx) + "|" + SALT), 24);
    }

    /** 安装指纹：换一次安装换一次 —— 只用来区分「设备数」和「安装数」 */
    static String installHash(Context ctx) {
        return cut(sha256("ins|" + installId(ctx) + "|" + SALT), 16);
    }

    private static String installId(Context ctx) {
        try {
            return Cloud.installId(ctx);
        } catch (Throwable th) {
            return "";
        }
    }

    private static String ver(Context ctx) {
        try {
            return Ver.name(ctx);
        } catch (Throwable th) {
            return "";
        }
    }

    /**
     * 学校名称：从「上次实拉的那份规则」里取（beforeRunV260 的 data 自带 school_name）。
     * 只认 school_id 与身份对得上的那一份 —— 换过学校的话，旧名字绝不能算到新学校头上。
     * 取不到就返回空串（服务端只按 school_id 归档）。
     */
    static String schoolName(Context ctx, String identSid) {
        try {
            String raw = ctx.getSharedPreferences("ledao_rule", 0).getString("raw", "");
            if (raw == null || raw.trim().length() == 0) {
                return "";
            }
            Matcher ms = P_SID.matcher(raw);
            String rawSid = ms.find() ? ms.group(1) : "";
            if (identSid != null && identSid.length() > 0
                    && rawSid.length() > 0 && !identSid.equals(rawSid)) {
                return "";
            }
            Matcher m = P_NAME.matcher(raw);
            if (m.find()) {
                String s = clean(m.group(1));
                if (s.length() > 0) {
                    return s;
                }
            }
            Matcher z = P_ZONE.matcher(raw);
            if (z.find()) {
                /* 「河北工程大学跑区」→「河北工程大学」 */
                return clean(z.group(1)).replaceAll("跑区$", "");
            }
        } catch (Throwable ignored) {
        }
        return "";
    }

    private static String clean(String s) {
        if (s == null) {
            return "";
        }
        String r = s.replaceAll("[\\r\\n\\t]", " ").trim();
        return r.length() > 40 ? r.substring(0, 40) : r;
    }

    /** 从 ident 里取一个字段（ident 已经是 k=v&k=v 的形式） */
    private static String field(String ident, String key) {
        if (ident == null || ident.length() == 0) {
            return "";
        }
        for (String part : ident.split("&")) {
            int i = part.indexOf('=');
            if (i > 0 && key.equals(part.substring(0, i))) {
                return part.substring(i + 1).trim();
            }
        }
        return "";
    }

    private static String sha256(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] out = md.digest(s.getBytes(Charset.forName("UTF-8")));
            StringBuilder sb = new StringBuilder(out.length * 2);
            for (byte b : out) {
                String h = Integer.toHexString(b & 0xFF);
                if (h.length() == 1) {
                    sb.append('0');
                }
                sb.append(h);
            }
            return sb.toString();
        } catch (Throwable th) {
            return "";
        }
    }

    private static String cut(String s, int n) {
        if (s == null) {
            return "";
        }
        return s.length() <= n ? s : s.substring(0, n);
    }

    private static String esc(String s) {
        if (s == null || s.length() == 0) {
            return "";
        }
        try {
            return URLEncoder.encode(s, "UTF-8").replace("+", "%20");
        } catch (Throwable th) {
            return "";
        }
    }

}
