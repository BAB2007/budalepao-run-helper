package com.ledao.univ;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.SortedMap;
import java.util.TimeZone;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.json.JSONArray;
import org.json.JSONObject;

/* loaded from: classes.dex */
public class Ledao {
    public static final String API = "/v3/api.php/";
    public static final String APP_KEY = "rDJiNB9j7vD2";
    public static final String APP_KEY_V2 = "eFoqdHOdDy6ViJ0i";
    public static final String BASE = "https://api2.lptiyu.com";
    public static final String DEFAULT_UMID = "ab82863e63d59e250a3d836c44277484od";
    public static final int FACE_AT_SEC = 18;
    private static final String FACE_MID = "/data/data/com.ledao.univ/files/face_mid.jpg";
    public static final String FACE_MID_NAME = "face_mid.jpg";
    public static final String FACE_OK_MID_NAME = "face_mid_ok.jpg";
    private static final String FACE_OK_MID_PHOTO = "/data/data/com.ledao.univ/files/face_mid_ok.jpg";
    public static final String FACE_OK_NAME = "face_pre_ok.jpg";
    private static final String FACE_OK_PHOTO = "/data/data/com.ledao.univ/files/face_pre_ok.jpg";
    private static final String FACE_PRE = "/data/data/com.ledao.univ/files/face_pre.jpg";
    public static final String FACE_PRE_NAME = "face_pre.jpg";
    private static final String FILES_DIR = "/data/data/com.ledao.univ/files/";
    public static final String KNOWN_DEVICE_ID = "ffffffff-af0e-5497-ffff-ffffef05ac4a";
    public static final String NEW_IV = "K6iv85jBD8jgf32D";
    public static final String NEW_KEY = "Wet2C8d34f62ndi3";
    public static final String REQ_IV = "ZUrAS2lUidjyY2gK";
    public static final String REQ_KEY = "goMEzJ1pDpncNHb9";
    public static final String RESP_IV = "K6iv85jBD8jgf32D";
    public static final String RESP_KEY = "Wet2C8d34f62ndi3";
    static final int SEN_FIX_SAMPLES = 30;
    static final long SEN_PERIOD_MS = 120000;
    static final long SEN_WIN_MS = 10000;
    public static final double TAIL_MIN_PACE_S_PER_KM = 180.0d;
    public static final String UA = "Dalvik/2.1.0 (Linux; U; Android 10; MI 8 UD MIUI/V12.5.2.0.QECCNXN)";
    private static final String UNRESERVED = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_.~";
    public String captureInterval;
    public String captureType;
    public volatile double faceAtM;
    public String faceConfig;
    public volatile int faceMiddleDistance;
    public volatile boolean faceMiddleDone;
    public volatile int faceMiddleNum;
    public volatile boolean faceMiddleStatus;
    public volatile boolean faceOk;
    public volatile boolean faceStartStatus;
    public volatile boolean faceStopStatus;
    public volatile String faceVerifyId;
    public String freeRunStatus;
    public int gpsMaxDistance;
    public int gpsPrecLog;
    public int gpsPrecProcess;
    public int gpsPrecStart;
    private final TreeMap<String, String> ident;
    public double lastCadence;
    private volatile String lastFaceId;
    private volatile String lastFaceInfo;
    private volatile int lastFaceStatus;
    private String lastLpi1Key;
    private volatile int lastStepTotal;
    public double lastStride;
    public String localIp;
    private final Log log;
    public int lpi1Count;
    public boolean needFace;
    public double offLatDeg;
    public double offLonDeg;
    public boolean randomRoute;
    private volatile boolean refreshTried;
    private final Random rnd;
    public int[] routeCpN;
    public long routeSeed;
    /** ★ 界面手绘的那条线（{lat,lon} 密集折线）—— run() 里原样交给引擎，引擎不再自己生成 */
    public java.util.List<double[]> routePts;
    /** ★ 本场必过打卡点的坐标 —— 引擎按它定 point_ids（不再自己另抽一对） */
    public java.util.List<double[]> routeMust;
    public volatile boolean sessionDead;
    public volatile int sessionDeadStatus;
    public volatile String srvStartTime;
    private volatile boolean stopped;
    public double strideScale;
    public volatile long stsFetchedAt;
    /** 最近一次 OSS 请求失败时服务端回的原文（403/400 到底说了什么，不摘就等于只有三个数字） */
    public String lastOssErr = "";
    public String termId;
    public final List<double[]> zoneRect;
    public static final String[] LPI0_KEYS = {"L3xP7kQ2fD9sH5jR", "Z5tF8gS3dA7hJ2pQ", "Q2mK7jP3nL5iO9uY", "D9fG3hJ7kL2pM5rN", "P7bN2vF9cD4mK6jA", "H5jG8fD3sA6dF9gH", "X8rV3tB6yG9hN4kP", "M3dS5fG8hJ2kL7pR", "F6dG2hJ5kL8pM3rN", "V5bC3nM8vX4cZ6dF", "B8vN5cM2xZ9dF3gJ", "N3mK6lJ8pO5iU2yT", "T6rE2yU5iO8pJ3lK", "W9qE3sA6dF5gH7jK", "S4dF8aQ3wE6rT5yU"};
    public static final String[] LPI0_IVS = {"N8wB4mG6vK2rT9cE", "Y6rU3eW9qX4sC8vB", "W4sE8qR2tT5yU3iO", "B6vC8nX3mZ5dF7gH", "S3hG5jJ8dL7fT2wQ", "K7lJ2pO5iU8yT3rE", "E2sW5qA3dZ7fC8jM", "C4tY9rU6eW3qX5sZ", "Z7xC5vB3nA9sD2fH", "J9kL2jH5gD3fS7dA", "H4kL7jP2mQ5rT8sW", "G5hF7dS9fA3gH4jK", "J7kH3gF5dS8aQ2wE", "R5tY2eU7iO8pJ3lK", "I2uO5pJ8lK3jH7gF"};
    private static final Pattern UMID_SHAPE = Pattern.compile("[0-9a-f]{32}od");
    /** ★ v5.0.28：4.3.3 stopRunV278 白名单（基线 37 + oaid/sim_sign/sim_code/start_time_face；动态 lpX 另放行） */
    public static final String[] STOP_REAL_KEYS = {"distance", "end_time", "error_code", "file_img", "game_id", "gee_token", "ip", "is_running_area_valid", "is_timeout_zfb", "log_data", "mac", "mobileDeviceId", "mobileModel", "mobileOsVersion", "newMobileDeviceId", "nonce", "ostype", "pass_effective_num", "pass_total", "record_file", "record_img", "record_str", "run_check_res", "run_face_verify_id", "school_id", "start_time", "step_info", "step_num", "student_num", "term_id", "timestamp", "token", "uid", "used_time", "version", "version_name", "oaid", "sim_sign", "sim_code", "start_time_face"};
    /** ★ v5.0.28：追加 oaid/newMobileDeviceId/umid/sim_sign/sim_code（老 18 键顺序不变） */
    private static final String[] ID_KEYS = {"uid", "user_id", "token", "access_token", "refresh_token", "refresh_expire", "role", "school_id", "student_num", "card_id", "duid", "psid", "mobileDeviceId", "mobileModel", "mobileOsVersion", "ostype", "version", "version_name", "oaid", "newMobileDeviceId", "umid", "sim_sign", "sim_code"};
    public volatile String umid = DEFAULT_UMID;
    public volatile int lpi0Count = 0;
    public volatile String lastLpi0Key = "-";

    public static final class FaceFix {
        public final byte[] bytes;
        public final boolean lossy;
        public final String note;

        FaceFix(byte[] bArr, String str, boolean z) {
            this.bytes = bArr;
            this.note = str;
            this.lossy = z;
        }
    }

    static final class GpsNoise {
        private final double cap;
        private final double phi;
        private final Random r;
        private final double sigma;
        double n = 0.0d;
        double e = 0.0d;

        GpsNoise(Random random, double d, double d2, double d3) {
            this.r = random;
            this.sigma = d;
            this.phi = d2;
            this.cap = d3;
        }

        void step() {
            step(this.sigma);
        }

        void step(double d) {
            double d2 = this.phi;
            double sqrt = Math.sqrt(Math.max(0.01d, 1.0d - (d2 * d2)));
            double nextGaussian = (this.phi * this.n) + (this.r.nextGaussian() * d * sqrt);
            double d3 = this.cap;
            this.n = Ledao.clamp(nextGaussian, -d3, d3);
            double nextGaussian2 = (this.phi * this.e) + (this.r.nextGaussian() * d * sqrt);
            double d4 = this.cap;
            this.e = Ledao.clamp(nextGaussian2, -d4, d4);
        }
    }

    public interface Log {

        /* renamed from: com.ledao.univ.Ledao$Log$-CC, reason: invalid class name */
        public final /* synthetic */ class CC {
            public static void $default$onFaceDone(Log log, double d, boolean z, int i, String str) {
            }

            public static void $default$onFaceInvalid(Log log, double d, double d2) {
            }

            public static void $default$onFacePre(Log log, boolean z, int i, String str) {
            }

            public static void $default$onFaceScan(Log log, double d) {
            }

            public static void $default$onFlash(Log log, String str, boolean z) {
            }

            public static void $default$onKeyPoints(Log log, List list, List list2) {
            }

            public static void $default$onPlan(Log log, List list, List list2) {
            }

            public static void $default$onTermStats(Log log, int i, int i2) {
            }

            public static void $default$onTick(Log log, double d, double d2, long j, int i) {
            }
        }

        void log(String str);

        void onFaceDone(double d, boolean z, int i, String str);

        void onFaceInvalid(double d, double d2);

        void onFacePre(boolean z, int i, String str);

        void onFaceScan(double d);

        void onFlash(String str, boolean z);

        void onKeyPoints(List<double[]> list, List<String> list2);

        void onPlan(List<double[]> list, List<double[]> list2);

        void onRoute(List<double[]> list, List<double[]> list2, double d, double d2, int i);

        void onRoute(List<double[]> list, List<double[]> list2, double d, double d2, int i, double d3);

        void onTermStats(int i, int i2);

        void onTick(double d, double d2, long j, int i);
    }

    public static final class LogPt {
        public double distM;
        public double hitKm;
        public double hitLat;
        public double hitLon;
        public boolean isSignUp;
        public double lat;
        public double lon;
        public boolean pMarked;
        public long timestamp;
        public String id = "";
        public String address = "";
        public String isOnline = "1";
        public int type = 0;
        public int pointType = 1;

        public String tag() {
            return this.id + "(" + this.address + ")";
        }
    }

    public static class Result {
        public boolean ok;
        public String recordId = "";
        public String distance = "";
        public String usedTime = "";
        public String detail = "";
        public String message = "";
        public boolean reported = false;
        public int frozenSec = 0;
    }

    public Ledao(Log log) {
        TreeMap<String, String> treeMap = new TreeMap<>();
        this.ident = treeMap;
        this.stopped = false;
        this.rnd = new Random();
        this.termId = "";
        this.sessionDead = false;
        this.sessionDeadStatus = 0;
        this.refreshTried = false;
        this.localIp = "10.0.0.1";
        this.randomRoute = false;
        this.offLatDeg = 0.0d;
        this.offLonDeg = 0.0d;
        this.strideScale = 1.0d;
        this.lastStride = 0.0d;
        this.lastCadence = 0.0d;
        this.routeSeed = 0L;
        this.routeCpN = null;
        this.lastStepTotal = 0;
        this.zoneRect = new ArrayList();
        this.gpsMaxDistance = 30;
        this.gpsPrecStart = 30;
        this.gpsPrecProcess = 100;
        this.gpsPrecLog = 100;
        this.needFace = false;
        this.faceConfig = "";
        this.freeRunStatus = "";
        this.captureType = "";
        this.captureInterval = "";
        this.faceVerifyId = "0";
        this.faceMiddleDistance = 600;
        this.faceAtM = 0.0d;
        this.faceStartStatus = true;
        this.faceMiddleStatus = true;
        this.faceStopStatus = false;
        this.srvStartTime = "";
        this.faceMiddleNum = 1;
        this.faceMiddleDone = false;
        this.lpi1Count = 0;
        this.lastLpi1Key = "";
        this.stsFetchedAt = 0L;
        this.lastFaceId = "";
        this.lastFaceStatus = -1;
        this.lastFaceInfo = "";
        this.faceOk = false;
        this.log = log;
        treeMap.put("version", "229");
        treeMap.put("version_name", "4.2.9");
        treeMap.put("mobileModel", "MI_8_UD");
        treeMap.put("mobileOsVersion", "10");
        treeMap.put("ostype", "1");
        treeMap.put("school_id", "");
    }

    /**
     * 把「本校刷脸」这件事按**服务端回包里的实际值**搬到这一场。
     *
     * 判据只有一个：beforeRunV260 的 data 里
     *   is_register_face / is_check_face / is_face  （原版 v1.0.65 Ledao.java:2324 逐字同款）
     *   · 任一为 1  → 本校注册了刷脸服务：不碰任何开关，照原版逻辑扫（扫几次由 run_face_verify_config 定）
     *   · 全为 0 / 没下发 → 本校没注册 → 刷脸接口不开放：把原版那几个写死成 true 的开关按下去，
     *     整场一个刷脸包都不发（不要 OSS 凭证、不调 Run2/faceVerify、run_face_verify_id 传 0）
     *   · 手上没有实拉过的规则（只有内置兜底 / 根本为空）→ **什么都不预设**，按服务端当场回包定
     *
     * 以前这里写死的两样东西都删了：拿本地 run_face_verify_config 当「有没有服务」、
     * 以及 prefs 里的 face_off_force。它们都能把服务端的真实返回值盖掉 —— 那正是错的。
     */
    public void applyFaceRule(SchoolRule r) {
        this.faceRule = r;
        boolean known = r != null && r.faceKnown();
        String ev = r == null ? "（没有任何规则）" : r.evidence();
        faceEvidence = ev;
        if (!known) {
            /* 没有实拉证据 → 不按、也不预设。原版 run() 自己会读服务端当场回的那份 data。 */
            this.needFace = false;
            faceOffForSchool = false;
            FaceGate.apply(false, false, ev, this);
            logLine("      [人脸] 没有服务端实拉的返回值（" + (r == null ? "规则为空" : "只有内置兜底 " + ev + "）")
                    + "—— 这一场不预设，按服务端当场回包决定要不要扫");
            return;
        }
        boolean registered = r.faceRegistered();
        this.needFace = r.faceRequired();
        faceOffForSchool = !registered;
        FaceGate.apply(true, registered, ev, this);
        if (!registered) {
            this.faceStartStatus = false;
            this.faceMiddleStatus = false;
            this.faceStopStatus = false;
            this.faceMiddleNum = 0;
            this.faceMiddleDone = true;
            this.faceConfig = "";
            this.faceVerifyId = "0";
            return;
        }
        this.faceStartStatus = r.faceStart;
        this.faceMiddleStatus = r.faceMiddle;
        this.faceStopStatus = r.faceStop;
        this.faceMiddleNum = Math.max(0, r.middleNum);
        this.faceMiddleDistance = r.middleDistance > 0 ? r.middleDistance : 600;
        this.faceAtM = Math.max(0, r.middleDistance);
        this.faceConfig = r.raw == null ? "" : r.raw;
        logLine("      [人脸] 服务端返回值 " + ev + " → 注册了刷脸服务，这一场按原版流程扫 " + r.scanTimes() + " 次");
    }

    /** 本校没注册刷脸服务时，人脸这块连日志都不输出（静音开关在 FaceGate） */
    private void logFace(String s) {
        FaceGate.log(this, s);
    }

    /** 日志口子，Log 可能为 null（测试里直接 new 出来的时候） */
    void logLine(String s) {
        try {
            if (this.log != null) {
                this.log.log(s);
            }
        } catch (Throwable unused) {
        }
    }

    private static List<Integer> a1b(int i, int i2, Random random) {
        ArrayList arrayList = new ArrayList();
        if (i2 > 0 && i2 <= i) {
            while (arrayList.size() < i2) {
                int nextInt = random.nextInt(i);
                if (!arrayList.contains(Integer.valueOf(nextInt))) {
                    arrayList.add(Integer.valueOf(nextInt));
                }
            }
        }
        return arrayList;
    }

