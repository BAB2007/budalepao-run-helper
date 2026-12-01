package com.ledao.univ;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.Locale;

/**
 * SchoolRule —— 一所学校的「跑步规则」，全部来自 Run2/beforeRunV260 的 data
 *
 * 为什么要这个类：原版助手把规则写死在代码里（2.00 km、180~480 s/km、跑前+跑中两次扫脸、
 * 14 个打卡点），那是某一所学校的值。通用版不能再写死任何一条 ——
 * 提取令牌之后先把这个接口拉一遍，规则全部从服务端下发里读：
 *
 *   data.time_rule_arr[]        → 计分时段、单次里程上下限
 *   data.is_register_face / is_check_face / is_face → **本校到底有没有注册刷脸服务**
 *   data.run_face_verify_config → 这一场怎么扫（跑前/跑中/跑后、几次、里程下限、超时）
 *   data.run_zone_latlng        → 跑区四角（服务端给 "lon,lat;lon,lat;…"）
 *   data.point_num(_online)     → 打卡点个数
 *   data.min_pace / max_pace    → 配速窗口（秒/公里）
 *
 * 刷脸模块的「移除 / 保留」**只按服务端返回值判**（{@link #faceRegistered()}，
 * 判据和原版客户端 v1.0.65 的 Ledao.java:2324 逐字一致）：
 *   三个值里有 1 → 本校注册了刷脸服务，照 {@link #scanTimes()} 扫；
 *   三个值全是 0 / 没下发 → 本校未注册 → 刷脸接口不开放，整条链一个包都不发
 *   （不传 OSS、不调 Run2/faceVerify、run_face_verify_id 传 "0"）。
 * 本地没有任何开关能改这个结论 —— 以前那个 face_off_force 手动总闸已经删掉。
 *
 * 坑（真机上踩过的）：
 *   1) 4.3.2 起 middle_distance / timeout_sec 搬进了 run_face_verify_config，还多了
 *      start_time / end_time / vibration_num / vibration_interval；按顶层位置取会拿到
 *      null 然后静默退化成 600。
 *   2) is_encrypt:1 时 data 是密文，必须先解密再喂给 parse()。
 *   3) 同一账号不同场次的值会变（600 → 500），不能跨场缓存数值，只缓存同一 uid 同一天。
 */
public final class SchoolRule {

    public double minKm = 2.0d;
    public double maxKm = 10.0d;
    public int paceSlow = 480;
    public int paceFast = 180;

    /** 每个计分时段的 {开始秒, 结束秒}，例如 {21600, 79200} = 06:00~22:00 */
    public int[][] windows = new int[0][];
    public int runStartSec = 18000;
    public int runEndSec = 82800;

    public int cpNum = 0;
    /** run_line_info.point_num —— 本场服务端派几个点（跟 point_num_online 一般一致，作第二来源） */
    public int rlPointNum = 0;
    public int minLogNum = 2;
    /** 服务端到底有没有下发 min_log_num（没下发时 minLogNum 只是兜底默认值） */
    public boolean minLogSet = false;

    public boolean faceStart = false;
    public boolean faceMiddle = false;
    public boolean faceStop = false;
    public int middleDistance = 0;
    public int timeoutSec = 0;
    public int middleNum = 0;
    public int vibrationNum = 0;
    public int vibrationInterval = 0;

    /* ══════════════════════════════════════════════════════════════════
       「本校到底有没有注册刷脸服务」—— 只认服务端回包里的这三个值，本地一个都不许写死。

       判据是原版客户端（v1.0.65 的 Ledao.java:2324）原文：
           needFace = "1".equals(data.is_register_face)
                   || "1".equals(data.is_check_face)
                   || "1".equals(data.is_face);
       三个值全是 0、或者服务端压根没下发 → 才叫「本校未注册刷脸服务」，那种学校
       刷脸接口是不开放的，整条链一个包都不该发（要 OSS 凭证、Run2/faceVerify 都不发）。

       以前这里写死过两样东西，都删了：
         · is_check_face 缺字段就当成「要刷脸」（`!"0".equals("")` 恒为 true）；
         · prefs 里的 face_off_force 手动总闸（能盖掉服务端的真实返回值）。
       现在只有一种判法：看回包里那三个值写的是什么。
       ══════════════════════════════════════════════════════════════════ */
    /** data.is_register_face 原样值（"" = 服务端没下发这个字段） */
    public String srvRegFace = "";
    /** data.is_check_face 原样值 */
    public String srvCheckFace = "";
    /** data.is_face 原样值 */
    public String srvIsFace = "";
    /** 回包里到底有没有这三个字段（有才算拿到了刷脸证据，缺哪个都不许猜） */
    public boolean hasFaceFlags = false;
    /** 回包里有没有 run_face_verify_config 这一节 */
    public boolean faceCfgPresent = false;
    /** 这份规则是「实拉的」吗：true = 真从 beforeRunV260 回包读的，false = APK 内置兜底，不能当证据 */
    public boolean live = false;

    /** 跑区四角 {latTop, lonLeft, latBottom, lonRight}；解析不出来就是 null */
    public double[] zone = null;
    /** ★ v5.0.19：本场用哪条跑区（beforeRun 的 run_zone_id / run_zone_name / run_zone_num）。
     *  多校区学校必须显示它 —— 服务端给的是哪条，这一场就跑哪条。 */
    public String zoneId = "";
    public String zoneName = "";
    public int zoneNum = 0;

