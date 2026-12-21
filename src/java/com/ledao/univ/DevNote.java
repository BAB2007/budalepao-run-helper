package com.ledao.univ;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.CountDownTimer;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.InputStream;

/* loaded from: classes.dex */
public final class DevNote {
    public static final String EMAIL = "3855962053@qq.com";
    private static final int FIRST_LOCK_SEC = 30;
    /* ★ v5.0.20：Gitee 那两个库已经 404/403（账号被平台处理），留常量只为不破坏别处引用 */
    public static final String GITEE = "https://gitee.com/BAB2007/budalepao-run-helper";
    public static final String GITEE_HOME = "https://gitee.com/BAB2007";
    public static final String GITHUB = "https://github.com/BAB2007/budalepao-run-helper";
    public static final String GITHUB_HOME = "https://github.com/BAB2007";
    private static final String K_NEVER = "devnote_never";
    private static final String K_SEEN = "devnote_seen";
    /* ★ 2026-11-29（用户原话）：「通用开发者留言开头加『首次使用及其不稳定…清掉步道乐跑后台』」——
       逐字照抄放**最前面**，后面原来的三段一个字没动。
       这段话就是"令牌怎么才拿得到"的唯一正解：令牌 = 步道乐跑那次登录/刷新请求里的数据包，
       所以必须让本体自己刷一次（下拉刷新 / 进首页 / 切个页面都行），助手才有可能接住。 */
    public static final String MESSAGE = "具体使用参考侧边栏使用说明；\n\n本软件禁止被刷课的，撸货的那群人去搞钱，我不是偏见所有搞校园经济的，只是我接触过的几个真的很让我很起偏见，我只能说'资本'会异化人；我最开始写这个软件就是因为某些搞校园经济的那些人吃相太难看了，都是学生，你还要那么贵，要那么贵就算了，你几经转手，你对技术栈明确吗？未搞清楚风险因素就直接'拿来',开始赚'钱'；\n\n如果有同志想要传播，也不要收取费用；如果了解相关技术，我有时间也会耐心回答的；后面我会出一个关于本软件实现原理的博客文，尽量让想要了解的人有个概念理解；\n本软件为全国通用版。目前仅支持安卓。\n\n本软件提供路线，传感器（步频，加速度）等信息伪造，部分学校涉及人脸（人脸照片平时怎么拍的就怎么拍，不要出现本应在户外的地方，结果照片在室内），本软件也会在提取本人令牌后一并自适应启动相应模块。\n\n\n本软件可以理解成将步道乐跑夺舍，全部常用功能都可以在助手中实现；\n\n本软件应该是无法适配'支付宝小程序刷脸',以及无法适配'监控刷脸'的;其他校园跑软件也无法适配，我做了一个虚拟定位的，可以规划路线，亦可自动刷跑，只不过人脸自己刷需要，步频也无法实现模拟，但是目前还需要整改，未来会开源分发；\n\n感觉可以的去github上给个star.\n\n若有其他使用问题请联系煮波。";
    public static final String QQ = "3855962053";
    public static final String TIP_QR = "pay_qr.png";
    public static final String TIP_TEXT = "开发不易，可赏一两块回回本";
    private static volatile boolean showing = false;

    private DevNote() {
    }

