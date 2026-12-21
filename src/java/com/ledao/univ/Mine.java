package com.ledao.univ;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * ★ v5.0.47：「我的」—— 个人中心 / 乐跑记录 / 周校排行。
 *
 * 全部走助手自己手里的令牌（只读接口，不会轮换 refresh_token）：
 *   个人中心   User/User                明文 + 签名A
 *   乐跑记录   Run2/allRecordList       明文 + 签名A，参数 page + year（独立页 RecordListActivity）
 *   周校排行   Run/getTotalRank         明文 + 签名A，参数 type=3(学校) category=2(乐跑榜) period=1(周) page=1
 * 令牌失效（101/102）时由 Ledao.call 统一标红首页的「登录态」。
 */
public final class Mine {

    static final int COL_INK = Mbe.INK;
    static final int COL_INK2 = Mbe.INK2;

    private Mine() {
    }

    static final Ledao.Log QUIET = new Ledao.Log() {
        @Override
        public void log(String str) {
        }

        @Override
        public void onFaceDone(double d, boolean z, int i, String str) {
        }

        @Override
        public void onFaceInvalid(double d, double d2) {
        }

        @Override
        public void onFacePre(boolean z, int i, String str) {
        }

        @Override
        public void onFaceScan(double d) {
        }

        @Override
        public void onFlash(String str, boolean z) {
        }

        @Override
        public void onKeyPoints(List<double[]> list, List<String> list2) {
        }

        @Override
        public void onPlan(List<double[]> list, List<double[]> list2) {
        }

        @Override
        public void onRoute(List<double[]> list, List<double[]> list2, double d, double d2, int i) {
        }

        @Override
        public void onRoute(List<double[]> list, List<double[]> list2, double d, double d2, int i, double d3) {
        }

        @Override
        public void onTermStats(int i, int i2) {
        }

        @Override
        public void onTick(double d, double d2, long j, int i) {
        }
    };

