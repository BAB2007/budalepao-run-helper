package com.ledao.univ;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/* loaded from: classes.dex */
public final class MiniWindow {
    private static final Runnable BEAT = new Runnable() { // from class: com.ledao.univ.MiniWindow.1
        @Override // java.lang.Runnable
        public void run() {
            try {
                if (MiniWindow.shown && MiniWindow.mode.startsWith("idle")) {
                    long currentTimeMillis = System.currentTimeMillis();
                    long j = MiniWindow.lastBeatAt;
                    MiniWindow.lastBeatAt = currentTimeMillis;
                    long staleSec = MiniWindow.staleSec(currentTimeMillis, j);
                    if (staleSec > 0) {
                        MiniWindow.staleMarker = staleSec;
                        MiniWindow.staleUntil = MiniWindow.STALE_KEEP_MS + currentTimeMillis;
                    }
                    if (currentTimeMillis > MiniWindow.staleUntil) {
                        MiniWindow.staleMarker = 0L;
                    }
                    if (MiniWindow.tvTitle != null) {
                        MiniWindow.tvTitle.setText(MiniWindow.idleTitle(MiniWindow.termKnown()));
                    }
                    if (MiniWindow.tvL2 != null) {
                        MiniWindow.tvL2.setText(MiniWindow.termText(MiniWindow.termGoal, MiniWindow.termDone));
                    }
                    if (MiniWindow.tvL3 != null) {
                        MiniWindow.tvL3.setText(MiniWindow.idleClock(currentTimeMillis, MiniWindow.staleMarker));
                    }
                }
            } catch (Throwable unused) {
            }
            if (MiniWindow.beat != null && MiniWindow.shown && MiniWindow.mode.startsWith("idle")) {
                MiniWindow.beat.postDelayed(this, 1000L);
            }
        }
    };
    public static final long BEAT_MS = 1000;
    public static final String IDLE_TITLE = "未开跑";
    public static final String IDLE_TITLE_NO_TERM = "未开跑·数没取到";
    private static final int MARGIN_DP = 6;
    private static final int MAX_DP = 340;
    public static final int MAX_W = 30;
    public static final long RUN_STALE_MARGIN_MS = 4000;
    public static final String RUN_TITLE = "正在跑";
    public static final long STALE_KEEP_MS = 60000;
    public static final long STALE_MAX_SEC = 999;
    public static final long STALE_MS = 6000;
    public static final long STOP_ARM_MS = 3000;
    private static final int TOP_DP = 44;
    public static final String WIN_TAG = "ledao-mini";
    private static final int W_DP = 200;
    private static Handler beat = null;
    private static LinearLayout box = null;
    private static TextView btnBack = null;
    private static TextView btnFold = null;
    private static TextView btnStop = null;
    private static boolean compact = false;
    public static volatile boolean demoMode = false;
    private static volatile boolean demoTerm = false;
    private static volatile String faceNote = "";
    private static long lastBeatAt = 0;
    private static volatile int lastHit = 0;
    private static volatile long lastSecs = 0;
    private static long lastStopTap = 0;
    private static long lastTickAt = 0;
    private static volatile double lastTotalM = 0.0d;
    private static volatile double lastValidM = 0.0d;
    private static volatile String mode = "";
    private static volatile boolean shown = false;
    private static long staleMarker = 0;
    private static long staleUntil = 0;
    private static volatile int termDone = -1;
    private static volatile int termGoal = -1;
    private static volatile long tickMs = 6000;
    private static TextView tvL2;
    private static TextView tvL3;
    private static TextView tvTitle;
    private static View view;
    private static WindowManager wm;

    private MiniWindow() {
    }

    public static boolean allowed(Context context) {
        try {
            if (Build.VERSION.SDK_INT >= 23) {
                return Settings.canDrawOverlays(context);
            }
            return true;
        } catch (Throwable unused) {
            return false;
        }
    }

