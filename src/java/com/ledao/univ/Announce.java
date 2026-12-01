package com.ledao.univ;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.CountDownTimer;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/* loaded from: classes.dex */
public final class Announce {
    private static final String K_NID = "announce_nid";
    private static final String K_VER = "announce_ver2";
    public static final int LOCK_SEC = 5;
    private static volatile boolean showing = false;

    private Announce() {
    }

    static /* synthetic */ void lambda$show$0(CountDownTimer[] countDownTimerArr, boolean z, Activity activity, boolean z2, AlertDialog alertDialog, Runnable runnable) {
        try {
            CountDownTimer countDownTimer = countDownTimerArr[0];
            if (countDownTimer != null) {
                countDownTimer.cancel();
            }
        } catch (Throwable unused) {
        }
        if (z) {
            markSeen(activity, z2);
        }
        showing = false;
        try {
            alertDialog.dismiss();
        } catch (Throwable unused2) {
        }
        if (runnable != null) {
            runnable.run();
        }
    }

    static /* synthetic */ void lambda$show$2(CountDownTimer[] countDownTimerArr, boolean z, Activity activity, boolean z2, DialogInterface dialogInterface) {
        try {
            CountDownTimer countDownTimer = countDownTimerArr[0];
            if (countDownTimer != null) {
                countDownTimer.cancel();
            }
        } catch (Throwable unused) {
        }
        if (z) {
            markSeen(activity, z2);
        }
        showing = false;
    }

    private static void log(Activity activity, String str) {
        try {
            if (activity instanceof MainActivity) {
                ((MainActivity) activity).log(str);
            }
        } catch (Throwable unused) {
        }
    }

    private static void markSeen(Context context, boolean z) {
        int myVer = Cloud.myVer(context);
        int noticeId = Cloud.noticeId(context);
        SharedPreferences.Editor edit = sp(context).edit();
        if (myVer > 0) {
            edit.putInt(K_VER, myVer);
        }
        if (z && noticeId > 0) {
            edit.putInt(K_NID, noticeId);
        }
        edit.apply();
    }

    /** ★ v5.0.14：60 秒服务端公告弹窗已按用户要求下线 —— 恒 false。
     *  自检（--es selftest announce -> showForTest）还能预览服务端公告正文，
     *  但正常启动、回前台都不会再弹，启动时弹的是开发者留言（DevNote）。 */
    private static boolean autoPopupEnabled() {
        return false;
    }

    public static String pendingRemote(Context context) {
        if (!autoPopupEnabled()) {
            return null;
        }
        int noticeId;
        if (context == null || (noticeId = Cloud.noticeId(context)) <= 0 || sp(context).getInt(K_NID, 0) >= noticeId) {
            return null;
        }
        String noticeText = Cloud.noticeText(context);
        if (noticeText.length() == 0) {
            return null;
        }
        return noticeText;
    }

    /** 服务端公告正文，不看「已读」（自检预览用） */
    public static String remoteTextAny(Context context) {
        if (context == null) {
            return null;
        }
        String noticeText = Cloud.noticeText(context);
        return noticeText.length() == 0 ? null : noticeText;
    }

    public static boolean shouldShow(Context context) {
        if (context == null || pendingRemote(context) == null) {
        return false;
        }
        return true;
    }

    public static void show(Activity activity, Runnable runnable) {
        show(activity, runnable, true);
    }

