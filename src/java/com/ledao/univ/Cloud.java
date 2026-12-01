package com.ledao.univ;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import android.widget.Toast;
import com.ledao.univ.Cloud;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONObject;

/* loaded from: classes.dex */
public final class Cloud {
    static final String K_CACHE = "upd_cache";
    static final String K_IID = "anon_id";
    static final String K_LAST = "ping_day";
    static final String K_LASTOK = "upd_last";
    static final String K_RES = "upd_res";
    static final String K_SKIP = "upd_skip";
    /** ★ v5.0.23：上一次真正拉通的源 URL —— 下次先走它，避免每次都先撞一次死源 */
    static final String K_GOOD = "upd_good";
    static final String K_STATS = "stats_on";
    static final String K_TRY = "upd_try";
    static final String K_WHEN = "upd_when";
    public static final String PAGE = "https://github.com/BAB2007/budalepao-run-helper";
    public static final long RETRY_GAP_MS = 600000;
    public static final String SALT = "ledao-anon-v1";
    public static final int TIMEOUT_MS = 7000;
    /* ★ v5.0.14：通用版单开一个库（budalepao-run-helper），更新源跟着搬过去 ——
       从这一版起和河工程版（yuda-run-helper）各查各的清单，互不覆盖。
       ★ v5.0.20：Gitee 那两个库被平台处理掉了（403/404「account has been blocked or destroyed」），
       当时把 Gitee 从源里摘了。
       ★ v5.0.23：按用户要求**两条都留着** —— Gitee 和 GitHub 各一条，一个不通立刻换另一个，
       谁先通算谁的（撞过的源会记下来，下次把通的那条排到最前面，不再先等一次死源）。
       第三条 jsDelivr 是 GitHub 同一份文件的 CDN，国内偶尔比 raw 快，留作最后兜底。 */
    public static final String GITEE_BASE = "https://gitee.com/BAB2007/budalepao-run-helper";
    public static final String GITHUB_BASE = "https://raw.githubusercontent.com/BAB2007/budalepao-run-helper/main";
    public static final String[] MANIFEST = {
            GITEE_BASE + "/raw/main/update.json",
            GITHUB_BASE + "/update.json",
            "https://cdn.jsdelivr.net/gh/BAB2007/budalepao-run-helper@main/update.json"
    };
    /** 清单单个源最多等这么久 —— 一共三个源，别让一次检查拖到二十秒 */
    static final int MANIFEST_TIMEOUT_MS = 5000;
    private static volatile boolean checking = false;

    public static final class M {
        public int min;
        public long size;
        public int ver;
        public String name = "";
        public String sha = "";
        public String note = "";
        public String notice = "";
        public int nid = 0;
        public int nwait = 0;
        public String nred = "";
        public String page = "";
        public String ping = "";
        public final List<String> urls = new ArrayList();

        public String json() {
            try {
                JSONObject jSONObject = new JSONObject();
                jSONObject.put("ver", this.ver);
                jSONObject.put("min", this.min);
                jSONObject.put("size", this.size);
                jSONObject.put("name", this.name);
                jSONObject.put("sha256", this.sha);
                jSONObject.put("note", this.note);
                jSONObject.put("page", this.page);
                jSONObject.put("ping", this.ping);
                jSONObject.put("notice", this.notice);
                jSONObject.put("notice_id", this.nid);
                jSONObject.put("notice_wait", this.nwait);
                jSONObject.put("notice_red", this.nred);
                JSONArray jSONArray = new JSONArray();
                Iterator<String> it = this.urls.iterator();
                while (it.hasNext()) {
                    jSONArray.put(it.next());
                }
                jSONObject.put("urls", jSONArray);
                return jSONObject.toString();
            } catch (Throwable unused) {
                return "";
            }
        }

        public boolean ok() {
            if (this.ver <= 0 || this.urls.isEmpty()) {
                return this.nid > 0 && this.notice.trim().length() > 0;
            }
            return true;
        }
    }

    private Cloud() {
    }

    public static M cached(Context context) {
        return parse(sp(context).getString(K_CACHE, ""));
    }

