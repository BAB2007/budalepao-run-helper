package com.ledao.univ;

import android.app.Activity;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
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

    private static TextView cell(Activity activity, String str, int color, int gravity, boolean bold) {
        TextView label = UiKit.label(activity, str, 10.5f);
        label.setTextColor(color);
        if (bold) {
            label.setTypeface(Typeface.DEFAULT_BOLD);
        }
        label.setGravity(gravity);
        label.setLineSpacing(Q.dp(activity, 1), 1.0f);
        label.setPadding(Q.dp(activity, 5), Q.dp(activity, 5), Q.dp(activity, 5), Q.dp(activity, 5));
        return label;
    }

    private static LinearLayout.LayoutParams cellLp(Activity a, int i) {
        return new LinearLayout.LayoutParams(0, -2, W[i]);
    }

    private static LinearLayout headRow(Activity activity) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Sketch.flat(activity, Mbe.TEAL_SOFT, Mbe.INK, 12f));
        for (int i = 0; i < HEAD.length; i++) {
            row.addView(cell(activity, HEAD[i], Mbe.INK,
                    Gravity.CENTER_VERTICAL | (i == 0 ? Gravity.START : Gravity.CENTER), true), cellLp(activity, i));
        }
        return row;
    }

    private static LinearLayout dataRow(Activity activity, String[] strArr, boolean zebra) {
        LinearLayout wrap = new LinearLayout(activity);
        wrap.setOrientation(LinearLayout.VERTICAL);
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundColor(zebra ? 0xFFFFF6E6 : Mbe.WHITE);
        for (int i = 0; i < strArr.length && i < W.length; i++) {
            row.addView(cell(activity, strArr[i], i == 0 ? Mbe.INK : Mbe.INK2,
                    Gravity.CENTER_VERTICAL | (i == 0 ? Gravity.START : Gravity.CENTER), i == 0), cellLp(activity, i));
        }
        wrap.addView(row, new LinearLayout.LayoutParams(-1, -2));
        View line = new View(activity);
        line.setBackgroundColor(Sketch.alpha(Mbe.INK, 0.10f));
        wrap.addView(line, new LinearLayout.LayoutParams(-1, Math.max(1, Q.dp(activity, 1))));
        return wrap;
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

    private static TextView partRow(Activity activity, String str) {
        TextView label = new TextView(activity);
        label.setText("  " + str);
        label.setTextSize(11.0f);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setTextColor(Mbe.INK);
        label.setGravity(Gravity.CENTER_VERTICAL);
        label.setBackground(Sketch.flat(activity, Mbe.ORANGE_SOFT, Mbe.INK, 999f));
        label.setPadding(Q.dp(activity, 10), Q.dp(activity, 5), Q.dp(activity, 10), Q.dp(activity, 6));
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
        layoutParams.topMargin = Q.dp(activity, 8);
        layoutParams.bottomMargin = Q.dp(activity, 6);
        label.setLayoutParams(layoutParams);
        return label;
    }

    public static void show(final Activity activity) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        try {
            final LinearLayout card = Mbe.dialogCard(activity);

            LinearLayout head = new LinearLayout(activity);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            ImageView ic = new ImageView(activity);
            ic.setImageDrawable(new MbeIcon(activity, "table", 24f));
            head.addView(ic, new LinearLayout.LayoutParams(Q.dp(activity, 28), Q.dp(activity, 28)));
            TextView title = UiKit.label(activity, "数据发送对照表", 18.0f);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setTextColor(Mbe.INK);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1.0f);
            tlp.leftMargin = Q.dp(activity, 9);
            head.addView(title, tlp);
            head.addView(Mbe.chip(activity, "同一行对着看", Mbe.TEAL_SOFT, Mbe.TEAL_DARK));
            card.addView(head);

            final ScrollView sv = new ScrollView(activity);
            sv.setFillViewport(false);
            LinearLayout body = new LinearLayout(activity);
            body.setOrientation(LinearLayout.VERTICAL);
            TextView desc = UiKit.label(activity, "一场跑步，两边各自发了哪些数据 · 同一行对着看", 11.0f);
            desc.setTextColor(Mbe.INK2);
            desc.setPadding(0, Q.dp(activity, 4), 0, Q.dp(activity, 8));
            body.addView(desc);

            LinearLayout table = new LinearLayout(activity);
            table.setOrientation(LinearLayout.VERTICAL);
            table.setBackground(Sketch.flat(activity, Mbe.WHITE, Mbe.INK, 16f));
            table.setPadding(Q.dp(activity, 7), Q.dp(activity, 7), Q.dp(activity, 7), Q.dp(activity, 7));
            table.addView(headRow(activity), new LinearLayout.LayoutParams(-1, -2));
            boolean zebra = false;
            for (String[] strArr : ROWS) {
                if (strArr.length == 1) {
                    table.addView(partRow(activity, strArr[0]), new LinearLayout.LayoutParams(-1, -2));
                    zebra = false;
                } else {
                    table.addView(dataRow(activity, strArr, zebra), new LinearLayout.LayoutParams(-1, -2));
                    zebra = !zebra;
                }
            }
            body.addView(table, new LinearLayout.LayoutParams(-1, -2));

            TextView notes = UiKit.label(activity, join(NOTES), 10.5f);
            notes.setTextColor(Mbe.INK2);
            notes.setLineSpacing(Q.dp(activity, 2), 1.08f);
            notes.setPadding(0, Q.dp(activity, 9), 0, Q.dp(activity, 4));
            body.addView(notes);
            sv.addView(body, new ScrollView.LayoutParams(-1, -2));
            int maxH = Math.min((int) (activity.getResources().getDisplayMetrics().heightPixels * 0.62d), Q.dp(activity, 470));
            card.addView(sv, new LinearLayout.LayoutParams(-1, maxH));

            final android.app.AlertDialog[] holder = new android.app.AlertDialog[1];
            card.addView(Mbe.dialogBtn(activity, "知道了", Mbe.TEAL, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (holder[0] != null) {
                        holder[0].dismiss();
                    }
                }
            }));
            holder[0] = Mbe.showCardDialog(activity, card);
            sv.post(new Runnable() {
                @Override
                public void run() {
                    sv.scrollTo(0, 0);
                }
            });
        } catch (Throwable th) {
            if (activity instanceof MainActivity) {
                ((MainActivity) activity).logFail("打开数据发送对照表", th);
            }
        }
    }
}
