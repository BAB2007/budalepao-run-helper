package com.ledao.univ;

import com.ledao.univ.Ledao;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileReader;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/* loaded from: classes.dex */
public class Identity {
    public static final String FILE_DEVID = "/data/data/com.lptiyu.tanke/files/.system_id/.system_id.log";
    public static final String FILE_MMKV = "/data/data/com.lptiyu.tanke/files/mmkv/setting";
    public static final String PKG = "com.lptiyu.tanke";
    private static final Pattern P_ACCESS = Pattern.compile("access_token[^0-9A-Fa-f]{1,4}([0-9A-Fa-f]{32})");
    private static final Pattern P_REFRESH = Pattern.compile("refresh_token[^0-9A-Fa-f]{1,4}([0-9A-Fa-f]{32})");
    private static final Pattern P_UID = Pattern.compile("\"uid\"\\s*:\\s*\"?(\\d{5,12})\"?");
    private static final Pattern P_SCHOOL = Pattern.compile("\"school_id\"\\s*:\\s*\"?(\\d{1,8})\"?");
    private static final Pattern P_TERM = Pattern.compile("\"term_id\"\\s*:\\s*\"?(\\d{1,8})\"?");
    private static final Pattern P_ZONE = Pattern.compile("\"run_zone_name\"\\s*:\\s*\"([^\"]{1,40})\"");
    private static final Pattern P_POINT = Pattern.compile("\\{\"address\"[^}]*?\"id\"\\s*:\\s*(\\d+)[^}]*?\"jingwei\"\\s*:\\s*\"([0-9.]+),([0-9.]+)\"");
    private static final Pattern P_UMID = Pattern.compile("umid[^0-9a-zA-Z]{1,4}([0-9a-zA-Z]{30,40})");
    public String deviceId = "";
    public final List<String> tokens = new ArrayList();
    public final List<String> refreshTokens = new ArrayList();
    public String uid = "";
    public String umid = "";
    public String schoolId = "";
    public String studentNum = "";
    public String termId = "";
    public String zoneName = "";
    public final List<double[]> points = new ArrayList();
    public final List<String> pointIds = new ArrayList();
    public final StringBuilder trace = new StringBuilder();