    /** ★ v5.0.21：这个账号有几条跑区，各叫什么（服务端 run_zone_list[]）——多校区学校要靠它说清「跑的是哪条」 */
    public final java.util.List<String> zoneIds = new java.util.ArrayList<String>();
    public final java.util.List<String> zoneNames = new java.util.ArrayList<String>();

    /** 服务端下发的真实打卡点坐标 {lat, lon}，来自 run_line_info.point_list */
    public final java.util.List<double[]> ptList = new java.util.ArrayList<double[]>();
    /** 和 ptList 一一对应的打卡点名字（"（东）田径场北" 之类） */
    public final java.util.List<String> ptName = new java.util.ArrayList<String>();
    /** ★ v5.0.21：和 ptList 一一对应的「这个点属于哪条跑区」（point_list[].game_id，实测 = run_zone_id）。
     *  只给 {@link #zonePts()} 用来限定「本场必过点从哪儿抽」—— 地图上照样画全部。 */
    public final java.util.List<String> ptGame = new java.util.ArrayList<String>();
    /** ★ v5.0.19：点表是不是 beforeRun 没给、由 Run/GetZonePoints 补拉的 */
    public boolean ptsFromZoneApi = false;
    /** ★ v5.0.20：这份点表是什么时候拉到的（0 = 老版本存的，不知道时间） */
    public long ptsAt = 0L;

    public String termNum = "";
    public String totalNum = "";
    public String raw = "";
    public long fetchedAt = 0L;

