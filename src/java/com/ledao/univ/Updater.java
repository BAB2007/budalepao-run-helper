package com.ledao.univ;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.graphics.Typeface;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;

/**
 * Updater —— 软件内更新：拉清单 → 下载 → 校验 → 调系统安装器。
 *
 * <p>v5.0.17 修了两处硬伤（用户 2026-11-29「更新就卡退」）：
 * <ol>
 *   <li><b>{@link #shaOf} 以前是反编译残留的空壳</b> —— 方法体被替换成
 *       {@code throw new UnsupportedOperationException("Method not decompiled…")}，
 *       于是「下载到 100% 的那一刻」一校验就抛异常，整个 App 直接闪退，装也装不上；
 *       点第二次时目录里已有半个包，连「开始下载」之前的存量校验也会崩。
 *       现在是真的算 SHA-256。</li>
 *   <li><b>断点续传</b>：手机网络下载 2 MB 的包，经常下到 80~90% 被对端掐断
 *       （实测 Gitee：1997820 / 2281594 字节处 SSL_ERROR_SYSCALL）。以前一次失败就换下一个源，
 *       而另外两个源（jsDelivr / raw.githubusercontent）在国内容易被重置或连不上，
 *       于是永远下不完。现在同一个源会带 {@code Range: bytes=N-} 接着下，
 *       下不动才换源；进度条也能取消。</li>
 * </ol>
 */
public final class Updater {
    private static final String MIME = "application/vnd.android.package-archive";
    private static boolean showing = false;
    /** 用户点了「取消」——下载线程每轮都看它 */
    static volatile boolean abortDl = false;

    private Updater() {
    }

    /* ==================== 入口 ==================== */