    public static byte[] aes(int i, byte[] bArr, String str, String str2) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(i, new SecretKeySpec(str.getBytes("UTF-8"), "AES"), new IvParameterSpec(str2.getBytes("UTF-8")));
        return cipher.doFinal(bArr);
    }

    public static String b64(byte[] bArr) {
        return Base64.encodeToString(bArr, 2);
    }

    static double bearing(JSONObject jSONObject, JSONObject jSONObject2) {
        double radians = Math.toRadians(jSONObject.optDouble("a", 0.0d));
        double radians2 = Math.toRadians(jSONObject2.optDouble("a", 0.0d));
        double radians3 = Math.toRadians(jSONObject2.optDouble("o", 0.0d) - jSONObject.optDouble("o", 0.0d));
        double degrees = Math.toDegrees(Math.atan2(Math.sin(radians3) * Math.cos(radians2), (Math.cos(radians) * Math.sin(radians2)) - ((Math.sin(radians) * Math.cos(radians2)) * Math.cos(radians3))));
        return degrees < 0.0d ? degrees + 360.0d : degrees;
    }

    public static void buildChain(List<double[]> list, List<String> list2, int i, int i2, List<double[]> list3, List<String> list4) {
        double d;
        list3.clear();
        list4.clear();
        if (list == null || list.size() < 2 || i < 0 || i2 < 0 || i >= list.size() || i2 >= list.size()) {
            return;
        }
        ArrayList arrayList = new ArrayList();
        arrayList.add(Integer.valueOf(i));
        double[] dArr = list.get(i);
        double[] dArr2 = list.get(i2);
        char c = 0;
        double d2 = dArr2[0] - dArr[0];
        double d3 = dArr2[1] - dArr[1];
        double d4 = (d2 * d2) + (d3 * d3);
        ArrayList arrayList2 = new ArrayList();
        int i3 = 0;
        while (i3 < list.size()) {
            if (i3 != i && i3 != i2) {
                double[] dArr3 = list.get(i3);
                double d5 = d4 < 1.0E-12d ? 0.0d : (((dArr3[c] - dArr[c]) * d2) + ((dArr3[1] - dArr[1]) * d3)) / d4;
                if (d5 > 0.12d && d5 < 0.88d) {
                    double abs = Math.abs(((dArr3[c] - dArr[c]) * d3) - ((dArr3[1] - dArr[1]) * d2)) / Math.sqrt(d4);
                    if (abs <= 0.0016d) {
                        d = d2;
                        arrayList2.add(new double[]{d5, abs, i3});
                        i3++;
                        d2 = d;
                        c = 0;
                    }
                }
            }
            d = d2;
            i3++;
            d2 = d;
            c = 0;
        }
        Collections.sort(arrayList2, new Comparator<double[]>() { // from class: com.ledao.univ.Ledao.2
            @Override // java.util.Comparator
            public int compare(double[] dArr4, double[] dArr5) {
                return Double.compare(dArr4[0], dArr5[0]);
            }
        });
        int min = Math.min(4, arrayList2.size());
        for (int i4 = 0; i4 < min; i4++) {
            arrayList.add(Integer.valueOf((int) ((double[]) arrayList2.get(i4))[2]));
        }
        arrayList.add(Integer.valueOf(i2));
        Iterator it = arrayList.iterator();
        while (it.hasNext()) {
            int intValue = ((Integer) it.next()).intValue();
            list3.add(list.get(intValue));
            list4.add(list2.get(intValue));
        }
    }

    public static String buildTrackJson(List<double[]> list, double d, double[] dArr) {
        return buildTrackJson(list, d, dArr, Double.NaN);
    }

    public static String buildTrackJson(List<double[]> list, double d, double[] dArr, double d2) {
        StringBuilder sb = new StringBuilder(65536);
        sb.append('[');
        if (list == null || list.isEmpty()) {
            sb.append(']');
            return sb.toString();
        }
        double d3 = list.get(0)[4];
        double d4 = 0.0d;
        int i = 0;
        for (int i2 = 0; i2 < list.size(); i2++) {
            double[] dArr2 = list.get(i2);
            if (i2 > 0) {
                sb.append(',');
            }
            sb.append("{\"o\":");
            sb.append(f32s(dArr2[1]));
            sb.append(",\"a\":");
            sb.append(f32s(dArr2[0]));
            if (i2 == list.size() - 1 || (dArr2.length > 5 && dArr2[5] != 0.0d)) {
                sb.append(",\"p\":1");
            }
            sb.append(",\"s\":");
            sb.append(f32s(dArr2[2]));
            if (isMark(dArr2, i, d)) {
                double d5 = (dArr2[3] - d4) / 1000.0d;
                double d6 = dArr2[4] - d3;
                sb.append(",\"b\":");
                sb.append(f32s(d5));
                sb.append(",\"c\":");
                sb.append(paceSec(d5, d6));
                i++;
                d4 = dArr2[3];
                d3 = dArr2[4];
            }
            sb.append(",\"l\":1}");
        }
        double d7 = list.get(list.size() - 1)[4];
        if (!Double.isNaN(d2) && d2 > d7) {
            d7 = d2;
        }
        double[] dArr3 = dArr != null ? dArr : new double[]{list.get(list.size() - 1)[0], list.get(list.size() - 1)[1]};
        double d8 = (d - d4) / 1000.0d;
        long tailPace = tailPace(d8, d7 - d3);
        sb.append(",{\"o\":");
        sb.append(f32s(dArr3[1]));
        sb.append(",\"a\":");
        sb.append(f32s(dArr3[0]));
        sb.append(",\"s\":");
        sb.append(f32s(0.01d));
        sb.append(",\"b\":");
        sb.append(f32s(d8));
        sb.append(",\"c\":");
        sb.append(tailPace);
        sb.append(",\"l\":1}]");
        return sb.toString();
    }

    private JSONObject call(String str, Map<String, String> map, int i, boolean z, boolean z2) {
        return call(str, map, i, z, z2, null);
    }

    private JSONObject call(String str, Map<String, String> map, int i, boolean z, boolean z2, Set<String> set) {
        String sb;
        try {
            int ch = com.ledao.tester.Ledao.channelFor(str, i);
            TreeMap<String, String> params = params(str, map, ch == 1 || ch == 2, z, set);
            if (ch == 0 || ch == 1) {
                StringBuilder sb2 = new StringBuilder();
                for (Map.Entry<String, String> entry : params.entrySet()) {
                    if (sb2.length() > 0) {
                        sb2.append('&');
                    }
                    sb2.append(urlEnc(entry.getKey()));
                    sb2.append('=');
                    sb2.append(urlEnc(entry.getValue()));
                }
                sb = sb2.toString();
            } else {
                String str2 = ch == 2 ? REQ_KEY : "Wet2C8d34f62ndi3";
                String str3 = ch == 2 ? REQ_IV : "K6iv85jBD8jgf32D";
                JSONObject jSONObject = new JSONObject();
                for (Map.Entry<String, String> entry2 : params.entrySet()) {
                    jSONObject.put(entry2.getKey(), entry2.getValue());
                }
                sb = "key=" + URLEncoder.encode(b64(aes(1, jSONObject.toString().getBytes("UTF-8"), str2, str3)), "UTF-8");
            }
            JSONObject jSONObject2 = new JSONObject(post(str, sb, 25));
            if (ch == 3 && jSONObject2.optInt("is_encrypt") == 1 && (jSONObject2.opt("data") instanceof String)) {
                try {
                    jSONObject2.put("data", new JSONObject(new String(aes(2, unb64(jSONObject2.getString("data")), "Wet2C8d34f62ndi3", "K6iv85jBD8jgf32D"), "UTF-8")));
                } catch (Exception unused) {
                }
            } else {
                decryptResponse(jSONObject2);
            }
            int optInt = jSONObject2.optInt("status");
            if (optInt == 101 || optInt == 102) {
                this.sessionDead = true;
                this.sessionDeadStatus = optInt;
            }
            /* ★ v5.0.37（旧方案）：撞 101/102 时用 refresh_token 自动续期一次（只试这一次），
               续期成功后用新令牌重放原请求；续期结果由 refreshToken() 落盘并触发自动锁死。 */
            if (z2 && (optInt == 101 || optInt == 102) && !this.refreshTried && this.ident.containsKey("refresh_token")) {
                this.refreshTried = true;
                this.log.log("      [令牌失效 " + optInt + "] 尝试用 refresh_token 自动续期（只试这一次）…");
                JSONObject refreshToken = this.refreshToken();
                if (refreshToken == null || refreshToken.optInt("status") != 1) {
                    this.log.log("      [续期失败] " + trim(refreshToken != null ? refreshToken.toString() : "null", 140));
                } else {
                    this.log.log("      [续期成功] 新 token=" + shortTok(this.ident.get("token")));
                    this.sessionDead = false;
                    this.sessionDeadStatus = 0;
                    return call(str, map, i, z, false, set);
                }
            }
            /* ★ v5.0.46：登录态（首页那个绿/红点）—— 101/102 判失效；status=1 判保活。 */
            if (optInt == 101 || optInt == 102) {
                TokenLease.markDead(optInt, str);
            } else if (optInt == 1) {
                TokenLease.markAlive(str);
            }
            return jSONObject2;
        } catch (Exception e) {
            JSONObject jSONObject3 = new JSONObject();
            try {
                jSONObject3.put("_err", String.valueOf(e));
            } catch (Exception unused2) {
            }
            return jSONObject3;
        }
    }

    /** Login/RefreshToken（旧方案续期核心）：成功把新一对落盘 + 触发自动锁死；整体走 RENEW_LOCK 串行 */
    public JSONObject refreshToken() {
        synchronized (TokenLease.RENEW_LOCK) {
            try {
                String at = this.ident.get("token");
                String rt = this.ident.get("refresh_token");
                if (at != null && rt != null) {
                    TreeMap<String, String> ex = new TreeMap<>();
                    ex.put("access_token", at);
                    ex.put("token", at);
                    ex.put("refresh_token", rt);
                    JSONObject r = call("Login/RefreshToken", ex, 2, true, false);
                    if (r.optInt("status") == 1) {
                        JSONObject d = r.optJSONObject("data");
                        if (d != null) {
                            String nt = d.optString("access_token", at);
                            this.ident.put("token", nt);
                            this.ident.put("access_token", nt);
                            String nrt = d.optString("refresh_token", "");
                            if (nrt.length() > 0) this.ident.put("refresh_token", nrt);
                            String uid = d.optString("uid", "");
                            if (uid.length() > 0) this.ident.put("uid", uid);
                            String re = d.optString("refresh_expire", "");
                            if (re.length() > 0) {
                                this.ident.put("refresh_expire", re);
                                TokenLease.noteRefreshExpire(re);
                            }
                        }
                    }
                    TokenLease.afterRenew(this.ident, r.optInt("status") == 1);
                    return r;
                }
            } catch (Throwable unused) {
            }
            return null;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static double clamp(double d, double d2, double d3) {
        return d < d2 ? d2 : d > d3 ? d3 : d;
    }

    public static void decryptResponse(JSONObject jSONObject) {
        if (jSONObject != null && jSONObject.optInt("is_encrypt") == 1 && (jSONObject.opt("data") instanceof String)) {
            try {
                String str = new String(aes(2, unb64(jSONObject.getString("data")), "Wet2C8d34f62ndi3", "K6iv85jBD8jgf32D"), "UTF-8");
                try {
                    jSONObject.put("data", new JSONObject(str));
                } catch (Exception unused) {
                    jSONObject.put("data", str);
                }
            } catch (Exception e) {
                try {
                    jSONObject.put("_decrypt_error", String.valueOf(e));
                } catch (Exception unused2) {
                }
            }
        }
    }

    private static double dist(double[] dArr, double[] dArr2) {
        double d = dArr2[0];
        double d2 = dArr[0];
        double d3 = (d - d2) * 111320.0d;
        double cos = (dArr2[1] - dArr[1]) * 111320.0d * Math.cos(Math.toRadians(d2));
        return Math.sqrt((cos * cos) + (d3 * d3));
    }

    /* JADX WARN: Removed duplicated region for block: B:44:0x0163 A[Catch: all -> 0x04f2, TryCatch #1 {all -> 0x04f2, blocks: (B:3:0x002e, B:6:0x0042, B:9:0x004e, B:11:0x0054, B:14:0x008f, B:16:0x0099, B:18:0x00b0, B:19:0x00b7, B:20:0x00dc, B:22:0x00e3, B:24:0x00f4, B:26:0x00fe, B:28:0x0104, B:29:0x0129, B:35:0x014d, B:37:0x0153, B:39:0x0157, B:42:0x015d, B:44:0x0163, B:46:0x01b5, B:48:0x01e2, B:49:0x020e, B:51:0x022d, B:52:0x0240, B:54:0x0246, B:55:0x0264, B:58:0x02d7, B:60:0x02e1, B:61:0x030e, B:65:0x0322, B:68:0x0329, B:70:0x032f, B:71:0x0334, B:75:0x0340, B:85:0x039d, B:96:0x03af, B:97:0x03ca, B:140:0x02fb, B:144:0x013d, B:148:0x00c3, B:150:0x00c9), top: B:2:0x002e }] */
    /* JADX WARN: Removed duplicated region for block: B:46:0x01b5 A[Catch: all -> 0x04f2, TryCatch #1 {all -> 0x04f2, blocks: (B:3:0x002e, B:6:0x0042, B:9:0x004e, B:11:0x0054, B:14:0x008f, B:16:0x0099, B:18:0x00b0, B:19:0x00b7, B:20:0x00dc, B:22:0x00e3, B:24:0x00f4, B:26:0x00fe, B:28:0x0104, B:29:0x0129, B:35:0x014d, B:37:0x0153, B:39:0x0157, B:42:0x015d, B:44:0x0163, B:46:0x01b5, B:48:0x01e2, B:49:0x020e, B:51:0x022d, B:52:0x0240, B:54:0x0246, B:55:0x0264, B:58:0x02d7, B:60:0x02e1, B:61:0x030e, B:65:0x0322, B:68:0x0329, B:70:0x032f, B:71:0x0334, B:75:0x0340, B:85:0x039d, B:96:0x03af, B:97:0x03ca, B:140:0x02fb, B:144:0x013d, B:148:0x00c3, B:150:0x00c9), top: B:2:0x002e }] */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
    */
    private String doFaceVerify(JSONObject jSONObject, String str, String str2) {
        if (!this.needFace) {
            this.lastFaceInfo = "服务端没给本校刷脸服务（" + faceEvidence + "）";
            this.lastFaceStatus = -1;
            logFace("      [人脸] 服务端回 " + faceEvidence + " → 本校未注册刷脸服务：不做核验、不上传照片，直接返回 \"0\"");
            return "0";
        }
        byte[] bArr;
        char c;
        Integer num;
        Integer num2;
        Integer num3;
        String str3;
        byte[] readWhole;
        String str4 = "本机解码器抛异常：";
        try {
            File file = new File(facePathFor(str2));
            try {
                if (file.exists()) {
                    long j = 0;
                    if (file.length() != 0) {
                        byte[] readWhole2 = readWhole(file);
                        if (readWhole2 == null) {
                            this.lastFaceInfo = "本地那张人脸照片读不完整";
                            this.lastFaceStatus = -1;
                            this.log.log("      ❌ 人脸照片读不完整（文件 " + file.length() + " 字节，读回来的字节数对不上）—— 这一枪不发。");
                            this.log.log("         去首页点「🧑 " + faceSlotLabel(str2) + "人脸识别」重新选一张原图。");
                            return "";
                        }
                        String jpegDiag = jpegDiag(readWhole2);
                        FaceFix faceJpegFix = faceJpegFix(readWhole2);
                        if (faceJpegFix != null) {
                            this.log.log("      🔧 人脸照片本地小修：" + faceJpegFix.note);
                            if (faceJpegFix.lossy) {
                                this.log.log("         （有损：重新编码过，画质略降；服务端要的就是「能看到一张脸」）");
                            }
                            byte[] bArr2 = faceJpegFix.bytes;
                            bArr = bArr2;
                            jpegDiag = jpegDiag(bArr2);
                        } else {
                            if (jpegDiag.length() > 0) {
                                this.log.log("      ⚠ 人脸照片本地体检没过，而且本地修不了（连解码器都解不出一帧图）：" + jpegDiag);
                            }
                            bArr = readWhole2;
                        }
                        if (jpegDiag.length() > 0 && (readWhole = readWhole(new File(faceOkPathFor(str2)))) != null && jpegDiag(readWhole).length() == 0 && !Arrays.equals(readWhole, bArr)) {
                            this.log.log(String.format(Locale.US, "      🔁 改用上次通过核验的那张照片（%d 字节）—— 本次核验发的是它，不是刚选的那张", Integer.valueOf(readWhole.length)));
                            jpegDiag = jpegDiag(readWhole);
                            faceJpegFix = new FaceFix(readWhole, "用回上次通过核验的那张", false);
                            bArr = readWhole;
                        }
                        BitmapFactory.Options options = new BitmapFactory.Options();
                        options.inJustDecodeBounds = true;
                        try {
                            c = 1;
                            try {
                                BitmapFactory.decodeByteArray(bArr, 0, bArr.length, options);
                            } catch (Throwable th) {
                                jpegDiag = "本机解码器抛异常：" + String.valueOf(th);
                                if (jpegDiag.length() == 0) {
                                    jpegDiag = "本机解码器报不出宽高（BitmapFactory 判为非法图）";
                                }
                                if (jpegDiag.length() <= 0) {
                                }
                            }
                        } catch (Throwable th2) {
                            Throwable th = th2;
                            c = 1;
                        }
                        if (jpegDiag.length() == 0 && (options.outWidth <= 0 || options.outHeight <= 0)) {
                            jpegDiag = "本机解码器报不出宽高（BitmapFactory 判为非法图）";
                        }
                        /* 这里反过一次：反编译把判断写成了 <= 0，结果「体检通过的照片」全被当成坏图挡掉 ——
                           日志上写着会传，实际上一次 OSS PUT 都没发出去。只有 jpegDiag 有内容才是坏图。 */
                        if (jpegDiag.length() > 0) {
                            this.lastFaceInfo = "本地那张人脸照片本身不完整：" + jpegDiag;
                            this.lastFaceStatus = -1;
                            this.log.log("      ❌ 人脸照片文件本身就不完整，本地也修不了：" + jpegDiag);
                            this.log.log("         「修不了」的意思是：连本地解码器都解不出一帧图 —— 硬发出去只会白挨一次上传，而这一场会被判「人脸照片验证不合格」。");
                            this.log.log("         ★ 最常见的来源：这张图是从云端 / 网盘选的，本地只下了一半（写了一半的文件，尾巴就是一长串 0）。");
                            this.log.log("           ① 先在系统相册里把它打开、确认能看到一张完整的脸，再回来重选；");
                            this.log.log("           ② 或者点首页那行「🧑 " + faceSlotLabel(str2) + "人脸识别」→「🔧 试试修复这张」／「↩ 用回上次那张」。");
                            return "";
                        }
                        int[] jpegSofSize = jpegSofSize(bArr);
                        Log log = this.log;
                        Locale locale = Locale.US;
                        Integer valueOf = Integer.valueOf(options.outWidth);
                        Integer valueOf2 = Integer.valueOf(options.outHeight);
                        Integer valueOf3 = Integer.valueOf(bArr.length);
                        Integer valueOf4 = Integer.valueOf(jpegEoi(bArr) + 2);
                        String jpegTailDesc = jpegTailDesc(bArr);
                        if (jpegSofSize != null) {
                            Locale locale2 = Locale.US;
                            num = valueOf2;
                            Integer valueOf5 = Integer.valueOf(jpegSofSize[0]);
                            Integer valueOf6 = Integer.valueOf(jpegSofSize[c]);
                            num2 = valueOf;
                            num3 = valueOf3;
                            Object[] objArr = new Object[2];
                            objArr[0] = valueOf5;
                            objArr[c] = valueOf6;
                            str3 = String.format(locale2, " / 图里声明 %d×%d", objArr);
                        } else {
                            num = valueOf2;
                            num2 = valueOf;
                            num3 = valueOf3;
                            str3 = "";
                        }
                        Object[] objArr2 = new Object[6];
                        objArr2[0] = num2;
                        objArr2[c] = num;
                        objArr2[2] = num3;
                        objArr2[3] = valueOf4;
                        objArr2[4] = jpegTailDesc;
                        objArr2[5] = str3;
                        log.log(String.format(locale, "      [人脸] 照片体检通过：%d×%d / %d 字节 / EOI 在 %d 字节处 / %s%s", objArr2));
                        if (faceJpegFix != null) {
                            this.log.log("      [人脸] ⚠ 本次发出去的字节和文件里存的不完全一样 —— " + faceJpegFix.note);
                        }
                        if (bArr.length > 921600) {
                            this.log.log(String.format(Locale.US, "      ⚠ 人脸照片偏大（%.1f MB，真机约 0.2 MB）——现在不做压缩，重选也是原字节直存；只要服务端肯收就不影响", Double.valueOf(bArr.length / 1048576.0d)));
                        }
                        String str5 = "Public/Upload/pic/face_verify/" + new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()) + "/" + (this.rnd.nextInt(999) + 1) + "/" + String.valueOf(UUID.randomUUID()) + ".jpg";
                        int ossPut = ossPut(jSONObject, str5, bArr, "image/jpeg");
                        this.log.log("      [人脸] 照片上传 HTTP " + ossPut + "  " + str5 + "  " + bArr.length + " 字节");
                        if (ossPut != 200) {
                            return "";
                        }
                        String ossGetBack = ossGetBack(jSONObject, str5, bArr);
                        if (ossGetBack.length() == 0) {
                            this.log.log("      [人脸] ✅ OSS 回读一致：" + bArr.length + " 字节 / MD5 相同 —— 服务端将来取到的就是这一串字节");
                        } else {
                            this.log.log("      [人脸] ⚠ OSS 回读：" + ossGetBack);
                        }
                        TreeMap treeMap = new TreeMap();
                        treeMap.put("face_file", str5);
                        treeMap.put("type", str2 == null ? "0" : str2);
                        if (str != null && str.length() > 0) {
                            treeMap.put("run_face_verify_id", str);
                        }
                        long[] jArr = {Freeze.MIN_MS, 5000, SEN_WIN_MS};
                        JSONObject jSONObject2 = null;
                        int i = 0;
                        int i2 = 0;
                        for (int i3 = 4; i2 < i3; i3 = 4) {
                            long currentTimeMillis = System.currentTimeMillis();
                            JSONObject call = call("Run2/faceVerify", treeMap, 0);
                            long currentTimeMillis2 = System.currentTimeMillis() - currentTimeMillis;
                            j += currentTimeMillis2;
                            int i4 = i2 + 1;
                            this.log.log("      [人脸] Run2/faceVerify 第 " + i4 + " 枪 " + currentTimeMillis2 + " ms → " + trim(call.toString(), 300));
                            int parseIntSafe = (int) parseIntSafe(call.optString("status", "0"));
                            if (parseIntSafe == 1 || parseIntSafe == 101 || parseIntSafe == 102) {
                                jSONObject2 = call;
                                i = i4;
                                break;
                            }
                            if (i2 < 3) {
                                try {
                                    Thread.sleep(jArr[i2]);
                                } catch (InterruptedException unused) {
                                }
                            }
                            jSONObject2 = call;
                            i = i4;
                            i2 = i;
                        }
                        if (i > 1) {
                            this.log.log("      [人脸] 上面共打了 " + i + " 枪");
                        }
                        int parseIntSafe2 = (int) parseIntSafe(jSONObject2.optString("status", "0"));
                        String optString = jSONObject2.optString("info", "");
                        this.lastFaceStatus = parseIntSafe2;
                        this.lastFaceInfo = optString;
                        this.log.log("      [人脸] 服务端结论：status=" + parseIntSafe2 + "  info=" + optString + (parseIntSafe2 == 1 ? "  ✅ 验脸通过" : "  ❌ 验脸没过"));
                        if (parseIntSafe2 == 1) {
                            keepFaceOk(bArr, str2);
                        }
                        if (parseIntSafe2 != 1) {
                            long max = j / Math.max(1, i);
                            if (optString.contains("请稍后重试")) {
                                this.log.log("         ↳ 判读：**服务端那头没跑通**（原话「" + optString + "」），不是照片的问题。");
                                this.log.log("           依据（2026-10-08 20:58 正对照）：真机 10-06 那张 264394 字节的原图，服务端当天接受过，当晚连打 3 枪同样被拒；每枪 6~13 s，而真机成功那次只要 412 ms。");
                                this.log.log("           ⇒ 换照片、重设人脸都没用。过一阵再跑，或先拿别的接口试试服务端活没活。");
                            } else if (optString.contains("未拍到完整人脸")) {
                                this.log.log("         ↳ 判读：图能解码，但画面里没找到一张完整的人脸 —— 裁的位置不对（脸被切掉/离得太远），**这次才该换一张原图重设**。");
                            } else {
                                this.log.log("         ↳ 判读：服务端回了一句没见过的：" + optString + "（平均 " + max + " ms）");
                            }
                        }
                        JSONObject optJSONObject = jSONObject2.optJSONObject("data");
                        String optString2 = optJSONObject != null ? optJSONObject.optString("run_face_verify_id", "") : "";
                        if (optString2.length() == 0) {
                            optString2 = jSONObject2.optString("run_face_verify_id", "");
                        }
                        if (optString2.length() != 0 || optJSONObject == null) {
                            return optString2;
                        }
                        String[] strArr = {"face_verify_id", "id", "verify_id"};
                        for (int i5 = 0; i5 < 3; i5++) {
                            String optString3 = optJSONObject.optString(strArr[i5], "");
                            if (optString3.length() > 0) {
                                return optString3;
                            }
                        }
                        return optString2;
                    }
                }
                this.lastFaceInfo = "";
                this.lastFaceStatus = -1;
                logFace("      ⚠ 还没设置" + faceSlotLabel(str2) + "人脸照片（首页「🧑 " + faceSlotLabel(str2) + "人脸识别」）——跳过核验");
                return "";
            } catch (Throwable th3) {
                Throwable th = th3;
                this.log.log("      [人脸] 异常：" + String.valueOf(th));
                return str4;
            }
        } catch (Throwable th4) {
            Throwable th = th4;
            str4 = "";
        }
        return str4;
    }

    private void dump(String str, String str2, String str3) {
        try {
            StringBuilder sb = new StringBuilder("\n══════ ");
            sb.append(new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()));
            sb.append("  ");
            sb.append(str);
            sb.append(" ══════\n→ 请求 ");
            if (str2 != null) {
                try {
                    if (str2.startsWith("key=")) {
                        str2 = "（密文体 PARAMS_NEW_GAME，已解回明文）".concat(new String(aes(2, unb64(URLDecoder.decode(str2.substring(4), "UTF-8")), REQ_KEY, REQ_IV), "UTF-8"));
                    }
                } catch (Throwable unused) {
                }
            }
            if (str2 == null) {
                str2 = "";
            }
            sb.append(str2);
            sb.append("\n← 响应 ");
            try {
                JSONObject jSONObject = new JSONObject(str3);
                if (jSONObject.optInt("is_encrypt") == 1 && (jSONObject.opt("data") instanceof String)) {
                    jSONObject.put("data", new JSONObject(new String(aes(2, unb64(jSONObject.getString("data")), "Wet2C8d34f62ndi3", "K6iv85jBD8jgf32D"), "UTF-8")));
                    str3 = jSONObject.toString();
                }
            } catch (Throwable unused2) {
            }
            sb.append(str3 != null ? str3 : "");
            sb.append("\n");
            FileOutputStream fileOutputStream = new FileOutputStream(new File(new File(FILES_DIR), "netlog.txt"), true);
            fileOutputStream.write(sb.toString().getBytes("UTF-8"));
            fileOutputStream.close();
        } catch (Throwable unused3) {
        }
    }

    public static String f32s(double d) {
        return String.valueOf((float) d);
    }

    public static FaceFix faceJpegFix(byte[] bArr) {
        int i;
        int i2;
        if (bArr != null && bArr.length >= 128) {
            if (jpegTailAllZero(bArr)) {
                byte[] jpegTrimZeroTail = jpegTrimZeroTail(bArr);
                if (jpegDiag(jpegTrimZeroTail).length() == 0 && jpegTrimZeroTail.length < bArr.length) {
                    return new FaceFix(jpegTrimZeroTail, String.format(Locale.US, "裁掉尾部的 %d 字节 0 填充（%d → %d 字节，图片本体一个字节没动）", Integer.valueOf(bArr.length - jpegTrimZeroTail.length), Integer.valueOf(bArr.length), Integer.valueOf(jpegTrimZeroTail.length)), false);
                }
            }
            if (jpegDiag(bArr).length() == 0) {
                return null;
            }
            try {
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inJustDecodeBounds = true;
                BitmapFactory.decodeByteArray(bArr, 0, bArr.length, options);
                if (options.outWidth > 0 && options.outHeight > 0) {
                    int i3 = 1;
                    while (true) {
                        if (options.outWidth / i3 <= 1600 && options.outHeight / i3 <= 1600) {
                            break;
                        }
                        i3 *= 2;
                    }
                    BitmapFactory.Options options2 = new BitmapFactory.Options();
                    options2.inSampleSize = i3;
                    Bitmap decodeByteArray = BitmapFactory.decodeByteArray(bArr, 0, bArr.length, options2);
                    if (decodeByteArray == null) {
                        return null;
                    }
                    ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream(bArr.length);
                    decodeByteArray.compress(Bitmap.CompressFormat.JPEG, 92, byteArrayOutputStream);
                    int width = decodeByteArray.getWidth();
                    int height = decodeByteArray.getHeight();
                    decodeByteArray.recycle();
                    byte[] byteArray = byteArrayOutputStream.toByteArray();
                    if (jpegDiag(byteArray).length() > 0) {
                        return null;
                    }
                    int[] jpegSofSize = jpegSofSize(bArr);
                    String str = "";
                    if (jpegSofSize != null && (i = jpegSofSize[0]) > 0 && (i2 = jpegSofSize[1]) > 0 && (i > width * 1.2d || i2 > height * 1.2d)) {
                        str = String.format(Locale.US, "；它本来声明是 %d×%d，只解出 %d×%d —— 下面可能缺一块", Integer.valueOf(jpegSofSize[0]), Integer.valueOf(jpegSofSize[1]), Integer.valueOf(width), Integer.valueOf(height));
                    }
                    return new FaceFix(byteArray, String.format(Locale.US, "这张图缺结尾标记（写了一半 / 没下完），按能解出来的部分重新编码成 %d KB 的完整 JPEG%s", Integer.valueOf(byteArray.length / 1024), str), true);
                }
            } catch (Throwable unused) {
            }
        }
        return null;
    }

    public static boolean faceMidType(String str) {
        return (str == null || str.length() <= 0 || "0".equals(str)) ? false : true;
    }

    public static String faceOkName(String str) {
        return "mid".equals(str) ? FACE_OK_MID_NAME : FACE_OK_NAME;
    }

    private static String faceOkPathFor(String str) {
        return faceMidType(str) ? FACE_OK_MID_PHOTO : FACE_OK_PHOTO;
    }

    private static String facePathFor(String str) {
        return faceMidType(str) ? FACE_MID : FACE_PRE;
    }

    public static String faceSlotLabel(String str) {
        return faceMidType(str) ? "跑中" : "跑前";
    }

    public static double faceSpeedMul(double d, double d2, double d3) {
        if (d2 <= 0.1d || d3 >= 1.0d) {
            return 1.0d;
        }
        if (d <= 0.0d) {
            return d3;
        }
        if (d >= d2) {
            return 1.0d;
        }
        return d3 + ((1.0d - d3) * (0.5d - (Math.cos((d * 3.141592653589793d) / d2) * 0.5d)));
    }

    private static String hex(byte[] bArr) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bArr) {
            sb.append(String.format("%02x", Byte.valueOf(b)));
        }
        return sb.toString();
    }

    private static String hmacSha1B64(String str, String str2) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA1");
        mac.init(new SecretKeySpec(str.getBytes("UTF-8"), "HmacSHA1"));
        return Base64.encodeToString(mac.doFinal(str2.getBytes("UTF-8")), 2);
    }

    public static boolean inZone(List<double[]> list, List<double[]> list2) {
        if (list2 != null && list2.size() >= 3 && list != null && !list.isEmpty()) {
            for (double[] dArr : list) {
                if (!pointInPoly(dArr[0], dArr[1], list2)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean isMark(double[] dArr, int i, double d) {
        double d2 = dArr[3];
        return d2 >= ((double) (i + 1)) * 1000.0d && d - d2 > 25.0d;
    }

    private static void jAdd(List<LogPt> list, double d, double[] dArr, double d2, List<LogPt> list2) {
        for (LogPt logPt : list) {
            double dist = dist(dArr, new double[]{logPt.lat, logPt.lon});
            if (logPt.type == 1) {
                if (!list2.contains(logPt)) {
                    list2.add(logPt);
                }
            } else if (dist > d2 && dist < d && !list2.contains(logPt)) {
                list2.add(logPt);
            }
        }
    }

    private static List<LogPt> jList(List<LogPt> list, double d, double[] dArr, double d2) {
        if (list == null || list.isEmpty()) {
            return null;
        }
        ArrayList arrayList = new ArrayList();
        jAdd(list, d, dArr, d2, arrayList);
        return arrayList;
    }

    public static String jpegDiag(byte[] bArr) {
        if (bArr == null || bArr.length < 128) {
            return "文件只有 " + (bArr != null ? bArr.length : 0) + " 字节（太小，不可能是照片）";
        }
        if ((bArr[0] & 255) != 255 || (bArr[1] & 255) != 216) {
            return String.format(Locale.US, "开头不是 JPEG 标记（%02X %02X）", Integer.valueOf(bArr[0] & 255), Integer.valueOf(bArr[1] & 255));
        }
        if (jpegEoi(bArr) >= 0) {
            return "";
        }
        int length = bArr.length;
        return String.format(Locale.US, "JPEG 的段结构走到文件末尾也没遇到结尾标记 EOI（尾部是 %02X %02X %02X %02X） —— 这个文件写了一半", Integer.valueOf(bArr[length - 4] & 255), Integer.valueOf(bArr[length - 3] & 255), Integer.valueOf(bArr[length - 2] & 255), Integer.valueOf(bArr[length - 1] & 255));
    }

    /**
     * 找 EOI（FF D9）的字节位置，找不到返回 -1。
     *
     * 这里原来是反编译出来的死循环：进 SOS 之后扫熵编码数据时，碰到「真 marker」（不是填充 FF00、
     * 不是 FF FF、不是 RSTn）既不走 i3=i8 也不走 i3+=2 —— i3 原地不动，于是 while(true) 永远转下去。
     * 表现就是：**任何一张正常导出的 JPEG（结尾都有 FF D9）都会把刷脸线程卡死 100% CPU，
     * 日志停在那一行，照片再也传不上去**。PNG/半截图反而没事，所以之前测不出来。
     */
    public static int jpegEoi(byte[] bArr) {
        if (bArr == null || bArr.length < 4) {
            return -1;
        }
        int length = bArr.length;
        int i = 2;
        while (i + 1 < length) {
            if ((bArr[i] & 255) != 255) {
                i++;
                continue;
            }
            int marker = bArr[i + 1] & 255;
            if (marker == 255) {           // FF FF：填充，往前挪一格再看
                i++;
                continue;
            }
            if (marker == 0 || (marker >= 208 && marker <= 215)) {   // FF00 字节填充 / RSTn
                i += 2;
                continue;
            }
            if (marker == 217) {           // FF D9 = EOI ✅
                return i;
            }
            if (marker == 1 || marker == 216) {  // TEM / SOI：没有长度字段
                i += 2;
                continue;
            }
            if (i + 3 >= length) {
                return -1;
            }
            int segLen = (bArr[i + 2] & 255) | ((bArr[i + 3] & 255) << 8);
            if (segLen < 2) {
                return -1;
            }
            i += segLen + 2;
            if (marker == 218) {           // SOS 之后是熵编码数据，只找下一个真 marker，不逐段跳
                while (i + 1 < length) {
                    if ((bArr[i] & 255) != 255) {
                        i++;
                        continue;
                    }
                    int next = bArr[i + 1] & 255;
                    if (next == 255) {
                        i++;
                        continue;
                    }
                    if (next == 0 || (next >= 208 && next <= 215)) {
                        i += 2;
                        continue;
                    }
                    break;                 // 真 marker → 交回外层处理（很可能就是 FF D9）
                }
            }
        }
        return -1;
    }

    public static int[] jpegSofSize(byte[] bArr) {
        int i;
        int i2;
        int i3;
        if (bArr != null && bArr.length >= 12) {
            int length = bArr.length;
            int i4 = 2;
            while (true) {
                int i5 = i4 + 1;
                if (i5 >= length) {
                    break;
                }
                if ((bArr[i4] & 255) != 255 || (i = bArr[i5] & 255) == 255 || i == 0) {
                    i4 = i5;
                } else if (i == 216 || i == 1 || (i >= 208 && i <= 215)) {
                    i4 += 2;
                } else {
                    if (i == 217 || i == 218 || (i2 = i4 + 3) >= length) {
                        return null;
                    }
                    int i6 = (bArr[i2] & 255) | ((bArr[i4 + 2] & 255) << 8);
                    if (i6 < 2) {
                        return null;
                    }
                    if (i >= 192 && i <= 207 && i != 196 && i != 200 && i != 204) {
                        if (i6 < 7 || (i3 = i4 + 8) >= length) {
                            return null;
                        }
                        return new int[]{(bArr[i3] & 255) | ((bArr[i4 + 7] & 255) << 8), ((bArr[i4 + 5] & 255) << 8) | (bArr[i4 + 6] & 255)};
                    }
                    i4 += i6 + 2;
                }
            }
        }
        return null;
    }

    public static boolean jpegTailAllZero(byte[] bArr) {
        int jpegEoi;
        int i;
        if (bArr == null || (jpegEoi = jpegEoi(bArr)) < 0 || (i = jpegEoi + 2) >= bArr.length) {
            return false;
        }
        for (i = jpegEoi + 2; i < bArr.length; i++) {
            if (bArr[i] != 0) {
                return false;
            }
        }
        return true;
    }

    public static int jpegTailBytes(byte[] bArr) {
        int jpegEoi = jpegEoi(bArr);
        if (jpegEoi < 0) {
            return 0;
        }
        return Math.max(0, bArr.length - (jpegEoi + 2));
    }

    public static String jpegTailDesc(byte[] bArr) {
        int jpegTailBytes = jpegTailBytes(bArr);
        if (jpegTailBytes == 0) {
            return "没有多余尾巴";
        }
        if (jpegTailAllZero(bArr)) {
            return jpegTailBytes + " 字节 0 填充（不是图片内容）";
        }
        return jpegTailBytes + " 字节附加数据（不参与解码，原样上传）";
    }

    public static byte[] jpegTrimTail(byte[] bArr) {
        int i;
        if (bArr == null) {
            return null;
        }
        int jpegEoi = jpegEoi(bArr);
        return (jpegEoi >= 0 && (i = jpegEoi + 2) < bArr.length) ? Arrays.copyOf(bArr, i) : bArr;
    }

    public static byte[] jpegTrimZeroTail(byte[] bArr) {
        return jpegTailAllZero(bArr) ? jpegTrimTail(bArr) : bArr;
    }

    private void keepFaceOk(byte[] bArr, String str) {
        String str2 = faceMidType(str) ? FACE_OK_MID_NAME : FACE_OK_NAME;
        try {
            FileOutputStream fileOutputStream = new FileOutputStream(faceOkPathFor(str));
            fileOutputStream.write(bArr, 0, bArr.length);
            fileOutputStream.close();
            logFace(String.format(Locale.US, "      [人脸] ✅ 服务端认了这张（%d 字节）—— 已留一份好的备份（files/%s）", Integer.valueOf(bArr.length), str2));
        } catch (Throwable th) {
            logFace("      [人脸] 备份这张好照片失败（不影响本次核验）：" + String.valueOf(th));
        }
    }

    public static int keyHitCount(List<LogPt> list) {
        int i = 0;
        if (list != null) {
            for (LogPt logPt : list) {
                if (logPt != null && logPt.isSignUp) {
                    i++;
                }
            }
        }
        return i;
    }

    private static LogPt mPick(List<LogPt> list, double[] dArr, double d, double d2, double d3, Random random) {
        if (list != null && !list.isEmpty()) {
            List<LogPt> jList = jList(list, d, dArr, d3);
            if (jList != null && !jList.isEmpty()) {
                return jList.get(random.nextInt(jList.size()));
            }
            List<LogPt> jList2 = jList(list, d2, dArr, d3);
            if (jList2 != null && !jList2.isEmpty()) {
                return jList2.get(random.nextInt(jList2.size()));
            }
        }
        return null;
    }

    static double mToLat(double d) {
        return d / 111320.0d;
    }

    static double mToLon(double d, double d2) {
        return d / (Math.cos(Math.toRadians(d2)) * 111320.0d);
    }

    public static String maskUmidShape(String str) {
        return str == null ? "" : UMID_SHAPE.matcher(str).replaceAll("【umid 已隐藏】");
    }

    static double maxGapM(List<double[]> list) {
        double d = 0.0d;
        if (list != null && list.size() >= 2) {
            for (int i = 1; i < list.size(); i++) {
                d = Math.max(d, dist(list.get(i - 1), list.get(i)));
            }
        }
        return d;
    }

    private static byte[] md5(byte[] bArr) throws Exception {
        return MessageDigest.getInstance("MD5").digest(bArr);
    }

    private static String md5B64(byte[] bArr) throws Exception {
        return Base64.encodeToString(md5(bArr), 2);
    }

    static double medianStep(List<double[]> list) {
        if (list == null) {
            return 0.0d;
        }
        try {
            if (list.size() < 3) {
                return 0.0d;
            }
            int size = list.size() - 1;
            double[] dArr = new double[size];
            for (int i = 1; i < list.size(); i++) {
                int i2 = i - 1;
                double[] dArr2 = list.get(i2);
                double[] dArr3 = list.get(i);
                dArr[i2] = dist(new double[]{dArr2[0], dArr2[1]}, new double[]{dArr3[0], dArr3[1]});
            }
            Arrays.sort(dArr);
            return dArr[size / 2];
        } catch (Throwable unused) {
            return 0.0d;
        }
    }

    private static LogPt nPick(List<LogPt> list, double[] dArr, double d, double d2, double d3, Random random) {
        if (list == null || list.isEmpty()) {
            return null;
        }
        List<LogPt> jList = jList(list, d, dArr, d3);
        if (jList != null && !jList.isEmpty()) {
            return jList.get(random.nextInt(jList.size()));
        }
        List<LogPt> jList2 = jList(list, d2, dArr, d3);
        return (jList2 == null || jList2.isEmpty()) ? list.get(random.nextInt(list.size())) : jList2.get(random.nextInt(jList2.size()));
    }

    private static double oneWayOf(List<double[]> list) {
        double d = 0.0d;
        for (int i = 1; i < list.size(); i++) {
            d += dist(list.get(i - 1), list.get(i));
        }
        return d;
    }

    private static String orDash(String str) {
        return (str == null || str.length() == 0) ? "(不在本工程代码里)" : str;
    }

    public static long paceSec(double d, double d2) {
        return d <= 1.0E-6d ? Math.max(1L, Math.round(d2)) : Math.max(1L, Math.round(d2 / d));
    }

    public static byte[] packRecord(String str) throws Exception {
        String b64 = b64(aes(1, str.getBytes("UTF-8"), "Wet2C8d34f62ndi3", "K6iv85jBD8jgf32D"));
        StringBuilder sb = new StringBuilder();
        int i = 0;
        while (i < b64.length()) {
            int i2 = i + 76;
            sb.append((CharSequence) b64, i, Math.min(b64.length(), i2));
            sb.append('\n');
            i = i2;
        }
        return sb.toString().getBytes("UTF-8");
    }

    public static byte[] packRecord(JSONArray jSONArray) throws Exception {
        return packRecord(jSONArray.toString());
    }

    private TreeMap<String, String> params(Map<String, String> map, boolean z, boolean z2) throws Exception {
        return params("Run2/beforeRunV260", map, z, z2, null);
    }

    private TreeMap<String, String> params(Map<String, String> map, boolean z, boolean z2, Set<String> set) throws Exception {
        return params("Run2/beforeRunV260", map, z, z2, set);
    }

    /**
     * ★ v5.0.28（3.2）：按接口路径注入动态 lpX（lp + 机型第2字符小写 + timestamp 第4位）。
     * 值 = ts%15 选表 + Base64.DEFAULT；白名单同时放行任何 lp[a-z]\d 字段。
     */
    private TreeMap<String, String> params(String path, Map<String, String> map, boolean z, boolean z2, Set<String> set) throws Exception {
        TreeMap<String, String> treeMap = new TreeMap<>((SortedMap<String, ? extends String>) this.ident);
        String valueOf = String.valueOf(System.currentTimeMillis() / 1000);
        treeMap.put("timestamp", valueOf);
        treeMap.put("nonce", String.valueOf(this.rnd.nextInt(900000) + 100000));
        if (map != null) {
            for (Map.Entry<String, String> entry : map.entrySet()) {
                treeMap.put(entry.getKey(), entry.getValue() == null ? "" : entry.getValue());
            }
        }
        treeMap.remove("sign");
        boolean lpiPath = path == null || path.length() == 0
                || com.ledao.tester.Ledao.inPathList(path, com.ledao.tester.Ledao.LPI_PATHS);
        if (z2 && lpiPath) {
            String field = com.ledao.tester.Ledao.lpFieldName(treeMap.get("mobileModel"), valueOf);
            treeMap.put(field, makeLpi1(valueOf));
        }
        if (set != null) {
            Set<String> k = new HashSet<>(set);
            for (String key : treeMap.keySet()) {
                if (key != null && key.matches("lp[a-z]\\d")) {
                    k.add(key);
                }
            }
            treeMap.keySet().retainAll(k);
        }
        treeMap.put("sign", z ? signV2(treeMap) : sign(treeMap));
        return treeMap;
    }

    public static long parseIntSafe(String str) {
        try {
            return Long.parseLong(str.trim());
        } catch (Exception unused) {
            return 0L;
        }
    }

    public static int[] pickPairUniform(int i, Random random) {
        if (i < 2) {
            return new int[]{0, Math.max(0, i - 1)};
        }
        int nextInt = random.nextInt(i);
        int nextInt2 = random.nextInt(i);
        while (nextInt2 == nextInt) {
            nextInt2 = random.nextInt(i);
        }
        return new int[]{nextInt, nextInt2};
    }

    public static boolean pointInPoly(double d, double d2, List<double[]> list) {
        int size = list.size();
        int i = size - 1;
        boolean z = false;
        for (int i2 = 0; i2 < size; i2++) {
            double d3 = list.get(i2)[0];
            double d4 = list.get(i2)[1];
            double d5 = list.get(i)[0];
            double d6 = list.get(i)[1];
            if ((d3 > d) != (d5 > d) && d2 < (((d6 - d4) * (d - d3)) / (d5 - d3)) + d4) {
                z = !z;
            }
            i = i2;
        }
        return z;
    }

    private String post(String str, String str2, int i) throws Exception {
        /* ★ v5.0.45：OkHttp 连接池会把 keep-alive 连接留 5 分钟，而服务端(WAF)空闲约 60s 就断；
           60s 后复用这条已死的连接发 POST → java.io.IOException: unexpected end of stream。
           换一条新连接重试 1 次（第一次通常没被服务端处理；若已被处理，重试会拿到 102/101 交给上层）。 */
        try {
            return postOnce(str, str2, i);
        } catch (java.io.IOException first) {
            if (this.log != null) {
                this.log.log("      [HTTP] ↻ " + str + " 连接被对端断开（" + first + "）—— 换新连接重试 1 次");
            }
            try {
                Thread.sleep(200L);
            } catch (Throwable unused) {
            }
            return postOnce(str, str2, i);
        }
    }

    private String postOnce(String str, String str2, int i) throws Exception {
        HttpURLConnection httpURLConnection = null;
        HttpURLConnection httpURLConnection2 = null;
        long t0 = System.currentTimeMillis();
        if (this.log != null) {
            this.log.log("      [HTTP] → " + str + "（body " + (str2 == null ? 0 : str2.length()) + " 字节，超时 " + i + "s）");
        }
        try {
            httpURLConnection = (HttpURLConnection) new URL("https://api2.lptiyu.com/v3/api.php/" + str).openConnection();
        } catch (Exception e) {
            throw e;
        }
        try {
            httpURLConnection.setRequestMethod("POST");
            httpURLConnection.setDoOutput(true);
            int i2 = i * 1000;
            httpURLConnection.setConnectTimeout(i2);
            httpURLConnection.setReadTimeout(i2);
            httpURLConnection.setRequestProperty("User-Agent", UA);
            httpURLConnection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded;charset=UTF-8");
            byte[] bytes = str2.getBytes("UTF-8");
            httpURLConnection.setFixedLengthStreamingMode(bytes.length);
            OutputStream outputStream = httpURLConnection.getOutputStream();
            outputStream.write(bytes);
            outputStream.flush();
            outputStream.close();
            InputStream errorStream = httpURLConnection.getResponseCode() >= 400 ? httpURLConnection.getErrorStream() : httpURLConnection.getInputStream();
            if (this.log != null) {
                this.log.log("      [HTTP] ← " + str + " " + httpURLConnection.getResponseCode()
                        + "（" + (System.currentTimeMillis() - t0) + " ms）");
            }
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            byte[] bArr = new byte[8192];
            while (errorStream != null) {
                int read = errorStream.read(bArr);
                if (read <= 0) {
                    break;
                }
                byteArrayOutputStream.write(bArr, 0, read);
            }
            if (errorStream != null) {
                try {
                    errorStream.close();
                } catch (Throwable unused) {
                }
            }
            String trim = new String(byteArrayOutputStream.toByteArray(), "UTF-8").trim();
            dump(str, str2, trim);
            return trim;
        } catch (Exception e2) {
            Exception e = e2;
            if (this.log != null) {
                this.log.log("      [HTTP] ✗ " + str + " 失败（" + (System.currentTimeMillis() - t0) + " ms）：" + e);
            }
            httpURLConnection2 = httpURLConnection;
            if (httpURLConnection2 != null) {
                try {
                    httpURLConnection2.disconnect();
                } catch (Throwable unused2) {
                }
            }
            throw e;
        }
    }

    static byte[] readAll(InputStream inputStream) throws Exception {
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        byte[] bArr = new byte[8192];
        while (true) {
            int read = inputStream.read(bArr);
            if (read <= 0) {
                return byteArrayOutputStream.toByteArray();
            }
            byteArrayOutputStream.write(bArr, 0, read);
        }
    }

    static byte[] readWhole(File file) {
        FileInputStream fileInputStream;
        if (file != null && file.exists()) {
            long length = file.length();
            if (length > 0 && length <= 67108864) {
                try {
                    fileInputStream = new FileInputStream(file);
                    try {
                        byte[] readAll = readAll(fileInputStream);
                        byte[] bArr = ((long) readAll.length) == length ? readAll : null;
                        try {
                            fileInputStream.close();
                        } catch (Throwable unused) {
                        }
                        return bArr;
                    } catch (Throwable unused2) {
                        if (fileInputStream != null) {
                            try {
                                fileInputStream.close();
                            } catch (Throwable unused3) {
                            }
                        }
                        return null;
                    }
                } catch (Throwable unused4) {
                    fileInputStream = null;
                }
            }
        }
        return null;
    }

    private static double round6(double d) {
        return Math.round(d * 1000000.0d) / 1000000.0d;
    }

    private String runFaceCheck(String str) {
        return runFaceCheck(str, "0");
    }

    private String runFaceCheck(String str, String str2) {
        if (!this.needFace) {
            logFace("      [人脸] 服务端回 " + faceEvidence + " → 本校未注册刷脸服务：这次核验（" + str + "）整段跳过，一个包都不发");
            return "0";
        }
        try {
            logFace("      [人脸] " + str + " …");
            StringBuilder sb = new StringBuilder("人脸核验/");
            sb.append(str);
            JSONObject fetchSts = fetchSts(sb.toString());
            if (fetchSts == null) {
                return "";
            }
            String doFaceVerify = doFaceVerify(fetchSts, this.lastFaceId, str2);
            if (this.lastFaceStatus == 1) {
                this.faceOk = true;
            } else if (doFaceVerify.length() > 0) {
                logFace("      [人脸] ⚠ 这次没通过（status=" + this.lastFaceStatus + "），id=" + doFaceVerify + " 只是这次请求的编号 —— 别当成「验过了」");
            }
            if (doFaceVerify.length() > 0) {
                this.lastFaceId = doFaceVerify;
            }
            return doFaceVerify;
        } catch (Throwable th) {
            logFace("      ⚠ 人脸核验异常（" + str + "，继续跑）：" + String.valueOf(th));
            return "";
        }
    }

    public static List<LogPt> selectAssignedFromBeforeRun(JSONObject jSONObject, double d, double d2, Random random, StringBuilder sb) {
        JSONObject optJSONObject;
        JSONArray optJSONArray;
        int i;
        int i2;
        JSONObject jSONObject2 = null;
        if (jSONObject == null || (optJSONObject = jSONObject.optJSONObject("run_line_info")) == null || (optJSONArray = optJSONObject.optJSONArray("point_list")) == null || optJSONArray.length() < 2) {
            return null;
        }
        ArrayList arrayList = new ArrayList();
        for (int i3 = 0; i3 < optJSONArray.length(); i3++) {
            JSONObject optJSONObject2 = optJSONArray.optJSONObject(i3);
            if (optJSONObject2 != null) {
                String[] split = optJSONObject2.optString("jingwei", "").split(",");
                if (split.length >= 2) {
                    LogPt logPt = new LogPt();
                    logPt.id = optJSONObject2.optString("id", optJSONObject2.optString("point_id", ""));
                    logPt.address = optJSONObject2.optString("address", "");
                    logPt.type = optJSONObject2.optInt("type", 0);
                    logPt.pointType = optJSONObject2.optInt("point_type", 1);
                    logPt.isOnline = optJSONObject2.optString("is_online", "1");
                    try {
                        logPt.lat = Double.parseDouble(split[0]);
                        logPt.lon = Double.parseDouble(split[1]);
                        if (logPt.id.length() > 0) {
                            arrayList.add(logPt);
                        }
                    } catch (Exception unused) {
                    }
                }
            }
        }
        if (arrayList.size() < 2) {
            return null;
        }
        int optInt = optJSONObject.optInt("point_num", 2);
        int optInt2 = jSONObject.optInt("point_num_online", -1);
        int optInt3 = jSONObject.optInt("point_num_offline", -1);
        if (optInt2 < 0 || optInt3 < 0) {
            JSONArray optJSONArray2 = jSONObject.optJSONArray("time_rule_arr");
            if (optJSONArray2 != null && optJSONArray2.length() > 0) {
                jSONObject2 = optJSONArray2.optJSONObject(0);
            }
            if (jSONObject2 != null) {
                int optInt4 = jSONObject2.optInt("point_num_online", 2);
                i2 = jSONObject2.optInt("point_num_offline", 0);
                i = optInt4;
            } else {
                i = 2;
                i2 = 0;
            }
        } else {
            i2 = optInt3;
            i = optInt2;
        }
        double optDouble = optJSONObject.optDouble("point_max_distance1", 1.0d) * 1000.0d;
        double optDouble2 = optJSONObject.optDouble("point_max_distance2", 2.0d) * 1000.0d;
        double optDouble3 = optJSONObject.optDouble("point_min_distance", 0.01d) * 1000.0d;
        if (sb != null) {
            sb.append("point_num=");
            sb.append(optInt);
            sb.append(" online=");
            sb.append(i);
            sb.append(" offline=");
            sb.append(i2);
            sb.append(" max1=");
            sb.append((int) optDouble);
            sb.append(" max2=");
            sb.append((int) optDouble2);
            sb.append(" min=");
            sb.append((int) optDouble3);
            sb.append("; ");
        }
        return selectPoints(arrayList, d, d2, optInt, i, i2, optDouble, optDouble2, optDouble3, random, sb);
    }

    public static List<LogPt> selectPoints(List<LogPt> list, double d, double d2, int i, int i2, int i3, double d3, double d4, double d5, Random random, StringBuilder sb) {
        ArrayList arrayList;
        Random random2;
        ArrayList<LogPt> arrayList2;
        double d6;
        ArrayList arrayList3;
        double[] dArr;
        char c;
        double d7;
        if (list == null || list.isEmpty() || i <= 0 || i > list.size()) {
            return null;
        }
        StringBuilder sb2 = sb == null ? new StringBuilder() : sb;
        double[] dArr2 = {d, d2};
        for (LogPt logPt : list) {
            logPt.distM = dist(dArr2, new double[]{logPt.lat, logPt.lon});
            sb2 = sb2;
        }
        StringBuilder sb3 = sb2;
        Collections.sort(list, new Comparator<LogPt>() { // from class: com.ledao.univ.Ledao.1
            @Override // java.util.Comparator
            public int compare(LogPt logPt2, LogPt logPt3) {
                return Double.compare(logPt2.distM, logPt3.distM);
            }
        });
        ArrayList<LogPt> arrayList4 = new ArrayList();
        for (LogPt logPt2 : list) {
            if (logPt2.type == 1 || logPt2.distM >= d5) {
                StringBuilder sb4 = sb3;
                if (!arrayList4.contains(logPt2)) {
                    arrayList4.add(logPt2);
                }
                sb3 = sb4;
            } else {
                StringBuilder sb5 = sb3;
                sb5.append("剔除(<");
                sb5.append((int) d5);
                sb5.append("m)");
                sb5.append(logPt2.id);
                sb5.append(" ");
            }
        }
        StringBuilder sb6 = sb3;
        if (arrayList4.size() < i) {
            return null;
        }
        ArrayList<LogPt> arrayList5 = new ArrayList();
        ArrayList<LogPt> arrayList6 = new ArrayList();
        ArrayList<LogPt> arrayList7 = new ArrayList();
        ArrayList arrayList8 = new ArrayList();
        for (LogPt logPt3 : arrayList4) {
            double[] dArr3 = dArr2;
            if (logPt3.type == 1) {
                if (logPt3.pointType == 1) {
                    arrayList5.add(logPt3);
                } else {
                    arrayList6.add(logPt3);
                }
            } else if (logPt3.pointType == 1) {
                arrayList7.add(logPt3);
            } else {
                arrayList8.add(logPt3);
            }
            dArr2 = dArr3;
        }
        double[] dArr4 = dArr2;
        sb6.append("分组 必经在线=");
        sb6.append(arrayList5.size());
        sb6.append(" 必经离线=");
        sb6.append(arrayList6.size());
        sb6.append(" 普通在线=");
        sb6.append(arrayList7.size());
        sb6.append(" 普通离线=");
        sb6.append(arrayList8.size());
        sb6.append("; ");
        ArrayList arrayList9 = new ArrayList();
        if (i2 + i3 == 1) {
            ArrayList arrayList10 = i2 == 1 ? arrayList5 : arrayList6;
            ArrayList arrayList11 = arrayList7;
            LogPt nPick = nPick(arrayList10, dArr4, d3, d4, d5, random);
            if (nPick == null) {
                if (i2 != 1) {
                    arrayList11 = arrayList8;
                }
                nPick = mPick(arrayList11, dArr4, d3, d4, d5, random);
            }
            if (nPick == null) {
                return null;
            }
            arrayList9.add(nPick);
            return arrayList9;
        }
        LogPt logPt4 = (LogPt) arrayList4.get(i - 1);
        if (logPt4.distM > d4) {
            sb6.append("★守卫拦截：第 ");
            sb6.append(i);
            sb6.append(" 近的 ");
            sb6.append(logPt4.id);
            sb6.append(" 距起跑点 ");
            sb6.append((int) logPt4.distM);
            sb6.append("m > ");
            sb6.append((int) d4);
            sb6.append("m; ");
            return null;
        }
        sb6.append("守卫OK(第");
        sb6.append(i);
        sb6.append("近=");
        sb6.append(logPt4.id);
        sb6.append(" ");
        sb6.append((int) logPt4.distM);
        sb6.append("m); ");
        if (i2 > 0) {
            arrayList = arrayList5;
            random2 = random;
            arrayList2 = arrayList8;
            d6 = d4;
            dArr = dArr4;
            c = 1;
            d7 = d3;
            arrayList3 = arrayList9;
        } else {
            arrayList = arrayList6;
            random2 = random;
            arrayList2 = arrayList8;
            d6 = d4;
            arrayList3 = arrayList9;
            dArr = dArr4;
            c = 1;
            d7 = d3;
        }
        LogPt nPick2 = nPick(arrayList, dArr, d7, d6, d5, random2);
        Random random3 = random2;
        if (nPick2 != null) {
            sb6.append("锚点=");
            sb6.append(nPick2.tag());
            sb6.append("; ");
            arrayList3.add(nPick2);
            int i4 = i2 > 0 ? i2 - 1 : i2;
            int i5 = i2 > 0 ? i3 : i3 - 1;
            double d8 = nPick2.lat;
            double d9 = nPick2.lon;
            double[] dArr5 = new double[2];
            dArr5[0] = d8;
            dArr5[c] = d9;
            ArrayList arrayList12 = new ArrayList();
            ArrayList arrayList13 = new ArrayList();
            for (LogPt logPt5 : arrayList5) {
                if (logPt5 != nPick2) {
                    arrayList12.add(logPt5);
                }
            }
            for (LogPt logPt6 : arrayList7) {
                if (logPt6 != nPick2) {
                    arrayList12.add(logPt6);
                }
            }
            for (LogPt logPt7 : arrayList6) {
                if (logPt7 != nPick2) {
                    arrayList13.add(logPt7);
                }
            }
            for (LogPt logPt8 : arrayList2) {
                if (logPt8 != nPick2) {
                    arrayList13.add(logPt8);
                }
            }
            if (i4 > 0) {
                List<LogPt> jList = jList(arrayList12, d3, dArr5, d5);
                if (jList == null || jList.size() < i4) {
                    jList = jList(arrayList12, d4, dArr5, d5);
                    dArr5 = dArr5;
                }
                if (jList == null || jList.size() < i4) {
                    return null;
                }
                Iterator<Integer> it = a1b(jList.size(), i4, random3).iterator();
                while (it.hasNext()) {
                    arrayList3.add(jList.get(it.next().intValue()));
                }
            }
            if (i5 > 0) {
                List<LogPt> jList2 = jList(arrayList13, d3, dArr5, d5);
                if (jList2 == null || jList2.size() < i5) {
                    jList2 = jList(arrayList13, d4, dArr5, d5);
                }
                if (jList2 == null || jList2.size() < i5) {
                    return null;
                }
                Iterator<Integer> it2 = a1b(jList2.size(), i5, random3).iterator();
                while (it2.hasNext()) {
                    arrayList3.add(jList2.get(it2.next().intValue()));
                }
            }
        } else {
            sb6.append("必经点池为空→纯随机 a1.b(0,");
            sb6.append(arrayList7.size());
            sb6.append(",");
            sb6.append(i2);
            sb6.append("); ");
            if (i2 > 0) {
                if (arrayList7.size() < i2) {
                    return null;
                }
                Iterator<Integer> it3 = a1b(arrayList7.size(), i2, random3).iterator();
                while (it3.hasNext()) {
                    arrayList3.add((LogPt) arrayList7.get(it3.next().intValue()));
                }
            }
            if (i3 > 0) {
                if (arrayList2.size() < i3) {
                    return null;
                }
                Iterator<Integer> it4 = a1b(arrayList2.size(), i3, random3).iterator();
                while (it4.hasNext()) {
                    arrayList3.add((LogPt) arrayList2.get(it4.next().intValue()));
                }
            }
        }
        Collections.shuffle(arrayList3, random3);
        return arrayList3;
    }

    public static String selfTestLpi0() {
        String str;
        String str2;
        try {
            String str3 = DEFAULT_UMID + hex(md5("1790676610".getBytes("UTF-8")));
            Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
            String[] strArr = LPI0_KEYS;
            SecretKeySpec secretKeySpec = new SecretKeySpec(strArr[10].getBytes("UTF-8"), "AES");
            String[] strArr2 = LPI0_IVS;
            cipher.init(1, secretKeySpec, new IvParameterSpec(strArr2[10].getBytes("UTF-8")));
            String encodeToString = Base64.encodeToString(cipher.doFinal(str3.getBytes("UTF-8")), 0);
            boolean equals = "ab82863e63d59e250a3d836c44277484oddbdcf5ee6dd2569878b21a53207bd781".equals(str3);
            boolean equals2 = "+boTNpI/qFOy32hnB/f8iIeVYn2iIrk4E1x/06oeNSTwYmbJJfroar0sOd2uYm+lPI+KwmH0t6R7\nohPog2lIg5v21DyMjVdVjR8i9hXtlZ8=\n".equals(encodeToString);
            String verifyLpi0 = verifyLpi0(encodeToString, strArr[10], strArr2[10]);
            boolean equals3 = str3.equals(verifyLpi0);
            if (equals && equals2 && equals3) {
                return "lpi0 自检通过 ✅ 与真机令牌逐字节一致";
            }
            String str4 = "正确";
            if (equals) {
                str = "正确";
            } else {
                str = "错误(" + str3 + ")";
            }
            if (equals2) {
                str2 = "正确";
            } else {
                str2 = "错误(" + encodeToString.replace("\n", "⏎") + ")";
            }
            if (!equals3) {
                str4 = "错误(" + verifyLpi0 + ")";
            }
            return "lpi0 自检失败 ❌ 明文" + str + " 令牌" + str2 + " 回解" + str4;
        } catch (Throwable th) {
            return "lpi0 自检异常 ❌ " + String.valueOf(th);
        }
    }

    public static String selfTestLpi1() {
        String str;
        String str2;
        try {
            String str3 = DEFAULT_UMID + hex(md5("1791293757".getBytes("UTF-8")));
            Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
            String[] strArr = LPI0_KEYS;
            SecretKeySpec secretKeySpec = new SecretKeySpec(strArr[12].getBytes("UTF-8"), "AES");
            String[] strArr2 = LPI0_IVS;
            boolean z = true;
            cipher.init(1, secretKeySpec, new IvParameterSpec(strArr2[12].getBytes("UTF-8")));
            /* ★ v5.0.28（3.2）：4.3.3 口径 —— Base64.DEFAULT（76 列折行 + 尾换行），key = ts%15（1791293757%15=12） */
            String encodeToString = Base64.encodeToString(cipher.doFinal(str3.getBytes("UTF-8")), 0);
            boolean equals = "ab82863e63d59e250a3d836c44277484oda2031c9aa0eb026124d92ef2f5a9abfa".equals(str3);
            boolean equals2 = ("AFGJ4CxRZIbIsHJxPBxywRqVlRDGYMMAkfWlwsy0Z0JUYF7ofT56zs/osjd4mOyyuNpOpfZ9nT9e\n"
                    + "KKEAcTg1BcA0PYnFibYcl2xKbQDvqdw=\n").equals(encodeToString);
            if (encodeToString.indexOf(10) < 0) {
                z = false;
            }
            String verifyLpi0 = verifyLpi0(encodeToString, strArr[12], strArr2[12]);
            boolean equals3 = str3.equals(verifyLpi0);
            if (equals && equals2 && equals3 && z) {
                return "lpi1 自检通过 ✅ 4.3.3 口径（ts%15 + Base64.DEFAULT 折行）与真机向量一致";
            }
            String str4 = "正确";
            if (equals) {
                str = "正确";
            } else {
                str = "错误(" + str3 + ")";
            }
            if (equals2) {
                str2 = "正确";
            } else {
                str2 = "错误(len=" + encodeToString.length() + ")";
            }
            String str5 = z ? "正确" : "错误";
            if (!equals3) {
                str4 = "错误(" + verifyLpi0 + ")";
            }
            return "lpi1 自检失败 ❌ 明文" + str + " 令牌" + str2 + " 折行" + str5 + " 回解" + str4;
        } catch (Throwable th) {
            return "lpi1 自检异常 ❌ " + String.valueOf(th);
        }
    }

    private static String shortTok(String str) {
        if (str == null) {
            return "(无)";
        }
        if (str.length() <= 12) {
            return str;
        }
        return str.substring(0, 12) + "…";
    }

    public static String shortUmid(String str) {
        return str == null ? "(无)" : str.length() == 0 ? "" : UMID_SHAPE.matcher(str).replaceAll("（umid 已隐藏）");
    }

    public static String sign(Map<String, String> map) throws Exception {
        return hex(md5((sortedKv(map, false) + APP_KEY).getBytes("UTF-8")));
    }

    public static String signV2(Map<String, String> map) throws Exception {
        return hex(md5((APP_KEY_V2 + sortedKv(map, true)).getBytes("UTF-8")));
    }

    private boolean sleep(long j) {
        long currentTimeMillis = System.currentTimeMillis() + j;
        while (System.currentTimeMillis() < currentTimeMillis) {
            if (this.stopped) {
                return false;
            }
            try {
                Thread.sleep(200L);
            } catch (InterruptedException unused) {
                return false;
            }
        }
        return !this.stopped;
    }

    static double soft(double d, double d2, double d3) {
        double d4 = (d2 + d3) / 2.0d;
        double d5 = (d3 - d2) / 2.0d;
        return d4 + (d5 * Math.tanh((d - d4) / d5));
    }

    private static String sortedKv(Map<String, String> map, boolean z) {
        TreeMap<String, String> treeMap = new TreeMap<String, String>();
        for (Map.Entry<String, String> entry : map.entrySet()) {
            String key = entry.getKey();
            if (!"sign".equals(key) && (!z || !"mobileDeviceId".equals(key))) {
                treeMap.put(key, unquote(entry.getValue() == null ? "" : entry.getValue()));
            }
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry2 : treeMap.entrySet()) {
            sb.append(entry2.getKey());
            sb.append((String) entry2.getValue());
        }
        return sb.toString();
    }

    public static long tailPace(double d, double d2) {
        return d <= 0.001d ? paceSec(1.0d, d2) : Math.max(Math.round(180.0d), paceSec(d, d2));
    }

    public static double[] tailSegment(List<double[]> list, double d, double d2) {
        if (list == null || list.isEmpty()) {
            return new double[]{0.0d, 0.0d, 0.0d};
        }
        double d3 = list.get(0)[4];
        double d4 = 0.0d;
        int i = 0;
        for (double[] dArr : list) {
            if (isMark(dArr, i, d)) {
                d4 = dArr[3];
                d3 = dArr[4];
                i++;
            }
        }
        double d5 = list.get(list.size() - 1)[4];
        if (Double.isNaN(d2) || d2 <= d5) {
            d2 = d5;
        }
        return new double[]{(d - d4) / 1000.0d, Math.max(1.0d, d2 - d3), tailPace((d - d4) / 1000.0d, d2 - d3)};
    }

    public static int trackMarks(List<double[]> list, double d) {
        int i = 0;
        if (list == null) {
            return 0;
        }
        Iterator<double[]> it = list.iterator();
        while (it.hasNext()) {
            if (isMark(it.next(), i, d)) {
                i++;
            }
        }
        return i + 1;
    }

    public static String trim(String str, int i) {
        if (str == null) {
            return "";
        }
        if (str.length() <= i) {
            return str;
        }
        return str.substring(0, i) + "…";
    }

    public static byte[] unb64(String str) {
        return Base64.decode(str, 0);
    }

    public static String unquote(String str) {
        int i;
        if (str == null || str.indexOf(37) < 0) {
            return str == null ? "" : str;
        }
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        int i2 = 0;
        while (i2 < str.length()) {
            char charAt = str.charAt(i2);
            if (charAt != '%' || (i = i2 + 2) >= str.length()) {
                byte[] bytes = String.valueOf(charAt).getBytes(StandardCharsets.UTF_8);
                byteArrayOutputStream.write(bytes, 0, bytes.length);
            } else {
                try {
                    byteArrayOutputStream.write(Integer.parseInt(str.substring(i2 + 1, i2 + 3), 16));
                    i2 = i;
                } catch (Exception unused) {
                    byteArrayOutputStream.write((byte) charAt);
                }
            }
            i2++;
        }
        return new String(byteArrayOutputStream.toByteArray(), StandardCharsets.UTF_8);
    }

    private void uploadAppLog(JSONObject jSONObject, String str) {
        try {
            byte[] bytes = AppLog.bytes();
            if (bytes.length < 32) {
                this.log.log("      ④ 应用日志：本场没有攒到内容，跳过");
                return;
            }
            String str2 = "Public/Upload/file/app_log/" + str + "/" + (this.rnd.nextInt(999) + 1) + "/" + String.valueOf(UUID.randomUUID()) + ".log";
            int ossPutRetry = ossPutRetry(jSONObject, str2, bytes, "application/octet-stream");
            if (ossPutRetry != 200) {
                this.log.log("      ④ 应用日志 HTTP " + ossPutRetry + "（不影响成绩，跳过）");
                return;
            }
            TreeMap treeMap = new TreeMap();
            treeMap.put("fileName", str2);
            JSONObject callReadOnly = callReadOnly("Report/appLog", treeMap, 0, false);
            this.log.log("      ④ 应用日志 HTTP 200  " + bytes.length + " 字节 / " + AppLog.lines() + " 行  → Report/appLog status=" + callReadOnly.optInt("status") + "  " + trim(callReadOnly.toString(), 120));
        } catch (Throwable th) {
            this.log.log("      ④ 应用日志没传成（不影响成绩）：" + String.valueOf(th));
        }
    }

    private static String uriEncodePath(String str) throws Exception {
        StringBuilder sb = new StringBuilder();
        for (String str2 : str.split("/")) {
            if (sb.length() > 0) {
                sb.append('/');
            }
            sb.append(URLEncoder.encode(str2, "UTF-8").replace("+", "%20"));
        }
        return sb.toString();
    }

    public static String urlEnc(String str) {
        if (str == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : str.getBytes(StandardCharsets.UTF_8)) {
            int i = b & 255;
            /* ★ v5.0.46 根因修复：反编译时丢了 else —— 原本「允许字符」会先 append 一次、再 %XX 追加一次，
               明文表单（User/User、Run2/allRecordList、Run/getTotalRank、GetAllZone…）全被编坏 → 服务端回「参数错误」。
               与引擎 com.ledao.tester.Ledao.urlEnc 对齐：只有不保留字符才 %XX。 */
            if (i < 128) {
                char c = (char) i;
                if (UNRESERVED.indexOf(c) >= 0) {
                    sb.append(c);
                    continue;
                }
            }
            sb.append('%');
            sb.append(String.format("%02X", Integer.valueOf(i)));
        }
        return sb.toString();
    }

    public static String verifyLpi0(String str, String str2, String str3) throws Exception {
        byte[] unb64 = unb64(str);
        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(2, new SecretKeySpec(str2.getBytes("UTF-8"), "AES"), new IvParameterSpec(str3.getBytes("UTF-8")));
        return new String(cipher.doFinal(unb64), "UTF-8");
    }

    public static String wifiIp() {
        String name;
        try {
            Enumeration<NetworkInterface> networkInterfaces = NetworkInterface.getNetworkInterfaces();
            while (networkInterfaces.hasMoreElements()) {
                NetworkInterface nextElement = networkInterfaces.nextElement();
                if (nextElement.isUp() && !nextElement.isLoopback() && (name = nextElement.getName()) != null && name.startsWith("wlan")) {
                    Enumeration<InetAddress> inetAddresses = nextElement.getInetAddresses();
                    while (inetAddresses.hasMoreElements()) {
                        InetAddress nextElement2 = inetAddresses.nextElement();
                        if (nextElement2 instanceof Inet4Address) {
                            return nextElement2.getHostAddress();
                        }
                    }
                }
            }
            return "10.0.0.1";
        } catch (Exception unused) {
            return "10.0.0.1";
        }
    }

    public void applyIdentity(Map<String, String> map) {
        if (map == null) {
            return;
        }
        for (Map.Entry<String, String> entry : map.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                String trim = entry.getValue().trim();
                if (trim.length() > 0) {
                    this.ident.put(entry.getKey(), trim);
                }
            }
        }
    }

    public JSONObject call(String str, Map<String, String> map, int i) {
        return call(str, map, i, false, true);
    }

    public JSONObject call(String str, Map<String, String> map, int i, boolean z) {
        return call(str, map, i, z, true, null);
    }

    public JSONObject call(String str, Map<String, String> map, int i, boolean z, Set<String> set) {
        return call(str, map, i, z, true, set);
    }

    public JSONObject callReadOnly(String str, Map<String, String> map, int i, boolean z) {
        return call(str, map, i, z, false, null);
    }

    public boolean deviceIdOK() {
        String str = this.ident.get("mobileDeviceId");
        return str != null && str.length() == 36 && str.indexOf(45) > 0;
    }

    double drift(double d, double d2, double d3) {
        return d2 + clamp(((d - d2) * 0.9d) + (this.rnd.nextGaussian() * d3), -2.5d, 2.5d);
    }

    public JSONObject faceProbe(File file) {
        if (!this.needFace) {
            logFace("      [人脸] 服务端回 " + faceEvidence + " → 本校未注册刷脸服务：自检也不发（这一步原本会要 OSS 凭证 + 调 Run2/faceVerify）");
            return null;
        }
        if (file != null) {
            try {
                if (file.exists() && file.length() != 0) {
                    return faceProbe(file, fetchSts("人脸照片自检"));
                }
            } catch (Throwable th) {
                this.log.log("      ⚠ 人脸自检异常：" + String.valueOf(th));
                return null;
            }
        }
        this.log.log("      ⚠ 照片不存在：" + String.valueOf(file));
        return null;
    }

    public JSONObject faceProbe(File file, JSONObject jSONObject) {
        if (!this.needFace) {
            logFace("      [人脸] 服务端回 " + faceEvidence + " → 本校未注册刷脸服务：自检不上传照片、不调 Run2/faceVerify");
            return null;
        }
        if (file != null) {
            try {
                if (file.exists() && file.length() != 0) {
                    if (jSONObject == null) {
                        return null;
                    }
                    byte[] readWhole = readWhole(file);
                    if (readWhole == null) {
                        this.log.log("      ⚠ 照片读不完整（" + file.length() + " 字节）—— 不拿它去问服务端");
                        return null;
                    }
                    String str = "Public/Upload/pic/face_verify/" + new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()) + "/" + (this.rnd.nextInt(999) + 1) + "/" + String.valueOf(UUID.randomUUID()) + ".jpg";
                    int ossPut = ossPut(jSONObject, str, readWhole, "image/jpeg");
                    this.log.log("      照片上传 HTTP " + ossPut + "  " + readWhole.length + " 字节  " + str);
                    if (ossPut != 200) {
                        return null;
                    }
                    TreeMap treeMap = new TreeMap();
                    treeMap.put("face_file", str);
                    treeMap.put("type", "0");
                    return call("Run2/faceVerify", treeMap, 0);
                }
            } catch (Throwable th) {
                this.log.log("      ⚠ 人脸自检异常：" + String.valueOf(th));
                return null;
            }
        }
        this.log.log("      ⚠ 照片不存在：" + String.valueOf(file));
        return null;
    }

    /**
     * 「这张照片到底能不能传上去」—— 只验上传通道：取 OSS 凭证 → PUT → 回读比对。
     * 不调 Run2/faceVerify（不建核验记录、不影响成绩）；正式那一场走的是同一段 ossPut，
     * 所以这里通了，跑起来就一定传得上去。
     */
    public boolean faceUploadTest(File file) {
        this.lastOssErr = "";
        if (!this.needFace) {
            logFace("🧪 [试传] 这一场不用刷脸（服务端回 " + faceEvidence + "）—— 本来就不发刷脸包，不用试");
            return false;
        }
        if (file == null || !file.exists() || file.length() == 0) {
            logLine("🧪 [试传] 这张还没设 —— 先在首页点「🧑 …人脸识别」选一张照片");
            return false;
        }
        byte[] bArr = readWhole(file);
        if (bArr == null) {
            logLine("🧪 [试传] 照片读不完整（文件 " + file.length() + " 字节）—— 换一张再试");
            return false;
        }
        String diag = jpegDiag(bArr);
        logLine("🧪 [试传] ① 本地这张：" + file.getName() + "  " + bArr.length + " 字节"
                + (diag.length() == 0 ? "  体检 ✅（JPEG 完整）" : "  体检 ⚠ " + diag + "（照样试传，这一步只看通道）"));
        logLine("🧪 [试传] ② 要临时凭证：report/getOssSts …");
        JSONObject fetchSts = fetchSts("试传");
        if (fetchSts == null) {
            logLine("🧪 [试传] ✗ 没拿到 OSS 凭证 —— 上传通道在第一步就断了（原因看上面那几行）");
            return false;
        }
        String bucket = fetchSts.optString("bucket", "lptiyu-data");
        String key = "Public/Upload/pic/face_verify/" + new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date())
                + "/" + (this.rnd.nextInt(999) + 1) + "/" + String.valueOf(UUID.randomUUID()) + ".jpg";
        logLine("🧪 [试传] ③ 凭证到手：bucket=" + bucket + " · 节点=" + ossHost(fetchSts)
                + " · 有效期至 " + fetchSts.optString("Expiration", "（没给）"));
        logLine("🧪 [试传] ④ PUT → https://" + bucket + '.' + ossHost(fetchSts) + '/' + key);
        long currentTimeMillis = System.currentTimeMillis();
        int ossPut = ossPut(fetchSts, key, bArr, "image/jpeg");
        long currentTimeMillis2 = System.currentTimeMillis() - currentTimeMillis;
        logLine("🧪 [试传] ⑤ 结果 HTTP " + ossPut + "  " + currentTimeMillis2 + " ms"
                + (this.lastOssErr.length() == 0 ? "" : "  服务端原文：" + this.lastOssErr));
        if (ossPut != 200) {
            logLine("🧪 [试传] ✗ 没传上去（HTTP " + ossPut + "）—— 这就是「日志里写了上传、服务器上却没有」的那一步");
            return false;
        }
        logLine("🧪 [试传] ⑥ 回读校验：GET 同一个 key，比对字节 …");
        String ossGetBack = ossGetBack(fetchSts, key, bArr);
        if (ossGetBack.length() == 0) {
            logLine("🧪 [试传] ✅ 通道正常：服务端读回来的和本机这一份完全一致（" + bArr.length + " 字节 / MD5 相同）");
        } else {
            logLine("🧪 [试传] ✅ 已上传（HTTP 200），回读：" + ossGetBack);
        }
        logLine("🧪 [试传] 结论：这张照片能真的传到服务器。正式跑起来时同一段代码会再传一张，并带 run_face_verify_id 调 Run2/faceVerify。");
        logLine("    （这一枪只写了 OSS 对象、没调 faceVerify —— 不产生核验记录，也不影响成绩）");
        return true;
    }

    public JSONObject fetchSts(String str) {
        JSONObject optJSONObject = null;
        JSONObject jSONObject = null;
        int i = 0;
        while (i < 3) {
            boolean z = i != 1;
            try {
                jSONObject = call("report/getOssSts", null, 2, z);
                optJSONObject = jSONObject.optJSONObject("data");
            } catch (Throwable th) {
                this.log.log("      !! getOssSts(" + str + ") 第 " + (i + 1) + " 枪异常：" + String.valueOf(th));
            }
            if (optJSONObject != null && optJSONObject.optString("SecurityToken").length() > 0) {
                if (i > 0) {
                    this.log.log("      [OSS 凭证] 第 " + (i + 1) + " 枪成功（" + (z ? "原样重试" : "不带 lpi1") + "）");
                }
                this.stsFetchedAt = System.currentTimeMillis();
                String optString = optJSONObject.optString("Expiration", "");
                this.log.log("      OSS 凭证（" + str + "）已取，服务端标称有效期至 " + optString + (optString.length() == 0 ? "（没给 Expiration，只能当短命凭证用）" : ""));
                return optJSONObject;
            }
            Log log = this.log;
            int i2 = i + 1;
            String str2 = z ? "（带 lpi1）" : "（不带 lpi1）";
            log.log("      !! getOssSts(" + str + ") 第 " + i2 + " 枪" + str2 + "没拿到凭证：" + trim(jSONObject.toString(), 200));
            int optInt = jSONObject.optInt("status");
            if (optInt == 101 || optInt == 102) {
                this.log.log("      ⚠ 令牌已失效（status=" + optInt + "）—— 不再重试，先重新提取身份。");
                break;
            }
            if (i < 2) {
                try {
                    Thread.sleep(i == 0 ? 700L : 1500L);
                } catch (InterruptedException unused) {
                }
            }
            i++;
        }
        if (jSONObject != null) {
            this.log.log("      ⚠ OSS 凭证三枪都没拿到（服务端不给）。人脸这一步只能跳过，**不影响跑步与计分**（服务端只在结算时看有没有 run_face_verify_id）。");
        }
        return null;
    }

    public TreeMap<String, String> ident() {
        return this.ident;
    }

    public int lastStepTotal() {
        return this.lastStepTotal;
    }

    public String makeLpi0(String str) throws Exception {
        String str2;
        Random random = this.rnd;
        String[] strArr = LPI0_KEYS;
        int nextInt = random.nextInt(strArr.length);
        String str3 = strArr[nextInt];
        String str4 = this.umid + hex(md5(str.getBytes("UTF-8")));
        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        SecretKeySpec secretKeySpec = new SecretKeySpec(str3.getBytes("UTF-8"), "AES");
        String[] strArr2 = LPI0_IVS;
        cipher.init(1, secretKeySpec, new IvParameterSpec(strArr2[nextInt].getBytes("UTF-8")));
        byte[] doFinal = cipher.doFinal(str4.getBytes("UTF-8"));
        this.lpi0Count++;
        this.lastLpi0Key = str3;
        String encodeToString = Base64.encodeToString(doFinal, 0);
        if (this.lpi0Count == 1 && this.log != null) {
            try {
                String verifyLpi0 = verifyLpi0(encodeToString, str3, strArr2[nextInt]);
                Log log = this.log;
                if (str4.equals(verifyLpi0)) {
                    str2 = "通过 ✅";
                } else {
                    str2 = "失败 ❌ " + verifyLpi0;
                }
                log.log("      [lpi0] 自检 " + str2 + "   " + doFinal.length + " 字节密文（umid 与明文按用户要求不打）");
            } catch (Throwable unused) {
            }
        }
        return encodeToString;
    }

    public String makeLpi1(String str) throws Exception {
        String str2;
        int nextInt;
        try {
            nextInt = (int) (Math.abs(Long.parseLong(str.trim())) % LPI0_KEYS.length);
        } catch (Throwable unusedIdx) {
            nextInt = Math.abs(str == null ? 0 : str.hashCode()) % LPI0_KEYS.length;
        }
        String str3 = LPI0_KEYS[nextInt];
        String str4 = this.umid + hex(md5(str.getBytes("UTF-8")));
        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        SecretKeySpec secretKeySpec = new SecretKeySpec(str3.getBytes("UTF-8"), "AES");
        String[] strArr2 = LPI0_IVS;
        cipher.init(1, secretKeySpec, new IvParameterSpec(strArr2[nextInt].getBytes("UTF-8")));
        byte[] doFinal = cipher.doFinal(str4.getBytes("UTF-8"));
        this.lpi1Count++;
        this.lastLpi1Key = str3;
        /* ★ v5.0.28（3.2）：4.3.3 口径 —— ts%15 选表 + Base64.DEFAULT */
        String encodeToString = Base64.encodeToString(doFinal, 0);
        if (this.lpi1Count == 1 && this.log != null) {
            try {
                String verifyLpi0 = verifyLpi0(encodeToString, str3, strArr2[nextInt]);
                Log log = this.log;
                if (str4.equals(verifyLpi0)) {
                    str2 = "通过 ✅";
                } else {
                    str2 = "失败 ❌ " + verifyLpi0;
                }
                log.log("      [" + com.ledao.tester.Ledao.lpFieldName(this.ident.get("mobileModel"), str)
                        + "] 自检 " + str2 + "   " + doFinal.length + " 字节密文 → "
                        + encodeToString.length() + " 字符（key[" + nextInt + "]=ts%15；umid 与明文按用户要求不打）");
            } catch (Throwable unused) {
            }
        }
        return encodeToString;
    }

    /**
     * OSS 节点：优先用凭证里给的 endpoint / region，没给才退回杭州。
     * 写死节点是踩过的坑 —— 凭证发到别的区（oss-cn-beijing / oss-cn-shanghai）时，
     * 签名算的是杭州的 host，服务端直接 SignatureDoesNotMatch，表现就是「日志说上传了，其实没上去」。
     */
    public static String ossHost(JSONObject jSONObject) {
        String str = jSONObject == null ? "" : jSONObject.optString("endpoint", "").trim();
        if (str.length() == 0 && jSONObject != null) {
            str = jSONObject.optString("Endpoint", "").trim();
        }
        if (str.length() == 0 && jSONObject != null) {
            String region = jSONObject.optString("region", jSONObject.optString("Region", "")).trim();
            if (region.length() > 0) {
                str = region.startsWith("oss-") ? region : "oss-" + region;
                if (!str.endsWith(".aliyuncs.com")) {
                    str = str + ".aliyuncs.com";
                }
            }
        }
        if (str.length() == 0) {
            return "oss-cn-hangzhou.aliyuncs.com";
        }
        str = str.replace("https://", "").replace("http://", "").trim();
        while (str.endsWith("/")) {
            str = str.substring(0, str.length() - 1);
        }
        return str;
    }

    /** 把 OSS 的错误 XML 摘一小段进日志 —— 只报「403」等于什么都没说 */
    private void ossErrBody(HttpURLConnection httpURLConnection) {
        try {
            InputStream errorStream = httpURLConnection.getErrorStream();
            if (errorStream == null) {
                this.lastOssErr = "";
                return;
            }
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            byte[] bArr = new byte[2048];
            int total = 0;
            while (true) {
                int read = errorStream.read(bArr);
                if (read <= 0 || total >= 8192) {
                    break;
                }
                byteArrayOutputStream.write(bArr, 0, read);
                total += read;
            }
            errorStream.close();
            this.lastOssErr = trim(new String(byteArrayOutputStream.toByteArray(), "UTF-8")
                    .replace("\r", " ").replace("\n", " ").trim(), 600);
        } catch (Throwable th) {
            this.lastOssErr = "（错误体读不出来：" + String.valueOf(th) + "）";
        }
    }

    public String ossGetBack(JSONObject jSONObject, String str, byte[] bArr) {
        try {
            String optString = jSONObject.optString("bucket", "lptiyu-data");
            String string = jSONObject.getString("AccessKeyId");
            String string2 = jSONObject.getString("AccessKeySecret");
            String string3 = jSONObject.getString("SecurityToken");
            SimpleDateFormat simpleDateFormat = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US);
            simpleDateFormat.setTimeZone(TimeZone.getTimeZone("GMT"));
            String format = simpleDateFormat.format(new Date());
            String hmacSha1B64 = hmacSha1B64(string2, "GET\n\n\n" + format + "\nx-oss-security-token:" + string3 + "\n/" + optString + "/" + str);
            String uriEncodePath = uriEncodePath(str);
            StringBuilder sb = new StringBuilder("https://");
            sb.append(optString);
            sb.append('.').append(ossHost(jSONObject)).append('/');
            sb.append(uriEncodePath);
            HttpURLConnection httpURLConnection = (HttpURLConnection) new URL(sb.toString()).openConnection();
            httpURLConnection.setRequestMethod("GET");
            httpURLConnection.setConnectTimeout(20000);
            httpURLConnection.setReadTimeout(30000);
            httpURLConnection.setRequestProperty("Date", format);
            httpURLConnection.setRequestProperty("Authorization", "OSS " + string + ":" + hmacSha1B64);
            httpURLConnection.setRequestProperty("x-oss-security-token", string3);
            int responseCode = httpURLConnection.getResponseCode();
            if (responseCode != 200) {
                ossErrBody(httpURLConnection);
                httpURLConnection.disconnect();
                return "读回 HTTP " + responseCode + "（" + this.lastOssErr + "）（STS 常常只给写权限，这属正常，不代表上传失败）";
            }
            byte[] readAll = readAll(httpURLConnection.getInputStream());
            httpURLConnection.disconnect();
            if (readAll.length == bArr.length) {
                if (md5B64(readAll).equals(md5B64(bArr))) {
                    return "";
                }
                return "字节数一样（" + readAll.length + "）但 MD5 不同 —— 内容被改过";
            }
            return "读回来 " + readAll.length + " 字节，本地是 " + bArr.length + " 字节 —— OSS 上那份**不是**我们发的这份";
        } catch (Throwable th) {
            return "读回异常：" + String.valueOf(th);
        }
    }

    public int ossPut(JSONObject jSONObject, String str, byte[] bArr) {
        return ossPut(jSONObject, str, bArr, "application/octet-stream");
    }

    /**
     * ★ v5.0.49：OSS 上传带自动重试（与引擎 com.ledao.tester.Ledao 同一口径）。
     *
     * <p>旧代码异常一律返回 -1、上层只在 403 时重试；一次偶发的 TLS 握手超时
     * （2026-12-22 19:53 真机：SSL handshake timed out）就让上传直接失败。
     * 现在对 -1 / 5xx / 429 重试最多 4 次（间隔 0.8 / 1.6 / 3.2 s），
     * 连接+握手超时 15 s；4xx（403 等）照旧直接返回，交给 ossPutRetry 处理。
     */
    public int ossPut(JSONObject jSONObject, String str, byte[] bArr, String str2) {
        int attempts = 4;
        int code = -1;
        for (int i = 1; i <= attempts; i++) {
            code = ossPutOnce(jSONObject, str, bArr, str2);
            if (code == 200) {
                return 200;
            }
            if (code > 0 && code != 429 && code < 500) {
                return code;
            }
            if (i < attempts) {
                long waitMs = 800L * (1L << (i - 1));
                this.log.log("      ↻ OSS 上传失败（HTTP " + code + "），" + waitMs
                        + " ms 后重试（第 " + (i + 1) + "/" + attempts + " 次）");
                try {
                    Thread.sleep(waitMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        return code;
    }

    private int ossPutOnce(JSONObject jSONObject, String str, byte[] bArr, String str2) {
        HttpURLConnection httpURLConnection = null;
        try {
            String optString = jSONObject.optString("bucket", "lptiyu-data");
            String string = jSONObject.getString("AccessKeyId");
            String string2 = jSONObject.getString("AccessKeySecret");
            String string3 = jSONObject.getString("SecurityToken");
            SimpleDateFormat simpleDateFormat = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US);
            simpleDateFormat.setTimeZone(TimeZone.getTimeZone("GMT"));
            String format = simpleDateFormat.format(new Date());
            String md5B64 = md5B64(bArr);
            String hmacSha1B64 = hmacSha1B64(string2, "PUT\n" + md5B64 + "\n" + str2 + "\n" + format + "\nx-oss-security-token:" + string3 + "\n/" + optString + "/" + str);
            String uriEncodePath = uriEncodePath(str);
            StringBuilder sb = new StringBuilder("https://");
            sb.append(optString);
            sb.append('.').append(ossHost(jSONObject)).append('/');
            sb.append(uriEncodePath);
            httpURLConnection = (HttpURLConnection) new URL(sb.toString()).openConnection();
            httpURLConnection.setRequestMethod("PUT");
            httpURLConnection.setDoOutput(true);
            httpURLConnection.setUseCaches(false);
            httpURLConnection.setConnectTimeout(15000);
            httpURLConnection.setReadTimeout(40000);
            httpURLConnection.setRequestProperty("Connection", "close");
            httpURLConnection.setRequestProperty("Date", format);
            httpURLConnection.setRequestProperty("Content-Type", str2);
            httpURLConnection.setRequestProperty("Content-MD5", md5B64);
            httpURLConnection.setRequestProperty("Authorization", "OSS " + string + ":" + hmacSha1B64);
            httpURLConnection.setRequestProperty("x-oss-security-token", string3);
            httpURLConnection.setFixedLengthStreamingMode(bArr.length);
            OutputStream outputStream = httpURLConnection.getOutputStream();
            outputStream.write(bArr);
            outputStream.flush();
            outputStream.close();
            int responseCode = httpURLConnection.getResponseCode();
            if (responseCode == 200) {
                this.lastOssErr = "";
            } else {
                ossErrBody(httpURLConnection);
                this.log.log("      ✗ OSS PUT " + responseCode + " ← " + ossHost(jSONObject) + "：" + this.lastOssErr);
            }
            try {
                httpURLConnection.disconnect();
            } catch (Throwable ignore) {
            }
            httpURLConnection = null;
            return responseCode;
        } catch (Exception e) {
            this.lastOssErr = String.valueOf(e);
            this.log.log("      OSS 上传异常: " + String.valueOf(e));
            return -1;
        } finally {
            if (httpURLConnection != null) {
                try {
                    httpURLConnection.disconnect();
                } catch (Throwable ignore) {
                }
            }
        }
    }

    public int ossPutRetry(JSONObject jSONObject, String str, byte[] bArr, String str2) {
        int ossPut = ossPut(jSONObject, str, bArr, str2);
        if (ossPut != 403) {
            return ossPut;
        }
        long currentTimeMillis = (System.currentTimeMillis() - this.stsFetchedAt) / 1000;
        this.log.log("      ⚠ OSS 403（这份凭证已经用了 " + currentTimeMillis + " 秒）—— 重新取凭证再传一次");
        JSONObject fetchSts = fetchSts("403 重试");
        return fetchSts != null ? ossPut(fetchSts, str, bArr, str2) : ossPut;
    }

    public byte[] packSensor(JSONArray jSONArray, long j, long j2) throws Exception {
        String str;
        double d;
        Ledao ledao = this;
        JSONArray jSONArray2 = new JSONArray();
        int length = jSONArray.length();
        String str2 = "UTF-8";
        if (length < 2) {
            return "[]".getBytes("UTF-8");
        }
        int i = length - 1;
        double max = Math.max(1.0d, j2) / i;
        double[] dArr = new double[length];
        char c = 0;
        dArr[0] = bearing(jSONArray.getJSONObject(0), jSONArray.getJSONObject(1));
        int i2 = 1;
        while (i2 < length) {
            int i3 = i2 + 1;
            dArr[i2] = i3 < length ? bearing(jSONArray.getJSONObject(i2), jSONArray.getJSONObject(i3)) : dArr[i2 - 1];
            i2 = i3;
        }
        char c2 = 1;
        double d2 = ledao.lastCadence;
        if (d2 <= 40.0d) {
            d2 = 170.0d;
        }
        double max2 = Math.max(1.6d, Math.min(3.4d, d2 / 60.0d));
        double nextDouble = (ledao.rnd.nextDouble() * 0.1d) + 0.28d;
        double[] dArr2 = new double[][]{new double[]{1.13d, 5.12d, 7.89d}, new double[]{-4.2d, 5.85d, 0.98d}, new double[]{-2.8d, 2.46d, 8.35d}, new double[]{-0.14d, 0.08d, 9.5d}, new double[]{-0.33d, 0.37d, 9.52d}, new double[]{1.86d, -1.66d, 2.61d}, new double[]{1.78d, 4.71d, 8.13d}}[ledao.rnd.nextInt(7)];
        double d3 = dArr2[0];
        double d4 = dArr2[1];
        double d5 = dArr2[2];
        long j3 = j * 1000;
        double d6 = d3;
        long max3 = j3 + (Math.max(1L, j2) * 1000);
        double d7 = d4;
        double d8 = d5;
        double d9 = d8;
        long j4 = j3;
        double d10 = d6;
        double d11 = d7;
        while (j4 < max3) {
            long min = Math.min(j4 + SEN_WIN_MS, max3);
            long j5 = max3;
            double d12 = max2;
            double drift = ledao.drift(d10, dArr2[c], 0.25d);
            Ledao ledao2 = this;
            d11 = ledao2.drift(d11, dArr2[c2], 0.25d);
            d8 = ledao2.drift(d8, dArr2[2], 0.25d);
            String str3 = "o";
            double optDouble = jSONArray.getJSONObject(0).optDouble("o", 0.0d);
            double d13 = max;
            double optDouble2 = jSONArray.getJSONObject(0).optDouble("a", 0.0d);
            double d14 = optDouble;
            String str4 = "a";
            long j6 = j4;
            int i4 = 0;
            c = 0;
            while (j6 <= min) {
                JSONArray jSONArray3 = jSONArray2;
                String str5 = str2;
                double d15 = (j6 - j3) / 1000.0d;
                long j7 = j6;
                int min2 = (int) Math.min(i, Math.round(d15 / d13));
                JSONObject jSONObject = jSONArray.getJSONObject(min2);
                if (i4 >= 30) {
                    d14 = jSONObject.optDouble(str3, d14);
                    str = str4;
                    optDouble2 = jSONObject.optDouble(str, optDouble2);
                    i4 = 0;
                } else {
                    str = str4;
                }
                i4++;
                String str6 = str3;
                double d16 = d14;
                double max4 = Math.max(0.0d, jSONObject.optDouble("s", 2.5d));
                if (min2 <= 0 || min2 >= i) {
                    d = 0.0d;
                } else {
                    double d17 = dArr[min2] - dArr[min2 - 1];
                    while (d17 > 180.0d) {
                        d17 -= 360.0d;
                    }
                    while (d17 < -180.0d) {
                        d17 += 360.0d;
                    }
                    d = d17 / d13;
                }
                double min3 = Math.min(1.0d, max4 / 4.2d);
                double d18 = d12 * 6.283185307179586d * d15;
                double sin = (d6 * 0.2d) + ((drift + (3.2d * min3 * Math.sin(d18)) + (Math.sin(6.283185307179586d * nextDouble * d15) * 0.5d) + (ledao2.rnd.nextGaussian() * 0.35d)) * 0.8d);
                d7 = (d7 * 0.2d) + ((d11 + (2.9d * min3 * Math.sin(d18 + 1.9d)) + (ledao2.rnd.nextGaussian() * 0.35d)) * 0.8d);
                d9 = (d9 * 0.2d) + ((d8 + (2.6d * min3 * Math.sin(d18 + 0.6d)) + (d * 0.32d) + (ledao2.rnd.nextGaussian() * 0.6d)) * 0.8d);
                double d19 = (min3 * 0.45d) + 0.2d;
                double sin2 = (0.85d * d19 * Math.sin(d18 + 1.2d)) + (ledao2.rnd.nextGaussian() * 0.11d);
                double sin3 = (0.72d * d19 * Math.sin(d18 + 2.4d)) + (ledao2.rnd.nextGaussian() * 0.11d);
                double sin4 = (d19 * 0.65d * Math.sin(d18)) + (ledao2.rnd.nextGaussian() * 0.1d);
                JSONObject jSONObject2 = new JSONObject();
                jSONObject2.put("n", String.format(Locale.US, "%.6f", Double.valueOf(d16)));
                jSONObject2.put(str, String.format(Locale.US, "%.6f", Double.valueOf(optDouble2)));
                jSONObject2.put("t", j7);
                jSONObject2.put("ax", String.format(Locale.US, "%.2f", Double.valueOf(soft(sin2, -4.46d, 7.96d))));
                jSONObject2.put("ay", String.format(Locale.US, "%.2f", Double.valueOf(soft(sin3, -5.86d, 5.76d))));
                jSONObject2.put("az", String.format(Locale.US, "%.2f", Double.valueOf(soft(sin4, -4.72d, 3.64d))));
                jSONObject2.put("gx", String.format(Locale.US, "%.2f", Double.valueOf(soft(sin, -24.08d, 10.6d))));
                jSONObject2.put("gy", String.format(Locale.US, "%.2f", Double.valueOf(soft(d7, -18.97d, 26.31d))));
                jSONObject2.put("gz", String.format(Locale.US, "%.2f", Double.valueOf(soft(d9, -23.46d, 17.26d))));
                jSONArray3.put(jSONObject2);
                str3 = str6;
                str4 = str;
                j6 = sampleGapMs() + j7;
                jSONArray2 = jSONArray3;
                str2 = str5;
                d14 = d16;
                d6 = sin;
                ledao2 = this;
            }
            j4 += SEN_PERIOD_MS;
            max3 = j5;
            max2 = d12;
            d10 = drift;
            max = d13;
            c2 = 1;
            ledao = this;
        }
        return jSONArray2.toString().getBytes(str2);
    }

    /**
     * 抓到的键名清洗。
     *
     * 为什么要它：官方有些通道回的是 HTML 转义过的串，`&` 变成了 `&amp;`，
     * 我们按 `&` 拆参数时第二个键起就变成 `amp;uid` / `amp;mobileDeviceId` ——
     * 值是对的、键名是坏的。后果很实际：`ident` 里查 `mobileDeviceId` 查不到，
     * 跑步那一步会一直喊「身份里缺设备号」，用户以为「令牌没抓到」。
     * 这里把 `amp;` / `&` 前缀剥干净。
     */
    static String cleanIdentKey(String k) {
        if (k == null) {
            return "";
        }
        String s = k.trim();
        while (true) {
            if (s.startsWith("amp;")) {
                s = s.substring(4);
            } else if (s.startsWith("&amp;")) {
                s = s.substring(5);
            } else if (s.startsWith("&")) {
                s = s.substring(1);
            } else {
                break;
            }
            s = s.trim();
        }
        return s.replace("&amp;", "").trim();
    }

    /** 这个键算不算身份字段（跟 ID_KEYS 同一张表） */
    public static boolean isIdentKey(String k) {
        if (k == null || k.length() == 0) {
            return false;
        }
        for (String key : ID_KEYS) {
            if (key.equals(k)) {
                return true;
            }
        }
        return false;
    }

    /** 只留身份字段：键名清洗 + 按 ID_KEYS 顺序重排 + 去重（值取长的那个） */
    public static String sanitizeIdent(String q) {
        if (q == null || q.length() == 0) {
            return "";
        }
        TreeMap<String, String> m = new TreeMap<String, String>();
        for (String part : q.split("[&\n\r,]")) {
            int i = part.indexOf('=');
            if (i <= 0) {
                continue;
            }
            String k = cleanIdentKey(part.substring(0, i).replace("\"", ""));
            String v = part.substring(i + 1).replace("\"", "").trim();
            if (k.length() == 0 || v.length() == 0 || !isIdentKey(k)) {
                continue;
            }
            String old = m.get(k);
            if (old == null || old.length() < v.length()) {
                m.put(k, v);
            }
        }
        StringBuilder sb = new StringBuilder();
        for (String k : ID_KEYS) {
            String v = m.get(k);
            if (v == null || v.length() == 0) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append('&');
            }
            sb.append(k).append('=').append(v);
        }
        return sb.toString();
    }

    /** 身份字段清单（只报有没有、多少位，不报值）—— 界面上用它一眼看清「到底抓到没抓到」 */
    public static String identChecklist(String q) {
        String s = sanitizeIdent(q);
        TreeMap<String, String> m = new TreeMap<String, String>();
        for (String part : s.split("&")) {
            int i = part.indexOf('=');
            if (i > 0) {
                m.put(part.substring(0, i), part.substring(i + 1));
            }
        }
        StringBuilder sb = new StringBuilder();
        sb.append("uid ").append(m.containsKey("uid") ? "✅" : "✗");
        String tok = m.get("token");
        sb.append(" · token ").append(tok == null ? "✗" : ("✅(" + tok.length() + "位)"));
        sb.append(" · 设备号 ").append(m.containsKey("mobileDeviceId") ? "✅" : "✗");
        String school = m.get("school_id");
        sb.append(" · 学校 ").append(school == null ? "✗" : school);
        sb.append(" · 学号 ").append(m.containsKey("student_num") ? "✅" : "✗");
        sb.append(" · 续期令牌 ").append(m.containsKey("refresh_token") ? "✅" : "✗");
        return sb.toString();
    }

    public int parseIdentity(String str) {
        if (str == null) {
            return 0;
        }
        String trim = str.replace("\ufeff", "").trim();
        int i = 0;
        for (String str2 : trim.split("[&\\n\\r,]")) {
            int indexOf = str2.indexOf(61);
            if (indexOf < 0) {
                indexOf = str2.indexOf(58);
            }
            if (indexOf > 0) {
                String trim2 = cleanIdentKey(str2.substring(0, indexOf).replace("\"", "").replace("{", "").trim());
                String trim3 = str2.substring(indexOf + 1).replace("\"", "").replace("}", "").trim();
                if (trim3.length() != 0) {
                    String[] strArr = ID_KEYS;
                    int length = strArr.length;
                    /* 反编译时这里丢了一个 else break：键名不在 ID_KEYS 里时 i2 越界、while(true) 空转 100% CPU，
                       整条「拉本校规则」的线程就卡死在这一行（真机上见 term-stats 线程跑满一个核）。 */
                    for (int i2 = 0; i2 < length; i2++) {
                        String str3 = strArr[i2];
                        if (str3.equals(trim2)) {
                            this.ident.put(str3, trim3);
                            i++;
                            break;
                        }
                    }
                }
            }
        }
        if (i == 0) {
            try {
                JSONObject jSONObject = new JSONObject(trim);
                for (String str4 : ID_KEYS) {
                    if (jSONObject.has(str4)) {
                        this.ident.put(str4, jSONObject.getString(str4));
                        i++;
                    }
                }
            } catch (Exception unused) {
            }
        }
        if (!this.ident.containsKey("token")) {
            Matcher matcher = Pattern.compile("token[\"']?\\s*[:=]\\s*[\"']?([0-9A-Fa-f]{16,})").matcher(trim);
            if (matcher.find()) {
                this.ident.put("token", matcher.group(1));
                i++;
            }
        }
        if (!this.ident.containsKey("uid")) {
            Matcher matcher2 = Pattern.compile("uid[\"']?\\s*[:=]\\s*[\"']?(\\d+)").matcher(trim);
            if (matcher2.find()) {
                this.ident.put("uid", matcher2.group(1));
                i++;
            }
        }
        if (this.ident.containsKey("access_token") && !this.ident.containsKey("token")) {
            TreeMap<String, String> treeMap = this.ident;
            treeMap.put("token", treeMap.get("access_token"));
        }
        if (this.ident.containsKey("token") && !this.ident.containsKey("access_token")) {
            TreeMap<String, String> treeMap2 = this.ident;
            treeMap2.put("access_token", treeMap2.get("token"));
        }
        /* ★ v5.0.27：没抓到本体版本号时，直接从已安装的步道乐跑 APK 读取（默认 229/4.2.9 只作最后兜底） */
        try {
            String vNow = this.ident.get("version");
            String vnNow = this.ident.get("version_name");
            if (vNow == null || vNow.length() == 0 || "229".equals(vNow)
                    || vnNow == null || vnNow.length() == 0 || "4.2.9".equals(vnNow)) {
                android.content.Context c = AppCtx.get();
                if (c != null) {
                    android.content.pm.PackageInfo pi = c.getPackageManager()
                            .getPackageInfo("com.lptiyu.tanke", 0);
                    String vc = String.valueOf(pi.getLongVersionCode());
                    String vnm = pi.versionName == null ? "" : pi.versionName.trim();
                    if (vc.length() > 0 && !"0".equals(vc)) {
                        this.ident.put("version", vc);
                    }
                    if (vnm.length() > 0) {
                        this.ident.put("version_name", vnm);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return i;
    }

    public String perStep(long j, double d) {
        double max = Math.max(1.0d, j);
        double d2 = d / max;
        double clamp = clamp((d2 > 0.49d ? d2 < 1.2d ? 1.01d + (((d2 - 0.49d) * 0.18999999999999995d) / 0.71d) : d2 < 3.34d ? (((d2 - 1.2d) * 0.1200000000000001d) / 2.1399999999999997d) + 1.2d : 1.32d : 1.01d) * this.strideScale, 1.0d, 1.55d);
        this.lastStride = clamp;
        int max2 = Math.max(50, (int) Math.round(d / clamp));
        int max3 = Math.max(1, (int) Math.ceil(max / 60.0d));
        double d3 = (max2 / max) * 60.0d;
        this.lastCadence = d3;
        int round = (int) Math.round(d3 * Math.max(0.1d, Math.min(1.0d, max - ((max3 - 1) * 60.0d)) / 60.0d));
        if (max3 == 1) {
            round = max2;
        }
        StringBuilder sb = new StringBuilder("{\"interval\":60,\"list\":[");
        sb.append(round);
        int i = max2 - round;
        int i2 = 1;
        while (true) {
            int i3 = 0;
            if (i2 >= max3) {
                break;
            }
            int i4 = max3 - i2;
            int round2 = i4 == 1 ? i : (int) Math.round((i / i4) * ((this.rnd.nextDouble() * 0.24d) + 0.88d));
            if (round2 >= 0) {
                i3 = round2;
            }
            sb.append(',');
            sb.append(i3);
            i -= i3;
            i2++;
        }
        if (i != 0) {
            sb.append(',');
            sb.append(Math.max(0, i));
        }
        sb.append("]}");
        this.lastStepTotal = max2;
        return sb.toString();
    }

    public void resetFaceState() {
        this.lastFaceId = "";
        this.lastFaceStatus = -1;
        this.lastFaceInfo = "";
        this.faceVerifyId = "0";
        this.faceMiddleDone = false;
        this.log.log("      [人脸] 已清空本机缓存的核验凭据（换/删照片后必须清）");
    }

    public void resetNetLog() {
        try {
            File file = new File(new File(FILES_DIR), "netlog.txt");
            if (!file.exists() || file.delete()) {
                return;
            }
            new FileOutputStream(file, false).close();
        } catch (Throwable unused) {
        }
    }

    /*  JADX ERROR: JadxRuntimeException in pass: SimplifyVisitor
        jadx.core.utils.exceptions.JadxRuntimeException: Can't remove SSA var: r3v138 ??, still in use, count: 1, list:
          (r3v138 ??) from MOVE (r3v227 com.ledao.univ.Ledao$Result) = (r3v138 ??) A[SYNTHETIC]
        	at jadx.core.utils.InsnRemover.removeSsaVar(InsnRemover.java:162)
        	at jadx.core.utils.InsnRemover.unbindResult(InsnRemover.java:127)
        	at jadx.core.utils.InsnRemover.unbindInsn(InsnRemover.java:91)
        	at jadx.core.dex.visitors.SimplifyVisitor.simplifyIf(SimplifyVisitor.java:280)
        	at jadx.core.dex.visitors.SimplifyVisitor.simplifyInsn(SimplifyVisitor.java:138)
        	at jadx.core.dex.visitors.SimplifyVisitor.simplifyBlock(SimplifyVisitor.java:86)
        	at jadx.core.dex.visitors.SimplifyVisitor.visit(SimplifyVisitor.java:71)
        */
    /* JADX WARN: Can't wrap try/catch for region: R(26:92|(1:94)|95|(1:1298)(1:99)|100|101|102|103|(1:105)(1:1295)|106|(1:108)|109|(13:116|117|(1:119)(1:1293)|120|(2:122|(7:125|126|(7:131|132|133|134|135|137|130)|128|129|130|123))|141|142|(1:144)|145|146|(2:148|(10:150|(1:152)|153|(1:155)(1:1289)|156|(1:158)(1:1288)|159|(1:161)(1:1287)|162|163))|1290|163)|1294|117|(0)(0)|120|(0)|141|142|(0)|145|146|(0)|1290|163) */
    /* JADX WARN: Can't wrap try/catch for region: R(67:42|(1:44)(1:1323)|45|(3:47|(5:50|51|(4:53|54|55|57)(1:60)|58|48)|61)|62|63|64|(7:1310|1311|(2:1313|1314)(1:1320)|1315|1316|1317|1318)(1:66)|67|(3:69|(2:72|70)|73)|74|(1:76)(1:1309)|77|(2:78|79)|80|(7:81|82|(1:84)(1:1304)|85|86|87|88)|89|90|(26:92|(1:94)|95|(1:1298)(1:99)|100|101|102|103|(1:105)(1:1295)|106|(1:108)|109|(13:116|117|(1:119)(1:1293)|120|(2:122|(7:125|126|(7:131|132|133|134|135|137|130)|128|129|130|123))|141|142|(1:144)|145|146|(2:148|(10:150|(1:152)|153|(1:155)(1:1289)|156|(1:158)(1:1288)|159|(1:161)(1:1287)|162|163))|1290|163)|1294|117|(0)(0)|120|(0)|141|142|(0)|145|146|(0)|1290|163)(1:1299)|164|(1:1286)(10:168|169|(3:173|(4:176|(2:178|179)(3:181|182|(2:184|185)(1:1281))|180|174)|1282)|1284|186|187|(1:189)(1:1280)|190|(1:192)(1:1279)|193)|194|(2:197|195)|198|199|(1:201)|202|(3:1197|1198|(42:1200|1201|(1:1275)(5:1205|1206|1207|1208|(2:1265|1266)(64:1212|1213|1214|1215|1216|1217|1218|1219|1220|1221|1222|1223|1224|1225|1226|1227|1228|1229|1230|1231|1232|1233|1234|1235|1236|1237|1238|1239|206|(1:1196)(4:211|(1:213)|214|215)|216|(6:218|(3:221|222|219)|223|224|225|226)(1:1195)|227|228|229|230|231|232|(1:234)(1:1187)|235|(1:237)|239|(1:241)(1:1186)|242|243|244|(16:249|250|251|252|(1:1182)(2:260|(1:1181)(12:264|(2:266|(3:268|(12:270|(1:272)|276|(1:278)|(1:280)|(2:282|(6:284|285|(1:287)|(1:289)(1:1175)|290|(15:292|(1:294)(1:1172)|295|(1:297)(1:1171)|298|(5:300|(1:302)(1:1169)|303|(1:305)(1:1168)|306)(1:1170)|(1:1167)(2:312|(1:314)(1:1166))|315|(6:320|321|322|(6:327|328|329|(4:1150|1151|1152|1153)(69:331|(1:333)(1:1149)|334|335|336|337|338|(2:1144|(1:1146))(1:342)|343|344|345|346|(1:348)|349|(9:351|352|(1:354)(1:1140)|355|356|357|358|359|(4:361|362|(1:364)(1:368)|365)(3:369|(1:371)(1:1134)|372))(1:1141)|373|374|375|(6:378|379|(3:381|382|383)(1:1048)|384|385|376)|1052|1053|1054|1055|1056|1057|1058|1059|1060|1061|1062|1063|1064|1065|1066|1067|1068|(6:1102|1103|1104|1105|1106|1107)(16:1071|1072|(1:1074)|1075|(1:1077)(1:1099)|1078|1079|1080|1081|1082|1083|1084|1085|1086|1087|1088)|1089|392|(3:394|395|(46:397|398|399|400|401|(3:403|404|405)(1:1036)|406|407|408|(1:410)(1:1032)|(2:412|(34:414|(1:1030)(3:422|(3:426|(1:428)(1:430)|429)|431)|432|(4:434|435|(1:437)|438)(1:1029)|439|(2:1025|1026)|441|442|443|(1:445)(1:1024)|446|447|(9:450|451|(6:454|(1:456)(2:460|(1:462)(5:463|(1:465)|466|467|459))|457|458|459|452)|468|469|(4:472|(2:481|482)|476|470)|483|484|448)|485|486|487|(2:489|(17:493|494|(2:(1:(3:498|499|500)(17:502|(1:504)(1:532)|505|506|(1:508)|509|(1:511)|512|(1:514)(1:531)|515|(1:517)|518|(1:520)(2:527|(1:529)(1:530))|521|(1:523)(1:526)|524|525))(16:533|(3:537|499|500)|506|(0)|509|(0)|512|(0)(0)|515|(0)|518|(0)(0)|521|(0)(0)|524|525)|501)|538|539|540|(4:543|(2:545|546)(1:548)|547|541)|549|550|(4:552|553|554|(3:556|557|(4:1009|1010|1011|1012)(22:559|560|(6:562|(6:565|(1:567)|568|(2:570|571)(2:573|574)|572|563)|575|576|(1:578)(1:580)|579)|581|(1:1005)(7:589|590|591|592|593|594|595)|(1:999)(11:599|(1:601)(1:998)|602|(4:604|(1:606)(1:611)|607|608)|612|613|(1:615)(1:995)|616|617|(1:619)|620)|621|622|623|624|625|626|627|628|629|630|631|632|633|(4:635|(2:640|641)|985|641)(1:986)|642|(2:983|984)(5:644|(1:646)|647|(4:649|(1:651)(1:981)|652|(2:654|(1:656)(1:979))(1:980))(1:982)|(2:659|660)(1:658)))))(1:1022)|1014|(1:1016)(1:1021)|1017|(1:1019)|1020|557|(0)(0)))|1023|494|(0)|538|539|540|(1:541)|549|550|(0)(0)|1014|(0)(0)|1017|(0)|1020|557|(0)(0)))|1031|(1:416)|1030|432|(0)(0)|439|(0)|441|442|443|(0)(0)|446|447|(1:448)|485|486|487|(0)|1023|494|(0)|538|539|540|(1:541)|549|550|(0)(0)|1014|(0)(0)|1017|(0)|1020|557|(0)(0))(1:1039))|1044|1040|661|(1:663)|664|(8:667|(1:669)|670|(1:672)|673|(2:675|676)(2:678|679)|677|665)|680|681|(1:683)(1:978)|684|(14:689|690|(11:692|(2:694|(1:696)(1:970))(1:971)|697|(4:700|(2:702|703)(1:705)|704|698)|706|707|(1:709)(1:969)|710|(4:712|(4:715|(3:738|739|740)(7:717|718|(1:720)(1:737)|721|(1:723)|724|(3:734|735|736)(3:726|727|(3:729|730|731)(1:733)))|732|713)|741|(4:743|(1:745)(1:749)|746|(1:748)))|750|(1:752))(1:972)|753|(1:755)(1:968)|756|(2:965|(1:967))(1:760)|761|(4:764|(2:766|767)(2:769|770)|768|762)|771|772|(1:774)(20:777|(1:779)(1:964)|780|(1:782)(1:963)|783|(1:785)(1:962)|786|(1:788)(1:961)|789|790|791|792|(3:794|(1:800)(1:798)|799)|801|802|(1:804)|805|(1:954)(4:808|809|810|811)|812|(1:814)(2:815|(1:817)(2:818|(1:820)(4:821|(1:823)|824|(1:826)(7:827|828|829|830|831|832|(2:834|835)(25:836|837|838|839|(4:843|844|840|841)|845|846|(1:848)(1:941)|849|(1:851)(1:940)|852|(1:854)|855|(1:857)(1:939)|858|(1:860)(1:938)|861|(1:863)(1:937)|864|(1:866)(1:936)|867|868|869|870|(18:872|(1:874)(1:932)|875|(1:877)(1:931)|878|(1:880)(1:930)|881|(1:883)(1:929)|884|(1:886)(1:928)|887|(3:889|(1:891)(1:893)|892)|894|(1:898)|899|(1:901)(1:927)|902|(2:904|(2:924|925)(8:907|(1:909)(1:923)|910|(1:912)(1:922)|913|(1:915)|916|(2:918|919)(2:920|921)))(1:926))(2:933|934)))))))|775|776)|973|(1:975)(1:977)|976|690|(0)(0)|753|(0)(0)|756|(1:758)|965|(0)|761|(1:762)|771|772|(0)(0)|775|776)|366|367)|1162|1163)|1165|321|322|(7:324|327|328|329|(0)(0)|366|367)|1162|1163)(1:1173)))(1:1177)|1176|285|(0)|(0)(0)|290|(0)(0))(1:1178)|(1:274)))(1:1180)|1179|(0)|(0)|(0)(0)|1176|285|(0)|(0)(0)|290|(0)(0)))|1174|(1:308)|1167|315|(7:317|320|321|322|(0)|1162|1163)|1165|321|322|(0)|1162|1163)|1184|250|251|252|(0)|1182|1174|(0)|1167|315|(0)|1165|321|322|(0)|1162|1163))|1267|205|206|(0)|1196|216|(0)(0)|227|228|229|230|231|232|(0)(0)|235|(0)|239|(0)(0)|242|243|244|(18:246|249|250|251|252|(0)|1182|1174|(0)|1167|315|(0)|1165|321|322|(0)|1162|1163)|1184|250|251|252|(0)|1182|1174|(0)|1167|315|(0)|1165|321|322|(0)|1162|1163))|204|205|206|(0)|1196|216|(0)(0)|227|228|229|230|231|232|(0)(0)|235|(0)|239|(0)(0)|242|243|244|(0)|1184|250|251|252|(0)|1182|1174|(0)|1167|315|(0)|1165|321|322|(0)|1162|1163) */
    /* JADX WARN: Multi-variable type inference failed */
    /* JADX WARN: Removed duplicated region for block: B:1009:0x1859 A[SYNTHETIC] */
    /* JADX WARN: Removed duplicated region for block: B:1016:0x17f9  */
    /* JADX WARN: Removed duplicated region for block: B:1019:0x1805 A[Catch: Exception -> 0x140f, TRY_ENTER, TRY_LEAVE, TryCatch #10 {Exception -> 0x140f, blocks: (B:405:0x140a, B:412:0x142a, B:414:0x143d, B:416:0x1444, B:418:0x144f, B:420:0x1457, B:422:0x1464, B:428:0x147c, B:431:0x1483, B:432:0x14aa, B:434:0x14b4, B:445:0x14ed, B:451:0x1511, B:452:0x1518, B:454:0x151e, B:459:0x15ad, B:460:0x1537, B:463:0x1556, B:465:0x15a3, B:466:0x15a8, B:470:0x15c4, B:472:0x15ca, B:477:0x15d7, B:481:0x15e8, B:518:0x16a8, B:521:0x16d0, B:523:0x1706, B:524:0x1713, B:527:0x16c3, B:543:0x175f, B:545:0x176b, B:547:0x1770, B:553:0x1786, B:1019:0x1805), top: B:404:0x140a }] */
    /* JADX WARN: Removed duplicated region for block: B:1021:0x17fb A[Catch: Exception -> 0x1cdf, TryCatch #6 {Exception -> 0x1cdf, blocks: (B:400:0x13e7, B:407:0x141f, B:442:0x14e7, B:446:0x14f2, B:487:0x161e, B:540:0x1750, B:541:0x1759, B:550:0x1776, B:557:0x1855, B:1010:0x1859, B:1014:0x179b, B:1017:0x17ff, B:1020:0x1833, B:1021:0x17fb), top: B:399:0x13e7 }] */
    /* JADX WARN: Removed duplicated region for block: B:1022:0x179a  */
    /* JADX WARN: Removed duplicated region for block: B:1024:0x14f0  */
    /* JADX WARN: Removed duplicated region for block: B:1025:0x14dc A[EXC_TOP_SPLITTER, SYNTHETIC] */
    /* JADX WARN: Removed duplicated region for block: B:1029:0x14ce  */
    /* JADX WARN: Removed duplicated region for block: B:1150:0x0f84 A[EXC_TOP_SPLITTER, SYNTHETIC] */
    /* JADX WARN: Removed duplicated region for block: B:1173:0x0ea5 A[Catch: Exception -> 0x2c61, TryCatch #9 {Exception -> 0x2c61, blocks: (B:1318:0x0342, B:67:0x03ab, B:69:0x03b2, B:70:0x03b9, B:72:0x03c3, B:74:0x03e1, B:77:0x03ef, B:80:0x0419, B:89:0x04a4, B:92:0x04ae, B:94:0x04bc, B:95:0x04be, B:97:0x04ca, B:99:0x04d0, B:100:0x04f9, B:103:0x0556, B:105:0x055e, B:106:0x0567, B:108:0x0578, B:109:0x058e, B:111:0x05dc, B:113:0x05e8, B:117:0x05f8, B:119:0x0602, B:120:0x060e, B:123:0x061e, B:125:0x0624, B:146:0x066a, B:148:0x06d4, B:150:0x0702, B:152:0x071c, B:153:0x071e, B:156:0x074f, B:158:0x0753, B:159:0x0773, B:162:0x077c, B:164:0x07cc, B:166:0x07d5, B:187:0x0811, B:189:0x0818, B:190:0x0831, B:193:0x0866, B:194:0x0889, B:195:0x0896, B:197:0x089c, B:199:0x08ac, B:201:0x08b2, B:202:0x08be, B:206:0x0aca, B:211:0x0ad9, B:213:0x0ae5, B:216:0x0b35, B:218:0x0b3c, B:219:0x0b4a, B:221:0x0b50, B:227:0x0b81, B:239:0x0c15, B:242:0x0c2a, B:252:0x0c75, B:256:0x0c9b, B:258:0x0ca1, B:260:0x0ca7, B:264:0x0cc7, B:266:0x0cd9, B:268:0x0ce1, B:270:0x0ce7, B:274:0x0cf2, B:278:0x0cff, B:280:0x0d05, B:282:0x0d0a, B:285:0x0d20, B:287:0x0d29, B:289:0x0d2d, B:290:0x0d3a, B:292:0x0d5c, B:295:0x0d87, B:298:0x0dd7, B:300:0x0dfa, B:302:0x0e20, B:303:0x0e5c, B:305:0x0e76, B:306:0x0e8b, B:308:0x0f00, B:312:0x0f08, B:314:0x0f1c, B:317:0x0f45, B:324:0x0f6f, B:327:0x0f79, B:1165:0x0f52, B:1166:0x0f37, B:1173:0x0ea5, B:1176:0x0d15, B:1181:0x0ec6, B:1189:0x0bfb, B:1248:0x0a9e, B:1302:0x048a, B:1309:0x03eb), top: B:1317:0x0342 }] */
    /* JADX WARN: Removed duplicated region for block: B:1175:0x0d37  */
    /* JADX WARN: Removed duplicated region for block: B:1177:0x0d13  */
    /* JADX WARN: Removed duplicated region for block: B:1186:0x0c28  */
    /* JADX WARN: Removed duplicated region for block: B:1187:0x0bd3  */
    /* JADX WARN: Removed duplicated region for block: B:1195:0x0b7f  */
    /* JADX WARN: Removed duplicated region for block: B:1197:0x090e A[EXC_TOP_SPLITTER, SYNTHETIC] */
    /* JADX WARN: Removed duplicated region for block: B:119:0x0602 A[Catch: Exception -> 0x2c61, TryCatch #9 {Exception -> 0x2c61, blocks: (B:1318:0x0342, B:67:0x03ab, B:69:0x03b2, B:70:0x03b9, B:72:0x03c3, B:74:0x03e1, B:77:0x03ef, B:80:0x0419, B:89:0x04a4, B:92:0x04ae, B:94:0x04bc, B:95:0x04be, B:97:0x04ca, B:99:0x04d0, B:100:0x04f9, B:103:0x0556, B:105:0x055e, B:106:0x0567, B:108:0x0578, B:109:0x058e, B:111:0x05dc, B:113:0x05e8, B:117:0x05f8, B:119:0x0602, B:120:0x060e, B:123:0x061e, B:125:0x0624, B:146:0x066a, B:148:0x06d4, B:150:0x0702, B:152:0x071c, B:153:0x071e, B:156:0x074f, B:158:0x0753, B:159:0x0773, B:162:0x077c, B:164:0x07cc, B:166:0x07d5, B:187:0x0811, B:189:0x0818, B:190:0x0831, B:193:0x0866, B:194:0x0889, B:195:0x0896, B:197:0x089c, B:199:0x08ac, B:201:0x08b2, B:202:0x08be, B:206:0x0aca, B:211:0x0ad9, B:213:0x0ae5, B:216:0x0b35, B:218:0x0b3c, B:219:0x0b4a, B:221:0x0b50, B:227:0x0b81, B:239:0x0c15, B:242:0x0c2a, B:252:0x0c75, B:256:0x0c9b, B:258:0x0ca1, B:260:0x0ca7, B:264:0x0cc7, B:266:0x0cd9, B:268:0x0ce1, B:270:0x0ce7, B:274:0x0cf2, B:278:0x0cff, B:280:0x0d05, B:282:0x0d0a, B:285:0x0d20, B:287:0x0d29, B:289:0x0d2d, B:290:0x0d3a, B:292:0x0d5c, B:295:0x0d87, B:298:0x0dd7, B:300:0x0dfa, B:302:0x0e20, B:303:0x0e5c, B:305:0x0e76, B:306:0x0e8b, B:308:0x0f00, B:312:0x0f08, B:314:0x0f1c, B:317:0x0f45, B:324:0x0f6f, B:327:0x0f79, B:1165:0x0f52, B:1166:0x0f37, B:1173:0x0ea5, B:1176:0x0d15, B:1181:0x0ec6, B:1189:0x0bfb, B:1248:0x0a9e, B:1302:0x048a, B:1309:0x03eb), top: B:1317:0x0342 }] */
    /* JADX WARN: Removed duplicated region for block: B:122:0x061d  */
    /* JADX WARN: Removed duplicated region for block: B:1293:0x060d  */
    /* JADX WARN: Removed duplicated region for block: B:1299:0x07b9  */
    /* JADX WARN: Removed duplicated region for block: B:144:0x0660 A[Catch: all -> 0x066a, TryCatch #27 {all -> 0x066a, blocks: (B:142:0x065c, B:144:0x0660, B:145:0x0665), top: B:141:0x065c }] */
    /* JADX WARN: Removed duplicated region for block: B:148:0x06d4 A[Catch: Exception -> 0x2c61, TryCatch #9 {Exception -> 0x2c61, blocks: (B:1318:0x0342, B:67:0x03ab, B:69:0x03b2, B:70:0x03b9, B:72:0x03c3, B:74:0x03e1, B:77:0x03ef, B:80:0x0419, B:89:0x04a4, B:92:0x04ae, B:94:0x04bc, B:95:0x04be, B:97:0x04ca, B:99:0x04d0, B:100:0x04f9, B:103:0x0556, B:105:0x055e, B:106:0x0567, B:108:0x0578, B:109:0x058e, B:111:0x05dc, B:113:0x05e8, B:117:0x05f8, B:119:0x0602, B:120:0x060e, B:123:0x061e, B:125:0x0624, B:146:0x066a, B:148:0x06d4, B:150:0x0702, B:152:0x071c, B:153:0x071e, B:156:0x074f, B:158:0x0753, B:159:0x0773, B:162:0x077c, B:164:0x07cc, B:166:0x07d5, B:187:0x0811, B:189:0x0818, B:190:0x0831, B:193:0x0866, B:194:0x0889, B:195:0x0896, B:197:0x089c, B:199:0x08ac, B:201:0x08b2, B:202:0x08be, B:206:0x0aca, B:211:0x0ad9, B:213:0x0ae5, B:216:0x0b35, B:218:0x0b3c, B:219:0x0b4a, B:221:0x0b50, B:227:0x0b81, B:239:0x0c15, B:242:0x0c2a, B:252:0x0c75, B:256:0x0c9b, B:258:0x0ca1, B:260:0x0ca7, B:264:0x0cc7, B:266:0x0cd9, B:268:0x0ce1, B:270:0x0ce7, B:274:0x0cf2, B:278:0x0cff, B:280:0x0d05, B:282:0x0d0a, B:285:0x0d20, B:287:0x0d29, B:289:0x0d2d, B:290:0x0d3a, B:292:0x0d5c, B:295:0x0d87, B:298:0x0dd7, B:300:0x0dfa, B:302:0x0e20, B:303:0x0e5c, B:305:0x0e76, B:306:0x0e8b, B:308:0x0f00, B:312:0x0f08, B:314:0x0f1c, B:317:0x0f45, B:324:0x0f6f, B:327:0x0f79, B:1165:0x0f52, B:1166:0x0f37, B:1173:0x0ea5, B:1176:0x0d15, B:1181:0x0ec6, B:1189:0x0bfb, B:1248:0x0a9e, B:1302:0x048a, B:1309:0x03eb), top: B:1317:0x0342 }] */
    /* JADX WARN: Removed duplicated region for block: B:197:0x089c A[Catch: Exception -> 0x2c61, LOOP:5: B:195:0x0896->B:197:0x089c, LOOP_END, TryCatch #9 {Exception -> 0x2c61, blocks: (B:1318:0x0342, B:67:0x03ab, B:69:0x03b2, B:70:0x03b9, B:72:0x03c3, B:74:0x03e1, B:77:0x03ef, B:80:0x0419, B:89:0x04a4, B:92:0x04ae, B:94:0x04bc, B:95:0x04be, B:97:0x04ca, B:99:0x04d0, B:100:0x04f9, B:103:0x0556, B:105:0x055e, B:106:0x0567, B:108:0x0578, B:109:0x058e, B:111:0x05dc, B:113:0x05e8, B:117:0x05f8, B:119:0x0602, B:120:0x060e, B:123:0x061e, B:125:0x0624, B:146:0x066a, B:148:0x06d4, B:150:0x0702, B:152:0x071c, B:153:0x071e, B:156:0x074f, B:158:0x0753, B:159:0x0773, B:162:0x077c, B:164:0x07cc, B:166:0x07d5, B:187:0x0811, B:189:0x0818, B:190:0x0831, B:193:0x0866, B:194:0x0889, B:195:0x0896, B:197:0x089c, B:199:0x08ac, B:201:0x08b2, B:202:0x08be, B:206:0x0aca, B:211:0x0ad9, B:213:0x0ae5, B:216:0x0b35, B:218:0x0b3c, B:219:0x0b4a, B:221:0x0b50, B:227:0x0b81, B:239:0x0c15, B:242:0x0c2a, B:252:0x0c75, B:256:0x0c9b, B:258:0x0ca1, B:260:0x0ca7, B:264:0x0cc7, B:266:0x0cd9, B:268:0x0ce1, B:270:0x0ce7, B:274:0x0cf2, B:278:0x0cff, B:280:0x0d05, B:282:0x0d0a, B:285:0x0d20, B:287:0x0d29, B:289:0x0d2d, B:290:0x0d3a, B:292:0x0d5c, B:295:0x0d87, B:298:0x0dd7, B:300:0x0dfa, B:302:0x0e20, B:303:0x0e5c, B:305:0x0e76, B:306:0x0e8b, B:308:0x0f00, B:312:0x0f08, B:314:0x0f1c, B:317:0x0f45, B:324:0x0f6f, B:327:0x0f79, B:1165:0x0f52, B:1166:0x0f37, B:1173:0x0ea5, B:1176:0x0d15, B:1181:0x0ec6, B:1189:0x0bfb, B:1248:0x0a9e, B:1302:0x048a, B:1309:0x03eb), top: B:1317:0x0342 }] */
    /* JADX WARN: Removed duplicated region for block: B:201:0x08b2 A[Catch: Exception -> 0x2c61, TryCatch #9 {Exception -> 0x2c61, blocks: (B:1318:0x0342, B:67:0x03ab, B:69:0x03b2, B:70:0x03b9, B:72:0x03c3, B:74:0x03e1, B:77:0x03ef, B:80:0x0419, B:89:0x04a4, B:92:0x04ae, B:94:0x04bc, B:95:0x04be, B:97:0x04ca, B:99:0x04d0, B:100:0x04f9, B:103:0x0556, B:105:0x055e, B:106:0x0567, B:108:0x0578, B:109:0x058e, B:111:0x05dc, B:113:0x05e8, B:117:0x05f8, B:119:0x0602, B:120:0x060e, B:123:0x061e, B:125:0x0624, B:146:0x066a, B:148:0x06d4, B:150:0x0702, B:152:0x071c, B:153:0x071e, B:156:0x074f, B:158:0x0753, B:159:0x0773, B:162:0x077c, B:164:0x07cc, B:166:0x07d5, B:187:0x0811, B:189:0x0818, B:190:0x0831, B:193:0x0866, B:194:0x0889, B:195:0x0896, B:197:0x089c, B:199:0x08ac, B:201:0x08b2, B:202:0x08be, B:206:0x0aca, B:211:0x0ad9, B:213:0x0ae5, B:216:0x0b35, B:218:0x0b3c, B:219:0x0b4a, B:221:0x0b50, B:227:0x0b81, B:239:0x0c15, B:242:0x0c2a, B:252:0x0c75, B:256:0x0c9b, B:258:0x0ca1, B:260:0x0ca7, B:264:0x0cc7, B:266:0x0cd9, B:268:0x0ce1, B:270:0x0ce7, B:274:0x0cf2, B:278:0x0cff, B:280:0x0d05, B:282:0x0d0a, B:285:0x0d20, B:287:0x0d29, B:289:0x0d2d, B:290:0x0d3a, B:292:0x0d5c, B:295:0x0d87, B:298:0x0dd7, B:300:0x0dfa, B:302:0x0e20, B:303:0x0e5c, B:305:0x0e76, B:306:0x0e8b, B:308:0x0f00, B:312:0x0f08, B:314:0x0f1c, B:317:0x0f45, B:324:0x0f6f, B:327:0x0f79, B:1165:0x0f52, B:1166:0x0f37, B:1173:0x0ea5, B:1176:0x0d15, B:1181:0x0ec6, B:1189:0x0bfb, B:1248:0x0a9e, B:1302:0x048a, B:1309:0x03eb), top: B:1317:0x0342 }] */
    /* JADX WARN: Removed duplicated region for block: B:208:0x0ad3 A[ADDED_TO_REGION] */
    /* JADX WARN: Removed duplicated region for block: B:218:0x0b3c A[Catch: Exception -> 0x2c61, TryCatch #9 {Exception -> 0x2c61, blocks: (B:1318:0x0342, B:67:0x03ab, B:69:0x03b2, B:70:0x03b9, B:72:0x03c3, B:74:0x03e1, B:77:0x03ef, B:80:0x0419, B:89:0x04a4, B:92:0x04ae, B:94:0x04bc, B:95:0x04be, B:97:0x04ca, B:99:0x04d0, B:100:0x04f9, B:103:0x0556, B:105:0x055e, B:106:0x0567, B:108:0x0578, B:109:0x058e, B:111:0x05dc, B:113:0x05e8, B:117:0x05f8, B:119:0x0602, B:120:0x060e, B:123:0x061e, B:125:0x0624, B:146:0x066a, B:148:0x06d4, B:150:0x0702, B:152:0x071c, B:153:0x071e, B:156:0x074f, B:158:0x0753, B:159:0x0773, B:162:0x077c, B:164:0x07cc, B:166:0x07d5, B:187:0x0811, B:189:0x0818, B:190:0x0831, B:193:0x0866, B:194:0x0889, B:195:0x0896, B:197:0x089c, B:199:0x08ac, B:201:0x08b2, B:202:0x08be, B:206:0x0aca, B:211:0x0ad9, B:213:0x0ae5, B:216:0x0b35, B:218:0x0b3c, B:219:0x0b4a, B:221:0x0b50, B:227:0x0b81, B:239:0x0c15, B:242:0x0c2a, B:252:0x0c75, B:256:0x0c9b, B:258:0x0ca1, B:260:0x0ca7, B:264:0x0cc7, B:266:0x0cd9, B:268:0x0ce1, B:270:0x0ce7, B:274:0x0cf2, B:278:0x0cff, B:280:0x0d05, B:282:0x0d0a, B:285:0x0d20, B:287:0x0d29, B:289:0x0d2d, B:290:0x0d3a, B:292:0x0d5c, B:295:0x0d87, B:298:0x0dd7, B:300:0x0dfa, B:302:0x0e20, B:303:0x0e5c, B:305:0x0e76, B:306:0x0e8b, B:308:0x0f00, B:312:0x0f08, B:314:0x0f1c, B:317:0x0f45, B:324:0x0f6f, B:327:0x0f79, B:1165:0x0f52, B:1166:0x0f37, B:1173:0x0ea5, B:1176:0x0d15, B:1181:0x0ec6, B:1189:0x0bfb, B:1248:0x0a9e, B:1302:0x048a, B:1309:0x03eb), top: B:1317:0x0342 }] */
    /* JADX WARN: Removed duplicated region for block: B:234:0x0bc1 A[Catch: all -> 0x0bf6, TryCatch #33 {all -> 0x0bf6, blocks: (B:232:0x0baf, B:234:0x0bc1, B:235:0x0bd4, B:237:0x0bee), top: B:231:0x0baf }] */
    /* JADX WARN: Removed duplicated region for block: B:237:0x0bee A[Catch: all -> 0x0bf6, TRY_LEAVE, TryCatch #33 {all -> 0x0bf6, blocks: (B:232:0x0baf, B:234:0x0bc1, B:235:0x0bd4, B:237:0x0bee), top: B:231:0x0baf }] */
    /* JADX WARN: Removed duplicated region for block: B:241:0x0c23  */
    /* JADX WARN: Removed duplicated region for block: B:246:0x0c5d A[Catch: all -> 0x0c73, TryCatch #32 {all -> 0x0c73, blocks: (B:244:0x0c59, B:246:0x0c5d, B:249:0x0c64, B:1184:0x0c6c), top: B:243:0x0c59 }] */
    /* JADX WARN: Removed duplicated region for block: B:254:0x0c97 A[ADDED_TO_REGION] */
    /* JADX WARN: Removed duplicated region for block: B:278:0x0cff A[Catch: Exception -> 0x2c61, TryCatch #9 {Exception -> 0x2c61, blocks: (B:1318:0x0342, B:67:0x03ab, B:69:0x03b2, B:70:0x03b9, B:72:0x03c3, B:74:0x03e1, B:77:0x03ef, B:80:0x0419, B:89:0x04a4, B:92:0x04ae, B:94:0x04bc, B:95:0x04be, B:97:0x04ca, B:99:0x04d0, B:100:0x04f9, B:103:0x0556, B:105:0x055e, B:106:0x0567, B:108:0x0578, B:109:0x058e, B:111:0x05dc, B:113:0x05e8, B:117:0x05f8, B:119:0x0602, B:120:0x060e, B:123:0x061e, B:125:0x0624, B:146:0x066a, B:148:0x06d4, B:150:0x0702, B:152:0x071c, B:153:0x071e, B:156:0x074f, B:158:0x0753, B:159:0x0773, B:162:0x077c, B:164:0x07cc, B:166:0x07d5, B:187:0x0811, B:189:0x0818, B:190:0x0831, B:193:0x0866, B:194:0x0889, B:195:0x0896, B:197:0x089c, B:199:0x08ac, B:201:0x08b2, B:202:0x08be, B:206:0x0aca, B:211:0x0ad9, B:213:0x0ae5, B:216:0x0b35, B:218:0x0b3c, B:219:0x0b4a, B:221:0x0b50, B:227:0x0b81, B:239:0x0c15, B:242:0x0c2a, B:252:0x0c75, B:256:0x0c9b, B:258:0x0ca1, B:260:0x0ca7, B:264:0x0cc7, B:266:0x0cd9, B:268:0x0ce1, B:270:0x0ce7, B:274:0x0cf2, B:278:0x0cff, B:280:0x0d05, B:282:0x0d0a, B:285:0x0d20, B:287:0x0d29, B:289:0x0d2d, B:290:0x0d3a, B:292:0x0d5c, B:295:0x0d87, B:298:0x0dd7, B:300:0x0dfa, B:302:0x0e20, B:303:0x0e5c, B:305:0x0e76, B:306:0x0e8b, B:308:0x0f00, B:312:0x0f08, B:314:0x0f1c, B:317:0x0f45, B:324:0x0f6f, B:327:0x0f79, B:1165:0x0f52, B:1166:0x0f37, B:1173:0x0ea5, B:1176:0x0d15, B:1181:0x0ec6, B:1189:0x0bfb, B:1248:0x0a9e, B:1302:0x048a, B:1309:0x03eb), top: B:1317:0x0342 }] */
    /* JADX WARN: Removed duplicated region for block: B:280:0x0d05 A[Catch: Exception -> 0x2c61, TryCatch #9 {Exception -> 0x2c61, blocks: (B:1318:0x0342, B:67:0x03ab, B:69:0x03b2, B:70:0x03b9, B:72:0x03c3, B:74:0x03e1, B:77:0x03ef, B:80:0x0419, B:89:0x04a4, B:92:0x04ae, B:94:0x04bc, B:95:0x04be, B:97:0x04ca, B:99:0x04d0, B:100:0x04f9, B:103:0x0556, B:105:0x055e, B:106:0x0567, B:108:0x0578, B:109:0x058e, B:111:0x05dc, B:113:0x05e8, B:117:0x05f8, B:119:0x0602, B:120:0x060e, B:123:0x061e, B:125:0x0624, B:146:0x066a, B:148:0x06d4, B:150:0x0702, B:152:0x071c, B:153:0x071e, B:156:0x074f, B:158:0x0753, B:159:0x0773, B:162:0x077c, B:164:0x07cc, B:166:0x07d5, B:187:0x0811, B:189:0x0818, B:190:0x0831, B:193:0x0866, B:194:0x0889, B:195:0x0896, B:197:0x089c, B:199:0x08ac, B:201:0x08b2, B:202:0x08be, B:206:0x0aca, B:211:0x0ad9, B:213:0x0ae5, B:216:0x0b35, B:218:0x0b3c, B:219:0x0b4a, B:221:0x0b50, B:227:0x0b81, B:239:0x0c15, B:242:0x0c2a, B:252:0x0c75, B:256:0x0c9b, B:258:0x0ca1, B:260:0x0ca7, B:264:0x0cc7, B:266:0x0cd9, B:268:0x0ce1, B:270:0x0ce7, B:274:0x0cf2, B:278:0x0cff, B:280:0x0d05, B:282:0x0d0a, B:285:0x0d20, B:287:0x0d29, B:289:0x0d2d, B:290:0x0d3a, B:292:0x0d5c, B:295:0x0d87, B:298:0x0dd7, B:300:0x0dfa, B:302:0x0e20, B:303:0x0e5c, B:305:0x0e76, B:306:0x0e8b, B:308:0x0f00, B:312:0x0f08, B:314:0x0f1c, B:317:0x0f45, B:324:0x0f6f, B:327:0x0f79, B:1165:0x0f52, B:1166:0x0f37, B:1173:0x0ea5, B:1176:0x0d15, B:1181:0x0ec6, B:1189:0x0bfb, B:1248:0x0a9e, B:1302:0x048a, B:1309:0x03eb), top: B:1317:0x0342 }] */
    /* JADX WARN: Removed duplicated region for block: B:282:0x0d0a A[Catch: Exception -> 0x2c61, TryCatch #9 {Exception -> 0x2c61, blocks: (B:1318:0x0342, B:67:0x03ab, B:69:0x03b2, B:70:0x03b9, B:72:0x03c3, B:74:0x03e1, B:77:0x03ef, B:80:0x0419, B:89:0x04a4, B:92:0x04ae, B:94:0x04bc, B:95:0x04be, B:97:0x04ca, B:99:0x04d0, B:100:0x04f9, B:103:0x0556, B:105:0x055e, B:106:0x0567, B:108:0x0578, B:109:0x058e, B:111:0x05dc, B:113:0x05e8, B:117:0x05f8, B:119:0x0602, B:120:0x060e, B:123:0x061e, B:125:0x0624, B:146:0x066a, B:148:0x06d4, B:150:0x0702, B:152:0x071c, B:153:0x071e, B:156:0x074f, B:158:0x0753, B:159:0x0773, B:162:0x077c, B:164:0x07cc, B:166:0x07d5, B:187:0x0811, B:189:0x0818, B:190:0x0831, B:193:0x0866, B:194:0x0889, B:195:0x0896, B:197:0x089c, B:199:0x08ac, B:201:0x08b2, B:202:0x08be, B:206:0x0aca, B:211:0x0ad9, B:213:0x0ae5, B:216:0x0b35, B:218:0x0b3c, B:219:0x0b4a, B:221:0x0b50, B:227:0x0b81, B:239:0x0c15, B:242:0x0c2a, B:252:0x0c75, B:256:0x0c9b, B:258:0x0ca1, B:260:0x0ca7, B:264:0x0cc7, B:266:0x0cd9, B:268:0x0ce1, B:270:0x0ce7, B:274:0x0cf2, B:278:0x0cff, B:280:0x0d05, B:282:0x0d0a, B:285:0x0d20, B:287:0x0d29, B:289:0x0d2d, B:290:0x0d3a, B:292:0x0d5c, B:295:0x0d87, B:298:0x0dd7, B:300:0x0dfa, B:302:0x0e20, B:303:0x0e5c, B:305:0x0e76, B:306:0x0e8b, B:308:0x0f00, B:312:0x0f08, B:314:0x0f1c, B:317:0x0f45, B:324:0x0f6f, B:327:0x0f79, B:1165:0x0f52, B:1166:0x0f37, B:1173:0x0ea5, B:1176:0x0d15, B:1181:0x0ec6, B:1189:0x0bfb, B:1248:0x0a9e, B:1302:0x048a, B:1309:0x03eb), top: B:1317:0x0342 }] */
    /* JADX WARN: Removed duplicated region for block: B:287:0x0d29 A[Catch: Exception -> 0x2c61, TryCatch #9 {Exception -> 0x2c61, blocks: (B:1318:0x0342, B:67:0x03ab, B:69:0x03b2, B:70:0x03b9, B:72:0x03c3, B:74:0x03e1, B:77:0x03ef, B:80:0x0419, B:89:0x04a4, B:92:0x04ae, B:94:0x04bc, B:95:0x04be, B:97:0x04ca, B:99:0x04d0, B:100:0x04f9, B:103:0x0556, B:105:0x055e, B:106:0x0567, B:108:0x0578, B:109:0x058e, B:111:0x05dc, B:113:0x05e8, B:117:0x05f8, B:119:0x0602, B:120:0x060e, B:123:0x061e, B:125:0x0624, B:146:0x066a, B:148:0x06d4, B:150:0x0702, B:152:0x071c, B:153:0x071e, B:156:0x074f, B:158:0x0753, B:159:0x0773, B:162:0x077c, B:164:0x07cc, B:166:0x07d5, B:187:0x0811, B:189:0x0818, B:190:0x0831, B:193:0x0866, B:194:0x0889, B:195:0x0896, B:197:0x089c, B:199:0x08ac, B:201:0x08b2, B:202:0x08be, B:206:0x0aca, B:211:0x0ad9, B:213:0x0ae5, B:216:0x0b35, B:218:0x0b3c, B:219:0x0b4a, B:221:0x0b50, B:227:0x0b81, B:239:0x0c15, B:242:0x0c2a, B:252:0x0c75, B:256:0x0c9b, B:258:0x0ca1, B:260:0x0ca7, B:264:0x0cc7, B:266:0x0cd9, B:268:0x0ce1, B:270:0x0ce7, B:274:0x0cf2, B:278:0x0cff, B:280:0x0d05, B:282:0x0d0a, B:285:0x0d20, B:287:0x0d29, B:289:0x0d2d, B:290:0x0d3a, B:292:0x0d5c, B:295:0x0d87, B:298:0x0dd7, B:300:0x0dfa, B:302:0x0e20, B:303:0x0e5c, B:305:0x0e76, B:306:0x0e8b, B:308:0x0f00, B:312:0x0f08, B:314:0x0f1c, B:317:0x0f45, B:324:0x0f6f, B:327:0x0f79, B:1165:0x0f52, B:1166:0x0f37, B:1173:0x0ea5, B:1176:0x0d15, B:1181:0x0ec6, B:1189:0x0bfb, B:1248:0x0a9e, B:1302:0x048a, B:1309:0x03eb), top: B:1317:0x0342 }] */
    /* JADX WARN: Removed duplicated region for block: B:289:0x0d2d A[Catch: Exception -> 0x2c61, TryCatch #9 {Exception -> 0x2c61, blocks: (B:1318:0x0342, B:67:0x03ab, B:69:0x03b2, B:70:0x03b9, B:72:0x03c3, B:74:0x03e1, B:77:0x03ef, B:80:0x0419, B:89:0x04a4, B:92:0x04ae, B:94:0x04bc, B:95:0x04be, B:97:0x04ca, B:99:0x04d0, B:100:0x04f9, B:103:0x0556, B:105:0x055e, B:106:0x0567, B:108:0x0578, B:109:0x058e, B:111:0x05dc, B:113:0x05e8, B:117:0x05f8, B:119:0x0602, B:120:0x060e, B:123:0x061e, B:125:0x0624, B:146:0x066a, B:148:0x06d4, B:150:0x0702, B:152:0x071c, B:153:0x071e, B:156:0x074f, B:158:0x0753, B:159:0x0773, B:162:0x077c, B:164:0x07cc, B:166:0x07d5, B:187:0x0811, B:189:0x0818, B:190:0x0831, B:193:0x0866, B:194:0x0889, B:195:0x0896, B:197:0x089c, B:199:0x08ac, B:201:0x08b2, B:202:0x08be, B:206:0x0aca, B:211:0x0ad9, B:213:0x0ae5, B:216:0x0b35, B:218:0x0b3c, B:219:0x0b4a, B:221:0x0b50, B:227:0x0b81, B:239:0x0c15, B:242:0x0c2a, B:252:0x0c75, B:256:0x0c9b, B:258:0x0ca1, B:260:0x0ca7, B:264:0x0cc7, B:266:0x0cd9, B:268:0x0ce1, B:270:0x0ce7, B:274:0x0cf2, B:278:0x0cff, B:280:0x0d05, B:282:0x0d0a, B:285:0x0d20, B:287:0x0d29, B:289:0x0d2d, B:290:0x0d3a, B:292:0x0d5c, B:295:0x0d87, B:298:0x0dd7, B:300:0x0dfa, B:302:0x0e20, B:303:0x0e5c, B:305:0x0e76, B:306:0x0e8b, B:308:0x0f00, B:312:0x0f08, B:314:0x0f1c, B:317:0x0f45, B:324:0x0f6f, B:327:0x0f79, B:1165:0x0f52, B:1166:0x0f37, B:1173:0x0ea5, B:1176:0x0d15, B:1181:0x0ec6, B:1189:0x0bfb, B:1248:0x0a9e, B:1302:0x048a, B:1309:0x03eb), top: B:1317:0x0342 }] */
    /* JADX WARN: Removed duplicated region for block: B:292:0x0d5c A[Catch: Exception -> 0x2c61, TryCatch #9 {Exception -> 0x2c61, blocks: (B:1318:0x0342, B:67:0x03ab, B:69:0x03b2, B:70:0x03b9, B:72:0x03c3, B:74:0x03e1, B:77:0x03ef, B:80:0x0419, B:89:0x04a4, B:92:0x04ae, B:94:0x04bc, B:95:0x04be, B:97:0x04ca, B:99:0x04d0, B:100:0x04f9, B:103:0x0556, B:105:0x055e, B:106:0x0567, B:108:0x0578, B:109:0x058e, B:111:0x05dc, B:113:0x05e8, B:117:0x05f8, B:119:0x0602, B:120:0x060e, B:123:0x061e, B:125:0x0624, B:146:0x066a, B:148:0x06d4, B:150:0x0702, B:152:0x071c, B:153:0x071e, B:156:0x074f, B:158:0x0753, B:159:0x0773, B:162:0x077c, B:164:0x07cc, B:166:0x07d5, B:187:0x0811, B:189:0x0818, B:190:0x0831, B:193:0x0866, B:194:0x0889, B:195:0x0896, B:197:0x089c, B:199:0x08ac, B:201:0x08b2, B:202:0x08be, B:206:0x0aca, B:211:0x0ad9, B:213:0x0ae5, B:216:0x0b35, B:218:0x0b3c, B:219:0x0b4a, B:221:0x0b50, B:227:0x0b81, B:239:0x0c15, B:242:0x0c2a, B:252:0x0c75, B:256:0x0c9b, B:258:0x0ca1, B:260:0x0ca7, B:264:0x0cc7, B:266:0x0cd9, B:268:0x0ce1, B:270:0x0ce7, B:274:0x0cf2, B:278:0x0cff, B:280:0x0d05, B:282:0x0d0a, B:285:0x0d20, B:287:0x0d29, B:289:0x0d2d, B:290:0x0d3a, B:292:0x0d5c, B:295:0x0d87, B:298:0x0dd7, B:300:0x0dfa, B:302:0x0e20, B:303:0x0e5c, B:305:0x0e76, B:306:0x0e8b, B:308:0x0f00, B:312:0x0f08, B:314:0x0f1c, B:317:0x0f45, B:324:0x0f6f, B:327:0x0f79, B:1165:0x0f52, B:1166:0x0f37, B:1173:0x0ea5, B:1176:0x0d15, B:1181:0x0ec6, B:1189:0x0bfb, B:1248:0x0a9e, B:1302:0x048a, B:1309:0x03eb), top: B:1317:0x0342 }] */
    /* JADX WARN: Removed duplicated region for block: B:308:0x0f00 A[Catch: Exception -> 0x2c61, TryCatch #9 {Exception -> 0x2c61, blocks: (B:1318:0x0342, B:67:0x03ab, B:69:0x03b2, B:70:0x03b9, B:72:0x03c3, B:74:0x03e1, B:77:0x03ef, B:80:0x0419, B:89:0x04a4, B:92:0x04ae, B:94:0x04bc, B:95:0x04be, B:97:0x04ca, B:99:0x04d0, B:100:0x04f9, B:103:0x0556, B:105:0x055e, B:106:0x0567, B:108:0x0578, B:109:0x058e, B:111:0x05dc, B:113:0x05e8, B:117:0x05f8, B:119:0x0602, B:120:0x060e, B:123:0x061e, B:125:0x0624, B:146:0x066a, B:148:0x06d4, B:150:0x0702, B:152:0x071c, B:153:0x071e, B:156:0x074f, B:158:0x0753, B:159:0x0773, B:162:0x077c, B:164:0x07cc, B:166:0x07d5, B:187:0x0811, B:189:0x0818, B:190:0x0831, B:193:0x0866, B:194:0x0889, B:195:0x0896, B:197:0x089c, B:199:0x08ac, B:201:0x08b2, B:202:0x08be, B:206:0x0aca, B:211:0x0ad9, B:213:0x0ae5, B:216:0x0b35, B:218:0x0b3c, B:219:0x0b4a, B:221:0x0b50, B:227:0x0b81, B:239:0x0c15, B:242:0x0c2a, B:252:0x0c75, B:256:0x0c9b, B:258:0x0ca1, B:260:0x0ca7, B:264:0x0cc7, B:266:0x0cd9, B:268:0x0ce1, B:270:0x0ce7, B:274:0x0cf2, B:278:0x0cff, B:280:0x0d05, B:282:0x0d0a, B:285:0x0d20, B:287:0x0d29, B:289:0x0d2d, B:290:0x0d3a, B:292:0x0d5c, B:295:0x0d87, B:298:0x0dd7, B:300:0x0dfa, B:302:0x0e20, B:303:0x0e5c, B:305:0x0e76, B:306:0x0e8b, B:308:0x0f00, B:312:0x0f08, B:314:0x0f1c, B:317:0x0f45, B:324:0x0f6f, B:327:0x0f79, B:1165:0x0f52, B:1166:0x0f37, B:1173:0x0ea5, B:1176:0x0d15, B:1181:0x0ec6, B:1189:0x0bfb, B:1248:0x0a9e, B:1302:0x048a, B:1309:0x03eb), top: B:1317:0x0342 }] */
    /* JADX WARN: Removed duplicated region for block: B:317:0x0f45 A[Catch: Exception -> 0x2c61, TryCatch #9 {Exception -> 0x2c61, blocks: (B:1318:0x0342, B:67:0x03ab, B:69:0x03b2, B:70:0x03b9, B:72:0x03c3, B:74:0x03e1, B:77:0x03ef, B:80:0x0419, B:89:0x04a4, B:92:0x04ae, B:94:0x04bc, B:95:0x04be, B:97:0x04ca, B:99:0x04d0, B:100:0x04f9, B:103:0x0556, B:105:0x055e, B:106:0x0567, B:108:0x0578, B:109:0x058e, B:111:0x05dc, B:113:0x05e8, B:117:0x05f8, B:119:0x0602, B:120:0x060e, B:123:0x061e, B:125:0x0624, B:146:0x066a, B:148:0x06d4, B:150:0x0702, B:152:0x071c, B:153:0x071e, B:156:0x074f, B:158:0x0753, B:159:0x0773, B:162:0x077c, B:164:0x07cc, B:166:0x07d5, B:187:0x0811, B:189:0x0818, B:190:0x0831, B:193:0x0866, B:194:0x0889, B:195:0x0896, B:197:0x089c, B:199:0x08ac, B:201:0x08b2, B:202:0x08be, B:206:0x0aca, B:211:0x0ad9, B:213:0x0ae5, B:216:0x0b35, B:218:0x0b3c, B:219:0x0b4a, B:221:0x0b50, B:227:0x0b81, B:239:0x0c15, B:242:0x0c2a, B:252:0x0c75, B:256:0x0c9b, B:258:0x0ca1, B:260:0x0ca7, B:264:0x0cc7, B:266:0x0cd9, B:268:0x0ce1, B:270:0x0ce7, B:274:0x0cf2, B:278:0x0cff, B:280:0x0d05, B:282:0x0d0a, B:285:0x0d20, B:287:0x0d29, B:289:0x0d2d, B:290:0x0d3a, B:292:0x0d5c, B:295:0x0d87, B:298:0x0dd7, B:300:0x0dfa, B:302:0x0e20, B:303:0x0e5c, B:305:0x0e76, B:306:0x0e8b, B:308:0x0f00, B:312:0x0f08, B:314:0x0f1c, B:317:0x0f45, B:324:0x0f6f, B:327:0x0f79, B:1165:0x0f52, B:1166:0x0f37, B:1173:0x0ea5, B:1176:0x0d15, B:1181:0x0ec6, B:1189:0x0bfb, B:1248:0x0a9e, B:1302:0x048a, B:1309:0x03eb), top: B:1317:0x0342 }] */
    /* JADX WARN: Removed duplicated region for block: B:324:0x0f6f A[Catch: Exception -> 0x2c61, TryCatch #9 {Exception -> 0x2c61, blocks: (B:1318:0x0342, B:67:0x03ab, B:69:0x03b2, B:70:0x03b9, B:72:0x03c3, B:74:0x03e1, B:77:0x03ef, B:80:0x0419, B:89:0x04a4, B:92:0x04ae, B:94:0x04bc, B:95:0x04be, B:97:0x04ca, B:99:0x04d0, B:100:0x04f9, B:103:0x0556, B:105:0x055e, B:106:0x0567, B:108:0x0578, B:109:0x058e, B:111:0x05dc, B:113:0x05e8, B:117:0x05f8, B:119:0x0602, B:120:0x060e, B:123:0x061e, B:125:0x0624, B:146:0x066a, B:148:0x06d4, B:150:0x0702, B:152:0x071c, B:153:0x071e, B:156:0x074f, B:158:0x0753, B:159:0x0773, B:162:0x077c, B:164:0x07cc, B:166:0x07d5, B:187:0x0811, B:189:0x0818, B:190:0x0831, B:193:0x0866, B:194:0x0889, B:195:0x0896, B:197:0x089c, B:199:0x08ac, B:201:0x08b2, B:202:0x08be, B:206:0x0aca, B:211:0x0ad9, B:213:0x0ae5, B:216:0x0b35, B:218:0x0b3c, B:219:0x0b4a, B:221:0x0b50, B:227:0x0b81, B:239:0x0c15, B:242:0x0c2a, B:252:0x0c75, B:256:0x0c9b, B:258:0x0ca1, B:260:0x0ca7, B:264:0x0cc7, B:266:0x0cd9, B:268:0x0ce1, B:270:0x0ce7, B:274:0x0cf2, B:278:0x0cff, B:280:0x0d05, B:282:0x0d0a, B:285:0x0d20, B:287:0x0d29, B:289:0x0d2d, B:290:0x0d3a, B:292:0x0d5c, B:295:0x0d87, B:298:0x0dd7, B:300:0x0dfa, B:302:0x0e20, B:303:0x0e5c, B:305:0x0e76, B:306:0x0e8b, B:308:0x0f00, B:312:0x0f08, B:314:0x0f1c, B:317:0x0f45, B:324:0x0f6f, B:327:0x0f79, B:1165:0x0f52, B:1166:0x0f37, B:1173:0x0ea5, B:1176:0x0d15, B:1181:0x0ec6, B:1189:0x0bfb, B:1248:0x0a9e, B:1302:0x048a, B:1309:0x03eb), top: B:1317:0x0342 }] */
    /* JADX WARN: Removed duplicated region for block: B:331:0x0fbe A[Catch: Exception -> 0x2c3a, TryCatch #61 {Exception -> 0x2c3a, blocks: (B:1153:0x0f9b, B:331:0x0fbe, B:333:0x0fe2, B:334:0x0fe9, B:338:0x1009, B:340:0x1096, B:342:0x109e, B:343:0x10d1, B:349:0x10f1, B:351:0x10f5, B:362:0x111b, B:364:0x1127, B:365:0x113c, B:369:0x1167, B:371:0x116d, B:373:0x11ab, B:1134:0x1181, B:1144:0x10c6, B:1146:0x10ca), top: B:329:0x0f82 }] */
    /* JADX WARN: Removed duplicated region for block: B:361:0x111a  */
    /* JADX WARN: Removed duplicated region for block: B:369:0x1167 A[Catch: Exception -> 0x2c3a, TryCatch #61 {Exception -> 0x2c3a, blocks: (B:1153:0x0f9b, B:331:0x0fbe, B:333:0x0fe2, B:334:0x0fe9, B:338:0x1009, B:340:0x1096, B:342:0x109e, B:343:0x10d1, B:349:0x10f1, B:351:0x10f5, B:362:0x111b, B:364:0x1127, B:365:0x113c, B:369:0x1167, B:371:0x116d, B:373:0x11ab, B:1134:0x1181, B:1144:0x10c6, B:1146:0x10ca), top: B:329:0x0f82 }] */
    /* JADX WARN: Removed duplicated region for block: B:394:0x13b0 A[EXC_TOP_SPLITTER, SYNTHETIC] */
    /* JADX WARN: Removed duplicated region for block: B:434:0x14b4 A[Catch: Exception -> 0x140f, TRY_LEAVE, TryCatch #10 {Exception -> 0x140f, blocks: (B:405:0x140a, B:412:0x142a, B:414:0x143d, B:416:0x1444, B:418:0x144f, B:420:0x1457, B:422:0x1464, B:428:0x147c, B:431:0x1483, B:432:0x14aa, B:434:0x14b4, B:445:0x14ed, B:451:0x1511, B:452:0x1518, B:454:0x151e, B:459:0x15ad, B:460:0x1537, B:463:0x1556, B:465:0x15a3, B:466:0x15a8, B:470:0x15c4, B:472:0x15ca, B:477:0x15d7, B:481:0x15e8, B:518:0x16a8, B:521:0x16d0, B:523:0x1706, B:524:0x1713, B:527:0x16c3, B:543:0x175f, B:545:0x176b, B:547:0x1770, B:553:0x1786, B:1019:0x1805), top: B:404:0x140a }] */
    /* JADX WARN: Removed duplicated region for block: B:445:0x14ed A[Catch: Exception -> 0x140f, TRY_ENTER, TRY_LEAVE, TryCatch #10 {Exception -> 0x140f, blocks: (B:405:0x140a, B:412:0x142a, B:414:0x143d, B:416:0x1444, B:418:0x144f, B:420:0x1457, B:422:0x1464, B:428:0x147c, B:431:0x1483, B:432:0x14aa, B:434:0x14b4, B:445:0x14ed, B:451:0x1511, B:452:0x1518, B:454:0x151e, B:459:0x15ad, B:460:0x1537, B:463:0x1556, B:465:0x15a3, B:466:0x15a8, B:470:0x15c4, B:472:0x15ca, B:477:0x15d7, B:481:0x15e8, B:518:0x16a8, B:521:0x16d0, B:523:0x1706, B:524:0x1713, B:527:0x16c3, B:543:0x175f, B:545:0x176b, B:547:0x1770, B:553:0x1786, B:1019:0x1805), top: B:404:0x140a }] */
    /* JADX WARN: Removed duplicated region for block: B:450:0x150f  */
    /* JADX WARN: Removed duplicated region for block: B:489:0x162a  */
    /* JADX WARN: Removed duplicated region for block: B:496:0x163f  */
    /* JADX WARN: Removed duplicated region for block: B:508:0x1686  */
    /* JADX WARN: Removed duplicated region for block: B:511:0x168c  */
    /* JADX WARN: Removed duplicated region for block: B:514:0x1699  */
    /* JADX WARN: Removed duplicated region for block: B:517:0x16a6  */
    /* JADX WARN: Removed duplicated region for block: B:520:0x16c0  */
    /* JADX WARN: Removed duplicated region for block: B:523:0x1706 A[Catch: Exception -> 0x140f, TryCatch #10 {Exception -> 0x140f, blocks: (B:405:0x140a, B:412:0x142a, B:414:0x143d, B:416:0x1444, B:418:0x144f, B:420:0x1457, B:422:0x1464, B:428:0x147c, B:431:0x1483, B:432:0x14aa, B:434:0x14b4, B:445:0x14ed, B:451:0x1511, B:452:0x1518, B:454:0x151e, B:459:0x15ad, B:460:0x1537, B:463:0x1556, B:465:0x15a3, B:466:0x15a8, B:470:0x15c4, B:472:0x15ca, B:477:0x15d7, B:481:0x15e8, B:518:0x16a8, B:521:0x16d0, B:523:0x1706, B:524:0x1713, B:527:0x16c3, B:543:0x175f, B:545:0x176b, B:547:0x1770, B:553:0x1786, B:1019:0x1805), top: B:404:0x140a }] */
    /* JADX WARN: Removed duplicated region for block: B:526:0x1711  */
    /* JADX WARN: Removed duplicated region for block: B:527:0x16c3 A[Catch: Exception -> 0x140f, TryCatch #10 {Exception -> 0x140f, blocks: (B:405:0x140a, B:412:0x142a, B:414:0x143d, B:416:0x1444, B:418:0x144f, B:420:0x1457, B:422:0x1464, B:428:0x147c, B:431:0x1483, B:432:0x14aa, B:434:0x14b4, B:445:0x14ed, B:451:0x1511, B:452:0x1518, B:454:0x151e, B:459:0x15ad, B:460:0x1537, B:463:0x1556, B:465:0x15a3, B:466:0x15a8, B:470:0x15c4, B:472:0x15ca, B:477:0x15d7, B:481:0x15e8, B:518:0x16a8, B:521:0x16d0, B:523:0x1706, B:524:0x1713, B:527:0x16c3, B:543:0x175f, B:545:0x176b, B:547:0x1770, B:553:0x1786, B:1019:0x1805), top: B:404:0x140a }] */
    /* JADX WARN: Removed duplicated region for block: B:531:0x169c  */
    /* JADX WARN: Removed duplicated region for block: B:543:0x175f A[Catch: Exception -> 0x140f, TRY_ENTER, TryCatch #10 {Exception -> 0x140f, blocks: (B:405:0x140a, B:412:0x142a, B:414:0x143d, B:416:0x1444, B:418:0x144f, B:420:0x1457, B:422:0x1464, B:428:0x147c, B:431:0x1483, B:432:0x14aa, B:434:0x14b4, B:445:0x14ed, B:451:0x1511, B:452:0x1518, B:454:0x151e, B:459:0x15ad, B:460:0x1537, B:463:0x1556, B:465:0x15a3, B:466:0x15a8, B:470:0x15c4, B:472:0x15ca, B:477:0x15d7, B:481:0x15e8, B:518:0x16a8, B:521:0x16d0, B:523:0x1706, B:524:0x1713, B:527:0x16c3, B:543:0x175f, B:545:0x176b, B:547:0x1770, B:553:0x1786, B:1019:0x1805), top: B:404:0x140a }] */
    /* JADX WARN: Removed duplicated region for block: B:552:0x1784  */
    /* JADX WARN: Removed duplicated region for block: B:559:0x1890 A[EXC_TOP_SPLITTER, SYNTHETIC] */
    /* JADX WARN: Removed duplicated region for block: B:635:0x1b40 A[Catch: Exception -> 0x2c33, TryCatch #30 {Exception -> 0x2c33, blocks: (B:1012:0x1873, B:560:0x1890, B:562:0x1896, B:563:0x189f, B:565:0x18a5, B:567:0x18b1, B:568:0x18b6, B:572:0x18c4, B:576:0x18c8, B:578:0x18ce, B:579:0x18e4, B:581:0x1944, B:583:0x1948, B:585:0x194c, B:587:0x1954, B:589:0x195a, B:599:0x19e6, B:601:0x1a30, B:602:0x1a4b, B:604:0x1a50, B:606:0x1a58, B:617:0x1a92, B:619:0x1ab9, B:621:0x1aee, B:633:0x1b2d, B:635:0x1b40, B:637:0x1b45, B:642:0x1b9e, B:661:0x1d09, B:663:0x1d1d, B:664:0x1d22, B:665:0x1d32, B:667:0x1d38, B:669:0x1d46, B:670:0x1d48, B:672:0x1d4e, B:673:0x1d53, B:677:0x1d61, B:681:0x1d67, B:683:0x1db3, B:689:0x1dfe, B:692:0x1e5c, B:694:0x1e70, B:697:0x1e7c, B:698:0x1ec1, B:700:0x1ec7, B:704:0x1ede, B:707:0x1ee1, B:710:0x1efa, B:712:0x1f17, B:713:0x1f2d, B:715:0x1f33, B:718:0x1f49, B:720:0x1f51, B:721:0x1f58, B:735:0x1f64, B:730:0x1f6d, B:743:0x1f72, B:746:0x1f85, B:748:0x1fb1, B:752:0x1fe1, B:753:0x2003, B:756:0x203d, B:758:0x205d, B:760:0x2061, B:761:0x2089, B:762:0x2092, B:764:0x2098, B:766:0x20a7, B:768:0x21d2, B:769:0x215c, B:772:0x21d9, B:774:0x220b, B:777:0x2211, B:780:0x2250, B:783:0x22ab, B:786:0x230e, B:792:0x2332, B:794:0x2381, B:799:0x2399, B:812:0x24c3, B:814:0x24c7, B:815:0x24fb, B:817:0x250a, B:818:0x2528, B:820:0x259a, B:821:0x25af, B:823:0x261e, B:824:0x262f, B:826:0x2662, B:827:0x2677, B:952:0x24a9, B:961:0x2317, B:962:0x2303, B:964:0x224c, B:965:0x207e, B:967:0x2082, B:972:0x1ffa, B:973:0x1e06, B:975:0x1e22, B:976:0x1e3f, B:644:0x1bcd, B:646:0x1be0, B:649:0x1beb, B:652:0x1bfc, B:654:0x1c14, B:658:0x1ca9, B:980:0x1c66, B:985:0x1b55, B:998:0x1a44), top: B:559:0x1890 }] */
    /* JADX WARN: Removed duplicated region for block: B:644:0x1bcd A[Catch: Exception -> 0x2c33, TryCatch #30 {Exception -> 0x2c33, blocks: (B:1012:0x1873, B:560:0x1890, B:562:0x1896, B:563:0x189f, B:565:0x18a5, B:567:0x18b1, B:568:0x18b6, B:572:0x18c4, B:576:0x18c8, B:578:0x18ce, B:579:0x18e4, B:581:0x1944, B:583:0x1948, B:585:0x194c, B:587:0x1954, B:589:0x195a, B:599:0x19e6, B:601:0x1a30, B:602:0x1a4b, B:604:0x1a50, B:606:0x1a58, B:617:0x1a92, B:619:0x1ab9, B:621:0x1aee, B:633:0x1b2d, B:635:0x1b40, B:637:0x1b45, B:642:0x1b9e, B:661:0x1d09, B:663:0x1d1d, B:664:0x1d22, B:665:0x1d32, B:667:0x1d38, B:669:0x1d46, B:670:0x1d48, B:672:0x1d4e, B:673:0x1d53, B:677:0x1d61, B:681:0x1d67, B:683:0x1db3, B:689:0x1dfe, B:692:0x1e5c, B:694:0x1e70, B:697:0x1e7c, B:698:0x1ec1, B:700:0x1ec7, B:704:0x1ede, B:707:0x1ee1, B:710:0x1efa, B:712:0x1f17, B:713:0x1f2d, B:715:0x1f33, B:718:0x1f49, B:720:0x1f51, B:721:0x1f58, B:735:0x1f64, B:730:0x1f6d, B:743:0x1f72, B:746:0x1f85, B:748:0x1fb1, B:752:0x1fe1, B:753:0x2003, B:756:0x203d, B:758:0x205d, B:760:0x2061, B:761:0x2089, B:762:0x2092, B:764:0x2098, B:766:0x20a7, B:768:0x21d2, B:769:0x215c, B:772:0x21d9, B:774:0x220b, B:777:0x2211, B:780:0x2250, B:783:0x22ab, B:786:0x230e, B:792:0x2332, B:794:0x2381, B:799:0x2399, B:812:0x24c3, B:814:0x24c7, B:815:0x24fb, B:817:0x250a, B:818:0x2528, B:820:0x259a, B:821:0x25af, B:823:0x261e, B:824:0x262f, B:826:0x2662, B:827:0x2677, B:952:0x24a9, B:961:0x2317, B:962:0x2303, B:964:0x224c, B:965:0x207e, B:967:0x2082, B:972:0x1ffa, B:973:0x1e06, B:975:0x1e22, B:976:0x1e3f, B:644:0x1bcd, B:646:0x1be0, B:649:0x1beb, B:652:0x1bfc, B:654:0x1c14, B:658:0x1ca9, B:980:0x1c66, B:985:0x1b55, B:998:0x1a44), top: B:559:0x1890 }] */
    /* JADX WARN: Removed duplicated region for block: B:663:0x1d1d A[Catch: Exception -> 0x2c33, TryCatch #30 {Exception -> 0x2c33, blocks: (B:1012:0x1873, B:560:0x1890, B:562:0x1896, B:563:0x189f, B:565:0x18a5, B:567:0x18b1, B:568:0x18b6, B:572:0x18c4, B:576:0x18c8, B:578:0x18ce, B:579:0x18e4, B:581:0x1944, B:583:0x1948, B:585:0x194c, B:587:0x1954, B:589:0x195a, B:599:0x19e6, B:601:0x1a30, B:602:0x1a4b, B:604:0x1a50, B:606:0x1a58, B:617:0x1a92, B:619:0x1ab9, B:621:0x1aee, B:633:0x1b2d, B:635:0x1b40, B:637:0x1b45, B:642:0x1b9e, B:661:0x1d09, B:663:0x1d1d, B:664:0x1d22, B:665:0x1d32, B:667:0x1d38, B:669:0x1d46, B:670:0x1d48, B:672:0x1d4e, B:673:0x1d53, B:677:0x1d61, B:681:0x1d67, B:683:0x1db3, B:689:0x1dfe, B:692:0x1e5c, B:694:0x1e70, B:697:0x1e7c, B:698:0x1ec1, B:700:0x1ec7, B:704:0x1ede, B:707:0x1ee1, B:710:0x1efa, B:712:0x1f17, B:713:0x1f2d, B:715:0x1f33, B:718:0x1f49, B:720:0x1f51, B:721:0x1f58, B:735:0x1f64, B:730:0x1f6d, B:743:0x1f72, B:746:0x1f85, B:748:0x1fb1, B:752:0x1fe1, B:753:0x2003, B:756:0x203d, B:758:0x205d, B:760:0x2061, B:761:0x2089, B:762:0x2092, B:764:0x2098, B:766:0x20a7, B:768:0x21d2, B:769:0x215c, B:772:0x21d9, B:774:0x220b, B:777:0x2211, B:780:0x2250, B:783:0x22ab, B:786:0x230e, B:792:0x2332, B:794:0x2381, B:799:0x2399, B:812:0x24c3, B:814:0x24c7, B:815:0x24fb, B:817:0x250a, B:818:0x2528, B:820:0x259a, B:821:0x25af, B:823:0x261e, B:824:0x262f, B:826:0x2662, B:827:0x2677, B:952:0x24a9, B:961:0x2317, B:962:0x2303, B:964:0x224c, B:965:0x207e, B:967:0x2082, B:972:0x1ffa, B:973:0x1e06, B:975:0x1e22, B:976:0x1e3f, B:644:0x1bcd, B:646:0x1be0, B:649:0x1beb, B:652:0x1bfc, B:654:0x1c14, B:658:0x1ca9, B:980:0x1c66, B:985:0x1b55, B:998:0x1a44), top: B:559:0x1890 }] */
    /* JADX WARN: Removed duplicated region for block: B:667:0x1d38 A[Catch: Exception -> 0x2c33, TryCatch #30 {Exception -> 0x2c33, blocks: (B:1012:0x1873, B:560:0x1890, B:562:0x1896, B:563:0x189f, B:565:0x18a5, B:567:0x18b1, B:568:0x18b6, B:572:0x18c4, B:576:0x18c8, B:578:0x18ce, B:579:0x18e4, B:581:0x1944, B:583:0x1948, B:585:0x194c, B:587:0x1954, B:589:0x195a, B:599:0x19e6, B:601:0x1a30, B:602:0x1a4b, B:604:0x1a50, B:606:0x1a58, B:617:0x1a92, B:619:0x1ab9, B:621:0x1aee, B:633:0x1b2d, B:635:0x1b40, B:637:0x1b45, B:642:0x1b9e, B:661:0x1d09, B:663:0x1d1d, B:664:0x1d22, B:665:0x1d32, B:667:0x1d38, B:669:0x1d46, B:670:0x1d48, B:672:0x1d4e, B:673:0x1d53, B:677:0x1d61, B:681:0x1d67, B:683:0x1db3, B:689:0x1dfe, B:692:0x1e5c, B:694:0x1e70, B:697:0x1e7c, B:698:0x1ec1, B:700:0x1ec7, B:704:0x1ede, B:707:0x1ee1, B:710:0x1efa, B:712:0x1f17, B:713:0x1f2d, B:715:0x1f33, B:718:0x1f49, B:720:0x1f51, B:721:0x1f58, B:735:0x1f64, B:730:0x1f6d, B:743:0x1f72, B:746:0x1f85, B:748:0x1fb1, B:752:0x1fe1, B:753:0x2003, B:756:0x203d, B:758:0x205d, B:760:0x2061, B:761:0x2089, B:762:0x2092, B:764:0x2098, B:766:0x20a7, B:768:0x21d2, B:769:0x215c, B:772:0x21d9, B:774:0x220b, B:777:0x2211, B:780:0x2250, B:783:0x22ab, B:786:0x230e, B:792:0x2332, B:794:0x2381, B:799:0x2399, B:812:0x24c3, B:814:0x24c7, B:815:0x24fb, B:817:0x250a, B:818:0x2528, B:820:0x259a, B:821:0x25af, B:823:0x261e, B:824:0x262f, B:826:0x2662, B:827:0x2677, B:952:0x24a9, B:961:0x2317, B:962:0x2303, B:964:0x224c, B:965:0x207e, B:967:0x2082, B:972:0x1ffa, B:973:0x1e06, B:975:0x1e22, B:976:0x1e3f, B:644:0x1bcd, B:646:0x1be0, B:649:0x1beb, B:652:0x1bfc, B:654:0x1c14, B:658:0x1ca9, B:980:0x1c66, B:985:0x1b55, B:998:0x1a44), top: B:559:0x1890 }] */
    /* JADX WARN: Removed duplicated region for block: B:683:0x1db3 A[Catch: Exception -> 0x2c33, TryCatch #30 {Exception -> 0x2c33, blocks: (B:1012:0x1873, B:560:0x1890, B:562:0x1896, B:563:0x189f, B:565:0x18a5, B:567:0x18b1, B:568:0x18b6, B:572:0x18c4, B:576:0x18c8, B:578:0x18ce, B:579:0x18e4, B:581:0x1944, B:583:0x1948, B:585:0x194c, B:587:0x1954, B:589:0x195a, B:599:0x19e6, B:601:0x1a30, B:602:0x1a4b, B:604:0x1a50, B:606:0x1a58, B:617:0x1a92, B:619:0x1ab9, B:621:0x1aee, B:633:0x1b2d, B:635:0x1b40, B:637:0x1b45, B:642:0x1b9e, B:661:0x1d09, B:663:0x1d1d, B:664:0x1d22, B:665:0x1d32, B:667:0x1d38, B:669:0x1d46, B:670:0x1d48, B:672:0x1d4e, B:673:0x1d53, B:677:0x1d61, B:681:0x1d67, B:683:0x1db3, B:689:0x1dfe, B:692:0x1e5c, B:694:0x1e70, B:697:0x1e7c, B:698:0x1ec1, B:700:0x1ec7, B:704:0x1ede, B:707:0x1ee1, B:710:0x1efa, B:712:0x1f17, B:713:0x1f2d, B:715:0x1f33, B:718:0x1f49, B:720:0x1f51, B:721:0x1f58, B:735:0x1f64, B:730:0x1f6d, B:743:0x1f72, B:746:0x1f85, B:748:0x1fb1, B:752:0x1fe1, B:753:0x2003, B:756:0x203d, B:758:0x205d, B:760:0x2061, B:761:0x2089, B:762:0x2092, B:764:0x2098, B:766:0x20a7, B:768:0x21d2, B:769:0x215c, B:772:0x21d9, B:774:0x220b, B:777:0x2211, B:780:0x2250, B:783:0x22ab, B:786:0x230e, B:792:0x2332, B:794:0x2381, B:799:0x2399, B:812:0x24c3, B:814:0x24c7, B:815:0x24fb, B:817:0x250a, B:818:0x2528, B:820:0x259a, B:821:0x25af, B:823:0x261e, B:824:0x262f, B:826:0x2662, B:827:0x2677, B:952:0x24a9, B:961:0x2317, B:962:0x2303, B:964:0x224c, B:965:0x207e, B:967:0x2082, B:972:0x1ffa, B:973:0x1e06, B:975:0x1e22, B:976:0x1e3f, B:644:0x1bcd, B:646:0x1be0, B:649:0x1beb, B:652:0x1bfc, B:654:0x1c14, B:658:0x1ca9, B:980:0x1c66, B:985:0x1b55, B:998:0x1a44), top: B:559:0x1890 }] */
    /* JADX WARN: Removed duplicated region for block: B:686:0x1df9  */
    /* JADX WARN: Removed duplicated region for block: B:692:0x1e5c A[Catch: Exception -> 0x2c33, TryCatch #30 {Exception -> 0x2c33, blocks: (B:1012:0x1873, B:560:0x1890, B:562:0x1896, B:563:0x189f, B:565:0x18a5, B:567:0x18b1, B:568:0x18b6, B:572:0x18c4, B:576:0x18c8, B:578:0x18ce, B:579:0x18e4, B:581:0x1944, B:583:0x1948, B:585:0x194c, B:587:0x1954, B:589:0x195a, B:599:0x19e6, B:601:0x1a30, B:602:0x1a4b, B:604:0x1a50, B:606:0x1a58, B:617:0x1a92, B:619:0x1ab9, B:621:0x1aee, B:633:0x1b2d, B:635:0x1b40, B:637:0x1b45, B:642:0x1b9e, B:661:0x1d09, B:663:0x1d1d, B:664:0x1d22, B:665:0x1d32, B:667:0x1d38, B:669:0x1d46, B:670:0x1d48, B:672:0x1d4e, B:673:0x1d53, B:677:0x1d61, B:681:0x1d67, B:683:0x1db3, B:689:0x1dfe, B:692:0x1e5c, B:694:0x1e70, B:697:0x1e7c, B:698:0x1ec1, B:700:0x1ec7, B:704:0x1ede, B:707:0x1ee1, B:710:0x1efa, B:712:0x1f17, B:713:0x1f2d, B:715:0x1f33, B:718:0x1f49, B:720:0x1f51, B:721:0x1f58, B:735:0x1f64, B:730:0x1f6d, B:743:0x1f72, B:746:0x1f85, B:748:0x1fb1, B:752:0x1fe1, B:753:0x2003, B:756:0x203d, B:758:0x205d, B:760:0x2061, B:761:0x2089, B:762:0x2092, B:764:0x2098, B:766:0x20a7, B:768:0x21d2, B:769:0x215c, B:772:0x21d9, B:774:0x220b, B:777:0x2211, B:780:0x2250, B:783:0x22ab, B:786:0x230e, B:792:0x2332, B:794:0x2381, B:799:0x2399, B:812:0x24c3, B:814:0x24c7, B:815:0x24fb, B:817:0x250a, B:818:0x2528, B:820:0x259a, B:821:0x25af, B:823:0x261e, B:824:0x262f, B:826:0x2662, B:827:0x2677, B:952:0x24a9, B:961:0x2317, B:962:0x2303, B:964:0x224c, B:965:0x207e, B:967:0x2082, B:972:0x1ffa, B:973:0x1e06, B:975:0x1e22, B:976:0x1e3f, B:644:0x1bcd, B:646:0x1be0, B:649:0x1beb, B:652:0x1bfc, B:654:0x1c14, B:658:0x1ca9, B:980:0x1c66, B:985:0x1b55, B:998:0x1a44), top: B:559:0x1890 }] */
    /* JADX WARN: Removed duplicated region for block: B:755:0x203a  */
    /* JADX WARN: Removed duplicated region for block: B:758:0x205d A[Catch: Exception -> 0x2c33, TryCatch #30 {Exception -> 0x2c33, blocks: (B:1012:0x1873, B:560:0x1890, B:562:0x1896, B:563:0x189f, B:565:0x18a5, B:567:0x18b1, B:568:0x18b6, B:572:0x18c4, B:576:0x18c8, B:578:0x18ce, B:579:0x18e4, B:581:0x1944, B:583:0x1948, B:585:0x194c, B:587:0x1954, B:589:0x195a, B:599:0x19e6, B:601:0x1a30, B:602:0x1a4b, B:604:0x1a50, B:606:0x1a58, B:617:0x1a92, B:619:0x1ab9, B:621:0x1aee, B:633:0x1b2d, B:635:0x1b40, B:637:0x1b45, B:642:0x1b9e, B:661:0x1d09, B:663:0x1d1d, B:664:0x1d22, B:665:0x1d32, B:667:0x1d38, B:669:0x1d46, B:670:0x1d48, B:672:0x1d4e, B:673:0x1d53, B:677:0x1d61, B:681:0x1d67, B:683:0x1db3, B:689:0x1dfe, B:692:0x1e5c, B:694:0x1e70, B:697:0x1e7c, B:698:0x1ec1, B:700:0x1ec7, B:704:0x1ede, B:707:0x1ee1, B:710:0x1efa, B:712:0x1f17, B:713:0x1f2d, B:715:0x1f33, B:718:0x1f49, B:720:0x1f51, B:721:0x1f58, B:735:0x1f64, B:730:0x1f6d, B:743:0x1f72, B:746:0x1f85, B:748:0x1fb1, B:752:0x1fe1, B:753:0x2003, B:756:0x203d, B:758:0x205d, B:760:0x2061, B:761:0x2089, B:762:0x2092, B:764:0x2098, B:766:0x20a7, B:768:0x21d2, B:769:0x215c, B:772:0x21d9, B:774:0x220b, B:777:0x2211, B:780:0x2250, B:783:0x22ab, B:786:0x230e, B:792:0x2332, B:794:0x2381, B:799:0x2399, B:812:0x24c3, B:814:0x24c7, B:815:0x24fb, B:817:0x250a, B:818:0x2528, B:820:0x259a, B:821:0x25af, B:823:0x261e, B:824:0x262f, B:826:0x2662, B:827:0x2677, B:952:0x24a9, B:961:0x2317, B:962:0x2303, B:964:0x224c, B:965:0x207e, B:967:0x2082, B:972:0x1ffa, B:973:0x1e06, B:975:0x1e22, B:976:0x1e3f, B:644:0x1bcd, B:646:0x1be0, B:649:0x1beb, B:652:0x1bfc, B:654:0x1c14, B:658:0x1ca9, B:980:0x1c66, B:985:0x1b55, B:998:0x1a44), top: B:559:0x1890 }] */
    /* JADX WARN: Removed duplicated region for block: B:764:0x2098 A[Catch: Exception -> 0x2c33, TryCatch #30 {Exception -> 0x2c33, blocks: (B:1012:0x1873, B:560:0x1890, B:562:0x1896, B:563:0x189f, B:565:0x18a5, B:567:0x18b1, B:568:0x18b6, B:572:0x18c4, B:576:0x18c8, B:578:0x18ce, B:579:0x18e4, B:581:0x1944, B:583:0x1948, B:585:0x194c, B:587:0x1954, B:589:0x195a, B:599:0x19e6, B:601:0x1a30, B:602:0x1a4b, B:604:0x1a50, B:606:0x1a58, B:617:0x1a92, B:619:0x1ab9, B:621:0x1aee, B:633:0x1b2d, B:635:0x1b40, B:637:0x1b45, B:642:0x1b9e, B:661:0x1d09, B:663:0x1d1d, B:664:0x1d22, B:665:0x1d32, B:667:0x1d38, B:669:0x1d46, B:670:0x1d48, B:672:0x1d4e, B:673:0x1d53, B:677:0x1d61, B:681:0x1d67, B:683:0x1db3, B:689:0x1dfe, B:692:0x1e5c, B:694:0x1e70, B:697:0x1e7c, B:698:0x1ec1, B:700:0x1ec7, B:704:0x1ede, B:707:0x1ee1, B:710:0x1efa, B:712:0x1f17, B:713:0x1f2d, B:715:0x1f33, B:718:0x1f49, B:720:0x1f51, B:721:0x1f58, B:735:0x1f64, B:730:0x1f6d, B:743:0x1f72, B:746:0x1f85, B:748:0x1fb1, B:752:0x1fe1, B:753:0x2003, B:756:0x203d, B:758:0x205d, B:760:0x2061, B:761:0x2089, B:762:0x2092, B:764:0x2098, B:766:0x20a7, B:768:0x21d2, B:769:0x215c, B:772:0x21d9, B:774:0x220b, B:777:0x2211, B:780:0x2250, B:783:0x22ab, B:786:0x230e, B:792:0x2332, B:794:0x2381, B:799:0x2399, B:812:0x24c3, B:814:0x24c7, B:815:0x24fb, B:817:0x250a, B:818:0x2528, B:820:0x259a, B:821:0x25af, B:823:0x261e, B:824:0x262f, B:826:0x2662, B:827:0x2677, B:952:0x24a9, B:961:0x2317, B:962:0x2303, B:964:0x224c, B:965:0x207e, B:967:0x2082, B:972:0x1ffa, B:973:0x1e06, B:975:0x1e22, B:976:0x1e3f, B:644:0x1bcd, B:646:0x1be0, B:649:0x1beb, B:652:0x1bfc, B:654:0x1c14, B:658:0x1ca9, B:980:0x1c66, B:985:0x1b55, B:998:0x1a44), top: B:559:0x1890 }] */
    /* JADX WARN: Removed duplicated region for block: B:774:0x220b A[Catch: Exception -> 0x2c33, TryCatch #30 {Exception -> 0x2c33, blocks: (B:1012:0x1873, B:560:0x1890, B:562:0x1896, B:563:0x189f, B:565:0x18a5, B:567:0x18b1, B:568:0x18b6, B:572:0x18c4, B:576:0x18c8, B:578:0x18ce, B:579:0x18e4, B:581:0x1944, B:583:0x1948, B:585:0x194c, B:587:0x1954, B:589:0x195a, B:599:0x19e6, B:601:0x1a30, B:602:0x1a4b, B:604:0x1a50, B:606:0x1a58, B:617:0x1a92, B:619:0x1ab9, B:621:0x1aee, B:633:0x1b2d, B:635:0x1b40, B:637:0x1b45, B:642:0x1b9e, B:661:0x1d09, B:663:0x1d1d, B:664:0x1d22, B:665:0x1d32, B:667:0x1d38, B:669:0x1d46, B:670:0x1d48, B:672:0x1d4e, B:673:0x1d53, B:677:0x1d61, B:681:0x1d67, B:683:0x1db3, B:689:0x1dfe, B:692:0x1e5c, B:694:0x1e70, B:697:0x1e7c, B:698:0x1ec1, B:700:0x1ec7, B:704:0x1ede, B:707:0x1ee1, B:710:0x1efa, B:712:0x1f17, B:713:0x1f2d, B:715:0x1f33, B:718:0x1f49, B:720:0x1f51, B:721:0x1f58, B:735:0x1f64, B:730:0x1f6d, B:743:0x1f72, B:746:0x1f85, B:748:0x1fb1, B:752:0x1fe1, B:753:0x2003, B:756:0x203d, B:758:0x205d, B:760:0x2061, B:761:0x2089, B:762:0x2092, B:764:0x2098, B:766:0x20a7, B:768:0x21d2, B:769:0x215c, B:772:0x21d9, B:774:0x220b, B:777:0x2211, B:780:0x2250, B:783:0x22ab, B:786:0x230e, B:792:0x2332, B:794:0x2381, B:799:0x2399, B:812:0x24c3, B:814:0x24c7, B:815:0x24fb, B:817:0x250a, B:818:0x2528, B:820:0x259a, B:821:0x25af, B:823:0x261e, B:824:0x262f, B:826:0x2662, B:827:0x2677, B:952:0x24a9, B:961:0x2317, B:962:0x2303, B:964:0x224c, B:965:0x207e, B:967:0x2082, B:972:0x1ffa, B:973:0x1e06, B:975:0x1e22, B:976:0x1e3f, B:644:0x1bcd, B:646:0x1be0, B:649:0x1beb, B:652:0x1bfc, B:654:0x1c14, B:658:0x1ca9, B:980:0x1c66, B:985:0x1b55, B:998:0x1a44), top: B:559:0x1890 }] */
    /* JADX WARN: Removed duplicated region for block: B:777:0x2211 A[Catch: Exception -> 0x2c33, TryCatch #30 {Exception -> 0x2c33, blocks: (B:1012:0x1873, B:560:0x1890, B:562:0x1896, B:563:0x189f, B:565:0x18a5, B:567:0x18b1, B:568:0x18b6, B:572:0x18c4, B:576:0x18c8, B:578:0x18ce, B:579:0x18e4, B:581:0x1944, B:583:0x1948, B:585:0x194c, B:587:0x1954, B:589:0x195a, B:599:0x19e6, B:601:0x1a30, B:602:0x1a4b, B:604:0x1a50, B:606:0x1a58, B:617:0x1a92, B:619:0x1ab9, B:621:0x1aee, B:633:0x1b2d, B:635:0x1b40, B:637:0x1b45, B:642:0x1b9e, B:661:0x1d09, B:663:0x1d1d, B:664:0x1d22, B:665:0x1d32, B:667:0x1d38, B:669:0x1d46, B:670:0x1d48, B:672:0x1d4e, B:673:0x1d53, B:677:0x1d61, B:681:0x1d67, B:683:0x1db3, B:689:0x1dfe, B:692:0x1e5c, B:694:0x1e70, B:697:0x1e7c, B:698:0x1ec1, B:700:0x1ec7, B:704:0x1ede, B:707:0x1ee1, B:710:0x1efa, B:712:0x1f17, B:713:0x1f2d, B:715:0x1f33, B:718:0x1f49, B:720:0x1f51, B:721:0x1f58, B:735:0x1f64, B:730:0x1f6d, B:743:0x1f72, B:746:0x1f85, B:748:0x1fb1, B:752:0x1fe1, B:753:0x2003, B:756:0x203d, B:758:0x205d, B:760:0x2061, B:761:0x2089, B:762:0x2092, B:764:0x2098, B:766:0x20a7, B:768:0x21d2, B:769:0x215c, B:772:0x21d9, B:774:0x220b, B:777:0x2211, B:780:0x2250, B:783:0x22ab, B:786:0x230e, B:792:0x2332, B:794:0x2381, B:799:0x2399, B:812:0x24c3, B:814:0x24c7, B:815:0x24fb, B:817:0x250a, B:818:0x2528, B:820:0x259a, B:821:0x25af, B:823:0x261e, B:824:0x262f, B:826:0x2662, B:827:0x2677, B:952:0x24a9, B:961:0x2317, B:962:0x2303, B:964:0x224c, B:965:0x207e, B:967:0x2082, B:972:0x1ffa, B:973:0x1e06, B:975:0x1e22, B:976:0x1e3f, B:644:0x1bcd, B:646:0x1be0, B:649:0x1beb, B:652:0x1bfc, B:654:0x1c14, B:658:0x1ca9, B:980:0x1c66, B:985:0x1b55, B:998:0x1a44), top: B:559:0x1890 }] */
    /* JADX WARN: Removed duplicated region for block: B:814:0x24c7 A[Catch: Exception -> 0x2c33, TryCatch #30 {Exception -> 0x2c33, blocks: (B:1012:0x1873, B:560:0x1890, B:562:0x1896, B:563:0x189f, B:565:0x18a5, B:567:0x18b1, B:568:0x18b6, B:572:0x18c4, B:576:0x18c8, B:578:0x18ce, B:579:0x18e4, B:581:0x1944, B:583:0x1948, B:585:0x194c, B:587:0x1954, B:589:0x195a, B:599:0x19e6, B:601:0x1a30, B:602:0x1a4b, B:604:0x1a50, B:606:0x1a58, B:617:0x1a92, B:619:0x1ab9, B:621:0x1aee, B:633:0x1b2d, B:635:0x1b40, B:637:0x1b45, B:642:0x1b9e, B:661:0x1d09, B:663:0x1d1d, B:664:0x1d22, B:665:0x1d32, B:667:0x1d38, B:669:0x1d46, B:670:0x1d48, B:672:0x1d4e, B:673:0x1d53, B:677:0x1d61, B:681:0x1d67, B:683:0x1db3, B:689:0x1dfe, B:692:0x1e5c, B:694:0x1e70, B:697:0x1e7c, B:698:0x1ec1, B:700:0x1ec7, B:704:0x1ede, B:707:0x1ee1, B:710:0x1efa, B:712:0x1f17, B:713:0x1f2d, B:715:0x1f33, B:718:0x1f49, B:720:0x1f51, B:721:0x1f58, B:735:0x1f64, B:730:0x1f6d, B:743:0x1f72, B:746:0x1f85, B:748:0x1fb1, B:752:0x1fe1, B:753:0x2003, B:756:0x203d, B:758:0x205d, B:760:0x2061, B:761:0x2089, B:762:0x2092, B:764:0x2098, B:766:0x20a7, B:768:0x21d2, B:769:0x215c, B:772:0x21d9, B:774:0x220b, B:777:0x2211, B:780:0x2250, B:783:0x22ab, B:786:0x230e, B:792:0x2332, B:794:0x2381, B:799:0x2399, B:812:0x24c3, B:814:0x24c7, B:815:0x24fb, B:817:0x250a, B:818:0x2528, B:820:0x259a, B:821:0x25af, B:823:0x261e, B:824:0x262f, B:826:0x2662, B:827:0x2677, B:952:0x24a9, B:961:0x2317, B:962:0x2303, B:964:0x224c, B:965:0x207e, B:967:0x2082, B:972:0x1ffa, B:973:0x1e06, B:975:0x1e22, B:976:0x1e3f, B:644:0x1bcd, B:646:0x1be0, B:649:0x1beb, B:652:0x1bfc, B:654:0x1c14, B:658:0x1ca9, B:980:0x1c66, B:985:0x1b55, B:998:0x1a44), top: B:559:0x1890 }] */
    /* JADX WARN: Removed duplicated region for block: B:815:0x24fb A[Catch: Exception -> 0x2c33, TryCatch #30 {Exception -> 0x2c33, blocks: (B:1012:0x1873, B:560:0x1890, B:562:0x1896, B:563:0x189f, B:565:0x18a5, B:567:0x18b1, B:568:0x18b6, B:572:0x18c4, B:576:0x18c8, B:578:0x18ce, B:579:0x18e4, B:581:0x1944, B:583:0x1948, B:585:0x194c, B:587:0x1954, B:589:0x195a, B:599:0x19e6, B:601:0x1a30, B:602:0x1a4b, B:604:0x1a50, B:606:0x1a58, B:617:0x1a92, B:619:0x1ab9, B:621:0x1aee, B:633:0x1b2d, B:635:0x1b40, B:637:0x1b45, B:642:0x1b9e, B:661:0x1d09, B:663:0x1d1d, B:664:0x1d22, B:665:0x1d32, B:667:0x1d38, B:669:0x1d46, B:670:0x1d48, B:672:0x1d4e, B:673:0x1d53, B:677:0x1d61, B:681:0x1d67, B:683:0x1db3, B:689:0x1dfe, B:692:0x1e5c, B:694:0x1e70, B:697:0x1e7c, B:698:0x1ec1, B:700:0x1ec7, B:704:0x1ede, B:707:0x1ee1, B:710:0x1efa, B:712:0x1f17, B:713:0x1f2d, B:715:0x1f33, B:718:0x1f49, B:720:0x1f51, B:721:0x1f58, B:735:0x1f64, B:730:0x1f6d, B:743:0x1f72, B:746:0x1f85, B:748:0x1fb1, B:752:0x1fe1, B:753:0x2003, B:756:0x203d, B:758:0x205d, B:760:0x2061, B:761:0x2089, B:762:0x2092, B:764:0x2098, B:766:0x20a7, B:768:0x21d2, B:769:0x215c, B:772:0x21d9, B:774:0x220b, B:777:0x2211, B:780:0x2250, B:783:0x22ab, B:786:0x230e, B:792:0x2332, B:794:0x2381, B:799:0x2399, B:812:0x24c3, B:814:0x24c7, B:815:0x24fb, B:817:0x250a, B:818:0x2528, B:820:0x259a, B:821:0x25af, B:823:0x261e, B:824:0x262f, B:826:0x2662, B:827:0x2677, B:952:0x24a9, B:961:0x2317, B:962:0x2303, B:964:0x224c, B:965:0x207e, B:967:0x2082, B:972:0x1ffa, B:973:0x1e06, B:975:0x1e22, B:976:0x1e3f, B:644:0x1bcd, B:646:0x1be0, B:649:0x1beb, B:652:0x1bfc, B:654:0x1c14, B:658:0x1ca9, B:980:0x1c66, B:985:0x1b55, B:998:0x1a44), top: B:559:0x1890 }] */
    /* JADX WARN: Removed duplicated region for block: B:92:0x04ae A[Catch: Exception -> 0x2c61, TRY_ENTER, TryCatch #9 {Exception -> 0x2c61, blocks: (B:1318:0x0342, B:67:0x03ab, B:69:0x03b2, B:70:0x03b9, B:72:0x03c3, B:74:0x03e1, B:77:0x03ef, B:80:0x0419, B:89:0x04a4, B:92:0x04ae, B:94:0x04bc, B:95:0x04be, B:97:0x04ca, B:99:0x04d0, B:100:0x04f9, B:103:0x0556, B:105:0x055e, B:106:0x0567, B:108:0x0578, B:109:0x058e, B:111:0x05dc, B:113:0x05e8, B:117:0x05f8, B:119:0x0602, B:120:0x060e, B:123:0x061e, B:125:0x0624, B:146:0x066a, B:148:0x06d4, B:150:0x0702, B:152:0x071c, B:153:0x071e, B:156:0x074f, B:158:0x0753, B:159:0x0773, B:162:0x077c, B:164:0x07cc, B:166:0x07d5, B:187:0x0811, B:189:0x0818, B:190:0x0831, B:193:0x0866, B:194:0x0889, B:195:0x0896, B:197:0x089c, B:199:0x08ac, B:201:0x08b2, B:202:0x08be, B:206:0x0aca, B:211:0x0ad9, B:213:0x0ae5, B:216:0x0b35, B:218:0x0b3c, B:219:0x0b4a, B:221:0x0b50, B:227:0x0b81, B:239:0x0c15, B:242:0x0c2a, B:252:0x0c75, B:256:0x0c9b, B:258:0x0ca1, B:260:0x0ca7, B:264:0x0cc7, B:266:0x0cd9, B:268:0x0ce1, B:270:0x0ce7, B:274:0x0cf2, B:278:0x0cff, B:280:0x0d05, B:282:0x0d0a, B:285:0x0d20, B:287:0x0d29, B:289:0x0d2d, B:290:0x0d3a, B:292:0x0d5c, B:295:0x0d87, B:298:0x0dd7, B:300:0x0dfa, B:302:0x0e20, B:303:0x0e5c, B:305:0x0e76, B:306:0x0e8b, B:308:0x0f00, B:312:0x0f08, B:314:0x0f1c, B:317:0x0f45, B:324:0x0f6f, B:327:0x0f79, B:1165:0x0f52, B:1166:0x0f37, B:1173:0x0ea5, B:1176:0x0d15, B:1181:0x0ec6, B:1189:0x0bfb, B:1248:0x0a9e, B:1302:0x048a, B:1309:0x03eb), top: B:1317:0x0342 }] */
    /* JADX WARN: Removed duplicated region for block: B:967:0x2082 A[Catch: Exception -> 0x2c33, TryCatch #30 {Exception -> 0x2c33, blocks: (B:1012:0x1873, B:560:0x1890, B:562:0x1896, B:563:0x189f, B:565:0x18a5, B:567:0x18b1, B:568:0x18b6, B:572:0x18c4, B:576:0x18c8, B:578:0x18ce, B:579:0x18e4, B:581:0x1944, B:583:0x1948, B:585:0x194c, B:587:0x1954, B:589:0x195a, B:599:0x19e6, B:601:0x1a30, B:602:0x1a4b, B:604:0x1a50, B:606:0x1a58, B:617:0x1a92, B:619:0x1ab9, B:621:0x1aee, B:633:0x1b2d, B:635:0x1b40, B:637:0x1b45, B:642:0x1b9e, B:661:0x1d09, B:663:0x1d1d, B:664:0x1d22, B:665:0x1d32, B:667:0x1d38, B:669:0x1d46, B:670:0x1d48, B:672:0x1d4e, B:673:0x1d53, B:677:0x1d61, B:681:0x1d67, B:683:0x1db3, B:689:0x1dfe, B:692:0x1e5c, B:694:0x1e70, B:697:0x1e7c, B:698:0x1ec1, B:700:0x1ec7, B:704:0x1ede, B:707:0x1ee1, B:710:0x1efa, B:712:0x1f17, B:713:0x1f2d, B:715:0x1f33, B:718:0x1f49, B:720:0x1f51, B:721:0x1f58, B:735:0x1f64, B:730:0x1f6d, B:743:0x1f72, B:746:0x1f85, B:748:0x1fb1, B:752:0x1fe1, B:753:0x2003, B:756:0x203d, B:758:0x205d, B:760:0x2061, B:761:0x2089, B:762:0x2092, B:764:0x2098, B:766:0x20a7, B:768:0x21d2, B:769:0x215c, B:772:0x21d9, B:774:0x220b, B:777:0x2211, B:780:0x2250, B:783:0x22ab, B:786:0x230e, B:792:0x2332, B:794:0x2381, B:799:0x2399, B:812:0x24c3, B:814:0x24c7, B:815:0x24fb, B:817:0x250a, B:818:0x2528, B:820:0x259a, B:821:0x25af, B:823:0x261e, B:824:0x262f, B:826:0x2662, B:827:0x2677, B:952:0x24a9, B:961:0x2317, B:962:0x2303, B:964:0x224c, B:965:0x207e, B:967:0x2082, B:972:0x1ffa, B:973:0x1e06, B:975:0x1e22, B:976:0x1e3f, B:644:0x1bcd, B:646:0x1be0, B:649:0x1beb, B:652:0x1bfc, B:654:0x1c14, B:658:0x1ca9, B:980:0x1c66, B:985:0x1b55, B:998:0x1a44), top: B:559:0x1890 }] */
    /* JADX WARN: Removed duplicated region for block: B:968:0x203b  */
    /* JADX WARN: Removed duplicated region for block: B:972:0x1ffa A[Catch: Exception -> 0x2c33, TryCatch #30 {Exception -> 0x2c33, blocks: (B:1012:0x1873, B:560:0x1890, B:562:0x1896, B:563:0x189f, B:565:0x18a5, B:567:0x18b1, B:568:0x18b6, B:572:0x18c4, B:576:0x18c8, B:578:0x18ce, B:579:0x18e4, B:581:0x1944, B:583:0x1948, B:585:0x194c, B:587:0x1954, B:589:0x195a, B:599:0x19e6, B:601:0x1a30, B:602:0x1a4b, B:604:0x1a50, B:606:0x1a58, B:617:0x1a92, B:619:0x1ab9, B:621:0x1aee, B:633:0x1b2d, B:635:0x1b40, B:637:0x1b45, B:642:0x1b9e, B:661:0x1d09, B:663:0x1d1d, B:664:0x1d22, B:665:0x1d32, B:667:0x1d38, B:669:0x1d46, B:670:0x1d48, B:672:0x1d4e, B:673:0x1d53, B:677:0x1d61, B:681:0x1d67, B:683:0x1db3, B:689:0x1dfe, B:692:0x1e5c, B:694:0x1e70, B:697:0x1e7c, B:698:0x1ec1, B:700:0x1ec7, B:704:0x1ede, B:707:0x1ee1, B:710:0x1efa, B:712:0x1f17, B:713:0x1f2d, B:715:0x1f33, B:718:0x1f49, B:720:0x1f51, B:721:0x1f58, B:735:0x1f64, B:730:0x1f6d, B:743:0x1f72, B:746:0x1f85, B:748:0x1fb1, B:752:0x1fe1, B:753:0x2003, B:756:0x203d, B:758:0x205d, B:760:0x2061, B:761:0x2089, B:762:0x2092, B:764:0x2098, B:766:0x20a7, B:768:0x21d2, B:769:0x215c, B:772:0x21d9, B:774:0x220b, B:777:0x2211, B:780:0x2250, B:783:0x22ab, B:786:0x230e, B:792:0x2332, B:794:0x2381, B:799:0x2399, B:812:0x24c3, B:814:0x24c7, B:815:0x24fb, B:817:0x250a, B:818:0x2528, B:820:0x259a, B:821:0x25af, B:823:0x261e, B:824:0x262f, B:826:0x2662, B:827:0x2677, B:952:0x24a9, B:961:0x2317, B:962:0x2303, B:964:0x224c, B:965:0x207e, B:967:0x2082, B:972:0x1ffa, B:973:0x1e06, B:975:0x1e22, B:976:0x1e3f, B:644:0x1bcd, B:646:0x1be0, B:649:0x1beb, B:652:0x1bfc, B:654:0x1c14, B:658:0x1ca9, B:980:0x1c66, B:985:0x1b55, B:998:0x1a44), top: B:559:0x1890 }] */
    /* JADX WARN: Removed duplicated region for block: B:975:0x1e22 A[Catch: Exception -> 0x2c33, TryCatch #30 {Exception -> 0x2c33, blocks: (B:1012:0x1873, B:560:0x1890, B:562:0x1896, B:563:0x189f, B:565:0x18a5, B:567:0x18b1, B:568:0x18b6, B:572:0x18c4, B:576:0x18c8, B:578:0x18ce, B:579:0x18e4, B:581:0x1944, B:583:0x1948, B:585:0x194c, B:587:0x1954, B:589:0x195a, B:599:0x19e6, B:601:0x1a30, B:602:0x1a4b, B:604:0x1a50, B:606:0x1a58, B:617:0x1a92, B:619:0x1ab9, B:621:0x1aee, B:633:0x1b2d, B:635:0x1b40, B:637:0x1b45, B:642:0x1b9e, B:661:0x1d09, B:663:0x1d1d, B:664:0x1d22, B:665:0x1d32, B:667:0x1d38, B:669:0x1d46, B:670:0x1d48, B:672:0x1d4e, B:673:0x1d53, B:677:0x1d61, B:681:0x1d67, B:683:0x1db3, B:689:0x1dfe, B:692:0x1e5c, B:694:0x1e70, B:697:0x1e7c, B:698:0x1ec1, B:700:0x1ec7, B:704:0x1ede, B:707:0x1ee1, B:710:0x1efa, B:712:0x1f17, B:713:0x1f2d, B:715:0x1f33, B:718:0x1f49, B:720:0x1f51, B:721:0x1f58, B:735:0x1f64, B:730:0x1f6d, B:743:0x1f72, B:746:0x1f85, B:748:0x1fb1, B:752:0x1fe1, B:753:0x2003, B:756:0x203d, B:758:0x205d, B:760:0x2061, B:761:0x2089, B:762:0x2092, B:764:0x2098, B:766:0x20a7, B:768:0x21d2, B:769:0x215c, B:772:0x21d9, B:774:0x220b, B:777:0x2211, B:780:0x2250, B:783:0x22ab, B:786:0x230e, B:792:0x2332, B:794:0x2381, B:799:0x2399, B:812:0x24c3, B:814:0x24c7, B:815:0x24fb, B:817:0x250a, B:818:0x2528, B:820:0x259a, B:821:0x25af, B:823:0x261e, B:824:0x262f, B:826:0x2662, B:827:0x2677, B:952:0x24a9, B:961:0x2317, B:962:0x2303, B:964:0x224c, B:965:0x207e, B:967:0x2082, B:972:0x1ffa, B:973:0x1e06, B:975:0x1e22, B:976:0x1e3f, B:644:0x1bcd, B:646:0x1be0, B:649:0x1beb, B:652:0x1bfc, B:654:0x1c14, B:658:0x1ca9, B:980:0x1c66, B:985:0x1b55, B:998:0x1a44), top: B:559:0x1890 }] */
    /* JADX WARN: Removed duplicated region for block: B:977:0x1e3d  */
    /* JADX WARN: Removed duplicated region for block: B:978:0x1df3  */
    /* JADX WARN: Removed duplicated region for block: B:983:0x1bbf A[SYNTHETIC] */
    /* JADX WARN: Removed duplicated region for block: B:986:0x1b96  */
    /* JADX WARN: Type inference failed for: r0v35, types: [org.json.JSONObject] */
    /* JADX WARN: Type inference failed for: r10v33, types: [java.lang.StringBuilder] */
    /* JADX WARN: Type inference failed for: r11v104, types: [java.lang.Integer] */
    /* JADX WARN: Type inference failed for: r11v106, types: [java.lang.String] */
    /* JADX WARN: Type inference failed for: r11v110, types: [java.lang.String] */
    /* JADX WARN: Type inference failed for: r12v18 */
    /* JADX WARN: Type inference failed for: r12v19 */
    /* JADX WARN: Type inference failed for: r12v20 */
    /* JADX WARN: Type inference failed for: r12v22 */
    /* JADX WARN: Type inference failed for: r12v23 */
    /* JADX WARN: Type inference failed for: r12v24 */
    /* JADX WARN: Type inference failed for: r12v26 */
    /* JADX WARN: Type inference failed for: r12v83 */
    /* JADX WARN: Type inference failed for: r12v84 */
    /* JADX WARN: Type inference failed for: r13v142, types: [java.lang.StringBuilder] */
    /* JADX WARN: Type inference failed for: r15v19 */
    /* JADX WARN: Type inference failed for: r15v20, types: [java.lang.String] */
    /* JADX WARN: Type inference failed for: r15v23 */
    /* JADX WARN: Type inference failed for: r15v51, types: [java.lang.StringBuilder] */
    /* JADX WARN: Type inference failed for: r26v19, types: [double[]] */
    /* JADX WARN: Type inference failed for: r26v45 */
    /* JADX WARN: Type inference failed for: r26v46 */
    /* JADX WARN: Type inference failed for: r26v47 */
    /* JADX WARN: Type inference failed for: r2v318, types: [java.lang.Object[]] */
    /* JADX WARN: Type inference failed for: r2v362, types: [org.json.JSONObject] */
    /* JADX WARN: Type inference failed for: r2v44, types: [double[]] */
    /* JADX WARN: Type inference failed for: r2v73, types: [double] */
    /* JADX WARN: Type inference failed for: r2v74 */
    /* JADX WARN: Type inference failed for: r2v75 */
    /* JADX WARN: Type inference failed for: r38v0 */
    /* JADX WARN: Type inference failed for: r38v1 */
    /* JADX WARN: Type inference failed for: r38v19 */
    /* JADX WARN: Type inference failed for: r39v6 */
    /* JADX WARN: Type inference failed for: r39v7 */
    /* JADX WARN: Type inference failed for: r39v8 */
    /* JADX WARN: Type inference failed for: r3v138, types: [int] */
    /* JADX WARN: Type inference failed for: r3v32, types: [java.util.Random] */
    /* JADX WARN: Type inference failed for: r3v76, types: [com.ledao.univ.Ledao$Log] */
    /* JADX WARN: Type inference failed for: r3v86, types: [int] */
    /* JADX WARN: Type inference failed for: r40v0, types: [double] */
    /* JADX WARN: Type inference failed for: r42v0, types: [double] */
    /* JADX WARN: Type inference failed for: r6v1 */
    /* JADX WARN: Type inference failed for: r6v169 */
    /* JADX WARN: Type inference failed for: r6v170 */
    /* JADX WARN: Type inference failed for: r6v188, types: [java.lang.String] */
    /* JADX WARN: Type inference failed for: r6v190, types: [java.lang.String] */
    /* JADX WARN: Type inference failed for: r6v196 */
    /* JADX WARN: Type inference failed for: r6v2, types: [com.ledao.univ.Ledao] */
    /* JADX WARN: Type inference failed for: r6v254 */
    /* JADX WARN: Type inference failed for: r6v255 */
    /* JADX WARN: Type inference failed for: r6v256 */
    /* JADX WARN: Type inference failed for: r6v257 */
    /* JADX WARN: Type inference failed for: r6v258 */
    /* JADX WARN: Type inference failed for: r6v34 */
    /* JADX WARN: Type inference failed for: r6v35 */
    /* JADX WARN: Type inference failed for: r6v36 */
    /* JADX WARN: Type inference failed for: r6v38 */
    /* JADX WARN: Type inference failed for: r6v4 */
    /* JADX WARN: Type inference failed for: r6v73, types: [long] */
    /* JADX WARN: Type inference failed for: r6v86 */
    /* JADX WARN: Type inference failed for: r7v196, types: [java.lang.String] */
    /* JADX WARN: Type inference failed for: r7v20, types: [double] */
    /* JADX WARN: Type inference failed for: r7v21 */
    /* JADX WARN: Type inference failed for: r7v218 */
    /* JADX WARN: Type inference failed for: r7v219 */
    /* JADX WARN: Type inference failed for: r7v22 */
    /* JADX WARN: Type inference failed for: r7v23 */
    /* JADX WARN: Type inference failed for: r7v25 */
    /* JADX WARN: Type inference failed for: r7v26 */
    /* JADX WARN: Type inference failed for: r7v27 */
    /* JADX WARN: Type inference failed for: r7v28 */
    /* ★★★ 2026-11-26：run() 原来是反编译失败留下的占位
       （"Method dump skipped, instructions count: 11477"）。
       这一万一千多条指令是整个跑步主循环：取时间 → 取跑区/打卡点 → beforeRunV260 →
       造轨迹 → 每 6 秒上报 step_info → 跑前/途中刷脸 → 结算。重新实现一遍风险太高
       （任何一处偏差都会让服务端判无效，或留下假的轨迹/成绩）。

       所以改成**复用 v1.0.65 原版那段已经实测跑通的字节码**：
         · work/legacy/classes2.dex = 原版 classes.dex 的副本，只把里面写死的
           /data/data/com.ledao.tester/... 原地改成了本 App 的路径
           （mklegacy.py：同字符数覆盖，dex 偏移一字节不动）；
         · 编译期靠 work/legacy/stub 里的签名占位认出 com.ledao.tester.Ledao；
         · 运行期 new 出来、把 ident 灌进去、直接调它的 run()。
       两个 Ledao 的 Log / Result / LogPt 签名逐字一致，所以回调能原样转回本类的
       Log（界面上的地图、小窗、进度照旧）。 */
    private volatile com.ledao.tester.Ledao legacy;

    /** 本校未注册刷脸服务时，这个开关立起来 —— 原版 run() 里那几个刷脸字段会被一直按着 */
    private volatile boolean faceKillWanted;

    /** 这一场拿到的本校规则（可能是 null / 只有内置兜底） */
    private volatile SchoolRule faceRule;
    /** ★ v5.0.27：规则里其余会影响提交口径的开关（gyroscope_type 等），起跑前交进来 */
    private volatile SchoolRule ruleExtra;

    public void applyRuleExtras(SchoolRule r) {
        this.ruleExtra = r;
    }

    /** 判定依据原文：服务端 is_register_face / is_check_face / is_face 回的是什么 */
    private static volatile String faceEvidence = "";

    /**
     * 静态门闩：**只由服务端返回值**决定 —— 实拉的 data 里 is_register_face / is_check_face /
     * is_face 三个都是 0（或都没下发）才立起来。任何本地写死的开关都不许拨它。
     */
    private static volatile boolean faceOffForSchool;

    /** 本校未注册刷脸服务 → 不核验、人脸日志静音（开关都在 FaceGate） */
    public static boolean faceQuietForSchool() {
        return FaceGate.off();
    }

    public com.ledao.univ.Ledao.Result run(double r111, double r113, double r115, double r117, double r119, double r121) {
        com.ledao.univ.Ledao.Result out = new com.ledao.univ.Ledao.Result();
        long t0 = System.currentTimeMillis();
        try {
            this.stopped = false;
            logFace("▶▶ [包装] run() 进入：needFace=" + this.needFace + "，服务端判定=" + faceEvidence
                    + "，ident 字段 " + this.ident.size() + " 个，legacy 类在不在=" + legacyClassOk());
            com.ledao.tester.Ledao leg = new com.ledao.tester.Ledao(new LegacyLog(this.log));
            leg.applyIdentity(new TreeMap<String, String>(this.ident));
            this.legacy = leg;
            /* ★ v5.0.27：把规则里的风控开关交给引擎（gyroscope_type 等；引擎等到 beforeRun 回包还会再读一次） */
            try {
                SchoolRule rx = this.ruleExtra;
                if (rx != null) {
                    legacyPut(leg, "gyroscopeType", rx.gyroOff() ? "0" : "1");
                    legacyPut(leg, "faceVerifyType", rx.faceVerifyType == null ? "1" : rx.faceVerifyType);
                }
            } catch (Throwable unusedRule) {
            }
            /* ★ 只有一种情况按开关：**服务端实拉回来的值说本校没注册刷脸服务**
               （is_register_face / is_check_face / is_face 三个都是 0 或没下发）。
               为什么必须从外面按：原版 run() 里那几个字段的初值是它构造函数里写死成 true 的，
               而「按 config 覆盖」那一节又只在 needFace=true 时才执行 —— 于是「没注册」的学校
               反而留着 faceStartStatus=true，照样去要 OSS 凭证、照样在起点卡「跑前人脸核验没过」
               把整场掐掉（登记令牌/心跳/三段上传一个都不发）。
               有返回值支持就按；没有实拉证据就一个字段都不碰，交给原版读服务端当场回的那份 data。 */
            boolean noFace = faceOffForSchool;
            if (noFace) {
                this.faceKillWanted = true;
                faceOffLegacy(leg);
                startFaceKeeper(leg);
                logFace("      [人脸] 服务端回 " + faceEvidence
                        + " → 本校未注册刷脸服务，已把原版那段写死的开关全部按掉（不该再出现 report/getOssSts、Run2/faceVerify；run_face_verify_id 传 0）");
            } else {
                this.faceKillWanted = false;
                logLine("      [人脸] 服务端回 " + faceEvidence + " → 刷脸开关不做任何手脚，照原版逻辑走");
            }
            /* ★★★ 2026-11-28：把「手上这条线」原样交给引擎 —— 以前只传起点，
               引擎自己又串出一条样条线，于是地图上画的是 A 线、跑出来的是 B 线。 */
            try {
                leg.fixedRoute = this.routePts;
                leg.fixedMust = this.routeMust;
                logLine("      [路线] 交给引擎：手绘 "
                        + (this.routePts == null ? "无" : this.routePts.size() + " 点")
                        + " · 必过点 "
                        + (this.routeMust == null ? "无" : this.routeMust.size() + " 个"));
            } catch (Throwable unused) {
            }
            com.ledao.tester.Ledao.Result r = leg.run(r111, r113, r115, r117, r119, r121);
            if (r != null) {
                out.ok = r.ok;
                out.recordId = r.recordId;
                out.distance = r.distance;
                out.usedTime = r.usedTime;
                out.detail = r.detail;
                out.message = r.message;
                out.reported = r.reported;
                out.frozenSec = r.frozenSec;
            }
            /* 服务端说没注册，却还是被人脸卡住 —— 那是原版 run() 自己又拨了开关（或服务端强推），
               把话说明白，测试的人一眼就知道该把 log 发回来。 */
            if (noFace && out.message != null
                    && (out.message.contains("人脸") || out.message.contains("刷脸"))) {
                logLine("⚠ [人脸] 服务端回 " + faceEvidence + "（= 本校未注册），这一场却还是被人脸卡住了："
                        + out.message + "（原版 run() 的开关被拨回去了，把这段日志发回来）");
            }
            /* 途中若续过期，令牌是在原版那份 ident 里换的 —— 搬回来，免得下次还拿旧的 */
            try {
                TreeMap<String, String> back = leg.ident();                if (back != null && !back.isEmpty()) {
                    this.ident.clear();
                    this.ident.putAll(back);
                }
            } catch (Throwable unused) {
            }
        } catch (Throwable th) {
            this.faceKillWanted = false;
            out.ok = false;
            out.message = "跑步线程出错：" + Err.one(th);
            try {
                this.log.log("❌ 跑步线程整个挂掉了：" + Err.one(th));
                for (String s : Err.full(th).split("\n")) {
                    this.log.log(s);
                }
            } catch (Throwable unused2) {
            }
        } finally {
            this.faceKillWanted = false;
            this.legacy = null;
            try {
                this.log.log(String.format(Locale.US, "      [主循环] 用时 %d ms", System.currentTimeMillis() - t0));
            } catch (Throwable unused3) {
            }
        }
        return out;
    }


    /** 原版字节码到底在不在（classes2.dex 有没有被 ART 认下来） */
    private static boolean legacyClassOk() {
        try {
            Class.forName("com.ledao.tester.Ledao");
            return true;
        } catch (Throwable th) {
            return false;
        }
    }

    /* ══════════════════════════════════════════════════════════════════
       服务端回「本校未注册刷脸服务」时 → 把原版（v1.0.65 字节码）那套开关按掉
       ──────────────────────────────────────────────────────────────────
       原版 com.ledao.tester.Ledao 的字段（从 classes2.dex 的 class_data 里读出来的）：
         boolean needFace / faceStartStatus / faceMiddleStatus / faceStopStatus / faceMiddleDone
         int     faceMiddleNum / faceMiddleDistance
         double  faceAtM
         String  faceConfig / faceVerifyId
       原版 run() 的源码（v1.0.65 Ledao.java）是这么写的：
           needFace = "1".equals(data.is_register_face)
                   || "1".equals(data.is_check_face) || "1".equals(data.is_face);
           if (needFace) { …按 run_face_verify_config 覆盖三个 status… }
           …
           if (faceStartStatus) { 跑前人脸核验 }      ← 只认 faceStartStatus，不认 needFace
       也就是说：**没注册的学校** needFace=false，于是「按 config 覆盖」那一段被整段跳过，
       faceStartStatus 还留着构造函数里写死的 true → 它照样去要 OSS 凭证、照样在起点
       卡「跑前人脸核验没过」把整场掐掉。这就是必须从外面按的原因。
       只有在「服务端实拉的值说没注册」时才会进这个分支；有返回值支持就按，
       没有返回值就不碰（见 applyFaceRule / run）。
       同一个进程里反射自己的类，不碰隐藏 API 限制。
       ══════════════════════════════════════════════════════════════════ */
    private static void legacyPut(Object obj, String str, Object value) {
        try {
            java.lang.reflect.Field f = obj.getClass().getDeclaredField(str);
            f.setAccessible(true);
            f.set(obj, value);
        } catch (Throwable unused) {
        }
    }

    /** 把「这一场要刷脸」按住 —— 一次都不许发（不许要 OSS 凭证、不许调 Run2/faceVerify） */
    private void faceOffLegacy(com.ledao.tester.Ledao leg) {
        if (leg == null) {
            return;
        }
        legacyPut(leg, "needFace", Boolean.FALSE);
        legacyPut(leg, "faceStartStatus", Boolean.FALSE);
        legacyPut(leg, "faceMiddleStatus", Boolean.FALSE);
        legacyPut(leg, "faceStopStatus", Boolean.FALSE);
        legacyPut(leg, "faceMiddleDone", Boolean.TRUE);
        legacyPut(leg, "faceMiddleNum", Integer.valueOf(0));
        legacyPut(leg, "faceMiddleDistance", Integer.valueOf(Integer.MAX_VALUE));
        legacyPut(leg, "faceAtM", Double.valueOf(1.0E9d));
        legacyPut(leg, "faceConfig", "");
        legacyPut(leg, "faceVerifyId", "0");
    }

    /** 看门狗：原版拿到 beforeRunV260 的响应后可能把开关拨回去，每秒重按一次 */
    private void startFaceKeeper(final com.ledao.tester.Ledao leg) {
        try {
            Thread th = new Thread(new Runnable() { // from class: com.ledao.univ.Ledao.1
                @Override // java.lang.Runnable
                public void run() {
                    while (Ledao.this.faceKillWanted && Ledao.this.legacy == leg) {
                        Ledao.this.faceOffLegacy(leg);
                        try {
                            Thread.sleep(900L);
                        } catch (InterruptedException unused) {
                            return;
                        }
                    }
                }
            }, "ledao-face-off");
            th.setDaemon(true);
            th.start();
        } catch (Throwable unused) {
        }
    }

    /** 把原版 run() 的回调原样转回本类的 Log（界面照旧） */
    private static final class LegacyLog implements com.ledao.tester.Ledao.Log {
        private final Log inner;

        LegacyLog(Log inner) {
            this.inner = inner;
        }

        @Override
        public void log(String str) {
            this.inner.log(str);
        }

        @Override
        public void onFaceDone(double d, boolean z, int i, String str) {
            this.inner.onFaceDone(d, z, i, str);
        }

        @Override
        public void onFaceInvalid(double d, double d2) {
            this.inner.onFaceInvalid(d, d2);
        }

        @Override
        public void onFacePre(boolean z, int i, String str) {
            this.inner.onFacePre(z, i, str);
        }

        @Override
        public void onFaceScan(double d) {
            this.inner.onFaceScan(d);
        }

        @Override
        public void onFlash(String str, boolean z) {
            this.inner.onFlash(str, z);
        }

        @Override
        public void onKeyPoints(List<double[]> list, List<String> list2) {
            this.inner.onKeyPoints(list, list2);
        }

        @Override
        public void onPlan(List<double[]> list, List<double[]> list2) {
            this.inner.onPlan(list, list2);
        }

        @Override
        public void onRoute(List<double[]> list, List<double[]> list2, double d, double d2, int i) {
            this.inner.onRoute(list, list2, d, d2, i);
        }

        @Override
        public void onRoute(List<double[]> list, List<double[]> list2, double d, double d2, int i, double d3) {
            this.inner.onRoute(list, list2, d, d2, i, d3);
        }

        @Override
        public void onTermStats(int i, int i2) {
            this.inner.onTermStats(i, i2);
        }

        @Override
        public void onTick(double d, double d2, long j, int i) {
            this.inner.onTick(d, d2, j, i);
        }
    }

    int sampleGapMs() {
        int round = (int) Math.round((this.rnd.nextGaussian() * 5.0d) + 67.0d);
        if (round < 53) {
            return 53;
        }
        return Math.min(round, 85);
    }

    public boolean sessionAlive(boolean z) {
        try {
            /* ★ 2026-11-26：不要再问 User/User —— 不带 id 参数它永远回「参数错误」，
               会被当成令牌失效。用 beforeRunV260：1=活，101/102=被顶下线。 */
            JSONObject call = callReadOnly("Run2/beforeRunV260", null, 2, true);
            if (call == null) {
                return !z;
            }
            int optInt = call.optInt("status");
            if (optInt == 1) {
                return true;
            }
            String optString = call.optString("info");
            if (optInt != 101 && optInt != 102) {
                if (call.opt("_err") != null) {
                    this.log.log("      ⚠ 会话预检没答上来：" + trim(String.valueOf(call.opt("_err")), 160));
                    return !z;
                }
                this.log.log("      ⚠ 会话预检异常响应：status=" + optInt + " " + optString);
                return !z;
            }
            this.log.log("      ❌ 会话已失效（status " + optInt + "  " + optString + "）—— 这份身份已被服务端作废，先重新提取，再谈照片。");
            return false;
        } catch (Throwable th) {
            this.log.log("      ⚠ 会话预检异常：" + String.valueOf(th));
            return !z;
        }
    }

    public void stop() {
        this.stopped = true;
        /* 主循环在原版那份实例里 —— 一起叫停，否则按「停止」不生效 */
        com.ledao.tester.Ledao leg = this.legacy;
        if (leg != null) {
            try {
                leg.stop();
            } catch (Throwable unused) {
            }
        }
    }

    public TreeSet<String> stopKeysForTest(Map<String, String> map) throws Exception {
        TreeMap<String, String> params = params(map, true, true, new HashSet(Arrays.asList(STOP_REAL_KEYS)));
        params.remove("sign");
        return new TreeSet<>(params.keySet());
    }
}