    public static SchoolRule parse(JSONObject data) {
        SchoolRule r = new SchoolRule();
        if (data == null) {
            return r;
        }
        r.raw = data.toString();
        r.fetchedAt = System.currentTimeMillis();

        JSONArray arr = data.optJSONArray("time_rule_arr");
        if (arr == null) {
            JSONObject one = data.optJSONObject("time_rule_arr");
            if (one != null) {
                arr = new JSONArray();
                arr.put(one);
            }
        }
        JSONObject firstWin = null;
        if (arr != null && arr.length() > 0) {
            int n = arr.length();
            r.windows = new int[n][];
            double bestMin = Double.MAX_VALUE;
            for (int i = 0; i < n; i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                if (firstWin == null) {
                    /* ★ v5.0.18：真机响应里 min_pace / max_pace / min_log_num /
                       point_num_online 都不在顶层，全在 time_rule_arr[0] —— 只读顶层等于永远读不到 */
                    firstWin = o;
                }
                r.windows[i] = new int[]{num(o.optString("start_time", "0")), num(o.optString("end_time", "0"))};
                double mn = dbl(o.optString("min_distance", ""));
                double mx = dbl(o.optString("max_distance", ""));
                if (mn > 0 && mn < bestMin) {
                    bestMin = mn;
                    r.minKm = mn;
                }
                if (mx > r.maxKm) {
                    r.maxKm = mx;
                }
            }
            if (r.windows[0][0] > 0) {
                r.runStartSec = r.windows[0][0];
            }
            if (r.windows[0][1] > 0) {
                r.runEndSec = r.windows[0][1];
            }
        }
        double topMin = dbl(data.optString("min_distance", ""));
        if (topMin > 0) {
            r.minKm = topMin;
        }
        double topMax = dbl(data.optString("max_distance", ""));
        if (topMax > 0) {
            r.maxKm = topMax;
        }

        int ps = num(data.optString("min_pace", ""));
        if (ps <= 0 && firstWin != null) {
            ps = num(firstWin.optString("min_pace", ""));
        }
        if (ps > 0) {
            r.paceSlow = ps;
        }
        int pf = num(data.optString("max_pace", ""));
        if (pf <= 0 && firstWin != null) {
            pf = num(firstWin.optString("max_pace", ""));
        }
        if (pf > 0) {
            r.paceFast = pf;
        }

        /* ★ v5.0.18（用户 2026-11-29「路线规划里打卡点依旧是 2 个」）：
           真机实测顶层 point_num="0"，真正的个数在 time_rule_arr[0].point_num_online
           （河北工程大学那份是 "2"）。以前只读顶层 → cpNum=0、minLogSet=false →
           mustCount() 永远退兜底 2，于是「学校要几个」被无视了。现在：顶层优先，
           读不到读窗口对象，都没有才退兜底。 */
        int cps = num(data.optString("point_num_online", ""));
        if (cps <= 0 && firstWin != null) {
            cps = num(firstWin.optString("point_num_online", ""));
        }
        if (cps <= 0) {
            cps = data.optInt("point_num", 0);
        }
        if (cps <= 0 && firstWin != null) {
            cps = num(firstWin.optString("point_num_offline", ""));
        }
        if (cps <= 0) {
            cps = data.optInt("point_num_offline", 0);
        }
        r.cpNum = cps;
        int mln = data.optInt("min_log_num", 0);
        if (mln <= 0 && firstWin != null) {
            mln = num(firstWin.optString("min_log_num", ""));
        }
        if (mln > 0) {
            r.minLogNum = mln;
            r.minLogSet = true;
        }

        /* 三个「本校有没有注册刷脸服务」的原样值 —— 判定只认它们，别的都不算 */
        r.srvRegFace = data.optString("is_register_face", "");
        r.srvCheckFace = data.optString("is_check_face", "");
        r.srvIsFace = data.optString("is_face", "");
        r.hasFaceFlags = data.has("is_register_face") || data.has("is_check_face") || data.has("is_face");

        JSONObject fc = data.optJSONObject("run_face_verify_config");
        if (fc == null && data.optJSONArray("run_face_verify_config") != null
                && data.optJSONArray("run_face_verify_config").length() > 0) {
            fc = data.optJSONArray("run_face_verify_config").optJSONObject(0);
        }
        r.faceCfgPresent = fc != null;
        if (fc != null) {
            /* 默认值跟原版逐字一致（start 缺省 1 / middle 缺省 1 / stop 缺省 0）——
               这是服务端「这一场怎么扫」的说法，不是「有没有刷脸服务」的说法 */
            r.faceStart = flag(fc, "start_status", "1");
            r.faceMiddle = flag(fc, "middle_status", "1");
            r.faceStop = flag(fc, "stop_status", "0");
            r.middleDistance = intOf(fc, "middle_distance", data.optString("middle_distance", "0"));
            r.timeoutSec = intOf(fc, "timeout_sec", data.optString("timeout_sec", "0"));
            r.middleNum = intOf(fc, "middle_num", "0");
            r.vibrationNum = intOf(fc, "vibration_num", "0");
            r.vibrationInterval = intOf(fc, "vibration_interval", "0");
            if (r.middleNum <= 0 && r.faceMiddle) {
                r.middleNum = 1;
            }
        }
        /* 没有 fc 的时候**什么都不推断** —— 以前这里写死成「is_check_face 不是 "0" 就要刷脸」，
           缺字段时 `!"0".equals("")` 恒为 true，等于把「服务端没说要」当成了「服务端要」，
           正好把「本校未注册刷脸服务」的学校推成整场被人脸掐掉。现在留空，由 faceRegistered() 判。 */

        r.zone = parseZone(data.optString("run_zone_latlng", ""));
        r.zoneId = data.optString("run_zone_id", "").trim();
        r.zoneName = data.optString("run_zone_name", "").trim();
        r.zoneNum = num(data.optString("run_zone_num", "0"));
        /* ★ v5.0.21：这个账号到底有几条跑区、各叫什么。多校区学校的点表可能混着几条，
           要判断「这个点是不是我这场的」，得先知道本场是哪条（zoneId）。 */
        JSONArray zl = data.optJSONArray("run_zone_list");
        if (zl != null) {
            for (int i = 0; i < zl.length(); i++) {
                JSONObject z = zl.optJSONObject(i);
                if (z == null) {
                    continue;
                }
                r.zoneIds.add(z.optString("id", "").trim());
                r.zoneNames.add(z.optString("name", "").trim());
            }
            if (r.zoneNum <= 0) {
                r.zoneNum = zl.length();
            }
        }
        if (r.zoneNum <= 0) {
            r.zoneNum = r.zoneIds.size();
        }
        r.termNum = data.optString("term_num", "");
        r.totalNum = data.optString("total_num", "");

        /* 真实打卡点：run_line_info.point_list，jingwei 是「lat,lon」 */
        JSONObject li = data.optJSONObject("run_line_info");
        r.rlPointNum = li == null ? 0 : num(li.optString("point_num", ""));
        JSONArray pl = li == null ? null : li.optJSONArray("point_list");
        if (pl != null) {
            for (int i = 0; i < pl.length(); i++) {
                JSONObject o = pl.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                String[] xy = o.optString("jingwei", "").split(",");
                if (xy.length < 2) {
                    continue;
                }
                try {
                    double lat = Double.parseDouble(xy[0].trim());
                    double lon = Double.parseDouble(xy[1].trim());
                    if (lat < -90.0d || lat > 90.0d || lon < -180.0d || lon > 180.0d) {
                        continue;
                    }
                    r.ptList.add(new double[]{lat, lon});
                    r.ptName.add(o.optString("address", "").trim());
                    r.ptGame.add(o.optString("game_id", "").trim());
                } catch (Throwable ignored) {
                }
            }
        }
        return r;
    }

    /** 服务端下发两种写法都要吃得下：
     *  "lon,lat;lon,lat"  和  ["lon,lat","lon,lat"] （JSON 数组）
     *  → {latTop, lonLeft, latBottom, lonRight} */
    static double[] parseZone(String s) {
        if (s == null || s.trim().length() == 0) {
            return null;
        }
        try {
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("(-?\\d{1,3}(?:\\.\\d+)?)\\s*,\\s*(-?\\d{1,3}(?:\\.\\d+)?)")
                    .matcher(s);
            double latMin = 90, latMax = -90, lonMin = 180, lonMax = -180;
            int seen = 0;
            while (m.find()) {
                double lon = Double.parseDouble(m.group(1));
                double lat = Double.parseDouble(m.group(2));
                latMin = Math.min(latMin, lat);
                latMax = Math.max(latMax, lat);
                lonMin = Math.min(lonMin, lon);
                lonMax = Math.max(lonMax, lon);
                seen++;
            }
            if (seen == 0) {
                return null;
            }
            return new double[]{latMax, lonMin, latMin, lonMax};
        } catch (Throwable th) {
            return null;
        }
    }