    static void download(final Activity activity, final Cloud.M m) {
        if (activity == null || m == null || m.urls.isEmpty()) {
            return;
        }
        File dir = ApkProvider.dir(activity);
        if (!dir.exists() && !dir.mkdirs()) {
            Toast.makeText(activity, "建不出下载目录，空间可能满了", 1).show();
            return;
        }
        final File file = new File(dir, "ledao-v" + safe(m.name) + ".apk");
        /* 已经有一份完整且校验通过的包 → 直接装，不用再下 */
        try {
            if (file.exists() && file.length() > 0
                    && (m.size <= 0 || file.length() == m.size)
                    && (m.sha.length() == 0 || m.sha.equalsIgnoreCase(shaOf(file)))) {
                install(activity, file, m.sha.length() > 0);
                return;
            }
        } catch (Throwable ignore) {
            /* 校验出问题就当没有，接着下（绝不能因此崩掉） */
        }
        abortDl = false;
        /* ★ v5.0.23：下载源也按「谁通走谁」排 —— 清单是从哪个主机拉通的，那个主机上的
           安装包链接排最前，其余（Gitee / GitHub / jsDelivr）照清单顺序垫底；
           一个源没进展就立刻换下一个，见 runDownload 里 pass == 0 那支。 */
        final java.util.List<String> srcs = Cloud.rank(m.urls,
                Cloud.host(Cloud.sp(activity).getString(Cloud.K_GOOD, "")));
        if (srcs.isEmpty()) {
            return;
        }
        final ProgressDialog pd = new ProgressDialog(activity);
        pd.setTitle("正在下载 v" + m.name);
        pd.setMessage("正在连接…");
        pd.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);
        pd.setMax(100);
        pd.setCancelable(true);
        pd.setOnCancelListener(new DialogInterface.OnCancelListener() {
            @Override
            public void onCancel(DialogInterface dialogInterface) {
                abortDl = true;
            }
        });
        try {
            pd.setButton(DialogInterface.BUTTON_NEGATIVE, "取消", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialogInterface, int i) {
                    abortDl = true;
                    try {
                        dialogInterface.dismiss();
                    } catch (Throwable ignore) {
                    }
                }
            });
        } catch (Throwable ignore) {
        }
        try {
            pd.show();
        } catch (Throwable th) {
            Toast.makeText(activity, "弹不出下载框：" + th, 1).show();
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                runDownload(m, srcs, file, activity, pd);
            }
        }, "ledao-dl").start();
    }

    /* ==================== 下载线程 ==================== */

    static void runDownload(final Cloud.M m, final java.util.List<String> srcs, final File file,
                            final Activity activity, final ProgressDialog pd) {
        final long want = m.size;
        String lastErr = "所有源都没下起来（手机这会儿可能有网但连不上这几个域名）";
        boolean ok = false;
        final int srcN = srcs.size();
        /* 残留的包比目标还大（换过版本、或上次下的别的包）→ 直接作废，否则续传会把头砍歪 */
        try {
            if (want > 0 && file.exists() && file.length() > want) {
                file.delete();
            }
        } catch (Throwable ignore) {
        }
        for (int pass = 0; pass < 2 && !ok && !abortDl; pass++) {
            if (pass > 0) {
                try {
                    file.delete();
                } catch (Throwable ignore) {
                }
                Log.d(AppPrefs.NAME, "第一遍没成，清掉残包从头再来");
            }
        for (int si = 0; si < srcN && !ok && !abortDl; si++) {
            final String url = srcs.get(si);
            int seg = 0;
            int noGain = 0;
            while (seg < 8 && !ok && !abortDl) {
                long have = file.exists() ? file.length() : 0L;
                if (want > 0 && have >= want) {
                    break;
                }
                HttpURLConnection conn = null;
                InputStream in = null;
                FileOutputStream fos = null;
                boolean gained = false;
                try {
                    conn = (HttpURLConnection) new URL(Cloud.encodeUrl(url)).openConnection();
                    conn.setConnectTimeout(10000);
                    conn.setReadTimeout(20000);
                    conn.setInstanceFollowRedirects(true);
                    conn.setRequestProperty("User-Agent", "ledao-helper");
                    conn.setRequestProperty("Accept-Encoding", "identity");
                    if (have > 0) {
                        conn.setRequestProperty("Range", "bytes=" + have + "-");
                    }
                    int code = conn.getResponseCode();
                    if (code == 416) {                 /* 断点越界：残包作废，从头来 */
                        file.delete();
                        lastErr = "断点越界，重下";
                        seg++;
                        continue;
                    }
                    if (code != 200 && code != 206) {
                        lastErr = "服务器回 " + code;
                        break;                          /* 这个源不通，换下一个 */
                    }
                    boolean resume = (code == 206) && have > 0;
                    long done = resume ? have : 0L;
                    long total = want > 0 ? want : (long) conn.getContentLength();
                    in = conn.getInputStream();
                    fos = new FileOutputStream(file, resume);
                    byte[] buf = new byte[16384];
                    int lastPct = -1;
                    while (!abortDl) {
                        int read;
                        try {
                            read = in.read(buf);
                        } catch (Throwable th) {
                            lastErr = "读断了：" + shortOf(th);
                            break;                      /* 留着已下的字节，下一轮续传 */
                        }
                        if (read <= 0) {
                            break;
                        }
                        fos.write(buf, 0, read);
                        done += read;
                        if (total > 0) {
                            int pct = (int) (100L * done / total);
                            if (pct != lastPct) {
                                lastPct = pct;
                                final int fPct = pct;
                                final long fDone = done;
                                final long fTotal = total;
                                final int fSrc = si + 1;
                                final int fSeg = seg + 1;
                                activity.runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        progress(activity, pd, fPct, fDone, fTotal, fSrc, srcN, fSeg);
                                    }
                                });
                            }
                        }
                    }
                    try {
                        fos.flush();
                    } catch (Throwable ignore) {
                    }
                    if (total > 0 && done >= total) {
                        ok = true;
                    } else {
                        lastErr = "只下到 " + done + " / " + total + " 字节";
                    }
                } catch (Throwable th) {
                    lastErr = shortOf(th);
                    Log.d(AppPrefs.NAME, "下载失败（源" + (si + 1) + "）：" + lastErr);
                } finally {
                    if (fos != null) {
                        try {
                            fos.close();
                        } catch (Throwable ignore) {
                        }
                    }
                    if (in != null) {
                        try {
                            in.close();
                        } catch (Throwable ignore) {
                        }
                    }
                    if (conn != null) {
                        try {
                            conn.disconnect();
                        } catch (Throwable ignore) {
                        }
                    }
                }
                if (ok) {
                    break;
                }
                gained = (file.exists() ? file.length() : 0L) > have;
                if (!gained) {
                    noGain++;
                    /* ★ v5.0.23：第一遍**一个源没进展就换下一个**（用户要的就是「不成功直接换」，
                       以前一个死源要白等两次连接超时）；第二遍再把每个源多试一次，兜住偶发断流。 */
                    if (noGain >= (pass == 0 ? 1 : 2)) {
                        break;                          /* 这个源一点都下不来，换源 */
                    }
                } else {
                    noGain = 0;
                }
                seg++;
            }
            if (!ok && !abortDl) {
                Log.d(AppPrefs.NAME, "源" + (si + 1) + " 没下完：" + lastErr);
            }
        }
        /* 长度 + sha256 双校验（校验本身绝不允许把线程炸掉） */
        if (ok) {
            if (want > 0 && file.length() != want) {
                ok = false;
                lastErr = "长度不对：" + file.length() + " / " + want;
            } else if (m.sha.length() > 0) {
                String got = "";
                try {
                    got = shaOf(file);
                } catch (Throwable ignore) {
                }
                if (!m.sha.equalsIgnoreCase(got)) {
                    file.delete();
                    ok = false;
                    lastErr = "校验没通过（sha256 对不上，包已删）";
                }
            }
        }
        }
        if (abortDl) {
            ok = false;
            lastErr = "已取消（已下的部分留着，下次接着下）";
        }
        final boolean fOk = ok;
        final String fErr = lastErr;
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                finish(activity, pd, fOk, fErr, m, file);
            }
        });
    }

    static void progress(Activity activity, ProgressDialog pd, int pct, long done, long total,
                         int src, int srcN, int seg) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        try {
            pd.setProgress(pct);
            pd.setMessage(String.format(Locale.US, "%.1f / %.1f MB　源 %d/%d　第 %d 段",
                    done / 1048576.0d, total / 1048576.0d, src, srcN, seg));
        } catch (Throwable ignore) {
        }
    }

    static void finish(final Activity activity, ProgressDialog pd, boolean ok, String err,
                       final Cloud.M m, File file) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        try {
            pd.dismiss();
        } catch (Throwable ignore) {
        }
        if (ok) {
            install(activity, file, m.sha.length() > 0);
            return;
        }
        /* 失败不再一闪而过的 Toast —— 给三颗键，用户自己选下一步 */
        final String page = (m.page != null && m.page.startsWith("http"))
                ? m.page
                : (m.urls.isEmpty() ? Cloud.PAGE : m.urls.get(0));
        try {
            String msg = "原因：" + (err == null || err.trim().length() == 0 ? "未知" : err.trim())
                    + "\n\n已下的部分会留着，点「重试」接着下，不用从头来。"
                    + "\n实在下不动就走浏览器：网页里那颗下载链接能续传，比软件里这个下载器皮实。";
            final AlertDialog[] holder = new AlertDialog[1];
            LinearLayout card = dialogBase(activity, "refresh", "下载没成功", msg);
            card.addView(dialogBtn(activity, "重试", Mbe.ORANGE, holder, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialogInterface, int i) {
                    download(activity, m);
                }
            }));
            card.addView(dialogBtn(activity, "用浏览器下载", Mbe.TEAL_SOFT, holder, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialogInterface, int i) {
                    openUrl(activity, page);
                }
            }));
            card.addView(dialogBtn(activity, "关闭", Mbe.GRAY, holder, null));
            holder[0] = Mbe.showCardDialog(activity, card);
        } catch (Throwable th) {
            Toast.makeText(activity, "下载失败（" + err + "）", 1).show();
        }
    }

    /* ==================== 安装 ==================== */

    static void install(Activity activity, File file, boolean z) {
        boolean z2;
        if (!ApkProvider.validName(file.getName())) {
            Toast.makeText(activity, "安装包名字不对，已放弃", 1).show();
            return;
        }
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                z2 = activity.getPackageManager().canRequestPackageInstalls();
            } catch (Throwable unused) {
                z2 = true;
            }
            if (!z2) {
                Toast.makeText(activity, "还差一步：在系统设置里把「允许安装未知应用」给助手打开，然后回来再点一次「立即更新」（包已经下好了，不用重下）", 1).show();
                try {
                    try {
                        activity.startActivity(new Intent("android.settings.MANAGE_UNKNOWN_APP_SOURCES", Uri.parse("package:" + activity.getPackageName())));
                        return;
                    } catch (Throwable unused2) {
                        activity.startActivity(new Intent("android.settings.SECURITY_SETTINGS"));
                        return;
                    }
                } catch (Throwable unused3) {
                    return;
                }
            }
        }
        Intent intent = new Intent("android.intent.action.VIEW");
        intent.setDataAndType(ApkProvider.uriOf(file.getName()), MIME);
        intent.addFlags(268435457);
        try {
            activity.startActivity(intent);
            if (z) {
                Toast.makeText(activity, "已校验通过，接着在系统弹窗里点「安装」", 1).show();
            }
        } catch (Throwable th) {
            Toast.makeText(activity, "叫不起系统安装器：" + String.valueOf(th), 1).show();
            Log.d(AppPrefs.NAME, "安装失败：" + String.valueOf(th));
        }
    }

    /* ==================== 更新弹窗（★ v5.0.47 MBE 卡片） ==================== */

    private static int dp(Activity a, int v) {
        return (int) (v * a.getResources().getDisplayMetrics().density + 0.5f);
    }

    private static LinearLayout dialogBase(Activity activity, String icon, String title, String message) {
        LinearLayout card = Mbe.dialogCard(activity);
        LinearLayout head = new LinearLayout(activity);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        ImageView ic = new ImageView(activity);
        ic.setImageDrawable(new MbeIcon(activity, icon, 24f));
        head.addView(ic, new LinearLayout.LayoutParams(dp(activity, 28), dp(activity, 28)));
        TextView tv = UiKit.label(activity, title, 17.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(Mbe.INK);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1.0f);
        tlp.leftMargin = dp(activity, 9);
        head.addView(tv, tlp);
        card.addView(head);
        if (message != null && message.length() > 0) {
            TextView msg = UiKit.label(activity, message, 12.5f);
            msg.setTextColor(Mbe.INK);
            msg.setLineSpacing(dp(activity, 3), 1.12f);
            msg.setPadding(0, dp(activity, 8), 0, dp(activity, 4));
            ScrollView sv = new ScrollView(activity);
            sv.setFillViewport(false);
            sv.addView(msg, new ScrollView.LayoutParams(-1, -2));
            int maxH = Math.min((int) (activity.getResources().getDisplayMetrics().heightPixels * 0.46d), dp(activity, 360));
            card.addView(sv, new LinearLayout.LayoutParams(-1, maxH));
        }
        return card;
    }

    private static View dialogBtn(final Activity activity, String text, int fill,
                                  final AlertDialog[] holder, final DialogInterface.OnClickListener click) {
        return Mbe.dialogBtn(activity, text, fill, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (click != null) {
                    click.onClick(holder[0], -1);
                }
                if (holder[0] != null) {
                    holder[0].dismiss();
                }
            }
        });
    }

    public static void prompt(final Activity activity, final Cloud.M m, final int i) {
        if (activity == null || activity.isFinishing() || showing || activity.getPackageManager() == null) {
            return;
        }
        showing = true;
        Cloud.myVer(activity);
        StringBuilder sb = new StringBuilder("当前 v");
        sb.append(verName(activity));
        sb.append("  →  新版本 v");
        sb.append(m.name);
        sb.append("（");
        sb.append(mb(m.size));
        sb.append("）\n\n");
        if (m.note != null && m.note.trim().length() > 0) {
            sb.append("这一版：");
            sb.append(m.note.trim());
            sb.append("\n\n");
        }
        sb.append("装完还是同一个包名、同一把签名 —— 直接覆盖安装，身份、设置、日志都还在，不用重新提取。");
        if (i == 2) {
            sb.append("\n\n⚠ 这一版低于最低支持版本，不更新会跑不了。");
        }
        String title = (i == 2 ? "必须更新到 v" : "发现新版本 v") + m.name;
        try {
            final AlertDialog[] holder = new AlertDialog[1];
            LinearLayout card = dialogBase(activity, "download", title, sb.toString());
            card.addView(dialogBtn(activity, "立即更新", Mbe.ORANGE, holder, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialogInterface, int i2) {
                    showing = false;
                    download(activity, m);
                }
            }));
            if (m.page != null && m.page.startsWith("http")) {
                card.addView(dialogBtn(activity, "去仓库看看", Mbe.TEAL_SOFT, holder, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialogInterface, int i2) {
                        showing = false;
                        openUrl(activity, m.page);
                    }
                }));
            }
            if (i == 2) {
                card.addView(dialogBtn(activity, "退出助手", Mbe.GRAY, holder, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialogInterface, int i2) {
                        showing = false;
                        activity.finish();
                    }
                }));
            } else {
                card.addView(dialogBtn(activity, "以后再说", Mbe.GRAY, holder, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialogInterface, int i2) {
                        showing = false;
                        Cloud.sp(activity).edit().putInt("upd_skip", m.ver).apply();
                    }
                }));
            }
            holder[0] = Mbe.showCardDialog(activity, card);
            if (holder[0] != null) {
                holder[0].setCancelable(i != 2);
                holder[0].setOnDismissListener(new DialogInterface.OnDismissListener() {
                    @Override
                    public void onDismiss(DialogInterface dialogInterface) {
                        showing = false;
                    }
                });
            }
        } catch (Throwable th) {
            showing = false;
            Log.d(AppPrefs.NAME, "更新弹窗失败：" + String.valueOf(th));
        }
    }

    /**
     * 清单是从缓存拿到的（这一次几个源全没拉到）。
     * 以前这种情况会直接说「已是最新：vX」，用户以为查过了、其实查的是几天前的缓存 ——
     * 这也是「明明发了新版，他点更新却说已是最新」的来源。这里改成说实话 + 给下载页。
     */
    public static void cacheOnly(final Activity activity, final Cloud.M m, String how) {
        if (activity == null || activity.isFinishing() || showing) {
            return;
        }
        showing = true;
        final String page = (m.page != null && m.page.startsWith("http")) ? m.page : Cloud.PAGE;
        try {
            final AlertDialog[] holder = new AlertDialog[1];
            String msg = "三个源都没通（" + (how == null ? "" : how.trim()) + "）。\n\n"
                    + "下面这个 v" + (m.name == null || m.name.length() == 0 ? String.valueOf(m.ver) : m.name)
                    + " 是**上次**拉到的清单，只能代表那天的情况，可能已经有更新的版本了。\n\n"
                    + "等网络好了会自动再查；现在想装最新的，点「用浏览器下载」去仓库拿。";
            LinearLayout card = dialogBase(activity, "refresh", "这次没拉到更新清单", msg);
            card.addView(dialogBtn(activity, "用浏览器下载", Mbe.ORANGE, holder, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialogInterface, int i) {
                    showing = false;
                    openUrl(activity, page);
                }
            }));
            card.addView(dialogBtn(activity, "知道了", Mbe.GRAY, holder, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialogInterface, int i) {
                    showing = false;
                }
            }));
            holder[0] = Mbe.showCardDialog(activity, card);
            if (holder[0] != null) {
                holder[0].setCancelable(true);
                holder[0].setOnDismissListener(new DialogInterface.OnDismissListener() {
                    @Override
                    public void onDismiss(DialogInterface dialogInterface) {
                        showing = false;
                    }
                });
            }
        } catch (Throwable th) {
            showing = false;
            Log.d(AppPrefs.NAME, "缓存提示弹窗失败：" + String.valueOf(th));
        }
    }

    public static void manualFail(final Activity activity, String str) {
        if (activity == null || activity.isFinishing() || showing) {
            return;
        }
        showing = true;
        final String trim = (str == null || str.trim().length() == 0) ? "（没有更多细节）" : str.trim();
        try {
            final AlertDialog[] holder = new AlertDialog[1];
            String msg = "拉清单的结果：\n" + trim + "\n\n要么手机这会儿没网，要么这几个域名被网络/安全管家拦了。清单本身很小（不到 1 KB），网络一恢复就会自动再查一次。\n\n着急的话点「打开仓库」自己下 —— 安装包和更新清单在同一个仓库里。";
            LinearLayout card = dialogBase(activity, "refresh", "查不到更新清单", msg);
            card.addView(dialogBtn(activity, "打开仓库", Mbe.ORANGE, holder, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialogInterface, int i) {
                    showing = false;
                    openUrl(activity, Cloud.PAGE);
                }
            }));
            card.addView(dialogBtn(activity, "知道了", Mbe.GRAY, holder, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialogInterface, int i) {
                    showing = false;
                }
            }));
            holder[0] = Mbe.showCardDialog(activity, card);
            if (holder[0] != null) {
                holder[0].setCancelable(true);
                holder[0].setOnDismissListener(new DialogInterface.OnDismissListener() {
                    @Override
                    public void onDismiss(DialogInterface dialogInterface) {
                        showing = false;
                    }
                });
            }
        } catch (Throwable th) {
            showing = false;
            Log.d(AppPrefs.NAME, "更新失败弹窗失败：" + String.valueOf(th));
        }
    }

    /* ==================== 小工具 ==================== */

    public static String mb(long j) {
        return j <= 0 ? "大小未知" : String.format(Locale.US, "%.1f MB", j / 1048576.0d);
    }

    static void openUrl(Activity activity, String str) {
        try {
            activity.startActivity(new Intent("android.intent.action.VIEW", Uri.parse(str)));
        } catch (Throwable unused) {
            Toast.makeText(activity, "没有能打开网页的应用", 0).show();
        }
    }

    public static String safe(String str) {
        if (str == null) {
            return "x";
        }
        String replaceAll = str.replaceAll("[^0-9A-Za-z._-]", "");
        return replaceAll.length() == 0 ? "x" : replaceAll;
    }

    /** 文件的 SHA-256（小写十六进制）；出错返回空串。v5.0.17 之前这里是反编译空壳，一调就抛异常。 */
    public static String shaOf(File f) {
        FileInputStream fis = null;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            fis = new FileInputStream(f);
            byte[] buf = new byte[8192];
            int n;
            while ((n = fis.read(buf)) > 0) {
                md.update(buf, 0, n);
            }
            byte[] d = md.digest();
            StringBuilder sb = new StringBuilder(d.length * 2);
            for (byte b : d) {
                sb.append(String.format(Locale.US, "%02x", Integer.valueOf(b & 255)));
            }
            return sb.toString();
        } catch (Throwable th) {
            return "";
        } finally {
            if (fis != null) {
                try {
                    fis.close();
                } catch (Throwable ignore) {
                }
            }
        }
    }

    /** 异常压成一行，别把几百字的堆栈塞进对话框 */
    static String shortOf(Throwable th) {
        if (th == null) {
            return "未知错误";
        }
        String s = String.valueOf(th);
        if (s.length() > 180) {
            s = s.substring(0, 180) + "…";
        }
        return s;
    }

    static String verName(Activity activity) {
        try {
            return activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0).versionName;
        } catch (Throwable unused) {
            return "?";
        }
    }
}