    public static Identity extract(Ledao.Log log) {
        String str;
        Identity identity = new Identity();
        if (hasRoot()) {
            byte[] suCat = suCat(FILE_DEVID);
            if (suCat != null) {
                String trim = new String(suCat).trim();
                if (trim.length() > 0) {
                    String trim2 = trim.split("\\s+")[0].trim();
                    if (trim2.length() == 36) {
                        identity.deviceId = trim2;
                        identity.say("① .system_id.log = " + trim2 + "  ⚠ 这不是真机的 mobileDeviceId（真机请求里出现 0 次），仅作兜底");
                    }
                }
            }
            if (identity.deviceId.length() == 0) {
                identity.say("① 读不到 .system_id.log（步道乐跑没装/没登录过？）");
            }
            byte[] suCat2 = suCat(FILE_MMKV);
            if (suCat2 == null) {
                identity.say("② 读不到 MMKV（App 没启动过？）");
                if (log != null) {
                    log.log(identity.trace.toString());
                    return identity;
                }
            } else {
                try {
                    str = new String(suCat2, "ISO-8859-1");
                } catch (Exception unused) {
                    str = new String(suCat2);
                }
                Matcher matcher = P_ACCESS.matcher(str);
                while (matcher.find()) {
                    if (!identity.tokens.contains(matcher.group(1))) {
                        identity.tokens.add(matcher.group(1));
                    }
                }
                Matcher matcher2 = P_REFRESH.matcher(str);
                while (matcher2.find()) {
                    if (!identity.refreshTokens.contains(matcher2.group(1))) {
                        identity.refreshTokens.add(matcher2.group(1));
                    }
                }
                identity.say("② 找到 token 候选 " + identity.tokens.size() + " 个，refresh_token 候选 " + identity.refreshTokens.size() + " 个");
                Matcher matcher3 = P_UID.matcher(str);
                if (matcher3.find()) {
                    identity.uid = matcher3.group(1);
                }
                Matcher matcher4 = P_SCHOOL.matcher(str);
                if (matcher4.find()) {
                    identity.schoolId = matcher4.group(1);
                }
                Matcher matcher5 = P_TERM.matcher(str);
                if (matcher5.find()) {
                    identity.termId = matcher5.group(1);
                }
                Matcher matcher6 = P_ZONE.matcher(str);
                if (matcher6.find()) {
                    identity.zoneName = matcher6.group(1);
                }
                Matcher matcher7 = Pattern.compile("user_num[^0-9]{1,4}(\\d{6,20})").matcher(str);
                if (matcher7.find()) {
                    identity.studentNum = matcher7.group(1);
                }
                Matcher matcher8 = P_UMID.matcher(str);
                if (matcher8.find()) {
                    String group = matcher8.group(1);
                    identity.umid = group;
                    identity.say("② umid = " + group);
                } else {
                    identity.say("② ⚠ 没找到 umid —— lpi0 会回落到内置默认值（同机同装一般没问题）");
                }
                Matcher matcher9 = P_POINT.matcher(str);
                while (matcher9.find() && identity.points.size() < 64) {
                    try {
                        identity.points.add(new double[]{Double.parseDouble(matcher9.group(2)), Double.parseDouble(matcher9.group(3))});
                        identity.pointIds.add(matcher9.group(1));
                    } catch (Exception unused2) {
                    }
                }
                /* ★ MMKV 直读补丁：上面那堆正则只认 JSON 形状（"uid":123），
                   而本体实际存在 MMKV 的二进制 key/value 里 —— 真机上一条都匹配不上。
                   这里按 [varint keylen][key][varint vallen][value] 真解一遍。 */
                try {
                    java.util.Map<String, String> kv = mmkv(suCat2);
                    identity.say("② MMKV 直读：认出 " + kv.size() + " 个键");
                    fillFromMmkv(identity, kv);
                } catch (Throwable thKv) {
                    identity.say("② MMKV 直读失败：" + thKv);
                }
                identity.say("   uid=" + identity.uid + "  school_id=" + identity.schoolId + "  student_num=" + identity.studentNum + "  term_id=" + identity.termId);
                String str2 = identity.zoneName;
                int size = identity.points.size();
                StringBuilder sb = new StringBuilder("   跑区=");
                sb.append(str2);
                sb.append("  缓存打卡点=");
                sb.append(size);
                sb.append(" 个");
                identity.say(sb.toString());
                if (identity.uid.length() == 0) {
                    identity.say("✗ 没找到 uid —— 请先打开一次步道乐跑（让它拉一次跑区规则）再试");
                }
                if (log != null) {
                    log.log(identity.trace.toString());
                }
            }
        } else {
            identity.say("✗ 没有 root 权限 —— 无法读取步道乐跑的私有目录");
            identity.say("  请在 Magisk 里给本应用授权，或改用手动粘贴身份。");
            if (log != null) {
                log.log(identity.trace.toString());
                return identity;
            }
        }
        return identity;
    }

    /* ══ MMKV 直读（P6 的工具）════════════════════════════════════════
     * 本体把登录态写在 files/mmkv/setting，格式是 protobuf 风格的二进制：
     *   [varint 键长][键][varint 值长][值] …
     * 原来的正则只认 JSON 形状，真机一条都命中不了 —— 所以 root 这条路以前
     * 必然失败、必然退回抓包（VPN + MITM），用户体感就是「提取不稳」。
     * ═══════════════════════════════════════════════════════════════ */
    private static final String[] KV_KEYS = {
            "umid", "access_token", "refresh_token", "token", "user_id", "uid",
            "school_id", "user_num", "student_num", "term_id", "run_zone_id"};

    /** 读一个 varint；out[0] 带回新的游标 */
    private static int readVarint(byte[] b, int i, int[] out) {
        int v = 0;
        int shift = 0;
        int n = 0;
        while (i < b.length && n < 5) {
            int c = b[i] & 0xFF;
            i++;
            n++;
            v |= (c & 0x7F) << shift;
            shift += 7;
            if ((c & 0x80) == 0) {
                break;
            }
        }
        out[0] = i;
        return v;
    }

    /** 去掉外层引号、前后空白，以及可能残留的控制字节 */
    static String kvClean(String v) {
        if (v == null) {
            return "";
        }
        String s = v.trim();
        while (s.length() > 0 && s.charAt(0) < ' ') {
            s = s.substring(1);
        }
        while (s.length() > 1 && s.charAt(0) == '"' && s.charAt(s.length() - 1) == '"') {
            s = s.substring(1, s.length() - 1).trim();
        }
        return s;
    }

    private static int indexOf(byte[] b, byte[] k, int from) {
        for (int i = Math.max(0, from); i + k.length <= b.length; i++) {
            boolean hit = true;
            for (int j = 0; j < k.length; j++) {
                if (b[i + j] != k[j]) {
                    hit = false;
                    break;
                }
            }
            if (hit) {
                return i;
            }
        }
        return -1;
    }