    /**
     * 本校注册了刷脸服务吗 —— **只看服务端回包里那三个值**（原版判据逐字一致）：
     *   is_register_face=1 / is_check_face=1 / is_face=1，任一为 1 就是注册了。
     * 三个都是 0、或者压根没下发这几个字段 → 没注册 → 刷脸接口不开放。
     * `run_face_verify_config` 只说「这一场怎么扫」，**不参与「有没有这个服务」的判定**
     * （拿它推「注册了」会让未注册的学校照样被扫脸 —— 那就又变成猜了）。
     */
    public boolean faceRegistered() {
        return "1".equals(srvRegFace) || "1".equals(srvCheckFace) || "1".equals(srvIsFace);
    }

    /**
     * 手上这份规则能不能当「服务端真实返回值」用：
     *   live=false（APK 内置兜底那份）不算证据；实拉回来的那份，只要回包里提到过
     *   三个开关中的任意一个、或者带了 run_face_verify_config 这一节，就算有话说。
     */
    public boolean faceKnown() {
        if (!live) {
            return false;
        }
        return srvRegFace.length() > 0 || srvCheckFace.length() > 0 || srvIsFace.length() > 0 || faceCfgPresent;
    }

    /** 这一场要不要真的扫脸：注册了服务 **并且** 本校这一场的 config 里确实写了要扫 */
    public boolean faceRequired() {
        return faceRegistered() && (faceStart || faceMiddle || faceStop);
    }

    /** 判定用的原始证据，一字不改地摆出来（日志、界面、测试回传都靠它） */
    public String evidence() {
        StringBuilder sb = new StringBuilder();
        sb.append("is_register_face=").append(dash(srvRegFace))
                .append(" / is_check_face=").append(dash(srvCheckFace))
                .append(" / is_face=").append(dash(srvIsFace));
        if (faceCfgPresent) {
            sb.append(" / config: 跑前=").append(faceStart ? "1" : "0")
                    .append(" 跑中=").append(faceMiddle ? ("1×" + middleNum) : "0")
                    .append(" 跑后=").append(faceStop ? "1" : "0");
        } else {
            sb.append(" / 没下发 run_face_verify_config");
        }
        if (!live) {
            sb.append("（内置兜底规则，不是这次实拉的）");
        }
        return sb.toString();
    }

    private static String dash(String s) {
        return s == null || s.length() == 0 ? "（没这个字段）" : s;
    }

    /**
     * 本校到底要不要刷脸 —— 界面、上传口统一问这一个。
     * 判据只有一条：服务端回包里的实际值（{@link #faceRegistered()}）。
     *   · 实拉回来说没注册  → false（不发任何刷脸包）
     *   · 实拉回来说注册了，但这一场 config 全是 0 → false（这一场不用扫，但服务是有的）
     *   · 手上只有内置兜底 / 没规则 → false（没实拉过就不预设，开跑时按当场回包定）
     * 本地没有第二个开关能改这个结论。
     */
    public static boolean faceNeeded(Context ctx) {
        if (ctx == null) {
            return false;
        }
        SharedPreferences sp = ctx.getSharedPreferences(SP, 0);
        String raw = sp.getString("raw", "");
        String key = raw != null && raw.trim().length() > 0 ? raw : schoolIdOfIdent(ctx);
        /* 同一份 raw 只解析一次（界面会频繁问这句） */
        if (!key.equals(faceRawCache)) {
            SchoolRule r = loadFaceEvidence(ctx);
            faceFlagCache = r != null && r.faceRequired();
            faceRawCache = key;
        }
        if (sp.getBoolean("face", faceFlagCache) != faceFlagCache) {
            sp.edit().putBoolean("face", faceFlagCache).apply();
        }
        return faceFlagCache;
    }

    /** 界面用：「本校有没有刷脸服务」—— 注册了但这一场不用扫也是 true（跟 faceRequired 区分开） */
    public static boolean faceRegisteredCached(Context ctx) {
        if (ctx == null) {
            return false;
        }
        SharedPreferences sp = ctx.getSharedPreferences(SP, 0);
        String raw = sp.getString("raw", "");
        String key = raw != null && raw.trim().length() > 0 ? raw : schoolIdOfIdent(ctx);
        if (!key.equals(regRawCache)) {
            SchoolRule r = loadFaceEvidence(ctx);
            regFlagCache = r != null && r.faceRegistered();
            regRawCache = key;
        }
        return regFlagCache;
    }

    /** 界面用：手上到底有没有「服务端实拉回来的」证据（有 = 能报确定结论；没有 = 只能等开跑那次回包） */
    public static boolean faceKnownCached(Context ctx) {
        if (ctx == null) {
            return false;
        }
        SharedPreferences sp = ctx.getSharedPreferences(SP, 0);
        String raw = sp.getString("raw", "");
        String key = raw != null && raw.trim().length() > 0 ? raw : schoolIdOfIdent(ctx);
        if (!key.equals(knownRawCache)) {
            SchoolRule r = loadFaceEvidence(ctx);
            knownFlagCache = r != null && r.faceKnown();
            knownRawCache = key;
        }
        return knownFlagCache;
    }

    /** faceNeeded 的小缓存：键是 SP 里的 raw（或 school_id），值是对应的「要不要刷脸」 */
    private static String faceRawCache = "";
    private static boolean faceFlagCache = false;
    /** faceRegisteredCached 的小缓存（另一套键值，互不干扰） */
    private static String regRawCache = null;
    private static boolean regFlagCache = false;
    /** faceKnownCached 的小缓存 */
    private static String knownRawCache = null;
    private static boolean knownFlagCache = false;

