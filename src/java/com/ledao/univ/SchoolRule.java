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

    /* ══════════════════════════════════════════════════════════════════
       ★ v5.0.27：多时段规则（time_rule_arr[]）—— 每个时段独立里程/配速/点数/次数
       ══════════════════════════════════════════════════════════════════ */
    public static final class Win {
        public int startSec;
        public int endSec;
        public double minKm;
        public double maxKm;
        public int paceFast;
        public int paceSlow;
        public int cpNum;
        public int minLogNum;
        public boolean minLogSet;
        public int maxNum;
        public int minNum;

        public boolean contains(int sec) {
            if (startSec == endSec) {
                return true;
            }
            if (startSec < endSec) {
                return sec >= startSec && sec <= endSec;
            }
            return sec >= startSec || sec <= endSec;   // 跨午夜
        }

        public String text() {
            return hhmm(startSec) + "~" + hhmm(endSec);
        }
    }
    public final java.util.List<Win> wins = new java.util.ArrayList<Win>();

    /* ★ v5.0.27：规则元信息 —— 换学校 / 换学期 / 规则停用 / 未认证都有话可说 */
    public String schoolId = "";
    public String schoolName = "";
    public String termId = "";
    public String termDate = "";
    public long termStartMs = 0L;
    public long termEndMs = 0L;
    public String ruleStatus = "";
    public String authStatus = "";
    public String tips = "";
    public String ruleUrl = "";

    /** run_zone_list[] 里每条跑区的 is_default（与 zoneIds 一一对应） */
    public final java.util.List<Boolean> zoneDefault = new java.util.ArrayList<Boolean>();
    /** ★ v5.0.27：跑区真实多边形顶点 {lat,lon}（run_zone_latlng 原顺序）与禁跑区顶点 */
    public final java.util.List<double[]> poly = new java.util.ArrayList<double[]>();
    public final java.util.List<double[]> invalidPoly = new java.util.ArrayList<double[]>();

    /* ★ v5.0.27：规则里其余会影响跑动 / 提交 / 风控口径的字段 */
    public String gyroscopeType = "1";
    public String runCheck = "";
    public String captureType = "";
    public String captureInterval = "";
    public int isCaptureZone = 0;
    public String freeRunStatus = "";
    public String applyFreeUrl = "";
    public String faceVerifyType = "1";
    public int faceStartTime = 0;
    public int faceEndTime = 0;
    public int[][] runningTimes = new int[0][];
    public String weekTime = "";
    public int logLogic = 0;
    public String logMode = "";
    public int passNum = 0;
    public int passRate = 0;
    public int repeatNum = 0;
    public int maxNum = 0;
    public int minNum = 0;
    public int isLimitRange = 0;
    public String pointType = "";
    public String realPointType = "";
    public String randomDistance = "";
    public String dayruleIds = "";
    public int totalLogNum = 0;
    public double totalDistance = 0d;
    public int todayRunUserNum = 0;

    public boolean faceStart = false;
    public boolean faceMiddle = false;
    public boolean faceStop = false;
    public int middleDistance = 0;
    public int timeoutSec = 0;
    public int middleNum = 0;
    public int vibrationNum = 0;
    public int vibrationInterval = 0;
    /** ★ v5.0.29：第三方风控开关 + 抓拍嵌套配置原文 */
    public int checkGeetest = 0;
    public int checkGeedevice = 0;
    public int checkShumeng = 0;
    public int checkDeepknow = 0;
    public int checkDevice = 0;
    public String captureConfigRaw = "";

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
    /** ★ v5.0.28（2.10）：这份是 assets/rule_fallback.json 的裸默认（非实拉、不能用于起跑/判定刷脸） */
    public boolean builtinFallback = false;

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

        /* ★ v5.0.27：先读顶层兜底值，再建多时段表；顶层只给「没下发时段的学校」用，
           或给时段里缺的字段补位（官方 RunHelpData 是逐条覆盖语义）。 */
        double topMin = dbl(data.optString("min_distance", ""));
        double topMax = dbl(data.optString("max_distance", ""));
        int topPs = num(data.optString("min_pace", ""));
        int topPf = num(data.optString("max_pace", ""));
        int topCps = num(data.optString("point_num_online", ""));
        if (topCps <= 0) {
            topCps = data.optInt("point_num", 0);
        }
        if (topCps <= 0) {
            topCps = num(data.optString("point_num_offline", ""));
        }
        if (topCps <= 0) {
            topCps = data.optInt("point_num_offline", 0);
        }
        int topMln = data.optInt("min_log_num", 0);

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
            double bestMin = 0d;
            double bestMax = 0d;
            for (int i = 0; i < n; i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                if (firstWin == null) {
                    firstWin = o;
                }
                int st = num(o.optString("start_time", "0"));
                int en = num(o.optString("end_time", "0"));
                r.windows[i] = new int[]{st, en};
                Win w = new Win();
                w.startSec = st;
                w.endSec = en;
                w.minKm = dbl(o.optString("min_distance", ""));
                if (w.minKm <= 0) w.minKm = topMin;
                w.maxKm = dbl(o.optString("max_distance", ""));
                if (w.maxKm <= 0) w.maxKm = topMax;
                w.paceSlow = num(o.optString("min_pace", ""));
                if (w.paceSlow <= 0) w.paceSlow = topPs;
                w.paceFast = num(o.optString("max_pace", ""));
                if (w.paceFast <= 0) w.paceFast = topPf;
                w.cpNum = num(o.optString("point_num_online", ""));
                if (w.cpNum <= 0) w.cpNum = o.optInt("point_num", 0);
                if (w.cpNum <= 0) w.cpNum = num(o.optString("point_num_offline", ""));
                if (w.cpNum <= 0) w.cpNum = topCps;
                w.minLogNum = num(o.optString("min_log_num", ""));
                if (w.minLogNum <= 0) w.minLogNum = topMln;
                w.minLogSet = w.minLogNum > 0;
                w.maxNum = num(o.optString("max_num", ""));
                w.minNum = num(o.optString("min_num", ""));
                r.wins.add(w);
                if (w.minKm > 0 && (bestMin <= 0 || w.minKm < bestMin)) {
                    bestMin = w.minKm;
                }
                if (w.maxKm > bestMax) {
                    bestMax = w.maxKm;
                }
            }
            if (r.windows[0][0] > 0) {
                r.runStartSec = r.windows[0][0];
            }
            if (r.windows[0][1] > 0) {
                r.runEndSec = r.windows[0][1];
            }
            if (bestMin > 0) {
                r.minKm = bestMin;
            }
            if (bestMax > 0) {
                r.maxKm = bestMax;
            }
            /* 顶层配速/点数/次数：只有时段里没给时才拿它兜底（不再拿顶层盖掉第一段） */
            Win w0 = r.wins.isEmpty() ? null : r.wins.get(0);
            int ps = w0 != null && w0.paceSlow > 0 ? w0.paceSlow : topPs;
            int pf = w0 != null && w0.paceFast > 0 ? w0.paceFast : topPf;
            if (ps > 0) {
                r.paceSlow = ps;
            }
            if (pf > 0) {
                r.paceFast = pf;
            }
            r.cpNum = w0 != null && w0.cpNum > 0 ? w0.cpNum : topCps;
            int mln = w0 != null && w0.minLogNum > 0 ? w0.minLogNum : topMln;
            if (mln > 0) {
                r.minLogNum = mln;
                r.minLogSet = true;
            }
        } else {
            if (topMin > 0) {
                r.minKm = topMin;
            }
            if (topMax > 0) {
                r.maxKm = topMax;
            }
            if (topPs > 0) {
                r.paceSlow = topPs;
            }
            if (topPf > 0) {
                r.paceFast = topPf;
            }
            r.cpNum = topCps;
            if (topMln > 0) {
                r.minLogNum = topMln;
                r.minLogSet = true;
            }
        }
        if (r.maxKm < r.minKm && r.minKm > 0) {
            r.maxKm = r.minKm;
        }
        if (r.paceFast <= 0) {
            r.paceFast = 180;
        }
        if (r.paceSlow <= 0) {
            r.paceSlow = 480;
        }
        if (r.paceSlow < r.paceFast) {
            int tmp = r.paceSlow;
            r.paceSlow = r.paceFast;
            r.paceFast = tmp;
        }

        /* 规则元信息 */
        r.schoolId = data.optString("school_id", "").trim();
        r.schoolName = data.optString("school_name", "").trim();
        r.termId = data.optString("term_id", "").trim();
        r.termDate = data.optString("term_date", "").trim();
        r.termStartMs = parseEpoch(data.optString("term_start_time", ""));
        r.termEndMs = parseEpoch(data.optString("term_end_time", ""));
        if (r.termStartMs <= 0L || r.termEndMs <= 0L) {
            long[] se = parseTermDate(r.termDate);
            if (r.termStartMs <= 0L) r.termStartMs = se[0];
            if (r.termEndMs <= 0L) r.termEndMs = se[1];
        }
        r.ruleStatus = data.optString("rule_status", "").trim();
        r.authStatus = data.optString("authStatus", data.optString("auth_status", "")).trim();
        r.tips = data.optString("tips", "");
        r.ruleUrl = data.optString("ruleUrl", "");

        /* 其余规则字段 */
        r.gyroscopeType = data.optString("gyroscope_type", "1").trim();
        r.runCheck = data.optString("run_check", "");
        /* ★ v5.0.29：4.3.3 真实结构是 capture_config:{capture_type,capture_interval,...}；
           老样本/测试 fixture 也可能放在顶层，两处都读，嵌套优先。 */
        r.captureType = data.optString("capture_type", "");
        r.captureInterval = data.optString("capture_interval", "");
        JSONObject capCfg = data.optJSONObject("capture_config");
        if (capCfg != null && capCfg.length() > 0) {
            r.captureConfigRaw = capCfg.toString();
            if (capCfg.has("capture_type")) {
                r.captureType = capCfg.optString("capture_type", r.captureType).trim();
            }
            if (capCfg.has("capture_interval")) {
                r.captureInterval = capCfg.optString("capture_interval", r.captureInterval).trim();
            }
        }
        r.isCaptureZone = data.optInt("is_capture_zone", 0);
        r.checkGeetest = data.optInt("is_check_geetest", 0);
        r.checkGeedevice = data.optInt("is_check_geedevice", 0);
        r.checkShumeng = data.optInt("is_check_shumeng", 0);
        r.checkDeepknow = data.optInt("is_check_deepkonw", 0);
        r.checkDevice = data.optInt("is_check_device", 0);
        r.freeRunStatus = data.optString("freerun_status", "");
        r.applyFreeUrl = data.optString("apply_free_url", "");
        r.logLogic = data.optInt("log_logic", 0);
        r.logMode = data.optString("log_mode", "");
        r.passNum = data.optInt("pass_num", 0);
        r.passRate = data.optInt("pass_rate", 0);
        r.repeatNum = data.optInt("repeat_num", 0);
        r.maxNum = data.optInt("max_num", 0);
        if (r.wins.isEmpty() && firstWin == null) {
            r.minNum = data.optInt("min_num", 0);
        } else if (firstWin != null) {
            r.minNum = num(firstWin.optString("min_num", "0"));
        }
        r.isLimitRange = data.optInt("is_limit_range", 0);
        r.pointType = data.optString("point_type", "");
        r.realPointType = data.optString("real_point_type", "");
        r.randomDistance = data.optString("random_distance", "");
        r.dayruleIds = data.optString("dayrule_ids", "");
        r.totalLogNum = data.optInt("total_log_num", 0);
        r.totalDistance = dbl(data.optString("total_distance", ""));
        r.todayRunUserNum = data.optInt("today_run_user_num", 0);
        JSONArray rt = data.optJSONArray("running_time");
        if (rt == null && data.optJSONObject("running_time") != null) {
            rt = new JSONArray();
            rt.put(data.optJSONObject("running_time"));
        }
        if (rt != null) {
            r.runningTimes = new int[rt.length()][];
            for (int i = 0; i < rt.length(); i++) {
                JSONObject o = rt.optJSONObject(i);
                if (o != null) {
                    r.runningTimes[i] = new int[]{num(o.optString("start_time", "0")),
                            num(o.optString("end_time", "0"))};
                }
            }
        }
        JSONArray wt = data.optJSONArray("week_time");
        if (wt != null) {
            r.weekTime = wt.toString();
        } else {
            r.weekTime = data.optString("week_time", "");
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
            r.faceVerifyType = fc.optString("face_verify_type", "1").trim();
            r.faceStartTime = intOf(fc, "start_time", "0");
            r.faceEndTime = intOf(fc, "end_time", "0");
            if (r.middleNum <= 0 && r.faceMiddle) {
                r.middleNum = 1;
            }
        }
        /* 没有 fc 的时候**什么都不推断** —— 以前这里写死成「is_check_face 不是 "0" 就要刷脸」，
           缺字段时 `!"0".equals("")` 恒为 true，等于把「服务端没说要」当成了「服务端要」，
           正好把「本校未注册刷脸服务」的学校推成整场被人脸掐掉。现在留空，由 faceRegistered() 判。 */

        r.zone = parseZone(data.optString("run_zone_latlng", ""));
        /* ★ v5.0.27：多边形顶点原顺序（lat,lon）—— 非矩形跑区按真多边形裁剪 */
        JSONArray zla = data.optJSONArray("run_zone_latlng");
        if (zla != null) {
            for (int i = 0; i < zla.length(); i++) {
                String[] xy = String.valueOf(zla.opt(i)).split(",");
                if (xy.length < 2) {
                    continue;
                }
                try {
                    double lon = Double.parseDouble(xy[0].trim());
                    double lat = Double.parseDouble(xy[1].trim());
                    if (lat >= -90d && lat <= 90d && lon >= -180d && lon <= 180d) {
                        r.poly.add(new double[]{lat, lon});
                    }
                } catch (Throwable ignored) {
                }
            }
        } else {
            /* 老格式是 "lon,lat;lon,lat" 字符串，照样按原顺序收成多边形 */
            String zs = data.optString("run_zone_latlng", "");
            if (zs != null) {
                java.util.regex.Matcher m = java.util.regex.Pattern
                        .compile("(-?\\d{1,3}(?:\\.\\d+)?)\\s*,\\s*(-?\\d{1,3}(?:\\.\\d+)?)")
                        .matcher(zs);
                while (m.find()) {
                    r.poly.add(new double[]{Double.parseDouble(m.group(2)), Double.parseDouble(m.group(1))});
                }
            }
        }
        JSONArray zli = data.optJSONArray("run_zone_latlng_invalid");
        if (zli != null) {
            for (int i = 0; i < zli.length(); i++) {
                String[] xy = String.valueOf(zli.opt(i)).split(",");
                if (xy.length < 2) {
                    continue;
                }
                try {
                    double lon = Double.parseDouble(xy[0].trim());
                    double lat = Double.parseDouble(xy[1].trim());
                    if (lat >= -90d && lat <= 90d && lon >= -180d && lon <= 180d) {
                        r.invalidPoly.add(new double[]{lat, lon});
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        r.zoneId = data.optString("run_zone_id", "").trim();
        r.zoneName = data.optString("run_zone_name", "").trim();
        r.zoneNum = num(data.optString("run_zone_num", "0"));
        /* ★ v5.0.21：这个账号到底有几条跑区、各叫什么。多校区学校的点表可能混着几条，
           要判断「这个点是不是我这场的」，得先知道本场是哪条（zoneId）。
           ★ v5.0.27：真机 4.3.3 的 run_zone_list 单条时是 JSONObject 不是数组！两种都吃。 */
        JSONArray zl = data.optJSONArray("run_zone_list");
        if (zl == null && data.optJSONObject("run_zone_list") != null) {
            zl = new JSONArray();
            zl.put(data.optJSONObject("run_zone_list"));
        }
        if (zl != null) {
            for (int i = 0; i < zl.length(); i++) {
                JSONObject z = zl.optJSONObject(i);
                if (z == null) {
                    continue;
                }
                r.zoneIds.add(z.optString("id", "").trim());
                r.zoneNames.add(z.optString("name", "").trim());
                String df = z.optString("is_default", "0").trim();
                r.zoneDefault.add(Boolean.valueOf("1".equals(df) || "true".equalsIgnoreCase(df)));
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

    /** 一天的秒数（本地时区） */
    private static int secOfDay(long nowMs) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(nowMs);
        return c.get(Calendar.HOUR_OF_DAY) * 3600 + c.get(Calendar.MINUTE) * 60 + c.get(Calendar.SECOND);
    }

    /** 当前生效的计分时段（多时段学校按「现在」选段）；没下发时段返回 null */
    public Win pickWindow(long nowMs) {
        if (wins.isEmpty()) {
            return null;
        }
        int sec = secOfDay(nowMs);
        for (int i = 0; i < wins.size(); i++) {
            Win w = wins.get(i);
            if (w != null && w.contains(sec)) {
                return w;
            }
        }
        return null;
    }

    /**
     * 把「当前生效时段」的参数应用到本实例的 minKm/maxKm/pace/cpNum/minLogNum 上，
     * 之后 panel()/起跑参数直接用即可。不在时段内返回 null（不改动）。
     */
    public Win useWindow(long nowMs) {
        Win w = pickWindow(nowMs);
        if (w == null) {
            return null;
        }
        applyWin(w);
        return w;
    }

    /** 强行按某个时段（_forceWin）覆盖，供测试/显式选择用 */
    public void applyWin(Win w) {
        if (w == null) {
            return;
        }
        if (w.minKm > 0) this.minKm = w.minKm;
        if (w.maxKm > 0) this.maxKm = w.maxKm;
        if (w.paceFast > 0) this.paceFast = w.paceFast;
        if (w.paceSlow > 0) this.paceSlow = w.paceSlow;
        if (w.cpNum > 0) this.cpNum = w.cpNum;
        if (w.minLogSet && w.minLogNum > 0) {
            this.minLogNum = w.minLogNum;
            this.minLogSet = true;
        }
    }

    public boolean inScoringWindow(long nowMs) {
        if (wins.isEmpty()) {
            if (windows == null || windows.length == 0) {
                return true;
            }
            int sec = secOfDay(nowMs);
            for (int[] w : windows) {
                if (w == null) {
                    continue;
                }
                int st = w[0], en = w[1];
                if (st == en) {
                    return true;
                }
                if (st < en ? (sec >= st && sec <= en) : (sec >= st || sec <= en)) {
                    return true;
                }
            }
            return false;
        }
        return pickWindow(nowMs) != null;
    }

    /** 下一个可计分时段（提示文案用）；没有时段返回空串 */
    public String nextWindowText(long nowMs) {
        if (wins.isEmpty()) {
            return "";
        }
        int nowSec = secOfDay(nowMs);
        Win best = null;
        int bestGap = Integer.MAX_VALUE;
        for (int i = 0; i < wins.size(); i++) {
            Win w = wins.get(i);
            if (w == null) {
                continue;
            }
            int gap = w.startSec - nowSec;
            if (gap < 0) {
                gap += 86400;
            }
            if (gap < bestGap) {
                bestGap = gap;
                best = w;
            }
        }
        if (best == null) {
            return "";
        }
        return best.text() + " 开始（还有 " + Math.max(1, bestGap / 60) + " 分钟）";
    }

    /** 星期是否允许（week_time 形如 ["1","2","3","4","5","6","0"]；空/未下发视为不限） */
    public boolean weekdayAllowed(long nowMs) {
        if (weekTime == null || weekTime.length() < 3) {
            return true;
        }
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(nowMs);
        int cal = c.get(Calendar.DAY_OF_WEEK);            // 1=周日
        String day = String.valueOf(cal == Calendar.SUNDAY ? 0 : cal - 1);
        return weekTime.indexOf("\"" + day + "\"") >= 0 || weekTime.indexOf(day) >= 0;
    }

    /** 规则状态提示（空 = 没问题）；不作为拦路虎，只给界面/日志说清楚 */
    public String metaWarning(long nowMs) {
        StringBuilder sb = new StringBuilder();
        if (ruleStatus.length() > 0 && !"1".equals(ruleStatus)) {
            sb.append("规则状态 rule_status=").append(ruleStatus).append("（不在启用状态）；");
        }
        if (termEndMs > 0L && nowMs > termEndMs) {
            sb.append("已过本学期（").append(termDate).append("）；");
        } else if (termStartMs > 0L && nowMs < termStartMs) {
            sb.append("本学期还没开始（").append(termDate).append("）；");
        }
        if (authStatus.length() > 0 && !"2".equals(authStatus)) {
            sb.append("认证状态 authStatus=").append(authStatus).append("（未认证/认证失败，跑步可能不关联课外成绩）；");
        }
        if (sb.length() > 0) {
            sb.setLength(sb.length() - 1);
        }
        return sb.toString();
    }

    /** 学校 · 校区 · 学期 一行 */
    public String metaLine() {
        if (builtinFallback) {
            return "内置默认规则（非实拉，不能起跑）";
        }
        StringBuilder sb = new StringBuilder();
        sb.append(schoolName.length() > 0 ? schoolName : ("学校 " + (schoolId.length() > 0 ? schoolId : "?")));
        if (zoneName.length() > 0) {
            sb.append(" · ").append(zoneName);
        }
        if (termDate.length() > 0) {
            sb.append(" · 学期 ").append(termDate);
        }
        return sb.toString();
    }

    /** 点在跑区多边形内（射线法）；没有多边形顶点时退回包围盒 */
    public boolean inZone(double lat, double lon) {
        if (poly.size() >= 3) {
            double minLat = 90, maxLat = -90, minLon = 180, maxLon = -180;
            for (int i = 0; i < poly.size(); i++) {
                minLat = Math.min(minLat, poly.get(i)[0]);
                maxLat = Math.max(maxLat, poly.get(i)[0]);
                minLon = Math.min(minLon, poly.get(i)[1]);
                maxLon = Math.max(maxLon, poly.get(i)[1]);
            }
            if (lat < minLat || lat > maxLat || lon < minLon || lon > maxLon) {
                return false;
            }
            return pointInPoly(poly, lat, lon);
        }
        if (zone == null || zone.length != 4) {
            return false;
        }
        return lat <= zone[0] && lat >= zone[2] && lon >= zone[1] && lon <= zone[3];
    }

    /** 射线法：inside=true 表示在多边形内 */
    public static boolean pointInPoly(java.util.List<double[]> p, double lat, double lon) {
        boolean inside = false;
        int n = p.size();
        for (int i = 0, j = n - 1; i < n; j = i++) {
            double yi = p.get(i)[0], xi = p.get(i)[1];
            double yj = p.get(j)[0], xj = p.get(j)[1];
            boolean cross = ((yi > lat) != (yj > lat))
                    && (lon < (xj - xi) * (lat - yi) / (yj - yi + 1e-18d) + xi);
            if (cross) {
                inside = !inside;
            }
        }
        return inside;
    }

    /** 在禁跑多边形里？（有 invalid 顶点时用其包围盒粗判） */
    public boolean inInvalidZone(double lat, double lon) {
        if (invalidPoly.size() < 3) {
            return false;
        }
        double minLat = 90, maxLat = -90, minLon = 180, maxLon = -180;
        for (int i = 0; i < invalidPoly.size(); i++) {
            minLat = Math.min(minLat, invalidPoly.get(i)[0]);
            maxLat = Math.max(maxLat, invalidPoly.get(i)[0]);
            minLon = Math.min(minLon, invalidPoly.get(i)[1]);
            maxLon = Math.max(maxLon, invalidPoly.get(i)[1]);
        }
        return lat >= minLat && lat <= maxLat && lon >= minLon && lon <= maxLon;
    }

    /** unix 秒/毫秒时间戳字符串 → 毫秒；解析不出返回 0 */
    static long parseEpoch(String s) {
        if (s == null || s.trim().length() == 0) {
            return 0L;
        }
        try {
            long v = Long.parseLong(s.trim());
            if (v <= 0L) return 0L;
            if (v < 100000000000L) v *= 1000L;      // 秒 → 毫秒
            return v;
        } catch (Throwable th) {
            return 0L;
        }
    }

    /** "2026.08.01~2027.02.06" → {起, 止} 毫秒；解析不出返回 {0,0} */
    static long[] parseTermDate(String s) {
        long[] out = new long[]{0L, 0L};
        if (s == null) {
            return out;
        }
        String[] parts = s.trim().split("[~～\\-—至]");
        if (parts.length < 2) {
            return out;
        }
        try {
            java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("yyyy.MM.dd", Locale.US);
            fmt.setLenient(false);
            out[0] = fmt.parse(parts[0].trim()).getTime();
            out[1] = fmt.parse(parts[1].trim()).getTime() + 86399000L;
        } catch (Throwable ignored) {
        }
        return out;
    }

    /** 规则面板：提取令牌后原样打日志，用户一眼看到「这所学校到底要什么」 */
    public String panel() {
        StringBuilder sb = new StringBuilder();
        if (builtinFallback) {
            sb.append("┌─ 内置默认规则（assets/rule_fallback.json，非实拉）────\n");
            sb.append("│ ⚠ 注意    这是一份不含任何学校实测数据的裸默认：没有跑区、没有打卡点、没有刷脸证据\n");
            sb.append("│           只能用来让界面有默认值，不能起跑，也不参与刷脸判定\n");
        } else {
            sb.append("┌─ 本校跑步规则（beforeRunV260 实拉）────────────\n");
        }
        sb.append("│ 学校      ").append(builtinFallback ? "（内置默认，非实拉）"
                        : (schoolName.length() > 0 ? schoolName : "（没下发校名）"))
                .append(!builtinFallback && schoolId.length() > 0 ? "（#" + schoolId + "）" : "").append('\n');
        if (termDate.length() > 0 || termId.length() > 0) {
            sb.append("│ 学期      ").append(termDate.length() > 0 ? termDate : "-")
                    .append(termId.length() > 0 ? "（term_id " + termId + "）" : "").append('\n');
        }
        String mw = metaWarning(System.currentTimeMillis());
        if (mw.length() > 0) {
            sb.append("│ ⚠ 状态    ").append(mw).append('\n');
        }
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
        if (!wins.isEmpty()) {
            sb.append("│ 当前时段  ");
            Win nowWin = pickWindow(System.currentTimeMillis());
            if (nowWin != null) {
                sb.append("✅ ").append(nowWin.text())
                        .append(String.format(Locale.US, "（%.2f~%.2f km / 配速 %d~%d / %d 个点）",
                                nowWin.minKm, nowWin.maxKm, nowWin.paceFast, nowWin.paceSlow, nowWin.cpNum));
            } else {
                sb.append("❌ 现在不在任何计分时段；下一个 ").append(nextWindowText(System.currentTimeMillis()));
            }
            sb.append('\n');
            if (wins.size() > 1) {
                sb.append("│ 全部时段  ");
                for (int i = 0; i < wins.size(); i++) {
                    if (i > 0) sb.append(" / ");
                    Win w = wins.get(i);
                    sb.append(w.text()).append(String.format(Locale.US, "(%.1f~%.1fkm)",
                            w.minKm, w.maxKm));
                }
                sb.append('\n');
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
                        : (ptList.isEmpty() ? "（服务端没下发 → 不能规划计分路线，先补拉/换校区）" : "（beforeRun 下发）"))
                .append('\n');
        if (zoneIds.size() > 1) {
            sb.append("│ 跑区列表  ");
            for (int i = 0; i < zoneIds.size(); i++) {
                if (i > 0) sb.append(" / ");
                sb.append(zoneNames.size() > i ? zoneNames.get(i) : ("id " + zoneIds.get(i)));
                if (zoneDefault.size() > i && zoneDefault.get(i).booleanValue()) {
                    sb.append("[默认]");
                }
                if (zoneIds.get(i).equals(zoneId)) {
                    sb.append(" ← 本场");
                }
            }
            sb.append('\n');
        }
        if (poly.size() >= 3) {
            sb.append("│ 跑区形状  ").append(poly.size()).append(" 个顶点（真多边形")
                    .append(invalidPoly.size() >= 3 ? " + " + invalidPoly.size() + " 个禁跑点" : "").append("）\n");
        }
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
        if (totalLogNum > 0 || totalDistance > 0d) {
            sb.append(String.format(Locale.US, "│ 统计      累计 %d 次 / %.2f km%s%n",
                    totalLogNum, totalDistance,
                    todayRunUserNum > 0 ? (" · 今日 " + todayRunUserNum + " 人在跑") : ""));
        }
        if ("2".equals(faceVerifyType)) {
            sb.append("│ 刷脸方式  face_verify_type=2（支付宝小程序）—— 起跑/途中/跑后自动跳转支付宝，")
                    .append("按 Run2/getZfbFaceVerifyRecord 轮询结果，无需本地上传照片\n");
        } else if (faceStartTime > 0 || faceEndTime > 0) {
            sb.append("│ 刷脸时段  ").append(hhmm(faceStartTime)).append("~").append(hhmm(faceEndTime)).append('\n');
        }
        if (vibrationNum > 0 && vibrationInterval > 0) {
            sb.append("│ 刷脸震动  服务端要求每 ").append(vibrationInterval).append(" s 震 ").append(vibrationNum).append(" 下（助手静默，不震）\n");
        }
        if (gyroOff()) {
            sb.append("│ 陀螺仪    gyroscope_type=0 —— 本场不上传 Run2/gyroscope\n");
        }
        if (captureOn()) {
            sb.append("│ 抓拍      capture_type=").append(captureType)
                    .append(" interval=").append(captureInterval)
                    .append(" is_capture_zone=").append(isCaptureZone)
                    .append("（引擎按 Run2/getCapturePointInfos / getCaptureStatus 协议执行）\n");
        }
        if (runCheck != null && runCheck.trim().length() > 0) {
            sb.append("│ 监控      run_check 非空（引擎按官方 plan 1/4/5/6 采样并回传 run_check_res）\n");
        }
        String risks = thirdPartyRisk();
        if (risks.length() > 0) {
            sb.append("│ ⚠ 第三方校验  ").append(risks)
                    .append(" —— 未集成对应 SDK，本场可能被服务端风控；已按开关注明，不会静默忽略\n");
        }
        if ("1".equals(freeRunStatus)) {
            sb.append("│ ⚠ 自由跑  freerun_status=1 —— 当前按校园跑流程提交\n");
        }
        sb.append("└──────────────────────────────────────────────");
        return sb.toString();
    }

    public boolean gyroOff() {
        return "0".equals(gyroscopeType);
    }

    /** ★ v5.0.29：刷脸走支付宝小程序？ */
    public boolean faceAlipay() {
        return "2".equals(faceVerifyType);
    }

    /** ★ v5.0.29：抓拍策略是否启用（type 1/2） */
    public boolean captureOn() {
        String t = captureType == null ? "" : captureType.trim();
        return (t.length() > 0 && !"0".equals(t)) || isCaptureZone != 0;
    }

    /** ★ v5.0.29：第三方/设备校验开关文字（空 = 都没开） */
    public String thirdPartyRisk() {
        StringBuilder sb = new StringBuilder();
        if (checkGeetest == 1) appendRisk(sb, "极验 is_check_geetest=1");
        if (checkGeedevice == 1) appendRisk(sb, "GeeDevice is_check_geedevice=1");
        if (checkShumeng == 1) appendRisk(sb, "数美 is_check_shumeng=1");
        if (checkDeepknow == 1) appendRisk(sb, "深知 is_check_deepkonw=1");
        if (checkDevice == 1) appendRisk(sb, "设备校验 is_check_device=1");
        return sb.toString();
    }

    private static void appendRisk(StringBuilder sb, String s) {
        if (sb.length() > 0) sb.append(" / ");
        sb.append(s);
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
        String ownerSchool = schoolId.length() > 0 ? schoolId : schoolIdOfIdent(ctx);
        String ownerUid = identVal(ctx, "uid");
        ctx.getSharedPreferences(SP, 0).edit()
                .putString("raw", raw == null ? "" : raw)
                .putLong("at", fetchedAt)
                /* ★ v5.0.27：记下这份规则属于哪所学校/哪个号 —— 换校/换号后旧规则自动不算数 */
                .putString("owner_school", ownerSchool == null ? "" : ownerSchool)
                .putString("owner_uid", ownerUid == null ? "" : ownerUid)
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
            /* ★ v5.0.27：换学校隔离 —— 存盘时记了 owner_school（老版本没记就用 raw 里的
               school_id）；跟当前 ident 的 school_id 对不上 → 这份旧校规则不算数。 */
            String curSchool = schoolIdOfIdent(ctx);
            String owner = sp.getString("owner_school", "");
            if (owner == null || owner.trim().length() == 0) {
                owner = r.schoolId;
            }
            if (curSchool.length() > 0 && owner != null && owner.trim().length() > 0
                    && !owner.trim().equals(curSchool)) {
                return null;
            }
            attachAuxPoints(sp, r);
            return r.live ? r : null;
        } catch (Throwable th) {
            return null;
        }
    }

    /** 清掉本校规则缓存 + 点表 + 刷脸槽位（换学校 / 换账号时调） */
    public static void clearCache(Context ctx) {
        clearCache(ctx, true);
    }

    public static void clearCache(Context ctx, boolean clearFacePhotos) {
        if (ctx == null) {
            return;
        }
        try {
            ctx.getSharedPreferences(SP, 0).edit().clear().apply();
        } catch (Throwable ignored) {
        }
        if (clearFacePhotos) {
            clearFacePhotos(ctx);
        }
    }

    /** 删掉本机上的刷脸槽位照片（face_pre/mid/post/midN），换账号时旧脸不能留给新号 */
    public static void clearFacePhotos(Context ctx) {
        if (ctx == null) {
            return;
        }
        try {
            java.io.File dir = ctx.getFilesDir();
            java.io.File[] fs = dir == null ? null : dir.listFiles();
            if (fs == null) {
                return;
            }
            for (int i = 0; i < fs.length; i++) {
                String n = fs[i].getName();
                if (n != null && n.startsWith("face_") && n.endsWith(".jpg")) {
                    fs[i].delete();
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * ★ v5.0.27：新身份到手时调用 —— 比较新旧 uid / school_id：
     *   · 学校变了 → 清规则缓存 + 点表 + 刷脸槽位（新校会由 refreshTermStats 实拉覆盖）
     *   · 只换了账号（同校）→ 清刷脸槽位；同校规则保留（点表同校可复用）
     *   · 同名同校 → 不动
     * @return 是否发生了清理
     */
    public static boolean onIdentityMaybeChanged(Context ctx, String ident) {
        if (ctx == null) {
            return false;
        }
        String newUid = valueOfIdent(ident, "uid");
        String newSchool = valueOfIdent(ident, "school_id");
        SharedPreferences sp = ctx.getSharedPreferences(SP, 0);
        String oldUid = sp.getString("owner_uid", "");
        String oldSchool = sp.getString("owner_school", "");
        if ((oldSchool == null || oldSchool.length() == 0) || (oldUid == null || oldUid.length() == 0)) {
            /* 老版本存量：用 raw 里的 school_id 补一次，不清理 */
            if (oldSchool == null || oldSchool.length() == 0) {
                String raw = sp.getString("raw", "");
                if (raw != null && raw.length() > 10) {
                    try {
                        oldSchool = new JSONObject(raw).optString("school_id", "").trim();
                    } catch (Throwable ignored) {
                    }
                }
            }
            if (newUid != null && newUid.length() > 0 && newSchool != null && newSchool.length() > 0) {
                sp.edit().putString("owner_uid", newUid).putString("owner_school", newSchool).apply();
            }
            return false;
        }
        boolean schoolChanged = newSchool != null && newSchool.length() > 0 && !newSchool.equals(oldSchool);
        boolean uidChanged = newUid != null && newUid.length() > 0 && !newUid.equals(oldUid);
        if (schoolChanged) {
            clearCache(ctx, true);
            return true;
        }
        if (uidChanged) {
            clearFacePhotos(ctx);
            sp.edit().putString("owner_uid", newUid).apply();
            return true;
        }
        return false;
    }

    /** 从 ident 串里取某个键 */
    public static String valueOfIdent(String ident, String key) {
        if (ident == null || key == null) {
            return "";
        }
        String needle = key + "=";
        int i = ident.indexOf(needle);
        if (i < 0) {
            return "";
        }
        int j = ident.indexOf('&', i);
        String v = j < 0 ? ident.substring(i + needle.length()) : ident.substring(i + needle.length(), j);
        return v == null ? "" : v.trim();
    }

    static String identVal(Context ctx, String key) {
        try {
            String ident = ctx.getSharedPreferences("ledao", 0).getString("ident", "");
            return valueOfIdent(ident, key);
        } catch (Throwable th) {
            return "";
        }
    }

    /** 从缓存还原（重启后不用重新提取令牌也能拿到跑区/规则）；没实拉规则才退回内置裸默认 */
    public static SchoolRule load(Context ctx) {
        SchoolRule r = loadFaceEvidence(ctx);
        if (r != null) {
            return r;
        }
        return loadFallback(ctx);
    }

    /**
     * ★ v5.0.28（2.10）：APK 内置兜底 = **显式裸默认**（assets/rule_fallback.json），
     * 不再要求某个 school_id 匹配（旧 school_id=0 永远不命中 = 形同虚设）。
     * 它只给界面一个「内置默认（未实拉）」状态：没有跑区/打卡点/刷脸证据，
     * live=false、builtinFallback=true，startRun 会因此拦下；
     * 刷脸判定走 loadFaceEvidence() 返回 null，不会被默认值骗。
     */
    public static SchoolRule loadFallback(Context ctx) {
        if (ctx == null) {
            return null;
        }
        try {
            java.io.InputStream is = ctx.getAssets().open("rule_fallback.json");
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) {
                bo.write(buf, 0, n);
            }
            is.close();
            JSONObject data = new JSONObject(new String(bo.toByteArray(), "UTF-8"));
            return parseBuiltinDefault(data);
        } catch (Throwable th) {
            return null;
        }
    }

    /** ★ v5.0.28（2.10）：把裸默认 JSON 标成内置兜底（无 Context 单测也走这里） */
    public static SchoolRule parseBuiltinDefault(JSONObject data) {
        SchoolRule r = parse(data);
        r.fetchedAt = 0L;
        r.schoolId = "";
        r.schoolName = "";
        r.live = false;
        r.builtinFallback = true;
        return r;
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
        /* ★ v5.0.27：只回本跑区的点，不够也不拿别条跑区的点来凑
           （跨区 game_id 报上去服务端判「点位不合规」）；一个本区点都没标出来才退回全部。 */
        if (keep.isEmpty()) {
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