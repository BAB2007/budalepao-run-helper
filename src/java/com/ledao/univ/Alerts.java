package com.ledao.univ;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/* loaded from: classes.dex */
public final class Alerts {
    private static final long FLASH_HOLD_MS = 1600;
    private static final String K_A = "err_advice";
    private static final String K_R = "err_reason";
    private static final String K_T = "err_title";
    private static final Map<String, TextView> beacons = new HashMap();
    private static volatile boolean fg = false;
    private static volatile String[] pending;

    private Alerts() {
    }

    public static void beacon(final ViewGroup viewGroup, final String str, final String str2, final boolean z, long j) {
        if (viewGroup == null || str == null || str2 == null || str2.length() == 0) {
            return;
        }
        Runnable runnable = new Runnable() { // from class: com.ledao.univ.Alerts$$ExternalSyntheticLambda2
            @Override // java.lang.Runnable
            public final void run() {
                Alerts.lambda$beacon$0(viewGroup, str, str2, z);
            }
        };
        try {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                runnable.run();
            } else {
                viewGroup.post(runnable);
            }
        } catch (Throwable unused) {
        }
        if (j > 0) {
            hideBeacon(viewGroup, str, j);
        }
    }

    public static void clearBeacons(ViewGroup viewGroup) {
        if (viewGroup == null) {
            return;
        }
        Iterator it = new ArrayList(beacons.keySet()).iterator();
        while (it.hasNext()) {
            hideBeacon(viewGroup, (String) it.next(), 0L);
        }
    }

    public static void clearPending(Activity activity) {
        pending = null;
        remember(activity == null ? null : activity.getApplicationContext(), null);
        Notice.clear(activity);
    }

    public static void dialog(Activity activity, String str, String str2, String str3, final Runnable runnable) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        try {
            try {
                float f = activity.getResources().getDisplayMetrics().density;
                int bg = AppPrefs.bg(activity);
                int fg2 = AppPrefs.fg(activity);
                int accent = AppPrefs.accent(activity);
                int card = (AppPrefs.card(bg) & 16777215) | (-16777216);
                boolean z = ((((double) Color.red(bg)) * 0.299d) + (((double) Color.green(bg)) * 0.587d)) + (((double) Color.blue(bg)) * 0.114d) <= 150.0d;
                LinearLayout linearLayout = new LinearLayout(activity);
                linearLayout.setOrientation(1);
                GradientDrawable gradientDrawable = new GradientDrawable();
                gradientDrawable.setColor(card);
                float f2 = f * 14.0f;
                gradientDrawable.setCornerRadius(f2);
                linearLayout.setBackground(gradientDrawable);
                int i = (int) (16.0f * f);
                int i2 = (int) (10.0f * f);
                linearLayout.setPadding(i, (int) f2, i, i2);
                TextView textView = new TextView(activity);
                textView.setText("⚠  " + (str == null ? "出错了" : str));
                textView.setTextSize(17.0f);
                textView.setTextColor(-5242848);
                linearLayout.addView(textView);
                ScrollView scrollView = new ScrollView(activity);
                LinearLayout linearLayout2 = new LinearLayout(activity);
                linearLayout2.setOrientation(1);
                float f3 = 8.0f * f;
                int i3 = (int) f3;
                linearLayout2.setPadding(0, i3, 0, (int) (f * 4.0f));
                linearLayout2.addView(section(activity, "发生了什么", accent, f));
                TextView textView2 = new TextView(activity);
                textView2.setText(str2 == null ? "" : str2);
                textView2.setTextSize(13.0f);
                textView2.setTextColor(fg2);
                float f4 = f * 3.0f;
                boolean z2 = z;
                textView2.setLineSpacing(f4, 1.15f);
                linearLayout2.addView(textView2);
                linearLayout2.addView(section(activity, "下一步该做什么", accent, f));
                TextView textView3 = new TextView(activity);
                textView3.setText(str3 == null ? "" : str3);
                textView3.setTextSize(13.0f);
                textView3.setTextColor(fg2);
                textView3.setLineSpacing(f4, 1.15f);
                textView3.setPadding(i2, i3, i2, i3);
                GradientDrawable gradientDrawable2 = new GradientDrawable();
                gradientDrawable2.setColor(z2 ? 858693227 : 521894475);
                gradientDrawable2.setStroke((int) Math.max(1.0f, f), z2 ? 1429118571 : 857438795);
                gradientDrawable2.setCornerRadius(f3);
                textView3.setBackground(gradientDrawable2);
                linearLayout2.addView(textView3);
                scrollView.addView(linearLayout2);
                linearLayout.addView(scrollView, new LinearLayout.LayoutParams(-1, Math.min((int) (activity.getResources().getDisplayMetrics().heightPixels * 0.5d), (int) (380.0f * f))));
                final AlertDialog[] alertDialogArr = new AlertDialog[1];
                LinearLayout linearLayout3 = new LinearLayout(activity);
                linearLayout3.setOrientation(0);
                linearLayout3.setPadding(0, (int) (12.0f * f), 0, 0);
                Button button = new Button(activity);
                button.setText("知道了");
                button.setTextSize(14.0f);
                button.setAllCaps(false);
                button.setTextColor(fg2);
                button.setMinWidth(0);
                button.setMinimumWidth(0);
                button.setMinHeight(0);
                button.setMinimumHeight(0);
                GradientDrawable gradientDrawable3 = new GradientDrawable();
                gradientDrawable3.setColor(z2 ? 587202559 : 335544320);
                gradientDrawable3.setStroke((int) Math.max(1.0f, f), z2 ? 1157627903 : 570425344);
                float f5 = 9.0f * f;
                gradientDrawable3.setCornerRadius(f5);
                button.setBackground(gradientDrawable3);
                button.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.Alerts$$ExternalSyntheticLambda5
                    @Override // android.view.View.OnClickListener
                    public final void onClick(View view) {
                        alertDialogArr[0].dismiss();
                    }
                });
                LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(0, -2, 1.0f);
                int i4 = (int) (f * 5.0f);
                layoutParams.setMargins(0, 0, i4, 0);
                linearLayout3.addView(button, layoutParams);
                if (runnable != null) {
                    Button button2 = new Button(activity);
                    button2.setText("复制日志发给开发者");
                    button2.setTextSize(13.0f);
                    button2.setAllCaps(false);
                    button2.setTextColor(-1);
                    button2.setMinWidth(0);
                    button2.setMinimumWidth(0);
                    button2.setMinHeight(0);
                    button2.setMinimumHeight(0);
                    GradientDrawable gradientDrawable4 = new GradientDrawable();
                    gradientDrawable4.setColor(accent);
                    gradientDrawable4.setCornerRadius(f5);
                    button2.setBackground(gradientDrawable4);
                    button2.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.Alerts$$ExternalSyntheticLambda6
                        @Override // android.view.View.OnClickListener
                        public final void onClick(View view) {
                            Alerts.lambda$dialog$1(runnable, alertDialogArr, view);
                        }
                    });
                    LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(0, -2, 1.35f);
                    layoutParams2.setMargins(i4, 0, 0, 0);
                    linearLayout3.addView(button2, layoutParams2);
                }
                linearLayout.addView(linearLayout3);
                AlertDialog create = new AlertDialog.Builder(activity).setView(linearLayout).create();
                alertDialogArr[0] = create;
                if (create.getWindow() != null) {
                    create.getWindow().setBackgroundDrawable(new ColorDrawable(0));
                }
                create.show();
            } catch (Throwable unused) {
            }
        } catch (Throwable unused2) {
            Toast.makeText(activity, str + "\n" + str2, 1).show();
        }
    }

    public static void error(Activity activity, String str, String str2, String str3, Runnable runnable) {
        if (fg && activity != null && !activity.isFinishing()) {
            dialog(activity, str, str2, str3, runnable);
            return;
        }
        pending = new String[]{str, str2, str3};
        Context applicationContext = activity == null ? null : activity.getApplicationContext();
        remember(applicationContext, pending);
        Notice.error(applicationContext, str, str2, str3);
    }

    public static void flash(final ViewGroup viewGroup, String str, boolean z) {
        if (viewGroup == null || str == null || str.length() == 0) {
            return;
        }
        try {
            Context context = viewGroup.getContext();
            float f = context.getResources().getDisplayMetrics().density;
            final TextView textView = new TextView(context);
            textView.setText(str);
            textView.setTextSize(16.0f);
            textView.setTextColor(-1);
            textView.setGravity(17);
            textView.setLineSpacing(2.0f * f, 1.15f);
            int i = (int) (20.0f * f);
            float f2 = 14.0f * f;
            int i2 = (int) f2;
            textView.setPadding(i, i2, i, i2);
            GradientDrawable gradientDrawable = new GradientDrawable();
            gradientDrawable.setColor(z ? -424673248 : -434406837);
            gradientDrawable.setCornerRadius(f2);
            textView.setBackground(gradientDrawable);
            FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(-2, -2);
            layoutParams.gravity = 17;
            int i3 = (int) (f * 28.0f);
            layoutParams.leftMargin = i3;
            layoutParams.rightMargin = i3;
            viewGroup.addView(textView, layoutParams);
            textView.setAlpha(0.0f);
            textView.animate().alpha(1.0f).setDuration(180L).start();
            viewGroup.postDelayed(new Runnable() { // from class: com.ledao.univ.Alerts$$ExternalSyntheticLambda3
                @Override // java.lang.Runnable
                public final void run() {
                    textView.animate().alpha(0.0f).setDuration(320L).withEndAction(new Runnable() { // from class: com.ledao.univ.Alerts$$ExternalSyntheticLambda4
                        @Override // java.lang.Runnable
                        public final void run() {
                            viewGroup.removeView(textView);
                        }
                    }).start();
                }
            }, FLASH_HOLD_MS);
        } catch (Throwable unused) {
        }
    }

    public static void flushPending(Activity activity, Runnable runnable) {
        String[] strArr = pending;
        pending = null;
        if (activity == null || activity.isFinishing()) {
            return;
        }
        if (strArr == null) {
            strArr = recall(activity);
        }
        if (strArr == null) {
            return;
        }
        remember(activity, null);
        Notice.clear(activity);
        dialog(activity, strArr[0], strArr[1], strArr[2], runnable);
    }

    public static void hideBeacon(ViewGroup viewGroup, final String str, long j) {
        if (viewGroup == null || str == null) {
            return;
        }
        Runnable runnable = new Runnable() { // from class: com.ledao.univ.Alerts$$ExternalSyntheticLambda0
            @Override // java.lang.Runnable
            public final void run() {
                Alerts.lambda$hideBeacon$0(str);
            }
        };
        try {
            if (j > 0) {
                viewGroup.postDelayed(runnable, j);
            } else if (Looper.myLooper() == Looper.getMainLooper()) {
                runnable.run();
            } else {
                viewGroup.post(runnable);
            }
        } catch (Throwable unused) {
        }
    }

    public static boolean isForeground() {
        return fg;
    }

    static /* synthetic */ void lambda$beacon$0(ViewGroup viewGroup, String str, String str2, boolean z) {
        try {
            Context context = viewGroup.getContext();
            float f = context.getResources().getDisplayMetrics().density;
            TextView textView = beacons.get(str);
            if (textView == null || textView.getParent() != viewGroup) {
                if (textView != null) {
                    try {
                        ((ViewGroup) textView.getParent()).removeView(textView);
                    } catch (Throwable unused) {
                    }
                }
                textView = new TextView(context);
                textView.setTextSize(16.0f);
                textView.setTextColor(-1);
                textView.setGravity(17);
                textView.setLineSpacing(2.0f * f, 1.15f);
                int i = (int) (20.0f * f);
                int i2 = (int) (f * 14.0f);
                textView.setPadding(i, i2, i, i2);
                FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(-2, -2);
                layoutParams.gravity = 17;
                int i3 = (int) (28.0f * f);
                layoutParams.leftMargin = i3;
                layoutParams.rightMargin = i3;
                viewGroup.addView(textView, layoutParams);
                textView.setAlpha(0.0f);
                textView.animate().alpha(1.0f).setDuration(180L).start();
                beacons.put(str, textView);
            }
            textView.setText(str2);
            GradientDrawable gradientDrawable = new GradientDrawable();
            gradientDrawable.setColor(z ? -424673248 : -434406837);
            gradientDrawable.setCornerRadius(f * 14.0f);
            textView.setBackground(gradientDrawable);
            textView.animate().alpha(1.0f).setDuration(120L).start();
        } catch (Throwable unused2) {
        }
    }

    static /* synthetic */ void lambda$dialog$1(Runnable runnable, AlertDialog[] alertDialogArr, View view) {
        try {
            runnable.run();
        } catch (Throwable unused) {
        }
        try {
            alertDialogArr[0].dismiss();
        } catch (Throwable unused2) {
        }
    }

    static /* synthetic */ void lambda$hideBeacon$0(String str) {
        try {
            final TextView remove = beacons.remove(str);
            if (remove == null) {
                return;
            }
            remove.animate().alpha(0.0f).setDuration(320L).withEndAction(new Runnable() { // from class: com.ledao.univ.Alerts$$ExternalSyntheticLambda1
                @Override // java.lang.Runnable
                public final void run() {
                    Alerts.lambda$hideBeacon$1(remove);
                }
            }).start();
        } catch (Throwable unused) {
        }
    }

    static /* synthetic */ void lambda$hideBeacon$1(TextView textView) {
        try {
            ViewGroup viewGroup = (ViewGroup) textView.getParent();
            if (viewGroup != null) {
                viewGroup.removeView(textView);
            }
        } catch (Throwable unused) {
        }
    }

    static void noteNotifyBlocked(Context context) {
        try {
            String[] strArr = pending;
            if (strArr != null) {
                strArr[2] = strArr[2] + "\n\n（另外：系统把这条通知拦掉了，它根本没弹出来。小米 / MIUI 的「通知过滤」会拦新安装应用的通知 —— 到「设置 → 通知和状态栏 → 通知过滤」里把本应用设为重要，或者在「设置 → 应用管理 → 步道乐跑助手 → 通知管理」里放行，以后跑步出错就能在通知栏里看到了。）";
            }
            String[] recall = recall(context);
            if (recall != null) {
                recall[2] = recall[2] + "\n\n（另外：系统把这条通知拦掉了，它根本没弹出来。小米 / MIUI 的「通知过滤」会拦新安装应用的通知 —— 到「设置 → 通知和状态栏 → 通知过滤」里把本应用设为重要，或者在「设置 → 应用管理 → 步道乐跑助手 → 通知管理」里放行，以后跑步出错就能在通知栏里看到了。）";
                remember(context, recall);
            }
        } catch (Throwable unused) {
        }
    }

    private static String[] recall(Context context) {
        try {
            SharedPreferences sharedPreferences = context.getSharedPreferences(AppPrefs.NAME, 0);
            String string = sharedPreferences.getString(K_T, null);
            if (string == null) {
                return null;
            }
            return new String[]{string, sharedPreferences.getString(K_R, ""), sharedPreferences.getString(K_A, "")};
        } catch (Throwable unused) {
            return null;
        }
    }

    private static void remember(Context context, String[] strArr) {
        if (context == null) {
            return;
        }
        try {
            SharedPreferences.Editor edit = context.getSharedPreferences(AppPrefs.NAME, 0).edit();
            if (strArr == null) {
                edit.remove(K_T).remove(K_R).remove(K_A);
            } else {
                edit.putString(K_T, strArr[0]).putString(K_R, strArr[1]).putString(K_A, strArr[2]);
            }
            edit.apply();
        } catch (Throwable unused) {
        }
    }

    private static TextView section(Context context, String str, int i, float f) {
        TextView textView = new TextView(context);
        textView.setText(str);
        textView.setTextSize(12.5f);
        textView.setTextColor(i);
        textView.setPadding(0, (int) (10.0f * f), 0, (int) (f * 2.0f));
        return textView;
    }

    public static void setForeground(boolean z) {
        fg = z;
    }
}