    public static void checkNow(Activity activity) {
        go(activity, true, true);
    }

    public static String describe(String str, String str2) {
        String str3;
        boolean z = str2 != null && str2.trim().length() > 0;
        if (str == null || str.trim().length() == 0) {
            return "还没查过";
        }
        if (str.startsWith("new:")) {
            str3 = "查到新版 v" + str.substring(4);
        } else if (str.startsWith("same:")) {
            str3 = "已是最新 v" + str.substring(5);
        } else {
            str3 = "拉不到清单（三个源都不通）";
        }
        if (!z) {
            return str3;
        }
        return str2.trim() + " " + str3;
    }

    public static boolean due(long j, long j2, long j3) {
        return j <= 0 || j2 <= j || j2 - j >= j3;
    }

    public static String encodeUrl(String str) {
        byte[] bArr;
        if (str == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(str.length() + 32);
        for (int i = 0; i < str.length(); i++) {
            char charAt = str.charAt(i);
            if (charAt >= 128 || charAt == ' ') {
                try {
                    bArr = String.valueOf(charAt).getBytes("UTF-8");
                } catch (Throwable unused) {
                    bArr = new byte[]{63};
                }
                for (byte b : bArr) {
                    sb.append('%');
                    sb.append(String.format(Locale.US, "%02X", Integer.valueOf(b & 255)));
                }
            } else {
                sb.append(charAt);
            }
        }
        return sb.toString();
    }

    /**
     * ★ v5.0.23：给单个源加一道硬上限。
     * {@code setConnectTimeout} 管不住 DNS 解析 —— 被墙的域名光解析就能耗掉十几秒，
     * 三个源串起来能把一次检查拖到 50 秒。这里把它丢到守护线程里，最多等 6 秒，超了就当这个源不通。
     */
    static String fetchCapped(final String str, final StringBuilder why) {
        final java.util.concurrent.FutureTask<String> futureTask = new java.util.concurrent.FutureTask<String>(
                new java.util.concurrent.Callable<String>() { // from class: com.ledao.univ.Cloud.1
                    @Override // java.util.concurrent.Callable
                    public String call() {
                        return Cloud.fetchMark(str, why);
                    }
                });
        Thread thread = new Thread(futureTask, "ledao-fetch");
        thread.setDaemon(true);
        thread.start();
        try {
            return futureTask.get(6, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Throwable th) {
            futureTask.cancel(true);
            if (why != null && why.length() == 0) {
                why.append(" 超时");
            }
            return null;
        }
    }

    /**
     * ★ v5.0.23：拉一个 URL，失败时把原因（HTTP 码 / 异常名）写进 why ——
     * 界面那行「gitee.com✗403 raw.githubusercontent.com✓」就是这么来的。
     */
    static String fetchMark(String str, StringBuilder why) {
        HttpURLConnection httpURLConnection;
        InputStream inputStream;
        try {
            httpURLConnection = (HttpURLConnection) new URL(encodeUrl(str)).openConnection();
            try {
                httpURLConnection.setConnectTimeout(MANIFEST_TIMEOUT_MS);
                httpURLConnection.setReadTimeout(MANIFEST_TIMEOUT_MS);
                httpURLConnection.setInstanceFollowRedirects(true);
                httpURLConnection.setRequestProperty("User-Agent", "ledao-helper");
                int responseCode = httpURLConnection.getResponseCode();
                if (responseCode != 200) {
                    if (why != null) {
                        why.append(' ').append(responseCode);
                    }
                    if (httpURLConnection != null) {
                        try {
                            httpURLConnection.disconnect();
                        } catch (Throwable unused) {
                        }
                    }
                    return null;
                }
                inputStream = httpURLConnection.getInputStream();
                try {
                    ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream(1024);
                    byte[] bArr = new byte[2048];
                    int i = 0;
                    do {
                        int read = inputStream.read(bArr);
                        if (read <= 0) {
                            String str2 = new String(byteArrayOutputStream.toByteArray(), "UTF-8");
                            if (inputStream != null) {
                                try {
                                    inputStream.close();
                                } catch (Throwable unused2) {
                                }
                            }
                            if (httpURLConnection != null) {
                                try {
                                    httpURLConnection.disconnect();
                                } catch (Throwable unused3) {
                                }
                            }
                            return str2;
                        }
                        byteArrayOutputStream.write(bArr, 0, read);
                        i += read;
                    } while (i <= 65536);
                    if (why != null) {
                        why.append(" 太大");
                    }
                    if (inputStream != null) {
                        try {
                            inputStream.close();
                        } catch (Throwable unused4) {
                        }
                    }
                    if (httpURLConnection != null) {
                        try {
                            httpURLConnection.disconnect();
                        } catch (Throwable unused5) {
                        }
                    }
                    return null;
                } catch (Throwable th) {
                    if (why != null) {
                        why.append(' ').append(shortWhy(th));
                    }
                    if (inputStream != null) {
                        try {
                            inputStream.close();
                        } catch (Throwable unused7) {
                        }
                    }
                    if (httpURLConnection != null) {
                        try {
                            httpURLConnection.disconnect();
                        } catch (Throwable unused8) {
                        }
                    }
                    return null;
                }
            } catch (Throwable th2) {
                if (why != null) {
                    why.append(' ').append(shortWhy(th2));
                }
                inputStream = null;
            }
        } catch (Throwable th3) {
            if (why != null) {
                why.append(' ').append(shortWhy(th3));
            }
            httpURLConnection = null;
            inputStream = null;
        }
        return null;
    }

    /** 异常压成几个字：SocketTimeoutException → 超时，别的取类名尾巴 */
    private static String shortWhy(Throwable th) {
        if (th == null) {
            return "?";
        }
        String simpleName = th.getClass().getSimpleName();
        if (simpleName.contains("Timeout")) {
            return "超时";
        }
        if (simpleName.contains("UnknownHost")) {
            return "域名解析不了";
        }
        if (simpleName.contains("SSL") || simpleName.contains("Handshake")) {
            return "TLS 掐断";
        }
        return simpleName.length() == 0 ? "异常" : simpleName;
    }

    /** ★ v5.0.23：上次通的源排最前，其余照声明顺序跟在后面 —— 一条都不少 */
    static String[] orderBy(String str) {
        if (str == null || str.trim().length() == 0) {
            return (String[]) MANIFEST.clone();
        }
        String[] strArr = new String[MANIFEST.length];
        int i = 0;
        for (String str2 : MANIFEST) {
            if (str2.equals(str)) {
                strArr[i] = str2;
                i++;
            }
        }
        for (String str3 : MANIFEST) {
            if (!str3.equals(str)) {
                strArr[i] = str3;
                i++;
            }
        }
        return i == MANIFEST.length ? strArr : (String[]) MANIFEST.clone();
    }

    /**
     * ★ v5.0.23：按顺序问，第一个给出合法清单的就用它 —— **一个不成功立刻换下一个**。
     * winner[0] 回填命中的那个 URL（记下来，下次排最前）；sb 里留一行「谁✗谁✓」给界面。
     */
    static M fetchFirst(String[] strArr, StringBuilder sb, String[] winner) {
        if (strArr == null) {
            return null;
        }
        for (String str : strArr) {
            if (str == null) {
                continue;
            }
            long currentTimeMillis = System.currentTimeMillis();
            StringBuilder sb2 = new StringBuilder();
            M parse = parse(fetchCapped(str, sb2));
            long currentTimeMillis2 = System.currentTimeMillis() - currentTimeMillis;
            if (parse != null) {
                if (sb != null) {
                    sb.append(host(str)).append("✓ ");
                }
                if (winner != null && winner.length > 0) {
                    winner[0] = str;
                }
                return parse;
            }
            if (sb != null) {
                sb.append(host(str)).append('✗').append(sb2).append(" (").append(currentTimeMillis2).append("ms) ");
            }
            Log.d(AppPrefs.NAME, "清单拉取失败：" + str + sb2 + " " + currentTimeMillis2 + "ms");
        }
        return null;
    }

    /** 给界面/日志用：三个源的声明顺序，一行 */
    public static String dumpManifest() {
        StringBuilder sb = new StringBuilder();
        for (String str : MANIFEST) {
            if (sb.length() > 0) {
                sb.append(" → ");
            }
            sb.append(host(str));
        }
        return sb.toString();
    }

    /**
     * ★ v5.0.23：下载源排序。清单从哪个主机拉通，那个主机上的安装包链接就排最前；
     * 其余照 update.json 里的顺序垫在后面 —— 一个下不动就直接换下一个（见 Updater.runDownload）。
     */
    public static List<String> rank(List<String> list, String str) {
        ArrayList arrayList = new ArrayList();
        if (list == null) {
            return arrayList;
        }
        if (str != null && str.length() > 0) {
            for (String str2 : list) {
                if (str2 != null && str2.startsWith("http") && host(str2).equals(str)) {
                    arrayList.add(str2);
                }
            }
        }
        for (String str3 : list) {
            if (str3 != null && str3.startsWith("http") && !arrayList.contains(str3)) {
                arrayList.add(str3);
            }
        }
        return arrayList;
    }

    private static void go(final Activity activity, final boolean z, final boolean z2) {
        if (activity == null || activity.isFinishing() || checking) {
            return;
        }
        checking = true;
        final Context applicationContext = activity.getApplicationContext();
        final int myVer = myVer(applicationContext);
        if (z) {
            Toast.makeText(applicationContext, "正在检查…", 0).show();
        }
        new Thread(new Runnable() { // from class: com.ledao.univ.Cloud$$ExternalSyntheticLambda1
            @Override // java.lang.Runnable
            public final void run() {
                Cloud.lambda$go$0(applicationContext, myVer, activity, z, z2);
            }
        }, z ? "ledao-check" : "ledao-cloud").start();
    }

    public static String hashId(String str) {
        String sha256Hex = sha256Hex(String.valueOf(str) + SALT);
        return sha256Hex.length() >= 32 ? sha256Hex.substring(0, 32) : sha256Hex;
    }

    public static String host(String str) {
        try {
            int indexOf = str.indexOf("://");
            if (indexOf >= 0) {
                str = str.substring(indexOf + 3);
            }
            int indexOf2 = str.indexOf(47);
            if (indexOf2 >= 0) {
                str = str.substring(0, indexOf2);
            }
            return str.startsWith("www.") ? str.substring(4) : str;
        } catch (Throwable unused) {
            return "?";
        }
    }

    public static String installId(Context context) {
        SharedPreferences sp = sp(context);
        String string = sp.getString(K_IID, "");
        if (string != null && string.length() >= 16) {
            return string;
        }
        String uuid = UUID.randomUUID().toString();
        sp.edit().putString(K_IID, uuid).apply();
        return uuid;
    }

    static /* synthetic */ void lambda$go$0(final Context context, int i, final Activity activity, final boolean z, final boolean z2) {
        M m;
        String sb;
        StringBuilder sb2 = new StringBuilder();
        try {
            m = load(context, sb2);
        } catch (Throwable th) {
            sb2.append("异常 ");
            sb2.append(th);
            m = null;
        }
        final M m2 = m;
        final String trim = sb2.toString().trim();
        if (m2 != null && m2.ping.length() > 0 && statsOn(context) && !today().equals(sp(context).getString(K_LAST, "")) && ping(m2.ping, context, "start")) {
            sp(context).edit().putString(K_LAST, today()).apply();
        }
        long currentTimeMillis = System.currentTimeMillis();
        String format = new SimpleDateFormat("MM-dd HH:mm", Locale.US).format(new Date(currentTimeMillis));
        String valueOf = m2 != null ? m2.name.length() > 0 ? m2.name : String.valueOf(m2.ver) : "";
        if (m2 == null) {
            sb = "fail";
        } else {
            StringBuilder sb3 = m2.ver > i ? new StringBuilder("new:") : new StringBuilder("same:");
            sb3.append(valueOf);
            sb = sb3.toString();
        }
        sp(context).edit().putLong(K_TRY, currentTimeMillis).putString(K_RES, sb).putString(K_WHEN, format).apply();
        final int state = m2 == null ? 0 : state(i, m2);
        Log.d(AppPrefs.NAME, "更新检查 " + sb + "（" + trim + "）");
        try {
            activity.runOnUiThread(new Runnable() { // from class: com.ledao.univ.Cloud$$ExternalSyntheticLambda0
                @Override // java.lang.Runnable
                public final void run() {
                    Cloud.lambda$go$1(activity, z, m2, trim, state, z2, context);
                }
            });
        } catch (Throwable th2) {
            checking = false;
            Log.d(AppPrefs.NAME, "更新检查出错：" + String.valueOf(th2));
        }
    }

    static /* synthetic */ void lambda$go$1(Activity activity, boolean z, M m, String str, int i, boolean z2, Context context) {
        StringBuilder sb;
        checking = false;
        if (activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        if (!z) {
            if (i == 0 || !z2) {
                if (z2) {
                    Announce.showIfPending(activity);
                    return;
                }
                return;
            } else if (i != 1 || sp(context).getInt(K_SKIP, 0) < m.ver) {
                Updater.prompt(activity, m, i);
                return;
            } else {
                Announce.showIfPending(activity);
                return;
            }
        }
        if (m == null) {
            Updater.manualFail(activity, str);
            return;
        }
        if (i != 0) {
            Updater.prompt(activity, m, i);
            return;
        }
        if (str != null && str.contains("改用缓存")) {
            Updater.cacheOnly(activity, m, str);
            return;
        }
        if (m.name.length() > 0) {
            String str2 = m.name;
            sb = new StringBuilder("v");
            sb.append(str2);
        } else {
            int i2 = m.ver;
            sb = new StringBuilder("versionCode ");
            sb.append(i2);
        }
        Toast.makeText(activity, "已是最新：" + sb.toString(), 1).show();
    }

    public static String lastLine(Context context) {
        return describe(sp(context).getString(K_RES, ""), sp(context).getString(K_WHEN, ""));
    }

    private static M load(Context context, StringBuilder sb) {
        /* ★ v5.0.23：Gitee 与 GitHub 都在源里，一个不通立刻换下一个；
           上次拉通的那条排最前（sp 里记着），省掉每次先等一遍死源。 */
        String[] strArr = new String[1];
        M fetchFirst = fetchFirst(orderBy(sp(context).getString(K_GOOD, "")), sb, strArr);
        if (fetchFirst != null) {
            sp(context).edit().putString(K_CACHE, fetchFirst.json()).putString(K_LASTOK, today())
                    .putString(K_GOOD, strArr[0] == null ? "" : strArr[0]).apply();
            return fetchFirst;
        }
        M cached = cached(context);
        if (sb != null && cached != null) {
            sb.append("改用缓存 v");
            sb.append(cached.name);
        }
        return cached;
    }

    public static int myVer(Context context) {
        try {
            return context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionCode;
        } catch (Throwable unused) {
            return 0;
        }
    }

    public static int noticeId(Context context) {
        M cached = cached(context);
        if (cached == null) {
            return 0;
        }
        return cached.nid;
    }

    public static String noticeRed(Context context) {
        M cached = cached(context);
        return (cached == null || cached.nred == null) ? "" : cached.nred.trim();
    }

    public static String noticeText(Context context) {
        M cached = cached(context);
        return (cached == null || cached.notice == null) ? "" : cached.notice.trim();
    }

    public static int noticeWait(Context context) {
        M cached = cached(context);
        if (cached == null) {
            return 0;
        }
        return cached.nwait;
    }

    public static void onResume(Activity activity, boolean z) {
        if (activity == null || activity.isFinishing() || !due(sp(activity.getApplicationContext()).getLong(K_TRY, 0L), System.currentTimeMillis(), RETRY_GAP_MS)) {
            return;
        }
        go(activity, false, z);
    }

    public static void onRunDone(final Context context) {
        final M cached;
        if (!statsOn(context) || (cached = cached(context)) == null || cached.ping.length() == 0) {
            return;
        }
        new Thread(new Runnable() { // from class: com.ledao.univ.Cloud$$ExternalSyntheticLambda2
            @Override // java.lang.Runnable
            public final void run() {
                Cloud.ping(cached.ping, context, "run");
            }
        }, "ledao-cloud-run").start();
    }

    public static void onStart(Activity activity, boolean z) {
        go(activity, false, z);
    }

    public static M parse(String str) {
        if (str != null && str.trim().length() != 0) {
            try {
                JSONObject jSONObject = new JSONObject(str);
                M m = new M();
                m.ver = jSONObject.optInt("ver", 0);
                m.min = jSONObject.optInt("min", 0);
                m.size = jSONObject.optLong("size", 0L);
                m.name = jSONObject.optString("name", "");
                m.sha = jSONObject.optString("sha256", "");
                m.note = jSONObject.optString("note", "");
                m.page = jSONObject.optString("page", "");
                m.ping = jSONObject.optString("ping", "");
                m.notice = jSONObject.optString("notice", "");
                m.nid = jSONObject.optInt("notice_id", 0);
                m.nwait = jSONObject.optInt("notice_wait", 0);
                m.nred = jSONObject.optString("notice_red", "");
                JSONArray optJSONArray = jSONObject.optJSONArray("urls");
                if (optJSONArray != null) {
                    for (int i = 0; i < optJSONArray.length(); i++) {
                        String optString = optJSONArray.optString(i, "");
                        if (optString.startsWith("http")) {
                            m.urls.add(optString);
                        }
                    }
                }
                if (m.ok()) {
                    return m;
                }
            } catch (Throwable unused) {
            }
        }
        return null;
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static boolean ping(String str, Context context, String str2) {
        boolean z = false;
        if (str == null || str.trim().length() == 0 || !statsOn(context)) {
            return false;
        }
        String str3 = str.contains("?") ? "&" : "?";
        String hashId = hashId(installId(context));
        int myVer = myVer(context);
        HttpURLConnection httpURLConnection = null;
        try {
            HttpURLConnection httpURLConnection2 = (HttpURLConnection) new URL(encodeUrl(str + str3 + "id=" + hashId + "&v=" + myVer + "&ev=" + str2)).openConnection();
            try {
                httpURLConnection2.setConnectTimeout(TIMEOUT_MS);
                httpURLConnection2.setReadTimeout(TIMEOUT_MS);
                httpURLConnection2.setRequestProperty("User-Agent", "ledao-helper");
                int responseCode = httpURLConnection2.getResponseCode();
                if (responseCode >= 200 && responseCode < 300) {
                    z = true;
                }
                if (httpURLConnection2 != null) {
                    try {
                        httpURLConnection2.disconnect();
                    } catch (Throwable unused) {
                    }
                }
                return z;
            } catch (Throwable unused2) {
                httpURLConnection = httpURLConnection2;
                if (httpURLConnection != null) {
                    try {
                        httpURLConnection.disconnect();
                    } catch (Throwable unused3) {
                    }
                }
                return false;
            }
        } catch (Throwable unused4) {
        }
        return false;
    }

    public static void setStatsOn(Context context, boolean z) {
        sp(context).edit().putBoolean(K_STATS, z).apply();
    }

    public static String sha256Hex(String str) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(str.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format(Locale.US, "%02x", Integer.valueOf(b & 255)));
            }
            return sb.toString();
        } catch (Throwable unused) {
            return "";
        }
    }

    static SharedPreferences sp(Context context) {
        return context.getSharedPreferences(AppPrefs.NAME, 0);
    }

    public static int state(int i, M m) {
        if (m == null || m.ver <= 0 || i <= 0 || m.ver <= i) {
            return 0;
        }
        return (m.min <= 0 || i >= m.min) ? 1 : 2;
    }

    public static boolean statsOn(Context context) {
        return sp(context).getBoolean(K_STATS, true);
    }

    public static String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    public static boolean toggleStats(Context context) {
        boolean z = !statsOn(context);
        setStatsOn(context, z);
        return z;
    }
}
