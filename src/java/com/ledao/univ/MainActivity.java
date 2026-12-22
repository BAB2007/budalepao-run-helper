package com.ledao.univ;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.Outline;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.method.ScrollingMovementMethod;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.Base64;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.ledao.univ.CampusMapView;
import com.ledao.univ.Ledao;
import com.ledao.univ.LocalProxy;
import com.ledao.univ.RouteGen;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.InputStream;
import java.net.URLDecoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.TreeMap;
import org.json.JSONObject;

/* loaded from: classes.dex */
public class MainActivity extends Activity implements Ledao.Log {
    private static volatile boolean FACE_ARCHIVED_THIS_RUN = false;
    private static final long FACE_MAX_BYTES = 8388608;
    private static volatile boolean FACE_USED_THIS_RUN = false;
    private static final String HELP_TEXT = "【使用说明】\n\n1. 点「提取令牌」，等身份变成「已就绪」，登录态变为绿（保活）。最新版本登录态可以保持和步道乐跑类似的长活，提取一次令牌可长期有效，不必反复提取令牌；但是会把步道乐跑本体的登录态给踹死，踹死就踹死了，不要再登录了。助手软件也可以看「学期目标」「已完成数」「乐跑记录」「周校排行」等一系列常备功能；\n2. 点「人脸上传」，按本校要求把照片传好（本校不扫脸就不用管）。\n3. 点「规划路线」自己画一条线，线要经过本场必过的打卡点。\n4. 点「开始跑步」，它会自动开跑、自动收尾；本软件不提供中途刹车功能，画完路线等着跑完就行；成功一场后路线存档会清空，下场重新画线即可（同点 / 同线也可以）。\n\n⚠ 刷跑期间可以开小窗去干别的，但不要息屏（息屏后定位会断，这一场就作废）。\n⚠ 中途不要重新进「步道乐跑」，最好直接把它从后台划掉。\n有其他不明白的联系煮波。";
    /** 要红字加粗的那几个字 */
    private static final String HELP_RED = "不要息屏";
    private static final long LEDAO_DWELL_MS = 22000;
    private static volatile MainActivity LIVE = null;
    private static final String PKG_LEDAO = "com.lptiyu.tanke";
    private static final String PREF = "ledao";
    private static final int REQ_FACE_MID = 8806;
    private static final int REQ_FACE_PRE = 8804;
    private static final int REQ_PICK_AVATAR = 8805;
    private static final int REQ_PICK_BG = 8803;
    private static final int REQ_PICK_MARKER = 8802;
    private static final int REQ_VPN = 8801;
    private static volatile boolean RUN_ACTIVE = false;
    private static volatile Ledao RUN_LEDAO = null;
    private static volatile Thread RUN_WORKER = null;
    private static final String SLOT_MID = "mid";
    private static final String SLOT_PRE = "pre";
    private static final double TICK_SEC = 6.0d;
    /**
     * ★ v5.0.22：剪贴板一次最多放多少字。
     * Android 的 Binder 单次事务 1 MB，放 12 万字（UTF-16 约 240 KB）留足余量；
     * 再多就不是「写不进去」而是「贴到 QQ 里被对方截断」了 —— 所以完整的走「📤 导出日志」。
     */
    private static final int CLIP_MAX = 120000;
    /** 界面日志框只显示最近这么多字（纯粹为了 TextView 不卡）；完整那份在 files/log_full.log */
    private static final int LOG_SHOW_MAX = 200000;
    private static volatile double forcedKm;
    private static volatile long termFetchedAt;
    private Button btnClear;
    private Button btnCopyLog;
    /** ★ v5.0.22：导出完整日志文件（剪贴板装不下的那部分走这里，一个字都不丢） */
    private Button btnExport;
    private Button btnFaceMid;
    private Button btnFacePre;
    /** 「🧑 人脸上传」入口（首页只剩这一个刷脸按钮，点进去才是独立的刷脸页） */
    private Button btnFaceUpload;
    private Button btnMenu;
    private Button btnMini;
    private Button btnMore;
    private Button btnProxyHelp;
    private Button btnRun;
    private Button btnSniff;
    /** ★ v5.0.28（1.5）：多跑区学校切换入口（Run/setRunZone → 重拉 beforeRunV260） */
    private Button btnZone;
    /** P8：上一轮杀本体的时刻（8 秒节流，避免抓包回调把本体杀穿） */
    private static long LAST_KILL_MS = 0L;
    private LinearLayout contentRoot;
    private View drawerHolder;
    private LinearLayout drawerPanel;
    private volatile Ledao ledao;
    private CampusMapView map;
    /** 整页的滚动容器（内容一屏放不下，日志卡固定在下面自己滚） */
    private ScrollView pageScroll;
    /** 当前场地（跑区 + 打卡点池），没提取令牌就是空 */
    private Campus campus;
    /** 用户手绘规划出来的路线；有它就不再随机生成 */
    private RouteGen.Path sketchPath;
    /** 当前地图上那条预览路线（手绘的或自动串的），起跑就从它的第一个点开始 */
    private RouteGen.Path planPath;
    private LinearLayout markGrid;
    private LocalProxy proxy;
    private FrameLayout rootFrame;
    private LinearLayout routeBody;
    private ScrollView scLog;
    /** 人脸提示弹窗的句柄：点「试传」时先把弹窗关掉，好让用户直接看到日志 */
    private AlertDialog[] tipDlgHolder;
    private View scrim;
    private TextView tvAutoInfo;
    private TextView tvIdentBrief;
    /** 令牌保活 + 步道乐跑锁死状态（首页身份区里那两行） */
    private TextView tvLease;
    /** ★ v5.0.46：登录态（绿=保活 / 红=失效）与学期目标/已完成 */
    private TextView tvLoginState;
    private TextView tvTermStats;
    private Mbe.Progress termProgress;
    private TextView tvTermPct;
    private volatile String statExtra = "";
    private TextView tvLog;
    private TextView tvRouteHead;
    private TextView tvRouteInfo;
    private TextView tvStatus;
    private TextView tvTitle;
    private TextView updTip;
    private Thread worker;
    private final List<View> cards = new ArrayList();
    private final List<Button> tinted = new ArrayList();
    private float btnAlpha = 1.0f;
    private String identCache = "";
    private boolean drawerOpen = false;
    private int drawerW = 292;
    private int sniffHits = 0;
    /** 日志刷新合并：短时间一堆 log 只 setText 一次（界面更顺滑） */
    private boolean showPending = false;
    private final Runnable showTask = new Runnable() { // 60ms 合并刷新
        @Override // java.lang.Runnable
        public final void run() {
            showPending = false;
            refreshShow();
            if (System.currentTimeMillis() <= logHoldUntil || scLog == null) {
                return;
            }
            scLog.post(new Runnable() {
                @Override // java.lang.Runnable
                public final void run() {
                    scLog.fullScroll(130);
                }
            });
        }
    };
    /** 上次打「身份已就绪」的时刻：抓包停下时几条在途请求会连打 4 次，6 秒内只认第一次 */
    private long identityReadyAt = 0L;
    private boolean pendingAutorun = false;
    private boolean legacyFaceChecked = false;
    private String vaultTestEntryName = "";
    private String vaultTestIdentBackup = "";
    private volatile boolean dead = false;
    private boolean quickFallbackArmed = false;
    private final TreeMap<String, String> sniffKv = new TreeMap<>();
    private boolean vpnMode = false;
    private boolean sniffAfterVpnGrant = false;
    private boolean recordMode = false;
    private boolean sysProxyOwned = false;
    private boolean routeOpen = true;
    private long logHoldUntil = 0;
    private String routePair = null;
    private int routeKpHit = 0;
    private double planKm = 0.0d;
    private int[] planPair = null;
    private String[] planIds = null;
    private long planSeed = 0;
    private int[] planCpN = null;
    /** 上一场跑成功了 —— 那条线和那组打卡点当场作废，必须重新画（一件一废） */
    private boolean planDead = false;
    /** ★ v5.0.27：用户已确认「不在计分时段仍然开跑」，避免重复弹确认框 */
    private boolean windowOverride = false;
    private long lastRouteRefresh = 0;
    private final Random rnd = new Random();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final StringBuilder logBuf = new StringBuilder();
    /** ★ v5.0.22：界面日志被裁掉的行数（显示层的账；复制/导出读盘上完整那份，不受它影响） */
    private int logTrimmed = 0;
    private String lastPrepareError = "";
    /** ★ v5.0.38：本次提取是否已从响应方向拿到新令牌（拿到后请求方向不得再覆盖 token 组字段） */
    private volatile boolean gotTokenResp = false;
    /** ★ v5.0.38：本次提取是否已派发过 onIdentityReady（防重复 stopSniff / 重复复核） */
    private volatile boolean identityDispatched = false;
    private int sniffRound = 0;
    private long sniffFirstHitMs = 0;
    private int sniffDecryptFail = 0;
    /** ★ v5.0.40：回包诊断（抓不到续期令牌时能看出是 102 / 接口报错 / 回包结构不认识） */
    private int sniffRespSeen = 0;
    private final java.util.HashMap<String, Integer> sniffRespDiag = new java.util.HashMap<String, Integer>();
    private volatile long notiAt = 0;

    private void appendCapture(String str, String str2, String str3) {
        try {
            FileWriter fileWriter = new FileWriter(new File(getExternalFilesDir(null), "capture.log"), true);
            fileWriter.write("=== " + str + str2 + " @" + (System.currentTimeMillis() / 1000) + "\n");
            if (str3 == null) {
                str3 = "(空)";
            }
            fileWriter.write(str3 + "\n\n");
            fileWriter.close();
        } catch (Exception e) {
            log("写 capture.log 失败: " + String.valueOf(e));
        }
    }

    private void applyMode() {
        TextView textView = this.tvAutoInfo;
        if (textView == null) {
            return;
        }
        textView.setVisibility(0);
        this.tvAutoInfo.setText("跑步参数：按「本校规则 beforeRunV260」自动设置（无需选择）\n· 里程 / 配速 / 打卡点 / 计分时段全来自服务端规则（多时段按当前时段生效）\n· 地图上只放本校跑区和打卡点，路线你自己画（或让程序按就近串点）\n· 速度连续变化（不是每段跳一个值），加减速限幅，像真人");
    }

    private void applyRouteOpen() {
        LinearLayout linearLayout = this.routeBody;
        if (linearLayout == null || this.tvRouteHead == null) {
            return;
        }
        if (this.routeOpen) {
            if (linearLayout.getVisibility() != 0) {
                linearLayout.setVisibility(0);
                linearLayout.setAlpha(0.0f);
                linearLayout.setTranslationY(-dp(6));
                linearLayout.animate().alpha(1.0f).translationY(0.0f).setDuration(190L)
                        .setInterpolator(new DecelerateInterpolator()).start();
            }
        } else {
            linearLayout.animate().cancel();
            linearLayout.setVisibility(8);
        }
        refreshRouteHead();
    }

    /**
     * ★ v5.0.46：界面去手绘/AI 味 —— 固定浅色干净配色（系统字体、白卡片、细边框、单主色）。
     * 主题模块已从侧边栏删除，这里不再跟旧主题/背景照片走。
     */
    private void applyTheme() {
        /* ★ v5.0.47：MBE 粗描边卡通风 —— 固定浅米奶白底 + 青绿主色 + 暖橙辅助；主题模块早已删除 */
        try {
            SharedPreferences tSp = getSharedPreferences("ledao", 0);
            int defBg = Mbe.BG;
            int defFg = Mbe.INK;
            int defAccent = Mbe.TEAL;
            String oldImg = tSp.getString(AppPrefs.K_BGIMG, "");
            if (tSp.getInt(AppPrefs.K_BG, defBg) != defBg
                    || tSp.getInt(AppPrefs.K_FG, defFg) != defFg
                    || tSp.getInt(AppPrefs.K_ACCENT, defAccent) != defAccent
                    || (oldImg != null && oldImg.length() > 0)) {
                tSp.edit().putInt(AppPrefs.K_BG, defBg).putInt(AppPrefs.K_FG, defFg)
                        .putInt(AppPrefs.K_ACCENT, defAccent).putString(AppPrefs.K_BGIMG, "").apply();
            }
        } catch (Throwable unused) {
        }
        int bg = Mbe.BG;
        int ink = Mbe.INK;
        int ink2 = Mbe.INK2;
        this.contentRoot.setBackgroundColor(bg);
        if (this.pageScroll != null) {
            this.pageScroll.setBackgroundColor(bg);
        }
        if (this.tvTitle != null) {
            this.tvTitle.setTextColor(ink);
        }
        if (this.btnMenu != null) {
            this.btnMenu.setTextColor(ink);
        }
        if (this.btnMore != null) {
            this.btnMore.setTextColor(ink);
        }
        if (this.tvIdentBrief != null) {
            this.tvIdentBrief.setTextColor(ink);
        }
        if (this.tvLease != null) {
            this.tvLease.setTextColor(ink2);
        }
        if (this.tvRouteInfo != null) {
            this.tvRouteInfo.setTextColor(ink2);
        }
        if (this.tvLog != null) {
            this.tvLog.setTextColor(ink);
        }
        if (this.tvRouteHead != null) {
            this.tvRouteHead.setTextColor(ink);
        }
        if (this.scLog != null) {
            this.scLog.setBackground(Sketch.flat(this, 0xFFFFFCF5, Mbe.INK, 16f));
        }
        for (View view : this.cards) {
            if (view != this.contentRoot) {
                int idx = this.cards.indexOf(view);
                if (idx == 1 || idx == 2) {
                    view.setBackground(Mbe.cardStars(this, Mbe.WHITE, 22f));
                } else {
                    view.setBackground(Mbe.box(this, Mbe.WHITE, 20f));
                }
                if (view.getPaddingLeft() == 0 && view.getPaddingTop() == 0) {
                    view.setPadding(dp(14), dp(12), dp(14), dp(13));
                }
            }
        }
        if (this.tvStatus != null) {
            styleStatusNote(this.tvStatus, String.valueOf(this.tvStatus.getText()));
        }
        this.btnAlpha = 1.0f;
        repaintButtons();
        if (this.drawerHolder != null) {
            this.drawerHolder.setBackgroundColor(Mbe.CREAM);
            recolorDrawer(this.drawerPanel, ink);
        }
        applyMode();
        String marker = AppPrefs.marker(this);
        String str = "c:#1B7A4B";
        if ("custom".equals(marker)) {
            String customMarker = AppPrefs.customMarker(this);
            CampusMapView campusMapView = this.map;
            if (customMarker != null && customMarker.length() > 0) {
                str = "f:" + customMarker;
            }
            campusMapView.setMarkerSpec(str);
        } else if (marker == null || !marker.startsWith("a:")) {
            this.map.setMarkerSpec(marker);
        } else {
            getSharedPreferences("ledao", 0).edit().putString(AppPrefs.K_MARKER, "c:#2BB8A6").apply();
            if (av0IsEmpty(this)) {
                getSharedPreferences("ledao", 0).edit().putString(AppPrefs.K_AVATAR, marker).apply();
            }
            this.map.setMarkerSpec("c:#2BB8A6");
            log("[图标] 已把旧版选中的内置图片并入定位标注：" + marker);
        }
        String avatar = AppPrefs.avatar(this);
        CampusMapView campusMapView2 = this.map;
        if (avatar == null) {
            avatar = "";
        }
        campusMapView2.setAvatarSpec(avatar);
        if (this.routeBody != null) {
            applyRouteOpen();
        }
    }

    /** 状态条：MBE 徽章 —— 失败红 / 警告橙黄 / 普通奶白 */
    private void styleStatusNote(TextView tv, String s) {
        if (tv == null) {
            return;
        }
        int bg;
        int fg;
        if (s != null && s.startsWith("❌")) {
            bg = Mbe.RED_SOFT;
            fg = Mbe.RED_DARK;
        } else if (s != null && s.startsWith("⚠")) {
            bg = Mbe.YELLOW_SOFT;
            fg = Mbe.ORANGE_DARK;
        } else {
            bg = Mbe.WHITE;
            fg = Mbe.INK;
        }
        tv.setTextColor(fg);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setBackground(Sketch.flat(this, bg, Mbe.INK, 16f));
    }

    private void archiveFaces(String str) {
        if (FACE_ARCHIVED_THIS_RUN) {
            return;
        }
        try {
            long now = System.currentTimeMillis();
            /* ★ v5.0.28（1.6/2.7）：本场所有槽（跑前 / 跑中×N / 跑后）都归档，不再只留两张 */
            java.util.List<FaceSlots.Slot> slots = FaceSlots.plan(SchoolRule.loadFaceEvidence(this));
            StringBuilder kept = new StringBuilder();
            int archived = 0;
            for (int i = 0; i < slots.size(); i++) {
                FaceSlots.Slot s = slots.get(i);
                File f = FaceSlots.file(this, s.key);
                if (!f.isFile() || f.length() == 0) continue;
                File put = FaceVault.put(getFilesDir(), f, s.key, now);
                if (kept.length() > 0) kept.append("、");
                kept.append(s.name).append(' ').append(put != null ? ((put.length() / 1024) + "KB") : "没留成");
                if (put != null) archived++;
            }
            int count = FaceVault.count(getFilesDir(), now);
            if (archived == 0) {
                log("⚠ 照片留存没做成（本场没有可留的人脸槽）—— 不影响跑步，只是这一场不参与查重");
                return;
            }
            FACE_ARCHIVED_THIS_RUN = true;
            log("🗂 已把本场照片留一份（" + str + "）：" + kept + " —— 库里现在 " + count
                    + " 张（只留最近 10 天、过期的自动删；只在本机、只用来查重）");
        } catch (Throwable th) {
            log("⚠ 照片留存出错了（不影响跑步）：" + Err.one(th));
        }
    }

    private void armSniffWatchdog() {
        this.sniffRound = 0;
        this.sniffFirstHitMs = 0L;
        this.sniffDecryptFail = 0;
        this.sniffHits = 0;
        this.ui.postDelayed(new MainActivity$$ExternalSyntheticLambda23(this), 24000L);
    }

    private void askMiniWindow() {
        try {
            LinearLayout linearLayout = new LinearLayout(this);
            linearLayout.setOrientation(1);
            Button qBtnWide = qBtnWide(MiniWindow.allowed(this) ? "① 悬浮窗权限：已经有了 ✅（点这里再看一眼系统那一页）" : "① 开「悬浮窗」权限（系统页面，点一下「允许」就行）", Q.SKY, 12.5f);
            qBtnWide.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda120
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    MainActivity.this.m13lambda$askMiniWindow$0$comledaotesterMainActivity(view);
                }
            });
            linearLayout.addView(qBtnWide);
            Button qBtnWide2 = qBtnWide("② 先看看它长什么样（在右上角挂出来）", Q.MINT, 12.5f);
            qBtnWide2.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda121
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    MainActivity.this.m14lambda$askMiniWindow$1$comledaotesterMainActivity(view);
                }
            });
            linearLayout.addView(qBtnWide2);
            final Button qBtnWide3 = qBtnWide(MiniWindow.prefOn(this) ? "③ 关掉「切走自动缩窗」（现在：开）" : "③ 打开「切走自动缩窗」（现在：关）", Q.LEMON, 12.5f);
            qBtnWide3.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda122
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    MainActivity.this.m15lambda$askMiniWindow$2$comledaotesterMainActivity(qBtnWide3, view);
                }
            });
            linearLayout.addView(qBtnWide3);
            Button qBtnWide4 = qBtnWide("④ 万一这台机器连小窗也冻：打开系统的「自启动 / 后台活动」页", Q.GRAY, 12.5f);
            qBtnWide4.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda123
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    MainActivity.this.m16lambda$askMiniWindow$3$comledaotesterMainActivity(view);
                }
            });
            linearLayout.addView(qBtnWide4);
            Button qBtnWide5 = qBtnWide("⑤ 把状态写进日志（再点「📋 复制日志」发我）", Q.SKY, 12.5f);
            qBtnWide5.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda124
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    MainActivity.this.m17lambda$askMiniWindow$4$comledaotesterMainActivity(view);
                }
            });
            linearLayout.addView(qBtnWide5);
            TextView textView = new TextView(this);
            textView.setTextSize(12.5f);
            textView.setTextColor(Q.INK2);
            textView.setLineSpacing(dp(3), 1.15f);
            textView.setPadding(dp(2), dp(10), dp(2), dp(2));
            textView.setText("—— 它是干什么的 ——\n· 切走时，助手不再干等着被系统冻住，而是在右上角缩成一个小窗。\n· 在跑步：上面是里程 / 用时 / 配速 / 打卡数，点「停」按两下才真停。\n· 没在跑：上面是「未开跑」+ 学期目标 / 已完成次数，最下面那行是当前时间 —— 秒还在跳就说明助手没被冻住；真被冻了，它会在第三行尾巴上写一个「❄卡12s」这样的小记号。\n· 它同时也是「助手还在」的凭证：有可见窗口的进程，系统一般不清理。\n· 跑步时屏幕是锁住不灭的；但你自己按电源键、或者切走太久，屏幕一黑，窗口就不算「可见」了 —— 那一段靠前台服务 + 这条小窗；\n· 少数机器连悬浮窗一起冻 —— 那就点第 ④ 个按钮，把系统那层的「自启动 / 后台活动」全打开。\n\n—— 现在的状态 ——\n" + MiniWindow.statusLine(this) + "\n" + MiniWindow.termLine());
            linearLayout.addView(textView);
            ScrollView scrollView = new ScrollView(this);
            scrollView.addView(linearLayout);
            scrollView.setLayoutParams(new LinearLayout.LayoutParams(-1, Math.min((int) (((double) getResources().getDisplayMetrics().heightPixels) * 0.72d), dp(470))));
            AlertDialog create = new AlertDialog.Builder(this).setTitle("📌 迷你小窗（切走时缩到右上角）").setView(scrollView).setNegativeButton("关闭", (DialogInterface.OnClickListener) null).create();
            create.show();
            Q.style(this, create);
        } catch (Throwable th) {
            logFail("打开迷你小窗说明", th);
        }
    }

    private void askNotifyPermission() {
        try {
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0) {
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 8810);
            }
        } catch (Throwable unused) {
        }
    }

    private String[] assetAvatars() {
        try {
            String[] list = getAssets().list("avatars");
            if (list == null) {
                return new String[0];
            }
            ArrayList arrayList = new ArrayList();
            Arrays.sort(list);
            for (String str : list) {
                if (str.endsWith(".png")) {
                    arrayList.add(str.substring(0, str.length() - 4));
                }
            }
            return (String[]) arrayList.toArray(new String[0]);
        } catch (Throwable unused) {
            return new String[0];
        }
    }

    private String[] assetMarkers() {
        try {
            String[] list = getAssets().list("markers");
            if (list == null) {
                return new String[0];
            }
            ArrayList arrayList = new ArrayList();
            Arrays.sort(list);
            for (String str : list) {
                if (str.endsWith(".png")) {
                    arrayList.add(str.substring(0, str.length() - 4));
                }
            }
            return (String[]) arrayList.toArray(new String[0]);
        } catch (Throwable unused) {
            return new String[0];
        }
    }

    /* 身份与会话唯一入口（原 captureRealId / autoExtract 几层已合并）：只走本机 8899 代理拦截。
       官方 4.3.3 的 xUtils 用 trust-all TrustManager，不校验证书链，所以不用装 CA。 */
    private void startExtract(boolean z) {
        if (RUN_ACTIVE) {
            Toast.makeText(this, "正在跑步中", 0).show();
            return;
        }
        if (LocalProxy.listening()) {
            this.pendingAutorun = this.pendingAutorun || z;
            log("（抓包已经在跑了，就在这等 —— 身份一抓到就自动开跑）");
            setStatus("⏳ 抓包中 —— 请打开步道乐跑");
            return;
        }
        this.pendingAutorun = z;
        this.gotTokenResp = false;
        this.identityDispatched = false;
        log("");
        log("========== 提取令牌 ==========");
        setStatus("⏳ 正在启动抓取…");
        log("   走「本地代理拦截」方式（本机 8899 代理 + VPN / 系统代理）");
        /* ★ v5.0.25：如果之前自动锁死了步道乐跑，这里先解锁，好让本体能打开、登录 */
        AutoLock.unlockAsync(this, "点「提取令牌」→ 先解锁步道乐跑");
        /* ★ v5.0.25：把提取前那份身份备份一下 —— 万一本体拿它手里的旧令牌先被截到、
           验证发现是 102（已失效），验证完会把这份备份恢复回来，免得白丢好链。 */
        try {
            /* ★ v5.0.37 修正：后台/开跑前续期会把新令牌落盘到 SP，identCache 可能还没同步；
               备份优先取 SP 里最新那份，别拿旧的那份当「好链」。 */
            String cur = getSharedPreferences("ledao", 0).getString("ident", "");
            if (cur == null || cur.trim().length() == 0) {
                cur = this.identCache == null ? "" : this.identCache.trim();
            }
            cur = Ledao.sanitizeIdent(cur);
            if (cur != null && cur.length() > 0) {
                getSharedPreferences("ledao_lease", 0).edit().putString("pre_extract_ident", cur).apply();
            }
        } catch (Throwable unused) {
        }
        startSniff();
    }

    private static boolean av0IsEmpty(Context context) {
        String avatar = AppPrefs.avatar(context);
        return avatar == null || avatar.length() == 0;
    }

    private void backupFaceSlot(String str) {
        File file = new File(getFilesDir(), str + ".vaultbak");
        file.delete();
        File faceFile = faceFile(str);
        if (!faceFile.exists() || faceFile.length() == 0) {
            return;
        }
        try {
            copyFile(faceFile, file);
        } catch (Throwable unused) {
        }
    }

    private void buildDrawer() {
        View view = new View(this);
        this.scrim = view;
        view.setBackgroundColor(-1728053248);
        this.scrim.setVisibility(8);
        this.scrim.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda95
            @Override // android.view.View.OnClickListener
            public final void onClick(View view2) {
                MainActivity.this.m27lambda$buildDrawer$0$comledaotesterMainActivity(view2);
            }
        });
        this.rootFrame.addView(this.scrim, new FrameLayout.LayoutParams(-1, -1));
        ScrollView scrollView = new ScrollView(this);
        LinearLayout linearLayout = new LinearLayout(this);
        this.drawerPanel = linearLayout;
        linearLayout.setOrientation(1);
        linearLayout.setPadding(dp(14), dp(2), dp(14), dp(26));
        scrollView.addView(linearLayout);
        this.drawerHolder = scrollView;

        /* 抽屉头：奶茶 IP + 标题 + 版本 */
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(16);
        head.setPadding(0, dp(10), 0, dp(2));
        MascotView drawerMascot = new MascotView(this);
        head.addView(drawerMascot, new LinearLayout.LayoutParams(dp(52), dp(56)));
        LinearLayout headCol = new LinearLayout(this);
        headCol.setOrientation(LinearLayout.VERTICAL);
        headCol.setPadding(dp(9), 0, 0, 0);
        TextView drawerTitle = UiKit.label(this, "步道乐跑助手", 19.0f);
        drawerTitle.setTextColor(Mbe.INK);
        drawerTitle.setTypeface(Typeface.DEFAULT_BOLD);
        headCol.addView(drawerTitle);
        TextView drawerSub = UiKit.label(this, Ver.name(this) + " · 通用版", 10.5f);
        drawerSub.setTextColor(Mbe.INK2);
        drawerSub.setTypeface(Typeface.DEFAULT_BOLD);
        headCol.addView(drawerSub);
        head.addView(headCol, new LinearLayout.LayoutParams(0, -2, 1.0f));
        linearLayout.addView(head);

        /* 使用说明（弹窗式卡片） */
        linearLayout.addView(section("使用说明"));
        LinearLayout helpCard = new LinearLayout(this);
        helpCard.setOrientation(LinearLayout.VERTICAL);
        helpCard.setBackground(Mbe.box(this, Mbe.WHITE, 18f));
        helpCard.setPadding(dp(12), dp(10), dp(12), dp(11));
        TextView textView7 = new TextView(this);
        textView7.setTextSize(12.0f);
        textView7.setTextColor(Mbe.INK);
        textView7.setLineSpacing(dp(3), 1.12f);
        textView7.setText(helpText());
        helpCard.addView(textView7);
        linearLayout.addView(helpCard, new LinearLayout.LayoutParams(-1, -2));

        linearLayout.addView(section("仓库与作者"));
        LinearLayout linearLayout7 = new LinearLayout(this);
        linearLayout7.setOrientation(0);
        Button drawerBtn5 = drawerBtn("Releases");
        Mbe.icon(drawerBtn5, "download", 16f);
        drawerBtn5.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda107
            @Override // android.view.View.OnClickListener
            public final void onClick(View view4) {
                MainActivity.this.m39lambda$buildDrawer$8$comledaotesterMainActivity(view4);
            }
        });
        Button drawerBtn6 = drawerBtn("GitHub 仓库");
        drawerBtn6.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda108
            @Override // android.view.View.OnClickListener
            public final void onClick(View view4) {
                MainActivity.this.m40lambda$buildDrawer$9$comledaotesterMainActivity(view4);
            }
        });
        LinearLayout.LayoutParams dblp1 = new LinearLayout.LayoutParams(0, -2, 1.0f);
        dblp1.setMargins(0, dp(5), dp(3), 0);
        linearLayout7.addView(drawerBtn5, dblp1);
        LinearLayout.LayoutParams dblp2 = new LinearLayout.LayoutParams(0, -2, 1.0f);
        dblp2.setMargins(dp(3), dp(5), 0, 0);
        linearLayout7.addView(drawerBtn6, dblp2);
        linearLayout.addView(linearLayout7);
        LinearLayout linearLayout8 = new LinearLayout(this);
        linearLayout8.setOrientation(0);
        Button drawerBtn7 = drawerBtn("问题反馈");
        drawerBtn7.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda96
            @Override // android.view.View.OnClickListener
            public final void onClick(View view4) {
                MainActivity.this.m29lambda$buildDrawer$10$comledaotesterMainActivity(view4);
            }
        });
        Button drawerBtn8 = drawerBtn("GitHub 主页");
        drawerBtn8.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda97
            @Override // android.view.View.OnClickListener
            public final void onClick(View view4) {
                MainActivity.this.m30lambda$buildDrawer$11$comledaotesterMainActivity(view4);
            }
        });
        LinearLayout.LayoutParams dblp3 = new LinearLayout.LayoutParams(0, -2, 1.0f);
        dblp3.setMargins(0, dp(2), dp(3), 0);
        linearLayout8.addView(drawerBtn7, dblp3);
        LinearLayout.LayoutParams dblp4 = new LinearLayout.LayoutParams(0, -2, 1.0f);
        dblp4.setMargins(dp(3), dp(2), 0, 0);
        linearLayout8.addView(drawerBtn8, dblp4);
        linearLayout.addView(linearLayout8);

        linearLayout.addView(section("开发者留言"));
        LinearLayout devCard = new LinearLayout(this);
        devCard.setOrientation(LinearLayout.VERTICAL);
        devCard.setBackground(Mbe.box(this, Mbe.WHITE, 18f));
        devCard.setPadding(dp(12), dp(10), dp(12), dp(11));
        TextView textView8 = new TextView(this);
        textView8.setTextSize(12.0f);
        textView8.setTextColor(Mbe.INK);
        textView8.setLineSpacing(dp(2), 1.08f);
        textView8.setText(DevNote.MESSAGE);
        devCard.addView(textView8);
        devCard.addView(DevNote.copyRow(this));
        devCard.addView(DevNote.tipBlock(this));
        linearLayout.addView(devCard, new LinearLayout.LayoutParams(-1, -2));

        linearLayout.addView(section("更新"));
        LinearLayout updCard = new LinearLayout(this);
        updCard.setOrientation(LinearLayout.VERTICAL);
        updCard.setBackground(Mbe.box(this, Mbe.WHITE, 18f));
        updCard.setPadding(dp(12), dp(10), dp(12), dp(11));
        TextView textView9 = new TextView(this);
        this.updTip = textView9;
        textView9.setTextSize(11.5f);
        textView9.setTextColor(Mbe.INK);
        textView9.setLineSpacing(dp(2), 1.08f);
        textView9.setText(cloudTipText());
        updCard.addView(textView9);
        linearLayout.addView(updCard, new LinearLayout.LayoutParams(-1, -2));
        Button drawerBtn9 = drawerBtn("检查新版本");
        Mbe.icon(drawerBtn9, "refresh", 16f);
        drawerBtn9.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda98
            @Override // android.view.View.OnClickListener
            public final void onClick(View view4) {
                MainActivity.this.m31lambda$buildDrawer$12$comledaotesterMainActivity(view4);
            }
        });
        linearLayout.addView(drawerBtn9);
        TextView textView10 = new TextView(this);
        textView10.setTextSize(11.5f);
        textView10.setLineSpacing(dp(2), 1.08f);
        textView10.setTextColor(Mbe.RED_DARK);
        textView10.setPadding(0, dp(8), 0, 0);
        textView10.setText("⚠ 若新版本换签名：老版本点「立即更新」会报「签名不一致」装不上，点下面这颗按钮手动下载即可。");
        linearLayout.addView(textView10);
        Button drawerBtn10 = drawerBtn("手动下载最新版");
        Mbe.icon(drawerBtn10, "download", 16f);
        drawerBtn10.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda99
            @Override // android.view.View.OnClickListener
            public final void onClick(View view4) {
                MainActivity.this.m32lambda$buildDrawer$13$comledaotesterMainActivity(view4);
            }
        });
        linearLayout.addView(drawerBtn10);
        FrameLayout.LayoutParams layoutParams3 = new FrameLayout.LayoutParams(this.drawerW, -1);
        layoutParams3.gravity = 8388611;
        scrollView.setVisibility(4);
        this.rootFrame.addView(scrollView, layoutParams3);
        scrollView.setTranslationX(-this.drawerW);
    }

    private View buildUI() {
        this.rootFrame = new FrameLayout(this);
        LinearLayout col = UiKit.col(this);
        col.setPadding(Q.dp(this, 11), Q.dp(this, 10), Q.dp(this, 11), Q.dp(this, 8));
        col.setBackgroundColor(Q.BG);
        this.contentRoot = col;
        this.cards.add(col);
        ScrollView page = new ScrollView(this);
        this.pageScroll = page;
        page.setFillViewport(false);
        page.setOverScrollMode(2);
        page.setBackgroundColor(Q.BG);
        page.setVerticalScrollBarEnabled(true);
        page.addView(col, new ScrollView.LayoutParams(-1, -2));
        this.rootFrame.addView(page, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout card = Q.card(this);
        card.setBackground(Mbe.cardStars(this, Mbe.WHITE, 22f));
        card.setPadding(dp(11), dp(9), dp(11), dp(9));
        LinearLayout row = UiKit.row(this);
        row.setGravity(16);
        MascotView headMascot = new MascotView(this);
        row.addView(headMascot, new LinearLayout.LayoutParams(dp(58), dp(62)));
        LinearLayout col2 = UiKit.col(this);
        col2.setPadding(dp(7), 0, 0, 0);
        TextView label2 = UiKit.label(this, "步道乐跑助手", 19.0f);
        this.tvTitle = label2;
        label2.setTextColor(Mbe.INK);
        label2.setTypeface(Typeface.DEFAULT_BOLD);
        TextView label3 = UiKit.label(this, Ver.name(this), 10.5f);
        label3.setTextColor(Mbe.INK2);
        label3.setTypeface(Typeface.DEFAULT_BOLD);
        col2.addView(this.tvTitle);
        col2.addView(label3);
        row.addView(col2, UiKit.weight());
        this.btnMore = Mbe.iconButton(this, "table", Mbe.WHITE);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(Q.dp(this, 42), Q.dp(this, 42));
        layoutParams.rightMargin = Q.dp(this, 5);
        this.btnMore.setLayoutParams(layoutParams);
        this.btnMore.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda3
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.m41lambda$buildUI$0$comledaotesterMainActivity(view);
            }
        });
        row.addView(this.btnMore);
        Button btn = Mbe.iconButton(this, "book", Mbe.WHITE);
        this.btnMenu = btn;
        btn.setLayoutParams(new LinearLayout.LayoutParams(Q.dp(this, 42), Q.dp(this, 42)));
        btn.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda10
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.m42lambda$buildUI$1$comledaotesterMainActivity(view);
            }
        });
        row.addView(this.btnMenu);
        card.addView(row);
        col.addView(card);
        this.cards.add(card);
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setBackground(Mbe.cardStars(this, Mbe.WHITE, 22f));
        linearLayout.setPadding(dp(14), dp(12), dp(14), dp(13));
        /* ★ v5.0.46：登录态（绿=保活 / 红=失效）+ 学期目标 / 已完成 */
        LinearLayout statusRow = UiKit.row(this);
        statusRow.setGravity(16);
        TextView tvLogin = new TextView(this);
        this.tvLoginState = tvLogin;
        tvLogin.setTextSize(11.5f);
        tvLogin.setTypeface(Typeface.DEFAULT_BOLD);
        tvLogin.setPadding(dp(11), dp(5), dp(11), dp(6));
        tvLogin.setText("● 登录态：失效");
        statusRow.addView(tvLogin);
        linearLayout.addView(statusRow);
        TextView tvTerm = new TextView(this);
        this.tvTermStats = tvTerm;
        tvTerm.setTextSize(12.0f);
        tvTerm.setTextColor(Q.INK);
        tvTerm.setLineSpacing(dp(2), 1.08f);
        tvTerm.setPadding(0, dp(8), 0, 0);
        tvTerm.setText("学期目标 — 次 · 已完成 — 次");
        linearLayout.addView(tvTerm);
        LinearLayout progRow = UiKit.row(this);
        progRow.setPadding(0, dp(6), 0, 0);
        this.termProgress = new Mbe.Progress(this);
        progRow.addView(this.termProgress, new LinearLayout.LayoutParams(0, dp(18), 1.0f));
        this.tvTermPct = Mbe.chip(this, "进度 —", Mbe.YELLOW_SOFT, Mbe.INK);
        LinearLayout.LayoutParams pctLp = new LinearLayout.LayoutParams(-2, -2);
        pctLp.leftMargin = dp(8);
        progRow.addView(this.tvTermPct, pctLp);
        linearLayout.addView(progRow);
        TextView textView = new TextView(this);
        this.tvIdentBrief = textView;
        textView.setTextSize(11.5f);
        this.tvIdentBrief.setTextColor(Color.parseColor("#3A4740"));
        this.tvIdentBrief.setLineSpacing(dp(2), 1.08f);
        this.tvIdentBrief.setPadding(0, dp(8), 0, dp(2));
        this.tvIdentBrief.setText(identStatusText());
        linearLayout.addView(this.tvIdentBrief);
        LinearLayout row2 = UiKit.row(this);
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-1, -2);
        layoutParams2.setMargins(0, dp(4), 0, dp(2));
        /* 两个槽的按钮不再摆到首页，只留一个入口；对象还建着是因为别处的刷新逻辑还要写它们的字 */
        this.btnFacePre = faceBtn(SLOT_PRE, Q.LEMON);
        this.btnFaceMid = faceBtn(SLOT_MID, Q.CORAL);
        this.btnFaceUpload = mkBtn("人脸上传", AppPrefs.hex(Q.LEMON), 13.5f);
        this.btnFaceUpload.setMinHeight(dp(46));
        Mbe.icon(this.btnFaceUpload, "face", 18f);
        this.btnFaceUpload.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                openFaceUpload();
            }
        });
        row2.addView(this.btnFaceUpload, weight());
        linearLayout.addView(row2, layoutParams2);
        /* ★ v5.0.9：原来是一行「透明底 + 紫字」的可点文字，看着不像按钮；
           改成跟「人脸上传 / 提取令牌」同一套 mkBtn 胶囊按钮（换主题会自动跟着变） */
        this.btnMini = mkBtn("迷你小窗", AppPrefs.hex(Q.GRAPE), 12.5f);
        Mbe.icon(this.btnMini, "window", 17f);
        LinearLayout.LayoutParams lpMini = new LinearLayout.LayoutParams(-1, -2);
        lpMini.setMargins(0, dp(6), 0, 0);
        this.btnMini.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda12
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.m50lambda$buildUI$3$comledaotesterMainActivity(view);
            }
        });
        linearLayout.addView(this.btnMini, lpMini);
        /* ★ v5.0.46：「我的」= 个人中心 / 乐跑记录 / 周校排行（都用助手手里的令牌只读拿数据） */
        TextView tvMineHead = new TextView(this);
        tvMineHead.setText("我的");
        tvMineHead.setTextSize(11.0f);
        tvMineHead.setTextColor(Q.INK2);
        tvMineHead.setPadding(dp(2), dp(12), 0, dp(2));
        linearLayout.addView(tvMineHead);
        LinearLayout rowMine = UiKit.row(this);
        Button mineProfile = mkBtn("个人中心", AppPrefs.hex(Q.SKY), 12.0f);
        Mbe.icon(mineProfile, "user", 16f);
        Button mineRecords = mkBtn("乐跑记录", AppPrefs.hex(Q.CORAL), 12.0f);
        Mbe.icon(mineRecords, "doc", 16f);
        Button mineRank = mkBtn("周校排行", AppPrefs.hex(Q.LEMON), 12.0f);
        Mbe.icon(mineRank, "rank", 16f);
        mineProfile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Mine.showProfile(MainActivity.this);
            }
        });
        mineRecords.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Mine.showRecords(MainActivity.this);
            }
        });
        mineRank.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Mine.showRank(MainActivity.this);
            }
        });
        rowMine.addView(mineProfile, weight());
        rowMine.addView(mineRecords, weight());
        rowMine.addView(mineRank, weight());
        linearLayout.addView(rowMine);
        /* ★ v5.0.24：令牌保活状态 + 步道乐跑锁死状态（点文字也能打开引导） */
        TextView tvLease = new TextView(this);
        this.tvLease = tvLease;
        tvLease.setTextSize(11.0f);
        tvLease.setTextColor(Q.INK2);
        tvLease.setLineSpacing(dp(1), 1.0f);
        tvLease.setPadding(dp(2), dp(7), dp(2), dp(1));
        tvLease.setText(LeaseKeeper.statusLine(this));
        tvLease.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                showLockDialog();
            }
        });
        linearLayout.addView(tvLease);
        col.addView(linearLayout);
        this.cards.add(linearLayout);
        TextView label5 = UiKit.label(this, "就绪", 12.5f);
        this.tvStatus = label5;
        label5.setTextColor(Q.INK);
        this.tvStatus.setBackground(Sketch.note(this, Q.PANEL2, Sketch.alpha(Sketch.INK, 0.72f)));
        this.tvStatus.setPadding(Q.dp(this, 13), Q.dp(this, 9), Q.dp(this, 13), Q.dp(this, 10));
        LinearLayout.LayoutParams layoutParams3 = new LinearLayout.LayoutParams(-1, -2);
        layoutParams3.setMargins(0, Q.dp(this, 8), 0, Q.dp(this, 2));
        col.addView(this.tvStatus, layoutParams3);
        LinearLayout row3 = UiKit.row(this);
        LinearLayout.LayoutParams layoutParams4 = new LinearLayout.LayoutParams(-1, -2);
        layoutParams4.setMargins(0, dp(7), 0, 0);
        Button mkBtn = mkBtn("开始跑步", AppPrefs.hex(Q.MINT), 15.5f);
        this.btnRun = mkBtn;
        mkBtn.setMinHeight(dp(50));
        Mbe.icon(mkBtn, "run", 21f);
        Button mkBtn2 = mkBtn("提取令牌", AppPrefs.hex(Q.CORAL), 15.5f);
        this.btnSniff = mkBtn2;
        mkBtn2.setMinHeight(dp(50));
        Mbe.icon(mkBtn2, "token", 20f);
        row3.addView(this.btnRun, weight());
        row3.addView(this.btnSniff, weight());
        col.addView(row3, layoutParams4);
        LinearLayout row4 = UiKit.row(this);
        LinearLayout.LayoutParams layoutParams5 = new LinearLayout.LayoutParams(-1, -2);
        layoutParams5.setMargins(0, dp(5), 0, 0);
        this.btnClear = mkBtn("清空", AppPrefs.hex(Q.GRAY), 12.0f);
        Mbe.icon(this.btnClear, "clear", 16f);
        this.btnCopyLog = mkBtn("复制日志", AppPrefs.hex(Q.SKY), 12.0f);
        Mbe.icon(this.btnCopyLog, "log", 16f);
        /* ★ v5.0.22：多这一颗。剪贴板一次装不下整场日志（放多了贴到 QQ 里也会被对方截断），
           完整那份走文件：写 txt → 系统分享面板 → 发给谁都是一字不差的整份。 */
        this.btnExport = mkBtn("导出日志", AppPrefs.hex(Q.SKY), 12.0f);
        Mbe.icon(this.btnExport, "log", 16f);
        row4.addView(this.btnClear, weight());
        row4.addView(this.btnCopyLog, weight());
        row4.addView(this.btnExport, weight());
        col.addView(row4, layoutParams5);
        LinearLayout card2 = Q.card(this);
        LinearLayout.LayoutParams layoutParams6 = new LinearLayout.LayoutParams(-1, -2);
        layoutParams6.setMargins(0, dp(6), 0, 0);
        LinearLayout soft = Q.soft(this);
        TextView label6 = UiKit.label(this, "", 10.5f);
        this.tvAutoInfo = label6;
        label6.setTextColor(Q.INK);
        this.tvAutoInfo.setLineSpacing(Q.dp(this, 2), 1.0f);
        this.tvAutoInfo.setPadding(Q.dp(this, 2), Q.dp(this, 2), Q.dp(this, 2), Q.dp(this, 2));
        soft.addView(this.tvAutoInfo);
        card2.addView(soft);
        col.addView(card2, layoutParams6);
        this.cards.add(card2);
        LinearLayout card3 = Q.card(this);
        LinearLayout.LayoutParams layoutParams7 = new LinearLayout.LayoutParams(-1, -2);
        layoutParams7.setMargins(0, dp(6), 0, 0);
        TextView label7 = UiKit.label(this, "", 12.5f);
        this.tvRouteHead = label7;
        label7.setTextColor(Q.INK);
        this.tvRouteHead.setPadding(Q.dp(this, 2), Q.dp(this, 4), Q.dp(this, 2), Q.dp(this, 7));
        card3.addView(this.tvRouteHead);
        LinearLayout linearLayout2 = new LinearLayout(this);
        this.routeBody = linearLayout2;
        linearLayout2.setOrientation(1);
        CampusMapView campusMapView = new CampusMapView(this);
        this.map = campusMapView;
        campusMapView.setListener(new CampusMapView.Listener() { // from class: com.ledao.univ.MainActivity.1
            @Override // com.ledao.univ.CampusMapView.Listener
            public void onMapTap(double d, double d2) {
            }

            @Override // com.ledao.univ.CampusMapView.Listener
            public void onMarkerClick(double d, double d2) {
                MainActivity.this.map.animateTo(d, d2, Math.max(17.8d, MainActivity.this.map.getZoom()));
                MainActivity.this.log("[地图] 已跳到当前位置并放大");
            }
        });
        FrameLayout mapWrap = new FrameLayout(this);
        mapWrap.setBackground(Sketch.flat(this, Mbe.CREAM, Mbe.INK, 18f));
        mapWrap.setPadding(dp(3), dp(3), dp(3), dp(3));
        this.map.setClipToOutline(true);
        this.map.setOutlineProvider(new RoundOutline(dp(14)));
        mapWrap.addView(this.map, new FrameLayout.LayoutParams(-1, dp(166)));
        this.routeBody.addView(mapWrap, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout linearLayout3 = new LinearLayout(this);
        linearLayout3.setOrientation(0);
        linearLayout3.setPadding(0, dp(4), 0, 0);
        Button mkBtn3 = mkBtn("＋", AppPrefs.hex(Q.GRAY), 15.0f);
        Button mkBtn4 = mkBtn("－", AppPrefs.hex(Q.GRAY), 15.0f);
        Button mkBtn5 = mkBtn("全校", AppPrefs.hex(Q.GRAY), 11.5f);
        Button mkBtn6 = mkBtn("定位", AppPrefs.hex(Q.SKY), 11.5f);
        Button mkBtn7 = mkBtn("规划路线", AppPrefs.hex(Q.MINT), 12.0f);
        Mbe.icon(mkBtn7, "map", 16f);
        mkBtn3.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda13
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.m51lambda$buildUI$4$comledaotesterMainActivity(view);
            }
        });
        mkBtn4.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda14
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.m52lambda$buildUI$5$comledaotesterMainActivity(view);
            }
        });
        mkBtn5.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda15
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.m53lambda$buildUI$6$comledaotesterMainActivity(view);
            }
        });
        mkBtn7.setOnClickListener(new View.OnClickListener() {
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.openSketch();
            }
        });
        mkBtn6.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda18
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.m56lambda$buildUI$9$comledaotesterMainActivity(view);
            }
        });
        linearLayout3.addView(mkBtn3, weight());
        linearLayout3.addView(mkBtn4, weight());
        linearLayout3.addView(mkBtn5, weight());
        linearLayout3.addView(mkBtn6, weight());
        linearLayout3.addView(mkBtn7, weight2());
        this.routeBody.addView(linearLayout3);
        /* ★ v5.0.28（1.5）：多跑区切换（只有一个跑区时自动隐藏；点了以后下面 updateZoneBtn 会刷新文案） */
        Button zBtn = mkBtn("切换跑区", AppPrefs.hex(Q.SKY), 12.0f);
        Mbe.icon(zBtn, "map", 16f);
        this.btnZone = zBtn;
        zBtn.setVisibility(View.GONE);
        zBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                showZoneDialog();
            }
        });
        LinearLayout.LayoutParams lpZone = new LinearLayout.LayoutParams(-1, -2);
        lpZone.setMargins(0, dp(4), 0, 0);
        this.routeBody.addView(zBtn, lpZone);
        TextView label8 = UiKit.label(this, "", 10.0f);
        this.tvRouteInfo = label8;
        label8.setTextColor(Q.INK2);
        this.tvRouteInfo.setPadding(Q.dp(this, 2), Q.dp(this, 4), 0, Q.dp(this, 2));
        this.tvRouteInfo.setText("两指缩放 · 单指拖动 · 点蓝色标注跳回当前位置 · 点「规划路线」自己画一条");
        this.routeBody.addView(this.tvRouteInfo);
        card3.addView(this.routeBody);
        col.addView(card3, layoutParams7);
        this.cards.add(card3);
        this.tvRouteHead.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda4
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.m43lambda$buildUI$10$comledaotesterMainActivity(view);
            }
        });
        LinearLayout card4 = Q.card(this);
        LinearLayout.LayoutParams layoutParams8 = new LinearLayout.LayoutParams(-1, dp(262));
        layoutParams8.setMargins(0, dp(6), 0, 0);
        TextView logHint = new TextView(this);
        logHint.setText("日志 · 上下滑动看历史（这块只显示最近 20 万字；完整那份在 files/log_full.log，最多 3 MB + 上一份 3 MB）");
        logHint.setTextSize(9.5f);
        logHint.setTextColor(Q.INK2);
        logHint.setPadding(dp(8), dp(2), 0, dp(1));
        card4.addView(logHint);
        TextView textView2 = new TextView(this);
        this.tvLog = textView2;
        textView2.setTextSize(10.5f);
        this.tvLog.setTextColor(Q.INK);
        this.tvLog.setBackgroundColor(0);
        this.tvLog.setPadding(Q.dp(this, 12), Q.dp(this, 8), Q.dp(this, 12), Q.dp(this, 8));
        this.tvLog.setTypeface(Typeface.MONOSPACE);
        /* ★ 2026-11-26：这里原来挂了 ScrollingMovementMethod，结果它把 ACTION_MOVE
           全吃在自己身上（TextView 在 ScrollView 里高度=内容高度，自己没得滚），
           外层 scLog 收不到 MOVE —— 日志框就"划不动"。去掉它，交给 scLog 滚。 */
        this.tvLog.setMovementMethod(null);
        this.tvLog.setFocusable(false);
        this.tvLog.setClickable(false);
        this.tvLog.setLongClickable(false);
        this.tvLog.setTextIsSelectable(false);
        this.tvLog.setVerticalScrollBarEnabled(true);
        this.tvLog.setOnTouchListener(new View.OnTouchListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda5
            @Override // android.view.View.OnTouchListener
            public final boolean onTouch(View view, MotionEvent motionEvent) {
                return MainActivity.this.m44lambda$buildUI$11$comledaotesterMainActivity(view, motionEvent);
            }
        });
        ScrollView scrollView = new ScrollView(this);
        this.scLog = scrollView;
        scrollView.setBackground(Sketch.flat(this, 0xFFFFFCF5, Mbe.INK, 16f));
        scrollView.setVerticalScrollBarEnabled(true);
        scrollView.setScrollbarFadingEnabled(false);
        scrollView.setFillViewport(true);
        /* ★ 2026-11-26：手指在日志框里时，绝不能让外层 pageScroll 半路把事件抢走。
           监听挂在 scLog 自己身上（ScrollView 一定收得到 DOWN），每帧重按一次 ——
           这样日志框才能自己上下滚，翻得到历史日志。 */
        scrollView.setOnTouchListener(new View.OnTouchListener() { // from class: com.ledao.univ.MainActivity
            @Override // android.view.View.OnTouchListener
            public final boolean onTouch(View view, MotionEvent motionEvent) {
                MainActivity.this.m44lambda$buildUI$11$comledaotesterMainActivity(view, motionEvent);
                return false;
            }
        });
        this.scLog.addView(this.tvLog);
        card4.addView(this.scLog, new LinearLayout.LayoutParams(-1, 0, 1.0f));
        col.addView(card4, layoutParams8);
        this.cards.add(card4);
        this.btnRun.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda6
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.m45lambda$buildUI$12$comledaotesterMainActivity(view);
            }
        });
        this.btnSniff.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda7
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.m46lambda$buildUI$13$comledaotesterMainActivity(view);
            }
        });
        this.btnCopyLog.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda8
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.m47lambda$buildUI$14$comledaotesterMainActivity(view);
            }
        });
        this.btnExport.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity.3
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.exportLog();
            }
        });
        this.btnClear.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda9
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.m48lambda$buildUI$15$comledaotesterMainActivity(view);
            }
        });
        buildDrawer();
        /* 手绘风：全局套手写体 + 首屏卡片依次入场（只跑一次） */
        Sketch.applyFonts(this.rootFrame);
        Sketch.enter(this.contentRoot);
        return this.rootFrame;
    }

    private static int candyOf(int i) {
        float f;
        float f2;
        float f3;
        int i2 = (i >> 16) & 255;
        int i3 = (i >> 8) & 255;
        int i4 = i & 255;
        int max = Math.max(i2, Math.max(i3, i4));
        int min = max - Math.min(i2, Math.min(i3, i4));
        if (min < 36) {
            return Q.GRAY;
        }
        if (max == i2) {
            f3 = (i3 - i4) / min;
        } else {
            if (max == i3) {
                f = (i4 - i2) / min;
                f2 = 2.0f;
            } else {
                f = (i2 - i3) / min;
                f2 = 4.0f;
            }
            f3 = f + f2;
        }
        float f4 = f3 * 60.0f;
        if (f4 < 0.0f) {
            f4 += 360.0f;
        }
        return f4 < 12.0f ? Q.DANGER : f4 < 42.0f ? Q.CORAL : f4 < 70.0f ? Q.LEMON : f4 < 165.0f ? Q.MINT : f4 < 255.0f ? Q.SKY : f4 < 305.0f ? Q.GRAPE : f4 < 345.0f ? Q.PINK : Q.DANGER;
    }

    private String cloudTipText() {
        return "现在装的是 v" + Updater.verName(this) + "\n上次检查：" + Cloud.lastLine(this) + "\n\n打开软件、以及从后台回到软件时都会自动查一次（10 分钟内不重复查）。按下面这颗按钮能当场查：有新版本会弹窗问你要不要更新；装完还是同一个包名、同一把签名 —— 身份、设置、日志都在，不用重新提取。";
    }

    private static void copyFile(File file, File file2) throws Exception {
        FileInputStream fileInputStream = new FileInputStream(file);
        FileOutputStream fileOutputStream = new FileOutputStream(file2);
        byte[] bArr = new byte[8192];
        while (true) {
            int read = fileInputStream.read(bArr);
            if (read <= 0) {
                fileInputStream.close();
                fileOutputStream.close();
                return;
            }
            fileOutputStream.write(bArr, 0, read);
        }
    }

    /**
     * ★ v5.0.22 完整日志的来源。
     *
     * 以前复制的是 {@code logBuf}（界面缓冲，超过 20 万字就从头上裁掉一半）—— 所以复制出来的东西
     * 永远「前面少一截」。现在读的是 {@link LogStore} 写在盘上那份：当前 3 MB + 上一份 3 MB。
     * 盘上确实写不进去（没空间 / 权限异常）才退回内存缓冲，并且如实说明少了多少。
     */
    private String fullLogText() {
        String str = "";
        try {
            str = LogStore.readAll(getFilesDir());
        } catch (Throwable th) {
            Log.w("LedaoTester", "[日志] 读盘上完整日志失败：" + Err.one(th));
        }
        if (str.length() > 0) {
            return str;
        }
        return this.logBuf.toString();
    }

    private String logHeader(int total, int bodyLen, boolean cut) {
        StringBuilder sb = new StringBuilder(512);
        sb.append("【步道乐跑助手 ").append(Ver.name(this)).append(" · 完整日志】 ");
        sb.append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date())).append('\n');
        sb.append("来源：files/log_full.log（磁盘上当前 3 MB + 上一份 3 MB；界面那块只显示最近 20 万字，不是这份）\n");
        sb.append("脱敏：令牌 / uid / 学号 / 设备号原值已打成【已隐藏】，其余原始数据都在\n");
        sb.append("全文 ").append(total).append(" 字");
        if (cut) {
            sb.append("；剪贴板一次装不下这么多，这里给的是「开头 + 结尾」共 ").append(bodyLen)
                    .append(" 字，中间省略的那段在「📤 导出日志」的文件里（那份一个字不差）");
        } else {
            sb.append("；下面是全部，一个字符都没删");
        }
        sb.append("\n\n");
        return sb.toString();
    }

    /**
     * 写剪贴板 —— 写完**回读校验**，真进去多少字就报多少字，绝不假装成功。
     * Binder 事务爆了就从头上砍一半再试（最多 6 次）：宁可少放点，也不给你一份看起来完整其实断了的日志。
     */
    private int clip(String str) {
        ClipboardManager clipboardManager = (ClipboardManager) getSystemService("clipboard");
        if (clipboardManager == null) {
            return 0;
        }
        String str2 = str;
        for (int i = 0; i < 6 && str2.length() > 0; i++) {
            try {
                clipboardManager.setPrimaryClip(ClipData.newPlainText("乐跑日志", str2));
                int clipLen = clipLen(clipboardManager);
                return clipLen < 0 ? str2.length() : clipLen;
            } catch (Throwable th) {
                int length = str2.length() / 2;
                if (length < 2000) {
                    return 0;
                }
                str2 = str2.substring(str2.length() - length);
            }
        }
        return 0;
    }

    private static int clipLen(ClipboardManager clipboardManager) {
        try {
            ClipData primaryClip = clipboardManager.getPrimaryClip();
            if (primaryClip == null || primaryClip.getItemCount() <= 0) {
                return -1;
            }
            CharSequence text = primaryClip.getItemAt(0).getText();
            return text == null ? -1 : text.length();
        } catch (Throwable unused) {
            return -1;
        }
    }

    private static String clipText(ClipboardManager clipboardManager) {
        try {
            ClipData primaryClip = clipboardManager.getPrimaryClip();
            if (primaryClip == null || primaryClip.getItemCount() <= 0) {
                return "";
            }
            CharSequence text = primaryClip.getItemAt(0).getText();
            return text == null ? "" : text.toString();
        } catch (Throwable unused) {
            return "";
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void copyLog() {
        try {
            String maskSensitive = maskSensitive(fullLogText());
            if (maskSensitive.trim().length() == 0) {
                Toast.makeText(this, "日志是空的", 0).show();
                return;
            }
            int length = maskSensitive.length();
            boolean z = length > CLIP_MAX;
            String substring = maskSensitive;
            if (z) {
                /* 装不下时不再只留尾巴 —— 一场跑日志里最要紧的两头（开跑前的准备、收尾上传的结果）
                   都留着，中间省略多少字明写在正中间，不装作完整。 */
                int i = (int) (CLIP_MAX * 0.55d);
                int i2 = CLIP_MAX - i;
                int lastIndexOf = maskSensitive.lastIndexOf(10, i);
                if (lastIndexOf > i - 4000) {
                    i = lastIndexOf + 1;
                }
                int indexOf = maskSensitive.indexOf(10, length - i2);
                int i3 = indexOf < 0 ? length - i2 : indexOf + 1;
                substring = maskSensitive.substring(0, i)
                        + "\n\n…（中间省略 " + Math.max(0, length - i - (length - i3)) + " 字：上面是开头，下面是结尾。"
                        + "想一次看全，点「📤 导出日志」，那份一个字都不少）…\n\n"
                        + maskSensitive.substring(i3);
            }
            int clip = clip(logHeader(length, substring.length(), z) + substring);
            log("[复制日志] 全文 " + length + " 字 → 剪贴板 " + clip + " 字"
                    + (z ? "（开头+结尾；中间的 " + (length - substring.length()) + " 字只在导出的文件里）" : "（整份，一字未删）"));
            if (clip <= 0) {
                Toast.makeText(this, "剪贴板写不进去 —— 点「📤 导出日志」发文件，那份是完整的", 1).show();
            } else if (z) {
                Toast.makeText(this, "已复制 " + clip + " 字（全文 " + length + " 字，中间那段在「📤 导出日志」里）", 1).show();
            } else {
                Toast.makeText(this, "已复制完整日志 " + clip + " 字（一个字符都没删）", 1).show();
            }
        } catch (Throwable th) {
            Toast.makeText(this, "复制失败：" + String.valueOf(th), 1).show();
            log("[复制日志] 失败：" + describeError(th));
        }
    }

    /** 把完整日志写成一个 txt（脱敏后），返回那个文件；落盘照 H7：先 .tmp 再 rename */
    private File exportLogFile() throws Exception {
        String maskSensitive = maskSensitive(fullLogText());
        File logDir = ApkProvider.logDir(this);
        String format = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
        File file = new File(logDir, "ledao-log-" + format + ".txt");
        byte[] bytes = (logHeader(maskSensitive.length(), maskSensitive.length(), false) + maskSensitive).getBytes("UTF-8");
        File file2 = new File(logDir, file.getName() + ".tmp");
        FileOutputStream fileOutputStream = new FileOutputStream(file2);
        fileOutputStream.write(bytes);
        fileOutputStream.flush();
        fileOutputStream.close();
        if (!file2.renameTo(file)) {
            file2.delete();
            throw new Exception("落盘改名失败：" + file.getAbsolutePath());
        }
        pruneLogExports(logDir, 5);
        return file;
    }

    /** 导出目录只留最近 5 份（一份几十 KB～几 MB，不清理会把手机塞满） */
    private static void pruneLogExports(File file, int i) {
        try {
            File[] listFiles = file.listFiles();
            if (listFiles == null || listFiles.length <= i) {
                return;
            }
            Arrays.sort(listFiles, new java.util.Comparator<File>() { // from class: com.ledao.univ.MainActivity.2
                @Override // java.util.Comparator
                public final int compare(File fileA, File fileB) {
                    return Long.compare(fileB.lastModified(), fileA.lastModified());
                }
            });
            for (int i2 = i; i2 < listFiles.length; i2++) {
                if (listFiles[i2].getName().startsWith("ledao-log-")) {
                    listFiles[i2].delete();
                }
            }
        } catch (Throwable unused) {
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void exportLog() {
        try {
            File exportLogFile = exportLogFile();
            log("[导出日志] 完整 " + exportLogFile.length() + " 字节 → " + exportLogFile.getAbsolutePath());
            Intent intent = new Intent("android.intent.action.SEND");
            intent.setType("text/plain");
            intent.putExtra("android.intent.extra.STREAM", ApkProvider.uriOf(exportLogFile.getName()));
            intent.putExtra("android.intent.extra.SUBJECT", "步道乐跑助手日志");
            intent.putExtra("android.intent.extra.TEXT", "步道乐跑助手 " + Ver.name(this) + " 的完整日志（已脱敏）");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(intent, "把完整日志发到 QQ / 微信 / 邮件"));
            Toast.makeText(this, "完整日志 " + exportLogFile.length() + " 字节已写好（" + exportLogFile.getName() + "）—— 发给我是文件，不会被聊天框截断", 1).show();
        } catch (Throwable th) {
            Toast.makeText(this, "导出失败：" + String.valueOf(th), 1).show();
            log("[导出日志] 失败：" + describeError(th));
        }
    }

    private String copyToFiles(Uri uri, String str) throws Exception {
        InputStream openInputStream = getContentResolver().openInputStream(uri);
        File file = new File(getFilesDir(), str);
        FileOutputStream fileOutputStream = new FileOutputStream(file);
        byte[] bArr = new byte[8192];
        while (openInputStream != null) {
            int read = openInputStream.read(bArr);
            if (read <= 0) {
                break;
            }
            fileOutputStream.write(bArr, 0, read);
        }
        fileOutputStream.close();
        if (openInputStream != null) {
            openInputStream.close();
        }
        return file.getAbsolutePath();
    }

    private String decryptAny(String str) {
        String str2;
        String[][] strArr = {new String[]{Ledao.REQ_KEY, Ledao.REQ_IV}, new String[]{"Wet2C8d34f62ndi3", "K6iv85jBD8jgf32D"}, new String[]{"S9rl6L76eBloH5a3", "s8J6j7L74u5Kdf5S"}, new String[]{"J98huiy7EWF78S4a", "p02J7G53rfsJy7yH"}, new String[]{"HX7jeq!@kA8X4c$5", "2cNe10vz5P9V6Tm$"}};
        try {
            byte[] decode = Base64.decode(URLDecoder.decode(str, "UTF-8"), 0);
            for (int i = 0; i < 5; i++) {
                String[] strArr2 = strArr[i];
                int i2 = 0;
                while (i2 < 2) {
                    if (i2 == 0) {
                        try {
                            str2 = strArr2[0];
                        } catch (Throwable unused) {
                            continue;
                        }
                    } else {
                        str2 = strArr2[1];
                    }
                    String trim = new String(Ledao.aes(2, decode, str2, i2 == 0 ? strArr2[1] : strArr2[0]), "UTF-8").trim();
                    if (trim.startsWith("{")) {
                        return trim;
                    }
                    i2++;
                }
            }
            return null;
        } catch (Throwable unused2) {
            return null;
        }
    }

    /** 打卡点池：本校跑区里撒出来的候选；没有跑区就是空（一条别的学校的数据都不给） */
    private List<double[]> defaultCps() {
        Campus c = Campus.of(this);
        this.campus = c;
        return c.cps;
    }

    /**
     * 把打卡点按「离上一个最近」串成一条链（最多 8 个），给自动方案当骨架。
     * 只用经纬度算距离，不认任何街口/路网编号 —— 所以哪所学校都能用。
     */
    private List<double[]> chainCheckpoints(List<double[]> cps, int start) {
        ArrayList<double[]> out = new ArrayList<double[]>();
        int n = cps == null ? 0 : cps.size();
        if (n == 0) {
            return out;
        }
        boolean[] used = new boolean[n];
        int cur = Math.max(0, Math.min(n - 1, start));
        int cap = Math.min(n, 8);
        for (int k = 0; k < cap; k++) {
            out.add(new double[]{cps.get(cur)[0], cps.get(cur)[1]});
            used[cur] = true;
            int best = -1;
            double bestM = Double.MAX_VALUE;
            for (int j = 0; j < n; j++) {
                if (used[j]) {
                    continue;
                }
                double dm = SketchPlan.distM(cps.get(cur)[0], cps.get(cur)[1], cps.get(j)[0], cps.get(j)[1]);
                if (dm < bestM) {
                    bestM = dm;
                    best = j;
                }
            }
            if (best < 0) {
                break;
            }
            cur = best;
        }
        return out;
    }

    /** 帮助文案：通用版不写死任何学校；「不要息屏」红字加粗 */
    private CharSequence helpText() {
        SpannableStringBuilder sb = new SpannableStringBuilder(HELP_TEXT);
        int at = HELP_TEXT.indexOf(HELP_RED);
        if (at >= 0) {
            int end = at + HELP_RED.length();
            sb.setSpan(new ForegroundColorSpan(Color.parseColor("#D32F2F")), at, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new StyleSpan(Typeface.BOLD), at, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return sb;
    }

    private double campusMinM() {
        SchoolRule r = SchoolRule.load(this);
        double m = r != null && r.minKm > 0.0d ? r.minKm * 1000.0d : 2000.0d;
        return Math.max(300.0d, m);
    }

    private double campusMaxM() {
        SchoolRule r = SchoolRule.load(this);
        double m = r != null && r.maxKm > 0.0d ? r.maxKm * 1000.0d : 10000.0d;
        return Math.max(m, campusMinM());
    }

    /**
     * 本场必过打卡点的坐标（手绘界面按下去的那几个 / 规划时抽的那几个）。
     * 引擎拿它按坐标就近映射成 point_id —— 这样「报备的两个点」跟画的线永远对得上。
     */
    private List<double[]> mustPointsForEngine() {
        List<double[]> out = new ArrayList<double[]>();
        try {
            List<double[]> cps = defaultCps();
            if (this.planPair == null || cps == null || cps.isEmpty()) {
                return out;
            }
            for (int k = 0; k < this.planPair.length; k++) {
                int idx = this.planPair[k];
                if (idx >= 0 && idx < cps.size()) {
                    double[] q = cps.get(idx);
                    out.add(new double[]{q[0], q[1]});
                }
            }
        } catch (Throwable unused) {
        }
        return out;
    }

    /** 起跑坐标：地图上那条路线 > 手绘 > 本校跑区中心 > 地图当前位置；全都没有就 (0,0) 并当场报错 */
    private double[] routeStart() {
        if (this.planPath != null && this.planPath.pts != null && !this.planPath.pts.isEmpty()) {
            double[] q0 = this.planPath.pts.get(0);
            return new double[]{q0[0], q0[1]};
        }
        if (this.sketchPath != null && !this.sketchPath.pts.isEmpty()) {
            double[] q = this.sketchPath.pts.get(0);
            return new double[]{q[0], q[1]};
        }
        if (this.campus != null && this.campus.has()) {
            return new double[]{this.campus.centerLat(), this.campus.centerLon()};
        }
        CampusMapView campusMapView = this.map;
        if (campusMapView != null && campusMapView.hasPosition()) {
            return new double[]{campusMapView.getCurLat(), campusMapView.getCurLon()};
        }
        return new double[]{0.0d, 0.0d};
    }

    /**
     * 🧪 测试口（只有 adb 能进）：按本场必过点自动造一条「闭合 + 过点 + 里程够」的线，
     * 走的是**跟手绘完全一样**的数据通路（SketchPlan.buildStrict → RouteStore.savePlan →
     * sketchPath / planPair）。它的唯一用途是把「跑的到底是不是手上这条」这件事变成可复现的。
     *
     * <p>adbshell am start -n com.ledao.univ/.MainActivity --ez autoline true
     */
    private void devAutoLine() {
        try {
            Campus c = Campus.of(this);
            this.campus = c;
            List<double[]> cps = c.cps;
            if (!c.has() || cps == null || cps.size() < 2) {
                log("[自动线] 还没有本校跑区 —— 先点「📲 提取令牌」把规则取回来");
                return;
            }
            SchoolRule rule = SchoolRule.load(this);
            int need = rule == null ? 2 : rule.mustCount();
            if (need < 1) {
                need = 1;
            }
            if (need > cps.size()) {
                need = cps.size();
            }
            double minM = campusMinM();
            double maxM = campusMaxM();
            /* v5.0.31：同点/同线不再拦截，点少了也可以直接选上一场那组 */
            /* 枚举所有点对：环长 ≈ 2×两点距离，所以里程够不够基本由"挑了哪一对"决定
               （随机抽到一对挨着的点，鼓多少边都只有 1.3 km）。按里程从大到小取第一个成立的。 */
            int[] pick = null;
            List<double[]> line = null;
            double lineLen = 0.0d;
            double bestBulge = 0.0d;
            double bestLen = 0.0d;
            int tried = 0;
            for (int i = 0; i < cps.size(); i++) {
                for (int j = i + 1; j < cps.size(); j++) {
                    int[] pair = new int[]{i, j};
                    double sep = SketchPlan.distM(cps.get(i)[0], cps.get(i)[1], cps.get(j)[0], cps.get(j)[1]);
                    if (sep < minM * 0.35d) {
                        continue;      // 两点太近：环怎么鼓都到不了 2 km
                    }
                    for (int pass = 0; pass < 5 && pick == null; pass++) {
                        double bulge = 60.0d + pass * 40.0d;
                        List<double[]> probe = ringThroughPoles(cps, pair, bulge, 6.0d);
                        if (probe.size() < 8) {
                            continue;
                        }
                        boolean inZone = true;
                        for (int k = 0; k < probe.size(); k++) {
                            double[] q = probe.get(k);
                            if (!c.contains(q[0], q[1])) {
                                inZone = false;
                                break;
                            }
                        }
                        if (!inZone) {
                            continue;
                        }
                        SketchPlan.Strict st = SketchPlan.buildStrict(probe, minM, maxM);
                        tried++;
                        if (st == null || !st.ok() || st.length < minM * 1.02d || st.length > maxM) {
                            continue;
                        }
                        boolean allHit = true;
                        for (int k = 0; k < pair.length; k++) {
                            double[] cp = cps.get(pair[k]);
                            if (SketchPlan.closestM(st.pts, cp[0], cp[1]) > 25.0d) {
                                allHit = false;
                                break;
                            }
                        }
                        if (!allHit) {
                            continue;
                        }
                        if (st.length > bestLen) {
                            bestLen = st.length;
                            bestBulge = bulge;
                            pick = pair;
                            line = st.pts;
                            lineLen = st.length;
                        }
                    }
                }
            }
            if (line == null || pick == null) {
                log(String.format(Locale.CHINA,
                        "[自动线] 造不出来：试了 %d 次，跑区里放不下「闭合 + 过点 + 里程 %.0f~%.0f m」的一条线 —— 手绘一条吧",
                        Integer.valueOf(tried), Double.valueOf(minM), Double.valueOf(maxM)));
                return;
            }
            log(String.format(Locale.CHINA, "[自动线] 选中 #%d + #%d（相距 %.0f m）· 鼓边 %.0f m · 归一后 %.0f m",
                    Integer.valueOf(pick[0] + 1), Integer.valueOf(pick[1] + 1),
                    Double.valueOf(SketchPlan.distM(cps.get(pick[0])[0], cps.get(pick[0])[1],
                            cps.get(pick[1])[0], cps.get(pick[1])[1])),
                    Double.valueOf(bestBulge), Double.valueOf(lineLen)));
            RouteGen.Path path = new RouteGen.Path();
            double acc = 0.0d;
            for (int k = 0; k < line.size(); k++) {
                if (k > 0) {
                    acc += SketchPlan.distM(line.get(k - 1)[0], line.get(k - 1)[1], line.get(k)[0], line.get(k)[1]);
                }
                path.pts.add(new double[]{line.get(k)[0], line.get(k)[1]});
                path.cum.add(Double.valueOf(acc));
            }
            path.length = acc;
            this.sketchPath = path;
            this.planPath = path;
            this.planDead = false;
            this.planCpN = null;
            this.planSeed = 0L;
            this.planIds = null;
            this.planPair = pick.clone();
            this.planKm = Math.round(acc / 100.0d) / 10.0d;
            this.map.setRoute(path.pts);
            this.map.fitRoute();
            showMustOnly(cps);
            refreshPlanInfo();
            refreshRouteHead();
            StringBuilder msb = new StringBuilder();
            for (int k = 0; k < pick.length; k++) {
                if (k > 0) {
                    msb.append('、');
                }
                msb.append('#').append(pick[k] + 1);
            }
            setStatus(String.format(Locale.CHINA, "🧪 自动线 %.2f 公里 · 必过 %s",
                    Double.valueOf(this.planKm), msb.toString()));
            try {
                RouteStore.savePlan(this, path.pts, this.planKm, pick.length, cps.size(), this.planPair);
            } catch (Throwable th) {
                log("[自动线] 存档失败：" + Err.one(th));
            }
            log(String.format(Locale.CHINA,
                    "[自动线] 🧪 好了：%.0f 米 / %d 点（buildStrict 归一后 %.0f 米）· 必过 %s · 首点 %.7f,%.7f",
                    Double.valueOf(acc), Integer.valueOf(path.pts.size()), Double.valueOf(lineLen),
                    msb.toString(), Double.valueOf(path.pts.get(0)[0]), Double.valueOf(path.pts.get(0)[1])));
        } catch (Throwable th) {
            log("[自动线] 出错：" + Err.one(th) + traceOf(th));
        }
    }

    /**
     * 过必过点的闭合环：去程 pol[0]→…→pol[n-1] 沿「+法向鼓边」，回程原路沿「−法向鼓边」。
     * 端点**严格落在打卡点上**（sin(πt) 在 t=0/1 处为 0），所以每条腿一定压住那两个点；
     * 中段鼓起来是为了把里程做到服务端要的 2 km 以上，同时不像一条直线来回。
     */
    private List<double[]> ringThroughPoles(List<double[]> cps, int[] pick, double bulgeM, double stepM) {
        List<double[]> out = new ArrayList<double[]>();
        List<double[]> pol = new ArrayList<double[]>();
        if (pick != null) {
            for (int k = 0; k < pick.length; k++) {
                int idx = pick[k];
                if (idx >= 0 && idx < cps.size()) {
                    pol.add(cps.get(idx));
                }
            }
        }
        if (pol.size() < 2) {
            return out;
        }
        for (int k = 0; k < pol.size() - 1; k++) {
            bulgeLane(pol.get(k), pol.get(k + 1), bulgeM, stepM, out);
        }
        for (int k = pol.size() - 1; k > 0; k--) {
            bulgeLane(pol.get(k), pol.get(k - 1), -bulgeM, stepM, out);
        }
        double[] q0 = pol.get(0);
        out.add(new double[]{q0[0], q0[1]});
        return out;
    }

    /** a→b 的一条鼓边采样（含 a、不含 b）；偏移量按 sin(πt) 给，两端为 0 */
    private void bulgeLane(double[] a, double[] b, double offsetM, double stepM, List<double[]> out) {
        double dLat = b[0] - a[0];
        double dLon = b[1] - a[1];
        double mPerLat = 111320.0d;
        double mPerLon = 111320.0d * Math.cos(Math.toRadians((a[0] + b[0]) / 2.0d));
        double dx = dLon * mPerLon;
        double dy = dLat * mPerLat;
        double len = Math.sqrt(dx * dx + dy * dy);
        if (len < 1.0d) {
            return;
        }
        double px = -dy / len;
        double py = dx / len;
        int n = (int) Math.ceil(len / stepM);
        if (n < 2) {
            n = 2;
        }
        for (int i = 0; i < n; i++) {
            double t = (double) i / n;
            double k = offsetM * Math.sin(Math.PI * t);
            out.add(new double[]{a[0] + dLat * t + (k * py) / mPerLat,
                    a[1] + dLon * t + (k * px) / mPerLon});
        }
    }

    /** 进全屏手绘规划界面 */
    private void openSketch() {
        if (RUN_ACTIVE) {
            Toast.makeText(this, "正在跑步 —— 跑完这一局再改路线", 0).show();
            return;
        }
        Campus c = Campus.of(this);
        if (!c.has()) {
            Toast.makeText(this, "先点「📲 提取令牌」拿到本校跑区，再来画路线", 1).show();
            log("[规划] 还没有跑区数据（" + c.source + "）—— 先提取令牌");
            return;
        }
        this.campus = c;
        log("[规划] 进入手绘规划 · " + c.describe());
        startActivityForResult(new android.content.Intent(this, RouteSketchActivity.class), RouteSketchActivity.REQ_SKETCH);
    }

    /** 手绘界面回来的路线：接住、算累计里程、直接铺到地图上 */
    private void adoptSketch(android.content.Intent intent) {
        double[] flat = intent.getDoubleArrayExtra(RouteSketchActivity.EXTRA_PTS);
        if (flat == null || flat.length < 4) {
            log("[规划] 回来的路线是空的，忽略");
            return;
        }
        RouteGen.Path path = new RouteGen.Path();
        double acc = 0.0d;
        for (int k = 0; (k * 2) + 1 < flat.length; k++) {
            if (k > 0) {
                acc += SketchPlan.distM(flat[(k - 1) * 2], flat[(k - 1) * 2 + 1], flat[k * 2], flat[(k * 2) + 1]);
            }
            path.pts.add(new double[]{flat[k * 2], flat[(k * 2) + 1]});
            path.cum.add(Double.valueOf(acc));
        }
        path.length = acc;
        this.sketchPath = path;
        this.planPath = path;
        this.planDead = false;
        this.planCpN = null;
        this.planSeed = 0L;
        this.planIds = null;
        this.planPair = null;
        this.planKm = Math.round(acc / 100.0d) / 10.0d;
        this.map.setRoute(path.pts);
        this.map.fitRoute();
        refreshPlanInfo();
        refreshRouteHead();
        String str = intent.getStringExtra(RouteSketchActivity.EXTRA_INFO);
        int hit = intent.getIntExtra(RouteSketchActivity.EXTRA_HIT, 0);
        int tot = intent.getIntExtra(RouteSketchActivity.EXTRA_CPT, 0);
        int[] must = intent.getIntArrayExtra(RouteSketchActivity.EXTRA_MUST);
        String mustTxt = "";
        if (must != null && must.length > 0) {
            this.planPair = must.clone();
            StringBuilder msb = new StringBuilder();
            for (int k = 0; k < must.length; k++) {
                if (k > 0) {
                    msb.append("、");
                }
                msb.append('#').append(must[k] + 1);
            }
            mustTxt = " · 必过打卡点 " + msb;
        }
        setStatus(String.format(Locale.CHINA, "🗺 手绘路线 %.2f 公里%s", Double.valueOf(this.planKm), mustTxt));
        refreshPlanInfo();   // 刚才那次是在 planPair 赋值之前刷的，这里带上「必过」再刷一遍
        /* 落盘：杀进程 / 退出再进来，小地图上还是这条 + 这组必过打卡点 */
        try {
            RouteStore.savePlan(this, path.pts, this.planKm, hit, tot, this.planPair);
            showMustOnly(defaultCps());
            log("[存档] 这条路线已存住：" + RouteStore.brief(this));
        } catch (Throwable th) {
            log("[存档] 存这条路线失败：" + Err.one(th));
        }
        log("[规划] 用上手绘路线：" + (str == null ? (String.format(Locale.CHINA, "%.2f 公里", Double.valueOf(this.planKm))) : str) + mustTxt);
    }

    private void deleteFacePhoto(String str) {
        String str2;
        File faceFile = faceFile(str);
        boolean exists = faceFile.exists();
        if (exists && !faceFile.delete()) {
            Toast.makeText(this, "删不掉：" + faceFile.getAbsolutePath(), 1).show();
            return;
        }
        new File(getFilesDir(), "face_pick.tmp").delete();
        new File(getFilesDir(), "face_new.jpg").delete();
        new File(getFilesDir(), Ledao.faceOkName(str)).delete();
        faceOrigFile(str).delete();
        if (this.ledao != null) {
            this.ledao.resetFaceState();
        }
        updateFaceBtns();
        if (exists) {
            log("🧑 「" + slotLabel(str) + "」人脸照片已删除 —— 这一场不会做那次核验了（连它的备份、原图一起删了，不留）");
        } else {
            log("🧑 「" + slotLabel(str) + "」本来就没有人脸照片");
        }
        if (exists) {
            str2 = "已删除「" + slotLabel(str) + "」那张";
        } else {
            str2 = "没有可删的人脸照片";
        }
        Toast.makeText(this, str2, 0).show();
    }

    static String describeError(Throwable th) {
        return Err.one(th);
    }

    private static String devidFrom(String str) {
        if (str == null) {
            return "";
        }
        for (String str2 : str.split("[&\\n]")) {
            int indexOf = str2.indexOf(61);
            if (indexOf > 0 && "mobileDeviceId".equals(str2.substring(0, indexOf).trim())) {
                String trim = str2.substring(indexOf + 1).trim();
                if (trim.length() == 36) {
                    return trim;
                }
            }
        }
        return "";
    }

    private int dp(int i) {
        return (int) ((i * getResources().getDisplayMetrics().density) + 0.5f);
    }

    /* JADX WARN: Removed duplicated region for block: B:34:0x021b A[Catch: all -> 0x0263, TryCatch #0 {all -> 0x0263, blocks: (B:3:0x0002, B:6:0x0010, B:8:0x0022, B:10:0x0070, B:12:0x008e, B:14:0x0094, B:15:0x009f, B:17:0x00c1, B:20:0x0113, B:22:0x01eb, B:24:0x01fd, B:27:0x0204, B:28:0x0229, B:32:0x0209, B:34:0x021b, B:35:0x021f, B:37:0x0225, B:47:0x0142, B:48:0x014d, B:50:0x0153, B:52:0x0162, B:54:0x01be, B:56:0x01cf, B:58:0x01e2, B:62:0x01d5, B:65:0x011e, B:66:0x00ea), top: B:2:0x0002 }] */
    /* JADX WARN: Removed duplicated region for block: B:37:0x0225 A[Catch: all -> 0x0263, TryCatch #0 {all -> 0x0263, blocks: (B:3:0x0002, B:6:0x0010, B:8:0x0022, B:10:0x0070, B:12:0x008e, B:14:0x0094, B:15:0x009f, B:17:0x00c1, B:20:0x0113, B:22:0x01eb, B:24:0x01fd, B:27:0x0204, B:28:0x0229, B:32:0x0209, B:34:0x021b, B:35:0x021f, B:37:0x0225, B:47:0x0142, B:48:0x014d, B:50:0x0153, B:52:0x0162, B:54:0x01be, B:56:0x01cf, B:58:0x01e2, B:62:0x01d5, B:65:0x011e, B:66:0x00ea), top: B:2:0x0002 }] */
    /* JADX WARN: Removed duplicated region for block: B:40:0x011d  */
    /* JADX WARN: Removed duplicated region for block: B:43:0x0135  */
    /* JADX WARN: Removed duplicated region for block: B:46:0x013d  */
    /* JADX WARN: Removed duplicated region for block: B:50:0x0153 A[Catch: all -> 0x0263, LOOP:1: B:48:0x014d->B:50:0x0153, LOOP_END, TryCatch #0 {all -> 0x0263, blocks: (B:3:0x0002, B:6:0x0010, B:8:0x0022, B:10:0x0070, B:12:0x008e, B:14:0x0094, B:15:0x009f, B:17:0x00c1, B:20:0x0113, B:22:0x01eb, B:24:0x01fd, B:27:0x0204, B:28:0x0229, B:32:0x0209, B:34:0x021b, B:35:0x021f, B:37:0x0225, B:47:0x0142, B:48:0x014d, B:50:0x0153, B:52:0x0162, B:54:0x01be, B:56:0x01cf, B:58:0x01e2, B:62:0x01d5, B:65:0x011e, B:66:0x00ea), top: B:2:0x0002 }] */
    /* JADX WARN: Removed duplicated region for block: B:54:0x01be A[Catch: all -> 0x0263, TryCatch #0 {all -> 0x0263, blocks: (B:3:0x0002, B:6:0x0010, B:8:0x0022, B:10:0x0070, B:12:0x008e, B:14:0x0094, B:15:0x009f, B:17:0x00c1, B:20:0x0113, B:22:0x01eb, B:24:0x01fd, B:27:0x0204, B:28:0x0229, B:32:0x0209, B:34:0x021b, B:35:0x021f, B:37:0x0225, B:47:0x0142, B:48:0x014d, B:50:0x0153, B:52:0x0162, B:54:0x01be, B:56:0x01cf, B:58:0x01e2, B:62:0x01d5, B:65:0x011e, B:66:0x00ea), top: B:2:0x0002 }] */
    /* JADX WARN: Removed duplicated region for block: B:60:0x01e6  */
    /* JADX WARN: Removed duplicated region for block: B:61:0x01e9  */
    /* JADX WARN: Removed duplicated region for block: B:63:0x01cb  */
    /* JADX WARN: Removed duplicated region for block: B:64:0x0140  */
    /* JADX WARN: Removed duplicated region for block: B:65:0x011e A[Catch: all -> 0x0263, TryCatch #0 {all -> 0x0263, blocks: (B:3:0x0002, B:6:0x0010, B:8:0x0022, B:10:0x0070, B:12:0x008e, B:14:0x0094, B:15:0x009f, B:17:0x00c1, B:20:0x0113, B:22:0x01eb, B:24:0x01fd, B:27:0x0204, B:28:0x0229, B:32:0x0209, B:34:0x021b, B:35:0x021f, B:37:0x0225, B:47:0x0142, B:48:0x014d, B:50:0x0153, B:52:0x0162, B:54:0x01be, B:56:0x01cf, B:58:0x01e2, B:62:0x01d5, B:65:0x011e, B:66:0x00ea), top: B:2:0x0002 }] */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
    */
    private void drawPreviewRoute() {
        try {
            Campus campus = Campus.of(this);
            ArrayList<double[]> cps = new ArrayList<double[]>();
            if (campus.cps != null) {
                for (double[] cp : campus.cps) {
                    if (cp != null && cp.length >= 2) {
                        cps.add(new double[]{cp[0], cp[1]});
                    }
                }
            }
            if (cps.isEmpty()) {
                this.map.setBlank(true);
                this.sketchPath = null;
                this.planPath = null;
                this.planKm = 0.0d;
                log("[地图] " + campus.source);
                log(campus.has()
                        ? "[地图] 跑区在、但服务端没下发打卡点坐标 —— 去「🗺 规划路线」点「🔄 刷新点」补拉，或重新提取令牌后再规划（不再撒假候选点）"
                        : "[地图] 先点「📲 提取令牌」把本校跑区取回来，地图先空着");
                return;
            }
            this.map.setBlank(false);
            if (campus.has()) {
                this.map.setCenter((campus.latTop() + campus.latBottom()) / 2.0d,
                        (campus.lonLeft() + campus.lonRight()) / 2.0d);
            }
            /* 一件一废 + 只跑你画的：没有一条「还没跑掉」的手绘线，地图上就不铺任何路线，
               也不再自动串点生成 —— 想跑就先画。 */
            if (this.planDead || this.sketchPath == null || this.sketchPath.pts == null || this.sketchPath.pts.size() < 4) {
                this.planPath = null;
                this.planKm = 0.0d;
                this.planPair = null;
                this.planIds = null;
                this.planCpN = null;
                this.planSeed = 0L;
                this.map.setRoute(new ArrayList<double[]>());
                log(this.planDead
                        ? "[路线] 上一场跑成功了 —— 那条线已经作废，点「🗺 规划路线」重新画一条"
                        : "[路线] 还没画线 —— 通用版只跑你画的那条，点「🗺 规划路线」画一条");
                refreshPlanInfo();
                return;
            }
            if (this.sketchPath != null && this.sketchPath.pts != null && this.sketchPath.pts.size() >= 4) {
                RouteGen.Path drawn = this.sketchPath;
                this.planPath = drawn;
                /* 只摆必过的那几个（编号 #n 跟规划界面里对得上），顺路经过的其它点不画 */
                showMustOnly(cps);
                this.map.setRoute(drawn.pts);
                this.map.fitRoute();
                this.planCpN = null;
                this.planIds = null;
                this.planSeed = 0L;
                double kmHand = Math.round(drawn.length / 100.0d) / 10.0d;
                double mnK = campusMinM() / 1000.0d;
                double mxK = campusMaxM() / 1000.0d;
                if (kmHand < mnK) {
                    kmHand = mnK;
                }
                if (kmHand > mxK) {
                    kmHand = mxK;
                }
                this.planKm = kmHand;
                log(String.format(Locale.CHINA, "[地图] 用你手绘的那条：%d 米 → 本次按 %.1f 公里算（退出也不会丢，存在本机）",
                        Integer.valueOf((int) drawn.length), Double.valueOf(this.planKm)));
                refreshPlanInfo();
                return;
            }
            int n = cps.size();
            /* 本场必过几个打卡点：跟着本校规则走（point_num / min_log_num），不是写死 2 个 */
            SchoolRule ruleNow = SchoolRule.load(this);
            int needMust = ruleNow == null ? 2 : ruleNow.mustCount();
            if (needMust <= 0) {
                needMust = 2;
            }
            if (needMust > n) {
                needMust = n;
            }
            int[] pick = pickPoints(n, needMust, this.rnd);
            int ia = Math.max(0, Math.min(n - 1, pick[0]));
            /* 通用版没有路网可走（路网只是某一所学校的资产，换个学校全是错的路）：
               打卡点全部摆到地图上，程序只按「就近」把它们串成一条能跑的线 ——
               这套算法只用经纬度，哪所学校都算得出来。嫌不好看就点「🗺 规划路线」自己画。 */
            this.planPair = pick;
            showMustOnly(cps);
            this.planIds = null;
            double mnK2 = campusMinM() / 1000.0d;
            double mxK2 = campusMaxM() / 1000.0d;
            double targetM = (this.forcedKm >= mnK2 && this.forcedKm <= mxK2) ? this.forcedKm * 1000.0d : 0.0d;
            double wantM = targetM > 0.0d ? targetM
                    : (mnK2 + this.rnd.nextDouble() * Math.max(0.1d, Math.min(mxK2 - mnK2, 5.0d))) * 1000.0d;
            this.planSeed = this.rnd.nextLong() & 2147483647L;
            this.planCpN = null;
            List<double[]> chain = chainCheckpoints(cps, ia);
            RouteGen.Path path = RouteGen.build(chain, wantM, null, this.rnd, true);
            RouteGen.Audit dbg = RouteGen.audit(path);
            log(String.format(Locale.US, "[地图] 串点：chain=%d 个 · 目标 %.0f m → 出来 %d 点 / %.0f m · 校验 %s %s",
                    Integer.valueOf(chain.size()), Double.valueOf(wantM),
                    Integer.valueOf(path == null || path.pts == null ? -1 : path.pts.size()),
                    Double.valueOf(path == null ? -1.0d : path.length),
                    dbg.ok ? "OK" : "NG", dbg.reason == null ? "" : dbg.reason));
            String how = String.format(Locale.CHINA, "自动串 %d 个打卡点", Integer.valueOf(chain.size()));
            if (path == null || path.pts == null || path.pts.size() < 4) {
                RouteGen.Path loop = RouteGen.simpleLoop(campus.zone, wantM);
                if (loop != null && loop.pts != null && loop.pts.size() >= 4) {
                    path = loop;
                    how = "跑区内环形兜底";
                    log("[地图] 串打卡点没成 —— 用跑区里的环形兜底路线");
                }
            }
            if (path == null || path.pts == null || path.pts.size() < 4) {
                log("[地图] 这条路线没生成出来 —— 点「🗺 规划路线」自己画一条");
                return;
            }
            this.map.setRoute(path.pts);
            this.map.fitRoute();
            this.planPath = path;
            double km = Math.round(path.length / 100.0d) / 10.0d;
            double mnK3 = campusMinM() / 1000.0d;
            double mxK3 = campusMaxM() / 1000.0d;
            if (this.forcedKm >= mnK3 && this.forcedKm <= mxK3) {
                km = this.forcedKm;
            }
            if (km < mnK3) {
                km = mnK3;
            }
            if (km > mxK3) {
                km = mxK3;
            }
            this.planKm = km;
            log(String.format(Locale.CHINA, "[地图] 预览路线 %d 米（%s）→ 本次按 %.1f 公里算 · 本场必过 %d 个打卡点（%s）· 起点 #%d",
                    Integer.valueOf((int) path.length), how, Double.valueOf(this.planKm),
                    Integer.valueOf(pick.length), ruleNow == null ? "没有本校规则，按 2" : ruleNow.mustWhy(),
                    Integer.valueOf(ia + 1)));
            refreshPlanInfo();
        } catch (Throwable th) {
            log("[地图] 预览路线生成失败：" + String.valueOf(th) + traceOf(th));
        }
    }

    /** 把抛点的前几帧打进日志，省得靠猜 */
    private static String traceOf(Throwable th) {
        StringBuilder sb = new StringBuilder();
        try {
            StackTraceElement[] st = th.getStackTrace();
            int n = Math.min(8, st == null ? 0 : st.length);
            for (int i = 0; i < n; i++) {
                sb.append("\n      at ").append(st[i].toString());
            }
            Throwable cause = th.getCause();
            if (cause != null && cause != th) {
                sb.append("\n      Caused by: ").append(cause);
            }
        } catch (Throwable unused) {
        }
        return sb.toString();
    }

    /** 从 n 个打卡点里随机挑 k 个不重复的（k 由本校规则定，可能不是 2），返回升序下标 */
    private static int[] pickPoints(int n, int k, java.util.Random rnd) {
        if (n <= 0) {
            return new int[0];
        }
        if (k < 1) {
            k = 1;
        }
        if (k > n) {
            k = n;
        }
        int[] pool = new int[n];
        for (int i = 0; i < n; i++) {
            pool[i] = i;
        }
        for (int i = n - 1; i > 0; i--) {
            int j = rnd.nextInt(i + 1);
            int t = pool[i];
            pool[i] = pool[j];
            pool[j] = t;
        }
        int[] out = new int[k];
        System.arraycopy(pool, 0, out, 0, k);
        java.util.Arrays.sort(out);
        return out;
    }

    /** 打卡点复制一份并塞上编号（CampusMapView 第 3 位 > 0 才会画数字）—— 小地图上就能对 #n */
    private static List<double[]> numberedCps(List<double[]> cps) {
        ArrayList<double[]> out = new ArrayList<double[]>();
        if (cps == null) {
            return out;
        }
        for (int i = 0; i < cps.size(); i++) {
            double[] q = cps.get(i);
            if (q == null || q.length < 2) {
                continue;
            }
            out.add(new double[]{q[0], q[1], i + 1});
        }
        return out;
    }

    /** 必过打卡点的坐标 → 小地图上的红/蓝圈 */
    private static List<double[]> mustPts(List<double[]> cps, int[] must) {
        ArrayList<double[]> out = new ArrayList<double[]>();
        if (cps == null || must == null) {
            return out;
        }
        for (int k = 0; k < must.length; k++) {
            int i = must[k];
            if (i >= 0 && i < cps.size()) {
                double[] q = cps.get(i);
                out.add(new double[]{q[0], q[1]});
            }
        }
        return out;
    }

    private static List<String> mustIds(int[] must) {
        ArrayList<String> out = new ArrayList<String>();
        if (must == null) {
            return out;
        }
        for (int k = 0; k < must.length; k++) {
            out.add("必过#" + (must[k] + 1));
        }
        return out;
    }

    /** 只取「必过」那几个打卡点，编号仍用它们在全部打卡点里的序号（是 #3 就标 3） */
    private static List<double[]> mustCpsNumbered(List<double[]> cps, int[] must) {
        ArrayList<double[]> out = new ArrayList<double[]>();
        if (cps == null || must == null) {
            return out;
        }
        for (int k = 0; k < must.length; k++) {
            int i = must[k];
            if (i >= 0 && i < cps.size()) {
                double[] q = cps.get(i);
                if (q != null && q.length >= 2) {
                    out.add(new double[]{q[0], q[1], i + 1});
                }
            }
        }
        return out;
    }

    /**
     * 小地图上**只摆本场必过的那几个打卡点** —— 路线顺路蹭过的其它打卡点不画、也不数。
     * 本校只认必过点：顺路的点算不算都一样，画满一屏反而让人以为还差好几个。
     */
    private void showMustOnly(List<double[]> cps) {
        if (this.map == null) {
            return;
        }
        this.map.setCheckpoints(mustCpsNumbered(cps, this.planPair));
        this.map.setKeyPoints(new ArrayList<double[]>(), new ArrayList<String>());
    }

    /**
     * 上次点「完成」的那条路线 + 那组必过打卡点，从本机存档里装回来：
     * 退出、杀进程、重启之后主界面小地图照样有路线和编号打卡点，不用重画。
     */
    private void restoreSavedPlan() {
        RouteStore.Saved saved;
        try {
            saved = RouteStore.load(this);
        } catch (Throwable th) {
            log("[存档] 读不上来：" + Err.one(th));
            return;
        }
        if (!saved.hasAny()) {
            return;
        }
        /* 一件一废：存档里这条如果就是上一场跑掉的那条，直接作废，逼着重画 */
        RouteUsed.Rec used = RouteUsed.load(this);
        if (used.has() && saved.hasPlan()) {
            String sigNow = RouteUsed.sigOf(saved.plan);
            if (sigNow.length() > 0 && sigNow.equals(used.sig)) {
                this.planDead = true;
                this.sketchPath = null;
                this.planPath = null;
                this.planKm = 0.0d;
                this.planPair = null;
                RouteStore.wipe(this);
                log("[路线] 存档这条就是上一场跑掉的（签章 " + used.sig + "）—— 已作废");
                log("        点「🗺 规划路线」重新画一条；上一场用的打卡点（" + used.brief()
                        + "）本场可相同（点少/场地小也允许）");
                setStatus("🗺 上一场跑完了 —— 那条线作废，点「🗺 规划路线」重画");
                return;
            }
        }
        if (!saved.hasPlan()) {
            log(String.format(Locale.CHINA, "[存档] 上次画了 %d 笔但没点「完成」%s—— 进「🗺 规划路线」接着画就行",
                    Integer.valueOf(saved.strokes.size()),
                    saved.must.length > 0 ? "（必过 " + saved.mustBrief() + "）" : ""));
            if (saved.must.length > 0) {
                this.planPair = saved.must.clone();
            }
            return;
        }
        RouteGen.Path path = new RouteGen.Path();
        double acc = 0.0d;
        for (int i = 0; i < saved.plan.size(); i++) {
            double[] q = saved.plan.get(i);
            if (i > 0) {
                acc += SketchPlan.distM(saved.plan.get(i - 1)[0], saved.plan.get(i - 1)[1], q[0], q[1]);
            }
            path.pts.add(new double[]{q[0], q[1]});
            path.cum.add(Double.valueOf(acc));
        }
        path.length = acc;
        this.sketchPath = path;
        this.planPath = path;
        this.planCpN = null;
        this.planSeed = 0L;
        this.planIds = null;
        int[] planMust = saved.planMust != null && saved.planMust.length > 0 ? saved.planMust : saved.must;
        this.planPair = planMust.length > 0 ? planMust.clone() : null;
        double km = saved.km > 0.0d ? saved.km : Math.round(acc / 100.0d) / 10.0d;
        double mnK4 = campusMinM() / 1000.0d;
        double mxK4 = campusMaxM() / 1000.0d;
        if (km < mnK4) {
            km = mnK4;
        }
        if (km > mxK4) {
            km = mxK4;
        }
        this.planKm = km;
        SchoolRule ruleNow = SchoolRule.load(this);
        int needNow = ruleNow == null ? 2 : ruleNow.mustCount();
        String mismatch = needNow != planMust.length
                ? String.format(Locale.CHINA, "（本校规则现在要 %d 个必过点，进「🗺 规划路线」会按 %d 个重抽）", Integer.valueOf(needNow), Integer.valueOf(needNow))
                : "";
        log(String.format(Locale.CHINA, "🗺 上次规划的那条还在：%.1f 公里 · %d 点%s%s（存档在本机，想重画点「🗺 规划路线」）",
                Double.valueOf(this.planKm), Integer.valueOf(path.pts.size()),
                planMust.length > 0 ? " · 必过 " + saved.planMustBrief() : "", mismatch));
    }

    private Button drawerBtn(String str) {
        Button mkBtn = mkBtn(str, AppPrefs.hex(Q.GRAY), 12.0f);
        mkBtn.setMinHeight(dp(40));
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.setMargins(0, dp(5), 0, 0);
        mkBtn.setLayoutParams(layoutParams);
        return mkBtn;
    }

    private Button faceBtn(final String str, int i) {
        Button mkBtn = mkBtn("🧑 " + slotLabel(str) + " 未设置", AppPrefs.hex(i), 15.0f);
        mkBtn.setMinHeight(dp(44));
        mkBtn.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda75
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.m60lambda$faceBtn$0$comledaotesterMainActivity(str, view);
            }
        });
        return mkBtn;
    }

    private Button faceBtnOf(String str) {
        return SLOT_MID.equals(str) ? this.btnFaceMid : this.btnFacePre;
    }

    private File faceFile(String str) {
        return new File(getFilesDir(), SLOT_MID.equals(str) ? Ledao.FACE_MID_NAME : Ledao.FACE_PRE_NAME);
    }

    private File faceOrigFile(String str) {
        return new File(getFilesDir(), SLOT_MID.equals(str) ? "face_mid_orig.jpg" : "face_pre_orig.jpg");
    }

    private boolean facePhotosSame() {
        File faceFile = faceFile(SLOT_PRE);
        File faceFile2 = faceFile(SLOT_MID);
        if (!faceFile.exists() || faceFile.length() == 0 || !faceFile2.exists() || faceFile2.length() == 0) {
            return false;
        }
        return sameFaceImage(faceFile, faceFile2);
    }

    /** 本校规则里到底有没有「刷脸」这件事；拿不到规则也算没有 —— 没确认过就不往服务端发任何刷脸数据 */
    private boolean faceOn() {
        try {
            return SchoolRule.faceNeeded(this);
        } catch (Throwable th) {
            return false;
        }
    }

    /** 本校未注册刷脸服务 → 人脸这块的日志一律不打（跟 Ledao.faceQuietForSchool() 一个口径） */
    private void logFace(String s) {
        if (Ledao.faceQuietForSchool()) {
            return;
        }
        log(s);
    }

    /** 点了刷脸相关的东西、但本校没注册 → 直接弹这一句；照片选择器都不打开，更不发包 */
    private void faceOff() {
        logFace("🧑 本校刷脸 —— " + (SchoolRule.faceRegisteredCached(this)
                ? "服务端说这一场不用扫脸（" + SchoolRule.faceWhy(this) + "）—— 不用选照片、不发任何刷脸包"
                : "服务端说本校没有刷脸服务（" + SchoolRule.faceWhy(this) + "）—— 人脸这块不启用：不选照片、不传 OSS、不调 Run2/faceVerify"));
        try {
            Toast.makeText(this, SchoolRule.faceRegisteredCached(this) ? "本校这一场不用扫脸" : "本校未注册刷脸服务", 1).show();
        } catch (Throwable unused) {
        }
        setStatus(SchoolRule.faceRegisteredCached(this) ? "本校这一场不用扫脸" : "本校未注册刷脸服务");
    }

    private boolean facePreflight() {
        if (!faceOn()) {
            logFace("🧑 本校刷脸 —— " + (SchoolRule.faceRegisteredCached(this)
                    ? "服务端说这一场不用扫脸（" + SchoolRule.faceWhy(this) + "）—— 不用设照片，直接开跑"
                    : "服务端说本校没有刷脸服务（" + SchoolRule.faceWhy(this) + "）—— 不用设照片、不查照片，直接开跑；这一场 run_face_verify_id 传占位值"));
            return true;
        }
        /* ★ v5.0.28（1.6）：按 FaceSlots.plan 校验全部槽位（跑前 / 跑中×N / 跑后），不再只看前两个 */
        SchoolRule fr = SchoolRule.loadFaceEvidence(this);
        /* ★ v5.0.29：face_verify_type=2 走支付宝小程序，不需要本地照片槽 */
        if (fr != null && fr.faceAlipay()) {
            logFace("🧑 本校刷脸 = 支付宝小程序核验（face_verify_type=2）—— 无需本地照片，起跑/途中/跑后自动跳支付宝并轮询结果");
            return true;
        }
        java.util.List<FaceSlots.Slot> slots = FaceSlots.plan(fr);
        if (slots.isEmpty()) {
            return true;
        }
        final String str;
        final String str2;
        StringBuilder missing = new StringBuilder();
        int have = 0;
        for (int i = 0; i < slots.size(); i++) {
            FaceSlots.Slot s = slots.get(i);
            if (FaceSlots.has(this, s.key)) {
                have++;
            } else {
                missing.append("· ").append(s.name).append("（").append(FaceSlots.fileName(s.key)).append("）\n");
            }
        }
        if (missing.length() > 0) {
            str = "人脸照片没设齐（" + have + "/" + slots.size() + "）";
            str2 = "这一场规则要扫 " + slots.size() + " 次脸，还差：\n\n" + missing
                    + "\n点首页「🧑 人脸上传」，按上面的框一张一张传好，再点「▶ 开始跑步」。跑完这一场用过的照片会自动删除。";
        } else {
            String samePair = null;
            for (int i = 0; i < slots.size() && samePair == null; i++) {
                File a = FaceSlots.file(this, slots.get(i).key);
                for (int j = i + 1; j < slots.size(); j++) {
                    File b = FaceSlots.file(this, slots.get(j).key);
                    if (sameFaceImage(a, b)) {
                        samePair = "「" + slots.get(i).name + "」和「" + slots.get(j).name + "」";
                        break;
                    }
                }
            }
            if (samePair != null) {
                str = "两个刷脸槽用了同一张照片";
                str2 = samePair + " 是同一张照片 —— 同一场不同次核验隔着距离和时间，同一张图用两遍人工审查最容易看出来。\n\n点首页「🧑 人脸上传」，把其中一个框换成别的照片。";
            } else {
                str = null;
                str2 = null;
            }
        }
        if (str2 == null) {
            return true;
        }
        log("⚠ 人脸照片没就绪（" + str + "）—— 这一场不开跑");
        this.ui.post(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda62
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.m61lambda$facePreflight$0$comledaotesterMainActivity(str, str2);
            }
        });
        Toast.makeText(this, str, 1).show();
        return false;
    }

    private void faceTipDialog(final String str) {
        if (!faceOn()) {
            faceOff();
            return;
        }
        SchoolRule frAlipay = SchoolRule.loadFaceEvidence(this);
        if (frAlipay != null && frAlipay.faceAlipay()) {
            Toast.makeText(this, "本校走支付宝小程序核验，无需上传本地照片", 1).show();
            return;
        }
        String str2;
        File faceFile = faceFile(str);
        boolean z = faceFile.exists() && faceFile.length() > 0;
        String str3 = SLOT_MID.equals(str) ? SLOT_PRE : SLOT_MID;
        File faceFile2 = faceFile(str3);
        boolean z2 = faceFile2.exists() && faceFile2.length() > 0;
        boolean z3 = z && z2 && sameFaceImage(faceFile, faceFile2);
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(dp(18), dp(12), dp(18), dp(6));
        TextView textView = new TextView(this);
        textView.setTextSize(12.5f);
        textView.setTextColor(Q.INK);
        textView.setLineSpacing(dp(3), 1.0f);
        textView.setText((SLOT_MID.equals(str) ? "跑中这张 = 跑到中途那次核验用的（服务端指定的距离处）。\n" : "跑前这张 = 起跑前那次核验用的（进跑步页就验）。\n").concat("两次核验发的是两张不同的照片。\n\n【1】两张必须不一样\n· 跑前、跑中要各传一张不同的照片；\n· 两张一样 = 同一次拍摄被用了两遍，人工审查最容易看出来的就是这里。\n\n【2】背景一定要换\n· 背景一定要换，不要一次性一个地方拍一堆照片屯着用；\n· 每张都得现拍：门口、树下、路边、操场 —— 背景里有没有楼、树、路沿，人工（AI 辅助）审查把两张摆一起就看得出来是同一个地方；\n· 跑前那张和跑中那张，背景**不能是同一处**，也不能是同一扇窗/同一面墙。\n\n【3】一定要在户外\n· 跑步数据会有人工审查，而且传上去的是整张照片：室内白墙 / 床单 / 天花板 和「在校园里跑步」对不上，直接不通过；\n· 就去操场、路边、树下拍 —— 画面里要能看见天空 / 楼 / 树 / 跑道；\n· 光线要足、脸占满画面，别戴帽子墨镜、别用重美颜。\n\n【4】只在本场用一次\n· 这一场跑完，两张照片就从「待上传」里删掉了；\n· 本机另外留一份副本，只留最近 10 天、只用来查重（同一张 10 天内再传会被拦下），不上传、过期自动删；\n· 下一场要重新传两张新的（换来换去才像真人每次现拍）。\n"));
        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(textView);
        linearLayout.addView(scrollView, new LinearLayout.LayoutParams(-1, (int) (getResources().getDisplayMetrics().heightPixels * 0.6d)));
        TextView textView2 = new TextView(this);
        textView2.setTextSize(12.0f);
        textView2.setLineSpacing(dp(2), 1.0f);
        textView2.setPadding(0, dp(8), 0, dp(2));
        StringBuilder sb = new StringBuilder("现在：");
        sb.append(slotLabel(str));
        sb.append("这张 ");
        if (z) {
            str2 = "已设置（" + (faceFile.length() / 1024) + " KB）";
        } else {
            str2 = "还没设置";
        }
        sb.append(str2);
        sb.append("\n另一张（");
        sb.append(slotLabel(str3));
        sb.append("）");
        sb.append(z2 ? "已设置" : "还没设置");
        if (z3) {
            sb.append("\n⚠ 两张现在是同一张照片 —— 必须换掉其中一张");
        }
        textView2.setText(sb.toString());
        textView2.setTextColor(z3 ? Q.DANGER : Q.INK2);
        linearLayout.addView(textView2);
        if (z) {
            final AlertDialog[] tipHolder = new AlertDialog[1];
            Button upBtn = qBtnWide("📤 试传这张到服务器（只验上传通道，不产生核验记录）", Q.SKY, 12.5f);
            upBtn.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    if (tipHolder[0] != null) {
                        tipHolder[0].dismiss();
                    }
                    MainActivity.this.uploadTestFace(str);
                }
            });
            linearLayout.addView(upBtn);
            this.tipDlgHolder = tipHolder;
        } else {
            this.tipDlgHolder = null;
        }
        AlertDialog.Builder view = new AlertDialog.Builder(this).setTitle("🧑 " + slotLabel(str) + "人脸识别").setView(linearLayout);
        if (z) {
            view.setPositiveButton("换一张", new DialogInterface.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda65
                @Override // android.content.DialogInterface.OnClickListener
                public final void onClick(DialogInterface dialogInterface, int i) {
                    MainActivity.this.m62lambda$faceTipDialog$0$comledaotesterMainActivity(str, dialogInterface, i);
                }
            }).setNeutralButton("预览这张", new DialogInterface.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda66
                @Override // android.content.DialogInterface.OnClickListener
                public final void onClick(DialogInterface dialogInterface, int i) {
                    MainActivity.this.m63lambda$faceTipDialog$1$comledaotesterMainActivity(str, dialogInterface, i);
                }
            }).setNegativeButton("删除", new DialogInterface.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda67
                @Override // android.content.DialogInterface.OnClickListener
                public final void onClick(DialogInterface dialogInterface, int i) {
                    MainActivity.this.m64lambda$faceTipDialog$2$comledaotesterMainActivity(str, dialogInterface, i);
                }
            });
        } else {
            view.setPositiveButton("选照片", new DialogInterface.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda68
                @Override // android.content.DialogInterface.OnClickListener
                public final void onClick(DialogInterface dialogInterface, int i) {
                    MainActivity.this.m65lambda$faceTipDialog$3$comledaotesterMainActivity(str, dialogInterface, i);
                }
            }).setNegativeButton("取消", (DialogInterface.OnClickListener) null);
        }
        AlertDialog create = view.create();
        if (this.tipDlgHolder != null) {
            this.tipDlgHolder[0] = create;
        }
        create.show();
        Q.style(this, create);
    }

    private void handleIntent(final Intent intent) {
        if (intent == null) {
            return;
        }
        if (intent.getBooleanExtra("copyLog", false)) {
            intent.removeExtra("copyLog");
            this.ui.postDelayed(new MainActivity$$ExternalSyntheticLambda27(this), 600L);
        }
        if (intent.getBooleanExtra("showError", false)) {
            intent.removeExtra("showError");
            this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda69
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.m66lambda$handleIntent$0$comledaotesterMainActivity();
                }
            }, 300L);
        }
        final String stringExtra = intent.getStringExtra("selftest");
        if (stringExtra != null && stringExtra.length() > 0) {
            MiniWindow.demoMode = false;
            log("[自检] selftest=" + stringExtra);
            this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda70
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.m67lambda$handleIntent$1$comledaotesterMainActivity(stringExtra);
                }
            }, 900L);
        }
        if (intent.getBooleanExtra("autoline", false)) {
            log("[Intent] autoline=true —— 按本场必过点自动造一条闭合线（走手绘同一条通路）");
            this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity.autoline
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.devAutoLine();
                }
            }, 1200L);
        }
        String stringExtra2 = intent.getStringExtra("ident");
        String stringExtra3 = intent.getStringExtra("distance");
        intent.getStringExtra("speed");
        if (stringExtra2 != null && stringExtra2.length() > 0) {
            this.identCache = stringExtra2;
            persistIdentCache();
            refreshIdentBox();
            log("[Intent] 已注入身份参数（" + stringExtra2.length() + " 字符，内容不打印）");
        }
        if (stringExtra3 != null && stringExtra3.length() > 0) {
            forcedKm = parse(stringExtra3, 0.0d);
            log("[Intent] 本次强制里程 " + forcedKm + " 公里（手动设置框已移除）");
        }
        if (intent.getBooleanExtra("autorun", false)) {
            log("[Intent] autorun=true —— 2 秒后自动开始");
            this.ui.postDelayed(new MainActivity$$ExternalSyntheticLambda24(this), Freeze.MIN_MS);
        }
        if (intent.getBooleanExtra("record", false)) {
            log("[Intent] record=true —— 完整记录模式");
            this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda71
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.m68lambda$handleIntent$2$comledaotesterMainActivity();
                }
            }, 300L);
        } else if (intent.getBooleanExtra("sniff", false)) {
            log("[Intent] sniff=true —— 自动开始抓取身份");
            this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda72
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.m69lambda$handleIntent$3$comledaotesterMainActivity();
                }
            }, 300L);
        }
        if (intent.getBooleanExtra("realid", false)) {
            log("[Intent] realid=true —— 载入步道乐跑抓取身份");
            this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda73
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.m70lambda$handleIntent$4$comledaotesterMainActivity(intent);
                }
            }, 500L);
        }
    }

    private boolean hasSecureSettings() {
        return checkCallingOrSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == 0;
    }

    private void healStaleProxy() {
        String readProxy = readProxy();
        if (readProxy == null || readProxy.trim().length() == 0 || ":0".equals(readProxy.trim())) {
            return;
        }
        if (readProxy.contains("127.0.0.1") || readProxy.contains("localhost")) {
            boolean contains = readProxy.contains(String.valueOf(LocalProxy.PORT));
            if (contains && LocalProxy.listening()) {
                return;
            }
            if (!hasSecureSettings()) {
                log("⚠ 系统代理还指着 [" + readProxy + "]，但那个代理已经不可用了 —— 手机会上不了网。");
                log("   请手动关掉：设置 → WLAN → 当前网络 → 代理 → 无");
                setStatus("⚠ 请手动把 WLAN 代理改回「无」");
                return;
            }
            if (contains) {
                setProxy(false);
                log("[代理] 已清除上次留下的残留代理 -> [" + readProxy() + "]");
                return;
            }
            Settings.Global.putString(getContentResolver(), "http_proxy", ":0");
            log("[代理] ★ 发现外部工具留下的本机代理 [" + readProxy + "] —— 已清除。");
            log("        （这种残留会让手机在电脑不在线时整机断网，所以一律清掉）");
            log("        现在 = [" + readProxy() + "]");
        }
    }

    private String identStatusText() {
        String str = this.identCache;
        if (str == null || str.trim().length() <= 0) {
            return "身份：未提取\n点下面「提取令牌」取一次（要允许 VPN，然后进步道乐跑点一下「我的」）";
        }
        String out = "身份：已就绪\n" + Ledao.identChecklist(str);
        try {
            SchoolRule r = SchoolRule.load(this);
            String ml = r == null ? "" : r.metaLine();
            if (ml.length() > 0) {
                out = out + "\n" + ml;
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    private void installFacePhoto(final Uri uri, final String str) {
        final File faceFile = faceFile(str);
        String str2 = SLOT_MID;
        if (SLOT_MID.equals(str)) {
            str2 = SLOT_PRE;
        }
        final String str3 = str2;
        log("🧑 保存「" + slotLabel(str) + "」人脸照片…（原字节直存，不做检测 / 不裁剪 / 不压缩）");
        new Thread(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda26
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.m71lambda$installFacePhoto$0$comledaotesterMainActivity(str, uri, str3, faceFile);
            }
        }, "face-photo").start();
    }

    private static boolean isCandy(int i) {
        return i == -30117 || i == -11023974 || i == -10244368 || i == -14003 || i == -25164 || i == -5335056 || i == -1086356 || i == -1187368;
    }

    private boolean keepScreenOn() {
        try {
            return (getWindow().getAttributes().flags & 128) != 0;
        } catch (Throwable unused) {
            return false;
        }
    }

    private boolean killLedaoApp(String str) {
        try {
            ActivityManager activityManager = (ActivityManager) getSystemService("activity");
            if (activityManager == null) {
                return false;
            }
            activityManager.killBackgroundProcesses("com.lptiyu.tanke");
            log("   [准备] 已结束步道乐跑的进程（" + str + "）");
            return true;
        } catch (Throwable th) {
            log("   [准备] 结束进程失败（请手动把它从多任务里划掉）：" + String.valueOf(th));
            return false;
        }
    }

    private TextView label(String str) {
        TextView textView = new TextView(this);
        textView.setText(str);
        textView.setTextSize(11.5f);
        textView.setTextColor(Q.INK);
        textView.setPadding(dp(4), dp(4), dp(3), dp(4));
        return textView;
    }

    /**
     * ★ v5.0.22：**显示层**的裁剪，只为了让 TextView 不卡 —— 跟「完整日志」没关系。
     * 以前这段代码在复制链路上：超过 20 万字直接 delete 掉头 10 万字，复制出来就永远像少了一截。
     * 现在按整行裁，并把裁掉的行数记在 {@link #logTrimmed} 里，界面顶上会明说。
     */
    private void trimShow() {
        if (this.logBuf.length() <= LOG_SHOW_MAX) {
            return;
        }
        int indexOf = this.logBuf.indexOf("\n", LOG_SHOW_MAX / 2);
        if (indexOf < 0) {
            indexOf = LOG_SHOW_MAX / 2;
        }
        int i = 0;
        for (int i2 = 0; i2 < indexOf; i2++) {
            if (this.logBuf.charAt(i2) == '\n') {
                i++;
            }
        }
        this.logBuf.delete(0, indexOf + 1);
        this.logTrimmed += i;
    }

    private void refreshShow() {
        if (this.tvLog == null) {
            return;
        }
        if (this.logTrimmed > 0) {
            this.tvLog.setText("…（界面这块只留最近 " + (LOG_SHOW_MAX / 10000) + " 万字：上面已经滚走了 "
                    + this.logTrimmed + " 行。要看 / 要发**完整**的那份，点下面「📋 复制日志」或「📤 导出日志」"
                    + "—— 它们读的是磁盘上那份，一行不少）\n" + this.logBuf);
        } else {
            this.tvLog.setText(this.logBuf);
        }
    }

    static /* synthetic */ void lambda$logLine$0(final MainActivity mainActivity, String str) {
        if (mainActivity.tvLog == null) {
            return;
        }
        StringBuilder sb = mainActivity.logBuf;
        sb.append(str);
        sb.append('\n');
        mainActivity.trimShow();
        mainActivity.requestShow();
    }

    /** 把刷新合并到 45ms 后的一次 setText（自检等需要同步拿文本的地方仍直接调 refreshShow） */
    private void requestShow() {
        if (this.showPending) {
            return;
        }
        this.showPending = true;
        this.ui.postDelayed(this.showTask, 45L);
    }

    static /* synthetic */ void lambda$onFaceDone$0(MainActivity mainActivity, boolean z, double d, int i) {
        try {
            Alerts.beacon(mainActivity.rootFrame, "face", z ? String.format(Locale.US, "✅ 人脸核验通过 · 照片已上传\n③ 缺口 %.0f m，接着跑", Double.valueOf(d)) : String.format(Locale.US, "⚠ 人脸核验没通过（status=%d）\n③ 缺口 %.0f m —— 继续跑，收尾可能被判 59", Integer.valueOf(i), Double.valueOf(d)), !z, MiniWindow.STOP_ARM_MS);
            mainActivity.setStatus(z ? String.format(Locale.US, "✅ 人脸核验通过 · 照片已上传 —— 本场缺口 %.0f m，接着跑", Double.valueOf(d)) : "⚠ 人脸核验没通过 —— 继续跑（收尾可能被判「人脸照片验证不合格」）");
            MiniWindow.noteFace(z ? "✅人脸" : "⚠人脸");
        } catch (Throwable unused) {
        }
    }

    static /* synthetic */ void lambda$onFaceInvalid$0(MainActivity mainActivity, double d, double d2) {
        try {
            Alerts.beacon(mainActivity.rootFrame, "face", String.format(Locale.US, "📷 人脸核验 · 扫脸中\n② 缺口 %.0f / %.0f m（暂停中）\n（这一段不落点、不计里程）", Double.valueOf(d), Double.valueOf(d2)), false, 0L);
            mainActivity.setStatus(String.format(Locale.US, "⏳ 暂停扫脸中 —— 缺口 %.0f / %.0f m（这一段不会算进上报里程）", Double.valueOf(d), Double.valueOf(d2)));
            MiniWindow.noteFace(String.format(Locale.US, "📷缺口%.0fm", Double.valueOf(d)));
        } catch (Throwable unused) {
        }
    }

    static /* synthetic */ void lambda$onFacePre$0(boolean z, MainActivity mainActivity, int i, String str) {
        if (z) {
            Alerts.flash(mainActivity.rootFrame, "✅ 人脸识别通过\n正在开始跑步…", false);
            return;
        }
        String faceReason = Err.faceReason(i, str);
        String faceAdvice = Err.faceAdvice(i, str);
        Objects.requireNonNull(mainActivity);
        Alerts.error(mainActivity, "人脸核验没通过，本次跑步已停止", faceReason, faceAdvice, new MainActivity$$ExternalSyntheticLambda27(mainActivity));
    }

    static /* synthetic */ void lambda$onFaceScan$0(MainActivity mainActivity, double d) {
        try {
            Alerts.beacon(mainActivity.rootFrame, "face", String.format(Locale.US, "📷 人脸核验（%.0f m 处）\n① 扫脸中… 先不传照片\n（暂停，轨迹上会留一段缺口）", Double.valueOf(d)), false, 0L);
            mainActivity.setStatus(String.format(Locale.US, "📷 人脸核验：%.0f m 到了 —— 暂停扫脸，这段不落点（轨迹上就是缺口）", Double.valueOf(d)));
            MiniWindow.noteFace("📷扫脸");
        } catch (Throwable unused) {
        }
    }

    static /* synthetic */ void lambda$reportError$0(MainActivity mainActivity, String str, String str2, String str3) {
        try {
            Objects.requireNonNull(mainActivity);
            Alerts.error(mainActivity, str, str2, str3, new MainActivity$$ExternalSyntheticLambda27(mainActivity));
        } catch (Throwable unused) {
        }
    }

    private void logLine(String str, boolean z) {
        String maskSensitive = maskSensitive(str);
        final String str2 = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()) + "  " + maskSensitive;
        Log.i("LedaoTester", maskSensitive);
        if (z) {
            /* ★ v5.0.22：每一行都落盘 —— 完整日志在 files/log_full.log（3 MB + 上一份），
               「复制日志 / 导出日志」读的是这一份，界面那个缓冲裁过头也不影响它。
               z=false 的是「把上一场日志从盘上捞回来重放」用的一次性行，不落盘（否则越滚越胖）。 */
            LogStore.append(str2);
            if (RUN_ACTIVE) {
                RunLog.append(str2);
            }
        }
        final MainActivity mainActivity = LIVE != null ? LIVE : this;
        if (mainActivity.dead) {
            return;
        }
        mainActivity.ui.post(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda91
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.lambda$logLine$0(MainActivity.this, str2);
            }
        });
    }

    private void logStep(String str, boolean z, String str2) {
        log("   " + (z ? "✔" : "✘") + " " + str + " " + str2);
    }

    public static String maskSensitive(String str) {
        return str == null ? "" : Ledao.maskUmidShape(str.replaceAll("(?i)\\buid=([0-9]{4,})", "uid=【已隐藏】").replaceAll("(?i)\\bstudent_num=([0-9]{4,})", "student_num=【已隐藏】").replaceAll("(?i)(uid\\s*[=:：]\\s*)([0-9A-Za-z_\\-]{4,})", "$1【已隐藏】").replaceAll("(?i)(令牌\\s*[=:：]\\s*)([0-9A-Za-z+/=]{8,})", "$1【已隐藏】").replaceAll("(?i)\\b(mobileDeviceId|newMobileDeviceId)=([0-9a-f\\-]{8,})", "$1=【已隐藏】").replaceAll("(?i)(设备\\s*[=:：]\\s*)([0-9a-f\\-]{8,})", "$1【已隐藏】").replaceAll("(?i)\\b(access_token|refresh_token|token)=([0-9A-Za-z]{8,})", "$1=【已隐藏】").replaceAll("(?i)\\b(access_token|refresh_token|token)\\s*=\\s*([0-9A-Za-z]{8,})", "$1=【已隐藏】").replaceAll("(?i)\\bumid\\s*=\\s*([0-9a-zA-Z]{16,})", "umid=【已隐藏】")).replaceAll("(?i)(umid|明文)\\s*=\\s*[0-9a-fA-F]{4,}…?\\s*(?:[（(][^）)]*[）)])?[0-9a-fA-F]*", "$1=【已隐藏】").replaceAll("(?i)(PHPSESSID=)[0-9a-zA-Z]{6,}", "$1【已隐藏】").replaceAll("(?i)(acw_tc=)[^;\\s]+", "$1【已隐藏】").replaceAll("(?i)(aliyungf_tc=)[^;\\s]+", "$1【已隐藏】");
    }

    private void maybeAutoOpenLedao() {
        this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda1
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.m74lambda$maybeAutoOpenLedao$0$comledaotesterMainActivity();
            }
        }, 700L);
    }

    private void migrateLegacyFacePhoto() {
        String str;
        if (this.legacyFaceChecked) {
            return;
        }
        this.legacyFaceChecked = true;
        try {
            File file = new File(getFilesDir(), "face.jpg");
            if (file.exists()) {
                File faceFile = faceFile(SLOT_PRE);
                if (faceFile.exists() && faceFile.length() != 0) {
                    file.delete();
                    str = "旧版那张单张人脸照片已删除（跑前槽里已经有一张了）";
                    moveIfAbsent(new File(getFilesDir(), "face_ok.jpg"), new File(getFilesDir(), Ledao.faceOkName(SLOT_PRE)));
                    moveIfAbsent(new File(getFilesDir(), "face_orig.jpg"), faceOrigFile(SLOT_PRE));
                    log("🧑 " + str + "。现在是**两张**：跑前 + 跑中，两张必须不一样 ——「跑中人脸识别」那张请重新传一张");
                }
                if (file.renameTo(faceFile)) {
                    str = "旧版那张单张人脸照片已挪作「跑前人脸」";
                } else {
                    copyFile(file, faceFile);
                    file.delete();
                    str = "旧版那张单张人脸照片已复制成「跑前人脸」";
                }
                moveIfAbsent(new File(getFilesDir(), "face_ok.jpg"), new File(getFilesDir(), Ledao.faceOkName(SLOT_PRE)));
                moveIfAbsent(new File(getFilesDir(), "face_orig.jpg"), faceOrigFile(SLOT_PRE));
                log("🧑 " + str + "。现在是**两张**：跑前 + 跑中，两张必须不一样 ——「跑中人脸识别」那张请重新传一张");
            }
        } catch (Throwable th) {
            log("!! 迁移旧版人脸照片失败（不影响使用，大不了重传）：" + String.valueOf(th));
        }
    }

    private Button mkBtn(String str, String str2, float f) {
        Button button = new Button(this);
        button.setText(str);
        button.setTextSize(f);
        button.setAllCaps(false);
        button.setGravity(17);
        button.setPadding(dp(6), dp(7), dp(6), dp(8));
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setMinHeight(dp(38));
        button.setMinimumHeight(dp(38));
        try {
            button.setStateListAnimator(null);
        } catch (Throwable unused) {
        }
        paintBtn(button, str2);
        this.tinted.add(button);
        return button;
    }

    private LocalProxy.Sink mkSink() {
        return new LocalProxy.Sink() { // from class: com.ledao.univ.MainActivity.2
            @Override // com.ledao.univ.LocalProxy.Sink
            public boolean onHttp(String str, String str2, String str3) {
                return MainActivity.this.onSniffed(str, str2, str3);
            }

            @Override // com.ledao.univ.LocalProxy.Sink
            public boolean onHttp2(String str, String str2, String str3, String str4) {
                return MainActivity.this.onSniffed(str, str2, str3, MainActivity.parseHeaders(str4));
            }

            @Override // com.ledao.univ.LocalProxy.Sink
            public void onLog(String str) {
                MainActivity.this.log(str);
            }

            @Override // com.ledao.univ.LocalProxy.Sink
            public void onResp(String str, String str2, String str3) {
                MainActivity.this.onSniffedResp(str, str2, str3);
            }
        };
    }

    private static void moveIfAbsent(File file, File file2) {
        try {
            if (file.exists()) {
                if (file2.exists() && file2.length() != 0) {
                    file.delete();
                    return;
                }
                if (file.renameTo(file2)) {
                    return;
                }
                copyFile(file, file2);
                file.delete();
            }
        } catch (Throwable unused) {
        }
    }

    private EditText numBox(String str, int i) {
        EditText editText = new EditText(this);
        editText.setText(str);
        editText.setTextSize(12.0f);
        editText.setInputType(8194);
        editText.setWidth(dp(i));
        editText.setGravity(17);
        editText.setBackground(Q.roundRect(this, Q.PANEL2, Q.STROKE, 14));
        editText.setPadding(dp(4), dp(4), dp(4), dp(4));
        return editText;
    }

    private void onIdentityReady(final String str) {
        boolean containsKey;
        /* ★ v5.0.38：同一次提取只处理一次完整身份（否则每个带 token 的响应/请求都会触发一遍） */
        if (this.identityDispatched) {
            return;
        }
        this.identityDispatched = true;
        final boolean z = this.pendingAutorun;
        this.pendingAutorun = false;
        /* 身份刚到 → 学校可能也刚好能对上，补报一条（服务端按「设备 + 日期」合并，不会多算人） */
        Stat.kick(this);
        this.ui.post(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda48
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.m84lambda$onIdentityReady$0$comledaotesterMainActivity(str, z);
            }
        });
        if (this.recordMode) {
            return;
        }
        /* ★ TokenLease(2)：身份一到就把本体关掉 —— 只要它还活着，随时可能用自己的
           refresh_token 刷一次，把刚拿到的那对令牌顶成 102（回包原文就是「该账号已在
           其他手机登录，您已被下线！」）。这是「延续不稳」的主因。 */
        long nowKill = System.currentTimeMillis();
        if (nowKill - LAST_KILL_MS > 8000L) {   // 同一轮里会被回调多次，8 秒内只杀一次
            LAST_KILL_MS = nowKill;
            /* ★ v5.0.37 修正：新令牌刚被代理截到，本体可能还没来得及把新一对写进自己的 MMKV；
               留 350ms 再杀，避免它下次冷启动拿旧 refresh_token 直接 102。 */
            this.ui.postDelayed(new Runnable() {
                @Override
                public void run() {
                    killLedaoApp("身份已拿到，立刻结束它，防止它再刷令牌");
                }
            }, 350L);
        }
        if (z) {
            this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda49
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.m85lambda$onIdentityReady$1$comledaotesterMainActivity();
                }
            }, 900L);
        } else {
            synchronized (this.sniffKv) {
                containsKey = this.sniffKv.containsKey("refresh_token");
            }
            stopSniff(containsKey ? "已拿到完整身份" : "只有 uid+token（没有续期令牌）");
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean onSniffed(String str, String str2, String str3) {
        return onSniffed(str, str2, str3, null);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean onSniffed(String str, final String str2, String str3, Map<String, String> map) {
        final String query;
        boolean z;
        /* ★ v5.0.45：身份已派发（抓全或续期验证成功落盘）后，代理停干净前的这 2~3 秒里步道乐跑后续
           请求还会进来 —— 它们只带旧令牌，再走 onSniffed 会用 sniffKv 旧快照把 identCache/SP
           覆盖回去（实测把续期验证拿到的新令牌顶回旧 P1，12h 后台续期随即 102）。一律忽略。 */
        if (this.identityDispatched) {
            return false;
        }
        String str4 = str3;
        if (str4 != null && str4.startsWith("key=")) {
            String decryptAny = decryptAny(str4.substring(4));
            if (decryptAny == null) {
                int i = this.sniffDecryptFail + 1;
                this.sniffDecryptFail = i;
                if (i <= 3) {
                    log("  [加密] 有一条正文解不开（" + str2 + "）—— 可能是新加的加密通道，已跳过");
                }
                if (str4.length() > 200) {
                    str4 = str4.substring(0, 200);
                }
                str4 = "(解密失败) " + str4;
            } else {
                str4 = decryptAny;
            }
        }
        if (this.recordMode) {
            appendCapture(str, str2, str4);
        }
        if (str4 != null && str4.length() != 0) {
            TreeMap<String, String> treeMap = new TreeMap<String, String>();
            try {
                JSONObject jSONObject = new JSONObject(str4);
                /* ★ v5.0.27：多抓 user_id/role/card_id/duid/psid/refresh_expire（ID_KEYS 同款） */
                String[] strArr = {"uid", "token", "access_token", "refresh_token", "refresh_expire", "role", "user_id", "card_id", "duid", "psid", "school_id", "student_num", "mobileDeviceId", "mobileModel", "mobileOsVersion", "ostype", "version", "version_name", "oaid", "newMobileDeviceId", "umid", "sim_sign", "sim_code"};
                for (int i2 = 0; i2 < strArr.length; i2++) {
                    String str5 = strArr[i2];
                    String optString = jSONObject.optString(str5, "");
                    if (optString.length() != 0 && ((!"uid".equals(str5) || (!"1".equals(optString) && !"0".equals(optString))) && (!"school_id".equals(str5) || !"0".equals(optString)))) {
                        treeMap.put(str5, optString);
                    }
                }
            } catch (Exception unused) {
                for (String str6 : str4.split("[&\\n]")) {
                    int indexOf = str6.indexOf(61);
                    if (indexOf > 0) {
                        treeMap.put(Ledao.cleanIdentKey(str6.substring(0, indexOf)), str6.substring(indexOf + 1).trim());
                    }
                }
            }
            if (map != null) {
                for (Map.Entry<String, String> entry : map.entrySet()) {
                    if (!treeMap.containsKey(entry.getKey())) {
                        treeMap.put(entry.getKey(), entry.getValue());
                    }
                }
            }
            if (treeMap.containsKey("uid") && treeMap.containsKey("token")) {
                synchronized (this.sniffKv) {
                    /* ★ v5.0.38：请求方向永不写入 refresh_token（那是正在拿去轮换的旧值，不是新令牌）；
                       响应方向已经拿到新令牌后，请求方向（可能并发晚到、带的还是旧 token）也不得覆盖 token 组。 */
                    for (Map.Entry<String, String> entry2 : treeMap.entrySet()) {
                        String str7 = entry2.getKey();
                        if ("access_token".equals(str7) || "refresh_token".equals(str7)) {
                            continue;
                        }
                        if (this.gotTokenResp && ("token".equals(str7) || "refresh_expire".equals(str7))) {
                            continue;
                        }
                        this.sniffKv.put(str7, entry2.getValue());
                    }
                    if (this.sniffKv.containsKey("token")) {
                        TreeMap<String, String> treeMap2 = this.sniffKv;
                        treeMap2.put("access_token", treeMap2.get("token"));
                    }
                    query = toQuery(this.sniffKv);
                }
                this.ui.post(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda87
                    @Override // java.lang.Runnable
                    public final void run() {
                        MainActivity.this.m89lambda$onSniffed$0$comledaotesterMainActivity(query);
                    }
                });
                /* ★ v5.0.38：请求方向只记录 uid+token（m90 提示仍在），完整身份只认响应方向抓到的新令牌；
                   不再在这里调 onIdentityReady —— 否则本体发 Login/RefreshToken 请求的瞬间就会被当成抓完。 */
                final int i3 = this.sniffHits + 1;
                this.sniffHits = i3;
                this.ui.post(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda88
                    @Override // java.lang.Runnable
                    public final void run() {
                        MainActivity.this.m90lambda$onSniffed$1$comledaotesterMainActivity(i3, str2);
                    }
                });
                if (this.pendingAutorun && !this.quickFallbackArmed) {
                    this.quickFallbackArmed = true;
                    this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda89
                        @Override // java.lang.Runnable
                        public final void run() {
                            MainActivity.this.m91lambda$onSniffed$2$comledaotesterMainActivity();
                        }
                    }, 12000L);
                }
                return false;
            }
        }
        return false;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void onSniffedResp(String str, final String str2, String str3) {
        final String query;
        /* ★ v5.0.48：完整记录模式（--ez record true）连回包一起落 capture.log，
           以前只存请求正文，抓官方 App 的列表/详情接口时拿不到 data。
           放在 identityDispatched 之前：身份拿到后官方 App 的后续请求也照样留档。 */
        if (this.recordMode && str3 != null && str3.length() > 0) {
            String capBody = str3;
            try {
                if (capBody.charAt(0) == '{') {
                    JSONObject jo = new JSONObject(capBody);
                    Ledao.decryptResponse(jo);
                    capBody = jo.toString();
                } else if (capBody.startsWith("key=")) {
                    String dec = decryptAny(capBody.substring(4));
                    if (dec != null) {
                        try {
                            JSONObject jo = new JSONObject(dec);
                            Ledao.decryptResponse(jo);
                            dec = jo.toString();
                        } catch (Throwable ignore) {
                        }
                        capBody = dec;
                    }
                }
            } catch (Throwable ignore) {
            }
            appendCapture("RESP " + (str == null ? "" : str), str2, capBody);
        }
        /* ★ v5.0.45：身份已派发后，后续回包一律不再写入 sniffKv / identCache（防旧回包覆盖新令牌） */
        if (this.identityDispatched) {
            return;
        }
        if (str3 == null || str3.length() < 8) {
            return;
        }
        boolean z = false;
        if (str3.charAt(0) == '{' || (str3.startsWith("key=") && (str3 = decryptAny(str3.substring(4))) != null && str3.length() >= 8 && str3.charAt(0) == '{')) {
            try {
                JSONObject jSONObject = new JSONObject(str3);
                Ledao.decryptResponse(jSONObject);
                int respStatus = jSONObject.optInt("status", -1);
                String respInfo = jSONObject.optString("info", "");
                boolean tokenApi = str2 != null && str2.contains("Login/");
                JSONObject optJSONObject = jSONObject.optJSONObject("data");
                if (optJSONObject == null) {
                    diagSniffResp(str2, respStatus, respInfo, tokenApi);
                    return;
                }
                String optString = optJSONObject.optString("access_token", "");
                String optString2 = optJSONObject.optString("refresh_token", "");
                String optString3 = optJSONObject.optString("uid", "");
                if (optString.length() >= 16 || optString2.length() >= 16) {
                    /* ★ v5.0.38：拿到的是响应里的新令牌 —— 从这里开始请求方向不得再覆盖 token 组字段 */
                    this.gotTokenResp = true;
                    StringBuilder sb = new StringBuilder();
                    synchronized (this.sniffKv) {
                        if (optString3.length() > 0) {
                            this.sniffKv.put("uid", optString3);
                            sb.append("uid ");
                        }
                        if (optString.length() >= 16) {
                            this.sniffKv.put("token", optString);
                            this.sniffKv.put("access_token", optString);
                            sb.append("token ");
                        }
                        if (optString2.length() >= 16) {
                            this.sniffKv.put("refresh_token", optString2);
                            sb.append("refresh_token ");
                        }
                        String optString4 = optJSONObject.optString("refresh_expire", "");
                        if (optString4.length() > 0) {
                            this.sniffKv.put("refresh_expire", optString4);
                            TokenLease.noteRefreshExpire(optString4);
                            sb.append("refresh_expire ");
                        }
                    }
                    final String trim = sb.toString().trim();
                    synchronized (this.sniffKv) {
                        query = toQuery(this.sniffKv);
                    }
                    this.ui.post(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda50
                        @Override // java.lang.Runnable
                        public final void run() {
                            MainActivity.this.m92lambda$onSniffedResp$0$comledaotesterMainActivity(query, str2, trim);
                        }
                    });
                    synchronized (this.sniffKv) {
                        if (this.sniffKv.containsKey("refresh_token") && this.sniffKv.containsKey("uid")
                                && this.sniffKv.containsKey("token")) {
                            z = true;
                        }
                    }
                    if (this.recordMode || !z) {
                        return;
                    }
                    onIdentityReady("响应里拿到完整令牌");
                } else {
                    diagSniffResp(str2, respStatus, respInfo, tokenApi);
                }
            } catch (Throwable unused) {
            }
        }
    }

    /** ★ v5.0.40：回包诊断日志（不打印任何令牌内容）——同一接口最多 4 条，防刷屏 */
    private void diagSniffResp(String str2, int st, String info, boolean tokenApi) {
        try {
            String api = str2 == null ? "?" : str2;
            int a = api.indexOf(" /");
            int b = api.lastIndexOf(" HTTP/");
            if (a >= 0 && b > a) {
                api = api.substring(a + 1, b);
            }
            int seen = this.sniffRespSeen + 1;
            this.sniffRespSeen = seen;
            if (seen == 1) {
                log("  [响应] 开始解析回包：" + api + " → status=" + st);
            }
            boolean bad = st != 1;
            if (!bad && !tokenApi) {
                return;
            }
            synchronized (this.sniffRespDiag) {
                Integer old = this.sniffRespDiag.get(api);
                int c = old == null ? 0 : old.intValue();
                if (c >= 4) {
                    return;
                }
                this.sniffRespDiag.put(api, Integer.valueOf(c + 1));
            }
            if (info == null) {
                info = "";
            }
            if (info.length() > 60) {
                info = info.substring(0, 60);
            }
            log("  [响应] " + api + " → status=" + st + (info.length() > 0 ? "，info=" + info : "")
                    + (!bad && tokenApi ? "（正常，但回包没带新令牌）" : ""));
        } catch (Throwable unused) {
        }
    }

    private void openRepo(String str, String str2) {
        log("[链接] 打开" + str + "：" + str2);
        Updater.openUrl(this, str2);
    }

    private String openRomBackgroundPage() {
        Intent intent = null;
        String[][] strArr = {new String[]{"com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"}, new String[]{"com.hihonor.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"}, new String[]{"com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"}, new String[]{"com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"}, new String[]{"com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"}, new String[]{"com.oplus.safecenter", "com.oplus.safecenter.startupapp.StartupAppListActivity"}, new String[]{"com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"}, new String[]{"com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"}, new String[]{"com.meizu.safe", "com.meizu.safe.permission.SmartBGActivity"}};
        for (int i = 0; i < 9; i++) {
            String[] strArr2 = strArr[i];
            try {
                intent = new Intent();
                intent.setComponent(new ComponentName(strArr2[0], strArr2[1]));
                intent.addFlags(268435456);
            } catch (Throwable unused) {
            }
                    if (intent != null && getPackageManager().resolveActivity(intent, 0) != null) {
                startActivity(intent);
                log("[后台] 已打开系统页面：" + strArr2[0] + "/" + strArr2[1]);
                if (romPageName() != null) {
                    return romPageName();
                }
                return strArr2[0] + " 的自启动页";
            }
        }
        try {
            Intent intent2 = new Intent("android.settings.APPLICATION_DETAILS_SETTINGS");
            intent2.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent2);
            log("[后台] 这台机器没认出自启动页，已打开「应用详情」页 ——在里面找「自启动 / 后台运行 / 省电策略 / 电池」，全部放开。");
            return "应用详情页";
        } catch (Throwable th) {
            logFail("打开应用详情页", th);
            return null;
        }
    }

    private static String or(String str, String str2) {
        return (str == null || str.length() == 0) ? str2 : str;
    }

    private static String pad(String str, int i) {
        StringBuilder sb = new StringBuilder(str);
        while (sb.length() < i) {
            sb.append(' ');
        }
        return sb.toString();
    }

    private void paintBtn(Button button, String str) {
        if (button == null || str == null) {
            return;
        }
        button.setTag(str);
        try {
            int parseColor = Color.parseColor(str);
            button.setBackground(Q.pillBg(this, parseColor));
            button.setTextColor(Q.cleanFg(parseColor));
            button.setTypeface(Typeface.DEFAULT_BOLD);
            Sketch.font(button);
            Sketch.press(button);
        } catch (Throwable unused) {
        }
    }

    private static double parse(String str, double d) {
        try {
            return Double.parseDouble(str.trim());
        } catch (Exception unused) {
            return d;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static Map<String, String> parseHeaders(String str) {
        TreeMap treeMap = new TreeMap();
        if (str != null && str.length() != 0) {
            String[] split = str.split("\r?\n");
            int length = split.length;
            int i = 0;
            int i2 = 0;
            while (i2 < length) {
                String str2 = split[i2];
                int indexOf = str2.indexOf(58);
                if (indexOf > 0) {
                    String lowerCase = str2.substring(i, indexOf).trim().toLowerCase(Locale.US);
                    String trim = str2.substring(indexOf + 1).trim();
                    if (trim.length() != 0) {
                        if (lowerCase.equals("authorization") || lowerCase.equals("token") || lowerCase.equals("access-token") || lowerCase.equals("access_token") || lowerCase.equals("x-token") || lowerCase.equals("x-access-token")) {
                            if (trim.regionMatches(true, 0, "bearer ", 0, 7)) {
                                trim = trim.substring(7).trim();
                            }
                            if (trim.length() >= 16) {
                                treeMap.put("token", trim);
                            }
                        } else if (lowerCase.equals("uid") || lowerCase.equals("user-id") || lowerCase.equals("userid") || lowerCase.equals("x-uid")) {
                            if (trim.matches("[0-9]{2,}")) {
                                treeMap.put("uid", trim);
                            }
                        } else if (lowerCase.equals("cookie")) {
                            String[] split2 = trim.split(";");
                            int length2 = split2.length;
                            int i3 = 0;
                            while (i3 < length2) {
                                String str3 = split2[i3];
                                int indexOf2 = str3.indexOf(61);
                                if (indexOf2 > 0) {
                                    String lowerCase2 = str3.substring(i, indexOf2).trim().toLowerCase(Locale.US);
                                    String trim2 = str3.substring(indexOf2 + 1).trim();
                                    if (lowerCase2.equals("uid") && trim2.matches("[0-9]{2,}")) {
                                        treeMap.put("uid", trim2);
                                    }
                                    if ((lowerCase2.equals("token") || lowerCase2.equals("access_token")) && trim2.length() >= 16) {
                                        treeMap.put("token", trim2);
                                    }
                                }
                                i3++;
                                i = 0;
                            }
                        }
                    }
                }
                i2++;
                i = 0;
            }
        }
        return treeMap;
    }

    private void persistIdent(Ledao ledao) {
        try {
            StringBuilder sb = new StringBuilder();
            String[] strArr = {"uid", "token", "access_token", "refresh_token", "school_id", "student_num", "mobileDeviceId", "mobileModel", "mobileOsVersion", "ostype", "version", "version_name", "refresh_expire", "user_id", "role", "card_id", "duid", "psid", "oaid", "newMobileDeviceId", "umid", "sim_sign", "sim_code"};
            for (int i = 0; i < strArr.length; i++) {
                String str = strArr[i];
                String str2 = ledao.ident().get(str);
                if (str2 != null && str2.length() != 0) {
                    if (sb.length() > 0) {
                        sb.append('&');
                    }
                    sb.append(str);
                    sb.append('=');
                    sb.append(str2);
                }
            }
            final String sb2 = sb.toString();
            getSharedPreferences("ledao", 0).edit().putString("ident", sb2).apply();
            this.ui.post(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda28
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.m93lambda$persistIdent$0$comledaotesterMainActivity(sb2);
                }
            });
        } catch (Exception unused) {
        }
    }

    private void persistIdentCache() {
        try {
            SharedPreferences.Editor edit = getSharedPreferences("ledao", 0).edit();
            String str = this.identCache;
            if (str == null) {
                str = "";
            }
            edit.putString("ident", str).apply();
        } catch (Throwable unused) {
        }
    }

    private void pickFacePhoto(String str) {
        if (!faceOn()) {
            faceOff();
            return;
        }
        if (RUN_ACTIVE) {
            log("⚠ 跑步进行中，先停掉再换照片");
            return;
        }
        try {
            Intent intent = new Intent("android.intent.action.GET_CONTENT");
            intent.setType("image/*");
            intent.addCategory("android.intent.category.OPENABLE");
            startActivityForResult(Intent.createChooser(intent, SLOT_MID.equals(str) ? "选一张「跑中」正脸照（户外）" : "选一张「跑前」正脸照（户外）"), SLOT_MID.equals(str) ? REQ_FACE_MID : REQ_FACE_PRE);
        } catch (Throwable th) {
            Toast.makeText(this, "打不开图片选择器：" + String.valueOf(th), 1).show();
        }
    }

    /**
     * 只验「照片能不能真的传到服务器」：要 OSS 凭证 → PUT → 回读比对。
     * 不调 Run2/faceVerify，不建核验记录、不进成绩；正式那一场走的是同一段 ossPut。
     */
    private void uploadTestFace(final String str) {
        if (!faceOn()) {
            faceOff();
            return;
        }
        final File faceFile = faceFile(str);
        if (!faceFile.exists() || faceFile.length() == 0) {
            log("🧪 [试传]「" + slotLabel(str) + "」这张还没设 —— 先选一张照片");
            return;
        }
        final String ident = this.identCache == null ? "" : this.identCache.trim();
        if (ident.length() == 0) {
            log("🧪 [试传] 手上还没有身份 —— 先点「📲 提取令牌」，再回来试传");
            setStatus("先提取令牌，再试传");
            return;
        }
        log("🧪 [试传] 开始：拿「" + slotLabel(str) + "」这张（" + (faceFile.length() / 1024) + " KB）把真实上传链走一遍（不跑步、不算成绩）");
        new Thread(new Runnable() { // from class: com.ledao.univ.MainActivity
            @Override // java.lang.Runnable
            public final void run() {
                try {
                    Ledao probe = new Ledao(MainActivity.this);
                    probe.parseIdentity(ident);
                    probe.applyFaceRule(SchoolRule.loadFaceEvidence(MainActivity.this));
                    final boolean ok = probe.faceUploadTest(faceFile);
                    MainActivity.this.ui.post(new Runnable() { // from class: com.ledao.univ.MainActivity
                        @Override // java.lang.Runnable
                        public final void run() {
                            String msg = ok ? "✅ 试传成功：照片真的到服务器上了" : "⚠ 试传没成功 —— 看日志里 🧪 那几行";
                            setStatus(msg);
                            Toast.makeText(MainActivity.this, msg, 1).show();
                        }
                    });
                } catch (Throwable th) {
                    logFail("试传人脸照片", th);
                }
            }
        }, "face-uptest").start();
    }

    private void pickImage(int i) {
        try {
            Intent intent = new Intent("android.intent.action.GET_CONTENT");
            intent.setType("image/*");
            intent.addCategory("android.intent.category.OPENABLE");
            startActivityForResult(Intent.createChooser(intent, "选择图片"), i);
        } catch (Throwable th) {
            Toast.makeText(this, "打不开图片选择器：" + String.valueOf(th), 1).show();
        }
    }

    private boolean prepareSession(Ledao ledao) {
        killLedaoApp("防止它中途刷令牌把我们顶下线");
        // ★ TokenLease(3)：开跑前主动续一次（20 分钟内续过就跳过）。
        //   别等跑动途中撞上 101/102 才临时救 —— 那时候这一场已经断了。
        TokenLease.ensureFresh(ledao, this);
        try {
            Thread.sleep(1200L);
        } catch (InterruptedException unused) {
        }
        /* ★ 2026-11-26：原来拿 User/User 当「令牌体检」，可这个接口不带 id 参数**永远**回
           {"status":0,"info":"参数错误"} —— 于是每场都被判「令牌已作废」，一次也起不了跑。
           换成 beforeRunV260：它就是跑步三步走的第一步，status=1 说明这份令牌是活的，
           只有 101/102 才是被别处登录顶掉（判据跟 Ledao.sessionAlive 一致）。
           其它情况（网络抖动 / _err）按「可用」放行 —— 真有问题，跑起来那一刻会再撞一次。 */
        JSONObject call = ledao.callReadOnly("Run2/beforeRunV260", null, 2, true);
        int optInt = call == null ? -1 : call.optInt("status");
        if (optInt == 1) {
            log("   [准备] 令牌可用 ✅（beforeRunV260 status=1；日志里不打令牌，只报可用）");
            log("   [准备] ".concat(ledao.ident().containsKey("refresh_token") ? "已持有续期令牌，途中被顶下线能自动救回来" : "⚠ 无续期令牌"));
            /* ★★ 刷脸这块**当场按服务端回包判**（用户第 2 条：不能写死，要看实际返回值）。
               同一个接口、同一份令牌、就在开跑前一刻：data 里
                 is_register_face / is_check_face / is_face  ← 本校到底有没有注册刷脸服务
                 run_face_verify_config                       ← 这一场怎么扫
               把这份 data 原样落成「这一场的规则」，再交给 Ledao.applyFaceRule()：
                 · 三个值里有 1 → 注册了，照原版逻辑扫（不碰任何开关）
                 · 三个值全 0 / 没下发 → 没注册，整条刷脸链一个包都不发
               内置兜底规则（live=false）不参与这个判定。 */
            JSONObject data = call.optJSONObject("data");
            if (data != null) {
                try {
                    SchoolRule live = SchoolRule.parse(data);
                    live.live = true;
                    live.save(this);
                    ledao.applyFaceRule(live);
                    ledao.applyRuleExtras(live);
                    log("   [规则] 服务端返回值：" + live.evidence());
                    if (!live.faceRegistered()) {
                        logFace("   [人脸] 上面三个值全是 0/没下发 → 本校**未注册**刷脸服务：整场不发任何刷脸包（run_face_verify_id 传 0）");
                    } else if (!live.faceRequired()) {
                        logFace("   [人脸] 服务端说注册了刷脸服务，但这一场三个开关都是 0 → 这一场不用扫");
                    } else {
                        logFace("   [人脸] 服务端说注册了刷脸服务 → 照原版流程扫 " + live.scanTimes() + " 次脸");
                    }
                } catch (Throwable ruleErr) {
                    log("   [规则] 解析失败（不影响跑步）：" + Err.one(ruleErr));
                }
            } else {
                log("   [人脸] 回包里没有 data（status=1 但 data 空）—— 不预设刷脸开关，按原版当场逻辑走");
            }
            return true;
        }
        if (optInt == 101 || optInt == 102) {
            this.lastPrepareError = "status=" + optInt + " " + call.optString("info");
            return false;
        }
        log("   [准备] 令牌体检没给准话（status=" + optInt + " " + (call == null ? "无响应" : call.optString("info")) + "）—— 按可用继续");
        return true;
    }

    private void previewFacePhoto(final String str) {
        final MainActivity mainActivity = LIVE != null ? LIVE : this;
        LinearLayout linearLayout;
        TextView textView;
        String str2;
        char c;
        String str3;
        String str4;
        String sb;
        String str5;
        String str6 = SLOT_MID;
        File faceFile = faceFile(str);
        if (!faceFile.exists() || faceFile.length() == 0) {
            pickFacePhoto(str);
            return;
        }
        try {
            Bitmap decodeFile = BitmapFactory.decodeFile(faceFile.getAbsolutePath());
            byte[] readFileBytes = readFileBytes(faceFile);
            String str7 = "";
            String jpegDiag = readFileBytes == null ? "" : Ledao.jpegDiag(readFileBytes);
            int[] jpegSofSize = readFileBytes == null ? null : Ledao.jpegSofSize(readFileBytes);
            File file = new File(getFilesDir(), Ledao.faceOkName(str));
            File faceFile2 = faceFile(SLOT_MID.equals(str) ? SLOT_PRE : SLOT_MID);
            LinearLayout linearLayout2 = new LinearLayout(this);
            linearLayout2.setOrientation(1);
            linearLayout2.setPadding(dp(16), dp(12), dp(16), dp(4));
            if (decodeFile != null) {
                ImageView imageView = new ImageView(this);
                imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
                imageView.setImageBitmap(decodeFile);
                LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, (int) (decodeFile.getHeight() * Math.min(1.0f, dp(260) / Math.max(1, decodeFile.getHeight()))));
                layoutParams.bottomMargin = dp(8);
                linearLayout2.addView(imageView, layoutParams);
            } else {
                TextView textView2 = new TextView(this);
                textView2.setTextSize(13.0f);
                textView2.setTextColor(Q.DANGER);
                textView2.setText("⚠ 这张图解不出来（可能不是图片，或者已经损坏）。\n跑步时上传它大概率会失败，建议点「更换」。");
                linearLayout2.addView(textView2);
            }
            TextView textView3 = new TextView(this);
            textView3.setTextSize(12.5f);
            textView3.setTextColor(Q.INK);
            textView3.setLineSpacing(dp(2), 1.0f);
            String slotLabel = slotLabel(str);
            String absolutePath = faceFile.getAbsolutePath();
            long length = faceFile.length() / 1024;
            if (decodeFile != null) {
                try {
                    linearLayout = linearLayout2;
                    textView = textView3;
                    str2 = "\u3000尺寸  " + decodeFile.getWidth() + "×" + decodeFile.getHeight();
                } catch (Throwable th) {
                    mainActivity.logFail("预览人脸照片", th);
                    return;
                }
            } else {
                textView = textView3;
                linearLayout = linearLayout2;
                str2 = "";
            }
            if (jpegSofSize != null) {
                int i = jpegSofSize[0];
                int i2 = jpegSofSize[1];
                c = 0;
                str3 = "\u3000图里声明 " + i + "×" + i2;
            } else {
                c = 0;
                str3 = "";
            }
            if (jpegDiag.length() == 0) {
                sb = "JPEG 完整，" + Ledao.jpegTailDesc(readFileBytes);
                str4 = jpegDiag;
            } else {
                StringBuilder sb2 = new StringBuilder("⚠ ");
                str4 = jpegDiag;
                sb2.append(str4);
                sb = sb2.toString();
            }
            if (faceFile2.exists() && faceFile2.length() > 0 && sameFaceImage(faceFile, faceFile2)) {
                if (SLOT_MID.equals(str)) {
                    str6 = SLOT_PRE;
                }
                str5 = "\n\n⚠ 这张和「" + slotLabel(str6) + "」那张是同一张照片 —— 必须换掉其中一张。";
            } else {
                str5 = "";
            }
            if (file.exists() && file.length() > 0) {
                str7 = "\n上次通过核验的那张还留着备份（" + (file.length() / 1024) + " KB）。";
            }
            TextView textView4 = textView;
            textView4.setText("这张是「" + slotLabel + "」那次核验用的\n文件  " + absolutePath + "\n大小  " + length + " KB" + str2 + str3 + "\n结构  " + sb + "\n原样存下来的，没有裁剪、没有压缩、没有检测人脸。\n服务端要的是「脸占满画面」的近照；这一张只在本场用一次，跑完就删。" + str5 + str7);
            LinearLayout linearLayout3 = linearLayout;
            linearLayout3.addView(textView4);
            final AlertDialog[] alertDialogArr = new AlertDialog[1];
            if (str4.length() > 0) {
                try {
                    Button qBtnWide = mainActivity.qBtnWide("🔧 试试修复这张（能修就修，原图留一份）", Q.LEMON, 12.5f);
                    qBtnWide.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda19
                        @Override // android.view.View.OnClickListener
                        public final void onClick(View view) {
                            MainActivity.this.m94lambda$previewFacePhoto$0$comledaotesterMainActivity(alertDialogArr, str, view);
                        }
                    });
                    linearLayout3.addView(qBtnWide);
                } catch (Throwable th2) {
                    Throwable th = th2;
                    mainActivity.logFail("预览人脸照片", th);
                    return;
                }
            } else {
                final AlertDialog[] alertDialogArr2 = alertDialogArr;
            }
            if (file.exists() && file.length() > 0) {
                Button qBtnWide2 = mainActivity.qBtnWide("↩ 用回上次通过核验的那张", Q.MINT, 12.5f);
                qBtnWide2.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda20
                    @Override // android.view.View.OnClickListener
                    public final void onClick(View view) {
                        MainActivity.this.m95lambda$previewFacePhoto$1$comledaotesterMainActivity(alertDialogArr, str, view);
                    }
                });
                linearLayout3.addView(qBtnWide2);
            }
            {
                final AlertDialog[] pvHolder = alertDialogArr;
                Button upBtn = mainActivity.qBtnWide("📤 试传这张到服务器（只验上传通道，不产生核验记录）", Q.SKY, 12.5f);
                upBtn.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MainActivity
                    @Override // android.view.View.OnClickListener
                    public final void onClick(View view) {
                        if (pvHolder[0] != null) {
                            pvHolder[0].dismiss();
                        }
                        MainActivity.this.uploadTestFace(str);
                    }
                });
                linearLayout3.addView(upBtn);
            }
            AlertDialog create = new AlertDialog.Builder(mainActivity).setTitle("🧑 " + slotLabel(str) + "人脸照片预览").setView(linearLayout3).setPositiveButton("更换这张", new DialogInterface.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda21
                @Override // android.content.DialogInterface.OnClickListener
                public final void onClick(DialogInterface dialogInterface, int i3) {
                    MainActivity.this.m96lambda$previewFacePhoto$2$comledaotesterMainActivity(str, dialogInterface, i3);
                }
            }).setNeutralButton("删除", new DialogInterface.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda22
                @Override // android.content.DialogInterface.OnClickListener
                public final void onClick(DialogInterface dialogInterface, int i3) {
                    MainActivity.this.m97lambda$previewFacePhoto$3$comledaotesterMainActivity(str, dialogInterface, i3);
                }
            }).setNegativeButton("关闭", (DialogInterface.OnClickListener) null).create();
            alertDialogArr[c] = create;
            create.show();
            Q.style(mainActivity, create);
        } catch (Throwable th3) {
            Throwable th = th3;
        }
    }

    private void proxyHelp() {
        log("");
        if (ProxyVpn.supported()) {
            log("=== 关于代理 ===");
            log("✅ 你的手机是 Android 10+，抓包走 VPN，**不需要**设置任何代理。");
            log("   点「📲 提取令牌」→ 允许 VPN → 剩下的自动完成。");
            log("   系统 WLAN 代理栏位保持「无」，步道乐跑也不会察觉。");
            log("");
        }
        log("=== 手动设置系统代理（仅 Android 10 以下需要）===");
        log("目标：让手机 HTTP 代理指向 127.0.0.1:8899");
        if (hasSecureSettings()) {
            saveOldProxy(readProxy());
            if (setProxy(true)) {
                this.sysProxyOwned = true;
                log("★ 已自动设置成功（用完会自动恢复）");
                setStatus("✅ 系统代理已设为 127.0.0.1:8899");
                return;
            }
            log("!! 自动设置失败，请按下面的手动步骤");
        } else {
            log("本应用没有 WRITE_SECURE_SETTINGS 权限，无法自动改代理（这是系统的限制）。");
        }
        log("");
        log("手动设置（不用电脑，任何手机都能做）：");
        log("  设置 → WLAN → 点当前网络 → 代理 → 手动");
        log("  主机名：127.0.0.1");
        log("  端口：  8899");
        log("  保存即可。用完记得改回「无」。");
        setStatus("请按日志里的步骤手动设置代理");
    }

    private int qAccent() {
        int accent = AppPrefs.accent(this);
        return isCandy(accent) ? accent : candyOf(accent);
    }

    private int qBg() {
        return qDark() ? AppPrefs.bg(this) : Q.BG;
    }

    private Button qBtnWide(String str, int i, float f) {
        Button btn = Q.btn(this, str, i, f);
        btn.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        return btn;
    }

    private boolean qDark() {
        return AppPrefs.dark(AppPrefs.bg(this));
    }

    private int qInk() {
        return qDark() ? AppPrefs.onColor(AppPrefs.bg(this)) : Q.INK;
    }

    private int qPanel(boolean z) {
        if (qDark()) {
            return AppPrefs.panel(AppPrefs.bg(this), z);
        }
        if (z) {
            return AppPrefs.alpha(-1, 0.62f);
        }
        return -1;
    }

    private int qStroke(boolean z) {
        if (qDark()) {
            return AppPrefs.alpha(-1, z ? 0.14f : 0.22f);
        }
        return AppPrefs.alpha(Q.STROKE, z ? 0.45f : 1.0f);
    }

    private static byte[] readFileBytes(File file) {
        long length = 0;
        if (file != null) {
            try {
                length = file.length();
            } catch (Throwable unused) {
            }
        }
        if (length > 0 && length <= 8454144) {
            int i = (int) length;
            byte[] bArr = new byte[i];
            FileInputStream fileInputStream = null;
            try {
                fileInputStream = new FileInputStream(file);
                int i2 = 0;
                while (i2 < i) {
                    int read = fileInputStream.read(bArr, i2, i - i2);
                    if (read <= 0) {
                        break;
                    }
                    i2 += read;
                }
                if (i2 == i) {
                    return bArr;
                }
            } catch (Throwable unused2) {
            } finally {
                if (fileInputStream != null) {
                    try {
                        fileInputStream.close();
                    } catch (Throwable unused3) {
                    }
                }
            }
        }
        return null;
    }

    private String readProxy() {
        try {
            return Settings.Global.getString(getContentResolver(), "http_proxy");
        } catch (Throwable unused) {
            return null;
        }
    }

    private void recolorDrawer(View view, int i) {
        if ((view instanceof TextView) && !(view instanceof Button)) {
            ((TextView) view).setTextColor(i);
        }
        if (view instanceof ViewGroup) {
            ViewGroup viewGroup = (ViewGroup) view;
            for (int i2 = 0; i2 < viewGroup.getChildCount(); i2++) {
                recolorDrawer(viewGroup.getChildAt(i2), i);
            }
        }
    }

    private void refreshIdentBox() {
        TextView textView = this.tvIdentBrief;
        if (textView != null) {
            textView.setText(identStatusText());
        }
        refreshLoginStateBox();
        refreshTermBox();
    }

    /** v5.0.24：刷新首页「令牌保活 / 步道乐跑锁死」状态两行 */
    private void refreshLeaseBox() {
        TextView textView = this.tvLease;
        if (textView != null) {
            textView.setText(LeaseKeeper.statusLine(this));
        }
        refreshLoginStateBox();
    }

    /** ★ v5.0.46：登录态绿（保活）/ 红（失效） —— v5.0.47 MBE 粗描边徽章 */
    private void refreshLoginStateBox() {
        TextView tv = this.tvLoginState;
        if (tv == null) {
            return;
        }
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        boolean alive = TokenLease.loginAlive(this);
        if (alive) {
            tv.setText("● 登录态：保活");
            tv.setTextColor(Mbe.TEAL_DARK);
            tv.setBackground(Sketch.flat(this, Mbe.TEAL_SOFT, Mbe.INK, 999f));
        } else {
            String code = TokenLease.sessionDeadCode > 0 ? "（" + TokenLease.sessionDeadCode + "）" : "";
            tv.setText("● 登录态：失效" + code);
            tv.setTextColor(Mbe.RED_DARK);
            tv.setBackground(Sketch.flat(this, Mbe.RED_SOFT, Mbe.INK, 999f));
        }
    }

    /** ★ v5.0.46：学期目标 / 已完成（+ 总里程/本周） —— v5.0.47 加进度条 + 进度标签
     *  ★ v5.0.48：线程安全 —— 引擎的 onTermStats 在 ledao-run / refreshTermStats 在 term-stats
     *  后台线程上回调，直接 setText/setBackground 会抛 CalledFromWrongThreadException，
     *  把整场跑步在 [3/6] 之后当场打断（2026-12-22 两次真机日志）。不是主线程就转投主线程。 */
    private void refreshTermBox() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            this.ui.post(new Runnable() {
                @Override
                public void run() {
                    refreshTermBox();
                }
            });
            return;
        }
        TextView tv = this.tvTermStats;
        if (tv == null) {
            return;
        }
        int goal = AppPrefs.sp(this).getInt(AppPrefs.K_TERM_GOAL, -1);
        int done = AppPrefs.sp(this).getInt(AppPrefs.K_TERM_DONE, -1);
        StringBuilder sb = new StringBuilder();
        sb.append("学期目标 ").append(goal >= 0 ? (goal + " 次") : "—");
        sb.append(" · 已完成 ").append(done >= 0 ? (done + " 次") : "—");
        String extra = this.statExtra;
        if (extra != null && extra.length() > 0) {
            sb.append('\n').append(extra);
        }
        tv.setText(sb.toString());
        if (this.termProgress != null) {
            this.termProgress.set(done >= 0 ? done : 0, goal > 0 ? goal : 0);
        }
        if (this.tvTermPct != null) {
            if (goal > 0 && done >= 0) {
                int pct = (int) Math.round(done * 100.0d / goal);
                if (pct > 100) {
                    pct = 100;
                }
                this.tvTermPct.setText("进度 " + pct + "%");
                this.tvTermPct.setBackground(Sketch.flat(this, done >= goal ? Mbe.TEAL : Mbe.YELLOW_SOFT, Mbe.INK, 999f));
            } else {
                this.tvTermPct.setText("进度 —");
            }
        }
    }

    /** TokenLease 判了 101/102 或保活后回调：刷新首页绿/红点 */
    static void onLoginStateChanged() {
        final MainActivity a = LIVE;
        if (a == null) {
            return;
        }
        a.ui.post(new Runnable() {
            @Override
            public void run() {
                try {
                    a.refreshLoginStateBox();
                    a.refreshLeaseBox();
                } catch (Throwable unused) {
                }
            }
        });
    }

    private void copyShort(String label, String text) {
        int n;
        try {
            n = clip(text);
        } catch (Throwable th) {
            n = 0;
        }
        Toast.makeText(this, n > 0 ? ("已复制" + label) : "复制失败，请手动抄一下", 0).show();
    }

    private void openBatteryWhitelist() {
        try {
            Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
            log("[保活] 已打开「电池优化白名单」请求页 —— 点「允许」");
        } catch (Throwable th) {
            try {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
                log("[保活] 已打开电池优化列表 —— 找到助手，设为「不限制 / 不优化」");
            } catch (Throwable th2) {
                logFail("打开电池优化设置", th2);
            }
        }
    }

    /**
     * v5.0.24：「令牌保活 / 锁死步道乐跑」引导弹窗。
     * 普通 App 没有停用别的应用的权限 —— 这里做状态检测 + 复制一次性 ADB 命令，外加不碰电脑的替代做法。
     */
    private void showLockDialog() {
        try {
            int state = LeaseKeeper.ledaoState(this);
            boolean autoOn = AutoLock.isAutoEnabled(this);
            final LinearLayout card = Mbe.dialogCard(this);
            LinearLayout head = new LinearLayout(this);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            android.widget.ImageView ic = new android.widget.ImageView(this);
            ic.setImageDrawable(new MbeIcon(this, "token", 24f));
            head.addView(ic, new LinearLayout.LayoutParams(dp(28), dp(28)));
            TextView title = UiKit.label(this, "令牌保活", 18.0f);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setTextColor(Mbe.INK);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1.0f);
            tlp.leftMargin = dp(9);
            head.addView(title, tlp);
            head.addView(Mbe.chip(this, autoOn ? "自动锁死 · 开" : "自动锁死 · 关", autoOn ? Mbe.TEAL_SOFT : Mbe.GRAY, Mbe.INK));
            card.addView(head);

            TextView tv = new TextView(this);
            tv.setTextSize(13.0f);
            tv.setTextColor(Q.INK);
            tv.setLineSpacing(dp(3), 1.12f);
            tv.setPadding(0, dp(8), 0, dp(6));
            String stateTxt = state == 2 ? "已锁死 ✅"
                    : state == 1 ? "仍可启动 ⚠"
                    : state == 0 ? "本机未安装" : "状态未知";
            tv.setText("自动锁死：" + (autoOn ? "开" : "关")
                    + " · 能力：" + AutoLock.capabilityShortText(this)
                    + "\n步道乐跑：" + stateTxt
                    + "\n\n锁住步道乐跑，防止它打开时续期换令牌，把助手顶成 102。");
            card.addView(tv);

            final Button bAuto = Mbe.dialogBtn(this, autoOn ? "自动锁死：开" : "自动锁死：关（点一下打开）", autoOn ? Mbe.TEAL : Mbe.GRAY, null);
            bAuto.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    boolean now = !AutoLock.isAutoEnabled(MainActivity.this);
                    AutoLock.setAutoEnabled(MainActivity.this, now);
                    log("[自动锁] 自动锁死开关：" + (now ? "开" : "关"));
                    bAuto.setText(now ? "自动锁死：开" : "自动锁死：关（点一下打开）");
                    paintBtn(bAuto, AppPrefs.hex(now ? Q.MINT : Q.GRAY));
                    if (now) {
                        AutoLock.verifyThenLock(MainActivity.this, "刚打开自动锁死", 0L, null);
                    } else {
                        AutoLock.unlockAsync(MainActivity.this, "关掉自动锁死 → 解开步道乐跑");
                    }
                    refreshLeaseBox();
                }
            });
            card.addView(bAuto);

            Button bBatt = Mbe.dialogBtn(this, "电池无限制", Mbe.YELLOW, new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    openBatteryWhitelist();
                }
            });
            card.addView(bBatt);

            Button bBg = Mbe.dialogBtn(this, "自启动 / 后台页", Mbe.GRAY, new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    String page = openRomBackgroundPage();
                    log("[保活] 打开的是：" + (page == null ? "（没打开任何页面）" : page));
                }
            });
            card.addView(bBg);

            TextView tip = new TextView(this);
            tip.setTextSize(11.5f);
            tip.setTextColor(Q.INK2);
            tip.setLineSpacing(dp(2), 1.15f);
            tip.setPadding(0, dp(12), 0, dp(2));
            tip.setText("保活：每 12 小时自动续期一次；划掉最近任务不影响，进程被杀后由 JobScheduler / 闹钟兜底。\n"
                    + "重新提取：点「提取令牌」会自动解锁步道乐跑；抓完验证续期成功后会再锁上。\n"
                    + "给助手的保活设置：电池无限制 + 允许自启动。");
            card.addView(tip);

            final AlertDialog[] holder = new AlertDialog[1];
            card.addView(Mbe.dialogBtn(this, "关闭", Mbe.TEAL_SOFT, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (holder[0] != null) {
                        holder[0].dismiss();
                    }
                }
            }));
            holder[0] = Mbe.showCardDialog(this, card);
            refreshLeaseBox();
        } catch (Throwable th) {
            logFail("打开锁死引导", th);
        }
    }

    /**
     * v5.0.25 自检：自动锁死 / 解锁走一遍（先锁 1.5 秒再还原，原本锁着就不动）。
     * adb shell am start -n com.ledao.univ/.MainActivity --es selftest autolock
     */
    private void selfTestAutoLock() {
        log("[自检] 自动锁死自检开始：能力=" + AutoLock.capabilityText(this));
        new Thread(new Runnable() {
            @Override
            public void run() {
                boolean wasLocked = AutoLock.ledaoState(MainActivity.this) == 2;
                log("[自检] 锁之前：state=" + AutoLock.ledaoState(MainActivity.this) + "（" + LeaseKeeper.ledaoLockText(MainActivity.this) + "）");
                boolean locked = AutoLock.lockInternal(MainActivity.this, "自检");
                log("[自检] lockInternal → " + locked + "；现在 state=" + AutoLock.ledaoState(MainActivity.this)
                        + "（" + LeaseKeeper.ledaoLockText(MainActivity.this) + "）");
                try {
                    Thread.sleep(1500L);
                } catch (Throwable unused) {
                }
                if (!wasLocked) {
                    boolean unlocked = AutoLock.unlockInternal(MainActivity.this, "自检还原");
                    log("[自检] unlockInternal → " + unlocked + "；现在 state=" + AutoLock.ledaoState(MainActivity.this)
                            + "（" + LeaseKeeper.ledaoLockText(MainActivity.this) + "）");
                }
                MainActivity.onLeaseStateChanged();
                log("[自检] 自动锁死自检结束");
            }
        }, "selftest-autolock").start();
    }

    /** LeaseKeeper 调：现在在不在跑步（跑步/抓包期间不后台续期） */
    static boolean isRunActive() {
        return RUN_ACTIVE;
    }

    /** LeaseKeeper 后台续期成功后回调：同步界面内存里的 identCache（SP 已由 TokenLease 落盘） */
    static void onLeaseRenewed(final String newIdent) {
        final String norm = Ledao.sanitizeIdent(newIdent);
        final MainActivity a = LIVE;
        if (a == null) {
            return;
        }
        a.ui.post(new Runnable() {
            @Override
            public void run() {
                try {
                    if (norm != null && norm.length() > 0) {
                        a.identCache = norm;
                        a.persistIdentCache();
                        a.refreshIdentBox();
                    }
                    a.refreshLeaseBox();
                    a.refreshLoginStateBox();
                } catch (Throwable unused) {
                }
            }
        });
    }

    /** LeaseKeeper 后台续期的日志：能进界面日志就进，否则只进 logcat */
    static void onLeaseLog(final String line) {
        final MainActivity a = LIVE;
        if (a != null) {
            a.log(line);
        } else {
            Log.i("LedaoTester", String.valueOf(line));
        }
    }

    /** LeaseKeeper 服务状态变化（起来了）时刷新首页那两行 */
    static void onLeaseStateChanged() {
        final MainActivity a = LIVE;
        if (a == null) {
            return;
        }
        a.ui.post(new Runnable() {
            @Override
            public void run() {
                a.refreshLeaseBox();
            }
        });
    }

    private void refreshPlanInfo() {
        TextView textView = this.tvAutoInfo;
        if (textView == null) {
            return;
        }
        textView.setVisibility(0);
        if (this.planDead) {
            textView.setText("上一场已经跑完了 —— 路线存档已清空，点「规划路线」重新画一条（同点/同线也可以）");
            return;
        }
        if (this.sketchPath == null || this.sketchPath.pts == null || this.sketchPath.pts.size() < 4) {
            textView.setText("还没画路线 —— 点「规划路线」自己画一条（通用版只跑你画的那条，一场一画）");
            return;
        }
        if (this.sketchPath != null && this.sketchPath.pts != null && this.sketchPath.pts.size() >= 4) {
            /* 手绘的路线优先：这时候说「自动串点」是错的，直接说跑哪一条 */
            String mustTxt = "";
            if (this.planPair != null && this.planPair.length > 0) {
                StringBuilder msb = new StringBuilder();
                for (int k = 0; k < this.planPair.length; k++) {
                    if (k > 0) {
                        msb.append("、");
                    }
                    msb.append('#').append(this.planPair[k] + 1);
                }
                mustTxt = " · 必过打卡点 " + msb;
            }
            this.tvAutoInfo.setText(String.format(Locale.CHINA, "本次跑步 %.1f 公里%s · 顺路经过的其它打卡点不算（想重画就点「规划路线」）", Double.valueOf(this.planKm), mustTxt));
            return;
        }
        String[] strArr = this.planIds;
        if (strArr != null && strArr.length >= 2 && strArr[0] != null && strArr[1] != null) {
            TextView textView2 = this.tvAutoInfo;
            Locale locale = Locale.CHINA;
            Double valueOf = Double.valueOf(this.planKm);
            String[] strArr2 = this.planIds;
            /* ★ v5.0.18：本场的点数不一定是 2 个 —— 有几个就报几个，别再写死两个人名 */
            StringBuilder idb = new StringBuilder();
            int idN = 0;
            for (int k = 0; k < strArr2.length; k++) {
                if (strArr2[k] == null || strArr2[k].length() == 0) {
                    continue;
                }
                if (idb.length() > 0) {
                    idb.append('、');
                }
                idb.append(strArr2[k]);
                idN++;
            }
            textView2.setText(String.format(locale, "本次跑步 %.1f 公里 · 必过打卡点 %d 个：%s（服务端指派 → 地图上逐个标红）", valueOf, Integer.valueOf(idN), idb));
            return;
        }
        int[] iArr = this.planPair;
        if (iArr == null || iArr.length < 1) {
            applyMode();
        } else {
            StringBuilder msb = new StringBuilder();
            for (int k = 0; k < iArr.length; k++) {
                if (k > 0) {
                    msb.append("、");
                }
                msb.append('#').append(iArr[k] + 1);
            }
            this.tvAutoInfo.setText(String.format(Locale.CHINA,
                    "本次预览里程 %.1f 公里 · 本场必过 %d 个打卡点（%s）· 从 #%d 起按就近串点（想自己画就点「规划路线」；点「开始跑步」就跑这一条）",
                    Double.valueOf(this.planKm), Integer.valueOf(iArr.length), msb, Integer.valueOf(this.planPair[0] + 1)));
        }
    }

    private void refreshPreviewRoute() {
        if (RUN_ACTIVE) {
            Toast.makeText(this, "正在跑步 —— 跑完这一局再换", 0).show();
            return;
        }
        long currentTimeMillis = System.currentTimeMillis();
        if (currentTimeMillis - this.lastRouteRefresh < 500) {
            return;
        }
        this.lastRouteRefresh = currentTimeMillis;
        long currentTimeMillis2 = System.currentTimeMillis();
        drawPreviewRoute();
        log("[地图] 手动换了一条路线（" + (System.currentTimeMillis() - currentTimeMillis2) + " ms）");
        Toast.makeText(this, String.format(Locale.CHINA, "换好了：本次预览 %.1f 公里（点「开始跑步」就跑这一条）", Double.valueOf(this.planKm)), 0).show();
        setStatus("路线已换：本次预览 " + String.format(Locale.CHINA, "%.1f", Double.valueOf(this.planKm)) + " 公里");
    }

    private void refreshRouteHead() {
        if (this.tvRouteHead == null) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append(this.routeOpen ? "▼ " : "▶ ");
        sb.append("跑步路线（点击");
        sb.append(this.routeOpen ? "收起" : "展开");
        sb.append("）");
        if (this.routeKpHit > 0) {
            sb.append("   已打卡 ");
            sb.append(this.routeKpHit);
        }
        if (this.routePair != null) {
            sb.append("   打卡点 ");
            sb.append(this.routePair);
        }
        this.tvRouteHead.setText(sb.toString());
    }

    private void refreshTermStats(String str) {
        if (RUN_ACTIVE) {
            log("[学期] 跳过（正在跑步）：" + str);
            return;
        }
        long currentTimeMillis = System.currentTimeMillis();
        if (currentTimeMillis - termFetchedAt < MiniWindow.STALE_KEEP_MS) {
            log("[学期] 跳过（" + ((currentTimeMillis - termFetchedAt) / 1000L) + " 秒前刚查过）：" + str);
            return;
        }
        log("[学期] 开始拉本校规则：" + str);
        String str2 = this.identCache;
        final String trim = str2 == null ? "" : str2.trim();
        if (trim.length() != 0) {
            termFetchedAt = currentTimeMillis;
            new Thread(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda85
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.m98lambda$refreshTermStats$0$comledaotesterMainActivity(trim);
                }
            }, "term-stats").start();
        } else {
            log("[学期] 手上还没有身份，学期次数先不查（" + str + "）—— 取到身份后会自动补上");
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void refreshUpdTip() {
        TextView textView = this.updTip;
        if (textView != null) {
            textView.setText(cloudTipText());
        }
    }

    private boolean reopenLedao() {
        Intent intent;
        killLedaoApp("冷启动一次，保证它把登录/续期接口发出来");
        try {
            intent = getPackageManager().getLaunchIntentForPackage("com.lptiyu.tanke");
        } catch (Throwable unused) {
            intent = null;
        }
        if (intent == null) {
            log("!! 手机上没找到步道乐跑 —— 请手动打开它");
            return false;
        }
        try {
            intent.addFlags(268435456);
            startActivity(intent);
            return true;
        } catch (Throwable th) {
            log("!! 打开步道乐跑失败：" + String.valueOf(th) + " —— 请手动打开");
            return false;
        }
    }

    private void repaintButtons() {
        for (Button button : this.tinted) {
            Object tag = button.getTag();
            if (tag instanceof String) {
                paintBtn(button, (String) tag);
            }
        }
        paintBtn(this.btnRun, AppPrefs.hex(RUN_ACTIVE ? Q.DANGER : Q.MINT));
    }

    private void repairFacePhoto(final String str) {
        final File faceFile = faceFile(str);
        if (!faceFile.exists() || faceFile.length() == 0) {
            pickFacePhoto(str);
            return;
        }
        final File faceOrigFile = faceOrigFile(str);
        log("🧑 开始修复「" + slotLabel(str) + "」那张…（原图会留一份 " + faceOrigFile.getName() + "，不会丢）");
        new Thread(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda111
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.m99lambda$repairFacePhoto$0$comledaotesterMainActivity(faceFile, faceOrigFile, str);
            }
        }, "face-repair").start();
    }

    private void reportError(final String str, final String str2, final String str3) {
        final MainActivity mainActivity = LIVE != null ? LIVE : this;
        mainActivity.ui.post(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda114
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.lambda$reportError$0(MainActivity.this, str, str2, str3);
            }
        });
    }

    public static void requestStopFromMini() {
        Ledao ledao = RUN_LEDAO;
        if (!RUN_ACTIVE || ledao == null) {
            RunLog.append("[小窗] 收到「停止」，但这一场已经结束了（忽略）");
        } else {
            ledao.stop();
            RunLog.append(">> 用户在右上角小窗里按了两下「停」—— 停止这一场");
        }
    }

    private void restoreFaceSlot(String str) {
        File file = new File(getFilesDir(), str + ".vaultbak");
        File faceFile = faceFile(str);
        try {
            if (!file.exists() || file.length() <= 0) {
                faceFile.delete();
            } else {
                faceFile.delete();
                copyFile(file, faceFile);
            }
            file.delete();
        } catch (Throwable unused) {
        }
    }

    private void restoreProxy() {
        if (this.sysProxyOwned) {
            this.sysProxyOwned = false;
            ContentResolver contentResolver = getContentResolver();
            String string = getSharedPreferences("ledao", 0).getString("old_proxy", "");
            if (string == null || string.isEmpty() || "null".equals(string) || ":0".equals(string) || string.contains(String.valueOf(LocalProxy.PORT))) {
                string = ":0";
            }
            for (int i = 0; i < 3; i++) {
                setProxyRaw(contentResolver, string);
                String readProxy = readProxy();
                if (readProxy == null || !readProxy.contains(String.valueOf(LocalProxy.PORT))) {
                    break;
                }
                try {
                    Thread.sleep(250L);
                } catch (Exception unused) {
                }
            }
            String readProxy2 = readProxy();
            log("[代理] 已恢复系统代理 -> [" + readProxy2 + "]");
            if (readProxy2 == null || !readProxy2.contains(String.valueOf(LocalProxy.PORT))) {
                return;
            }
            log("  ⚠ 恢复失败！请手动关闭：设置 → WLAN → 当前网络 → 代理 → 无");
        }
    }

    private void restoreRunLog() {
        try {
            boolean active = RunLog.active();
            String tail = RunLog.tail(getFilesDir(), 60000);
            if (tail.length() > 0) {
                log("");
                log("══════ 下面是从磁盘捞回来的日志（files/run.log" + (active ? "，这一场还在写" : "，上一次留下的") + "）══════");
                for (String str : tail.split("\n")) {
                    if (str.length() > 0) {
                        logLine(maskSensitive(str), false);
                    }
                }
                log("══════ 磁盘日志到此为止 ══════");
                log("");
            }
            if (active) {
                return;
            }
            RunLog.archive(getFilesDir());
            RunLog.dropPrev(getFilesDir());
        } catch (Throwable unused) {
        }
    }

    /** ★ v5.0.28（3.5）：各家国产 ROM 的保活/自启动手动指引（自动跳转失败时照着点） */
    private String romKeepAliveGuide() {
        String m = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER.toUpperCase(Locale.US);
        String all = "小米 / Redmi / POCO（MIUI / HyperOS）：设置 → 应用设置 → 应用管理 → 助手 → 自启动「开」+ 省电策略「无限制」；最近任务里给助手上锁。\n"
                + "华为 / 荣耀（EMUI / HarmonyOS / MagicOS）：设置 → 应用 → 应用启动管理 → 助手 → 关「自动管理」，手动打开「允许自启动、允许关联启动、允许后台活动」；电池 → 更多电池设置/休眠时保持网络连接。\n"
                + "OPPO / 一加 / realme（ColorOS / OxygenOS）：设置 → 应用 → 应用管理 → 助手 → 耗电管理 → 允许完全后台行为 + 允许自启动；设置 → 电池 → 更多设置 → 睡眠待机优化「关」。\n"
                + "vivo / iQOO（OriginOS / Funtouch）：设置 → 应用与权限 → 应用管理 → 助手 → 权限 → 自启动「开」；电池 → 后台耗电管理 → 允许后台高耗电；i 管家 → 应用管理 → 自启动。\n"
                + "魅族（Flyme）：手机管家 → 权限管理 → 后台管理 → 助手 → 允许后台运行 + 自启动。\n"
                + "三星（One UI）：设置 → 电池与设备维护 → 电池 → 后台使用限制 → 从不休眠的应用 → 加入助手；设置 → 应用 → 助手 → 电池 → 不受限制。\n"
                + "其他机型：设置 → 应用 → 助手 → 电池/省电 → 不限制；再在「自启动 / 后台活动」里全部放行。";
        if (m.contains("XIAOMI") || m.contains("REDMI") || m.contains("POCO")) {
            return "【检测到你用的是小米系】\n" + all + "\n（本机已按 MIUI/HyperOS 路径验证）";
        }
        if (m.contains("HONOR") || m.contains("HUAWEI")) {
            return "【检测到你用的是华为/荣耀系】\n" + all;
        }
        if (m.contains("OPPO") || m.contains("REALME") || m.contains("ONEPLUS")) {
            return "【检测到你用的是 OPPO/一加/realme 系】\n" + all;
        }
        if (m.contains("VIVO") || m.contains("IQOO")) {
            return "【检测到你用的是 vivo/iQOO 系】\n" + all;
        }
        return all;
    }

    private String romPageName() {
        String upperCase = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER.toUpperCase(Locale.US);
        if (upperCase.contains("HONOR")) {
            return "应用启动管理（荣耀：应用 → 应用启动管理）";
        }
        if (upperCase.contains("HUAWEI")) {
            return "应用启动管理（华为：应用 → 应用启动管理）";
        }
        if (upperCase.contains("XIAOMI") || upperCase.contains("REDMI") || upperCase.contains("POCO")) {
            return "自启动管理（小米：应用设置 → 授权管理 → 自启动）";
        }
        if (upperCase.contains("OPPO") || upperCase.contains("REALME") || upperCase.contains("ONEPLUS") || upperCase.contains("ONEPLUS")) {
            return "自启动管理（OPPO/一加：手机管家 → 权限隐私 → 自启动）";
        }
        if (upperCase.contains("VIVO") || upperCase.contains("IQOO")) {
            return "自启动（vivo/iQOO：i 管家 → 应用管理 → 权限管理 → 自启动）";
        }
        if (upperCase.contains("MEIZU")) {
            return "后台管理（魅族：手机管家 → 权限管理 → 后台管理）";
        }
        if (upperCase.contains("SAMSUNG")) {
            return "电池 → 后台使用限制（三星）";
        }
        return null;
    }

    private GradientDrawable round(int i, String str, int i2) {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(i);
        gradientDrawable.setCornerRadius(dp(i2));
        if (str != null) {
            gradientDrawable.setStroke(dp(1), Color.parseColor(str));
        }
        return gradientDrawable;
    }

    private GradientDrawable round(String str, String str2, int i) {
        return round(Color.parseColor(str), str2, i);
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX WARN: Removed duplicated region for block: B:128:0x041a A[Catch: all -> 0x04ba, TRY_ENTER, TryCatch #2 {all -> 0x04ba, blocks: (B:105:0x02d1, B:109:0x0323, B:111:0x035b, B:114:0x0362, B:117:0x037a, B:119:0x03a4, B:120:0x03f3, B:128:0x041a, B:129:0x0466, B:135:0x0477, B:138:0x047f, B:139:0x04b6, B:143:0x0493, B:144:0x04a5, B:146:0x042e, B:149:0x0455, B:154:0x03b6, B:157:0x03c4, B:161:0x0310), top: B:104:0x02d1 }] */
    /* JADX WARN: Removed duplicated region for block: B:137:0x047d A[ADDED_TO_REGION] */
    /* JADX WARN: Removed duplicated region for block: B:143:0x0493 A[Catch: all -> 0x04ba, TryCatch #2 {all -> 0x04ba, blocks: (B:105:0x02d1, B:109:0x0323, B:111:0x035b, B:114:0x0362, B:117:0x037a, B:119:0x03a4, B:120:0x03f3, B:128:0x041a, B:129:0x0466, B:135:0x0477, B:138:0x047f, B:139:0x04b6, B:143:0x0493, B:144:0x04a5, B:146:0x042e, B:149:0x0455, B:154:0x03b6, B:157:0x03c4, B:161:0x0310), top: B:104:0x02d1 }] */
    /* JADX WARN: Removed duplicated region for block: B:144:0x04a5 A[Catch: all -> 0x04ba, TryCatch #2 {all -> 0x04ba, blocks: (B:105:0x02d1, B:109:0x0323, B:111:0x035b, B:114:0x0362, B:117:0x037a, B:119:0x03a4, B:120:0x03f3, B:128:0x041a, B:129:0x0466, B:135:0x0477, B:138:0x047f, B:139:0x04b6, B:143:0x0493, B:144:0x04a5, B:146:0x042e, B:149:0x0455, B:154:0x03b6, B:157:0x03c4, B:161:0x0310), top: B:104:0x02d1 }] */
    /* JADX WARN: Removed duplicated region for block: B:146:0x042e A[Catch: all -> 0x04ba, TryCatch #2 {all -> 0x04ba, blocks: (B:105:0x02d1, B:109:0x0323, B:111:0x035b, B:114:0x0362, B:117:0x037a, B:119:0x03a4, B:120:0x03f3, B:128:0x041a, B:129:0x0466, B:135:0x0477, B:138:0x047f, B:139:0x04b6, B:143:0x0493, B:144:0x04a5, B:146:0x042e, B:149:0x0455, B:154:0x03b6, B:157:0x03c4, B:161:0x0310), top: B:104:0x02d1 }] */
    /* renamed from: runSelfTest, reason: merged with bridge method [inline-methods] */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
    */
    public void m67lambda$handleIntent$1$comledaotesterMainActivity(String str) {
        char c;
        String sb;
        String str2;
        byte[] bArr;
        Ledao.FaceFix faceFix;
        String format = null;
        boolean z = false;
        String str3 = null;
        File file = null;
        if (isFinishing()) {
            return;
        }
        if ("vault".equals(str)) {
            selfTestVault();
            return;
        }
        /* ★ v5.0.22：验证「复制日志不再截断」—— 灌满界面缓冲，再看盘上那份/剪贴板/导出文件对不对得上 */
        if ("copylog".equals(str) || "exportlog".equals(str)) {
            selfTestLog(str);
            return;
        }
        /* ★ v5.0.23：验证「Gitee 不通就换 GitHub」—— 真连一遍 + 故意把坏源排第一 */
        if ("upd".equals(str)) {
            selfTestUpd();
            return;
        }
        /* ★ v5.0.25：自动锁死自检（root / 设备所有者通道：锁 1.5 秒再还原） */
        if ("autolock".equals(str)) {
            selfTestAutoLock();
            return;
        }
        /* ★ v5.0.25：闹钟续期通道自检（给自己发一条 LeaseAlarmReceiver 广播） */
        if ("alarm".equals(str)) {
            sendBroadcast(new Intent(this, (Class<?>) LeaseAlarmReceiver.class));
            log("[自检] 已给 LeaseAlarmReceiver 发一条测试广播");
            return;
        }
        /* ★ v5.0.48：学期回调线程安全自检（复现 2026-12-22 真机 onTermStats 跨线程崩溃）：
           adb shell am start -n com.ledao.univ/.MainActivity --es selftest termstats */
        if ("termstats".equals(str)) {
            log("[自检] onTermStats 跨线程自检开始（在后台线程回调，验证不再抛 CalledFromWrongThreadException）");
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        int g = AppPrefs.sp(MainActivity.this).getInt(AppPrefs.K_TERM_GOAL, -1);
                        int d = AppPrefs.sp(MainActivity.this).getInt(AppPrefs.K_TERM_DONE, -1);
                        MainActivity.this.onTermStats(g, d);
                        log("[自检] onTermStats 跨线程自检通过：后台线程回调没有抛异常，界面已转主线程刷新");
                    } catch (Throwable th) {
                        log("[自检] onTermStats 跨线程自检失败：" + Err.one(th));
                    }
                }
            }, "selftest-termstats").start();
            return;
        }
        if ("background".equals(str)) {
            log("[自检] 后台运行自检开始（只看 ①前台服务 ②日志落盘；唤醒锁/白名单已随息屏功能删除）");
            try {
                if (!SniffGuard.alive) {
                    SniffGuard.start(this);
                }
                SniffGuard.runMode = true;
                SniffGuard.setText(this, "自检：后台运行这一路通了（10 秒）");
                final long currentTimeMillis = System.currentTimeMillis();
                new Thread(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda51
                    @Override // java.lang.Runnable
                    public final void run() {
                        MainActivity.this.m101lambda$runSelfTest$0$comledaotesterMainActivity(currentTimeMillis);
                    }
                }, "selftest-bg").start();
            } catch (Throwable th) {
                log("[自检] 后台这两件事里出错：" + Err.one(th));
            }
            this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda53
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.m102lambda$runSelfTest$1$comledaotesterMainActivity();
                }
            }, 10000L);
            return;
        }
        if ("screenon".equals(str)) {
            log("[自检] 屏幕常亮测试：先锁 12 秒（这段时间屏幕不会自己灭）");
            log("[自检] 锁之前：".concat(keepScreenOn() ? "已锁 ✅（上一场是不是没解？）" : "没锁（正常）"));
            setRunScreenOn(true);
            log("[自检] 锁之后：".concat(keepScreenOn() ? "已锁 ✅ —— 电脑上 dumpsys window | grep mHoldScreenWindow 应能看到本窗口" : "没锁上 ❌ —— 这台机器的 WindowManager 没认"));
            this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda54
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.m103lambda$runSelfTest$2$comledaotesterMainActivity();
                }
            }, 12000L);
            return;
        }
        if ("bgrom".equals(str)) {
            log("[自检] 尝试打开本机自己的「自启动 / 后台运行」页…");
            String openRomBackgroundPage = openRomBackgroundPage();
            log("[自检] 结果：" + (openRomBackgroundPage == null ? "一个都没打开 ❌" : "打开了 → " + openRomBackgroundPage));
            return;
        }
        if ("termdemo".equals(str)) {
            MiniWindow.showIdleDemo(this, 65, 12);
            log("[自检] 演示「未开跑」那一屏：" + MiniWindow.termLine());
            log("[自检] 现在切到桌面（电脑上：am start ... HOME）就能看到带数的那一屏");
            return;
        }
        if ("reroute".equals(str)) {
            log("[自检] 「换路线」连做 3 次 —— 每次的里程与打卡点应该不一样");
            for (int i2 = 1; i2 <= 3; i2++) {
                final int i = i2;
                this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda55
                    @Override // java.lang.Runnable
                    public final void run() {
                        MainActivity.this.m104lambda$runSelfTest$3$comledaotesterMainActivity(i);
                    }
                }, i * 1600);
            }
            return;
        }
        if ("facemid".equals(str)) {
            log("[自检] 中段人脸三步：① 扫脸 → ② 缺口 → ③ 上传照片（演示值，不联网、不上传）");
            onFaceScan(500.0d);
            this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda56
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.m105lambda$runSelfTest$4$comledaotesterMainActivity();
                }
            }, 2500L);
            this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda57
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.m106lambda$runSelfTest$5$comledaotesterMainActivity();
                }
            }, 5000L);
            this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda58
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.m107lambda$runSelfTest$6$comledaotesterMainActivity();
                }
            }, 6500L);
            this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda59
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.m108lambda$runSelfTest$7$comledaotesterMainActivity();
                }
            }, 11000L);
            return;
        }
        if ("miniwin".equals(str)) {
            log("[自检] 迷你小窗（右上角那个）");
            log("[自检] ①" + MiniWindow.statusLine(this));
            log("[自检] ②悬浮窗权限：".concat(MiniWindow.allowed(this) ? "有 ✅" : "没有 ❌（去首页点「📌 迷你小窗」）"));
            MiniWindow.showDemo(this);
            this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda60
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.m109lambda$runSelfTest$8$comledaotesterMainActivity();
                }
            }, 1200L);
            return;
        }
        if ("miniwinmeasure".equals(str) || "miniwinmeasureidle".equals(str)) {
            log("[自检] 小窗排版实测（" + str + "）—— 只量一次真窗口的宽度，不联网、不跑步");
            Iterator<String> it = MiniWindow.measureSelfTest(this, str).iterator();
            while (it.hasNext()) {
                log(it.next());
            }
            log("[自检] 说明：需要 ≤ 可用 就是放得下；出现「★被切掉」就说明那一行字还得改短。");
            return;
        }
        if ("miniwinleave".equals(str)) {
            MiniWindow.demoMode = true;
            log("[自检] 现在把助手切到后台（电脑上：am start ... HOME）——右上角应该自动出现小窗；它一出现，就说明「切走自动缩窗」这条路是通的。");
            log("[自检] ①" + MiniWindow.statusLine(this));
            return;
        }
        if ("pay".equals(str)) {
            log("[自检] 收款码（侧边栏「💬 开发者留言」最下面 230dp + 留言弹窗末尾 150dp）");
            log("[自检] ①那句话：开发不易，可赏一两块回回本");
            try {
                InputStream open = getAssets().open(DevNote.TIP_QR);
                Bitmap decodeStream = BitmapFactory.decodeStream(open);
                open.close();
                log("[自检] ②图片 assets/pay_qr.png：" + (decodeStream == null ? "解码失败 ❌" : "解码成功 ✅ " + decodeStream.getWidth() + "×" + decodeStream.getHeight()));
            } catch (Throwable th2) {
                log("[自检] ②图片读取失败 ❌ " + Err.one(th2));
            }
            log("[自检] ③侧边栏：点 ☰ 滑到最下面，那句话 + 那张图就是它；不扫完全不影响功能");
            return;
        }
        if ("devnote".equals(str)) {
            DevNote.show(this, null);
            log("[自检] 开发者留言弹窗（看那颗可复制的 QQ 键）");
            return;
        }
        if ("illegal".equals(str)) {
            /* ★ v5.0.21：用户 2026-11-30 反馈的多校区学校跑完就撞这句（status=0 / 非法请求4）。
               留个自检口，以后改文案能一条命令看见效果。 */
            String[] il = Err.advise("未成单: {\"status\":0,\"info\":\"非法请求4\"}");
            Alerts.error(this, il[0], il[1], il[2], new MainActivity$$ExternalSyntheticLambda27(this));
            log("[自检] 已弹出「非法请求」三段式弹窗：" + il[0]);
            return;
        }
        if ("announce".equals(str)) {
            Announce.showForTest(this);
            log("[自检] 公告已弹出（预览服务端那条，秒数按服务端给的来；关掉不会重复弹）");
            return;
        }
        if (!"face".equals(str)) {
            if (!"bg".equals(str) && !"bgclear".equals(str)) {
                if ("flash".equals(str)) {
                    Alerts.flash(this.rootFrame, "✅ 人脸识别通过\n正在开始跑步…", false);
                    log("[自检] 渐显小卡片已弹出（停留 1.6 秒后自动淡出）");
                    return;
                }
                if (!"notify".equals(str)) {
                    String[] advise = Err.advise("未成单: {\"status\":59,\"info\":\"人脸照片验证不合格\"}");
                    Alerts.error(this, advise[0], advise[1], advise[2], new MainActivity$$ExternalSyntheticLambda27(this));
                    log("[自检] 已弹出「出错」三段式弹窗：" + advise[0]);
                    return;
                }
                String[] advise2 = Err.advise("未成单: {\"status\":100,\"info\":\"上传数据失败\"}");
                Alerts.setForeground(false);
                log("[自检] isForeground=" + Alerts.isForeground() + "（必须是 false 才会发通知）");
                Alerts.error(this, advise2[0], advise2[1], advise2[2], new MainActivity$$ExternalSyntheticLambda27(this));
                Alerts.setForeground(true);
                log("[自检] 已按「后台」那条路发出通知：" + advise2[0]);
                log("[自检] 3 秒后再模拟一次「用户点通知回来」的补弹 …");
                this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda52
                    @Override // java.lang.Runnable
                    public final void run() {
                        MainActivity.this.m110lambda$runSelfTest$9$comledaotesterMainActivity();
                    }
                }, MiniWindow.STOP_ARM_MS);
                return;
            }
            String bgImage = AppPrefs.bgImage(this);
            if ("bgclear".equals(str)) {
                AppPrefs.sp(this).edit().putString(AppPrefs.K_BGIMG, "").apply();
                applyTheme();
                log("[自检] 已清除背景图，恢复纯色主题（当前 th_bgimg=\"" + AppPrefs.bgImage(this) + "\"）");
                return;
            }
            try {
                File file2 = new File(getFilesDir(), "bgtest.png");
                Bitmap createBitmap = Bitmap.createBitmap(180, 360, Bitmap.Config.ARGB_8888);
                for (int i2 = 0; i2 < 360; i2++) {
                    for (int i3 = 0; i3 < 180; i3++) {
                        createBitmap.setPixel(i3, i2, ((i3 / 24) + (i2 / 24)) % 2 == 0 ? -14671840 : -13312);
                    }
                }
                FileOutputStream fileOutputStream = new FileOutputStream(file2);
                createBitmap.compress(Bitmap.CompressFormat.PNG, 100, fileOutputStream);
                fileOutputStream.close();
                createBitmap.recycle();
                AppPrefs.sp(this).edit().putString(AppPrefs.K_BGIMG, file2.getAbsolutePath()).apply();
                applyTheme();
                log("[自检] 已铺上测试背景图 " + file2.getAbsolutePath() + "（180×360 棋盘）—— 按钮和卡片现在应该是半透明的");
                if (bgImage.length() <= 0) {
                    bgImage = "(无)";
                }
                log("[自检] 原来的背景图是：" + bgImage);
                return;
            } catch (Throwable th3) {
                log("[自检] 铺背景图失败：" + Err.one(th3));
                return;
            }
        }
        String[] strArr = {SLOT_PRE, SLOT_MID};
        int i4 = 0;
        for (int i5 = 2; i4 < i5; i5 = 2) {
            String str4 = strArr[i4];
            String str5 = "[自检] 「" + slotLabel(str4) + "」那张：";
            File faceFile = faceFile(str4);
            if (!faceFile.exists() || faceFile.length() == 0) {
                log(str5 + "还没设置（" + faceFile.getAbsolutePath() + " 不存在）");
            } else {
                try {
                    int length = (int) faceFile.length();
                    byte[] bArr2 = new byte[length];
                    DataInputStream dataInputStream = new DataInputStream(new FileInputStream(faceFile));
                    dataInputStream.readFully(bArr2);
                    dataInputStream.close();
                    String jpegDiag = Ledao.jpegDiag(bArr2);
                    Locale locale = Locale.US;
                    String str6 = str5 + "①结构 %s（%d 字节，EOI 在 %d，尾巴 %d 字节）";
                    String str7 = "通过 ✅";
                    if (jpegDiag.length() == 0) {
                        sb = "通过 ✅";
                        c = 0;
                    } else {
                        StringBuilder sb2 = new StringBuilder();
                        c = 0;
                        sb2.append("没过 ❌ ");
                        sb2.append(jpegDiag);
                        sb = sb2.toString();
                    }
                    Integer valueOf = Integer.valueOf(length);
                    Integer valueOf2 = Integer.valueOf(Ledao.jpegEoi(bArr2));
                    Integer valueOf3 = Integer.valueOf(Ledao.jpegTailBytes(bArr2));
                    Object[] objArr = new Object[4];
                    objArr[c] = sb;
                    objArr[1] = valueOf;
                    objArr[2] = valueOf2;
                    objArr[3] = valueOf3;
                    log(String.format(locale, str6, objArr));
                    BitmapFactory.Options options = new BitmapFactory.Options();
                    options.inJustDecodeBounds = true;
                    BitmapFactory.decodeByteArray(bArr2, 0, length, options);
                    boolean z2 = options.outWidth > 0 && options.outHeight > 0;
                    Locale locale2 = Locale.US;
                    String str8 = str5 + "②本机解码器 %s（%dx%d）";
                    if (!z2) {
                        str7 = "没过 ❌ 报不出宽高";
                    }
                    log(String.format(locale2, str8, str7, Integer.valueOf(options.outWidth), Integer.valueOf(options.outHeight)));
                    Ledao.FaceFix faceJpegFix = Ledao.faceJpegFix(bArr2);
                    if (faceJpegFix == null) {
                        str2 = str5 + "③本地小修 不需要（结构上没毛病）";
                    } else {
                        str2 = str5 + "③本地小修 能修 ✅ —— " + faceJpegFix.note + "（" + length + " → " + faceJpegFix.bytes.length + " 字节" + (faceJpegFix.lossy ? "，有损" : "，无损") + "）";
                    }
                    log(str2);
                    try {
                        file = new File(getFilesDir(), Ledao.faceOkName(str4));
                    } catch (Throwable unused) {
                    }
                    if (file.exists() && file.length() > 0) {
                        bArr = readFileBytes(file);
                        if (bArr != null) {
                            format = str5 + "④备用照片 还没有（得先有一场核验通过才会有）";
                            faceFix = faceJpegFix;
                        } else {
                            faceFix = faceJpegFix;
                            format = String.format(Locale.US, str5 + "④备用照片 有（%d 字节，结构%s）", Integer.valueOf(bArr.length), Ledao.jpegDiag(bArr).length() == 0 ? "完整 ✅" : "也不完整 ❌");
                        }
                        log(format);
                        if (jpegDiag.length() != 0 && faceFix == null && bArr == null) {
                            z = false;
                            if (jpegDiag.length() != 0 && z2) {
                                str3 = str5 + "结论：这一道关会放行";
                            } else if (z) {
                                str3 = str5 + "结论：会被拦下（和真跑时的判断一致）";
                            } else {
                                str3 = str5 + "结论：这张本身有毛病，但本地能修（或能拿备用那张顶上）——核验会照发，让服务端给结论";
                            }
                            log(str3);
                        }
                        z = true;
                        if (jpegDiag.length() != 0) {
                        }
                        if (z) {
                        }
                        log(str3);
                    }
                    bArr = null;
                    if (bArr != null) {
                    }
                    log(format);
                    if (jpegDiag.length() != 0) {
                        z = false;
                        if (jpegDiag.length() != 0) {
                        }
                        if (z) {
                        }
                        log(str3);
                    }
                    z = true;
                    if (jpegDiag.length() != 0) {
                    }
                    if (z) {
                    }
                    log(str3);
                } catch (Throwable th4) {
                    log(str5 + "读失败：" + Err.one(th4));
                }
            }
            i4++;
        }
        File faceFile2 = faceFile(SLOT_PRE);
        File faceFile3 = faceFile(SLOT_MID);
        if (!faceFile2.exists() || faceFile2.length() <= 0 || !faceFile3.exists() || faceFile3.length() <= 0) {
            log("[自检] 两张的关系：还差一张没设（开跑前会提示缺哪张）");
        } else {
            log("[自检] 两张的关系：".concat(sameFaceImage(faceFile2, faceFile3) ? "⚠ 是同一张照片 —— 开跑会被拦下（必须换掉其中一张）❌" : "不一样 ✅（这一条满足开跑条件）"));
        }
    }

    private static boolean sameFaceImage(File file, File file2) {
        return FaceVault.sameImage(file, file2);
    }

    private void saveOldProxy(String str) {
        SharedPreferences.Editor edit = getSharedPreferences("ledao", 0).edit();
        if (str == null) {
            str = "";
        }
        edit.putString("old_proxy", str).apply();
    }

    private TextView section(String str) {
        TextView label = UiKit.label(this, "✦ " + str, 13.5f);
        label.setTextColor(Mbe.TEAL_DARK);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setPadding(0, dp(14), 0, dp(6));
        return label;
    }

    /**
     * ★ v5.0.22 自检：日志复制 / 导出到底完不完整。
     *
     * 做法：先往「盘上那份」和「界面缓冲」各灌 1800 行（约 23 万字，一定超过界面 20 万的上限），
     * 然后逐项对账 —— 盘上多少字、界面裁掉多少行、剪贴板真进去多少字、导出文件里到底有多少字。
     *
     *   adb shell am start -n com.ledao.univ/.MainActivity --es selftest copylog
     *   adb shell am start -n com.ledao.univ/.MainActivity --es selftest exportlog
     */
    private void selfTestLog(String str) {
        log("[自检] 日志完整度自检开始（场景 " + str + "）—— 灌 2600 行把界面缓冲撑过上限");
        String str2 = " · 0123456789abcdefghijklmnopqrstuvwxyz · 这一行只是把日志撑到界面缓冲的上限以上，好验证「复制」到底完不完整";
        for (int i = 1; i <= 2600; i++) {
            String format = String.format(Locale.US, "[自检] 压测行 %04d/2600", Integer.valueOf(i)) + str2;
            LogStore.append(format);
            this.logBuf.append(format).append('\n');
            trimShow();
        }
        refreshShow();
        String fullLogText = fullLogText();
        log("[自检] ① 界面缓冲 " + this.logBuf.length() + " 字，已滚走 " + this.logTrimmed + " 行（以前复制就只拿到这一段）");
        log("[自检] ② 盘上完整 " + fullLogText.length() + " 字 = files/log_full.log（当前 " + LogStore.written()
                + " 字节，更早滚掉的 " + LogStore.lost() + " 字节）" + (LogStore.error().length() > 0 ? " ⚠ " + LogStore.error() : " ✅"));
        log("[自检] ③ 盘上比界面多 " + (fullLogText.length() - this.logBuf.length()) + " 字 —— 这截就是以前复制时丢掉的");
        log("[自检] ④ 第一行「压测行 0001/2600」：盘上 " + (fullLogText.contains("压测行 0001/2600") ? "有 ✅" : "没有 ❌")
                + " / 界面 " + (this.logBuf.indexOf("压测行 0001/2600") >= 0 ? "还有" : "已经被显示上限裁掉了（正常）"));
        String showText = this.tvLog == null ? "" : this.tvLog.getText().toString();
        log("[自检] ④b 界面顶上那句提示：" + (showText.startsWith("…（界面这块只留最近")
                ? "有 ✅ " + showText.substring(0, Math.min(46, showText.length())) + "…" : "没有 ❌"));
        int length = fullLogText.length();
        copyLog();
        int clipLen = clipLen((ClipboardManager) getSystemService("clipboard"));
        String clipText = clipText((ClipboardManager) getSystemService("clipboard"));
        int min = Math.min(length, CLIP_MAX);
        log("[自检] ⑤ 剪贴板回读 " + clipLen + " 字；期望 ≈ " + min + " 字 → "
                + (clipLen < 0 ? "读不回来（部分 ROM 不让读自己的剪贴板，看上一行 [复制日志] 的报数）"
                        : (Math.abs(clipLen - min) < 4096 ? "一致 ✅ 复制到底了" : "对不上 ❌")));
        if (clipText.length() > 0) {
            boolean z = clipText.contains("压测行 0001/2600");
            boolean z2 = clipText.contains("压测行 2600/2600");
            boolean z3 = clipText.contains("【步道乐跑助手");
            log("[自检] ⑥ 剪贴板里：表头 " + (z3 ? "有 ✅" : "没有 ❌") + " / 最早那行 " + (z ? "有 ✅" : "没有 ❌")
                    + " / 最新那行 " + (z2 ? "有 ✅" : "没有 ❌") + "（两头都在 —— 这就是「不再截断」的样子）");
        }
        if (!"exportlog".equals(str)) {
            log("[自检] 日志完整度自检结束（想看导出文件再过一遍：--es selftest exportlog）");
            return;
        }
        try {
            File exportLogFile = exportLogFile();
            String readText = readText(exportLogFile);
            log("[自检] ⑦ 导出文件 " + exportLogFile.getName() + " · " + exportLogFile.length() + " 字节 · 实读 "
                    + readText.length() + " 字 → " + exportLogFile.getAbsolutePath());
            log("[自检] ⑧ 文件里对得上盘上那份 → " + (readText.length() >= length ? "一致 ✅ 一个字没丢" : "少了 "
                    + (length - readText.length()) + " 字 ❌")
                    + "；第一行在文件里 " + (readText.contains("压测行 0001/2600") ? "有 ✅" : "没有 ❌"));
            exportLog();
        } catch (Throwable th) {
            log("[自检] 导出失败 ❌ " + Err.one(th));
        }
    }

    private static String readText(File file) {
        StringBuilder sb = new StringBuilder(8192);
        try {
            FileInputStream fileInputStream = new FileInputStream(file);
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream(16384);
            byte[] bArr = new byte[16384];
            while (true) {
                int read = fileInputStream.read(bArr);
                if (read <= 0) {
                    break;
                }
                byteArrayOutputStream.write(bArr, 0, read);
            }
            fileInputStream.close();
            sb.append(new String(byteArrayOutputStream.toByteArray(), "UTF-8"));
        } catch (Throwable unused) {
        }
        return sb.toString();
    }

    /**
     * ★ v5.0.23 自检：更新源「一个不通就换下一个」是不是真的这么走。
     * 四步：① 声明顺序 ② 按健康重排后的顺序 ③ 真连一遍看谁通 ④ 故意把坏源排第一，看是不是立刻换到通的那个。
     *
     *   adb shell am start -n com.ledao.univ/.MainActivity --es selftest upd
     */
    private void selfTestUpd() {
        final String good = Cloud.sp(this).getString(Cloud.K_GOOD, "");
        log("[自检] 更新源自检开始（Gitee + GitHub 都在源里，一个不通立刻换下一个）");
        log("[自检] ① 声明顺序：" + Cloud.dumpManifest());
        log("[自检] ② 本次先走的顺序（上次拉通的是 " + (good.length() == 0 ? "还没记下" : Cloud.host(good)) + "）："
                + joinHosts(Cloud.orderBy(good)));
        /* ⑦ 健康记忆：写进 SP 再读回来，看顺序是不是跟着变（测完还原，不留副作用） */
        try {
            Cloud.sp(this).edit().putString(Cloud.K_GOOD, Cloud.MANIFEST[0]).apply();
            log("[自检] ⑦ 记忆=Gitee 时先走：" + joinHosts(Cloud.orderBy(Cloud.sp(this).getString(Cloud.K_GOOD, ""))));
            Cloud.sp(this).edit().putString(Cloud.K_GOOD, Cloud.MANIFEST[1]).apply();
            log("[自检] ⑦ 记忆=GitHub 时先走：" + joinHosts(Cloud.orderBy(Cloud.sp(this).getString(Cloud.K_GOOD, ""))));
            Cloud.sp(this).edit().putString(Cloud.K_GOOD, good).apply();
            log("[自检] ⑦ 已还原成 " + (good.length() == 0 ? "（原来没记）" : Cloud.host(good)));
        } catch (Throwable th) {
            log("[自检] ⑦ 记忆读写出错 ❌ " + Err.one(th));
        }
        new Thread(new Runnable() { // from class: com.ledao.univ.MainActivity.4
            @Override
            public void run() {
                try {
                    String[] strArr = new String[1];
                    StringBuilder sb = new StringBuilder();
                    long currentTimeMillis = System.currentTimeMillis();
                    Cloud.M fetchFirst = Cloud.fetchFirst(Cloud.orderBy(good), sb, strArr);
                    log("[自检] ③ 真连一遍：" + sb.toString().trim() + " → "
                            + (fetchFirst == null ? "全不通 ❌" : "命中 " + Cloud.host(strArr[0]) + " · v" + fetchFirst.name)
                            + "，用时 " + (System.currentTimeMillis() - currentTimeMillis) + " ms");
                    String[] strArr2 = {"https://127.0.0.1:9/update.json", Cloud.MANIFEST[1]};
                    StringBuilder sb2 = new StringBuilder();
                    String[] strArr3 = new String[1];
                    long currentTimeMillis2 = System.currentTimeMillis();
                    Cloud.M fetchFirst2 = Cloud.fetchFirst(strArr2, sb2, strArr3);
                    log("[自检] ④ 坏源排第一 + GitHub 垫后：" + sb2.toString().trim() + " → "
                            + (fetchFirst2 == null ? "两个都不通（这台手机连不上 GitHub 属正常，机制本身见 ⑤）" : "已换到 " + Cloud.host(strArr3[0]) + " 并拉到 v" + fetchFirst2.name + " ✅")
                            + "，用时 " + (System.currentTimeMillis() - currentTimeMillis2) + " ms");
                    /* ⑤ 回环演练：把电脑上的 update.json 用 adb reverse 映到 127.0.0.1:8099，
                       第一个源故意指死端口 —— 这段只要换源逻辑对就必然成功，跟外网封不封无关。
                       adb reverse tcp:8099 tcp:8099；电脑上 python -m http.server 8099 */
                    String[] strArr4 = {"http://127.0.0.1:9/update.json", "http://127.0.0.1:8099/update.json"};
                    StringBuilder sb3 = new StringBuilder();
                    String[] strArr5 = new String[1];
                    long currentTimeMillis3 = System.currentTimeMillis();
                    Cloud.M fetchFirst3 = Cloud.fetchFirst(strArr4, sb3, strArr5);
                    log("[自检] ⑤ 回环演练（死端口 → 本机 8099）：" + sb3.toString().trim() + " → "
                            + (fetchFirst3 == null ? "没换过去 ❌（先确认 adb reverse 和电脑上的 http.server 在跑）"
                                    : "已换到第 2 个源并拉到 v" + fetchFirst3.name + " ✅ 逐字段：" + fetchFirst3.ver + "/" + fetchFirst3.size + "B")
                            + "，用时 " + (System.currentTimeMillis() - currentTimeMillis3) + " ms");
                    Cloud.M mRank = fetchFirst != null ? fetchFirst : fetchFirst3;
                    if (mRank != null && !mRank.urls.isEmpty()) {
                        String str4 = Cloud.host(strArr[0] != null ? strArr[0] : (strArr5[0] != null ? strArr5[0] : ""));
                        log("[自检] ⑥ 清单里 " + mRank.urls.size() + " 条下载源：" + joinHosts(mRank.urls.toArray(new String[0])));
                        log("[自检] ⑥a 清单从「" + (str4.length() == 0 ? "?" : str4) + "」拉通时，下载先走："
                                + joinHosts(Cloud.rank(mRank.urls, str4).toArray(new String[0])));
                        log("[自检] ⑥b 换成从「cdn.jsdelivr.net」拉通时，下载先走："
                                + joinHosts(Cloud.rank(mRank.urls, "cdn.jsdelivr.net").toArray(new String[0])));
                    }
                    log("[自检] 更新源自检结束");
                } catch (Throwable th) {
                    log("[自检] 更新源自检出错 ❌ " + Err.one(th));
                }
            }
        }, "selftest-upd").start();
    }

    private static String joinHosts(String[] strArr) {
        StringBuilder sb = new StringBuilder();
        if (strArr == null) {
            return "";
        }
        for (String str : strArr) {
            if (str == null) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(" → ");
            }
            sb.append(Cloud.host(str));
        }
        return sb.toString();
    }

    private void selfTestVault() {
        String str;
        String str2;
        String str3;
        String str4;
        String str5;
        log("[自检] ① 人脸留存 / 起跑查重 —— 全在本地，不联网、不跑步、不碰账号");
        long currentTimeMillis = System.currentTimeMillis();
        File file = new File(getFilesDir(), "vaulttest_a.jpg");
        File file2 = new File(getFilesDir(), "vaulttest_c.jpg");
        try {
            writeTestJpeg(file, -13408564, 0);
            writeTestJpeg(file2, -3394714, 3);
            int count = FaceVault.count(getFilesDir(), currentTimeMillis);
            File put = FaceVault.put(getFilesDir(), file, SLOT_PRE, currentTimeMillis);
            String str6 = "";
            if (put == null) {
                str = "";
            } else {
                str = "";
                str6 = put.getName();
            }
            this.vaultTestEntryName = str6;
            if (put != null) {
                String name = put.getName();
                str2 = SLOT_MID;
                str3 = "✅ files/face_vault/" + name;
            } else {
                str2 = SLOT_MID;
                str3 = "❌ 没写进去";
            }
            log("[自检] ② 留存写入：" + str3);
            File findSame = FaceVault.findSame(getFilesDir(), file, currentTimeMillis);
            if (findSame != null) {
                str4 = "✅ 命中（" + FaceVault.when(findSame) + " 那一场、" + FaceVault.slotOf(findSame) + "）";
            } else {
                str4 = "❌ 没命中 —— 查重等于没做";
            }
            log("[自检] ③ 同一张再查重：" + str4);
            File findSame2 = FaceVault.findSame(getFilesDir(), file2, currentTimeMillis);
            if (findSame2 == null) {
                str5 = "✅ 不重复（没误杀）";
            } else {
                str5 = "❌ 被误判成重复：" + findSame2.getName();
            }
            log("[自检] ④ 换一张完全不同的查重：" + str5);
            log("[自检] ⑤ 库里现在 " + FaceVault.count(getFilesDir(), currentTimeMillis) + " 张（自检前 " + count + " 张）；窗口 = 最近 10 天，目录 files/face_vault");
            backupFaceSlot(SLOT_PRE);
            String str7 = str2;
            backupFaceSlot(str7);
            copyFile(file, faceFile(SLOT_PRE));
            copyFile(file2, faceFile(str7));
            updateFaceBtns();
            String str8 = this.identCache;
            if (str8 != null && str8.trim().length() != 0) {
                this.vaultTestIdentBackup = this.identCache;
                log("[自检] ⑥ 两张自检图已放进「跑前 / 跑中」（你原来的照片已备份，收尾放回去）—— 1.5 秒后自动点一次「开始跑步」：跑前那张就在留存库里，预期被查重拦下、弹「您的照片在最近存在重复上传，请重新上传照片」");
                this.ui.postDelayed(new MainActivity$$ExternalSyntheticLambda24(this), 1500L);
                this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda25
                    @Override // java.lang.Runnable
                    public final void run() {
                        MainActivity.this.selfTestVaultCleanup();
                    }
                }, 11000L);
            }
            this.vaultTestIdentBackup = str;
            this.identCache = "uid=selftest&token=selftest";
            log("[自检] （身份原本是空的 —— 临时塞个假身份，收尾会清掉）");
            log("[自检] ⑥ 两张自检图已放进「跑前 / 跑中」（你原来的照片已备份，收尾放回去）—— 1.5 秒后自动点一次「开始跑步」：跑前那张就在留存库里，预期被查重拦下、弹「您的照片在最近存在重复上传，请重新上传照片」");
            this.ui.postDelayed(new MainActivity$$ExternalSyntheticLambda24(this), 1500L);
            this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda25
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.selfTestVaultCleanup();
                }
            }, 11000L);
        } catch (Throwable th) {
            log("[自检] 留存 / 查重自检出错：" + Err.one(th));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void selfTestVaultCleanup() {
        String str;
        try {
            if (this.vaultTestEntryName.length() > 0) {
                File file = new File(new File(getFilesDir(), FaceVault.DIR), this.vaultTestEntryName);
                if (file.exists() && !file.delete()) {
                    str = "❌ 没删掉";
                    log("[自检] ⑦ 清掉自检写进留存库的那张：".concat(str));
                    this.vaultTestEntryName = "";
                }
                str = "✅";
                log("[自检] ⑦ 清掉自检写进留存库的那张：".concat(str));
                this.vaultTestEntryName = "";
            }
            restoreFaceSlot(SLOT_PRE);
            restoreFaceSlot(SLOT_MID);
            new File(getFilesDir(), "vaulttest_a.jpg").delete();
            new File(getFilesDir(), "vaulttest_c.jpg").delete();
            try {
                if (this.vaultTestIdentBackup.length() == 0) {
                    this.identCache = "";
                    AppPrefs.sp(this).edit().remove("ident").apply();
                } else {
                    this.identCache = this.vaultTestIdentBackup;
                    AppPrefs.sp(this).edit().putString("ident", this.vaultTestIdentBackup).apply();
                }
                refreshIdentBox();
            } catch (Throwable unused) {
            }
            this.vaultTestIdentBackup = "";
            updateFaceBtns();
            log("[自检] ⑧ 收尾完成：两个槽的照片 / 身份都已还原，留存库现在 " + FaceVault.count(getFilesDir(), System.currentTimeMillis()) + " 张");
        } catch (Throwable th) {
            log("[自检] 收尾出错：" + Err.one(th));
        }
    }

    private void setIdentField(String str, String str2) {
        TreeMap<String, String> treeMap = new TreeMap<String, String>();
        String str3 = this.identCache;
        for (String str4 : (str3 == null ? "" : str3.trim()).split("[&\\n]")) {
            int indexOf = str4.indexOf(61);
            if (indexOf > 0) {
                treeMap.put(str4.substring(0, indexOf).trim(), str4.substring(indexOf + 1).trim());
            }
        }
        treeMap.put(str, str2);
        StringBuilder sb = new StringBuilder();
        for (String str5 : treeMap.keySet()) {
            if (sb.length() > 0) {
                sb.append('&');
            }
            sb.append(str5);
            sb.append('=');
            sb.append((String) treeMap.get(str5));
        }
        String sb2 = sb.toString();
        this.identCache = sb2;
        getSharedPreferences("ledao", 0).edit().putString("ident", sb2).apply();
        if (this.ledao != null) {
            this.ledao.ident().put(str, str2);
        }
        refreshIdentBox();
    }

    private boolean setProxy(boolean z) {
        try {
            Settings.Global.putString(getContentResolver(), "http_proxy", z ? "127.0.0.1:8899" : ":0");
            return true;
        } catch (Throwable unused) {
            return false;
        }
    }

    private void setProxyRaw(ContentResolver contentResolver, String str) {
        try {
            Settings.Global.putString(contentResolver, "http_proxy", str);
        } catch (Throwable unused) {
        }
    }

    private void setRunBtn(boolean z) {
        if (z) {
            this.btnRun.setText("停止跑步");
            paintBtn(this.btnRun, AppPrefs.hex(Q.DANGER));
        } else {
            this.btnRun.setText("开始跑步");
            paintBtn(this.btnRun, AppPrefs.hex(Q.MINT));
            Alerts.hideBeacon(this.rootFrame, "face", 0L);
            MiniWindow.noteFace("");
        }
        this.btnRun.setEnabled(true);
    }

    private void setRunScreenOn(boolean z) {
        try {
            if (z) {
                getWindow().addFlags(128);
            } else {
                getWindow().clearFlags(128);
            }
        } catch (Throwable th) {
            log("⚠ 屏幕常亮没设上（不影响跑步）：" + Err.one(th));
        }
    }

    private void setStatus(final String str) {
        this.ui.post(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda61
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.m111lambda$setStatus$0$comledaotesterMainActivity(str);
            }
        });
    }

    private void showDupFaceDialog(final String str, String str2, int i) {
        try {
            AlertDialog create = new AlertDialog.Builder(this).setTitle("🧑 照片重复了").setMessage("您的照片在最近存在重复上传，请重新上传照片\n\n撞上的是「" + slotNameOf(str) + "」这张：留存库里 " + str2 + " 那一场留的就是同一张照片（最近 10 天一共留了 " + i + " 张，所有刷脸槽都算）。\n\n同一张脸照连着几场反复出现，人工审查最先看出来的就是这里 ——所以这一场直接没开跑，也没往服务端传任何东西。\n\n点「去人脸页换一张」换一张最近没用过的（同一张图另存 / 微信转过一手也算同一张），再点「▶ 开始跑步」。").setPositiveButton("去人脸页换一张", new DialogInterface.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda86
                @Override // android.content.DialogInterface.OnClickListener
                public final void onClick(DialogInterface dialogInterface, int i2) {
                    MainActivity.this.m112lambda$showDupFaceDialog$0$comledaotesterMainActivity(str, dialogInterface, i2);
                }
            }).setNegativeButton("知道了", (DialogInterface.OnClickListener) null).create();
            create.show();
            Q.style(this, create);
        } catch (Throwable th) {
            logFail("弹「照片重复」提示", th);
        }
        Toast.makeText(this, "照片重复了，请重新上传照片", 1).show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* renamed from: showSameFaceDialog, reason: merged with bridge method [inline-methods] */
    public void m73lambda$installFacePhoto$2$comledaotesterMainActivity(final String str) {
        String str2 = SLOT_MID;
        if (SLOT_MID.equals(str)) {
            str2 = SLOT_PRE;
        }
        try {
            AlertDialog create = new AlertDialog.Builder(this).setTitle("🧑 两张人脸照片一样了").setMessage("你选的这张，和「" + slotLabel(str2) + "」那张是同一张照片。\n\n跑前和跑中必须是两张不同的照片：真机这两次核验隔着几百米、十几分钟，两次拍到一模一样的一帧是不可能的 —— 人工审查最先看的就是这个，被看出来的话这一场可能白跑。\n\n换一张不一样的照片（同一张图另存 / 重发过也算同一张）。").setPositiveButton("重新选一张", new DialogInterface.OnClickListener() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda47
                @Override // android.content.DialogInterface.OnClickListener
                public final void onClick(DialogInterface dialogInterface, int i) {
                    MainActivity.this.m113lambda$showSameFaceDialog$0$comledaotesterMainActivity(str, dialogInterface, i);
                }
            }).setNegativeButton("知道了", (DialogInterface.OnClickListener) null).create();
            create.show();
            Q.style(this, create);
        } catch (Throwable th) {
            logFail("弹「两张一样」提示", th);
        }
        Toast.makeText(this, "两张一样，请换一张不一样的", 1).show();
    }

    private static String slotLabel(String str) {
        return SLOT_MID.equals(str) ? "跑中" : "跑前";
    }

    /** FaceSlots 槽位 key → 界面名（pre / mid1..midN / post） */
    private static String slotNameOf(String key) {
        if (key == null) return "人脸";
        if ("pre".equals(key)) return "跑前";
        if ("post".equals(key)) return "跑后";
        if (key.startsWith("mid")) {
            String t = key.substring(3);
            return t.length() > 0 ? ("跑中·第" + t + "次") : "跑中";
        }
        return key;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void sniffTick() {
        boolean containsKey;
        if (LocalProxy.listening()) {
            if (this.sniffHits == 0) {
                int i = this.sniffRound;
                if (i >= 2) {
                    /* 一条都没抓到 = 步道乐跑那边根本没有发请求，或者发了也不带身份。
                       最常见的就是它自己掉登录（停在「加载中…」/弹「服务器开了点小差」），
                       这时候代理再对也没用 —— 得先在它里面登录一次。 */
                    log("❌ 两轮下来一条身份请求都没有 —— 不是抓包坏了，是步道乐跑自己没登录：");
                    log("   它现在要么停在「加载中…」，要么弹「服务器开了点小差」= 它的令牌已经失效（102 被下线）。");
                    log("   做法：打开步道乐跑 → 按它提示重新登录（手机号 + 验证码）→ 进到首页 → 回来点「📲 提取令牌」。");
                    log("   登录成功那一刻，新令牌会从登录接口的回包里被抓到，不用你手动填。");
                    setStatus("❌ 没抓到：步道乐跑自己掉登录了 —— 先在它里面重新登录，再回来提取令牌");
                    stopSniff("一直没抓到身份请求");
                    return;
                }
                int i2 = i + 1;
                this.sniffRound = i2;
                log("⏱ 一轮停留结束还是 0 条 —— 开屏广告大概把首屏接口挡在后面了，冷启动一次步道乐跑（第 " + i2 + " 次重试）");
                setStatus("⏳ 抓包中 · 0 条，正在第 " + this.sniffRound + " 次重开步道乐跑…");
                reopenLedao();
                this.ui.postDelayed(new MainActivity$$ExternalSyntheticLambda23(this), 24000L);
                return;
            }
            synchronized (this.sniffKv) {
                containsKey = this.sniffKv.containsKey("refresh_token");
            }
            if (containsKey) {
                return;
            }
            if (this.sniffFirstHitMs == 0) {
                this.sniffFirstHitMs = System.currentTimeMillis();
            }
            long currentTimeMillis = System.currentTimeMillis() - this.sniffFirstHitMs;
            if (currentTimeMillis >= 20000) {
                log("⏱ 抓到 uid+token 已经 " + (currentTimeMillis / 1000) + " 秒，续期令牌没来（日常冷启动本来就不下发）—— 先用它收工，这一轮只能跑一次。");
                log("   手上这份：" + Ledao.identChecklist(this.identCache));
                onIdentityReady("只拿到 uid+token（没有续期令牌）");
                return;
            }
            LocalProxy current = LocalProxy.current();
            log("⏳ 代理活着：已见 " + this.sniffHits + " 条身份请求 / 通道总计 " + (current == null ? 0 : current.getHits()) + " 条，继续等续期令牌…");
            this.ui.postDelayed(new MainActivity$$ExternalSyntheticLambda23(this), 5000L);
        }
    }

    private boolean startProxyCore() {
        try {
            this.proxy = LocalProxy.acquire(this, LocalProxy.PORT, mkSink());
            SniffGuard.start(this);
            updateSniffBtn();
            setStatus("⏳ 抓包中 —— 等步道乐跑的请求");
            log("   代理就绪：127.0.0.1:8899");
            armSniffWatchdog();
            return true;
        } catch (Throwable th) {
            log("!! 本地代理启动失败：" + th.getMessage());
            log("   处理办法：设置 → 应用 → 跑步测试助手 → 强行停止，然后重开本应用。");
            setStatus("❌ 代理启动失败，请强行停止本应用后重开");
            updateSniffBtn();
            return false;
        }
    }

    private void startRecordMode(boolean z) {
        log("");
        log("=== 📝 完整记录模式 ===");
        this.recordMode = true;
        this.sniffHits = 0;
        if (z && hasSecureSettings()) {
            saveOldProxy(readProxy());
            if (setProxy(true)) {
                this.sysProxyOwned = true;
            }
        }
        if (!startProxyCore()) {
            this.recordMode = false;
        } else {
            log(">>> 现在去步道乐跑正常跑一次，跑完回来点「⏹ 停止提取」");
            setStatus("📝 记录中");
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void startRun() {
        double d;
        double d2;
        double d3;
        char c;
        String str;
        if (RUN_ACTIVE) {
            Toast.makeText(this, "已有跑步在进行中", 0).show();
            log(">> 已有跑步在进行中，忽略本次「开始跑步」");
            return;
        }
        /* 一件一废 + 只跑你画的：没有一条还没跑掉的手绘线，就不许开跑 */
        if (this.planDead) {
            String msg = "上一场已经跑完了 —— 那条线和那组打卡点都作废了，请先点「🗺 规划路线」重新画一条";
            log("⚠ " + msg);
            setStatus("🗺 上一场跑完了 —— 先重新画一条路线");
            Toast.makeText(this, msg, 1).show();
            return;
        }
        if (this.sketchPath == null || this.sketchPath.pts == null || this.sketchPath.pts.size() < 4) {
            String msg = "还没有路线 —— 先点「🗺 规划路线」画一条（通用版只跑你画的那条）";
            log("⚠ " + msg);
            setStatus("🗺 先画一条路线再开跑");
            Toast.makeText(this, msg, 1).show();
            return;
        }
        /* ★ v5.0.24：后台保活续期会把 refresh_token 轮换掉并落盘 —— 开跑前以 SP 里最新那份为准，
           免得拿内存里的旧令牌去跑（旧 refresh_token 已作废 → 102）。 */
        try {
            String spIdent = getSharedPreferences("ledao", 0).getString("ident", "");
            if (spIdent != null && spIdent.trim().length() > 0) {
                String norm = Ledao.sanitizeIdent(spIdent);
                if (norm != null && norm.length() > 0 && !norm.equals(this.identCache)) {
                    this.identCache = norm;
                    refreshIdentBox();
                    log("   [令牌] 开跑前从存档里取到最新一份（后台续期过）");
                }
            }
        } catch (Throwable unusedLease) {
        }
        String str2 = this.identCache;
        String trim = str2 == null ? "" : str2.trim();
        if (trim.length() == 0) {
            log("⚠ 手上还没有身份 —— 先点「📲 提取令牌」（它会带你去步道乐跑取一次），取到之后再点「▶ 开始跑步」。");
            setStatus("⚠ 先点「📲 提取令牌」取身份，再点「▶ 开始跑步」");
            Toast.makeText(this, "先点「📲 提取令牌」取一次身份", 1).show();
            return;
        }
        if (facePreflight()) {
            FACE_USED_THIS_RUN = false;
            FACE_ARCHIVED_THIS_RUN = false;
            /* ★ v5.0.27：起跑参数全部读 SchoolRule（多时段学校按「现在」选当前生效段） */
            final SchoolRule ruleNow = SchoolRule.load(this);
            if (ruleNow == null) {
                String msg = "还没拉到本校规则 —— 先点「📲 提取令牌」取一次规则（含跑区/打卡点/里程配速），再开跑";
                log("⚠ " + msg);
                setStatus("⚠ 先提取令牌拉本校规则，再点「▶ 开始跑步」");
                Toast.makeText(this, msg, 1).show();
                return;
            }
            /* ★ v5.0.28（2.10）：assets 里的裸默认不是服务端实拉，不能拿来起跑 */
            if (ruleNow.builtinFallback) {
                String msg = "现在只有「内置默认规则」（非实拉，没有本校跑区/打卡点/刷脸证据）—— 先点「📲 提取令牌」拉到本校规则再开跑";
                log("⚠ " + msg);
                setStatus("⚠ 内置默认规则不能起跑 —— 先提取令牌拉本校规则");
                Toast.makeText(this, msg, 1).show();
                return;
            }
            if (ruleNow.ptList == null || ruleNow.ptList.isEmpty()) {
                String msg = "服务端没下发打卡点坐标 —— 不能规划计分路线；先点「🗺 规划路线 → 🔄 刷新点」或重新提取令牌";
                log("⚠ " + msg);
                setStatus("⚠ 服务端没下发打卡点，不能开跑");
                Toast.makeText(this, msg, 1).show();
                return;
            }
            /* ★ v5.0.29：抓拍/第三方校验开关在开跑前显式说明（不静默忽略） */
            String tpRisk = ruleNow.thirdPartyRisk();
            if (tpRisk.length() > 0) {
                log("⚠ 本校开了第三方/设备校验：" + tpRisk
                        + " —— 本助手未集成对应 SDK，无法生成 gee_token/设备回执；本场可能被风控，日志会持续提示");
            }
            if (ruleNow.captureOn()) {
                log("★ 本校抓拍策略 capture_type=" + ruleNow.captureType
                        + " interval=" + ruleNow.captureInterval
                        + " is_capture_zone=" + ruleNow.isCaptureZone
                        + " → 引擎按 Run2/getCaptureStatus 协议执行");
            }
            long nowMs = System.currentTimeMillis();
            if (!ruleNow.inScoringWindow(nowMs) && !this.windowOverride) {
                String next = ruleNow.nextWindowText(nowMs);
                StringBuilder wl = new StringBuilder();
                for (int wi = 0; wi < ruleNow.wins.size(); wi++) {
                    if (wi > 0) wl.append(" / ");
                    wl.append(ruleNow.wins.get(wi).text());
                }
                final String msg = "现在不在本校计分时段（" + wl + "）"
                        + (next.length() > 0 ? "；下一个：" + next : "");
                log("⚠ " + msg);
                setStatus("⚠ 不在计分时段 —— 现在跑完可能不计分");
                this.ui.post(new Runnable() {
                    @Override
                    public void run() {
                        new AlertDialog.Builder(MainActivity.this)
                                .setTitle("⚠ 不在计分时段")
                                .setMessage(msg + "\n\n不在计分时段跑完通常不计分。仍要现在开跑吗？")
                                .setPositiveButton("仍然开跑", new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface dlg, int w) {
                                        MainActivity.this.windowOverride = true;
                                        MainActivity.this.startRun();
                                    }
                                })
                                .setNegativeButton("取消", null)
                                .show();
                    }
                });
                return;
            }
            this.windowOverride = false;
            SchoolRule.Win nowWin = ruleNow.wins.isEmpty() ? null : ruleNow.pickWindow(nowMs);
            if (nowWin != null) {
                ruleNow.applyWin(nowWin);
                log("[规则] 当前计分时段 " + nowWin.text() + String.format(Locale.US,
                        " → 里程 %.2f~%.2f km / 配速 %d~%d s/km / 必过 %d 个",
                        ruleNow.minKm, ruleNow.maxKm, ruleNow.paceFast, ruleNow.paceSlow, ruleNow.mustCount()));
            } else {
                log(String.format(Locale.US, "[规则] 里程 %.2f~%.2f km / 配速 %d~%d s/km / 必过 %d 个",
                        ruleNow.minKm, ruleNow.maxKm, ruleNow.paceFast, ruleNow.paceSlow, ruleNow.mustCount()));
            }
            String metaWarn = ruleNow.metaWarning(nowMs);
            if (metaWarn.length() > 0) {
                log("⚠ [规则] " + metaWarn);
                Toast.makeText(this, "⚠ " + metaWarn, 1).show();
            }
            if (!ruleNow.weekdayAllowed(nowMs)) {
                log("⚠ [规则] week_time=" + ruleNow.weekTime + " —— 今天可能不是本校可跑日");
            }
            if (ruleNow.gyroOff()) {
                log("   [规则] gyroscope_type=0 —— 本场不上传 Run2/gyroscope");
            }
            double minK = ruleNow.minKm > 0.0d ? ruleNow.minKm : 2.0d;
            double maxK = ruleNow.maxKm > minK ? ruleNow.maxKm : Math.max(minK, 10.0d);
            if (forcedKm > 0.0d && (forcedKm < minK || forcedKm > maxK)) {
                log(String.format(Locale.US, "⚠ [参数] Intent 指定里程 %.2f km 超出本校规则 %.2f~%.2f km，忽略", forcedKm, minK, maxK));
            }
            if (forcedKm >= minK && forcedKm <= maxK) {
                d = forcedKm;
                log("[参数] 本次里程由 Intent 指定：" + d + " 公里");
            } else {
                d = this.planKm;
                if (d < minK || d > maxK) {
                    if (d > 0.0d) {
                        d = Math.max(minK, Math.min(maxK, d));
                        log(String.format(Locale.US, "[参数] 预览里程不在本校规则 %.2f~%.2f km 内 → 夹到 %.2f km", minK, maxK, d));
                    } else {
                        d = minK + Math.round(this.rnd.nextDouble() * ((maxK - minK) * 10.0d)) / 10.0d;
                        if (d < minK) d = minK;
                        if (d > maxK) d = maxK;
                        log(String.format(Locale.US, "[参数] 没有预览里程（地图还没生成），按本校规则区间现抽一个：%.2f 公里", d));
                    }
                    this.planKm = d;
                }
            }
            /* 配速区间：服务端 min_pace=慢界限（大）/ max_pace=快界限（小），单位 秒/公里 */
            double fastMin = ruleNow.paceFast > 0 ? ruleNow.paceFast / 60.0d : 3.5d;
            double slowMin = ruleNow.paceSlow > fastMin ? ruleNow.paceSlow / 60.0d : 6.0d;
            if (fastMin < 2.0d) fastMin = 2.0d;
            if (slowMin > 15.0d) slowMin = 15.0d;
            double margin = Math.min(0.25d, Math.max(0.0d, (slowMin - fastMin) * 0.15d));
            double lo = fastMin + margin;
            double hi = slowMin - margin;
            if (hi - lo < 0.2d) {
                lo = fastMin;
                hi = Math.max(slowMin, lo + 0.1d);
            }
            double d7 = lo + this.rnd.nextDouble() * Math.max(0.0d, (hi - lo) * 0.45d);
            double d4 = d7 + 0.2d + this.rnd.nextDouble() * Math.max(0.0d, hi - d7 - 0.2d);
            if (d4 > hi) {
                d4 = hi;
            }
            if (d4 <= d7) {
                d4 = d7 + 0.1d;
            }
            double d5 = Math.max(minK, Math.min(maxK, d));
            double d6 = d5;
            double round = Math.round(d6 * 100.0d) / 100.0d;
            final double d8 = 1000.0d / (d4 * 60.0d);
            final double d9 = 1000.0d / (60.0d * d7);
            /* ★ v5.0.28（3.4）：不再把旧的 2~10km / 3.5~6.0 配速写进 AppPrefs.K_DIST / K_PACE_*（无消费方） */
            AppPrefs.sp(this).edit().putString("ident", trim).apply();
            this.ledao = new Ledao(this);
            RUN_LEDAO = this.ledao;
            /* 刷脸这块不看本地开关，只按服务端回包：先把手上这份规则交过去占个位，
               真正定案的是 prepareSession() 里那次 beforeRunV260 的实拉返回值（开跑前一步） */
            this.ledao.applyFaceRule(ruleNow);
            this.ledao.applyRuleExtras(ruleNow);
            int parseIdentity = this.ledao.parseIdentity(trim);
            if (parseIdentity == 0 || !this.ledao.ident().containsKey("uid") || !this.ledao.ident().containsKey("token")) {
                log("!! 解析失败：至少需要 uid 与 token。当前解析到 " + parseIdentity + " 个字段");
                Toast.makeText(this, "缺少 uid 或 token", 1).show();
                return;
            }
            final Ledao ledao = this.ledao;
            ledao.randomRoute = true;
            ledao.routeSeed = this.planSeed;
            ledao.routeCpN = this.planCpN;
            /* ★★★ 2026-11-28（用户第 1 条）：把「手上这条线」原封不动交给引擎。
               以前这里只把起点坐标传下去（routeStart()），引擎自己又串出一条样条线 ——
               地图上画的是 A 线、跑出来的是 B 线，必过点也跟着被换掉。 */
            ledao.routePts = this.sketchPath == null
                    ? null : new java.util.ArrayList<double[]>(this.sketchPath.pts);
            ledao.routeMust = mustPointsForEngine();
            log(String.format(Locale.CHINA,
                    "   [路线] 手绘 %d 点已交给引擎（这一场就跑这条，引擎不再自己生成）· 必过 %d 个",
                    Integer.valueOf(ledao.routePts == null ? 0 : ledao.routePts.size()),
                    Integer.valueOf(ledao.routeMust == null ? 0 : ledao.routeMust.size())));
            d2 = d7;
            d3 = round;
            c = 0;
            str = this.sketchPath != null
                    ? "（你手绘的那条，" + ((int) this.sketchPath.length) + " 米）"
                    : "（自动串打卡点，想自己画点「🗺 规划路线」）";
            log("   [路线] 预览种子 " + this.planSeed + str);
            log("   [lpi0] umid 用 Ledao 内置默认值（身份与会话只走代理拦截，不读本体私有文件）");
            String str3 = ledao.ident().get("mobileDeviceId");
            if (str3 != null && str3.length() == 36) {
                log("   [设备号] " + str3 + "（保留现有值）");
            } else {
                log("   ⚠ 身份里没有 mobileDeviceId —— 点「📲 提取令牌」走代理拦截，从本体请求里取");
                log("      → 取到之后再点「▶ 开始跑步」。");
                setStatus("⚠ 先点「📲 提取令牌」，再点「▶ 开始跑步」");
                Toast.makeText(this, "身份里缺设备号：先点「📲 提取令牌」", 1).show();
                this.pendingAutorun = false;
                return;
            }
            log("");
            log("=== 本次参数（系统自动设置） ===");
            Locale locale = Locale.US;
            Object[] objArr = new Object[1];
            objArr[c] = Double.valueOf(d3);
            log("   目标 " + String.format(locale, "%.2f", objArr) + " km");
            Locale locale2 = Locale.US;
            Object[] objArr2 = new Object[1];
            objArr2[c] = Double.valueOf(d2);
            String format = String.format(locale2, "%.1f", objArr2);
            Locale locale3 = Locale.US;
            Object[] objArr3 = new Object[1];
            objArr3[c] = Double.valueOf(d4);
            String format2 = String.format(locale3, "%.1f", objArr3);
            Locale locale4 = Locale.US;
            Object[] objArr4 = new Object[1];
            objArr4[c] = Double.valueOf(d8);
            String format3 = String.format(locale4, "%.2f", objArr4);
            Locale locale5 = Locale.US;
            Object[] objArr5 = new Object[1];
            objArr5[c] = Double.valueOf(d9);
            log("   配速 " + format + " ~ " + format2 + " 分/公里   → 速度 " + format3 + " ~ " + String.format(locale5, "%.2f", objArr5) + " m/s   每 6 秒上报一点");
            String[] strArr = {"uid", "school_id", "student_num", "mobileDeviceId", "mobileModel", "mobileOsVersion"};
            for (int i3 = 0; i3 < 6; i3++) {
                String str4 = strArr[i3];
                String str5 = ledao.ident().get(str4);
                if (str5 != null) {
                    log("   " + pad(str4, 15) + " = " + str5);
                }
            }
            if (!ledao.ident().containsKey("refresh_token")) {
                log("   ⚠ 无续期令牌：只能跑一次");
            }
            ledao.localIp = Ledao.wifiIp();
            /* ★ v5.0.27：termId 不再写死 13119 —— 用规则里实拉的 term_id（引擎 beforeRun 回包还会再覆盖） */
            ledao.termId = ruleNow.termId == null ? "" : ruleNow.termId;
            Alerts.clearPending(this);
            Alerts.clearBeacons(this.rootFrame);
            MiniWindow.noteFace("");
            setRunBtn(true);
            Locale locale6 = Locale.US;
            Object[] objArr6 = new Object[1];
            objArr6[c] = Double.valueOf(d3);
            setStatus("准备中… 目标 " + String.format(locale6, "%.1f", objArr6) + " km");
            this.planIds = null;
            refreshPlanInfo();
            this.map.clearTrace();
            showMustOnly(defaultCps());
            setRunScreenOn(true);
            final boolean keepScreenOn = keepScreenOn();
            final double d10 = d3;
            Thread thread = new Thread(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda94
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.m114lambda$startRun$0$comledaotesterMainActivity(ledao, d10, keepScreenOn, d8, d9);
                }
            }, "ledao-run");
            this.worker = thread;
            RUN_WORKER = thread;
            this.worker.start();
        }
    }

    private void startSniff() {
        Intent intent;
        log("");
        log("--- 开始抓取身份 ---");
        if (!ProxyVpn.supported()) {
            log("（系统低于 Android 10，没有 VPN 代理接口 —— 退回「系统代理」方式）");
            startSniffViaSystemProxy();
            return;
        }
        try {
            intent = VpnService.prepare(this);
        } catch (Throwable unused) {
            intent = null;
        }
        if (intent == null) {
            startVpnAndProxy();
            return;
        }
        log("★ 需要授权一次 VPN（系统弹窗点「确定」，以后不再问）");
        log("  好处：不用改 WLAN 代理，步道乐跑那边 isWifiProxy 仍然是 false");
        this.sniffAfterVpnGrant = true;
        try {
            startActivityForResult(intent, 8801);
        } catch (Throwable th) {
            log("!! 拉起 VPN 授权失败：" + String.valueOf(th));
            startSniffViaSystemProxy();
        }
    }

    private void startSniffViaSystemProxy() {
        boolean z = false;
        this.vpnMode = false;
        if (hasSecureSettings()) {
            saveOldProxy(readProxy());
            boolean proxy = setProxy(true);
            if (proxy) {
                this.sysProxyOwned = true;
                log("★ 已自动把系统代理设为 127.0.0.1:8899（用完自动恢复）");
            }
            z = proxy;
        }
        if (!z) {
            log("   正在切换到抓包通道…（若手机低于 Android 10，会需要一次 WLAN 代理授权）");
        }
        if (startProxyCore()) {
            maybeAutoOpenLedao();
        }
    }

    private void startVpnAndProxy() {
        try {
            Intent intent = new Intent(this, (Class<?>) ProxyVpn.class);
            intent.setAction(ProxyVpn.ACTION_START);
            startService(intent);
            this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda90
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.m120lambda$startVpnAndProxy$0$comledaotesterMainActivity();
                }
            }, 1200L);
        } catch (Throwable th) {
            log("!! 启动 VPN 服务失败：" + String.valueOf(th));
            startSniffViaSystemProxy();
        }
    }

    private void stopSniff(final String str) {
        this.quickFallbackArmed = false;
        this.ui.post(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda113
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.m121lambda$stopSniff$0$comledaotesterMainActivity(str);
            }
        });
    }

    private void stopVpnIfAny() {
        if (!this.vpnMode && !ProxyVpn.running) {
            return;
        }
        this.vpnMode = false;
        long j = System.currentTimeMillis();
        try {
            Intent intent = new Intent(this, (Class<?>) ProxyVpn.class);
            intent.setAction(ProxyVpn.ACTION_STOP);
            startService(intent);
            stopService(new Intent(this, (Class<?>) ProxyVpn.class));
        } catch (Throwable unused) {
        }
        while (ProxyVpn.running && System.currentTimeMillis() - j < 3000) {
            try {
                Thread.sleep(80L);
            } catch (Throwable unused2) {
            }
        }
        if (ProxyVpn.running) {
            /* 服务还没处理 ACTION_STOP：直接抓实例掐掉，再等 2 秒 */
            boolean got = ProxyVpn.forceStop();
            log("[VPN] 服务没响应停止 —— 直接从实例断开（拿到实例=" + got + "）");
            while (ProxyVpn.running && System.currentTimeMillis() - j < 5000) {
                try {
                    Thread.sleep(80L);
                } catch (Throwable unused4) {
                }
            }
        }
        if (ProxyVpn.running) {
            try {
                stopService(new Intent(this, (Class<?>) ProxyVpn.class));
            } catch (Throwable unused3) {
            }
            log("⚠ [VPN] 关不掉 —— 这期间别的 App（含步道乐跑）会连不上网、报「服务器异常」");
            log("   兜底：重启一次手机");
        } else {
            log("[VPN] 已关闭（" + (System.currentTimeMillis() - j) + " ms，别的 App 可以正常上网了）");
        }
    }

    /** VPN 开着但本机代理没了 = 全机断网，必须马上纠正；顺手清掉残留的系统代理。 */
    private void guardNetState(String str) {
        try {
            if (ProxyVpn.running && !LocalProxy.listening()) {
                log("[网络] VPN 还开着、本机代理已经没了 —— 会让所有 App 报「服务器异常」，正在断开…");
                stopVpnIfAny();
            }
            String readProxy = readProxy();
            if (readProxy != null && readProxy.contains(String.valueOf(LocalProxy.PORT)) && !LocalProxy.listening()) {
                setProxyRaw(getContentResolver(), ":0");
                log("[网络] 清掉残留系统代理：[" + readProxy + "] -> [" + readProxy() + "]");
            }
        } catch (Throwable th) {
            log("[网络] 自检出错（不影响跑步）：" + Err.one(th));
        }
    }

    /** 后台探一次 api2 的 443，把「到底通不通」写成一行日志，省得靠猜。 */
    private void netSelfCheck(final String str) {
        guardNetState(str);
        new Thread(new Runnable() { // from class: com.ledao.univ.MainActivity.9
            @Override // java.lang.Runnable
            public void run() {
                long currentTimeMillis = System.currentTimeMillis();
                String str2;
                try {
                    java.net.Socket socket = new java.net.Socket();
                    socket.connect(new java.net.InetSocketAddress("api2.lptiyu.com", 443), 5000);
                    socket.close();
                    str2 = "✓ 能连 api2（" + (System.currentTimeMillis() - currentTimeMillis) + " ms）";
                } catch (Throwable th) {
                    str2 = "✗ 连不上 api2：" + Err.one(th) + " —— 先确认手机能上网；如果刚停止过提取，等 3 秒再看";
                }
                MainActivity.this.log("[网络自检/" + str + "] " + str2);
            }
        }, "netcheck").start();
    }

    private static String toQuery(Map<String, String> map) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : map.entrySet()) {
            if (sb.length() > 0) {
                sb.append('&');
            }
            sb.append(entry.getKey());
            sb.append('=');
            sb.append(entry.getValue());
        }
        return sb.toString();
    }

    private void toggleDrawer() {
        boolean z = this.drawerOpen;
        this.drawerOpen = !z;
        final View scrimView = this.scrim;
        final View holder = this.drawerHolder;
        int offX = this.drawerW + dp(24);
        if (!this.drawerOpen) {
            if (scrimView != null) {
                scrimView.animate().alpha(0.0f).setDuration(190L).withEndAction(new Runnable() {
                    @Override // java.lang.Runnable
                    public final void run() {
                        scrimView.setVisibility(8);
                        scrimView.setAlpha(1.0f);
                    }
                }).start();
            }
            if (holder == null) {
                return;
            }
            holder.animate().translationX(-offX).setDuration(220L)
                    .setInterpolator(new DecelerateInterpolator(1.6f)).withEndAction(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda76
                        @Override // java.lang.Runnable
                        public final void run() {
                            MainActivity.this.m122lambda$toggleDrawer$0$comledaotesterMainActivity();
                        }
                    }).start();
            return;
        }
        refreshUpdTip();
        if (scrimView != null) {
            scrimView.setVisibility(0);
            scrimView.setAlpha(0.0f);
            scrimView.animate().alpha(1.0f).setDuration(220L).start();
        }
        if (holder == null) {
            return;
        }
        holder.setVisibility(0);
        holder.setTranslationX(-offX);
        holder.animate().translationX(0.0f).setDuration(280L)
                .setInterpolator(new DecelerateInterpolator(1.7f)).start();
    }

    private void toggleRun() {
        if (!RUN_ACTIVE) {
            startRun();
            return;
        }
        if (RUN_LEDAO != null) {
            RUN_LEDAO.stop();
        }
        log(">> 用户点击停止");
        setStatus("正在停止…");
        this.btnRun.setEnabled(false);
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX WARN: Removed duplicated region for block: B:16:0x006c  */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
    */
    public void updateFaceBtns() {
        if (!faceOn()) {
            Button[] arr = new Button[]{this.btnFacePre, this.btnFaceMid};
            for (Button b : arr) {
                if (b == null) {
                    continue;
                }
                b.setText(SchoolRule.faceRegisteredCached(this) ? "🧑 刷脸 · 本场不扫" : "🧑 刷脸 · 本校未注册");
                paintBtn(b, AppPrefs.hex(Q.GRAY));
            }
            updateFaceUploadBtn();
            return;
        }
        /* ★ v5.0.29：支付宝核验不需要本地照片，两个旧槽按钮只作说明 */
        try {
            SchoolRule frz = SchoolRule.loadFaceEvidence(this);
            if (frz != null && frz.faceAlipay()) {
                Button[] arrz = new Button[]{this.btnFacePre, this.btnFaceMid};
                for (Button b : arrz) {
                    if (b == null) continue;
                    b.setText("🧑 刷脸 · 支付宝核验（无需本地照片）");
                    paintBtn(b, AppPrefs.hex(Q.SKY));
                }
                updateFaceUploadBtn();
                return;
            }
        } catch (Throwable ignoreAlipay) {
        }
        String str = "";
        boolean facePhotosSame = facePhotosSame();
        String[][] strArr = {new String[]{SLOT_PRE, "跑前"}, new String[]{SLOT_MID, "跑中"}};
        for (int i = 0; i < 2; i++) {
            String[] strArr2 = strArr[i];
            Button faceBtnOf = faceBtnOf(strArr2[0]);
            if (faceBtnOf != null) {
                File faceFile = faceFile(strArr2[0]);
                if (!faceFile.exists() || faceFile.length() <= 0) {
                    faceBtnOf.setText("🧑 " + strArr2[1] + " 未设置");
                } else {
                    byte[] readFileBytes = readFileBytes(faceFile);
                    if (readFileBytes != null) {
                        if (Ledao.jpegEoi(readFileBytes) < 0) {
                            str = " ⚠不完整";
                        } else if (Ledao.jpegTailAllZero(readFileBytes)) {
                            str = " ⚠尾部0";
                        }
                        faceBtnOf.setText("🧑 " + strArr2[1] + " " + (faceFile.length() / 1024) + "KB" + (facePhotosSame ? " ⚠一样" : "") + str);
                    }
                    str = "";
                    if (facePhotosSame) {
                    }
                    faceBtnOf.setText("🧑 " + strArr2[1] + " " + (faceFile.length() / 1024) + "KB" + (facePhotosSame ? " ⚠一样" : "") + str);
                }
            }
        }
        updateFaceUploadBtn();
    }

    /**
     * 首页那个唯一的刷脸入口上的字：几个框、已经设了几个。
     * 框的个数完全按服务端 run_face_verify_config 现算（FaceSlots.plan），本地不写死。
     */
    private void updateFaceUploadBtn() {
        if (this.btnFaceUpload == null) {
            return;
        }
        try {
            SchoolRule r = SchoolRule.loadFaceEvidence(this);
            java.util.List<FaceSlots.Slot> slots = FaceSlots.plan(r);
            if (!faceOn()) {
                this.btnFaceUpload.setText(SchoolRule.faceRegisteredCached(this)
                        ? "人脸上传 · 本场不扫" : "人脸上传 · 本校未注册");
                paintBtn(this.btnFaceUpload, AppPrefs.hex(Q.GRAY));
                return;
            }
            if (r != null && r.faceAlipay()) {
                this.btnFaceUpload.setText("刷脸 · 支付宝核验（免本地照片）");
                paintBtn(this.btnFaceUpload, AppPrefs.hex(Q.SKY));
                return;
            }
            if (slots.isEmpty()) {
                this.btnFaceUpload.setText("人脸上传 · 等规则（先提取令牌）");
                paintBtn(this.btnFaceUpload, AppPrefs.hex(Q.GRAY));
                return;
            }
            int have = FaceSlots.haveCount(this, slots);
            boolean ok = have == slots.size();
            this.btnFaceUpload.setText("人脸上传 · " + have + "/" + slots.size() + (ok ? " · 已完成" : ""));
            paintBtn(this.btnFaceUpload, AppPrefs.hex(ok ? Q.SKY : Q.GRAY));
        } catch (Throwable unused) {
            this.btnFaceUpload.setText("人脸上传");
        }
    }

    /** 打开独立的「人脸上传」页（顶部本校规则 + 按服务端字段生成的人脸框） */
    private void openFaceUpload() {
        try {
            startActivity(new Intent(this, FaceUploadActivity.class));
        } catch (Throwable th) {
            logFail("打开人脸上传页", th);
        }
    }

    /** ★ v5.0.28（1.5）：刷新首页「切换跑区」按钮（规则里有 2 条及以上跑区才显示） */
    private void updateZoneBtn() {
        if (this.btnZone == null) {
            return;
        }
        try {
            SchoolRule r = SchoolRule.loadFaceEvidence(this);
            if (r == null || r.zoneIds.size() <= 1) {
                this.btnZone.setVisibility(View.GONE);
                return;
            }
            this.btnZone.setVisibility(View.VISIBLE);
            String cur = r.zoneName.length() > 0 ? r.zoneName : ("id " + r.zoneId);
            this.btnZone.setText("切换跑区 · 当前：" + cur + "（共 " + r.zoneIds.size() + " 个）");
            paintBtn(this.btnZone, AppPrefs.hex(Q.SKY));
        } catch (Throwable ignored) {
            this.btnZone.setVisibility(View.GONE);
        }
    }

    /** 弹出跑区列表（数据来自 beforeRunV260.run_zone_list / GetAllZone 缓存），点一个就切 */
    private void showZoneDialog() {
        if (RUN_ACTIVE) {
            Toast.makeText(this, "跑步进行中，不能切换跑区", 0).show();
            return;
        }
        final SchoolRule r = SchoolRule.loadFaceEvidence(this);
        if (r == null || r.zoneIds.isEmpty()) {
            Toast.makeText(this, "还没拿到跑区列表，先点「📲 提取令牌」", 0).show();
            return;
        }
        if (r.zoneIds.size() <= 1) {
            Toast.makeText(this, "本校本次只有 1 个跑区，无需切换", 0).show();
            return;
        }
        String[] items = new String[r.zoneIds.size()];
        int checked = 0;
        for (int i = 0; i < items.length; i++) {
            StringBuilder sb = new StringBuilder();
            sb.append(r.zoneNames.size() > i && r.zoneNames.get(i).length() > 0
                    ? r.zoneNames.get(i) : ("跑区 id " + r.zoneIds.get(i)));
            if (r.zoneDefault.size() > i && r.zoneDefault.get(i).booleanValue()) sb.append(" · 默认");
            if (r.zoneIds.get(i).equals(r.zoneId)) {
                sb.append(" · 当前");
                checked = i;
            }
            items[i] = sb.toString();
        }
        final String[] ids = r.zoneIds.toArray(new String[0]);
        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle("🏫 选择跑区（" + (r.schoolName.length() > 0 ? r.schoolName : "本校") + "）")
                .setSingleChoiceItems(items, checked, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        dialog.dismiss();
                        if (which < 0 || which >= ids.length) return;
                        if (ids[which].equals(r.zoneId)) {
                            Toast.makeText(MainActivity.this, "当前已经是这个跑区", 0).show();
                            return;
                        }
                        switchZone(ids[which], which < r.zoneNames.size() ? r.zoneNames.get(which) : ids[which]);
                    }
                })
                .setNegativeButton("取消", null);
        AlertDialog dlg = b.create();
        dlg.show();
        Q.style(this, dlg);
    }

    /** 切跑区后台线程：RulePull.switchZone = Run/setRunZone + 重拉 beforeRunV260 */
    private void switchZone(final String zid, final String zname) {
        log("[跑区] 切换 → " + zname + "（id " + zid + "）：Run/setRunZone → 重新拉 beforeRunV260 / 点表 …");
        if (this.btnZone != null) this.btnZone.setEnabled(false);
        final String ident = getSharedPreferences("ledao", 0).getString("ident", "");
        new Thread(new Runnable() {
            @Override
            public void run() {
                final RulePull.Out out = RulePull.switchZone(MainActivity.this, ident, zid);
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        if (btnZone != null) btnZone.setEnabled(true);
                        if (out.rule != null) {
                            for (String ln : out.rule.panel().split("\n")) {
                                log(ln);
                            }
                        }
                        if (out.ok()) {
                            log("[跑区] ✅ " + out.msg + "；旧的路线/必过点已作废，请重新规划路线");
                            sketchPath = null;
                            planPath = null;
                            planKm = 0.0d;
                            planPair = null;
                            planIds = null;
                            planCpN = null;
                            planSeed = 0L;
                            planDead = true;
                            try { RouteStore.wipe(MainActivity.this); } catch (Throwable ignoredStore) { }
                            applyRuleToUi();
                            setStatus("✅ 已切换跑区：" + zname + "，请重新规划路线");
                        } else {
                            log("[跑区] ✗ " + out.msg);
                            Toast.makeText(MainActivity.this, out.msg, 1).show();
                            applyRuleToUi();
                        }
                    }
                });
            }
        }, "ledao-zone").start();
    }

    /** 规则/跑区变化后刷新地图、跑区涂色、面板与按钮（主线程） */
    private void applyRuleToUi() {
        try {
            Campus c = Campus.of(this);
            this.campus = c;
            if (this.map != null) {
                if (c.has()) {
                    Bitmap zoneBmp = c.zoneMask(96);
                    if (zoneBmp != null) {
                        double zoneDLon = (c.lonRight() - c.lonLeft()) / zoneBmp.getWidth();
                        double zoneDLat = (c.latTop() - c.latBottom()) / zoneBmp.getHeight();
                        this.map.setMask(zoneBmp, c.lonLeft(), c.latTop(), zoneDLon, zoneDLat);
                    }
                    this.map.setBlank(false);
                    showMustOnly(c.cps);
                    this.map.clearTrace();
                    this.map.fitRoute();
                } else {
                    this.map.setBlank(true);
                }
            }
            if (this.tvAutoInfo != null) applyMode();
            if (this.tvIdentBrief != null) this.tvIdentBrief.setText(identStatusText());
            if (this.tvLease != null) this.tvLease.setText(LeaseKeeper.statusLine(this));
            updateFaceBtns();
            updateFaceUploadBtn();
            updateZoneBtn();
            drawPreviewRoute();
            refreshPlanInfo();
        } catch (Throwable th) {
            log("[跑区] 刷新界面失败：" + Err.one(th));
        }
    }

    private void updateMiniBtn() {
        if (this.btnMini == null) {
            return;
        }
        if (!MiniWindow.allowed(this)) {
            this.btnMini.setText("迷你小窗 · 还没给「悬浮窗」权限，点这里开");
        } else if (MiniWindow.prefOn(this)) {
            this.btnMini.setText("迷你小窗 · 已就绪（点这里看说明 / 关掉）");
        } else {
            this.btnMini.setText("迷你小窗 · 已关掉，点这里再打开");
        }
    }

    private void updateSniffBtn() {
        boolean listening = LocalProxy.listening();
        this.btnSniff.setText(listening ? "停止提取" : "提取令牌");
        paintBtn(this.btnSniff, AppPrefs.hex(listening ? Q.DANGER : Q.CORAL));
    }

    private void useFaceOkPhoto(String str) {
        String str2;
        String str3;
        String str4 = SLOT_MID;
        File file = new File(getFilesDir(), Ledao.faceOkName(str));
        if (!file.exists() || file.length() == 0) {
            log("🧑 「" + slotLabel(str) + "」还没有「上次通过核验」的备份（得先有一场核验通过才会有）");
            return;
        }
        try {
            File faceFile = faceFile(str);
            File faceFile2 = faceFile(SLOT_MID.equals(str) ? SLOT_PRE : SLOT_MID);
            if (faceFile2.exists() && faceFile2.length() > 0 && sameFaceImage(file, faceFile2)) {
                if (SLOT_MID.equals(str)) {
                    str4 = SLOT_PRE;
                }
                log("!! 这份备份和「" + slotLabel(str4) + "」那张是同一张 —— 不能用（两张必须不一样），还是重新选一张吧");
                Toast.makeText(this, "备份和另一张一样，不能用，重新选一张", 1).show();
                return;
            }
            copyFile(file, faceFile);
            new File(getFilesDir(), "face_pick.tmp").delete();
            if (this.ledao != null) {
                this.ledao.resetFaceState();
            }
            byte[] readFileBytes = readFileBytes(faceFile);
            Locale locale = Locale.US;
            String slotLabel = slotLabel(str);
            Long valueOf = Long.valueOf(file.length() / 1024);
            if (readFileBytes == null) {
                str3 = "";
            } else {
                if (Ledao.jpegDiag(readFileBytes).length() == 0) {
                    str2 = "完整（" + Ledao.jpegTailDesc(readFileBytes) + "）";
                } else {
                    str2 = "⚠ " + Ledao.jpegDiag(readFileBytes);
                }
                str3 = "；结构 " + str2;
            }
            log(String.format(locale, "✅ 「%s」已换回上次通过核验的那张照片（%d KB）%s", slotLabel, valueOf, str3));
            updateFaceBtns();
        } catch (Throwable th) {
            logFail("换回上次通过核验的照片", th);
        }
    }

    private LinearLayout.LayoutParams weight2() {
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(0, -2, 2.1f);
        layoutParams.setMargins(dp(3), 0, dp(3), 0);
        return layoutParams;
    }

    private LinearLayout.LayoutParams weight() {
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(0, -2, 1.0f);
        layoutParams.setMargins(dp(3), 0, dp(3), 0);
        return layoutParams;
    }

    private void wipeFacePhotos(String str) {
        int i = 0;
        try {
            /* ★ v5.0.28：按当前规则的全部槽位（跑前/跑中×N/跑后）删，并兜底清理 face_mid*.jpg / face_post.jpg */
            java.util.List<FaceSlots.Slot> slots = FaceSlots.plan(SchoolRule.loadFaceEvidence(this));
            java.util.HashSet<String> names = new java.util.HashSet<>();
            for (int j = 0; j < slots.size(); j++) {
                FaceSlots.Slot s = slots.get(j);
                names.add(FaceSlots.fileName(s.key));
                File f = FaceSlots.file(this, s.key);
                if (f.exists() && f.delete()) i++;
                new File(getFilesDir(), "face_" + s.key + "_ok.jpg").delete();
            }
            File[] all = getFilesDir().listFiles();
            if (all != null) {
                for (int j = 0; j < all.length; j++) {
                    String n = all[j].getName();
                    if (n != null && (n.startsWith("face_mid") || n.startsWith("face_post")
                            || n.equals(Ledao.FACE_PRE_NAME) || n.equals(Ledao.FACE_OK_NAME))
                            && !n.endsWith("_orig.jpg") && all[j].isFile()) {
                        if (all[j].delete()) i++;
                    }
                }
            }
            new File(getFilesDir(), "face_ok.jpg").delete();
        } catch (Throwable ignore) {
        }
        faceFile(SLOT_PRE).delete();
        faceFile(SLOT_MID).delete();
        faceOrigFile(SLOT_PRE).delete();
        faceOrigFile(SLOT_MID).delete();
        new File(getFilesDir(), "face_pick.tmp").delete();
        new File(getFilesDir(), "face_new.jpg").delete();
        new File(getFilesDir(), "face_pre_new.jpg").delete();
        new File(getFilesDir(), "face_mid_new.jpg").delete();
        if (this.ledao != null) {
            this.ledao.resetFaceState();
        }
        boolean z = FACE_ARCHIVED_THIS_RUN;
        FACE_ARCHIVED_THIS_RUN = false;
        log("🧑 " + str + "：本场人脸照片已删除（" + i + " 个文件，含备份） —— 下一场按规则重新上传" + (z ? "；查重库里另留了一份，最多 10 天、过期自动删（只用来查重，不上传）" : ""));
        MainActivity mainActivity = LIVE != null ? LIVE : this;
        Handler handler = this.ui;
        Objects.requireNonNull(mainActivity);
        handler.post(new MainActivity$$ExternalSyntheticLambda2(mainActivity));
    }

    private static void writeTestJpeg(File file, int i, int i2) throws Exception {
        Bitmap createBitmap = Bitmap.createBitmap(480, 640, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(createBitmap);
        canvas.drawColor(i);
        Paint paint = new Paint();
        paint.setColor(((~i) & 16777215) | (-16777216));
        canvas.drawCircle(240.0f, 320.0f, (i2 * 45) + 90, paint);
        FileOutputStream fileOutputStream = new FileOutputStream(file);
        createBitmap.compress(Bitmap.CompressFormat.JPEG, 88, fileOutputStream);
        fileOutputStream.close();
        createBitmap.recycle();
    }

    /* renamed from: lambda$askMiniWindow$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m13lambda$askMiniWindow$0$comledaotesterMainActivity(View view) {
        MiniWindow.requestPermission(this);
        log("[小窗] 已打开系统的「悬浮窗」权限页 —— 找到助手，允许「显示在其他应用上层」。");
    }

    /* renamed from: lambda$askMiniWindow$1$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m14lambda$askMiniWindow$1$comledaotesterMainActivity(View view) {
        if (!MiniWindow.allowed(this)) {
            Toast.makeText(this, "还没有悬浮窗权限 —— 先点第 ① 个按钮", 1).show();
            return;
        }
        refreshTermStats("看小窗");
        MiniWindow.showDemo(this);
        log("[小窗] 已经在右上角挂出来了：" + MiniWindow.statusLine(this));
        Toast.makeText(this, "看右上角：可以拖走、点 － 收起、点 ⤢ 回到助手；跑步时点「停」要按两下才真停。不想要就点「③」关掉。", 1).show();
    }

    /* renamed from: lambda$askMiniWindow$2$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m15lambda$askMiniWindow$2$comledaotesterMainActivity(Button button, View view) {
        boolean prefOn = MiniWindow.prefOn(this);
        MiniWindow.setPrefOn(this, !prefOn);
        if (prefOn) {
            MiniWindow.hide();
        }
        button.setText(!prefOn ? "③ 关掉「切走自动缩窗」（现在：开）" : "③ 打开「切走自动缩窗」（现在：关）");
        updateMiniBtn();
        log("[小窗] 切走自动缩窗：".concat(!prefOn ? "已打开" : "已关掉"));
    }

    /* renamed from: lambda$askMiniWindow$3$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m16lambda$askMiniWindow$3$comledaotesterMainActivity(View view) {
        String str;
        String openRomBackgroundPage = openRomBackgroundPage();
        if (openRomBackgroundPage == null) {
            str = "[小窗] 没打开任何系统页面";
        } else {
            str = "[小窗] 打开的是：" + openRomBackgroundPage;
        }
        log(str);
        Toast.makeText(this, "把助手的「自启动 / 关联启动 / 后台活动」全部打开（有的机型还要把「省电策略」设成「无限制」）", 1).show();
    }

    /* renamed from: lambda$askMiniWindow$4$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m17lambda$askMiniWindow$4$comledaotesterMainActivity(View view) {
        log("[小窗] ── 状态快照 ──");
        log("   " + MiniWindow.statusLine(this));
        log("   " + MiniWindow.termLine());
        log("   悬浮窗权限=" + (MiniWindow.allowed(this) ? "有" : "没有") + "  切走自动缩窗=" + (MiniWindow.prefOn(this) ? "开" : "关") + "  现在在屏幕上=" + (MiniWindow.shown() ? "是" : "不是") + "  在不在跑=" + (RUN_ACTIVE ? "在跑" : "没跑") + "  前台服务=" + (SniffGuard.alive ? "在跑" : "没起") + "  屏幕常亮=" + (keepScreenOn() ? "锁着" : "没锁"));
        Toast.makeText(this, "已写进日志", 0).show();
    }

    /* renamed from: lambda$buildDrawer$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m27lambda$buildDrawer$0$comledaotesterMainActivity(View view) {
        toggleDrawer();
    }

    /* renamed from: lambda$buildDrawer$1$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m28lambda$buildDrawer$1$comledaotesterMainActivity(String[] strArr, View view) {
        getSharedPreferences("ledao", 0).edit().putInt(AppPrefs.K_BG, Color.parseColor(strArr[1])).putInt(AppPrefs.K_FG, Color.parseColor(strArr[2])).putInt(AppPrefs.K_ACCENT, Color.parseColor(strArr[3])).putString(AppPrefs.K_BGIMG, "").apply();
        applyTheme();
        log("[主题] 已切换到「" + strArr[0] + "」");
    }

    /* renamed from: lambda$buildDrawer$10$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m29lambda$buildDrawer$10$comledaotesterMainActivity(View view) {
        openRepo("问题反馈", DevNote.GITHUB + "/issues");
    }

    /* renamed from: lambda$buildDrawer$11$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m30lambda$buildDrawer$11$comledaotesterMainActivity(View view) {
        openRepo("GitHub 作者主页", DevNote.GITHUB_HOME);
    }

    /* renamed from: lambda$buildDrawer$12$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m31lambda$buildDrawer$12$comledaotesterMainActivity(View view) {
        Cloud.checkNow(this);
        this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda0
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.refreshUpdTip();
            }
        }, MiniWindow.RUN_STALE_MARGIN_MS);
    }

    /* renamed from: lambda$buildDrawer$13$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m32lambda$buildDrawer$13$comledaotesterMainActivity(View view) {
        openRepo("手动下载最新版", DevNote.GITHUB + "/releases/latest");
    }

    /* renamed from: lambda$buildDrawer$2$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m33lambda$buildDrawer$2$comledaotesterMainActivity(View view) {
        pickImage(REQ_PICK_BG);
    }

    /* renamed from: lambda$buildDrawer$3$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m34lambda$buildDrawer$3$comledaotesterMainActivity(View view) {
        getSharedPreferences("ledao", 0).edit().putString(AppPrefs.K_BGIMG, "").apply();
        applyTheme();
        log("[主题] 已清除背景照片");
    }

    /* renamed from: lambda$buildDrawer$4$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m35lambda$buildDrawer$4$comledaotesterMainActivity(String str, View view) {
        getSharedPreferences("ledao", 0).edit().putString(AppPrefs.K_MARKER, "c:" + str).apply();
        this.map.setMarkerSpec("c:" + str);
        log("[图标] 已改为纯色 " + str);
    }

    /* renamed from: lambda$buildDrawer$5$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m36lambda$buildDrawer$5$comledaotesterMainActivity(String str, View view) {
        String str2 = "a:" + str;
        getSharedPreferences("ledao", 0).edit().putString(AppPrefs.K_AVATAR, str2).apply();
        this.map.setAvatarSpec(str2);
        log("[图标] 定位标注已改为内置图片 " + str);
    }

    /* renamed from: lambda$buildDrawer$6$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m37lambda$buildDrawer$6$comledaotesterMainActivity(View view) {
        pickImage(REQ_PICK_AVATAR);
    }

    /* renamed from: lambda$buildDrawer$7$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m38lambda$buildDrawer$7$comledaotesterMainActivity(View view) {
        getSharedPreferences("ledao", 0).edit().putString(AppPrefs.K_AVATAR, "").apply();
        this.map.setAvatarSpec("");
        log("[图标] 已关闭图片，改用纯色水滴");
    }

    /* renamed from: lambda$buildDrawer$8$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m39lambda$buildDrawer$8$comledaotesterMainActivity(View view) {
        openRepo("仓库 Releases", DevNote.GITHUB + "/releases");
    }

    /* renamed from: lambda$buildDrawer$9$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m40lambda$buildDrawer$9$comledaotesterMainActivity(View view) {
        openRepo("GitHub 仓库", DevNote.GITHUB);
    }

    /* renamed from: lambda$buildUI$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m41lambda$buildUI$0$comledaotesterMainActivity(View view) {
        PacketTable.show(this);
    }

    /* renamed from: lambda$buildUI$1$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m42lambda$buildUI$1$comledaotesterMainActivity(View view) {
        toggleDrawer();
    }

    /* renamed from: lambda$buildUI$10$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m43lambda$buildUI$10$comledaotesterMainActivity(View view) {
        this.routeOpen = !this.routeOpen;
        applyRouteOpen();
        getSharedPreferences("ledao", 0).edit().putBoolean("routeopen", this.routeOpen).apply();
    }

    /* renamed from: lambda$buildUI$11$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ boolean m44lambda$buildUI$11$comledaotesterMainActivity(View view, MotionEvent motionEvent) {
        this.logHoldUntil = System.currentTimeMillis() + MiniWindow.STALE_MS;
        /* 手指一落在日志框里，就把外层那一大层 ScrollView 的「抢事件」关掉 ——
           不然上下滑只会翻整页，日志框自己一动不动，历史日志根本翻不到。
           抬手 / 取消时再放回去，整页照旧能滑。 */
        try {
            int action = motionEvent.getActionMasked();
            boolean want = action == 0 || action == 2 || action == 5 || action == 6;
            android.view.ViewParent parent = this.scLog == null ? null : this.scLog.getParent();
            /* 日志框自己在滚的时候，绝不能让外层 pageScroll 抢事件 */
            if (parent == null && view != null) {
                parent = view.getParent();
            }
            if (parent != null) {
                parent.requestDisallowInterceptTouchEvent(want);
            }
        } catch (Throwable unused) {
        }
        return false;
    }

    /** 日志框现在是不是贴在底部（贴着 → 新行自动跟下来；翻上去了 → 别把人拽回来） */
    private boolean logAtBottom(ScrollView scrollView) {
        try {
            View child = scrollView.getChildAt(0);
            if (child == null || child.getHeight() <= 0) {
                return true;
            }
            return scrollView.getScrollY() + scrollView.getHeight() >= child.getHeight() - dp(28);
        } catch (Throwable unused) {
            return true;
        }
    }

    /* renamed from: lambda$buildUI$12$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m45lambda$buildUI$12$comledaotesterMainActivity(View view) {
        toggleRun();
    }

    /* renamed from: lambda$buildUI$13$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m46lambda$buildUI$13$comledaotesterMainActivity(View view) {
        if (LocalProxy.listening()) {
            stopSniff("用户手动停止");
        } else {
            startExtract(false);
        }
    }

    /* renamed from: lambda$buildUI$14$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m47lambda$buildUI$14$comledaotesterMainActivity(View view) {
        copyLog();
    }

    /* renamed from: lambda$buildUI$15$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m48lambda$buildUI$15$comledaotesterMainActivity(View view) {
        this.logBuf.setLength(0);
        this.logTrimmed = 0;
        /* ★ v5.0.22：清空要连盘上那份一起清 —— 不然「复制日志」还能把你以为清掉的旧内容捞回来 */
        try {
            LogStore.reset(getFilesDir());
        } catch (Throwable unused) {
        }
        this.tvLog.setText("");
    }

    /* renamed from: lambda$buildUI$3$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m50lambda$buildUI$3$comledaotesterMainActivity(View view) {
        askMiniWindow();
    }

    /* renamed from: lambda$buildUI$4$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m51lambda$buildUI$4$comledaotesterMainActivity(View view) {
        this.map.zoomBy(0.7d);
    }

    /* renamed from: lambda$buildUI$5$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m52lambda$buildUI$5$comledaotesterMainActivity(View view) {
        this.map.zoomBy(-0.7d);
    }

    /* renamed from: lambda$buildUI$6$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m53lambda$buildUI$6$comledaotesterMainActivity(View view) {
        this.map.fitRoute();
    }

    /* renamed from: lambda$buildUI$7$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m54lambda$buildUI$7$comledaotesterMainActivity(View view) {
        refreshPreviewRoute();
    }

    /* renamed from: lambda$buildUI$8$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m55lambda$buildUI$8$comledaotesterMainActivity(View view) {
        CampusMapView campusMapView = this.map;
        if (campusMapView == null || !campusMapView.hasMask()) {
            Toast.makeText(this, "可跑区还没铺（还没拿到本校跑区 —— 先点「📲 提取令牌」）", 0).show();
            return;
        }
        boolean isShowMask = this.map.isShowMask();
        this.map.setShowMask(!isShowMask);
        Toast.makeText(this, !isShowMask ? "显示可跑区（上色的地方都能跑）" : "隐藏可跑区", 0).show();
    }

    /* renamed from: lambda$buildUI$9$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m56lambda$buildUI$9$comledaotesterMainActivity(View view) {
        if (!this.map.hasPosition()) {
            Toast.makeText(this, "还没开始跑步，暂无当前位置", 0).show();
        } else {
            CampusMapView campusMapView = this.map;
            campusMapView.animateTo(campusMapView.getCurLat(), this.map.getCurLon(), 18.0d);
        }
    }

    /* renamed from: lambda$faceBtn$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m60lambda$faceBtn$0$comledaotesterMainActivity(String str, View view) {
        if (!faceOn()) {
            faceOff();
            return;
        }
        faceTipDialog(str);
    }

    /* renamed from: lambda$facePreflight$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m61lambda$facePreflight$0$comledaotesterMainActivity(String str, String str2) {
        try {
            new AlertDialog.Builder(this).setTitle("🧑 " + str).setMessage(str2).setPositiveButton("知道了", (DialogInterface.OnClickListener) null).show();
        } catch (Throwable unused) {
        }
    }

    /* renamed from: lambda$faceTipDialog$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m62lambda$faceTipDialog$0$comledaotesterMainActivity(String str, DialogInterface dialogInterface, int i) {
        pickFacePhoto(str);
    }

    /* renamed from: lambda$faceTipDialog$1$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m63lambda$faceTipDialog$1$comledaotesterMainActivity(String str, DialogInterface dialogInterface, int i) {
        previewFacePhoto(str);
    }

    /* renamed from: lambda$faceTipDialog$2$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m64lambda$faceTipDialog$2$comledaotesterMainActivity(String str, DialogInterface dialogInterface, int i) {
        deleteFacePhoto(str);
    }

    /* renamed from: lambda$faceTipDialog$3$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m65lambda$faceTipDialog$3$comledaotesterMainActivity(String str, DialogInterface dialogInterface, int i) {
        pickFacePhoto(str);
    }

    /* renamed from: lambda$handleIntent$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m66lambda$handleIntent$0$comledaotesterMainActivity() {
        Alerts.flushPending(this, new MainActivity$$ExternalSyntheticLambda27(this));
    }

    /* renamed from: lambda$handleIntent$2$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m68lambda$handleIntent$2$comledaotesterMainActivity() {
        startRecordMode(true);
    }

    /* renamed from: lambda$handleIntent$3$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m69lambda$handleIntent$3$comledaotesterMainActivity() {
        startExtract(false);
    }

    /* renamed from: lambda$handleIntent$4$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m70lambda$handleIntent$4$comledaotesterMainActivity(Intent intent) {
        startExtract(intent.getBooleanExtra("thenrun", false));
    }

    /* renamed from: lambda$installFacePhoto$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m71lambda$installFacePhoto$0$comledaotesterMainActivity(final String str, Uri uri, String str2, File file) {
        try {
            File file2 = new File(getFilesDir(), SLOT_MID.equals(str) ? "face_mid_new.jpg" : "face_pre_new.jpg");
            InputStream openInputStream = getContentResolver().openInputStream(uri);
            if (openInputStream == null) {
                log("!! 打不开这个 Uri：" + String.valueOf(uri));
                return;
            }
            FileOutputStream fileOutputStream = new FileOutputStream(file2);
            byte[] bArr = new byte[8192];
            long j = 0;
            while (true) {
                int read = openInputStream.read(bArr);
                if (read <= 0) {
                    long j2 = j;
                    fileOutputStream.close();
                    openInputStream.close();
                    if (j2 <= 0) {
                        file2.delete();
                        log("!! 读到 0 字节 —— 这个 Uri 给不出内容，照片未改动");
                        return;
                    }
                    String str3 = "";
                    try {
                        byte[] readFileBytes = readFileBytes(file2);
                        if (readFileBytes != null && readFileBytes.length >= 128) {
                            byte[] jpegTrimZeroTail = Ledao.jpegTrimZeroTail(readFileBytes);
                            if (jpegTrimZeroTail.length < readFileBytes.length) {
                                FileOutputStream fileOutputStream2 = new FileOutputStream(file2);
                                fileOutputStream2.write(jpegTrimZeroTail, 0, jpegTrimZeroTail.length);
                                fileOutputStream2.close();
                                int length = jpegTrimZeroTail.length;
                                str3 = "；尾部 " + (readFileBytes.length - jpegTrimZeroTail.length) + " 字节 0 填充已裁掉（图片本体一字节没动）";
                            } else if (Ledao.jpegEoi(readFileBytes) < 0) {
                                str3 = "；⚠ 这张图 JPEG 不完整（没有结尾标记 EOI）——跑步时我会先本地修一次（按能解出来的部分重编码），修不好会明确提醒你换一张";
                            } else if (Ledao.jpegTailBytes(readFileBytes) > 0) {
                                str3 = "；EOI 后有 " + Ledao.jpegTailBytes(readFileBytes) + " 字节附加数据（JPEG 允许，原样保留）";
                            }
                        }
                    } catch (Throwable unused) {
                    }
                    File faceFile = faceFile(str2);
                    if (faceFile.exists() && faceFile.length() > 0 && sameFaceImage(file2, faceFile)) {
                        file2.delete();
                        log("!! 这张和「" + slotLabel(str2) + "」那张是同一张照片 —— 两张必须不一样，这次没存（原来那张照片没有被改动）");
                        this.ui.post(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda35
                            @Override // java.lang.Runnable
                            public final void run() {
                                MainActivity.this.m73lambda$installFacePhoto$2$comledaotesterMainActivity(str);
                            }
                        });
                        return;
                    }
                    long length2 = file.exists() ? file.length() : 0L;
                    if (file.exists() && !file.delete()) {
                        log("   （旧照片没删掉，直接覆盖）");
                    }
                    if (!file2.renameTo(file)) {
                        copyFile(file2, file);
                        file2.delete();
                    }
                    new File(getFilesDir(), "face_pick.tmp").delete();
                    new File(getFilesDir(), SLOT_MID.equals(str) ? "face_pre_new.jpg" : "face_mid_new.jpg").delete();
                    if (this.ledao != null) {
                        this.ledao.resetFaceState();
                    }
                    log(String.format(Locale.US, "✅ 「%s」人脸照片已保存：%s  %d KB（原 %d KB）—— 未经任何处理%s", slotLabel(str), file.getAbsolutePath(), Long.valueOf(file.length() / 1024), Long.valueOf(length2 / 1024), str3));
                    log("   点首页「🧑 " + slotLabel(str) + "人脸识别」可以预览 / 更换 / 删除。");
                    this.ui.post(new MainActivity$$ExternalSyntheticLambda2(this));
                    return;
                }
                long j3 = j + read;
                if (j3 > FACE_MAX_BYTES) {
                    fileOutputStream.close();
                    openInputStream.close();
                    file2.delete();
                    log(String.format(Locale.US, "!! 这张图 %.1f MB，超过 %d MB 上限 —— 拒绝保存（原有照片未改动）。", Double.valueOf(j3 / 1048576.0d), 8L));
                    this.ui.post(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda34
                        @Override // java.lang.Runnable
                        public final void run() {
                            MainActivity.this.m72lambda$installFacePhoto$1$comledaotesterMainActivity();
                        }
                    });
                    return;
                }
                fileOutputStream.write(bArr, 0, read);
                j = j3;
            }
        } catch (Throwable th) {
            logFail("保存人脸照片", th);
        }
    }

    /* renamed from: lambda$installFacePhoto$1$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m72lambda$installFacePhoto$1$comledaotesterMainActivity() {
        Toast.makeText(this, "照片太大（超 8 MB），换一张", 1).show();
    }

    /* renamed from: lambda$maybeAutoOpenLedao$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m74lambda$maybeAutoOpenLedao$0$comledaotesterMainActivity() {
        if (!LocalProxy.listening()) {
            return;
        }
        /* ★ v5.0.25：要打开本体了 —— 还锁着就先解锁（普通手机设了设备所有者 / 已 root 都能自动解） */
        AutoLock.unlockThen(this, new Runnable() {
            @Override
            public void run() {
                if (!LocalProxy.listening()) {
                    return;
                }
                log("→ 自动打开步道乐跑，停留 22 秒…（开屏广告要滑掉就滑掉它）");
                if (reopenLedao()) {
                    MainActivity.this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda31
                        @Override // java.lang.Runnable
                        public final void run() {
                            MainActivity.this.m75lambda$maybeAutoOpenLedao$1$comledaotesterMainActivity();
                        }
                    }, LEDAO_DWELL_MS);
                }
            }
        });
    }

    /* renamed from: lambda$maybeAutoOpenLedao$1$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m75lambda$maybeAutoOpenLedao$1$comledaotesterMainActivity() {
        log("→ 自动切回助手");
        try {
            Intent intent = new Intent(this, (Class<?>) MainActivity.class);
            intent.addFlags(268566528);
            startActivity(intent);
        } catch (Throwable unused) {
        }
        this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda29
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.m76lambda$maybeAutoOpenLedao$2$comledaotesterMainActivity();
            }
        }, 2500L);
    }

    /* renamed from: lambda$maybeAutoOpenLedao$2$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m76lambda$maybeAutoOpenLedao$2$comledaotesterMainActivity() {
        boolean full;
        synchronized (this.sniffKv) {
            full = this.sniffKv.containsKey("uid") && this.sniffKv.containsKey("token")
                    && this.sniffKv.containsKey("refresh_token");
        }
        if (full) {
            log("✅ 身份已抓回（内容按用户要求不打进日志）");
        } else {
            log("⚠ 还没抓到续期令牌 —— 步道乐跑可能没登录 / 账号已在其他手机登录被顶成 102；在步道乐跑重新登录后再点一次「📲 提取令牌」");
        }
    }

    /* renamed from: lambda$onCreate$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m77lambda$onCreate$0$comledaotesterMainActivity() {
        try {
            long currentTimeMillis = System.currentTimeMillis();
            int prune = FaceVault.prune(getFilesDir(), currentTimeMillis);
            int count = FaceVault.count(getFilesDir(), currentTimeMillis);
            if (prune > 0) {
                logFace("🗂 人脸留存库清掉了 " + prune + " 张过期的（只留最近 10 天），现在 " + count + " 张");
                return;
            }
            if (count > 0) {
                logFace("🗂 人脸留存库：最近 10 天共 " + count + " 张（只在本机、只用于起跑查重，过期自动删）");
            }
        } catch (Throwable unused) {
        }
    }

    /* renamed from: lambda$onCreate$1$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m78lambda$onCreate$1$comledaotesterMainActivity() {
        this.map.fitRoute();
        drawPreviewRoute();
    }

    /* renamed from: lambda$onCreate$2$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m79lambda$onCreate$2$comledaotesterMainActivity() {
        if (isFinishing()) {
            return;
        }
        Runnable runnable = new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda109
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.m80lambda$onCreate$3$comledaotesterMainActivity();
            }
        };
        /* ★ v5.0.14：60 秒服务端公告已下线 —— 启动直接弹开发者留言，
           公告类只留给自检预览（--es selftest announce） */
        runnable.run();
    }

    /* renamed from: lambda$onCreate$3$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m80lambda$onCreate$3$comledaotesterMainActivity() {
        if (isFinishing() || isDestroyed() || !DevNote.shouldShow(this)) {
            return;
        }
        DevNote.show(this, null);
    }

    /* renamed from: lambda$onCreate$4$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m81lambda$onCreate$4$comledaotesterMainActivity() {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        Toast.makeText(this, "身份还是空的：点「📲 提取令牌」去步道乐跑取一次（助手不会自己跳过去）", 1).show();
    }

    /* renamed from: lambda$onCreate$5$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m82lambda$onCreate$5$comledaotesterMainActivity() {
        refreshTermStats("进软件");
    }

    /* renamed from: lambda$onCreate$6$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m83lambda$onCreate$6$comledaotesterMainActivity() {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        Cloud.onStart(this, !RUN_ACTIVE);
    }

    /* renamed from: lambda$onIdentityReady$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m84lambda$onIdentityReady$0$comledaotesterMainActivity(String str, boolean z) {
        boolean containsKey;
        long now = System.currentTimeMillis();
        if (now - identityReadyAt < 6000L) {
            return;
        }
        identityReadyAt = now;
        log("");
        log("★★★ 身份已就绪（" + str + "）—— " + Ledao.identChecklist(this.identCache));
        /* ★ v5.0.27：换学校/换账号 → 旧校规则缓存、点表、刷脸槽位当场作废，不串校 */
        try {
            boolean switched = SchoolRule.onIdentityMaybeChanged(this, this.identCache);
            if (switched) {
                log("   [规则] 学校/账号变化 → 已清掉旧的学校规则缓存与刷脸槽位（马上重新实拉新校规则）");
            }
        } catch (Throwable unusedRule) {
        }
        /* ★ v5.0.46：新身份到手 → 登录态先标绿（后面续期验证若 102 会由 Ledao.call 标红） */
        TokenLease.markAlive("提取到新令牌");
        refreshLoginStateBox();
        /* 每次拿到身份都重新拉一次本校规则（抓包完成后也会走到这里） */
        termFetchedAt = 0L;
        refreshTermStats("身份就绪");
        synchronized (this.sniffKv) {
            containsKey = this.sniffKv.containsKey("refresh_token");
        }
        log("    身份内容按用户要求不打进日志；续期令牌=".concat(containsKey ? "有 ✅" : "无 ⚠"));
        /* ★ v5.0.38：noteExtract 挪到续期验证成功后再记 —— 抓到的若是旧令牌（验证 102）不再显示「刚提取」 */
        log("   [令牌] " + TokenLease.statusLine());
        try {
            LeaseKeeper.notifyStateChanged(this);
            refreshLeaseBox();
        } catch (Throwable unused) {
        }
        setStatus(z ? "✅ 身份已就绪，马上开跑" : "✅ 身份已就绪");
        /* ★ v5.0.25：提取完先验证一次续期 —— 能续就自动锁死步道乐跑（防误触顶号），续不了就不锁。
           自动开跑那条路（z=true）由 m85 在 stopSniff 之后做验证，验证完再开跑。 */
        if (!z) {
            AutoLock.verifyThenLock(this, "提取完成", 1200L, null);
        }
    }

    /* renamed from: lambda$onIdentityReady$1$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m85lambda$onIdentityReady$1$comledaotesterMainActivity() {
        stopSniff("身份已更新，准备开跑");
        /* ★ v5.0.25：先验证一次续期（能续 → 自动锁死步道乐跑；不能续 → 不锁），验证完再开跑。
           开跑时 startRun() 会重新从 SP 读最新一份 ident（验证成功时已经轮换并落盘）。 */
        AutoLock.verifyThenLock(this, "提取完成（准备开跑）", 200L, new Runnable() {
            @Override
            public void run() {
                MainActivity.this.ui.postDelayed(new MainActivity$$ExternalSyntheticLambda24(MainActivity.this), 300L);
            }
        });
    }

    /* renamed from: lambda$onKeyPoints$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m86lambda$onKeyPoints$0$comledaotesterMainActivity(List list, List list2) {
        CampusMapView campusMapView = this.map;
        if (campusMapView != null) {
            campusMapView.setKeyPoints(list, list2);
        }
        if (list2.size() >= 2) {
            this.routePair = ((String) list2.get(0)) + " → " + ((String) list2.get(1));
            this.planIds = new String[]{(String) list2.get(0), (String) list2.get(1)};
            refreshPlanInfo();
        }
        refreshRouteHead();
    }

    /* renamed from: lambda$onPlan$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m87lambda$onPlan$0$comledaotesterMainActivity(List list, List list2) {
        if (this.map == null) {
            return;
        }
        if (!list.isEmpty()) {
            this.map.setCheckpoints(list);
        }
        if (!list2.isEmpty()) {
            this.map.setRoute(list2);
        }
        refreshRouteHead();
    }

    /* renamed from: lambda$onRoute$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m88lambda$onRoute$0$comledaotesterMainActivity(int i, List list, List list2, double d, double d2, double d3) {
        if (i > this.routeKpHit) {
            this.routeKpHit = i;
        }
        if (this.map != null) {
            if (!list.isEmpty()) {
                this.map.setCheckpoints(list);
            }
            if (!list2.isEmpty()) {
                this.map.setRoute(list2);
            }
            this.map.setProgress(d, d2, d3);
        }
        refreshRouteHead();
    }

    /* renamed from: lambda$onSniffed$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m89lambda$onSniffed$0$comledaotesterMainActivity(String str) {
        this.identCache = Ledao.sanitizeIdent(str);
        persistIdentCache();
        refreshIdentBox();
    }

    /* renamed from: lambda$onSniffed$1$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m90lambda$onSniffed$1$comledaotesterMainActivity(int i, String str) {
        if (i <= 3 || i % 10 == 0) {
            log("  [第 " + i + " 次] 已拿到 uid+token（" + str + "）—— 手上这份：" + Ledao.identChecklist(this.identCache));
        }
        setStatus("⏳ 已抓到 token，还在等续期令牌（有更好，没有也能跑一场）");
    }

    /* renamed from: lambda$onSniffed$2$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m91lambda$onSniffed$2$comledaotesterMainActivity() {
        boolean z = false;
        this.quickFallbackArmed = false;
        synchronized (this.sniffKv) {
            if (this.sniffKv.containsKey("uid") && this.sniffKv.containsKey("token") && !this.sniffKv.containsKey("refresh_token")) {
                z = true;
            }
        }
        if (z && this.pendingAutorun && LocalProxy.listening()) {
            log("⏱ 12 秒没等到续期令牌 —— 用刚抓到的 uid+token 直接开跑。");
            onIdentityReady("已拿到 uid+token（本轮没有续期令牌）");
        }
    }

    /* renamed from: lambda$onSniffedResp$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m92lambda$onSniffedResp$0$comledaotesterMainActivity(String str, String str2, String str3) {
        this.identCache = Ledao.sanitizeIdent(str);
        persistIdentCache();
        refreshIdentBox();
        log("  ★ 响应里拿到新令牌（" + str2 + "）：" + str3);
        StringBuilder sb = new StringBuilder("✅ 已拿到最新令牌（");
        sb.append(str3);
        sb.append("）");
        setStatus(sb.toString());
    }

    /* renamed from: lambda$persistIdent$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m93lambda$persistIdent$0$comledaotesterMainActivity(String str) {
        this.identCache = Ledao.sanitizeIdent(str);
        persistIdentCache();
        refreshIdentBox();
    }

    /* renamed from: lambda$previewFacePhoto$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m94lambda$previewFacePhoto$0$comledaotesterMainActivity(AlertDialog[] alertDialogArr, String str, View view) {
        AlertDialog alertDialog = alertDialogArr[0];
        if (alertDialog != null) {
            alertDialog.dismiss();
        }
        repairFacePhoto(str);
    }

    /* renamed from: lambda$previewFacePhoto$1$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m95lambda$previewFacePhoto$1$comledaotesterMainActivity(AlertDialog[] alertDialogArr, String str, View view) {
        AlertDialog alertDialog = alertDialogArr[0];
        if (alertDialog != null) {
            alertDialog.dismiss();
        }
        useFaceOkPhoto(str);
    }

    /* renamed from: lambda$previewFacePhoto$2$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m96lambda$previewFacePhoto$2$comledaotesterMainActivity(String str, DialogInterface dialogInterface, int i) {
        pickFacePhoto(str);
    }

    /* renamed from: lambda$previewFacePhoto$3$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m97lambda$previewFacePhoto$3$comledaotesterMainActivity(String str, DialogInterface dialogInterface, int i) {
        deleteFacePhoto(str);
    }

    /* renamed from: lambda$refreshTermStats$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m98lambda$refreshTermStats$0$comledaotesterMainActivity(String str) {
        int i;
        log("[学期] 线程已启动，准备请求 beforeRunV260");
        try {
            Ledao ledao = new Ledao(this);
            ledao.parseIdentity(str);
            JSONObject callReadOnly = ledao.callReadOnly("Run2/beforeRunV260", null, 2, true);
            JSONObject optJSONObject = callReadOnly.optJSONObject("data");
            if (optJSONObject != null) {
                try {
                    i = Integer.parseInt(optJSONObject.optString("term_num", "").trim());
                } catch (Throwable unused) {
                    i = -1;
                }
                onTermStats(i, optJSONObject.has("total_num") ? optJSONObject.optInt("total_num", -1) : -1);
                /* ★ v5.0.46：累计条数 / 总里程 / 本周里程（beforeRunV260 回包自带） */
                try {
                    String tl = optJSONObject.optString("total_log_num", "").trim();
                    String td = optJSONObject.optString("total_distance", "").trim();
                    String wk = "";
                    JSONObject wd = optJSONObject.optJSONObject("weekData");
                    if (wd != null) {
                        wk = wd.optString("total", "").trim();
                    }
                    StringBuilder eb = new StringBuilder();
                    if (td.length() > 0) eb.append("本学期 ").append(td).append(" km");
                    if (tl.length() > 0) {
                        if (eb.length() > 0) eb.append(" · ");
                        eb.append("累计 ").append(tl).append(" 条");
                    }
                    if (wk.length() > 0) {
                        if (eb.length() > 0) eb.append(" · ");
                        eb.append("本周 ").append(wk).append(" km");
                    }
                    statExtra = eb.toString();
                } catch (Throwable unusedExtra) {
                    statExtra = "";
                }
                try {
                    SchoolRule sr = SchoolRule.parse(optJSONObject);
                    /* 带刷脸三个值的就是实拉证据 → 连证据一起存；不带就只刷面板，别把旧证据盖掉 */
                    if (sr.hasFaceFlags) {
                        sr.live = true;
                        sr.save(this);
                    } else {
                        sr.saveView(this);
                    }
                    for (String ruleLine : sr.panel().split("\n")) {
                        log(ruleLine);
                    }
                    log("[规则] 已记住本校规则，换学校只要重新提取一次令牌");
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            updateZoneBtn();
                            updateFaceUploadBtn();
                            updateFaceBtns();
                            refreshTermBox();
                            if (tvIdentBrief != null) tvIdentBrief.setText(identStatusText());
                            /* ★ v5.0.46：令牌一生效、规则一拿到就立刻刷新主页面地图（之前只刷按钮不刷地图） */
                            try {
                                routeOpen = true;
                                applyRouteOpen();
                                applyRuleToUi();
                                if (map != null) {
                                    map.post(new Runnable() {
                                        @Override
                                        public void run() {
                                            try {
                                                map.fitRoute();
                                                map.invalidate();
                                                drawPreviewRoute();
                                            } catch (Throwable unused) {
                                            }
                                        }
                                    });
                                }
                            } catch (Throwable mapErr) {
                                log("[地图] 规则更新后刷新失败：" + Err.one(mapErr));
                            }
                        }
                    });
                } catch (Throwable ruleErr) {
                    log("[规则] 解析失败（不影响跑步）：" + Err.one(ruleErr));
                }
            } else {
                int code = callReadOnly == null ? -1 : callReadOnly.optInt("status");
                log("[学期] 取学期次数没成功（status=" + code
                        + "，info=" + (callReadOnly == null ? "无响应" : callReadOnly.optString("info", "")) + "）");
                if (code == 101 || code == 102) {
                    /* 这枚令牌已经被顶掉了：官方 App 那边也会弹「服务器开了点小差」。
                       不早点说清楚，用户会以为是抓包/网络的问题，跑到一半才掉线。 */
                    log("❌ 令牌已失效（status=" + code + "）：这个账号在别处登录过，这枚令牌作废了。"
                            + "去「步道乐跑」重新进一次（让它自己登录到首页），再回来点「📲 提取令牌」—— 抓完别再去开它，一开它就会换新令牌把刚抓的顶掉");
                    setStatus("❌ 令牌已失效（" + code + "）—— 去步道乐跑重新登录，再回来提取令牌");
                }
                useFallbackRule();
            }
        } catch (Throwable th) {
            log("[学期] 取学期次数出错（不影响跑步）：" + Err.one(th));
            useFallbackRule();
        }
    }

    /** 实时接口没拿到 → 优先继续用「上次实拉的那份」；真没有才用 APK 内置的同校规则 */
    private void useFallbackRule() {
        try {
            /* ★ 别拿内置兜底去盖掉上次实拉的那份 —— 那份是服务端真实返回值，
               尤其刷脸那三个开关（is_register_face / is_check_face / is_face），
               盖掉之后这一场就没证据判「本校到底注册没注册刷脸服务」了。 */
            SchoolRule cached = SchoolRule.loadFaceEvidence(this);
            if (cached != null) {
                for (String ruleLine : cached.panel().split("\n")) {
                    log(ruleLine);
                }
                log("[规则] 实时规则这次没拿到 → 继续用上次实拉的那份（含服务端回的刷脸值），不用内置兜底覆盖");
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        updateZoneBtn();
                    }
                });
                return;
            }
            SchoolRule fb = SchoolRule.loadFallback(this);
            if (fb == null) {
                log("[规则] 没有可用的兜底（本校还没拉成功过）—— 地图先空着，等接口通了自动补齐");
                return;
            }
            fb.saveView(this);
            for (String ruleLine : fb.panel().split("\n")) {
                log(ruleLine);
            }
            log("⚠ [规则] 实时规则没拿到（原因看上面 status 那一行）→ 只显示「内置默认（非实拉）」；没有跑区/打卡点/刷脸证据，不能起跑，请重新提取令牌");
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    updateZoneBtn();
                    if (tvIdentBrief != null) tvIdentBrief.setText(identStatusText());
                }
            });
        } catch (Throwable th) {
            log("[规则] 兜底也失败（不影响跑步）：" + Err.one(th));
        }
    }

    /* renamed from: lambda$repairFacePhoto$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m99lambda$repairFacePhoto$0$comledaotesterMainActivity(File file, File file2, String str) {
        try {
            byte[] readFileBytes = readFileBytes(file);
            if (readFileBytes == null) {
                log("!! 这张照片读不完整，没动它 —— 重新选一张更稳");
                return;
            }
            Ledao.FaceFix faceJpegFix = Ledao.faceJpegFix(readFileBytes);
            if (faceJpegFix == null) {
                log(Ledao.jpegDiag(readFileBytes).length() == 0 ? "🔧 这张照片结构上没毛病（没有可修的地方）" : "🔧 这张照片本地修不了：连解码器都解不出一帧图 —— 只能换一张");
                log("   " + Ledao.jpegDiag(readFileBytes));
                this.ui.post(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda110
                    @Override // java.lang.Runnable
                    public final void run() {
                        MainActivity.this.m100lambda$repairFacePhoto$1$comledaotesterMainActivity();
                    }
                });
                return;
            }
            if (!file2.exists() || file2.length() == 0) {
                copyFile(file, file2);
            }
            FileOutputStream fileOutputStream = new FileOutputStream(file);
            fileOutputStream.write(faceJpegFix.bytes, 0, faceJpegFix.bytes.length);
            fileOutputStream.close();
            if (this.ledao != null) {
                this.ledao.resetFaceState();
            }
            log(String.format(Locale.US, "✅ 「%s」那张已修复：%d KB → %d KB%s", slotLabel(str), Integer.valueOf(readFileBytes.length / 1024), Integer.valueOf(faceJpegFix.bytes.length / 1024), faceJpegFix.lossy ? "（重新编码过，画质略有损失）" : "（无损，图片本体没动）"));
            log("   修的内容：" + faceJpegFix.note);
            log("   原图留在 files/" + file2.getName() + "（想删就用「删除」那颗，一起删掉）。");
            this.ui.post(new MainActivity$$ExternalSyntheticLambda2(this));
        } catch (Throwable th) {
            logFail("修复人脸照片", th);
        }
    }

    /* renamed from: lambda$repairFacePhoto$1$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m100lambda$repairFacePhoto$1$comledaotesterMainActivity() {
        Toast.makeText(this, "这张修不了，换一张吧", 1).show();
    }

    /* renamed from: lambda$runSelfTest$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m101lambda$runSelfTest$0$comledaotesterMainActivity(long j) {
        String str;
        while (!SniffGuard.alive && System.currentTimeMillis() - j < MiniWindow.STOP_ARM_MS) {
            try {
                Thread.sleep(200L);
            } catch (Throwable th) {
                log("[自检] ①②这两步出错：" + Err.one(th));
                return;
            }
        }
        long currentTimeMillis = System.currentTimeMillis() - j;
        if (SniffGuard.alive) {
            str = "在跑 ✅（等了 " + currentTimeMillis + " ms 才起来，属正常）";
        } else {
            str = "3 秒了还没起来 ❌（常驻通知 id=8801；多半是被系统的后台限制拦了）";
        }
        log("[自检] ①前台服务：" + str);
        RunLog.start(getFilesDir(), "[自检] background " + String.valueOf(new Date()));
        RunLog.append("[自检] 这一行应该能在 files/run.log 里看到");
        String str2 = RunLog.active() ? "可写 ✅" : "写不了 ❌";
        log("[自检] ②运行日志落盘：" + str2 + "  " + new File(getFilesDir(), RunLog.NAME).getAbsolutePath());
    }

    /* renamed from: lambda$runSelfTest$1$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m102lambda$runSelfTest$1$comledaotesterMainActivity() {
        RunLog.stop();
        SniffGuard.runMode = false;
        SniffGuard.setText(this, null);
        log("[自检] 结论：后台运行这条路由 ①前台服务 ②日志落盘 两段组成 ——上面两行全 ✅ 才算通。跑步时它们会在开跑那一瞬间自动挂上，收尾自动放开。");
    }

    /* renamed from: lambda$runSelfTest$2$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m103lambda$runSelfTest$2$comledaotesterMainActivity() {
        setRunScreenOn(false);
        log("[自检] 12 秒到，解锁：".concat(keepScreenOn() ? "还锁着 ❌" : "已解锁 ✅"));
    }

    /* renamed from: lambda$runSelfTest$3$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m104lambda$runSelfTest$3$comledaotesterMainActivity(int i) {
        String str;
        refreshPreviewRoute();
        Locale locale = Locale.CHINA;
        Integer valueOf = Integer.valueOf(i);
        Double valueOf2 = Double.valueOf(this.planKm);
        int[] iArr = this.planPair;
        if (iArr == null || iArr.length == 0) {
            str = "?";
        } else {
            StringBuilder pb = new StringBuilder();
            for (int k = 0; k < iArr.length; k++) {
                if (k > 0) {
                    pb.append(" / ");
                }
                pb.append(iArr[k] + 1);
            }
            str = pb.toString();
        }
        log(String.format(locale, "[自检] 第 %d 次换路线 → %.1f 公里 · 必过打卡点 %s（种子 %d）", valueOf, valueOf2, str, Long.valueOf(this.planSeed)));
    }

    /* renamed from: lambda$runSelfTest$4$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m105lambda$runSelfTest$4$comledaotesterMainActivity() {
        onFaceInvalid(14.0d, 34.0d);
    }

    /* renamed from: lambda$runSelfTest$5$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m106lambda$runSelfTest$5$comledaotesterMainActivity() {
        onFaceInvalid(31.0d, 34.0d);
    }

    /* renamed from: lambda$runSelfTest$6$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m107lambda$runSelfTest$6$comledaotesterMainActivity() {
        onFaceDone(34.0d, true, 1, "人脸验证成功！");
    }

    /* renamed from: lambda$runSelfTest$7$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m108lambda$runSelfTest$7$comledaotesterMainActivity() {
        Alerts.hideBeacon(this.rootFrame, "face", 0L);
        MiniWindow.noteFace("");
        log("[自检] 三步走完，卡片已收起");
    }

    /* renamed from: lambda$runSelfTest$8$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m109lambda$runSelfTest$8$comledaotesterMainActivity() {
        log("[自检] ③窗口真的挂上去了吗：".concat(MiniWindow.shown() ? "在屏幕上 ✅（window tag=ledao-mini）" : "没挂上 ❌ —— 看 logcat 里「[小窗] 没显示出来」那一行"));
        log("[自检] 结论：它就是个普通悬浮窗，靠「切走时系统眼里我们还有可见窗口」来躲开冻结；拖得动、点 － 收起、点 ⤢ 回助手、点「停」要按两下才真停。");
    }

    /* renamed from: lambda$runSelfTest$9$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m110lambda$runSelfTest$9$comledaotesterMainActivity() {
        Alerts.flushPending(this, new MainActivity$$ExternalSyntheticLambda27(this));
    }

    /* renamed from: lambda$setStatus$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m111lambda$setStatus$0$comledaotesterMainActivity(String str) {
        TextView textView = this.tvStatus;
        if (textView != null) {
            textView.setText(str);
            styleStatusNote(textView, str);
        }
    }

    /* renamed from: lambda$showDupFaceDialog$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m112lambda$showDupFaceDialog$0$comledaotesterMainActivity(String str, DialogInterface dialogInterface, int i) {
        openFaceUpload();
    }

    /* renamed from: lambda$showSameFaceDialog$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m113lambda$showSameFaceDialog$0$comledaotesterMainActivity(String str, DialogInterface dialogInterface, int i) {
        pickFacePhoto(str);
    }

    /* JADX WARN: Multi-variable type inference failed */
    /* renamed from: lambda$startRun$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m114lambda$startRun$0$comledaotesterMainActivity(Ledao ledao, double d, boolean z, double d2, double d3) {
        Handler handler;
        Runnable runnable;
        long currentTimeMillis = 0L;
        File findSame = null;
        String dupSlotKey = "";
        RUN_ACTIVE = true;
        RUN_LEDAO = ledao;
        try {
            if (!SniffGuard.alive) {
                SniffGuard.start(this);
            }
            SniffGuard.runMode = true;
            SniffGuard.setText(this, "准备起跑…（请保持屏幕亮着）");
            RunLog.start(getFilesDir(), String.format(Locale.US, "══════ 本场开始 %s  目标 %.2f km ══════", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date()), Double.valueOf(d)));
            long currentTimeMillis2 = System.currentTimeMillis();
            while (!SniffGuard.alive && System.currentTimeMillis() - currentTimeMillis2 < MiniWindow.STOP_ARM_MS) {
                try {
                    Thread.sleep(200L);
                } catch (InterruptedException unused) {
                }
            }
            long currentTimeMillis3 = System.currentTimeMillis() - currentTimeMillis2;
            log("★ 后台运行已就绪：");
            log("   · 前台服务：" + (SniffGuard.alive ? "在跑 ✅（等了 " + currentTimeMillis3 + " ms，异步起的属正常）" : "没起来 ❌ —— 切走以后系统随时可能清掉助手"));
            log("   · 屏幕常亮：" + (z ? "已锁住 ✅ —— 助手在前台时屏幕不会自己灭" : "没锁上 ❌ —— 屏幕到点会自己灭，那一会儿进程可能被冻"));
            log("   · 日志落盘：files/run.log（" + (RunLog.active() ? "可写 ✅" : "写不了 ❌") + "）");
            log("   · 机型 " + Build.MANUFACTURER + " " + Build.MODEL + " / Android " + Build.VERSION.RELEASE);
            log("   · 迷你小窗：" + (MiniWindow.allowed(this) ? MiniWindow.prefOn(this) ? "已就绪 ✅ —— 切走时右上角出现小窗，数字一直在动就说明没被冻" : "有权限，但你自己关掉了（想开：首页「📌 迷你小窗」）" : "没用上 ❌ —— 还没给「悬浮窗」权限，切走后只能靠前台服务（首页「📌 迷你小窗」点一下就能开）"));
            log("   跑步期间**请让助手留在前台、屏幕亮着**：屏幕一灭，系统随时可能把整个进程冻住（这一版不再尝试「灭屏后继续跑」）。唯独别从最近任务里把助手划掉 —— 划掉只是关掉这扇窗，跑步照跑。");
            log("   ★ 万一系统还是把助手冻住了（日志里会出现「⚠ 系统把助手冻住了 X 秒」）：那段时间**照常算用时**、里程按当时速度补回来，轨迹上会留一段没有采样点的直线缺口（真机 GPS 断档同形状）；冻得太久会把配速拖出 180~480 的窗口、那一场就不计分了。");
        } catch (Throwable th) {
            log("⚠ 后台运行那两件套没挂全（不影响跑步）：" + String.valueOf(th));
        }
        try {
            try {
                currentTimeMillis = System.currentTimeMillis();
                if (!faceOn()) {
                    logFace("🧑 服务端说本校没有刷脸服务 —— 这一场不查人脸查重、不传任何人脸照");
                } else {
                    /* ★ v5.0.28（1.6）：按规则的全部槽位（跑前 / 跑中×N / 跑后）查重 */
                    java.util.List<FaceSlots.Slot> slots = FaceSlots.plan(SchoolRule.loadFaceEvidence(this));
                    for (int fi = 0; fi < slots.size(); fi++) {
                        FaceSlots.Slot fs = slots.get(fi);
                        File ff = FaceSlots.file(this, fs.key);
                        if (!ff.isFile() || ff.length() == 0) continue;
                        File hit = FaceVault.findSame(getFilesDir(), ff, currentTimeMillis);
                        if (hit != null) {
                            findSame = hit;
                            dupSlotKey = fs.key;
                            break;
                        }
                    }
                }
            } catch (Throwable unused2) {
                return;
            }
        } catch (Throwable th2) {
            try {
                String one = Err.one(th2);
                String full = Err.full(th2);
                log("");
                log("❌ 跑步线程整个挂掉了：" + one);
                for (String str2 : full.split("\n")) {
                    log(str2);
                }
                this.ui.post(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda119
                    @Override // java.lang.Runnable
                    public final void run() {
                        MainActivity.this.m118lambda$startRun$4$comledaotesterMainActivity();
                    }
                });
                reportError("跑步中途出错了，已经停下", "出错位置：" + (Err.where(th2).length() > 0 ? Err.where(th2) : "（不在本工程代码里）") + "\n原因：" + Err.hint(th2), "先原样再点一次「▶ 开始跑步」—— 有些错误是服务端偶发的，重跑就好。\n如果每次都停在同一个地方，点下面的按钮复制日志，发到 QQ 3855962053。");
                RUN_ACTIVE = false;
                RUN_LEDAO = null;
                RUN_WORKER = null;
                if (FACE_USED_THIS_RUN) {
                    FACE_USED_THIS_RUN = false;
                    try {
                        wipeFacePhotos("本场结束");
                    } catch (Throwable unused3) {
                    }
                }
                RunLog.stop();
                SniffGuard.runMode = false;
                SniffGuard.setText(this, null);
                MiniWindow.demoMode = false;
                if (MiniWindow.shown()) {
                    MiniWindow.hide();
                }
                handler = this.ui;
                runnable = new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda116
                    @Override // java.lang.Runnable
                    public final void run() {
                        MainActivity.this.m119lambda$startRun$5$comledaotesterMainActivity();
                    }
                };
            } finally {
            }
        }
        if (findSame == null) {
            log("🗂 起跑查重：留存库里最近 10 天共 " + FaceVault.count(getFilesDir(), currentTimeMillis)
                    + " 张，本场全部人脸槽（跑前 / 途中 / 跑后）都没重复 ✅（耗时 "
                    + (System.currentTimeMillis() - currentTimeMillis) + " ms）");
            if (prepareSession(ledao)) {
                persistIdent(ledao);
                MiniWindow.setTickSec(TICK_SEC);
                double[] dArr = routeStart();
                final Ledao.Result run = ledao.run(d, d2, d3, TICK_SEC, dArr[0], dArr[1]);
                if (run.distance != null && run.distance.length() > 0) {
                    if (faceOn()) {
                        FACE_USED_THIS_RUN = true;
                        archiveFaces("这一场真跑出了里程");
                    }
                }
                persistIdent(ledao);
                this.ui.post(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda118
                    @Override // java.lang.Runnable
                    public final void run() {
                        MainActivity.this.m117lambda$startRun$3$comledaotesterMainActivity(run);
                    }
                });
                RUN_ACTIVE = false;
                RUN_LEDAO = null;
                RUN_WORKER = null;
                if (FACE_USED_THIS_RUN) {
                    FACE_USED_THIS_RUN = false;
                    try {
                        wipeFacePhotos("本场结束");
                    } catch (Throwable unused4) {
                    }
                }
                RunLog.stop();
                SniffGuard.runMode = false;
                SniffGuard.setText(this, null);
                MiniWindow.demoMode = false;
                if (MiniWindow.shown()) {
                    MiniWindow.hide();
                }
                handler = this.ui;
                runnable = new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda116
                    @Override // java.lang.Runnable
                    public final void run() {
                        MainActivity.this.m119lambda$startRun$5$comledaotesterMainActivity();
                    }
                };
            } else {
                final String str3 = this.lastPrepareError;
                this.ui.post(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda117
                    @Override // java.lang.Runnable
                    public final void run() {
                        MainActivity.this.m116lambda$startRun$2$comledaotesterMainActivity(str3);
                    }
                });
                RUN_ACTIVE = false;
                RUN_LEDAO = null;
                RUN_WORKER = null;
                if (FACE_USED_THIS_RUN) {
                    FACE_USED_THIS_RUN = false;
                    try {
                        wipeFacePhotos("本场结束");
                    } catch (Throwable unused5) {
                    }
                }
                RunLog.stop();
                SniffGuard.runMode = false;
                SniffGuard.setText(this, null);
                MiniWindow.demoMode = false;
                if (MiniWindow.shown()) {
                    MiniWindow.hide();
                }
                handler = this.ui;
                runnable = new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda116
                    @Override // java.lang.Runnable
                    public final void run() {
                        MainActivity.this.m119lambda$startRun$5$comledaotesterMainActivity();
                    }
                };
            }
            handler.post(runnable);
            log("★ 后台运行已收尾：日志留在 files/run.log；屏幕常亮已解除");
            /* ★ 2026-11-26：这一行是补上来的 —— 反编译时这段 if 的「else」被抹平了，
               结果不管是「跑完了」还是「准备失败」，代码都会继续往下走到查重分支，
               每次都额外弹一句「起跑查重撞上了（留存库 0 张）」，白挨一次误报。 */
            return;
        }
        final String str = dupSlotKey.length() > 0 ? dupSlotKey : SLOT_PRE;
        final String when = FaceVault.when(findSame);
        final int count = FaceVault.count(getFilesDir(), currentTimeMillis);
        log("⚠ 起跑查重撞上了：「" + slotNameOf(str) + "」这张和留存库里 " + when + " 那一场留的是同一张 —— 本场**不开跑**");
        StringBuilder sb = new StringBuilder();
        sb.append("   留存库（最近 10 天，共 ");
        sb.append(count);
        sb.append(" 张）：换一张没在最近用过的照片，再点「▶ 开始跑步」。");
        log(sb.toString());
        this.ui.post(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda115
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.m115lambda$startRun$1$comledaotesterMainActivity(str, when, count);
            }
        });
        RUN_ACTIVE = false;
        RUN_LEDAO = null;
        RUN_WORKER = null;
        if (FACE_USED_THIS_RUN) {
            FACE_USED_THIS_RUN = false;
            try {
                wipeFacePhotos("本场结束");
            } catch (Throwable unused6) {
            }
        }
        RunLog.stop();
        SniffGuard.runMode = false;
        SniffGuard.setText(this, null);
        MiniWindow.demoMode = false;
        if (MiniWindow.shown()) {
            MiniWindow.hide();
        }
        handler = this.ui;
        runnable = new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda116
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.m119lambda$startRun$5$comledaotesterMainActivity();
            }
        };
        handler.post(runnable);
        log("★ 后台运行已收尾：日志留在 files/run.log；屏幕常亮已解除");
    }

    /* renamed from: lambda$startRun$1$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m115lambda$startRun$1$comledaotesterMainActivity(String str, String str2, int i) {
        setRunBtn(false);
        setStatus("⚠ 照片重复了 —— 这一场没开跑，换一张再点「▶ 开始跑步」");
        showDupFaceDialog(str, str2, i);
    }

    /* renamed from: lambda$startRun$2$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m116lambda$startRun$2$comledaotesterMainActivity(String str) {
        RUN_ACTIVE = false;
        RUN_LEDAO = null;
        setRunBtn(false);
        log("");
        int deadCode = (str != null && str.contains("101") && !str.contains("102")) ? 101 : 102;
        TokenLease.markDead(deadCode, "开跑时令牌失效");
        log("⚠ 手上的令牌已作废（" + str + "）");
        log("   → 请按下面三步走：① 打开一次步道乐跑（进到首页就行）  ② 切回来点「📲 提取令牌」  ③ 再点「▶ 开始跑步」");
        setStatus("❌ 令牌失效了 —— 请按弹窗里的三步重新取一次身份");
        reportError("身份被顶掉了，需要重新取一次", "手上的令牌已经被服务端判失效（" + str + "）。\n最常见的原因：步道乐跑在后台把会话刷走了—— 它是单会话登录，两边同时在线就会互相顶。", "① 打开一次步道乐跑（正常登录、进到首页就行）\n② 切回助手，点「📲 提取令牌」\n③ 抓完再点「▶ 开始跑步」");
    }

    /* renamed from: lambda$startRun$3$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m117lambda$startRun$3$comledaotesterMainActivity(Ledao.Result result) {
        String str;
        StringBuilder sb;
        String str2;
        log("");
        log("========== 结果 ==========");
        if (result.ok) {
            str = result.message;
            sb = new StringBuilder("✅ ");
        } else {
            str = result.message;
            sb = new StringBuilder("❌ ");
        }
        sb.append(str);
        log(sb.toString());
        if (result.recordId.length() > 0) {
            log("record_id = " + result.recordId);
        }
        if (result.distance.length() > 0) {
            log("里程/用时 = " + result.distance + " km / " + result.usedTime + " 秒");
        }
        if (result.detail.length() > 0) {
            log("明细: " + result.detail);
        }
        if (result.ok) {
            str2 = "✅ 完成，record_id=" + result.recordId;
        } else {
            str2 = "❌ " + result.message;
        }
        setStatus(str2);
        setRunBtn(false);
        Toast.makeText(LIVE != null ? LIVE : this, result.ok ? "跑步记录创建成功" : "未成功，请看日志", 1).show();
        if (!result.ok && !result.reported && !result.message.contains("已手动停止")) {
            String[] advise = Err.advise(result.message);
            Alerts.error(LIVE != null ? LIVE : this, advise[0], advise[1], advise[2], new MainActivity$$ExternalSyntheticLambda27(this));
        }
        if (result.frozenSec >= 10) {
            log("★ 这一场系统冻了 " + result.frozenSec + " 秒 —— 用时如实计入、里程按当时速度补回，轨迹上对应几处没有采样点的缺口（见上面那几行「⚠ 系统把助手冻住了」）");
            if (result.ok) {
                MainActivity mainActivity = LIVE != null ? LIVE : this;
                Alerts.error(mainActivity, "后台被系统冻住了 " + result.frozenSec + " 秒（这一场照常跑完了）", "跑步期间系统把助手整进程冻住了 " + result.frozenSec + " 秒：前台服务和常驻通知都还在（所以看着像在跑），但那段时间一条指令都没执行 —— 既没有日志，也没有采样点。\n现在的处理是**如实记账**：这段秒数照常算进用时，里程按当时的速度补回来，轨迹上留一段直线缺口（真机 GPS 断档同形状）。\n如果冻得太久（比如十几二十分钟），配速会被拖出 180~480 s/km 的窗口，那一场就不计分了 —— 这不是轨迹或打卡的问题。", "① 到首页点「📌 迷你小窗」，把「悬浮窗」权限开上 ——切走时右上角会挂个小窗（有可见窗口的进程，系统一般不冻）；\n② 还不行就在那个向导里点第 ④ 个按钮，把助手的「自启动 / 关联启动 / 后台活动」全部打开（不同机型叫法不同，页面会直接跳过去）；\n③ 之后再跑一场看看：日志里不再出现「⚠ 系统把助手冻住了」就稳了。", new MainActivity$$ExternalSyntheticLambda27(this));
            }
        }
        if (result.ok) {
            /* 一件一废：这一场成功 → 这条线 + 这两个打卡点当场记成「已用」并作废，
               下一场不重画就跑不了（打卡点也必须换） */
            try {
                List<double[]> linePts = this.sketchPath == null ? null : this.sketchPath.pts;
                RouteUsed.mark(this, this.planKm, this.planPair, linePts);
                RouteStore.wipe(this);
                StringBuilder psb = new StringBuilder();
                if (this.planPair != null) {
                    for (int k = 0; k < this.planPair.length; k++) {
                        if (k > 0) {
                            psb.append('、');
                        }
                        psb.append('#').append(this.planPair[k] + 1);
                    }
                }
                log(String.format(Locale.CHINA,
                        "[路线] ✅ 这一场成功 → 当场作废：%.2f 公里 · 报点 %s（下一场需重新画线；同点/同线也可以）",
                        Double.valueOf(this.planKm), psb.length() == 0 ? "（无）" : psb.toString()));
            } catch (Throwable th) {
                log("[路线] 记「已用」失败：" + Err.one(th));
            }
            this.planDead = true;
            this.sketchPath = null;
            this.planPath = null;
            this.planKm = 0.0d;
            this.planPair = null;
            this.planIds = null;
            this.planCpN = null;
            this.planSeed = 0L;
        }
        this.map.clearTrace();
        drawPreviewRoute();
        refreshTermStats("跑完一局");
        if (result.ok) {
            Cloud.onRunDone(this);
        }
    }

    /* renamed from: lambda$startRun$4$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m118lambda$startRun$4$comledaotesterMainActivity() {
        setStatus("❌ 跑步中途出错，已停止");
    }

    /* renamed from: lambda$startRun$5$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m119lambda$startRun$5$comledaotesterMainActivity() {
        setRunScreenOn(false);
    }

    /* renamed from: lambda$startVpnAndProxy$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m120lambda$startVpnAndProxy$0$comledaotesterMainActivity() {
        if (ProxyVpn.running) {
            this.vpnMode = true;
            log("★ VPN 已建立 —— 步道乐跑的流量会走到本机代理");
            log("  系统代理栏位保持「无」→ isWifiProxy 仍是 false ✅");
            if (startProxyCore()) {
                maybeAutoOpenLedao();
                return;
            }
            log("!! 本机代理没起来 —— 立刻断开 VPN，免得全机断网（否则步道乐跑会报「服务器异常」）");
            stopVpnIfAny();
            return;
        }
        log("!! VPN 没能建立（" + ProxyVpn.lastError + "）");
        startSniffViaSystemProxy();
    }

    /* renamed from: lambda$stopSniff$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m121lambda$stopSniff$0$comledaotesterMainActivity(String str) {
        stopVpnIfAny();
        LocalProxy.shutdown();
        this.proxy = null;
        if (RUN_ACTIVE) {
            log("[抓包] 跑步进行中 —— 保命服务继续留着（前台服务撑着进程优先级）");
        } else {
            SniffGuard.stop(this);
        }
        restoreProxy();
        netSelfCheck("抓包收尾");
        updateSniffBtn();
        log("[抓包] 已停止（" + str + "）");
        /* ★ v5.0.25：不是「抓到身份」结束的（用户手动停 / 一直没抓到）→ 复核一次续期：
           手上那份 refresh_token 还能续就重新锁死步道乐跑；续不了就保持未锁（下次重新登录）。 */
        if (!"已拿到完整身份".equals(str)
                && !"只有 uid+token（没有续期令牌）".equals(str)
                && !"身份已更新，准备开跑".equals(str)) {
            AutoLock.verifyThenLock(this, "抓包结束复核（" + str + "）", 800L, null);
        }
    }

    /* renamed from: lambda$toggleDrawer$0$com-ledao-tester-MainActivity, reason: not valid java name */
    /* synthetic */ void m122lambda$toggleDrawer$0$comledaotesterMainActivity() {
        this.drawerHolder.setVisibility(4);
    }

    @Override // com.ledao.univ.Ledao.Log
    public void log(String str) {
        logLine(str, true);
    }

    void logFail(String str, Throwable th) {
        log("      !! " + str + " 失败");
        log("         ├ 位置：" + or(Err.where(th), "(不在本工程代码里)"));
        log("         ├ 原因：" + Err.hint(th));
        log("         └ 原始：" + String.valueOf(th));
    }

    @Override // android.app.Activity
    protected void onActivityResult(int i, int i2, Intent intent) {
        super.onActivityResult(i, i2, intent);
        if (i == RouteSketchActivity.REQ_SKETCH) {
            /* 全屏手绘规划界面的回程：这里以前没有这个分支，画完点「完成」等于白画。 */
            if (i2 != Activity.RESULT_OK || intent == null) {
                log("[规划] 手绘界面直接退出了（没点完成）—— 路线不变");
            } else {
                adoptSketch(intent);
            }
            return;
        }
        if (i == REQ_FACE_PRE || i == REQ_FACE_MID) {
            String str = i == REQ_FACE_MID ? SLOT_MID : SLOT_PRE;
            if (i2 != -1 || intent == null || intent.getData() == null) {
                log("⚠ 没选照片（「" + slotLabel(str) + "」那张没变）");
            } else {
                installFacePhoto(intent.getData(), str);
            }
        }
        if (i == REQ_PICK_AVATAR) {
            if (i2 != -1 || intent == null || intent.getData() == null) {
                log("⚠ 没选头像图");
            } else {
                try {
                    String copyToFiles = copyToFiles(intent.getData(), "avatar.png");
                    getSharedPreferences("ledao", 0).edit().putString(AppPrefs.K_AVATAR, "f:" + copyToFiles).apply();
                    this.map.setAvatarSpec("f:" + copyToFiles);
                    log("[头像] 已用本地图片 " + copyToFiles);
                } catch (Throwable th) {
                    logFail("保存头像", th);
                }
            }
        }
        if (i == REQ_PICK_MARKER) {
            if (i2 != -1 || intent == null || intent.getData() == null) {
                log("⚠ 没选图标图");
            } else {
                try {
                    String copyToFiles2 = copyToFiles(intent.getData(), "marker.png");
                    getSharedPreferences("ledao", 0).edit().putString(AppPrefs.K_MARKER, "f:" + copyToFiles2).putString(AppPrefs.K_CUSTOM, copyToFiles2).apply();
                    this.map.setMarkerSpec("f:" + copyToFiles2);
                    log("[图标] 已用本地图片 " + copyToFiles2);
                } catch (Throwable th2) {
                    logFail("保存图标", th2);
                }
            }
        }
        if (i == REQ_PICK_BG) {
            if (i2 != -1 || intent == null || intent.getData() == null) {
                log("⚠ 没选背景图");
            } else {
                try {
                    getSharedPreferences("ledao", 0).edit().putString(AppPrefs.K_BGIMG, copyToFiles(intent.getData(), "bg.png")).apply();
                    applyTheme();
                    log("[主题] 背景图已换成本地图片");
                } catch (Throwable th3) {
                    logFail("保存背景图", th3);
                }
            }
        }
        if (i == 8801 && this.sniffAfterVpnGrant) {
            this.sniffAfterVpnGrant = false;
            if (i2 == -1) {
                log("✅ VPN 已授权");
                startVpnAndProxy();
            } else {
                log("⚠ 你拒绝了 VPN 授权 —— 改用「系统代理」方式");
                startSniffViaSystemProxy();
            }
        }
    }

    @Override // android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        LIVE = this;
        /* ★ v5.0.22：全量日志先在落盘这一路开好 —— 下面每一行 log() 都会同时写进 files/log_full.log。
           界面那块日志框只留最近 20 万字，复制/导出读的是盘上这份，所以「完整」两个字现在是真的。 */
        LogStore.ensure(getFilesDir());
        AppCtx.init(this);
        // ★ TokenLease：令牌租约要先拿到 Context —— 续期成功要立刻落盘（见 TokenLease 顶部）
        TokenLease.init(this);
        /* ★ v5.0.24：令牌保活常驻前台服务 + JobScheduler 兜底（每 12 小时自动续一次） */
        try {
            LeaseKeeper.start(this);
            LeaseKeeper.schedule(this);
            AutoLock.probeAsync(this);
        } catch (Throwable leaseErr) {
            Log.e("LedaoTester", "[保活] 启动失败：" + String.valueOf(leaseErr));
        }
        this.drawerW = dp(280);
        /* 通用版不加载任何「某一所学校」的底图：路网/街道栅格/水系都没有了。
           地图上只放两样东西 —— 本校跑区（涂色）+ 服务端下发的打卡点。 */
        setContentView(buildUI());
        applyTheme();
        SharedPreferences sharedPreferences = getSharedPreferences("ledao", 0);
        /* 刷脸闸门先按「上次实拉的那份」定案：未注册的学校，界面和日志从一开始就不该提人脸 */
        FaceGate.sync(this);
        this.identCache = Ledao.sanitizeIdent(sharedPreferences.getString("ident", ""));
        log("[学期] 启动检查：ident 长度=" + (this.identCache == null ? -1 : this.identCache.length())
                + "，已就绪=" + (this.identCache != null && this.identCache.trim().length() > 0));
        /* 使用统计：只报「学校名称 + 设备指纹哈希」，静默、一天一条、失败无声。
           放在身份读完这一行后面：这时 school_id 已经落地，第一次上报就能带上学校。 */
        Stat.kick(this);
        try {
            if (this.identCache != null && this.identCache.trim().length() > 0) {
                refreshTermStats("进软件");
            }
        } catch (Throwable statsErr) {
            log("[学期] 启动时拉规则失败：" + Err.one(statsErr));
        }
        netSelfCheck("进软件");
        try {
            SchoolRule ruleNow = SchoolRule.load(this);
            if (ruleNow != null && ruleNow.zone != null) {
                log(String.format(Locale.US, "[规则] 已就绪：跑区 lat %.5f~%.5f / lon %.5f~%.5f，配速 %d~%ds/km",
                        ruleNow.zone[2], ruleNow.zone[0], ruleNow.zone[1], ruleNow.zone[3],
                        ruleNow.paceFast, ruleNow.paceSlow));
            } else {
                log("[规则] 还没有本校跑区 —— 点一次「📲 提取令牌」，或等接口通了自动补");
            }
        } catch (Throwable ruleErr2) {
            log("[规则] 启动检查失败：" + Err.one(ruleErr2));
        }
        this.routeOpen = sharedPreferences.getBoolean(AppPrefs.K_ROUTE_OPEN, true);
        applyRouteOpen();
        log("步道乐跑助手 " + Ver.name(this));
        try {
            Campus campusNow = Campus.of(this);
            this.campus = campusNow;
            if (campusNow.has()) {
                log("✅ " + campusNow.describe());
                if (this.map != null) {
                    this.map.setShowNetwork(false);
                    Bitmap zoneBmp = campusNow.zoneMask(96);
                    if (zoneBmp != null) {
                        double zoneDLon = (campusNow.lonRight() - campusNow.lonLeft()) / zoneBmp.getWidth();
                        double zoneDLat = (campusNow.latTop() - campusNow.latBottom()) / zoneBmp.getHeight();
                        this.map.setMask(zoneBmp, campusNow.lonLeft(), campusNow.latTop(), zoneDLon, zoneDLat);
                    }
                    this.map.setBlank(false);
                    showMustOnly(campusNow.cps);
                }
                log("[地图] 本校打卡点共 " + campusNow.cps.size()
                        + " 个；地图上只摆本场必过的那几个，顺路经过的其它点不算 —— 路线自己画（底栏「🗺 规划路线」）");
            } else {
                log("⚠ " + campusNow.source + " —— 点「📲 提取令牌」，地图才有东西可画");
            }
            updateZoneBtn();
        } catch (Throwable campusErr2) {
            log("[地图] 铺跑区/打卡点失败：" + Err.one(campusErr2));
        }
        Err.installCrashHandler(this, this);
        for (String str : Err.crashSummary(this)) {
            log(str);
        }
        log("签名A=MD5(sorted_kv+rDJiNB9j7vD2) · 签名B=MD5(eFoqdHOdDy6ViJ0i+sorted_kv[-mobileDeviceId])");
        log("lpi0=风控令牌 base64(AES-CBC(umid+MD5(timestamp), KEYS[i], IVS[i]))  15组配对表");
        log(Ledao.selfTestLpi0());
        log("------------------------------------------------------------");
        log("★ 直接点「▶ 开始跑步」：会自动取令牌 → 自动开跑 → 自动收尾。");
        SchoolRule rule4cond = null;
        try {
            rule4cond = SchoolRule.load(this);
        } catch (Throwable ignore) {
        }
        log(rule4cond == null
                ? "  计分条件：里程 / 配速 / 必过打卡点数都按本校规则（还没拉到规则 → 点「📲 提取令牌」）"
                : String.format(Locale.CHINA, "  计分条件：≥%.2f km、配速 %d~%d s/km、经过 ≥%d 个打卡点、当天未跑过",
                        Double.valueOf(rule4cond.minKm), Integer.valueOf(rule4cond.paceFast),
                        Integer.valueOf(rule4cond.paceSlow), Integer.valueOf(rule4cond.mustCount())));
        log("");
        log("");
        healStaleProxy();
        new Thread(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda79
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.m77lambda$onCreate$0$comledaotesterMainActivity();
            }
        }, "face-vault-prune").start();
        handleIntent(getIntent());
        refreshIdentBox();
        refreshLeaseBox();
        askNotifyPermission();
        if (LocalProxy.listening()) {
            LocalProxy current = LocalProxy.current();
            this.proxy = current;
            if (current != null) {
                current.setSink(mkSink());
            }
            log("[代理] 上一轮抓包仍在运行 —— 已就地接管（不再重 bind，端口冲突自愈）");
            setStatus("⏳ 抓包进行中 —— 请打开步道乐跑");
        }
        updateSniffBtn();
        /* 刷脸这块不看本地：有没有注册刷脸服务，只看服务端 beforeRunV260 回的那三个值 */
        try {
            FaceGate.sync(this);
            logFace("🧑 本校刷脸 —— " + SchoolRule.faceWhy(this) + (faceOn()
                    ? "。跑前/跑中那两张照片照旧"
                    : (!SchoolRule.faceKnownCached(this)
                            ? "。开跑那一刻按服务端当场回的值定"
                            : (SchoolRule.faceRegisteredCached(this)
                                    ? "。这一场不发任何刷脸包"
                                    : "。这块不启用，也不会往服务端发任何刷脸数据"))));
        } catch (Throwable faceLogErr) {
        }
        /* 上次规划的路线先装回来，再让地图自己铺一遍（不装的话每次进软件都被重新随机掉） */
        restoreSavedPlan();
        showMustOnly(defaultCps());
        this.map.post(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda80
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.m78lambda$onCreate$1$comledaotesterMainActivity();
            }
        });
        this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda81
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.m79lambda$onCreate$2$comledaotesterMainActivity();
            }
        }, 700L);
        String str2 = this.identCache;
        if (str2 == null || str2.trim().length() == 0) {
            log("（身份还是空的）点「📲 提取令牌」去取一次 —— 助手不会自己跳到步道乐跑。");
            setStatus("👋 身份还没取 —— 点「📲 提取令牌」（会带你去步道乐跑取一次）");
            this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda82
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.m81lambda$onCreate$4$comledaotesterMainActivity();
                }
            }, 1400L);
        }
        this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda83
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.m82lambda$onCreate$5$comledaotesterMainActivity();
            }
        }, 1800L);
        this.ui.postDelayed(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda84
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.m83lambda$onCreate$6$comledaotesterMainActivity();
            }
        }, MiniWindow.STOP_ARM_MS);
    }

    @Override // android.app.Activity
    protected void onDestroy() {
        super.onDestroy();
        this.dead = true;
        if (LIVE == this) {
            LIVE = null;
        }
        if (!LocalProxy.listening() || SniffGuard.alive) {
            return;
        }
        LocalProxy.shutdown();
        restoreProxy();
    }

    @Override // com.ledao.univ.Ledao.Log
    public void onFaceDone(final double d, final boolean z, final int i, String str) {
        final MainActivity mainActivity = LIVE != null ? LIVE : this;
        mainActivity.ui.post(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda112
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.lambda$onFaceDone$0(MainActivity.this, z, d, i);
            }
        });
    }

    @Override // com.ledao.univ.Ledao.Log
    public void onFaceInvalid(final double d, final double d2) {
        final MainActivity mainActivity = LIVE != null ? LIVE : this;
        mainActivity.ui.post(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda74
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.lambda$onFaceInvalid$0(MainActivity.this, d, d2);
            }
        });
    }

    @Override // com.ledao.univ.Ledao.Log
    public void onFacePre(final boolean z, final int i, final String str) {
        if (z) {
            FACE_USED_THIS_RUN = true;
            archiveFaces("跑前人脸核验通过");
        }
        final MainActivity mainActivity = LIVE != null ? LIVE : this;
        mainActivity.ui.post(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda46
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.lambda$onFacePre$0(z, mainActivity, i, str);
            }
        });
    }

    @Override // com.ledao.univ.Ledao.Log
    public void onFaceScan(final double d) {
        final MainActivity mainActivity = LIVE != null ? LIVE : this;
        mainActivity.ui.post(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda63
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.lambda$onFaceScan$0(MainActivity.this, d);
            }
        });
    }

    @Override // com.ledao.univ.Ledao.Log
    public void onFlash(final String str, final boolean z) {
        final MainActivity mainActivity = LIVE != null ? LIVE : this;
        mainActivity.ui.post(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda92
            @Override // java.lang.Runnable
            public final void run() {
                Alerts.flash(MainActivity.this.rootFrame, str, z);
            }
        });
    }

    @Override // com.ledao.univ.Ledao.Log
    public void onKeyPoints(List<double[]> list, List<String> list2) {
        final ArrayList arrayList = new ArrayList();
        if (list != null) {
            for (double[] dArr : list) {
                arrayList.add(new double[]{dArr[0], dArr[1]});
            }
        }
        final ArrayList arrayList2 = list2 == null ? new ArrayList() : new ArrayList(list2);
        this.ui.post(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda32
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.m86lambda$onKeyPoints$0$comledaotesterMainActivity(arrayList, arrayList2);
            }
        });
    }

    @Override // android.app.Activity
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (RUN_ACTIVE && intent != null && intent.getBooleanExtra("autorun", false)) {
            log(">> 已有跑步在进行中，忽略本次 autorun");
        } else {
            handleIntent(intent);
        }
    }

    @Override // android.app.Activity
    protected void onPause() {
        super.onPause();
        Alerts.setForeground(false);
    }

    @Override // com.ledao.univ.Ledao.Log
    public void onPlan(List<double[]> list, List<double[]> list2) {
        final ArrayList arrayList = new ArrayList();
        if (list != null) {
            for (double[] dArr : list) {
                arrayList.add(new double[]{dArr[0], dArr[1]});
            }
        }
        final ArrayList arrayList2 = new ArrayList();
        if (list2 != null) {
            for (double[] dArr2 : list2) {
                arrayList2.add(new double[]{dArr2[0], dArr2[1]});
            }
        }
        this.ui.post(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda77
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.m87lambda$onPlan$0$comledaotesterMainActivity(arrayList, arrayList2);
            }
        });
    }

    @Override // android.app.Activity
    protected void onResume() {
        LocalProxy current;
        super.onResume();
        LIVE = this;
        Alerts.setForeground(true);
        Alerts.flushPending(this, new MainActivity$$ExternalSyntheticLambda27(this));
        if (RUN_ACTIVE) {
            setRunBtn(true);
        }
        setRunScreenOn(RUN_ACTIVE);
        migrateLegacyFacePhoto();
        updateFaceBtns();
        updateMiniBtn();
        refreshLeaseBox();
        refreshIdentBox();
        MiniWindow.loadTerm(this);
        restoreRunLog();
        if (RUN_ACTIVE) {
            this.notiAt = 0L;
            SniffGuard.runMode = true;
            log("★ 跑步还在跑（进程没死）—— 界面只是重新接管显示；日志与通知都在，屏幕也重新锁成常亮。");
        }
        if (LocalProxy.listening() && (current = LocalProxy.current()) != null) {
            this.proxy = current;
            current.setSink(mkSink());
            updateSniffBtn();
        }
        Cloud.onResume(this, true ^ RUN_ACTIVE);
    }

    @Override // com.ledao.univ.Ledao.Log
    public /* synthetic */ void onRoute(List list, List list2, double d, double d2, int i) {
        onRoute(list, list2, d, d2, i, -1.0d);
    }

    @Override // com.ledao.univ.Ledao.Log
    public void onRoute(List<double[]> list, List<double[]> list2, final double d, final double d2, final int i, final double d3) {
        final ArrayList arrayList = new ArrayList();
        if (list != null) {
            for (double[] dArr : list) {
                arrayList.add(new double[]{dArr[0], dArr[1]});
            }
        }
        final ArrayList arrayList2 = new ArrayList();
        if (list2 != null) {
            for (double[] dArr2 : list2) {
                arrayList2.add(new double[]{dArr2[0], dArr2[1]});
            }
        }
        this.ui.post(new Runnable() { // from class: com.ledao.univ.MainActivity$$ExternalSyntheticLambda93
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.m88lambda$onRoute$0$comledaotesterMainActivity(i, arrayList, arrayList2, d, d2, d3);
            }
        });
    }

    @Override // android.app.Activity
    protected void onStart() {
        super.onStart();
        if (MiniWindow.shown()) {
            MiniWindow.hide();
            log("[小窗] 回到助手了，右上角小窗先收起（切走会自动再出现）。");
        }
    }

    @Override // android.app.Activity
    protected void onStop() {
        super.onStop();
        try {
            if (MiniWindow.prefOn(this) && MiniWindow.allowed(this)) {
                if (RUN_ACTIVE) {
                    MiniWindow.showRun(this);
                    log("[小窗] 切走了 —— 右上角小窗挂上（数字还在动就说明没被冻）。");
                } else if (MiniWindow.demoMode) {
                    MiniWindow.showDemo(this);
                    log("[小窗] 【自检】切走了 —— 右上角小窗挂上（演示文案）。");
                } else {
                    MiniWindow.showIdle(this);
                    log("[小窗] 切走了（没在跑）—— 右上角挂上「未开跑 / 学期目标 · 已完成」那条，最下面那行时间在跳就说明没被冻。");
                }
            }
        } catch (Throwable th) {
            log("[小窗] 挂小窗失败（不影响跑步）：" + Err.one(th));
        }
    }

    @Override // com.ledao.univ.Ledao.Log
    public void onTermStats(int i, int i2) {
        MiniWindow.noteTerm(this, i, i2);
        log("[学期] " + MiniWindow.termLine());
        refreshTermBox();
    }

    @Override // com.ledao.univ.Ledao.Log
    public void onTick(double d, double d2, long j, int i) {
        MiniWindow.tickRun(d, d2, j, i);
        long currentTimeMillis = System.currentTimeMillis();
        if (currentTimeMillis - this.notiAt < 20000) {
            return;
        }
        this.notiAt = currentTimeMillis;
        String format = String.format(Locale.US, "已跑 %.2f km（路线 %.2f km\uff09\u00b7 %d \u5206 %02d \u79d2 \u00b7 \u5df2\u6253\u5361 %d \u6b21", Double.valueOf(d / 1000.0d), Double.valueOf(d2 / 1000.0d), Long.valueOf(j / 60), Long.valueOf(j % 60), Integer.valueOf(i));
        SniffGuard.setText(this, format);
        setStatus("\ud83c\udfc3 " + format + "\uff08\u540e\u53f0\u8fd0\u884c\u4e2d\uff0c\u522b\u4ece\u6700\u8fd1\u4efb\u52a1\u91cc\u5212\u6389\uff09");
    }

    private static final class RoundOutline extends ViewOutlineProvider {
        private final int radius;

        RoundOutline(int radius) {
            this.radius = radius;
        }

        @Override
        public void getOutline(View view, Outline outline) {
            outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
        }
    }
}
