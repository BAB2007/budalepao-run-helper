package com.ledao.univ;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/* loaded from: classes.dex */
public final class PacketTable {
    private static final String[] HEAD = {"数据", "步道乐跑", "助手"};
    private static final float[] W = {0.42f, 0.29f, 0.29f};
    private static final String[][] ROWS = {new String[]{"① 起跑前"}, new String[]{"身份 / 令牌", "✅ 自己登录", "✅ 读真机的"}, new String[]{"跑区 / 打卡点表", "✅", "✅"}, new String[]{"服务器时间", "✅", "✅"}, new String[]{"开跑规则", "✅", "✅"}, new String[]{"跑区登记", "✅", "✅"}, new String[]{"人脸照片 ①", "✅ 现场拍", "✅ 你传的"}, new String[]{"② 跑中"}, new String[]{"位置上报", "✅ 每 20 秒", "✅ 每 20 秒"}, new String[]{"打卡记录", "✅ 跟位置一起", "✅ 跟位置一起"}, new String[]{"人脸照片 ②", "✅ 中途随机一处", "✅ 中途随机一处"}, new String[]{"陀螺仪", "✅ 分段传", "✅ 分段传"}, new String[]{"③ 收尾"}, new String[]{"轨迹文件", "✅", "✅"}, new String[]{"跑步截图", "✅", "✅"}, new String[]{"客户端日志", "✅", "✅"}, new String[]{"成绩单", "✅", "✅"}, new String[]{"记录详情", "✅", "✅"}};
    private static final String[] NOTES = {"每一行右边两格都是 ✅ —— 接口名、字段名、20 秒的节奏，全照真机抄。", "位置：真机读 GPS，助手按路线算 —— 报文一样，数字是手机算的。", "打卡不单独发请求，压在位置那一拍里（isSignUp=true + 两点坐标）。", "人脸：真机现场拍，助手用你传的两张；type 一样（跑前 0 / 中途 2）。"};

    private PacketTable() {
    }

    private static TextView cell(Activity activity, String str, int i, int i2, boolean z, boolean z2) {
        TextView label = UiKit.label(activity, str, 10.5f);
        if (!z2) {
            i = Q.mix(i, Q.INK2, 0.45f);
        }
        label.setTextColor(i);
        if (z) {
            label.setTypeface(Typeface.DEFAULT_BOLD);
        }
        label.setGravity(i2);
        label.setLineSpacing(Q.dp(activity, 1), 1.0f);
        label.setPadding(Q.dp(activity, 5), Q.dp(activity, 4), Q.dp(activity, 5), Q.dp(activity, 4));
        return label;
    }

    private static LinearLayout.LayoutParams cellLp(Activity activity, int i) {
        return new LinearLayout.LayoutParams(0, -2, W[i]);
    }

    private static LinearLayout dataRow(Activity activity, String[] strArr, boolean z) {
        LinearLayout row = UiKit.row(activity);
        row.setBackgroundColor(z ? Q.mix(-1, Q.PANEL2, 0.45f) : -1);
        int i = 0;
        while (i < strArr.length) {
            Activity activity2 = activity;
            row.addView(cell(activity2, strArr[i], Q.INK, i == 0 ? 8388611 : 1, false, i == 0), cellLp(activity2, i));
            i++;
            activity = activity2;
        }
        return row;
    }

    private static LinearLayout headRow(Activity activity) {
        LinearLayout row = UiKit.row(activity);
        int i = 0;
        row.setBackground(Q.roundRect(activity, Q.PANEL2, 0, 8));
        while (true) {
            String[] strArr = HEAD;
            if (i >= strArr.length) {
                return row;
            }
            Activity activity2 = activity;
            row.addView(cell(activity2, strArr[i], Q.INK, 8388611, true, true), cellLp(activity2, i));
            i++;
            activity = activity2;
        }
    }

    private static String join(String[] strArr) {
        StringBuilder sb = new StringBuilder();
        for (String str : strArr) {
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(str);
        }
        return sb.toString();
    }

    static /* synthetic */ void lambda$show$0(LinearLayout linearLayout, int i, ScrollView scrollView) {
        ViewGroup.LayoutParams layoutParams;
        try {
            int height = linearLayout.getHeight();
            if (height <= 0 || height >= i || (layoutParams = scrollView.getLayoutParams()) == null || layoutParams.height == height) {
                return;
            }
            layoutParams.height = height;
            scrollView.setLayoutParams(layoutParams);
        } catch (Throwable unused) {
        }
    }

    private static TextView partRow(Activity activity, String str) {
        TextView label = UiKit.label(activity, str, 10.5f);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setTextColor(Q.INK);
        label.setBackground(Q.roundRect(activity, Q.mix(-1, Q.MINT, 0.3f), 0, 7));
        label.setPadding(Q.dp(activity, 8), Q.dp(activity, 4), Q.dp(activity, 8), Q.dp(activity, 4));
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.topMargin = Q.dp(activity, 6);
        label.setLayoutParams(layoutParams);
        return label;
    }

    public static void show(Activity activity) {
        if (activity == null) {
            return;
        }
        try {
            final LinearLayout col = UiKit.col(activity);
            col.setPadding(Q.dp(activity, 10), Q.dp(activity, 2), Q.dp(activity, 10), Q.dp(activity, 4));
            TextView label = UiKit.label(activity, "一场跑步，两边各自发了哪些数据 · 同一行对着看", 11.0f);
            label.setTextColor(Q.INK2);
            label.setPadding(0, 0, 0, Q.dp(activity, 6));
            col.addView(label);
            LinearLayout col2 = UiKit.col(activity);
            col2.addView(headRow(activity));
            boolean z = false;
            for (String[] strArr : ROWS) {
                if (strArr.length == 1) {
                    col2.addView(partRow(activity, strArr[0]));
                    z = false;
                } else {
                    col2.addView(dataRow(activity, strArr, z));
                    z = !z;
                }
            }
            col.addView(col2);
            TextView label2 = UiKit.label(activity, join(NOTES), 10.5f);
            label2.setTextColor(Q.INK2);
            label2.setLineSpacing(Q.dp(activity, 2), 1.0f);
            label2.setPadding(0, Q.dp(activity, 9), 0, 0);
            col.addView(label2);
            final ScrollView scrollView = new ScrollView(activity);
            scrollView.addView(col);
            final int i = (int) (activity.getResources().getDisplayMetrics().heightPixels * 0.7f);
            scrollView.setLayoutParams(new LinearLayout.LayoutParams(-1, i));
            AlertDialog create = new AlertDialog.Builder(activity).setTitle("📦 数据发送对照表").setView(scrollView).setPositiveButton("知道了", (DialogInterface.OnClickListener) null).create();
            create.show();
            Q.style(activity, create);
            col.post(new Runnable() { // from class: com.ledao.univ.PacketTable$$ExternalSyntheticLambda0
                @Override // java.lang.Runnable
                public final void run() {
                    PacketTable.lambda$show$0(col, i, scrollView);
                }
            });
        } catch (Throwable th) {
            if (activity instanceof MainActivity) {
                ((MainActivity) activity).logFail("打开数据发送对照表", th);
            }
        }
    }
}