    /** 为什么是现在这个结论 —— 日志/弹窗里必须能追到服务端回的那几个值 */
    public static String faceWhy(Context ctx) {
        if (ctx == null) {
            return "没有上下文";
        }
        SchoolRule r = loadFaceEvidence(ctx);
        if (r == null) {
            return "还没拉到过本校规则（服务端没回过 beforeRunV260 的 data）";
        }
        if (!r.faceKnown()) {
            return "只有 APK 内置兜底规则，没实拉过 —— 开跑时按服务端当场回的值定";
        }
        if (!r.faceRegistered()) {
            return "服务端回 " + r.evidence() + " → 本校未注册刷脸服务，接口不开放";
        }
        if (!r.faceRequired()) {
            return "服务端回 " + r.evidence() + " → 注册了刷脸服务，但这一场不要扫";
        }
        return "服务端回 " + r.evidence() + " → 本校注册了刷脸服务，这一场扫 " + r.scanTimes() + " 次";
    }

    /**
     * 这一场该有几个「必过打卡点」—— 每所学校都不一样，绝不能写死 2：
     *   point_num（服务端这场派几个点）优先，没有就看 min_log_num（至少经过几个），
     *   都没有才退回 2。有的学校是 2，有的学校是 3/4，换学校自动跟着变。
     */
    public int mustCount() {
        /* ★ v5.0.18：服务端判合格看的是 log_num ≥ min_log_num，判「本场派了几个点」看
           point_num_online。两个都得满足 —— 所以取较大者，少报一个就会被判打卡点异常。 */
        int assigned = cpNum > 0 ? cpNum : rlPointNum;
        int floor = (minLogSet && minLogNum > 0) ? minLogNum : 0;
        if (assigned > 0 && floor > 0) {
            return Math.max(assigned, floor);
        }
        if (assigned > 0) {
            return assigned;
        }
        if (floor > 0) {
            return floor;
        }
        return 2;
    }

    /** 这个数字是从哪个字段来的（日志/界面上要能说清，别让人以为是写死的） */
    public String mustWhy() {
        String a = cpNum > 0 ? ("point_num_online=" + cpNum)
                : (rlPointNum > 0 ? ("run_line_info.point_num=" + rlPointNum) : "");
        String b = (minLogSet && minLogNum > 0) ? ("min_log_num=" + minLogNum) : "";
        if (a.length() > 0 && b.length() > 0) {
            return "本校 " + a + " / " + b + "，取较大者 " + mustCount();
        }
        if (a.length() > 0) {
            return "本校 " + a;
        }
        if (b.length() > 0) {
            return "本校 " + b;
        }
        return "规则没下发，按 2 兜底";
    }

    public int scanTimes() {
        int n = 0;
        if (faceStart) {
            n++;
        }
        if (faceMiddle) {
            n += Math.max(0, middleNum);
        }
        if (faceStop) {
            n++;
        }
        return n;
    }

    public boolean inScoringWindow(long nowMs) {
        if (windows == null || windows.length == 0) {
            return true;
        }
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(nowMs);
        int sec = c.get(Calendar.HOUR_OF_DAY) * 3600 + c.get(Calendar.MINUTE) * 60 + c.get(Calendar.SECOND);
        for (int[] w : windows) {
            if (w != null && sec >= w[0] && sec <= w[1]) {
                return true;
            }
        }
        return false;
    }