    private static void apply() {
        if (view == null) {
            return;
        }
        boolean runMode = runMode();
        tvL2.setVisibility(compact ? 8 : 0);
        tvL3.setVisibility(compact ? 8 : 0);
        if (runMode) {
            btnStop.setText("停");
            btnStop.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MiniWindow$$ExternalSyntheticLambda3
                @Override // android.view.View.OnClickListener
                public final void onClick(View view2) {
                    MiniWindow.twoTapStop();
                }
            });
        } else {
            btnStop.setText("✕");
            btnStop.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MiniWindow$$ExternalSyntheticLambda4
                @Override // android.view.View.OnClickListener
                public final void onClick(View view2) {
                    MiniWindow.lambda$apply$1(view2);
                }
            });
        }
    }

    private static void applyWidth(Context context) {
        try {
            int windowWidth = windowWidth(context);
            View view2 = view;
            if (view2 != null && windowWidth > 0) {
                WindowManager.LayoutParams layoutParams = (WindowManager.LayoutParams) view2.getLayoutParams();
                if ((layoutParams == null || layoutParams.width != windowWidth) && layoutParams != null) {
                    layoutParams.width = windowWidth;
                    layoutParams.x = Math.max(0, (context.getResources().getDisplayMetrics().widthPixels - windowWidth) - dp(context, MARGIN_DP));
                    if (wm == null || !shown) {
                        return;
                    }
                    wm.updateViewLayout(view, layoutParams);
                }
            }
        } catch (Throwable unused) {
        }
    }

    private static void build(final Context context) {
        LinearLayout linearLayout = new LinearLayout(context);
        box = linearLayout;
        linearLayout.setOrientation(1);
        box.setPadding(dp(context, MARGIN_DP), dp(context, MARGIN_DP), dp(context, MARGIN_DP), dp(context, MARGIN_DP));
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(-435152364);
        gradientDrawable.setCornerRadius(dp(context, 10));
        gradientDrawable.setStroke(dp(context, 1), -2143301494);
        box.setBackground(gradientDrawable);
        LinearLayout linearLayout2 = new LinearLayout(context);
        linearLayout2.setOrientation(0);
        linearLayout2.setGravity(16);
        TextView textView = new TextView(context);
        tvTitle = textView;
        textView.setTextSize(12.5f);
        tvTitle.setTextColor(Color.parseColor("#EAF6EE"));
        tvTitle.setSingleLine(true);
        linearLayout2.addView(tvTitle, new LinearLayout.LayoutParams(0, -2, 1.0f));
        TextView miniBtn = miniBtn(context, "–");
        btnFold = miniBtn;
        miniBtn.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MiniWindow$$ExternalSyntheticLambda6
            @Override // android.view.View.OnClickListener
            public final void onClick(View view2) {
                MiniWindow.lambda$build$0(view2);
            }
        });
        linearLayout2.addView(btnFold);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
        layoutParams.leftMargin = dp(context, 4);
        TextView miniBtn2 = miniBtn(context, "⤢");
        btnBack = miniBtn2;
        miniBtn2.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.MiniWindow$$ExternalSyntheticLambda7
            @Override // android.view.View.OnClickListener
            public final void onClick(View view2) {
                MiniWindow.openApp(context);
            }
        });
        linearLayout2.addView(btnBack, layoutParams);
        TextView miniBtn3 = miniBtn(context, "停");
        btnStop = miniBtn3;
        miniBtn3.setTextColor(Color.parseColor("#FFCDD2"));
        miniBtn3.setBackground(keyBg(context, Color.parseColor("#7B2D26"), Color.parseColor("#FF8A80")));
        linearLayout2.addView(btnStop, layoutParams);
        box.addView(linearLayout2);
        tvL2 = line(context);
        tvL3 = line(context);
        box.addView(tvL2);
        box.addView(tvL3);
        drag(context, tvTitle);
        view = box;
        render();
        applyWidth(context);
    }

    public static String clock(long j) {
        if (j < 0) {
            j = 0;
        }
        long j2 = j / 3600;
        long j3 = (j % 3600) / 60;
        long j4 = j % 60;
        return j2 > 0 ? String.format(Locale.US, "%d:%02d:%02d", Long.valueOf(j2), Long.valueOf(j3), Long.valueOf(j4)) : String.format(Locale.US, "%02d:%02d", Long.valueOf(j3), Long.valueOf(j4));
    }

    public static String dayClock(long j) {
        long m = MiniWindow$$ExternalSyntheticBackport0.m(j, 1000L) % 86400;
        if (m < 0) {
            m += 86400;
        }
        long offset = (m + ((TimeZone.getDefault().getOffset(j) / 60000) * 60)) % 86400;
        if (offset < 0) {
            offset += 86400;
        }
        return String.format(Locale.US, "%02d:%02d:%02d", Long.valueOf(offset / 3600), Long.valueOf((offset % 3600) / 60), Long.valueOf(offset % 60));
    }

    private static int dp(Context context, int i) {
        return (int) ((i * context.getResources().getDisplayMetrics().density) + 0.5f);
    }

    private static void drag(final Context context, View view2) {
        view2.setOnTouchListener(new View.OnTouchListener() { // from class: com.ledao.univ.MiniWindow.2
            private float dx;
            private float dy;

            @Override // android.view.View.OnTouchListener
            public boolean onTouch(View view3, MotionEvent motionEvent) {
                if (MiniWindow.view == null || MiniWindow.wm == null) {
                    return false;
                }
                WindowManager.LayoutParams layoutParams = (WindowManager.LayoutParams) MiniWindow.view.getLayoutParams();
                int actionMasked = motionEvent.getActionMasked();
                if (actionMasked == 0) {
                    this.dx = motionEvent.getRawX() - layoutParams.x;
                    this.dy = motionEvent.getRawY() - layoutParams.y;
                    return true;
                }
                if (actionMasked != 2) {
                    return false;
                }
                int i = context.getResources().getDisplayMetrics().widthPixels;
                int i2 = context.getResources().getDisplayMetrics().heightPixels;
                layoutParams.x = (int) Math.max(0.0f, Math.min(motionEvent.getRawX() - this.dx, i - MiniWindow.view.getWidth()));
                layoutParams.y = (int) Math.max(0.0f, Math.min(motionEvent.getRawY() - this.dy, i2 - MiniWindow.view.getHeight()));
                try {
                    MiniWindow.wm.updateViewLayout(MiniWindow.view, layoutParams);
                } catch (Throwable unused) {
                }
                return true;
            }
        });
    }

    private static String faceMark() {
        String str = faceNote;
        if (str == null || str.length() == 0) {
            return "";
        }
        return " · " + str;
    }

    public static boolean fits(String str) {
        return width(str) <= 30.0d;
    }

    public static void hide() {
        stopBeat();
        main().post(new Runnable() { // from class: com.ledao.univ.MiniWindow$$ExternalSyntheticLambda1
            @Override // java.lang.Runnable
            public final void run() {
                MiniWindow.lambda$hide$0();
            }
        });
    }

    public static String hitText(int i) {
        return "打卡 " + Math.max(0, i);
    }

    public static String idleClock(long j, long j2) {
        String dayClock = dayClock(j);
        String staleShort = staleShort(j2);
        if (staleShort.isEmpty()) {
            return dayClock;
        }
        return dayClock + " " + staleShort;
    }

    public static String idleClock(long j, long j2, boolean z) {
        return idleClock(j, j2);
    }

    public static String idleTitle(boolean z) {
        return z ? IDLE_TITLE : IDLE_TITLE_NO_TERM;
    }

    public static String kmText(double d, double d2) {
        return String.format(Locale.US, "%.2f / %.2f km", Double.valueOf(d / 1000.0d), Double.valueOf(d2 / 1000.0d));
    }

    static /* synthetic */ void lambda$apply$1(View view2) {
        lastStopTap = 0L;
        hide();
        RunLog.append("[小窗] 用户在小窗上点了 ✕ —— 先收起来（回到助手再切走，它还会自己出现）");
    }

    static /* synthetic */ void lambda$build$0(View view2) {
        boolean z = compact;
        compact = !z;
        btnFold.setText(!z ? "＋" : "–");
        tvL2.setVisibility(compact ? 8 : 0);
        tvL3.setVisibility(compact ? 8 : 0);
    }

    static /* synthetic */ void lambda$hide$0() {
        WindowManager windowManager;
        View view2;
        try {
            if (shown && (windowManager = wm) != null && (view2 = view) != null) {
                windowManager.removeViewImmediate(view2);
            }
        } catch (Throwable unused) {
        }
        shown = false;
    }

    static /* synthetic */ void lambda$noteFace$0(long j, double d, int i, long j2) {
        TextView textView;
        try {
            if (view != null && runMode() && (textView = tvL3) != null) {
                textView.setText(paceText(j, d) + " · " + hitText(i) + staleMark(j2) + faceMark());
            }
        } catch (Throwable unused) {
        }
    }

    static /* synthetic */ void lambda$show$0(String str, Context context) {
        try {
            mode = str;
            lastTickAt = 0L;
            lastBeatAt = 0L;
            if (str.startsWith("idle") && !demoTerm) {
                loadTerm(context);
            }
            if (view == null) {
                build(context);
            }
            apply();
            render();
            if (shown) {
                applyWidth(context);
            } else {
                if (wm == null) {
                    wm = (WindowManager) context.getSystemService("window");
                }
                if (wm == null) {
                    return;
                }
                WindowManager.LayoutParams params = params(context);
                view.setLayoutParams(params);
                applyWidth(context);
                wm.addView(view, params);
                shown = true;
            }
            if (str.startsWith("idle")) {
                startBeat();
            } else {
                stopBeat();
            }
        } catch (Throwable th) {
            Log.e("LedaoTester", "[小窗] 没显示出来：" + String.valueOf(th));
            RunLog.append("[小窗] 没显示出来（" + Err.one(th) + "）");
            shown = false;
        }
    }

    static /* synthetic */ void lambda$tickRun$0(long j, long j2, long j3, double d, double d2, int i) {
        if (view == null || !runMode()) {
            return;
        }
        long staleSecIn = staleSecIn(j, j2, tickMs);
        if (staleSecIn > 0) {
            staleMarker = staleSecIn;
            staleUntil = STALE_KEEP_MS + j;
        }
        if (j > staleUntil) {
            staleMarker = 0L;
        }
        tvTitle.setText(titleText(j3, staleMarker));
        tvL2.setText(kmText(d, d2));
        tvL3.setText(paceText(j3, d) + " · " + hitText(i) + staleMark(staleMarker) + faceMark());
    }

    static /* synthetic */ void lambda$twoTapStop$0() {
        btnStop.setText("停");
        lastStopTap = 0L;
    }

    private static TextView line(Context context) {
        TextView textView = new TextView(context);
        textView.setTextSize(10.5f);
        textView.setTextColor(Color.parseColor("#9FC4AE"));
        textView.setSingleLine(true);
        return textView;
    }

    public static void loadTerm(Context context) {
        if (context == null) {
            return;
        }
        try {
            int i = AppPrefs.sp(context).getInt(AppPrefs.K_TERM_GOAL, -1);
            int i2 = AppPrefs.sp(context).getInt(AppPrefs.K_TERM_DONE, -1);
            if (i >= 0) {
                termGoal = i;
            }
            if (i2 >= 0) {
                termDone = i2;
            }
        } catch (Throwable unused) {
        }
    }

    private static Handler main() {
        return new Handler(Looper.getMainLooper());
    }

    public static List<String> measureSelfTest(Context context, String str) {
        char c;
        boolean[] zArr;
        String[] strArr;
        int i;
        String str2;
        ArrayList arrayList = new ArrayList();
        if (context == null) {
            arrayList.add("拿不到 Context，量不了");
            return arrayList;
        }
        boolean[] zArr2 = {true, true, true, false, false, true};
        if ("miniwinmeasureidle".equals(str)) {
            strArr = new String[]{IDLE_TITLE_NO_TERM, termText(65, 12), idleClock(System.currentTimeMillis(), 0L), idleClock(System.currentTimeMillis(), 999999L)};
            zArr = new boolean[]{true, false, false, false};
            c = 5;
        } else {
            c = 5;
            zArr = zArr2;
            strArr = new String[]{titleText(754L, 0L), titleText(754L, 45L), titleText(32459L, 999999L), kmText(1820.0d, 2200.0d), paceText(754L, 1820.0d) + " · " + hitText(3) + staleMark(999999L), termText(65, 12)};
        }
        try {
            LinearLayout linearLayout = new LinearLayout(context);
            linearLayout.setOrientation(1);
            linearLayout.setPadding(dp(context, MARGIN_DP), dp(context, MARGIN_DP), dp(context, MARGIN_DP), dp(context, MARGIN_DP));
            LinearLayout linearLayout2 = new LinearLayout(context);
            linearLayout2.setOrientation(0);
            linearLayout2.setGravity(16);
            TextView textView = new TextView(context);
            textView.setTextSize(12.5f);
            textView.setSingleLine(true);
            linearLayout2.addView(textView, new LinearLayout.LayoutParams(0, -2, 1.0f));
            LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
            layoutParams.leftMargin = dp(context, 4);
            linearLayout2.addView(miniBtn(context, "–"));
            linearLayout2.addView(miniBtn(context, "⤢"), layoutParams);
            linearLayout2.addView(miniBtn(context, "停"), layoutParams);
            linearLayout.addView(linearLayout2);
            int dp = dp(context, W_DP);
            int makeMeasureSpec = View.MeasureSpec.makeMeasureSpec(0, 0);
            linearLayout.measure(View.MeasureSpec.makeMeasureSpec(dp, 1073741824), makeMeasureSpec);
            int dp2 = dp(context, MARGIN_DP);
            int dp3 = dp(context, MARGIN_DP);
            LinearLayout.LayoutParams layoutParams2 = (LinearLayout.LayoutParams) linearLayout2.getChildAt(0).getLayoutParams();
            int measuredWidth = linearLayout2.getChildAt(1).getMeasuredWidth() + ((LinearLayout.LayoutParams) linearLayout2.getChildAt(1).getLayoutParams()).leftMargin + linearLayout2.getChildAt(2).getMeasuredWidth() + ((LinearLayout.LayoutParams) linearLayout2.getChildAt(2).getLayoutParams()).leftMargin + linearLayout2.getChildAt(3).getMeasuredWidth() + ((LinearLayout.LayoutParams) linearLayout2.getChildAt(3).getLayoutParams()).leftMargin;
            int i2 = (dp - dp2) - dp3;
            int i3 = ((i2 - measuredWidth) - layoutParams2.leftMargin) - layoutParams2.rightMargin;
            int makeMeasureSpec2 = View.MeasureSpec.makeMeasureSpec(i3, Integer.MIN_VALUE);
            int makeMeasureSpec3 = View.MeasureSpec.makeMeasureSpec(i2, Integer.MIN_VALUE);
            Locale locale = Locale.US;
            Integer valueOf = Integer.valueOf(dp);
            Integer valueOf2 = Integer.valueOf(W_DP);
            Float valueOf3 = Float.valueOf(context.getResources().getDisplayMetrics().density);
            Integer valueOf4 = Integer.valueOf(measuredWidth);
            Integer valueOf5 = Integer.valueOf(i3);
            Integer valueOf6 = Integer.valueOf(i2);
            Object[] objArr = new Object[MARGIN_DP];
            objArr[0] = valueOf;
            objArr[1] = valueOf2;
            objArr[2] = valueOf3;
            objArr[3] = valueOf4;
            objArr[4] = valueOf5;
            objArr[c] = valueOf6;
            arrayList.add(String.format(locale, "[量] 窗口 %dpx（%ddp，密度 %.2f）；三个键占掉 %dpx；第一行那格可用 %dpx，第二/三行可用 %dpx", objArr));
            int i4 = 0;
            while (i4 < strArr.length) {
                String str3 = strArr[i4];
                boolean z = zArr[i4];
                textView.setText(str3);
                textView.measure(makeMeasureSpec, makeMeasureSpec);
                int measuredWidth2 = textView.getMeasuredWidth();
                textView.measure(z ? makeMeasureSpec2 : makeMeasureSpec3, makeMeasureSpec);
                int ellipsisCount = textView.getLayout() == null ? -1 : textView.getLayout().getEllipsisCount(0);
                int i5 = (z ? i3 : i2) - measuredWidth2;
                int i6 = i4;
                Locale locale2 = Locale.US;
                String[] strArr2 = strArr;
                Integer valueOf7 = Integer.valueOf(measuredWidth2);
                Integer valueOf8 = Integer.valueOf(z ? i3 : i2);
                if (ellipsisCount > 0) {
                    StringBuilder sb = new StringBuilder();
                    i = i2;
                    sb.append("★被切掉 ");
                    sb.append(ellipsisCount);
                    sb.append(" 个字符");
                    str2 = sb.toString();
                } else {
                    i = i2;
                    if (ellipsisCount < 0) {
                        str2 = "量不到布局";
                    } else if (i5 < 0) {
                        str2 = "★超出 " + (-i5) + "px";
                    } else {
                        str2 = "放得下 ✅（还余 " + i5 + "px）";
                    }
                }
                arrayList.add(String.format(locale2, "[量] %s  → 本来要 %dpx / 可用 %dpx  %s", str3, valueOf7, valueOf8, str2));
                i4 = i6 + 1;
                i2 = i;
                strArr = strArr2;
            }
            arrayList.add("[量] 尺子复算：这个标题 " + width(titleText(754L, 45L)) + " 个数（上限 30）；这一格能放 " + String.format(Locale.US, "%.1f", Double.valueOf(i3 / textView.getPaint().measureText("0"))) + " 个数字的宽度");
            arrayList.add("[量] 自适应宽度：这一屏要 " + windowWidth(context) + "px（下限 " + dp(context, W_DP) + "／上限 " + dp(context, MAX_DP) + "）");
            return arrayList;
        } catch (Throwable th) {
            arrayList.add("[量] 量不了：" + Err.one(th));
            return arrayList;
        }
    }

    /** 小窗里那个键的底：圆角 + 描边（原来只有文字，手指都不知道往哪儿点） */
    private static GradientDrawable keyBg(Context context, int fill, int stroke) {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(fill);
        gradientDrawable.setCornerRadius(dp(context, 7));
        gradientDrawable.setStroke(dp(context, 1), stroke);
        return gradientDrawable;
    }

    /* ★ v5.0.9：原来返回的是「有颜色、没底、没最小尺寸」的 TextView —— 看着不像按钮。
       现在返回 Button（Button is-a TextView，外部那些 setText/setTextColor 照旧能用）：
       深绿填充 + 描边 + 至少 34dp×26dp 的触控面，按下有系统的高亮反馈。 */
    private static TextView miniBtn(Context context, String str) {
        android.widget.Button button = new android.widget.Button(context);
        button.setText(str);
        button.setTextSize(12.0f);
        button.setAllCaps(false);
        button.setGravity(17);
        button.setIncludeFontPadding(false);
        button.setTextColor(Color.parseColor("#EAF6EE"));
        button.setPadding(dp(context, 8), dp(context, 3), dp(context, 8), dp(context, 3));
        button.setMinWidth(0);
        button.setMinimumWidth(dp(context, 34));
        button.setMinHeight(0);
        button.setMinimumHeight(dp(context, 26));
        button.setBackground(keyBg(context, Color.parseColor("#2E5B45"), Color.parseColor("#6FBF8F")));
        try {
            button.setBackgroundTintList(null);
        } catch (Throwable unused) {
        }
        try {
            button.setStateListAnimator(null);
        } catch (Throwable unused2) {
        }
        return button;
    }

    /** 量出「最窄能排下」的宽度（单位 dp）：两行正文与「标题 + 三个键」取宽者，再加左右内边距 */
    private static int naturalWidth(Context context) {
        if (view == null) {
            return 0;
        }
        int spec = View.MeasureSpec.makeMeasureSpec(0, 0);
        int maxLine = 0;
        TextView[] lines = {tvL2, tvL3};
        for (TextView t : lines) {
            if (t != null && t.getVisibility() == 0) {
                t.measure(spec, spec);
                maxLine = Math.max(maxLine, t.getMeasuredWidth());
            }
        }
        int keyMargin = dp(context, 4);
        int keyW = 0;
        TextView[] keys = {btnFold, btnBack, btnStop};
        for (TextView k : keys) {
            if (k != null) {
                k.measure(spec, spec);
                keyW += k.getMeasuredWidth() + keyMargin;
            }
        }
        int keyW2 = keyW + keyMargin;
        int pad = dp(context, 8) * 2;
        double density = context.getResources().getDisplayMetrics().density;
        int titleW = 0;
        if (tvTitle != null) {
            CharSequence cs = tvTitle.getText();
            titleW = (int) Math.ceil(tvTitle.getPaint().measureText(cs == null ? "" : cs.toString()));
        }
        int inner = Math.max(maxLine, titleW + keyW2 + keyMargin) + pad;
        return (int) Math.ceil(inner / density);
    }

    public static void noteFace(String str) {
        if (str == null) {
            str = "";
        }
        faceNote = str;
        final double d = lastValidM;
        final long j = lastSecs;
        final int i = lastHit;
        final long j2 = staleMarker;
        main().post(new Runnable() { // from class: com.ledao.univ.MiniWindow$$ExternalSyntheticLambda2
            @Override // java.lang.Runnable
            public final void run() {
                MiniWindow.lambda$noteFace$0(j, d, i, j2);
            }
        });
    }

    public static void noteTerm(Context context, int i, int i2) {
        if (i >= 0) {
            termGoal = i;
        }
        if (i2 >= 0) {
            termDone = i2;
        }
        if (context != null) {
            try {
                AppPrefs.sp(context).edit().putInt(AppPrefs.K_TERM_GOAL, termGoal).putInt(AppPrefs.K_TERM_DONE, termDone).apply();
            } catch (Throwable unused) {
            }
        }
        if (i >= 0 || i2 >= 0) {
            RunLog.append("[学期] " + termText(termGoal, termDone));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void openApp(Context context) {
        try {
            Intent intent = new Intent(context, (Class<?>) MainActivity.class);
            intent.addFlags(805306368);
            context.startActivity(intent);
        } catch (Throwable th) {
            RunLog.append("[小窗] 打不开助手界面（" + Err.one(th) + "）");
        }
    }

    public static String paceText(long j, double d) {
        if (d < 50.0d || j < 5) {
            return "配速 —";
        }
        long round = Math.round(j / (d / 1000.0d));
        return String.format(Locale.US, "配速 %d'%02d\"", Long.valueOf(round / 60), Long.valueOf(round % 60));
    }

    private static WindowManager.LayoutParams params(Context context) {
        WindowManager.LayoutParams layoutParams = new WindowManager.LayoutParams(windowWidth(context), -2, Build.VERSION.SDK_INT >= 26 ? 2038 : 2002, 40, -3);
        layoutParams.gravity = 51;
        layoutParams.x = Math.max(0, (context.getResources().getDisplayMetrics().widthPixels - windowWidth(context)) - dp(context, MARGIN_DP));
        layoutParams.y = dp(context, TOP_DP);
        layoutParams.setTitle(WIN_TAG);
        return layoutParams;
    }

    public static boolean prefOn(Context context) {
        try {
            return AppPrefs.sp(context).getBoolean(AppPrefs.K_MINI, true);
        } catch (Throwable unused) {
            return true;
        }
    }

    private static void render() {
        if (view == null) {
            return;
        }
        if (mode.startsWith("idle")) {
            tvTitle.setText(idleTitle(termKnown()));
            tvL2.setText(termText(termGoal, termDone));
            tvL3.setText(idleClock(System.currentTimeMillis(), 0L));
        } else if (mode.startsWith("demo")) {
            tvTitle.setText(titleText(754L, 0L));
            tvL2.setText(kmText(1820.0d, 2200.0d));
            tvL3.setText(paceText(754L, 1820.0d) + " · " + hitText(3));
        } else {
            tvTitle.setText(titleText(lastSecs, 0L));
            tvL2.setText(kmText(lastValidM, lastTotalM));
            tvL3.setText(paceText(lastSecs, lastValidM) + " · " + hitText(lastHit) + staleMark(staleMarker));
        }
        View view2 = view;
        applyWidth(view2 == null ? null : view2.getContext());
    }

    public static void requestPermission(Context context) {
        try {
            try {
                Intent intent = new Intent("android.settings.action.MANAGE_OVERLAY_PERMISSION");
                intent.setData(Uri.parse("package:" + context.getPackageName()));
                intent.addFlags(268435456);
                context.startActivity(intent);
            } catch (Throwable th) {
                RunLog.append("[小窗] 打不开悬浮窗权限页（" + Err.one(th) + "）");
            }
        } catch (Throwable unused) {
            Intent intent2 = new Intent("android.settings.action.MANAGE_OVERLAY_PERMISSION");
            intent2.addFlags(268435456);
            context.startActivity(intent2);
        }
    }

    private static boolean runMode() {
        return mode.startsWith("run") || mode.startsWith("demo");
    }

    public static void setPrefOn(Context context, boolean z) {
        try {
            AppPrefs.sp(context).edit().putBoolean(AppPrefs.K_MINI, z).apply();
        } catch (Throwable unused) {
        }
    }

    public static void setTickSec(double d) {
        tickMs = Math.max(1000L, (long) (d * 1000.0d));
        staleMarker = 0L;
        staleUntil = 0L;
    }

    private static void show(Context context, final String str) {
        if (context == null || !allowed(context)) {
            return;
        }
        final Context applicationContext = context.getApplicationContext();
        main().post(new Runnable() { // from class: com.ledao.univ.MiniWindow$$ExternalSyntheticLambda8
            @Override // java.lang.Runnable
            public final void run() {
                MiniWindow.lambda$show$0(str, applicationContext);
            }
        });
    }

    public static void showDemo(Context context) {
        show(context, "demo");
    }

    public static void showIdle(Context context) {
        demoTerm = false;
        show(context, "idle");
    }

    public static void showIdleDemo(Context context, int i, int i2) {
        termGoal = i;
        termDone = i2;
        demoTerm = true;
        show(context, "idle");
    }

    public static void showRun(Context context) {
        demoTerm = false;
        show(context, "run");
    }

    public static boolean shown() {
        return shown;
    }

    public static String staleMark(long j) {
        String staleShort = staleShort(j);
        if (staleShort.isEmpty()) {
            return "";
        }
        return " " + staleShort;
    }

    public static long staleSec(long j, long j2) {
        if (j2 <= 0) {
            return 0L;
        }
        long j3 = j - j2;
        if (j3 <= STALE_MS) {
            return 0L;
        }
        return Math.max(1L, (j3 - 1000) / 1000);
    }

    public static long staleSecIn(long j, long j2, long j3) {
        if (j2 <= 0) {
            return 0L;
        }
        if (j3 <= 0) {
            j3 = tickMs;
        }
        long j4 = (j - j2) - j3;
        if (j4 <= RUN_STALE_MARGIN_MS) {
            return 0L;
        }
        return Math.max(1L, j4 / 1000);
    }

    public static String staleShort(long j) {
        if (j <= 0) {
            return "";
        }
        if (j > 999) {
            return "❄卡999s+";
        }
        return "❄卡" + j + "s";
    }

    private static void startBeat() {
        stopBeat();
        Handler main = main();
        beat = main;
        lastBeatAt = 0L;
        main.postDelayed(BEAT, 1000L);
    }

    public static String statusLine(Context context) {
        if (!allowed(context)) {
            return "迷你小窗：没给「悬浮窗」权限（开一次就够，切走自动缩到右上角）";
        }
        if (prefOn(context)) {
            return "迷你小窗：已就绪 ✅".concat(shown ? "（现在就在右上角）" : "（切走时自动出现）");
        }
        return "迷你小窗：你自己关掉了（点一下可以再打开）";
    }

    public static boolean stopArmed(long j, long j2) {
        return j > 0 && j2 - j <= STOP_ARM_MS;
    }

    private static void stopBeat() {
        try {
            Handler handler = beat;
            if (handler != null) {
                handler.removeCallbacks(BEAT);
            }
        } catch (Throwable unused) {
        }
        beat = null;
    }

    private static void stopRunFromWindow() {
        try {
            MainActivity.requestStopFromMini();
        } catch (Throwable th) {
            RunLog.append("[小窗] 停止失败（" + Err.one(th) + "）");
        }
    }

    public static int termDone() {
        return termDone;
    }

    public static int termGoal() {
        return termGoal;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static boolean termKnown() {
        return termGoal >= 0 || termDone >= 0;
    }

    public static String termLine() {
        return termText(termGoal, termDone) + ((termGoal >= 0 || termDone >= 0) ? "" : "（还没取到 —— 开跑一次就会自己填上）");
    }

    public static String termText(int i, int i2) {
        String str;
        String str2 = "—";
        if (i >= 0) {
            str = i + " 次";
        } else {
            str = "—";
        }
        if (i2 >= 0) {
            str2 = i2 + " 次";
        }
        return "学期目标 " + str + "·已完成 " + str2;
    }

    public static long tickMs() {
        return tickMs;
    }

    public static void tickRun(final double d, final double d2, final long j, final int i) {
        lastValidM = d;
        lastTotalM = d2;
        lastSecs = j;
        lastHit = i;
        if (shown) {
            final long currentTimeMillis = System.currentTimeMillis();
            final long j2 = lastTickAt;
            lastTickAt = currentTimeMillis;
            main().post(new Runnable() { // from class: com.ledao.univ.MiniWindow$$ExternalSyntheticLambda5
                @Override // java.lang.Runnable
                public final void run() {
                    MiniWindow.lambda$tickRun$0(currentTimeMillis, j2, j, d, d2, i);
                }
            });
        }
    }

    public static String titleText(long j, long j2) {
        String str = "正在跑 " + clock(j);
        String str2 = (j2 > 0 ? "❄ " : "🏃 ") + str;
        return width(str2) <= 14.5d ? str2 : str;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void twoTapStop() {
        long currentTimeMillis = System.currentTimeMillis();
        if (stopArmed(lastStopTap, currentTimeMillis)) {
            lastStopTap = 0L;
            stopRunFromWindow();
        } else {
            lastStopTap = currentTimeMillis;
            btnStop.setText("再点");
            main().postDelayed(new Runnable() { // from class: com.ledao.univ.MiniWindow$$ExternalSyntheticLambda9
                @Override // java.lang.Runnable
                public final void run() {
                    MiniWindow.lambda$twoTapStop$0();
                }
            }, STOP_ARM_MS);
        }
    }

    public static double width(String str) {
        // d 只在"空格 / 双宽字符"两个分支里赋值；ASCII 分支自己已经 +1.0 了，
        // 所以初值给 0.0 就是原意（原来 jadx 把 else 分支塌成了同一句 d2 += d）
        double d = 0.0d;
        int i;
        double d2 = 0.0d;
        if (str == null) {
            return 0.0d;
        }
        int i2 = 0;
        while (i2 < str.length()) {
            char charAt = str.charAt(i2);
            if (charAt < 55296 || charAt > 56319 || (i = i2 + 1) >= str.length()) {
                if (charAt == ' ') {
                    d = 0.5d;
                } else if (charAt < 128 || charAt == 183 || charAt == 8212) {
                    d2 += 1.0d;
                } else {
                    d = 2.0d;
                }
                d2 += d;
            } else {
                d2 += 1.5d;
                i2 = i;
            }
            i2++;
        }
        return d2;
    }

    public static int windowWidth(Context context) {
        int naturalWidth = naturalWidth(context);
        return naturalWidth <= 0 ? dp(context, W_DP) : dp(context, Math.max(W_DP, Math.min(MAX_DP, naturalWidth)));
    }
}
