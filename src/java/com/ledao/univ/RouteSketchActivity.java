package com.ledao.univ;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import org.json.JSONObject;

/**
 * RouteSketchActivity —— 「规划路线」全屏界面（通用版：只跑你画的这条）
 *
 * 口径（2026-11 定）：
 *   1) 自由画 —— 不吸附、不替你改线，笔怎么走就怎么跑；
 *   2) 踩点靠「点亮」—— 线一进打卡点 25 m，那个点当场变亮绿 + ✓ + 名字（静默，不震动）；
 *   3) 报点由线决定 —— 踩到的点里按沿线顺序取首尾两个报给服务端；
 *   4) 一场一废 —— 跑成功一场后路线存档清空，下一场要重新画；
 *      ★ v5.0.20：地图上不再把「上一场用过的点」标灰写「已用」—— 所有没选中的点长得一样；
 *      ★ v5.0.31：同点 / 同线不再拦截「完成」（有的学校点少、场地小，允许与上一场相同）；
 *      ★ v5.0.49：随机抽点不再优先避开上一场用过的点（全跑区点平等）；
 *                  新增「手动选择打卡点」—— 地图上直接点选本场必过的点；
 *   5) 线不合法就**禁止开跑** —— 必过点 / 里程 / 离起点 2 km / 跑区 / 30 m 踩点余量，全过才让点「完成」。
 *
 * 一律不再「自动补圈」「自动把点插进线里」：那是把跑变成另一条线，跟「只跑我画的」相违。
 */
public final class RouteSketchActivity extends Activity implements SketchView.Listener {

    public static final String EXTRA_PTS = "pts";
    public static final String EXTRA_KM = "km";
    public static final String EXTRA_HIT = "hit";
    public static final String EXTRA_CPT = "cpt";
    public static final String EXTRA_INFO = "info";
    /** 本场报给服务端的打卡点（cps 下标），一般两个 */
    public static final String EXTRA_MUST = "must";
    public static final int REQ_SKETCH = 21543;

    private SketchView view;
    private TextView tvInfo;
    private TextView tvSub;
    private Button btnDone;
    private Button btnUndo;
    private Button btnRefresh;
    /** ★ v5.0.49：手动选择打卡点 */
    private Button btnPick;
    private Button btnPickCancel;
    private Button btnPickClear;
    private Button btnPickOk;
    private LinearLayout normalBar;
    private LinearLayout pickBar;
    private TextView tvTip;
    /** 正在手动选点（底部换成 取消 / 清空重选 / 确定，地图上点击只选点不画线） */
    private boolean picking;
    private int pickNeed = 2;
    private int[] pickBefore = new int[0];
    /** 正在向服务端要最新点表 —— 这段时间按钮置灰，别连点 */
    private boolean refreshing;
    private long refreshedAtMs;
    private Campus campus;
    private SchoolRule rule;
    private RouteUsed.Rec used = new RouteUsed.Rec();

    private double minKm = 2.0d;
    private double maxKm = 10.0d;

    /** 本场必过的那几个点（点表下标）—— 进场就按本校规则选好，个数固定的 */
    private int[] pair = new int[0];
    /** 校验没过的第一处原因（空串 = 全过）；v5.0.31 起不含同点/同线 */
    private String blockWhy = "";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        rule = SchoolRule.load(this);
        campus = Campus.of(this);
        if (rule != null) {
            minKm = rule.minKm > 0.0d ? rule.minKm : 2.0d;
            maxKm = rule.maxKm > 0.0d ? rule.maxKm : 10.0d;
        }
        /* ★ v5.0.27：不再把规则区间夹回写死的 1~10 km —— 规则说多少就是多少 */
        if (minKm < 0.3d) {
            minKm = 2.0d;
        }
        if (maxKm < minKm) {
            maxKm = Math.max(minKm, 10.0d);
        }
        try {
            used = RouteUsed.load(this);
        } catch (Throwable th) {
            android.util.Log.i("LedaoTester", "[规划] 读不到上一场的账：" + Err.one(th));
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackground(Sketch.paper(this, Mbe.BG));

        view = new SketchView(this);
        view.setListener(this);
        view.setCampus(campus);
        /* ★ v5.0.20：不再把「上一场用过的点」交给视图 —— 画面上所有没选中的点长得一样 */
        /* 上次画的笔画先装回来 —— 退出去再进来是接着改，不是从头画 */
        RouteStore.Saved saved = RouteStore.load(this);
        if (saved.hasStrokes()) {
            view.setStrokes(saved.strokes);
            android.util.Log.i("LedaoTester", String.format(Locale.US,
                    "[规划] 上次画的 %d 笔还在（%.2f 公里），先装回来接着改",
                    Integer.valueOf(saved.strokes.size()), Double.valueOf(view.lengthM() / 1000.0d)));
        }
        root.addView(view, new FrameLayout.LayoutParams(-1, -1));

        /* 本场必过点：进场就按本校规则选好，路线上只有这几个会亮 */
        pickMust(saved.must);

        root.addView(buildTop(), topLp());
        root.addView(buildBottom(), bottomLp());
        setContentView(root);
        Sketch.applyFonts(root);

        if (!campus.has()) {
            Toast.makeText(this, "还没有跑区数据 —— 先回主界面点「提取令牌」", Toast.LENGTH_LONG).show();
        } else if (campus.cps.isEmpty()) {
            /* ★ v5.0.21：有点表但一个都属于本跑区 / 服务端压根没给 —— 别让用户对着空白地图猜 */
            Toast.makeText(this, "本跑区没拿到打卡点 —— 点底部「刷新点」按本场跑区重取一次",
                    Toast.LENGTH_LONG).show();
        } else if (campus.ptsSpanM() > 2500.0d) {
            /* ★ v5.0.21：多跑区学校服务端可能把别条跑区的点也塞进来，铺开好几公里。
               以前这种场地的视野被压到 15 级（一屏只装 4 km），远的点全在屏幕外 ——
               用户看到的就是「点了路线规划，一个打卡点都没有」。 */
            Toast.makeText(this, String.format(Locale.US,
                    "打卡点铺开 %.1f 公里 —— 地图整幅缩小了。里面要是有点不属于你要跑的那个校区，点底部「刷新点」按本场跑区重取",
                    Double.valueOf(campus.ptsSpanM() / 1000.0d)), Toast.LENGTH_LONG).show();
        }
        if (used.has()) {
            android.util.Log.i("LedaoTester", "[规划] 上一场跑掉的线：" + used.brief()
                    + " · 签章 " + used.sig + " —— 本场同点/同线也允许（v5.0.31 不拦截）");
        }
        refresh();
    }