    static int dp(Context c, int v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    static String identOf(Context c) {
        try {
            SharedPreferences sp = c.getSharedPreferences("ledao", 0);
            String s = sp.getString("ident", "");
            return Ledao.sanitizeIdent(s == null ? "" : s);
        } catch (Throwable unused) {
            return "";
        }
    }

    // ───────────────────────── 个人中心 ─────────────────────────

    public static void showProfile(final Activity activity) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        final String ident = identOf(activity);
        if (ident.length() == 0) {
            toast(activity, "还没有身份 —— 先点「提取令牌」");
            return;
        }
        final LinearLayout card = Mbe.dialogCard(activity);
        card.addView(dialogHead(activity, "user", "个人中心"));
        final TextView loading = new TextView(activity);
        loading.setText("正在读取个人资料…");
        loading.setTextSize(13.0f);
        loading.setTextColor(COL_INK2);
        loading.setPadding(dp(activity, 4), dp(activity, 18), dp(activity, 4), dp(activity, 18));
        loading.setGravity(Gravity.CENTER);
        final ScrollView sv = new ScrollView(activity);
        sv.setFocusable(false);
        final LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.addView(loading, new LinearLayout.LayoutParams(-1, -2));
        sv.addView(body, new ScrollView.LayoutParams(-1, -2));
        int h = Math.min((int) (activity.getResources().getDisplayMetrics().heightPixels * 0.60d), dp(activity, 440));
        card.addView(sv, new LinearLayout.LayoutParams(-1, h));
        final android.app.AlertDialog[] dlgHolder = new android.app.AlertDialog[1];
        card.addView(Mbe.dialogBtn(activity, "关闭", Mbe.TEAL, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (dlgHolder[0] != null) {
                    dlgHolder[0].dismiss();
                }
            }
        }));
        dlgHolder[0] = Mbe.showCardDialog(activity, card);
        new Thread(new Runnable() {
            @Override
            public void run() {
                String err = null;
                String[][] rows = null;
                try {
                    Ledao ledao = new Ledao(QUIET);
                    ledao.parseIdentity(ident);
                    JSONObject resp = ledao.callReadOnly("User/User", null, 0, false);
                    int st = resp == null ? -1 : resp.optInt("status", -1);
                    if (st != 1) {
                        err = failText(resp, "个人中心");
                    } else {
                        JSONObject d = resp.optJSONObject("data");
                        if (d == null) {
                            err = "服务端没有返回个人资料";
                        } else {
                            rows = profileRows(d, ident);
                        }
                    }
                } catch (Throwable th) {
                    err = "读取失败：" + Err.one(th);
                }
                final String fErr = err;
                final String[][] fRows = rows;
                activity.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (activity.isFinishing()) {
                            return;
                        }
                        body.removeAllViews();
                        if (fErr != null || fRows == null) {
                            TextView tv = new TextView(activity);
                            tv.setText(fErr == null ? "没有数据" : fErr);
                            tv.setTextSize(12.5f);
                            tv.setTextColor(Mbe.RED_DARK);
                            tv.setLineSpacing(dp(activity, 3), 1.12f);
                            tv.setPadding(dp(activity, 4), dp(activity, 10), dp(activity, 4), dp(activity, 10));
                            body.addView(tv);
                            return;
                        }
                        body.addView(buildKvBox(activity, fRows));
                        sv.scrollTo(0, 0);
                    }
                });
            }
        }, "mine-profile").start();
    }

    private static String[][] profileRows(JSONObject d, String ident) {
        java.util.ArrayList<String[]> out = new java.util.ArrayList<>();
        out.add(new String[]{"姓名", str(d, "name")});
        String uid = d.optString("uid", "");
        if (uid.length() == 0) {
            uid = identValue(ident, "uid");
        }
        out.add(new String[]{"UID", uid.length() > 0 ? uid : "—"});
        out.add(new String[]{"学校", str(d, "school_name")});
        out.add(new String[]{"学号", str(d, "student_num")});
        int role = d.optInt("role", -1);
        String roleTxt = role == 1 ? "学生" : role == 2 ? "教职工" : role == 3 ? "校友" : (role < 0 ? "—" : ("其他（" + role + "）"));
        out.add(new String[]{"身份", roleTxt});
        int ss = d.optInt("student_status", -1);
        String ssTxt = ss == 2 ? "已认证" : ss == 1 ? "审核中" : ss == 3 ? "审核未通过"
                : (ss == 4 || ss == 5) ? "账号已禁用" : "未认证";
        out.add(new String[]{"认证状态", ssTxt});
        out.add(new String[]{"积分", num(d, "points")});
        out.add(new String[]{"乐跑记录", num(d, "run_record_num") + " 条"});
        out.add(new String[]{"累计跑步", num(d, "log_num") + " 次"});
        out.add(new String[]{"完成场次", num(d, "finish_num") + " 次"});
        out.add(new String[]{"校内排名", rankText(num(d, "my_rank"))});
        out.add(new String[]{"运动天数", num(d, "run_days") + " 天"});
        String lvl = "";
        JSONObject ur = d.optJSONObject("user_rank");
        if (ur != null) {
            lvl = ur.optString("rank_name", "");
        }
        if (lvl.length() == 0) {
            lvl = firstNonEmpty(d.optString("UserLevelStr", ""), "");
        }
        out.add(new String[]{"等级", lvl.length() > 0 ? lvl : "—"});
        String gender = d.optString("sex", "");
        if (gender.length() > 0) {
            out.add(new String[]{"性别", gender});
        }
        String sig = d.optString("signature", "");
        if (sig.length() > 0) {
            out.add(new String[]{"签名", sig});
        }
        String phone = d.optString("phone", "");
        if (phone.length() >= 7) {
            out.add(new String[]{"手机", phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4)});
        }
        return out.toArray(new String[0][]);
    }

    // ───────────────────────── 乐跑记录（独立页，步道乐跑本体样式） ─────────────────────────

    public static void showRecords(final Activity activity) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        if (identOf(activity).length() == 0) {
            toast(activity, "还没有身份 —— 先点「提取令牌」");
            return;
        }
        RecordListActivity.start(activity);
    }

    // ───────────────────────── 周校排行 ─────────────────────────

    public static void showRank(final Activity activity) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        final String ident = identOf(activity);
        if (ident.length() == 0) {
            toast(activity, "还没有身份 —— 先点「提取令牌」");
            return;
        }
        final LinearLayout card = Mbe.dialogCard(activity);
        card.addView(dialogHead(activity, "rank", "周校排行"));
        final TextView loading = new TextView(activity);
        loading.setText("正在读取周校排行…");
        loading.setTextSize(13.0f);
        loading.setTextColor(COL_INK2);
        loading.setPadding(dp(activity, 4), dp(activity, 18), dp(activity, 4), dp(activity, 18));
        loading.setGravity(Gravity.CENTER);
        final ScrollView sv = new ScrollView(activity);
        sv.setFocusable(false);
        final LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.addView(loading, new LinearLayout.LayoutParams(-1, -2));
        sv.addView(body, new ScrollView.LayoutParams(-1, -2));
        int h = Math.min((int) (activity.getResources().getDisplayMetrics().heightPixels * 0.62d), dp(activity, 460));
        card.addView(sv, new LinearLayout.LayoutParams(-1, h));
        final android.app.AlertDialog[] dlgHolder = new android.app.AlertDialog[1];
        card.addView(Mbe.dialogBtn(activity, "关闭", Mbe.TEAL, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (dlgHolder[0] != null) {
                    dlgHolder[0].dismiss();
                }
            }
        }));
        dlgHolder[0] = Mbe.showCardDialog(activity, card);
        new Thread(new Runnable() {
            @Override
            public void run() {
                String err = null;
                JSONObject data = null;
                try {
                    Ledao ledao = new Ledao(QUIET);
                    ledao.parseIdentity(ident);
                    java.util.TreeMap<String, String> q = new java.util.TreeMap<>();
                    q.put("type", "3");      // 3 = 学校
                    q.put("category", "2");  // 2 = 乐跑榜
                    q.put("period", "1");    // 1 = 周榜
                    q.put("page", "1");
                    JSONObject resp = ledao.callReadOnly("Run/getTotalRank", q, 0, false);
                    int st = resp == null ? -1 : resp.optInt("status", -1);
                    if (st != 1) {
                        err = failText(resp, "周校排行");
                    } else {
                        data = resp.optJSONObject("data");
                        if (data == null) {
                            err = "服务端没有返回排行";
                        }
                    }
                } catch (Throwable th) {
                    err = "读取失败：" + Err.one(th);
                }
                final String fErr = err;
                final JSONObject fData = data;
                activity.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (activity.isFinishing()) {
                            return;
                        }
                        body.removeAllViews();
                        if (fErr != null || fData == null) {
                            TextView tv = new TextView(activity);
                            tv.setText(fErr == null ? "没有数据" : fErr);
                            tv.setTextSize(12.5f);
                            tv.setTextColor(Mbe.RED_DARK);
                            tv.setLineSpacing(dp(activity, 3), 1.12f);
                            tv.setPadding(dp(activity, 4), dp(activity, 10), dp(activity, 4), dp(activity, 10));
                            body.addView(tv);
                            return;
                        }
                        buildRankBody(activity, body, fData);
                        sv.scrollTo(0, 0);
                    }
                });
            }
        }, "mine-rank").start();
    }

    private static void buildRankBody(Activity a, LinearLayout body, JSONObject d) {
        LinearLayout head = new LinearLayout(a);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setBackground(Sketch.flat(a, Mbe.TEAL_SOFT, Mbe.INK, 16f));
        head.setPadding(dp(a, 12), dp(a, 9), dp(a, 12), dp(a, 10));
        TextView t1 = UiKit.label(a, "本周 · 学校榜（乐跑榜）", 13.0f);
        t1.setTypeface(Typeface.DEFAULT_BOLD);
        t1.setTextColor(Mbe.INK);
        head.addView(t1);
        JSONArray my = d.optJSONArray("my_rank");
        if (my != null && my.length() > 0) {
            JSONObject me = my.optJSONObject(0);
            if (me != null) {
                TextView t2 = UiKit.label(a, "我的排名：第 " + rankText(me.optString("rank", "—"))
                        + " 名 · " + me.optString("distance", "—") + " 公里 · "
                        + me.optString("score_num", "—") + " 次", 12.0f);
                t2.setTextColor(Mbe.TEAL_DARK);
                t2.setTypeface(Typeface.DEFAULT_BOLD);
                t2.setPadding(0, dp(a, 4), 0, 0);
                head.addView(t2);
            }
        }
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, -2);
        hlp.bottomMargin = dp(a, 8);
        body.addView(head, hlp);

        JSONArray list = d.optJSONArray("rank_list");
        if (list == null || list.length() == 0) {
            TextView tv = UiKit.label(a, "暂无排行数据", 12.5f);
            tv.setTextColor(COL_INK2);
            tv.setPadding(dp(a, 4), dp(a, 10), dp(a, 4), dp(a, 10));
            body.addView(tv);
            return;
        }
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(Sketch.flat(a, Mbe.CREAM, Mbe.INK, 16f));
        box.setPadding(dp(a, 8), dp(a, 6), dp(a, 8), dp(a, 6));
        int n = Math.min(list.length(), 30);
        for (int i = 0; i < n; i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) {
                continue;
            }
            String rank = o.optString("rank", String.valueOf(i + 1));
            String name = o.optString("name", "—");
            String dist = o.optString("distance", "—");
            String cnt = o.optString("score_num", "—");
            String school = o.optString("school_name", "");
            LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(a, 5), 0, dp(a, 5));

            TextView rk = new TextView(a);
            rk.setText(rank);
            rk.setTextSize(11.5f);
            rk.setTypeface(Typeface.DEFAULT_BOLD);
            rk.setGravity(Gravity.CENTER);
            rk.setTextColor(i < 3 ? Mbe.INK : Mbe.INK2);
            rk.setBackground(Sketch.flat(a, i == 0 ? Mbe.YELLOW : i == 1 ? Mbe.TEAL_SOFT : i == 2 ? Mbe.ORANGE_SOFT : Mbe.WHITE,
                    Mbe.INK, 999f));
            rk.setPadding(dp(a, 7), dp(a, 3), dp(a, 7), dp(a, 4));
            row.addView(rk, new LinearLayout.LayoutParams(dp(a, 34), -2));

            LinearLayout mid = new LinearLayout(a);
            mid.setOrientation(LinearLayout.VERTICAL);
            mid.setPadding(dp(a, 8), 0, dp(a, 4), 0);
            TextView nm = UiKit.label(a, name, 12.5f);
            nm.setTextColor(Mbe.INK);
            nm.setTypeface(Typeface.DEFAULT_BOLD);
            nm.setSingleLine(true);
            mid.addView(nm);
            if (school.length() > 0) {
                TextView sc = UiKit.label(a, school, 10.0f);
                sc.setTextColor(COL_INK2);
                sc.setSingleLine(true);
                mid.addView(sc);
            }
            row.addView(mid, new LinearLayout.LayoutParams(0, -2, 1.0f));

            TextView val = UiKit.label(a, dist + " 公里 · " + cnt + " 次", 11.0f);
            val.setTextColor(Mbe.TEAL_DARK);
            val.setTypeface(Typeface.DEFAULT_BOLD);
            val.setGravity(Gravity.END);
            row.addView(val);
            box.addView(row);
            if (i < n - 1) {
                View div = new View(a);
                div.setBackgroundColor(Sketch.alpha(Mbe.INK, 0.12f));
                box.addView(div, new LinearLayout.LayoutParams(-1, Math.max(1, dp(a, 1))));
            }
        }
        body.addView(box, new LinearLayout.LayoutParams(-1, -2));
        TextView foot = UiKit.label(a, "…… 第 1 页 · 仅显示前 " + n + " 名", 10.5f);
        foot.setTextColor(COL_INK2);
        foot.setPadding(dp(a, 4), dp(a, 8), dp(a, 4), dp(a, 2));
        body.addView(foot);
    }

    // ───────────────────────── 小工具 ─────────────────────────

    private static View dialogHead(Activity a, String iconName, String title) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, 0, 0, dp(a, 8));
        android.widget.ImageView iv = new android.widget.ImageView(a);
        iv.setImageDrawable(new MbeIcon(a, iconName, 26f));
        row.addView(iv, new LinearLayout.LayoutParams(dp(a, 30), dp(a, 30)));
        TextView tv = UiKit.label(a, title, 18.0f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(Mbe.INK);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1.0f);
        lp.leftMargin = dp(a, 9);
        row.addView(tv, lp);
        TextView chip = Mbe.chip(a, "只读", Mbe.TEAL_SOFT, Mbe.TEAL_DARK);
        row.addView(chip);
        return row;
    }

    private static View buildKvBox(Activity a, String[][] rows) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(Sketch.flat(a, Mbe.CREAM, Mbe.INK, 16f));
        box.setPadding(dp(a, 11), dp(a, 7), dp(a, 11), dp(a, 7));
        for (int i = 0; i < rows.length; i++) {
            LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(a, 5), 0, dp(a, 5));
            TextView k = UiKit.label(a, rows[i][0], 11.5f);
            k.setTextColor(COL_INK2);
            k.setMinWidth(dp(a, 66));
            row.addView(k);
            TextView v = UiKit.label(a, rows[i][1], 12.5f);
            v.setTextColor(Mbe.INK);
            v.setTypeface(Typeface.DEFAULT_BOLD);
            row.addView(v, new LinearLayout.LayoutParams(0, -2, 1.0f));
            box.addView(row);
            if (i < rows.length - 1) {
                View div = new View(a);
                div.setBackgroundColor(Sketch.alpha(Mbe.INK, 0.12f));
                box.addView(div, new LinearLayout.LayoutParams(-1, Math.max(1, dp(a, 1))));
            }
        }
        return box;
    }

    private static void toast(Activity a, String s) {
        try {
            android.widget.Toast.makeText(a, s, android.widget.Toast.LENGTH_SHORT).show();
        } catch (Throwable unused) {
        }
    }

    static String failText(JSONObject resp, String what) {
        int st = resp == null ? -1 : resp.optInt("status", -1);
        String info = resp == null ? "没有响应" : resp.optString("info", "");
        if (info.length() == 0 && resp != null && resp.has("_err")) {
            info = resp.optString("_err", "");
        }
        StringBuilder sb = new StringBuilder();
        sb.append(what).append("获取失败（status=").append(st);
        if (info != null && info.length() > 0) {
            sb.append("，").append(info);
        }
        sb.append("）");
        if (st == 101 || st == 102) {
            sb.append("\n\n登录态已失效 —— 请重新登录步道乐跑后再点「提取令牌」。");
        }
        return sb.toString();
    }

    static String str(JSONObject o, String key) {
        if (o == null || !o.has(key)) {
            return "—";
        }
        String v = o.optString(key, "");
        return v == null || v.length() == 0 ? "—" : v;
    }

    static String num(JSONObject o, String key) {
        if (o == null || !o.has(key)) {
            return "—";
        }
        String v = o.optString(key, "");
        return v == null || v.length() == 0 ? "—" : v;
    }

    static String firstNonEmpty(String a, String b) {
        if (a != null && a.length() > 0) {
            return a;
        }
        return b == null ? "" : b;
    }

    static String identValue(String ident, String key) {
        try {
            for (String seg : ident.split("&")) {
                int i = seg.indexOf('=');
                if (i > 0 && key.equals(seg.substring(0, i).trim())) {
                    return seg.substring(i + 1).trim();
                }
            }
        } catch (Throwable unused) {
        }
        return "";
    }

    /** 排名 999 在这套接口里表示「999 名以外 / 未上榜」 */
    static String rankText(String raw) {
        try {
            int v = Integer.parseInt(raw.trim());
            if (v >= 999) {
                return "999+";
            }
            return String.valueOf(v);
        } catch (Throwable unused) {
            return raw == null || raw.length() == 0 ? "—" : raw;
        }
    }

    static String fmtTime(String raw) {
        try {
            String s = raw == null ? "" : raw.trim();
            if (s.length() == 0) {
                return "—";
            }
            long v = Long.parseLong(s);
            if (v < 100000000000L) {
                v *= 1000L;
            }
            return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date(v));
        } catch (Throwable unused) {
            return raw == null || raw.length() == 0 ? "—" : raw;
        }
    }

    static String fmtFullTime(String raw) {
        try {
            String s = raw == null ? "" : raw.trim();
            if (s.length() == 0) {
                return "—";
            }
            long v = Long.parseLong(s);
            if (v < 100000000000L) {
                v *= 1000L;
            }
            return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date(v));
        } catch (Throwable unused) {
            return raw == null || raw.length() == 0 ? "—" : raw;
        }
    }

    static String fmtDuration(String raw) {
        try {
            String s = raw == null ? "" : raw.trim();
            if (s.length() == 0) {
                return "—";
            }
            if (s.indexOf(':') >= 0) {
                return s;
            }
            if (s.indexOf('分') >= 0 || s.indexOf('秒') >= 0) {
                return s;
            }
            long sec = (long) Double.parseDouble(s);
            if (sec < 0) {
                return s;
            }
            if (sec >= 3600) {
                return String.format(Locale.US, "%d:%02d:%02d", sec / 3600, (sec % 3600) / 60, sec % 60);
            }
            return String.format(Locale.US, "%d:%02d", sec / 60, sec % 60);
        } catch (Throwable unused) {
            return raw == null || raw.length() == 0 ? "—" : raw;
        }
    }

    /** 平均配速（秒/公里 → m'ss"） */
    static String fmtPace(String distanceKm, String usedSec) {
        try {
            double km = Double.parseDouble(distanceKm);
            double sec = Double.parseDouble(usedSec);
            if (km <= 0.05d || sec <= 0d) {
                return "—";
            }
            long pace = Math.round(sec / km);
            return String.format(Locale.US, "%d'%02d\"", pace / 60, pace % 60);
        } catch (Throwable unused) {
            return "—";
        }
    }

    static int parseInt(String raw, int def) {
        try {
            return Integer.parseInt(raw == null ? "" : raw.trim());
        } catch (Throwable unused) {
            return def;
        }
    }

    static String yearNow() {
        return String.valueOf(Calendar.getInstance().get(Calendar.YEAR));
    }
}