    /** 对每个关心的键，逐处找它在文件里的出现，读后面「值长 + 值」，取最后一处 */
    static java.util.Map<String, String> mmkv(byte[] b) {
        java.util.LinkedHashMap<String, String> out = new java.util.LinkedHashMap<String, String>();
        if (b == null || b.length == 0) {
            return out;
        }
        int[] cur = new int[1];
        for (int k = 0; k < KV_KEYS.length; k++) {
            byte[] kb = KV_KEYS[k].getBytes();
            int pos = 0;
            while (true) {
                int p = indexOf(b, kb, pos);
                if (p < 0) {
                    break;
                }
                pos = p + 1;
                int j = p + kb.length;
                if (j >= b.length) {
                    continue;
                }
                int vlen = readVarint(b, j, cur);
                int st = cur[0];
                if (vlen <= 0 || vlen > 4096 || st + vlen > b.length) {
                    /* 数字键走到这里：vlen 其实就是那个数字本身（MMKV 对 int 不写长度前缀）。
                       不在这里补一手的话，user_id / user_num 永远读不出来 —— 真机第一次
                       加上 P11 之后仍然「没找到 uid」，就是卡在这个 continue 上。 */
                    int num0 = readVarint(b, j, cur);
                    if (num0 > 0) {
                        out.put(KV_KEYS[k], String.valueOf(num0));
                    }
                    continue;
                }
                String c = kvClean(new String(b, st, vlen));
                boolean printable = c.length() > 0;
                for (int x = 0; printable && x < c.length(); x++) {
                    if (c.charAt(x) < ' ') {
                        printable = false;
                    }
                }
                if (printable) {
                    out.put(KV_KEYS[k], c);
                    continue;
                }
                /* 数字键（user_id / user_num / school_id / term_id / refresh_expire）：
                   MMKV 把 int 直接写成 varint，**没有**长度前缀 —— 按「长度 + 值」读必然
                   读出控制字节。这里把 key 后面那串按 varint 数字再解一次。 */
                int num = readVarint(b, j, cur);
                if (num > 0) {
                    out.put(KV_KEYS[k], String.valueOf(num));
                }
            }
        }
        return out;
    }

    private static String kvPick(java.util.Map<String, String> kv, String... keys) {
        for (int i = 0; i < keys.length; i++) {
            String v = kv.get(keys[i]);
            if (v != null && v.length() > 0) {
                return v;
            }
        }
        return "";
    }

    /** 把 MMKV 里读到的补齐进 Identity（只在原来空着时填，绝不盖掉正则已拿到的） */
    static void fillFromMmkv(Identity id, java.util.Map<String, String> kv) {
        if (id == null || kv == null) {
            return;
        }
        if (id.uid.length() == 0) {
            String uid = kvPick(kv, "user_id", "uid");
            if (uid.matches("\\d{3,12}")) {
                id.uid = uid;
            }
        }
        if (id.schoolId.length() == 0) {
            String sc = kvPick(kv, "school_id");
            if (sc.matches("\\d{1,8}")) {
                id.schoolId = sc;
            }
        }
        if (id.studentNum.length() == 0) {
            String sn = kvPick(kv, "user_num", "student_num");
            if (sn.matches("\\d{6,20}")) {
                id.studentNum = sn;
            }
        }
        if (id.umid == null || id.umid.length() < 30) {
            String um = kvPick(kv, "umid");
            if (um.length() >= 30) {
                id.umid = um;
            }
        }
        String tk = kvPick(kv, "access_token", "token");
        if (tk.matches("[0-9A-Fa-f]{32}") && !id.tokens.contains(tk)) {
            id.tokens.add(0, tk);
        }
        String rt = kvPick(kv, "refresh_token");
        if (rt.matches("[0-9A-Fa-f]{32}") && !id.refreshTokens.contains(rt)) {
            id.refreshTokens.add(0, rt);
        }
    }

    public static boolean hasRoot() {
        String su = su("id");
        return su != null && su.contains("uid=0");
    }

    public static String lastTimeStr() {
        byte[] suCat = suCat(FILE_MMKV);
        if (suCat == null) {
            return "";
        }
        try {
            Matcher matcher = Pattern.compile("timeStr[^0-9A-Za-z]{1,4}([0-9a-f]{32})").matcher(new String(suCat, "ISO-8859-1"));
            if (matcher.find()) {
                return matcher.group(1);
            }
        } catch (Exception unused) {
        }
        return "";
    }