    /* JADX WARN: Type inference failed for: r4v13, types: [com.ledao.univ.Announce$1] */
    private static void show(final Activity activity, final Runnable runnable, final boolean z) {
        String str;
        String str2;
        int noticeWait;
        if (activity == null || activity.isFinishing() || showing) {
            return;
        }
        showing = true;
        String pendingRemote = z ? pendingRemote(activity) : remoteTextAny(activity);
        final boolean z2 = pendingRemote != null;
        if (!z2) {
            showing = false;
            return;
        }
        int min = (noticeWait = Cloud.noticeWait(activity)) > 0 ? Math.min(noticeWait, 600) : 5;
        int bg = AppPrefs.bg(activity);
        int fg = AppPrefs.fg(activity);
        int accent = AppPrefs.accent(activity);
        int card = (AppPrefs.card(bg) & 16777215) | (-16777216);
        float f = activity.getResources().getDisplayMetrics().density;
        LinearLayout linearLayout = new LinearLayout(activity);
        linearLayout.setOrientation(1);
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(card);
        float f2 = f * 14.0f;
        gradientDrawable.setCornerRadius(f2);
        linearLayout.setBackground(gradientDrawable);
        int i = (int) (16.0f * f);
        linearLayout.setPadding(i, (int) f2, i, (int) (f * 12.0f));
        TextView textView = new TextView(activity);
        textView.setText("📢  公告");
        textView.setTextSize(18.0f);
        textView.setTextColor(accent);
        textView.setGravity(8388611);
        linearLayout.addView(textView);
        TextView textView2 = new TextView(activity);
        try {
            textView2.setText("📡 服务端公告 · " + min + " 秒后可关闭");
        } catch (Throwable unused) {
            textView2.setText(min + " 秒后可关闭");
        }
        textView2.setTextSize(12.0f);
        textView2.setTextColor(AppPrefs.alpha(fg, 0.75f));
        float f3 = 4.0f * f;
        int i2 = (int) f3;
        textView2.setPadding(0, i2, 0, (int) (10.0f * f));
        linearLayout.addView(textView2);
        LinearLayout linearLayout2 = new LinearLayout(activity);
        linearLayout2.setOrientation(1);
        String noticeRed = Cloud.noticeRed(activity);
        if (noticeRed.length() > 0) {
            TextView textView3 = new TextView(activity);
            textView3.setText(noticeRed);
            textView3.setTextSize(14.5f);
            textView3.setTextColor(Color.parseColor("#C62828"));
            textView3.setTypeface(Typeface.DEFAULT_BOLD);
            textView3.setLineSpacing(f3, 1.18f);
            textView3.setPadding(0, 0, 0, (int) (f * 8.0f));
            linearLayout2.addView(textView3);
        }
        TextView textView4 = new TextView(activity);
        textView4.setText(pendingRemote);
        textView4.setTextSize(14.0f);
        textView4.setTextColor(fg);
        textView4.setLineSpacing(f3, 1.18f);
        textView4.setPadding(0, 0, 0, i2);
        linearLayout2.addView(textView4);
        ScrollView scrollView = new ScrollView(activity);
        scrollView.addView(linearLayout2);
        linearLayout.addView(scrollView, new LinearLayout.LayoutParams(-1, noticeRed.length() + pendingRemote.length() > 240 ? (int) (activity.getResources().getDisplayMetrics().heightPixels * 0.52d) : -2));
        final TextView textView5 = new TextView(activity);
        textView5.setTextSize(12.0f);
        textView5.setTextColor(Color.parseColor("#B26A00"));
        textView5.setPadding(0, (int) (6.0f * f), 0, (int) (f * 8.0f));
        linearLayout.addView(textView5);
        final Button button = new Button(activity);
        button.setAllCaps(false);
        button.setTextSize(14.0f);
        button.setTextColor(fg);
        button.setBackgroundColor(AppPrefs.alpha(fg, 0.14f));
        button.setEnabled(false);
        button.setAlpha(0.55f);
        button.setText(min + " 秒后可关");
        linearLayout.addView(button, new LinearLayout.LayoutParams(-1, (int) (f * 44.0f)));
        final AlertDialog create = new AlertDialog.Builder(activity).setView(linearLayout).setCancelable(false).create();
        if (create.getWindow() != null) {
            create.getWindow().setBackgroundDrawable(new ColorDrawable(0));
        }
        final boolean z3 = z2;
        final CountDownTimer[] countDownTimerArr = {new CountDownTimer(min * 1000, 1000L) { // from class: com.ledao.univ.Announce.1
            @Override // android.os.CountDownTimer
            public void onFinish() {
                textView5.setText("✔ 已可关闭。这条公告只弹这一次，关掉不会再出现。");
                textView5.setTextColor(Color.parseColor("#1B7A4B"));
                button.setEnabled(true);
                button.setAlpha(1.0f);
                button.setText("关闭");
            }

            @Override // android.os.CountDownTimer
            public void onTick(long j) {
                int ceil = (int) Math.ceil(j / 1000.0d);
                textView5.setText("⏳ 请看完这遍公告：" + ceil + " 秒后才能关闭");
                button.setText(ceil + " 秒后可关");
            }
        }.start()};
        final Runnable runnable2 = new Runnable() { // from class: com.ledao.univ.Announce$$ExternalSyntheticLambda0
            @Override // java.lang.Runnable
            public final void run() {
                Announce.lambda$show$0(countDownTimerArr, z, activity, z3, create, runnable);
            }
        };
        int i3 = min;
        final boolean z4 = z2;
        button.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.Announce$$ExternalSyntheticLambda1
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                runnable2.run();
            }
        });
        create.setOnDismissListener(new DialogInterface.OnDismissListener() { // from class: com.ledao.univ.Announce$$ExternalSyntheticLambda2
            @Override // android.content.DialogInterface.OnDismissListener
            public final void onDismiss(DialogInterface dialogInterface) {
                Announce.lambda$show$2(countDownTimerArr, z, activity, z4, dialogInterface);
            }
        });
        try {
            create.show();
            log(activity, "📢 公告已弹出（服务端第 " + Cloud.noticeId(activity) + " 号，" + i3 + " 秒后可关）");
        } catch (Throwable unused2) {
            showing = false;
            if (runnable != null) {
                runnable.run();
            }
        }
    }

    public static void showForTest(Activity activity) {
        show(activity, null, false);
    }

    public static boolean showIfPending(Activity activity) {
        if (activity == null || activity.isFinishing() || showing || pendingRemote(activity) == null) {
            return false;
        }
        show(activity, null, true);
        return true;
    }

    private static SharedPreferences sp(Context context) {
        return context.getSharedPreferences(AppPrefs.NAME, 0);
    }
}