    /** 规则面板：提取令牌后原样打日志，用户一眼看到「这所学校到底要什么」 */
    public String panel() {
        StringBuilder sb = new StringBuilder();
        sb.append("┌─ 本校跑步规则（beforeRunV260 实拉）────────────\n");
        sb.append("│ 里程      ").append(String.format(Locale.US, "%.2f ~ %.2f km", minKm, maxKm)).append('\n');
        sb.append("│ 配速      ").append(mmss(paceFast)).append(" ~ ").append(mmss(paceSlow))
                .append("  (").append(paceFast).append('~').append(paceSlow).append(" s/km)\n");
        sb.append("│ 计分时段  ");
        if (windows.length == 0) {
            sb.append("没下发（按 06:00~22:00 兜底）");
        } else {
            for (int i = 0; i < windows.length; i++) {
                if (i > 0) {
                    sb.append(" / ");
                }
                sb.append(hhmm(windows[i][0])).append('~').append(hhmm(windows[i][1]));
            }
        }
        sb.append('\n');
        sb.append("│ 打卡点    ")
                .append(cpNum > 0 ? (cpNum + " 个（point_num_online）")
                        : (rlPointNum > 0 ? (rlPointNum + " 个（run_line_info.point_num）") : "没下发"))
                .append(minLogSet ? ("，至少经过 " + minLogNum + " 个") : "")
                .append('\n');
        sb.append("│ 跑区      ")
                .append(zoneName.length() > 0 ? zoneName : "（服务端没给名字）")
                .append("（id ").append(zoneId.length() > 0 ? zoneId : "-")
                .append(zoneNum > 1 ? "，这份账号有 " + zoneNum + " 个跑区" : "")
                .append("）\n");
        sb.append("│ 点表      ").append(ptList.size()).append(" 个坐标")
                .append(ptsFromZoneApi ? "（beforeRun 没下发，已用 Run/GetZonePoints 补拉）"
                        : (ptList.isEmpty() ? "（服务端没下发 → 规划页只能撒候选）" : "（beforeRun 下发）"))
                .append('\n');
        sb.append("│ 必过点数  ").append(mustCount()).append(" 个（").append(mustWhy()).append("）\n");
        sb.append("│ 刷脸      ");
        sb.append(evidence()).append('\n');
        sb.append("│           ");
        if (!faceKnown()) {
            sb.append("（内置兜底，不是这次实拉的）开跑时按服务端当场回的值定\n");
        } else if (!faceRegistered()) {
            sb.append("→ 本校**未注册**刷脸服务：整条链不跑（不传 OSS、不调 Run2/faceVerify、run_face_verify_id 传 0）\n");
        } else if (!faceRequired()) {
            sb.append("→ 注册了刷脸服务，但这一场三个开关都是 0：这一场不用扫\n");
        } else {
            sb.append("→ 跑前 ").append(faceStart ? "扫" : "不扫")
                    .append(" · 途中 ").append(faceMiddle ? (middleNum + " 次（≥" + middleDistance + " m，超时 " + timeoutSec + " s）") : "不扫")
                    .append(" · 跑后 ").append(faceStop ? "扫" : "不扫")
                    .append("　→ 这一场共 ").append(scanTimes()).append(" 次\n");
        }
        if (zone != null) {
            sb.append(String.format(Locale.US, "│ 跑区      纬度 %.6f~%.6f，经度 %.6f~%.6f%n", zone[2], zone[0], zone[1], zone[3]));
        } else {
            sb.append("│ 跑区      没下发（手绘规划按打卡点自适应）\n");
        }
        if (termNum.length() > 0 || totalNum.length() > 0) {
            sb.append("│ 次数      本学期 ").append(termNum.length() > 0 ? termNum : "-")
                    .append(" 次，累计 ").append(totalNum.length() > 0 ? totalNum : "-").append(" 次\n");
        }
        sb.append("└──────────────────────────────────────────────");
        return sb.toString();
    }

    /** 一句话摘要，塞进地图下面那行小字 */
    public String brief() {
        String face = !faceRegistered() ? "本校未注册" : (faceRequired() ? (scanTimes() + " 次") : "这一场不扫");
        return String.format(Locale.US, "%.1f~%.1f km · 配速 %d~%d s/km · 刷脸 %s",
                minKm, maxKm, paceFast, paceSlow, face);
    }

    private static String mmss(int secPerKm) {
        return String.format(Locale.US, "%d'%02d\"", secPerKm / 60, secPerKm % 60);
    }

    static String hhmm(int sec) {
        return String.format(Locale.US, "%02d:%02d", (sec / 3600) % 24, (sec / 60) % 60);
    }

    private static final String SP = "ledao_rule";

    public void save(Context ctx) {
        ctx.getSharedPreferences(SP, 0).edit()
                .putString("raw", raw == null ? "" : raw)
                .putLong("at", fetchedAt)
                .putString("panel", panel())
                .putBoolean("face", faceRequired())
                .putInt("scan", scanTimes())
                /* 判定依据也一起落盘：换一份规则（换学校 / 换学期）就能一眼看出上次服务端回的是什么 */
                .putBoolean("live", live)
                .putBoolean("reg", faceRegistered())
                .putString("srv_reg", srvRegFace == null ? "" : srvRegFace)
                .putString("srv_check", srvCheckFace == null ? "" : srvCheckFace)
                .putString("srv_is", srvIsFace == null ? "" : srvIsFace)
                .putString("ev", evidence())
                .putString("zone_id", zoneId == null ? "" : zoneId)
                .putString("zone_name", zoneName == null ? "" : zoneName)
                .putInt("zone_num", zoneNum)
                .apply();
    }

    /**
     * 只刷新界面用得到的那几项（面板 / 开关 / 时间），**不动证据**
     * （raw / live / srv_*）。内置兜底、别的接口回的那点规则走这里，
     * 免得把「服务端实拉的刷脸值」盖成「没结论」。
     */
    public void saveView(Context ctx) {
        ctx.getSharedPreferences(SP, 0).edit()
                .putLong("at", fetchedAt)
                .putString("panel", panel())
                .putBoolean("face", faceRequired())
                .putInt("scan", scanTimes())
                .apply();
    }

    /**
     * 只取「上次实拉的那份」beforeRunV260 data —— 内置兜底那份不算，返回 null。
     * 刷脸判定一律走这个口子：判定依据必须是服务端真正回过的值，兜底文件里的值不算证据。
     * （跑区/打卡点也用它，只是没跑区时 load() 会退回兜底来保证地图能画。）
     */
    public static SchoolRule loadFaceEvidence(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(SP, 0);
        String raw = sp.getString("raw", "");
        if (raw == null || raw.trim().length() == 0) {
            return null;
        }
        try {
            SchoolRule r = parse(new JSONObject(raw));
            /* raw 是服务端回的原样 data，所以它本身就算实拉证据；
               老版本存盘时没有 "live" 这个键 → 按实拉算（那份 raw 确实是抓回来的） */
            r.live = !sp.contains("live") || sp.getBoolean("live", true);
            attachAuxPoints(sp, r);
            return r.live ? r : null;
        } catch (Throwable th) {
            return null;
        }
    }