    public static String readUmid() {
        String str;
        byte[] suCat = suCat(FILE_MMKV);
        if (suCat == null) {
            return null;
        }
        try {
            str = new String(suCat, "ISO-8859-1");
        } catch (Exception unused) {
            str = new String(suCat);
        }
        Matcher matcher = P_UMID.matcher(str);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return null;
    }

    public static String rootDiagnosis() {
        boolean z;
        String[] strArr = {"/system/bin/su", "/sbin/su", "/system/xbin/su", "/debug_ramdisk/su", "/data/adb/magisk/su"};
        int i = 0;
        int i2 = 0;
        while (true) {
            if (i2 >= 5) {
                z = false;
                break;
            }
            if (new File(strArr[i2]).exists()) {
                z = true;
                break;
            }
            i2++;
        }
        try {
            BufferedReader bufferedReader = new BufferedReader(new FileReader("/proc/self/mountinfo"));
            while (true) {
                String readLine = bufferedReader.readLine();
                if (readLine == null) {
                    break;
                }
                if (readLine.contains("magisk")) {
                    i++;
                }
            }
            bufferedReader.close();
        } catch (Throwable unused) {
        }
        if (z && i != 0) {
            return "看得见 su（magisk 挂载数 " + i + "），但请求被拒 —— 去 Magisk 的「超级用户」里把「步道乐跑助手」改成允许。";
        }
        return "本应用被 Magisk 藏起来了（在 SuList / MagiskHide 白名单之外）：进程里 su " + (z ? "存在" : "不存在") + "、magisk 挂载数 " + i + "（正常应该 > 0）。\n   修法：Magisk → 设置 → SuList（或 MagiskHide 白名单）→ 把「步道乐跑助手」勾上 → 重启手机。";
    }

    private void say(String str) {
        StringBuilder sb = this.trace;
        sb.append(str);
        sb.append('\n');
    }

    public static String su(String str) {
        int read;
        Process process = null;
        try {
            process = Runtime.getRuntime().exec(new String[]{"su", "-c", str});
            process.getOutputStream().close();
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            InputStream inputStream = process.getInputStream();
            byte[] bArr = new byte[4096];
            long currentTimeMillis = System.currentTimeMillis() + MiniWindow.STALE_KEEP_MS;
            while (System.currentTimeMillis() < currentTimeMillis && (read = inputStream.read(bArr)) > 0) {
                byteArrayOutputStream.write(bArr, 0, read);
            }
            process.waitFor();
            String str2 = new String(byteArrayOutputStream.toByteArray(), "UTF-8");
            if (process != null) {
                try {
                    process.destroy();
                } catch (Exception unused) {
                }
            }
            return str2;
        } catch (Exception unused2) {
            if (process != null) {
                try {
                    process.destroy();
                } catch (Exception unused3) {
                }
            }
            return "";
        } catch (Throwable th) {
            if (process != null) {
                try {
                    process.destroy();
                } catch (Exception unused4) {
                }
            }
            throw th;
        }
    }

    public static byte[] suCat(String str) {
        Process process;
        int read;
        Process process2 = null;
        try {
            process = Runtime.getRuntime().exec(new String[]{"su", "-c", "cat '" + str + "'"});
            try {
                InputStream inputStream = process.getInputStream();
                ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
                byte[] bArr = new byte[8192];
                long currentTimeMillis = System.currentTimeMillis() + 20000;
                while (System.currentTimeMillis() < currentTimeMillis && (read = inputStream.read(bArr)) > 0) {
                    byteArrayOutputStream.write(bArr, 0, read);
                }
                InputStream errorStream = process.getErrorStream();
                while (errorStream != null && errorStream.read(bArr) > 0) {
                }
                process.waitFor();
                byte[] byteArray = byteArrayOutputStream.toByteArray();
                byte[] bArr2 = byteArray.length > 0 ? byteArray : null;
                if (process != null) {
                    try {
                        process.destroy();
                    } catch (Exception unused) {
                    }
                }
                return bArr2;
            } catch (Exception unused2) {
                if (process != null) {
                    try {
                        process.destroy();
                    } catch (Exception unused3) {
                    }
                }
                return null;
            } catch (Throwable th) {
                process2 = process;
                if (process2 != null) {
                    try {
                        process2.destroy();
                    } catch (Exception unused4) {
                    }
                }
                throw th;
            }
        } catch (Exception unused5) {
            process = null;
        } catch (Throwable th2) {
            Throwable th = th2;
        }
        return null;
    }
}