    private int dp(int i) {
        return (int) ((i * getResources().getDisplayMetrics().density) + 0.5f);
    }

    private FrameLayout.LayoutParams topLp() {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2);
        lp.gravity = Gravity.TOP;
        lp.setMargins(dp(10), dp(12), dp(10), 0);
        return lp;
    }

    private FrameLayout.LayoutParams bottomLp() {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2);
        lp.gravity = Gravity.BOTTOM;
        lp.setMargins(dp(10), 0, dp(10), dp(12));
        return lp;
    }

    /** 手绘风：原来是一块 GradientDrawable 圆角；有描边的是纸卡，没描边的是贴纸按钮 */
    private static Drawable card(int fill, int stroke, int radiusDp, float density) {
        if (stroke != 0) {
            return Sketch.card(density, fill, Sketch.INK, Math.max(radiusDp, 16f));
        }
        return Sketch.button(density, fill, Sketch.INK, Math.max(radiusDp, 12f));
    }

    private static int dp2(float f, float density) {
        return (int) ((f * density) + 0.5f);
    }

    private View buildTop() {
        float d = getResources().getDisplayMetrics().density;
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(8), dp(8), dp(8), dp(8));
        bar.setBackground(Sketch.card(d, Mbe.WHITE, Mbe.INK, 20f));

        Button back = Mbe.iconButton(this, "back", Mbe.WHITE);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setResult(RESULT_CANCELED);
                finish();
            }
        });
        bar.addView(back, new LinearLayout.LayoutParams(dp(42), dp(42)));

        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setPadding(dp(6), 0, dp(4), 0);
        TextView t = new TextView(this);
        t.setText("规划路线 · 只跑这条");
        t.setTextSize(14.5f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(Mbe.INK);
        TextView s = new TextView(this);
        this.tvSub = s;
        s.setText(campus.has() ? campus.describe() : campus.source);
        s.setTextSize(9.5f);
        s.setTextColor(Mbe.INK2);
        s.setMaxLines(3);
        mid.addView(t);
        mid.addView(s);
        bar.addView(mid, new LinearLayout.LayoutParams(0, -2, 1.0f));

        btnDone = new Button(this);
        btnDone.setText("完成");
        btnDone.setTextSize(13.5f);
        btnDone.setTypeface(Typeface.DEFAULT_BOLD);
        btnDone.setTextColor(Mbe.INK);
        btnDone.setAllCaps(false);
        btnDone.setPadding(dp(14), 0, dp(14), 0);
        btnDone.setMinWidth(0);
        btnDone.setMinimumWidth(0);
        btnDone.setBackground(Mbe.buttonBg(this, Mbe.TEAL, 14f));
        try {
            btnDone.setStateListAnimator(null);
        } catch (Throwable ignoredDone) {
        }
        Sketch.press(btnDone);
        btnDone.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finishSketch();
            }
        });
        bar.addView(btnDone, new LinearLayout.LayoutParams(-2, dp(42)));
        return bar;
    }

    private static final String TIP_NORMAL = "单指划线 · 两指缩放平移 · 橙红「必过」= 本场要踩的点（踩到变绿 ✓ + 名字，25 m 内）·「刷新点」拉最新点表并随机一组 ·「手动选择打卡点」自己挑";

    private View buildBottom() {
        float d = getResources().getDisplayMetrics().density;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(10), dp(12), dp(11));
        box.setBackground(Sketch.card(d, Mbe.WHITE, Mbe.INK, 20f));

        tvInfo = new TextView(this);
        tvInfo.setTextSize(10.5f);
        tvInfo.setTextColor(Mbe.INK);
        tvInfo.setLineSpacing(dp(1), 1.0f);
        box.addView(tvInfo);

        /* ★ v5.0.49：正常操作区两行 —— 第一行「刷新点」「手动选择打卡点」，第二行「回退」「重画」「图例」 */
        normalBar = new LinearLayout(this);
        normalBar.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, -2);
        nlp.setMargins(0, dp(7), 0, 0);
        box.addView(normalBar, nlp);

        LinearLayout rowMain = new LinearLayout(this);
        rowMain.setOrientation(LinearLayout.HORIZONTAL);
        normalBar.addView(rowMain);

        btnRefresh = pill("刷新点", Mbe.TEAL_SOFT, Mbe.TEAL_DARK);
        Mbe.icon(btnRefresh, "refresh", 14f);
        btnRefresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                refreshCheckpoints();
            }
        });
        rowMain.addView(btnRefresh, weight());

        btnPick = pill("手动选择打卡点", Mbe.ORANGE_SOFT, Mbe.ORANGE_DARK);
        Mbe.icon(btnPick, "map", 14f);
        btnPick.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                enterPickMode();
            }
        });
        rowMain.addView(btnPick, weight());

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
        rlp.setMargins(0, dp(5), 0, 0);
        normalBar.addView(row, rlp);

        btnUndo = pill("回退", Mbe.CREAM, Mbe.INK);
        btnUndo.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                view.undo();
                refresh();
            }
        });
        row.addView(btnUndo, weight());

        Button clr = pill("重画", Mbe.RED_SOFT, Mbe.RED_DARK);
        clr.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                view.clear();
                refresh();
            }
        });
        row.addView(clr, weight());

        Button legend = pill("图例", Mbe.ORANGE_SOFT, Mbe.ORANGE_DARK);
        legend.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showLegend();
            }
        });
        row.addView(legend, weight());

        /* ★ v5.0.49：选点模式操作行（进入选点后替换上面两行） */
        pickBar = new LinearLayout(this);
        pickBar.setOrientation(LinearLayout.HORIZONTAL);
        pickBar.setVisibility(View.GONE);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, -2);
        plp.setMargins(0, dp(7), 0, 0);
        box.addView(pickBar, plp);

        btnPickCancel = pill("取消", Mbe.CREAM, Mbe.INK);
        btnPickCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cancelPick();
            }
        });
        pickBar.addView(btnPickCancel, weight());

        btnPickClear = pill("清空重选", Mbe.RED_SOFT, Mbe.RED_DARK);
        btnPickClear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                clearPick();
            }
        });
        pickBar.addView(btnPickClear, weight());

        btnPickOk = pill("确定", Mbe.TEAL, Mbe.INK);
        btnPickOk.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmPick();
            }
        });
        pickBar.addView(btnPickOk, weight());

        tvTip = new TextView(this);
        tvTip.setTextSize(9.5f);
        tvTip.setTextColor(Mbe.INK2);
        tvTip.setText(TIP_NORMAL);
        tvTip.setPadding(0, dp(6), 0, 0);
        box.addView(tvTip);
        return box;
    }

    private LinearLayout.LayoutParams weight() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1.0f);
        lp.setMargins(dp(3), 0, dp(3), 0);
        return lp;
    }

    private Button pill(String text, int fill, int ink) {
        float d = getResources().getDisplayMetrics().density;
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(12.0f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(ink);
        b.setAllCaps(false);
        b.setPadding(dp(4), dp(4), dp(4), dp(5));
        b.setBackground(Sketch.button(d, fill, Mbe.INK, 14f));
        b.setMinHeight(dp(38));
        b.setMinimumHeight(dp(38));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        try {
            b.setStateListAnimator(null);
        } catch (Throwable ignoredPill) {
        }
        Sketch.press(b);
        return b;
    }

    private Button flatBtn(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.parseColor("#2C3A31"));
        b.setAllCaps(false);
        b.setBackgroundColor(0);
        b.setPadding(0, 0, 0, 0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        return b;
    }

    private void showLegend() {
        StringBuilder sb = new StringBuilder();
        sb.append("· 橙红「必过」= 本场要踩的点（进场按本校规则随机选好，个数固定）\n");
        sb.append("· 亮绿 + ✓ = 这条线踩到了（25 m 内），跑起来必过\n");
        sb.append("· 灰褐小点 = 本场没选中的点 —— 路过也不算，不会变亮（静默）\n");
        sb.append("· 蓝「起」红「终」= 这条线的起点和终点\n");
        sb.append("· 刷新点：底部「刷新点」= 先向服务端要一次最新点表，再按本校要求（几个就是几个）随机抽一组必过点；所有本跑区点平等（不再避开上一场用过的点），拉不到网也会按本地点表重抽\n");
        sb.append("· 手动选择打卡点：底部「手动选择打卡点」→ 地图上本跑区的点放大成可点圆标，点一下选中（橙红「已选」）、再点取消，选够本校要求的个数（一般 2 个）后点「确定」生效；选点模式里双指可缩放平移、单指不画线\n");
        sb.append("· 一场跑完：跑成功一次后路线存档会清空，下一场要重新画；同点/同线可以（点少、场地小的学校也适用）");
        try {
            LinearLayout card = Mbe.dialogCard(this);
            TextView title = UiKit.label(this, "怎么算「合法」", 18.0f);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setTextColor(Mbe.INK);
            card.addView(title);
            TextView body = UiKit.label(this, sb.toString(), 12.5f);
            body.setTextColor(Mbe.INK);
            body.setLineSpacing(dp(3), 1.12f);
            body.setPadding(0, dp(6), 0, dp(4));
            ScrollView sv = new ScrollView(this);
            sv.setFillViewport(false);
            sv.addView(body, new ScrollView.LayoutParams(-1, -2));
            card.addView(sv, new LinearLayout.LayoutParams(-1, Math.min((int) (getResources().getDisplayMetrics().heightPixels * 0.52d), dp(360))));
            final android.app.AlertDialog[] h = new android.app.AlertDialog[1];
            card.addView(Mbe.dialogBtn(this, "知道了", Mbe.TEAL, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (h[0] != null) {
                        h[0].dismiss();
                    }
                }
            }));
            h[0] = Mbe.showCardDialog(this, card);
        } catch (Throwable th) {
            Toast.makeText(this, "灰褐小点=本场没选中 · 亮绿✓=踩到了 · 橙红「必过」=这场要踩的", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onStroke(int strokeCount, int pointCount, double lengthM, int cpHit, int cpTotal) {
        if (picking) {
            refreshPickBar();
            return;
        }
        refresh();
    }

    @Override
    public void onTapEmpty() {
        Toast.makeText(this, "还没有跑区数据 —— 先回主界面点「提取令牌」", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onPickPoint(int idx) {
        if (!picking) {
            return;
        }
        ArrayList<Integer> sel = new ArrayList<Integer>();
        int[] cur = view.pickSelected();
        for (int i = 0; i < cur.length; i++) {
            sel.add(Integer.valueOf(cur[i]));
        }
        Integer box = Integer.valueOf(idx);
        if (sel.contains(box)) {
            sel.remove(box);
        } else {
            if (sel.size() >= pickNeed) {
                Toast.makeText(this, "本场要选 " + pickNeed + " 个 —— 先点已选的点取消一个", Toast.LENGTH_SHORT).show();
                return;
            }
            sel.add(box);
        }
        Collections.sort(sel);
        int[] arr = new int[sel.size()];
        for (int i = 0; i < arr.length; i++) {
            arr[i] = sel.get(i).intValue();
        }
        view.setPickSelected(arr);
        refreshPickBar();
    }

    @Override
    public void onPickNotInZone() {
        Toast.makeText(this, "这个点不属于本跑区，不能选", Toast.LENGTH_SHORT).show();
    }

    // ──────────────────────────────────────────────────────────────
    //  ★ v5.0.49：手动选择打卡点
    // ──────────────────────────────────────────────────────────────

    /**
     * 进入「手动选择打卡点」：可选的只能是本跑区的点（rule.zonePts()，与随机抽点同一口径，
     * 跨区点报上去服务端会判「非法请求4」）；当前必过点作为初始选中，选够 need 个后「确定」生效。
     */
    private void enterPickMode() {
        List<double[]> all = view.checkpoints();
        int n = all == null ? 0 : all.size();
        if (n <= 0) {
            Toast.makeText(this, "本跑区没拿到打卡点 —— 先点「刷新点」把点表拉回来", Toast.LENGTH_LONG).show();
            return;
        }
        int need = needCount(n);
        int[] pool = rule == null ? null : rule.zonePts();
        if (pool == null || pool.length == 0) {
            pool = new int[n];
            for (int i = 0; i < n; i++) {
                pool[i] = i;
            }
        }
        if (pool.length < need) {
            need = pool.length;
        }
        if (need <= 0) {
            Toast.makeText(this, "本跑区没有可选的打卡点 —— 先点「刷新点」", Toast.LENGTH_LONG).show();
            return;
        }
        picking = true;
        pickNeed = need;
        pickBefore = pair == null ? new int[0] : pair.clone();
        view.setPickMode(true, pool, need, pair);
        if (normalBar != null) {
            normalBar.setVisibility(View.GONE);
        }
        if (pickBar != null) {
            pickBar.setVisibility(View.VISIBLE);
        }
        if (tvTip != null) {
            tvTip.setText("选点模式：点地图上的打卡点选中 / 再点取消 · 选够 " + need
                    + " 个点「确定」· 双指缩放平移，单指不画线");
        }
        refreshPickBar();
        android.util.Log.i("LedaoTester", "[规划] 进入手动选点：本跑区可选 " + pool.length
                + " 个 · 本场要选 " + need + " 个");
    }

    /** 退出选点模式（地图 / 按钮恢复正常画线界面；不碰 pair） */
    private void leavePickMode() {
        picking = false;
        view.setPickMode(false, null, 0, null);
        if (normalBar != null) {
            normalBar.setVisibility(View.VISIBLE);
        }
        if (pickBar != null) {
            pickBar.setVisibility(View.GONE);
        }
        if (tvTip != null) {
            tvTip.setText(TIP_NORMAL);
        }
    }

    /** 选点模式下的底部提示 + 「确定」可用状态 */
    private void refreshPickBar() {
        if (tvInfo == null || !picking) {
            return;
        }
        int[] sel = view.pickSelected();
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.US, "手动选择打卡点：已选 %d / %d 个",
                Integer.valueOf(sel.length), Integer.valueOf(pickNeed)));
        if (sel.length > 0) {
            sb.append("\n· 已选：");
            for (int i = 0; i < sel.length; i++) {
                if (i > 0) {
                    sb.append('、');
                }
                sb.append('#').append(sel[i] + 1);
                String nm = campus.cpName(sel[i]);
                if (nm.length() > 0) {
                    sb.append(' ').append(nm);
                }
            }
        }
        if (sel.length < pickNeed) {
            sb.append("\n· 还差 ").append(pickNeed - sel.length)
                    .append(" 个 —— 点地图上放大的圆点选中，再点一次取消");
        } else {
            sb.append("\n· 选满了 —— 点「确定」生效，或点已选的点取消重选");
        }
        sb.append("\n· 只有本跑区的点能选（放大的圆点）；双指可缩放平移，单指不画线");
        tvInfo.setText(sb.toString());
        if (btnPickOk != null) {
            boolean ok = sel.length == pickNeed;
            btnPickOk.setEnabled(ok);
            btnPickOk.setAlpha(ok ? 1.0f : 0.45f);
        }
        if (btnDone != null) {
            btnDone.setEnabled(false);
            btnDone.setAlpha(0.45f);
        }
    }

    /** 选点模式「确定」：把选中的点写成本场必过点并存草稿 */
    private void confirmPick() {
        if (!picking) {
            return;
        }
        int[] sel = view.pickSelected();
        if (sel.length != pickNeed) {
            Toast.makeText(this, "还要再选 " + (pickNeed - sel.length) + " 个打卡点", Toast.LENGTH_SHORT).show();
            return;
        }
        leavePickMode();
        pickBefore = new int[0];
        applyMust(sel, "手动选择了");
        try {
            RouteStore.saveDraft(this, view.strokeList(), pair);
        } catch (Throwable th) {
            android.util.Log.i("LedaoTester", "[存档] 规划草稿没存上：" + Err.one(th));
        }
        refresh();
        Toast.makeText(this, "已手动选择 " + pair.length + " 个必过打卡点：" + briefPair(), Toast.LENGTH_LONG).show();
    }

    /** 选点模式「取消」：恢复进选点前的必过点 */
    private void cancelPick() {
        if (!picking) {
            return;
        }
        int[] back = pickBefore == null ? new int[0] : pickBefore.clone();
        pickBefore = new int[0];
        leavePickMode();
        pair = back;
        view.setMustPass(pair);
        refresh();
    }

    /** 选点模式「清空重选」：只清空当前选中，不退出 */
    private void clearPick() {
        if (!picking) {
            return;
        }
        view.setPickSelected(new int[0]);
        refreshPickBar();
    }

    @Override
    public void onBackPressed() {
        if (picking) {
            cancelPick();
            return;
        }
        super.onBackPressed();
    }

    /** 把画的那条线过一遍：buildStrict（不改形）+ 各项口径，结论写进 pair / blockWhy */
    private void refresh() {
        if (tvInfo == null) {
            return;
        }
        if (picking) {
            refreshPickBar();
            return;
        }
        blockWhy = "";

        List<double[]> line = view.flat();
        double fingerLen = view.lengthM();
        SketchPlan.Strict st = SketchPlan.buildStrict(line, 0.0d, 0.0d);
        double lenM = st.pts.isEmpty() ? fingerLen : st.length;
        List<double[]> cps = view.checkpoints();

        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.US, "已画 %.2f 公里 · %d 笔%s · %d 点",
                lenM / 1000.0d, view.strokeCount() + (view.isDrawing() ? 1 : 0),
                view.isDrawing() ? "（正在画）" : "", view.pointCount()));

        /* 1) 本场必过点：进场就选好了，个数跟本校规则走；只有这些点会亮 */
        int hit = view.mustHitCount();
        sb.append(String.format(Locale.US, "\n· 本场必过 %d 个（%s）· 已踩到 %d 个",
                Integer.valueOf(pair.length), rule == null ? "按 2" : rule.mustWhy(), Integer.valueOf(hit)));
        if (pair.length == 0) {
            blockWhy = "本校区没选到必过点 —— 先点「刷新点」把点表拉回来";
        } else {
            StringBuilder ms = new StringBuilder();
            for (int i = 0; i < pair.length; i++) {
                if (i > 0) {
                    ms.append('、');
                }
                ms.append(view.isHit(pair[i]) ? "✓" : "○").append('#').append(pair[i] + 1);
                String nm = campus.cpName(pair[i]);
                if (nm.length() > 0) {
                    ms.append(' ').append(nm);
                }
            }
            sb.append("：").append(ms);
            if (hit < pair.length) {
                blockWhy = String.format(Locale.US, "还有 %d 个必过点没踩到 —— 地图上红色带「必过」的那几个，线得从它们 25 m 内过",
                        Integer.valueOf(pair.length - hit));
            }
        }

        /* 2) 里程 */
        if (blockWhy.length() == 0) {
            if (lenM < minKm * 1000.0d) {
                blockWhy = String.format(Locale.US, "线只有 %.2f 公里，本校最低 %.2f 公里 —— 接着画",
                        Double.valueOf(lenM / 1000.0d), Double.valueOf(minKm));
            } else if (lenM > maxKm * 1000.0d) {
                blockWhy = String.format(Locale.US, "线有 %.2f 公里，超过本校上限 %.2f 公里 —— 删掉一截",
                        Double.valueOf(lenM / 1000.0d), Double.valueOf(maxKm));
            }
        }

        /* 3) 上一场用过的点：只做中性提示 —— v5.0.31 起同点/同线允许，v5.0.49 起抽点也不再避开 */
        if (pair.length > 0 && used.has()) {
            sb.append(String.format(Locale.US, "\n· 上一场用的是 %s（本场同组 / 同线都允许）",
                    used.brief()));
        }

        /* 4) 与上一场线形：只做提示，不再拦截（v5.0.31：场地小的学校允许同一条线） */
        if (used.has() && !st.pts.isEmpty()) {
            double avg = RouteUsed.avgDistM(used, st.pts);
            double dLen = Math.abs(st.length - used.km * 1000.0d);
            boolean sameLine = avg < RouteUsed.SAME_LINE_M && dLen < RouteUsed.SAME_LEN_M;
            sb.append(String.format(Locale.US, "\n· 与上一场这条：平均相距 %.1f m · 长度差 %.0f m%s",
                    Double.valueOf(avg), Double.valueOf(dLen), sameLine ? "（与上一场相同，允许）" : " ✓"));
        }

        /* 5) 必过点离起点不能太远（引擎选点守卫：第 2 近的 >2 km 直接作废） */
        if (blockWhy.length() == 0 && pair.length > 0 && !st.pts.isEmpty()) {
            double[] start = st.pts.get(0);
            double far = 0.0d;
            int farIdx = -1;
            for (int i = 0; i < pair.length; i++) {
                double[] cp = cps.get(pair[i]);
                double d = SketchPlan.distM(start[0], start[1], cp[0], cp[1]);
                if (d > far) {
                    far = d;
                    farIdx = pair[i];
                }
            }
            if (far > 2000.0d) {
                blockWhy = String.format(Locale.US, "#%d 离起点 %.0f m（超过 2 km）—— 起跑点挪近一点，或点「刷新点」/「手动选择打卡点」换一组",
                        Integer.valueOf(farIdx + 1), Double.valueOf(far));
            } else {
                sb.append(String.format(Locale.US, "\n· 必过点离起点最远 %.0f m（2 km 内）✓", Double.valueOf(far)));
            }
        }

        /* 6) 跑区：贴着边线出去一点点不算事（本校点表里有的点就在框边上），
              真跑出框外上百米才算不合法 */
        if (blockWhy.length() == 0 && !st.pts.isEmpty()) {
            double[] zone = campus.zone;
            double worstOut = 0.0d;
            if (zone != null && zone.length == 4) {
                double k = Math.cos(Math.toRadians((zone[0] + zone[2]) * 0.5d));
                for (int i = 0; i < st.pts.size(); i++) {
                    double[] q = st.pts.get(i);
                    double dLat = 0.0d;
                    double dLon = 0.0d;
                    if (q[0] > zone[0]) {
                        dLat = (q[0] - zone[0]) * 111320.0d;
                    } else if (q[0] < zone[2]) {
                        dLat = (zone[2] - q[0]) * 111320.0d;
                    }
                    if (q[1] < zone[1]) {
                        dLon = (zone[1] - q[1]) * 111320.0d * k;
                    } else if (q[1] > zone[3]) {
                        dLon = (q[1] - zone[3]) * 111320.0d * k;
                    }
                    double d = Math.sqrt((dLat * dLat) + (dLon * dLon));
                    if (d > worstOut) {
                        worstOut = d;
                    }
                }
            }
            if (worstOut > 150.0d) {
                blockWhy = String.format(Locale.US, "最远有 %.0f 米画到跑区外面了 —— 线别出绿框", Double.valueOf(worstOut));
            } else if (worstOut > 1.0d) {
                sb.append(String.format(Locale.US, "\n· 有几步贴着跑区边线（最远出框 %.0f m，不影响）", Double.valueOf(worstOut)));
            } else {
                sb.append("\n· 全程在跑区里 ✓");
            }
        }

        /* 7) 真跑起来踩不踩得到：拿整理后的线验一遍最近距离（引擎 30 m） */
        if (blockWhy.length() == 0 && pair.length > 0 && st.pts.size() >= 2) {
            double worst = 0.0d;
            int worstIdx = -1;
            for (int i = 0; i < pair.length; i++) {
                double[] cp = cps.get(pair[i]);
                double d = SketchPlan.closestM(st.pts, cp[0], cp[1]);
                if (d > worst) {
                    worst = d;
                    worstIdx = pair[i];
                }
            }
            if (worst > 30.0d) {
                blockWhy = String.format(Locale.US, "这条线离 #%d 最近还有 %.0f m，跑起来踩不到（要 30 m 内）—— 再往那个点靠一点",
                        Integer.valueOf(worstIdx + 1), Double.valueOf(worst));
            } else {
                sb.append(String.format(Locale.US, "\n· 踩点余量够（最远 %.0f m / 30 m）✓", Double.valueOf(worst)));
            }
        }

        if (blockWhy.length() > 0) {
            sb.append("\n⚠ ").append(blockWhy);
        } else if (pair.length > 0) {
            sb.append("\n✅ 都过了 —— 点右上角「完成」");
        }
        tvInfo.setText(sb.toString());

        boolean ok = blockWhy.length() == 0 && pair.length > 0;
        if (btnDone != null) {
            btnDone.setEnabled(ok);
            btnDone.setAlpha(ok ? 1.0f : 0.45f);
        }
        if (btnUndo != null) {
            btnUndo.setEnabled(view.strokeCount() > 0);
            btnUndo.setAlpha(view.strokeCount() > 0 ? 1.0f : 0.45f);
        }
        if (tvSub != null) {
            /* ★ v5.0.21：抬头拆成两行写死 —— 以前挤成一行被右边两个按钮夹着，
               「本次跑区 xxx」正好被截在「本次跑」三个字上，多校区学校最要紧的那句反而看不见。 */
            if (campus.has()) {
                String l1 = String.format(Locale.US, "跑区 %.0f×%.0f m · 打卡点 %d 个（%s）",
                        Double.valueOf(campus.widthM()), Double.valueOf(campus.heightM()),
                        Integer.valueOf(campus.cps.size()),
                        campus.cpsReal ? "服务端下发" : "按跑区撒的候选");
                String l2 = (zoneBrief()
                        + (used.has() ? " · 上场 " + used.brief() : "")
                        + (refreshedAtMs > 0L ? " · 点表刚刷新" : "")).trim();
                /* zoneBrief() 以 "·" 开头（要接在别的句子后面），单独成行时把那个点去掉 */
                if (l2.startsWith("·")) {
                    l2 = l2.substring(1).trim();
                }
                tvSub.setText(l2.length() == 0 ? l1 : (l1 + "\n" + l2));
            } else {
                tvSub.setText(campus.source);
            }
        }
    }

    /**
     * ★ v5.0.21：抬头那句「本次跑区」。
     * 多跑区学校（全国 1018 所里 472 所有 2 条以上）必须让用户一眼看出这一场跑的是哪条 ——
     * 以前只在日志里，界面上看不出来，用户就分不清「点没了」是因为抽点失败还是因为
     * 服务端给的是另一个校区的点。
     */
    private String zoneBrief() {
        if (rule == null) {
            return "";
        }
        String nm = rule.zoneName == null ? "" : rule.zoneName.trim();
        int n = rule.zoneNum > 0 ? rule.zoneNum : (rule.zoneIds == null ? 0 : rule.zoneIds.size());
        if (nm.length() == 0 && n <= 1) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        sb.append(" · 本次跑区 ").append(nm.length() > 0 ? nm : ("id " + rule.zoneId));
        if (n > 1) {
            sb.append("（这个账号有 ").append(n).append(" 条跑区）");
        }
        return sb.toString();
    }

    /** 本场必过几个：跟本校规则走（point_num / min_log_num），不是写死 2 个 */
    private int needCount(int pool) {
        int need = rule == null ? 2 : rule.mustCount();
        if (need <= 0) {
            need = 2;
        }
        if (pool > 0 && need > pool) {
            need = pool;
        }
        return need;
    }

    /** 换了一份规则就跟着换里程区间（「🔄 刷新点」时服务端可能把 min/max_km 一起改了） */
    private void syncRange() {
        if (rule == null) {
            return;
        }
        /* ★ v5.0.27：多时段学校按「现在」选段，规划里程跟着当前生效时段走 */
        try {
            SchoolRule.Win nw = rule.wins.isEmpty() ? null : rule.pickWindow(System.currentTimeMillis());
            if (nw != null) {
                rule.applyWin(nw);
            }
        } catch (Throwable ignored) {
        }
        double mn = rule.minKm > 0.0d ? rule.minKm : 2.0d;
        double mx = rule.maxKm > 0.0d ? rule.maxKm : 10.0d;
        if (mn < 0.3d) {
            mn = 2.0d;
        }
        if (mx < mn) {
            mx = Math.max(mn, 10.0d);
        }
        minKm = mn;
        maxKm = mx;
    }

    /**
     * 进场就把本场必过点选好：
     *   1) 存档里已经把这一场选好且个数没变 → 沿用（退出再进来不会自己换）；
     *   2) 否则按本校规则随机抽（★ v5.0.49 起不再避开上一场用过的点，所有本跑区点平等）。
     */
    private void pickMust(int[] saved) {
        List<double[]> all = view.checkpoints();
        int n = all == null ? 0 : all.size();
        if (n <= 0) {
            pair = new int[0];
            view.setMustPass(pair);
            return;
        }
        int need = needCount(n);
        if (usable(saved, n) && saved.length == need) {
            applyMust(saved, "沿用这一场已经选好的");
            return;
        }
        rollMust(true);
    }

    /** 按本校规则重抽一组必过点（存档作废、「🔄 刷新点」都走这里） */
    private void rollMust(boolean persist) {
        List<double[]> all = view.checkpoints();
        int n = all == null ? 0 : all.size();
        if (n <= 0) {
            pair = new int[0];
            view.setMustPass(pair);
            return;
        }
        int need = needCount(n);
        int[] arr = pickCoherent(all, need);
        applyMust(arr, persist ? "重抽了一组" : "本场随机");
        if (persist) {
            try {
                RouteStore.saveDraft(this, view.strokeList(), pair);
            } catch (Throwable th) {
                android.util.Log.i("LedaoTester", "[存档] 规划草稿没存上：" + Err.one(th));
            }
        }
    }

    /**
     * 从本校点表里随机抽 need 个必过点 —— 要随机，但一组点得「连得起来」：
     *   1) 在本跑区全部点里随机挑一个锚（★ v5.0.49：不再避开上一场用过的点，同点也允许）；
     *   2) 剩下的从**离锚最近的一小撮**里随机取（窗口 = need-1 + 3 个），
     *      于是一组点总落在同一片地上，画一条线走过去就能全踩到；
     *      纯均匀随机在点表有几十个点、或者学校有多个校区时很容易抽出一东一西，
     *      那条线根本画不合法（过点 25 m、里程区间、不出跑区三条互相顶）。
     *   3) 窗口里的点还不够（点本来就少）就按池内顺序补齐。
     *
     * @param need 本校这一场要几个（rule.mustCount()，已按点表大小截过）
     * @return 升序下标（cps 里的序号）
     */
    private int[] pickCoherent(List<double[]> cps, int need) {
        int n = cps == null ? 0 : cps.size();
        if (n <= 0) {
            return new int[0];
        }
        if (need < 1) {
            need = 1;
        }
        if (need > n) {
            need = n;
        }
        java.util.Random rnd = new java.util.Random(System.nanoTime());
        /* ★ v5.0.21：本场必过点只从**本跑区**的点里抽（服务端每个点带 game_id）。
           地图上照样把服务端下发的全部点画出来 —— 只是「这一场要报哪几个」不去碰别的跑区，
           不然报上去的 point_ids 混了跑区，服务端会判「非法请求4」。
           本跑区的点不够 need 个、或者判不出归属时，候选就是全部点。 */
        int[] pool = rule == null ? null : rule.zonePts();
        if (pool == null || pool.length == 0) {
            pool = new int[n];
            for (int i = 0; i < n; i++) {
                pool[i] = i;
            }
        } else if (pool.length < need) {
            /* ★ v5.0.27：本区点不够就只在本区点里抽（不混别条跑区的点），个数随本区点数截断 */
            need = pool.length;
        }
        /* 1) 锚：本跑区全池平等随机（★ v5.0.49：不再避开上一场用过的点） */
        int anchor = pool[rnd.nextInt(pool.length)];
        ArrayList<Integer> pick = new ArrayList<Integer>();
        pick.add(Integer.valueOf(anchor));
        /* 2) 锚 → 其余点按距离排，±15% 抖动让「最近那一撮」每次次序略有不同 */
        ArrayList<Integer> rest = new ArrayList<Integer>();
        for (int k = 0; k < pool.length; k++) {
            int i = pool[k];
            if (i != anchor) {
                rest.add(Integer.valueOf(i));
            }
        }
        int m = rest.size();
        double[] key = new double[m];
        double[] a0 = cps.get(anchor);
        for (int i = 0; i < m; i++) {
            double[] q = cps.get(rest.get(i).intValue());
            key[i] = SketchPlan.distM(a0[0], a0[1], q[0], q[1]) * (0.85d + (rnd.nextDouble() * 0.30d));
        }
        int[] order = new int[m];
        for (int i = 0; i < m; i++) {
            order[i] = i;
        }
        for (int i = 1; i < m; i++) {
            int v = order[i];
            int j = i - 1;
            while (j >= 0 && key[order[j]] > key[v]) {
                order[j + 1] = order[j];
                j--;
            }
            order[j + 1] = v;
        }
        int window = Math.min(m, (need - 1) + 3);
        ArrayList<Integer> cand = new ArrayList<Integer>();
        for (int i = 0; i < window; i++) {
            cand.add(Integer.valueOf(order[i]));
        }
        shuffle(cand);
        for (int i = 0; i < cand.size() && pick.size() < need; i++) {
            pick.add(rest.get(cand.get(i).intValue()));
        }
        /* 3) 还差 → 池内剩下的补齐 */
        for (int i = 0; i < pool.length && pick.size() < need; i++) {
            Integer idx = Integer.valueOf(pool[i]);
            if (!pick.contains(idx)) {
                pick.add(idx);
            }
        }
        int[] arr = new int[pick.size()];
        for (int i = 0; i < arr.length; i++) {
            arr[i] = pick.get(i).intValue();
        }
        java.util.Arrays.sort(arr);
        android.util.Log.i("LedaoTester", String.format(Locale.US,
                "[规划] 就近成簇抽点：锚 #%d · 其余 %d 个按距离取最近 %d 个窗口再随机，本场要 %d 个"
                        + (pool.length < n ? "（点表 %d 个，本跑区 %d 个）" : ""),
                Integer.valueOf(anchor + 1), Integer.valueOf(m), Integer.valueOf(window),
                Integer.valueOf(need),
                pool.length < n ? Integer.valueOf(n) : null,
                pool.length < n ? Integer.valueOf(pool.length) : null));
        return arr;
    }

    private void applyMust(int[] idx, String why) {
        pair = idx == null ? new int[0] : idx.clone();
        view.setMustPass(pair);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < pair.length; i++) {
            if (i > 0) {
                sb.append('、');
            }
            sb.append('#').append(pair[i] + 1);
            String nm = campus.cpName(pair[i]);
            if (nm.length() > 0) {
                sb.append(' ').append(nm);
            }
        }
        android.util.Log.i("LedaoTester", "[规划] " + why + "必过打卡点 " + pair.length + " 个（"
                + (rule == null ? "没有本校规则，按 2" : rule.mustWhy()) + "）："
                + (sb.length() == 0 ? "无（点表空的）" : sb.toString()));
    }

    private static boolean usable(int[] idx, int n) {
        if (idx == null || idx.length == 0) {
            return false;
        }
        for (int i = 0; i < idx.length; i++) {
            if (idx[i] < 0 || idx[i] >= n) {
                return false;
            }
        }
        return true;
    }

    private static void shuffle(ArrayList<Integer> list) {
        java.util.Random rnd = new java.util.Random(System.nanoTime());
        for (int i = list.size() - 1; i > 0; i--) {
            int j = rnd.nextInt(i + 1);
            Integer t = list.get(i);
            list.set(i, list.get(j));
            list.set(j, t);
        }
    }

    /**
     * 「🔄 刷新点」—— 两件事一起做：
     *   1) 向服务端重新要一次本校规则 + 点表（Run2/beforeRunV260 的 run_line_info.point_list，
     *      服务端没给坐标时 RulePull 会按跑区补拉 Run/GetZonePoints）；
     *   2) **按本校要求（rule.mustCount()）重新随机一组必过打卡点** —— 这是用户点这个按钮要的结果。
     *
     * 点表是会变的：学校改了打卡点、或者换了跑区，本地缓存的那份就过期了。
     * 这时候不能凭旧点表报点 —— 服务端只认它自己那份 id。
     * 拉不到也不算白点：本地那份点表照样重抽一组，用户至少能看到一组新点。
     */
    private void refreshCheckpoints() {
        if (refreshing) {
            return;
        }
        /* ★ v5.0.49：刷新点表会换掉下标 —— 正在选点就先退出（恢复原必过点），别拿旧下标对新点表 */
        if (picking) {
            cancelPick();
        }
        String ident = AppPrefs.sp(this).getString("ident", "");
        if (ident == null || ident.trim().length() == 0) {
            Toast.makeText(this, "还没有身份 —— 先回主界面点「提取令牌」", Toast.LENGTH_LONG).show();
            return;
        }
        refreshing = true;
        if (btnRefresh != null) {
            btnRefresh.setEnabled(false);
            btnRefresh.setAlpha(0.5f);
        }
        final String identStr = ident.trim();
        Toast.makeText(this, "正在向服务端要最新的打卡点…", Toast.LENGTH_SHORT).show();
        android.util.Log.i("LedaoTester", "[点表] 手动刷新：向 beforeRunV260 要一次最新点表");
        new Thread(new Runnable() {
            @Override
            public void run() {
                RulePull.Out out = RulePull.pull(RouteSketchActivity.this, identStr);
                final boolean changed = out.ok();
                final int fN = out.points;
                final String fMsg = out.msg;
                if (out.rule != null) {
                    for (String line : out.rule.panel().split("\n")) {
                        android.util.Log.i("LedaoTester", line);
                    }
                }
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        refreshing = false;
                        if (btnRefresh != null) {
                            btnRefresh.setEnabled(true);
                            btnRefresh.setAlpha(1.0f);
                        }
                        int oldN = view.checkpoints() == null ? 0 : view.checkpoints().size();
                        if (changed) {
                            refreshedAtMs = System.currentTimeMillis();
                            campus = Campus.of(RouteSketchActivity.this);
                            view.setCampus(campus);
                            if (oldN != fN) {
                                android.util.Log.i("LedaoTester", "[点表] 点表从 " + oldN + " 个变成 " + fN
                                        + " 个 —— 上一场报过的那几个按旧下标记的，只当参考，别拿它当准");
                            }
                        }
                        /* ★ v5.0.20（用户 2026-11-30「『打卡点』点击刷新以后要随机出本校适配的打卡点」）：
                           刷新 = ① 向服务端要一次最新点表（上面那段）
                                 ② 按本校规则**重新随机**一组必过点 —— 这才是用户点它的目的。
                           以前只做 ①：点表没变时点了等于没反应，个数也不跟着本校要求走。
                           规则也一起换（服务端可能把 min_log_num / 里程改了），再按新的 mustCount() 抽。
                           ★ 拉不到也不空手：本地有本校区点表就按那份重抽，至少给出新的一组点。 */
                        SchoolRule fresh = SchoolRule.load(RouteSketchActivity.this);
                        if (fresh != null) {
                            rule = fresh;
                            syncRange();
                        }
                        int pool = view.checkpoints() == null ? 0 : view.checkpoints().size();
                        if (pool > 0) {
                            rollMust(true);
                        } else {
                            pair = new int[0];
                            view.setMustPass(pair);
                        }
                        refresh();
                        String extra = pair.length > 0
                                ? (" · 本场必过 " + pair.length + " 个：" + briefPair()
                                + (view.mustHitCount() < pair.length && view.strokeCount() > 0
                                ? "（这条线没踩到新的点，接着画或点「✕ 重画」）" : ""))
                                : "";
                        Toast.makeText(RouteSketchActivity.this, fMsg + extra, Toast.LENGTH_LONG).show();
                        android.util.Log.i("LedaoTester", "[点表] " + fMsg
                                + (changed ? String.format(Locale.US, "（%d 个，地图已重画）", Integer.valueOf(fN)) : "")
                                + " · 已按本校要求重抽必过点" + extra);
                    }
                });
            }
        }, "ledao-refresh-points").start();
    }

    private void finishSketch() {
        List<double[]> flat = new ArrayList<double[]>(view.flat());
        if (flat.size() < 2) {
            Toast.makeText(this, "还没画线", Toast.LENGTH_SHORT).show();
            return;
        }
        SketchPlan.Strict st = SketchPlan.buildStrict(flat, minKm * 1000.0d, maxKm * 1000.0d);
        if (!st.ok()) {
            String why = st.why == null ? "这条线不合法" : st.why;
            Toast.makeText(this, why, Toast.LENGTH_LONG).show();
            android.util.Log.i("LedaoTester", "[规划] 拦下： " + why);
            return;
        }
        if (pair.length == 0) {
            Toast.makeText(this, blockWhy.length() > 0 ? blockWhy : "本场还没选必过点", Toast.LENGTH_LONG).show();
            return;
        }
        if (view.mustHitCount() < pair.length) {
            String why = String.format(Locale.US, "还有 %d 个必过点没踩到（地图上橙红「必过」那几个）",
                    Integer.valueOf(pair.length - view.mustHitCount()));
            Toast.makeText(this, why, Toast.LENGTH_LONG).show();
            return;
        }
        List<double[]> cps = view.checkpoints();
        /* 拿整理后的线再验一次踩点距离，别让「界面上亮了、跑起来踩空」 */
        for (int i = 0; i < pair.length; i++) {
            double[] cp = cps.get(pair[i]);
            double d = SketchPlan.closestM(st.pts, cp[0], cp[1]);
            if (d > 30.0d) {
                String why = String.format(Locale.US, "离 #%d 还有 %.0f m，跑起来踩不到", Integer.valueOf(pair[i] + 1), Double.valueOf(d));
                Toast.makeText(this, why, Toast.LENGTH_LONG).show();
                return;
            }
        }

        Intent it = new Intent();
        double[] out = new double[st.pts.size() * 2];
        for (int i = 0; i < st.pts.size(); i++) {
            out[i * 2] = st.pts.get(i)[0];
            out[i * 2 + 1] = st.pts.get(i)[1];
        }
        it.putExtra(EXTRA_PTS, out);
        it.putExtra(EXTRA_KM, st.length / 1000.0d);
        it.putExtra(EXTRA_HIT, pair.length);
        it.putExtra(EXTRA_CPT, cps.size());
        it.putExtra(EXTRA_INFO, String.format(Locale.US, "%.2f 公里 · %d 点 · 报点 #%d+#%d",
                Double.valueOf(st.length / 1000.0d), Integer.valueOf(st.pts.size()),
                Integer.valueOf(pair[0] + 1), Integer.valueOf(pair[pair.length - 1] + 1)));
        it.putExtra(EXTRA_MUST, pair);
        try {
            RouteStore.saveDraft(this, view.strokeList(), pair);
            RouteStore.savePlan(this, st.pts, st.length / 1000.0d, pair.length, cps.size(), pair);
            android.util.Log.i("LedaoTester", String.format(Locale.US,
                    "[规划] 这条定下来了：%.2f 公里 · %d 点 · %d 段 · 报点 %s → 存档 %s",
                    Double.valueOf(st.length / 1000.0d), Integer.valueOf(st.pts.size()),
                    Integer.valueOf(view.strokeCount()), briefPair(), RouteStore.brief(this)));
        } catch (Throwable th) {
            android.util.Log.i("LedaoTester", "[存档] 存这条路线失败：" + Err.one(th));
        }
        setResult(RESULT_OK, it);
        finish();
    }

    private String briefPair() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < pair.length; i++) {
            if (i > 0) {
                sb.append('、');
            }
            sb.append('#').append(pair[i] + 1);
        }
        return sb.toString();
    }

    @Override
    protected void onPause() {
        super.onPause();
        try {
            RouteStore.saveDraft(this, view.strokeList(), pair);
        } catch (Throwable th) {
            android.util.Log.i("LedaoTester", "[存档] 规划草稿没存上：" + Err.one(th));
        }
    }
}