    /** 从缓存还原（重启后不用重新提取令牌也能拿到跑区/规则）；没跑区才退回内置兜底 */
    public static SchoolRule load(Context ctx) {
        SchoolRule r = loadFaceEvidence(ctx);
        if (r == null) {
            return loadFallback(ctx);
        }
        return r.zone == null ? loadFallback(ctx) : r;
    }

    /** APK 内置兜底：**空壳**文件（school_id=0，不带任何学校的实测数据）。
     * 只有把某校那份 beforeRunV260 数据塞进 assets、且 school_id 与身份里的对得上，才会用到；
     * 平时它永远不匹配 → 跑区/打卡点全靠「📲 提取令牌」现取，通用版不含任何学校的地理数据。 */
    public static SchoolRule loadFallback(Context ctx) {
        try {
            String want = schoolIdOfIdent(ctx);
            if (want.length() == 0) {
                return null;
            }
            java.io.InputStream is = ctx.getAssets().open("rule_fallback.json");
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) {
                bo.write(buf, 0, n);
            }
            is.close();
            JSONObject data = new JSONObject(new String(bo.toByteArray(), "UTF-8"));
            if (!want.equals(data.optString("school_id", "").trim())) {
                return null;
            }
            SchoolRule r = parse(data);
            r.fetchedAt = 0L;
            /* 内置兜底：只用来画跑区/打卡点/配速，**不能**当「服务端返回值」用 ——
               刷脸那块不能靠它下结论（faceKnown() 会认 live=false 直接不作数）。 */
            r.live = false;
            return r;
        } catch (Throwable th) {
            return null;
        }
    }

    /**
     * ★ v5.0.21：属于本场这条跑区的打卡点下标（cps 里的序号）。
     *
     * **只用于「抽本场必过点」，地图上一个点都不少** —— 服务端下发几个就标注几个。
     * 为什么还要这个：服务端 point_list 的每个点带 game_id（实测就是 run_zone_id），
     * 多跑区学校（全国 1018 所里 472 所有 2 条以上）有可能把别条跑区的点也塞进同一张表；
     * 抽点要是抽到那边，报上去的 point_ids 就混了跑区，服务端会判「非法请求4」。
     * 所以：**显示全给，抽点只在本跑区里挑**。
     *
     * 三种情况返回全部下标（判不了就不限制）：
     *   · 不知道本场跑哪条（zoneId 空）
     *   · 服务端一个 game_id 都没给
     *   · 本跑区的点不够本校要的个数
     */
    public int[] zonePts() {
        int n = ptList.size();
        int[] all = new int[n];
        for (int i = 0; i < n; i++) {
            all[i] = i;
        }
        String cur = zoneId == null ? "" : zoneId.trim();
        if (cur.length() == 0 || n == 0 || ptGame.size() != n) {
            return all;
        }
        int tagged = 0;
        for (int i = 0; i < ptGame.size(); i++) {
            String g = ptGame.get(i);
            if (g != null && g.trim().length() > 0) {
                tagged++;
            }
        }
        if (tagged == 0) {
            return all;
        }
        java.util.ArrayList<Integer> keep = new java.util.ArrayList<Integer>();
        for (int i = 0; i < n; i++) {
            String g = ptGame.get(i);
            g = g == null ? "" : g.trim();
            /* 没标的点算本跑区：服务端没说归属，不能凭这个把它排除 */
            if (g.length() == 0 || g.equals(cur)) {
                keep.add(Integer.valueOf(i));
            }
        }
        if (keep.size() < Math.max(1, mustCount())) {
            return all;
        }
        int[] out = new int[keep.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = keep.get(i).intValue();
        }
        return out;
    }

    /**
     * ★ v5.0.19：把 Run/GetZonePoints 补拉的点表贴回内存。
     * ★ v5.0.20：改「同一跑区下 aux 一律覆盖 raw」—— aux 是**最近一次拉到的点表**
     *   （每次拉规则都会重写，见 {@link #saveAuxPoints(Context)}），比 raw 里那份新；
     *   以前只在 raw 里没有坐标时才贴，于是「🔄 刷新点」拉回来的新点表落不了盘，
     *   退出再进来又退回旧表 —— 用户看到的就是「点了刷新没反应」。
     *   换跑区/换校区之后旧点表一律不作数（那是另一块地上的 id）。
     */
    static void attachAuxPoints(android.content.SharedPreferences sp, SchoolRule r) {
        if (sp == null || r == null) {
            return;
        }
        String zid = sp.getString("zone_pts_zone", "");
        String cur = r.zoneId == null ? "" : r.zoneId;
        if (zid.length() > 0 && cur.length() > 0 && !zid.equals(cur)) {
            return;
        }
        if (zid.length() == 0 && cur.length() > 0) {
            /* 不知道这份点表是哪条跑区的 → 不能拿它盖掉 raw 里那份（可能正是别校/别校区的） */
            return;
        }
        String js = sp.getString("zone_pts", "");
        if (js == null || js.trim().length() < 4) {
            return;
        }
        /* 谁新听谁的：raw 里那份是「上次 save() 那一刻」的，aux 带自己的时间戳。
           raw 比 aux 新 → 用 raw（别拿旧表盖新表）；aux 比 raw 新 → 用 aux（这才是「刷新点」的意义）。 */
        long auxAt = sp.getLong("zone_pts_at", 0L);
        long rawAt = sp.getLong("at", 0L);
        if (!r.ptList.isEmpty() && (auxAt <= 0L || (rawAt > 0L && rawAt > auxAt))) {
            return;
        }
        try {
            java.util.ArrayList<double[]> pts = new java.util.ArrayList<double[]>();
            java.util.ArrayList<String> nms = new java.util.ArrayList<String>();
            java.util.ArrayList<String> gms = new java.util.ArrayList<String>();
            JSONArray a = new JSONArray(js);
            for (int i = 0; i < a.length(); i++) {
                JSONArray one = a.optJSONArray(i);
                if (one == null || one.length() < 2) {
                    continue;
                }
                double lat = one.optDouble(0), lon = one.optDouble(1);
                if (lat < -90.0d || lat > 90.0d || lon < -180.0d || lon > 180.0d) {
                    continue;
                }
                pts.add(new double[]{lat, lon});
                nms.add(one.length() > 2 ? one.optString(2, "") : "");
                gms.add(one.length() > 3 ? one.optString(3, "") : "");
            }
            if (pts.isEmpty()) {
                return;
            }
            r.ptList.clear();
            r.ptName.clear();
            r.ptGame.clear();
            r.ptList.addAll(pts);
            r.ptName.addAll(nms);
            r.ptGame.addAll(gms);
            /* 原来存的是「跑区补拉的」还是「beforeRun 自己给的」——面板上要能说清 */
            r.ptsFromZoneApi = "zone".equals(sp.getString("zone_pts_src", "zone"));
            r.ptsAt = sp.getLong("zone_pts_at", 0L);
        } catch (Throwable ignore) {
        }
    }

    /** ★ v5.0.19：补拉到的点表单独落盘（raw 是服务端原样数据，不能往里改） */
    public void saveAuxPoints(Context ctx) {
        saveAuxPoints(ctx, this.ptsFromZoneApi);
    }

    /**
     * ★ v5.0.20：**每次拉到点表都存一份**（不管它来自 beforeRun 还是 Run/GetZonePoints）。
     * 原因：hasFaceFlags=false 的学校走 {@link #saveView(Context)}，而 saveView 不写 raw ——
     * 只靠 raw 的话，「🔄 刷新点」拉回来的新点表会丢，重启又退回旧表。
     * 落盘带 zone_id 与来源标记，换跑区/换校区后由 attachAuxPoints 自动作废。
     */
    public void saveAuxPoints(Context ctx, boolean fromZoneApi) {
        if (ctx == null || ptList.isEmpty()) {
            return;
        }
        try {
            JSONArray a = new JSONArray();
            for (int i = 0; i < ptList.size(); i++) {
                JSONArray one = new JSONArray();
                one.put(ptList.get(i)[0]);
                one.put(ptList.get(i)[1]);
                one.put(i < ptName.size() ? ptName.get(i) : "");
                /* ★ v5.0.21：第 4 位存这个点属于哪条跑区 —— 不存的话，重启后
                   「点表只留本跑区」就判不出来了（老格式只有 3 位，读的时候补空串） */
                one.put(i < ptGame.size() && ptGame.get(i) != null ? ptGame.get(i) : "");
                a.put(one);
            }
            long now = System.currentTimeMillis();
            this.ptsAt = now;
            this.ptsFromZoneApi = fromZoneApi;
            ctx.getSharedPreferences(SP, 0).edit()
                    .putString("zone_pts", a.toString())
                    .putString("zone_pts_zone", zoneId == null ? "" : zoneId)
                    .putInt("zone_pts_n", ptList.size())
                    .putString("zone_pts_src", fromZoneApi ? "zone" : "before")
                    .putLong("zone_pts_at", now)
                    .apply();
        } catch (Throwable ignore) {
        }
    }

    /** 从已抓到的 ident 串里读 school_id */
    static String schoolIdOfIdent(Context ctx) {
        try {
            String ident = ctx.getSharedPreferences("ledao", 0).getString("ident", "");
            if (ident == null) {
                return "";
            }
            int i = ident.indexOf("school_id=");
            if (i < 0) {
                return "";
            }
            int j = ident.indexOf('&', i);
            String v = j < 0 ? ident.substring(i + 10) : ident.substring(i + 10, j);
            return v == null ? "" : v.trim();
        } catch (Throwable th) {
            return "";
        }
    }

    public static String cachedPanel(Context ctx) {
        return ctx.getSharedPreferences(SP, 0).getString("panel", "");
    }

    public static long cachedAt(Context ctx) {
        return ctx.getSharedPreferences(SP, 0).getLong("at", 0L);
    }

    /** "1" 才算开；缺字段时用 dflt —— 跟原版 optString(key, dflt) 逐字一致 */
    private static boolean flag(JSONObject o, String key, String dflt) {
        return "1".equals(o.optString(key, dflt).trim());
    }

    private static int intOf(JSONObject o, String key, String dflt) {
        String v = o.optString(key, "");
        if (v == null || v.trim().length() == 0) {
            v = dflt;
        }
        return num(v);
    }

    static int num(String s) {
        if (s == null) {
            return 0;
        }
        try {
            return (int) Double.parseDouble(s.trim());
        } catch (Throwable th) {
            return 0;
        }
    }

    static double dbl(String s) {
        if (s == null || s.trim().length() == 0) {
            return 0d;
        }
        try {
            return Double.parseDouble(s.trim());
        } catch (Throwable th) {
            return 0d;
        }
    }
}