    private static LinearLayout chipRow(final Activity activity, String[][] strArr) {
        float f = activity.getResources().getDisplayMetrics().density;
        LinearLayout linearLayout = new LinearLayout(activity);
        linearLayout.setOrientation(0);
        for (String[] strArr2 : strArr) {
            Button button = new Button(activity);
            button.setText(strArr2[0]);
            button.setTextSize(11.5f);
            button.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            button.setTextColor(Mbe.INK);
            button.setAllCaps(false);
            button.setMinWidth(0);
            button.setMinimumWidth(0);
            button.setMinHeight(0);
            button.setMinimumHeight(0);
            int i = (int) (6.0f * f);
            int i2 = (int) (4.0f * f);
            button.setPadding(i, i2, i, i2);
            button.setBackground(Mbe.buttonBg(activity, Mbe.TEAL_SOFT, 12f));
            Sketch.font(button);
            Sketch.press(button);
            final String replace = strArr2[0].replace("📋 ", "");
            final String str = strArr2[1];
            button.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.DevNote$$ExternalSyntheticLambda0
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    DevNote.copy(activity, replace, str);
                }
            });
            LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(0, -2, 1.0f);
            layoutParams.setMargins(i2, i2, i2, i2);
            linearLayout.addView(button, layoutParams);
        }
        return linearLayout;
    }

    public static void copy(Activity activity, String str, String str2) {
        try {
            ((ClipboardManager) activity.getSystemService("clipboard")).setPrimaryClip(ClipData.newPlainText(str, str2));
            Toast.makeText(activity, "已复制 " + str + "：" + str2, 0).show();
        } catch (Throwable unused) {
            Toast.makeText(activity, "复制失败，请手动记：" + str2, 1).show();
        }
    }

    public static LinearLayout copyRow(Activity activity) {
        float f = activity.getResources().getDisplayMetrics().density;
        LinearLayout linearLayout = new LinearLayout(activity);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(0, (int) (f * 2.0f), 0, 0);
        linearLayout.addView(chipRow(activity, new String[][]{new String[]{"GitHub", GITHUB}, new String[]{"下载", GITHUB + "/releases"}}));
        linearLayout.addView(chipRow(activity, new String[][]{new String[]{"QQ 号", QQ}, new String[]{"邮箱", EMAIL}}));
        return linearLayout;
    }

    static /* synthetic */ void lambda$show$0(CountDownTimer[] countDownTimerArr, Activity activity, CheckBox checkBox, AlertDialog alertDialog, Runnable runnable) {
        try {
            CountDownTimer countDownTimer = countDownTimerArr[0];
            if (countDownTimer != null) {
                countDownTimer.cancel();
            }
        } catch (Throwable unused) {
        }
        SharedPreferences.Editor edit = sp(activity).edit();
        edit.putBoolean(K_SEEN, true);
        if (checkBox.isChecked()) {
            edit.putBoolean(K_NEVER, true);
        }
        edit.apply();
        showing = false;
        try {
            alertDialog.dismiss();
        } catch (Throwable unused2) {
        }
        if (runnable != null) {
            runnable.run();
        }
    }

    static /* synthetic */ void lambda$show$2(Activity activity, CheckBox checkBox, Runnable runnable, DialogInterface dialogInterface) {
        SharedPreferences.Editor putBoolean = sp(activity).edit().putBoolean(K_SEEN, true);
        if (checkBox.isChecked()) {
            putBoolean.putBoolean(K_NEVER, true);
        }
        putBoolean.apply();
        showing = false;
        if (runnable != null) {
            runnable.run();
        }
    }

    public static boolean never(Context context) {
        return sp(context).getBoolean(K_NEVER, false);
    }

    public static ImageView qrView(Activity activity, int i) {
        try {
            InputStream open = activity.getAssets().open(TIP_QR);
            Bitmap decodeStream = BitmapFactory.decodeStream(open);
            open.close();
            if (decodeStream == null) {
                return null;
            }
            ImageView imageView = new ImageView(activity);
            imageView.setImageBitmap(decodeStream);
            imageView.setAdjustViewBounds(true);
            imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
            float f = activity.getResources().getDisplayMetrics().density;
            LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams((int) (i * f), -2);
            layoutParams.gravity = 1;
            layoutParams.setMargins(0, (int) (f * 8.0f), 0, 0);
            imageView.setLayoutParams(layoutParams);
            return imageView;
        } catch (Throwable unused) {
            return null;
        }
    }

    public static boolean shouldShow(Context context) {
        return !never(context);
    }

    /* JADX WARN: Type inference failed for: r16v1, types: [com.ledao.univ.DevNote$1] */
    public static void show(final Activity activity, final Runnable runnable) {
        Button button;
        if (activity == null || activity.isFinishing() || showing) {
            return;
        }
        showing = true;
        boolean z = sp(activity).getBoolean(K_SEEN, false);
        int bg = Mbe.BG;
        int fg = Mbe.INK;
        int accent = Mbe.TEAL_DARK;
        float f = activity.getResources().getDisplayMetrics().density;
        LinearLayout linearLayout = new LinearLayout(activity);
        linearLayout.setOrientation(1);
        float f2 = f * 14.0f;
        linearLayout.setBackground(Mbe.box(activity, Mbe.WHITE, 22f));
        int i = (int) (16.0f * f);
        linearLayout.setPadding(i, (int) f2, i, (int) (f * 12.0f));
        LinearLayout headRow = new LinearLayout(activity);
        headRow.setOrientation(0);
        headRow.setGravity(16);
        TextView textView = new TextView(activity);
        textView.setText("开发者留言");
        textView.setTextSize(18.0f);
        textView.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        textView.setTextColor(fg);
        textView.setGravity(8388611);
        headRow.addView(textView, new LinearLayout.LayoutParams(0, -2, 1.0f));
        MascotView devMascot = new MascotView(activity);
        headRow.addView(devMascot, new LinearLayout.LayoutParams((int) (46.0f * f), (int) (48.0f * f)));
        linearLayout.addView(headRow);
        TextView textView2 = new TextView(activity);
        textView2.setTextSize(12.5f);
        textView2.setTextColor(Mbe.RED_DARK);
        textView2.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        int i2 = (int) (6.0f * f);
        textView2.setPadding(0, i2, 0, i2);
        textView2.setText("请务必阅读开发者留言");
        if (z) {
            textView2.setVisibility(8);
        }
        linearLayout.addView(textView2);
        TextView textView3 = new TextView(activity);
        textView3.setText(MESSAGE);
        textView3.setTextSize(13.0f);
        textView3.setTextColor(fg);
        textView3.setLineSpacing(3.0f * f, 1.15f);
        LinearLayout linearLayout2 = new LinearLayout(activity);
        linearLayout2.setOrientation(1);
        linearLayout2.addView(textView3);
        ImageView qrView = qrView(activity, 150);
        if (qrView != null) {
            linearLayout2.addView(qrView);
            TextView textView4 = new TextView(activity);
            textView4.setText("支付宝扫这个码就行（不扫也完全不影响功能）");
            textView4.setTextSize(11.5f);
            textView4.setTextColor(Mbe.INK2);
            textView4.setGravity(1);
            textView4.setPadding(0, i2, 0, (int) (f * 4.0f));
            linearLayout2.addView(textView4);
        }
        ScrollView scrollView = new ScrollView(activity);
        scrollView.addView(linearLayout2);
        int i3 = (int) (8.0f * f);
        scrollView.setPadding(0, (int) (4.0f * f), 0, i3);
        linearLayout.addView(scrollView, new LinearLayout.LayoutParams(-1, Math.min((int) (activity.getResources().getDisplayMetrics().heightPixels * 0.38d), (int) (220.0f * f))));
        final TextView textView5 = new TextView(activity);
        textView5.setTextSize(12.0f);
        textView5.setTextColor(Mbe.ORANGE_DARK);
        textView5.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        textView5.setPadding(0, (int) (2.0f * f), 0, i3);
        textView5.setVisibility(!z ? 0 : 8);
        linearLayout.addView(textView5);
        final CheckBox checkBox = new CheckBox(activity);
        checkBox.setText("未来都不弹出此窗口");
        checkBox.setTextSize(12.5f);
        checkBox.setTextColor(fg);
        checkBox.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        checkBox.setChecked(false);
        checkBox.setVisibility(0);
        linearLayout.addView(checkBox);
        linearLayout.addView(copyRow(activity));
        final Button button2 = new Button(activity);
        button2.setAllCaps(false);
        button2.setTextSize(14.0f);
        button2.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        button2.setBackground(Mbe.buttonBg(activity, Mbe.TEAL, 14f));
        button2.setTextColor(Mbe.INK);
        Sketch.press(button2);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, (int) (f * 44.0f));
        layoutParams.setMargins(0, i3, 0, 0);
        linearLayout.addView(button2, layoutParams);
        Sketch.applyFonts(linearLayout);
        final AlertDialog create = new AlertDialog.Builder(activity).setView(linearLayout).setCancelable(false).create();
        if (create.getWindow() != null) {
            create.getWindow().setBackgroundDrawable(new ColorDrawable(0));
        }
        final CountDownTimer[] countDownTimerArr = new CountDownTimer[1];
        final Runnable runnable2 = new Runnable() { // from class: com.ledao.univ.DevNote$$ExternalSyntheticLambda1
            @Override // java.lang.Runnable
            public final void run() {
                DevNote.lambda$show$0(countDownTimerArr, activity, checkBox, create, runnable);
            }
        };
        if (z) {
            button = button2;
            button.setText("关闭");
            create.setCancelable(true);
            create.setCanceledOnTouchOutside(true);
        } else {
            button2.setEnabled(false);
            button2.setAlpha(0.55f);
            button2.setText("请先阅读（30 秒后可关闭）");
            create.setCancelable(false);
            button = button2;
            countDownTimerArr[0] = new CountDownTimer(30000L, 1000L) { // from class: com.ledao.univ.DevNote.1
                @Override // android.os.CountDownTimer
                public void onFinish() {
                    textView5.setText("✔ 已可关闭。以后打开不再有这个时间限制。");
                    textView5.setTextColor(Mbe.TEAL_DARK);
                    button2.setEnabled(true);
                    button2.setAlpha(1.0f);
                    button2.setText("我已阅读完毕，关闭");
                }

                @Override // android.os.CountDownTimer
                public void onTick(long j) {
                    int ceil = (int) Math.ceil(j / 1000.0d);
                    textView5.setText("⏳ 首次使用需停留阅读：" + ceil + " 秒后才能关闭");
                    button2.setText("请先阅读（" + ceil + " 秒后可关闭）");
                }
            }.start();
        }
        button.setOnClickListener(new View.OnClickListener() { // from class: com.ledao.univ.DevNote$$ExternalSyntheticLambda2
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                runnable2.run();
            }
        });
        create.setOnCancelListener(new DialogInterface.OnCancelListener() { // from class: com.ledao.univ.DevNote$$ExternalSyntheticLambda3
            @Override // android.content.DialogInterface.OnCancelListener
            public final void onCancel(DialogInterface dialogInterface) {
                DevNote.lambda$show$2(activity, checkBox, runnable, dialogInterface);
            }
        });
        try {
            create.show();
        } catch (Throwable unused) {
            showing = false;
            if (runnable != null) {
                runnable.run();
            }
        }
    }

    private static SharedPreferences sp(Context context) {
        return context.getSharedPreferences(AppPrefs.NAME, 0);
    }

    public static View tipBlock(Activity activity) {
        float f = activity.getResources().getDisplayMetrics().density;
        int fg = Mbe.INK;
        LinearLayout linearLayout = new LinearLayout(activity);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(0, (int) (12.0f * f), 0, 0);
        TextView textView = new TextView(activity);
        textView.setText(TIP_TEXT);
        textView.setTextSize(12.5f);
        textView.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        textView.setTextColor(fg);
        textView.setLineSpacing(3.0f * f, 1.15f);
        linearLayout.addView(textView);
        ImageView qrView = qrView(activity, 230);
        if (qrView != null) {
            linearLayout.addView(qrView);
            TextView textView2 = new TextView(activity);
            textView2.setText("支付宝扫这个码就行（另一个手机扫、或者截图下来扫都可以）；不扫也完全没关系，功能一个不少。");
            textView2.setTextSize(11.5f);
            textView2.setTextColor(Mbe.INK2);
            textView2.setGravity(1);
            textView2.setPadding(0, (int) (f * 6.0f), 0, 0);
            linearLayout.addView(textView2);
        }
        return linearLayout;
    }
}
