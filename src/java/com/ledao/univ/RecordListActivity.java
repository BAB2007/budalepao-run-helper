package com.ledao.univ;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * ★ v5.0.47：乐跑记录列表页（步道乐跑本体那种「一屏一条 + 有框 + 可点详情 + 翻页」）。
 *
 * 数据：Run2/allRecordList（明文 + 签名A，page / year），每页 10 条。
 * 卡片：跑步截图缩略图 + 日期 + 里程 / 用时 / 配速 + 状态徽章（已计分 / 未计分）+ 跑区标签；
 * 点卡片 → RecordDetailActivity（地图轨迹 + 详情）；底部上一页 / 下一页。
 */
public final class RecordListActivity extends Activity {

    public static void start(Activity a) {
        if (a == null) {
            return;
        }
        try {
            a.startActivity(new Intent(a, RecordListActivity.class));
        } catch (Throwable unused) {
        }
    }

    private LinearLayout listCol;
    private TextView tvSummary1;
    private TextView tvSummary2;
    private TextView tvPage;
    private Button btnPrev;
    private Button btnNext;
    private ScrollView scroll;

    private final HashMap<Integer, JSONObject> cache = new HashMap<>();
    private int page = 1;
    private int totalPages = 1;
    private int pageSize = 10;
    private boolean loading = false;
    private int reqSeq = 0;

    private static final ExecutorService THUMB_POOL = Executors.newFixedThreadPool(3);
    private static final LruCache<String, Bitmap> THUMB_CACHE = new LruCache<String, Bitmap>(16 * 1024) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return value == null ? 0 : value.getByteCount() / 1024;
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Mbe.BG);

        // ── 顶栏 ──
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(12), dp(10), dp(12), dp(6));
        Button back = Mbe.iconButton(this, "back", Mbe.WHITE);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        top.addView(back);
        TextView title = UiKit.label(this, "乐跑记录", 19.0f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(Mbe.INK);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1.0f);
        tlp.leftMargin = dp(6);
        tlp.rightMargin = dp(6);
        top.addView(title, tlp);
        Button refresh = Mbe.iconButton(this, "refresh", Mbe.ORANGE);
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cache.clear();
                loadPage(page, true);
            }
        });
        top.addView(refresh);
        root.addView(top);

        // ── 汇总卡片（+ 奶茶 IP） ──
        LinearLayout sumCard = new LinearLayout(this);
        sumCard.setOrientation(LinearLayout.HORIZONTAL);
        sumCard.setGravity(Gravity.CENTER_VERTICAL);
        sumCard.setBackground(Mbe.cardStars(this, Mbe.TEAL_SOFT, 22f));
        sumCard.setPadding(dp(14), dp(11), dp(10), dp(11));
        LinearLayout sumCol = new LinearLayout(this);
        sumCol.setOrientation(LinearLayout.VERTICAL);
        tvSummary1 = UiKit.label(this, "累计 — 次 · 总里程 — km", 13.0f);
        tvSummary1.setTypeface(Typeface.DEFAULT_BOLD);
        tvSummary1.setTextColor(Mbe.INK);
        tvSummary2 = UiKit.label(this, "有效 — 次 · — km", 11.5f);
        tvSummary2.setTextColor(Mbe.TEAL_DARK);
        tvSummary2.setTypeface(Typeface.DEFAULT_BOLD);
        tvSummary2.setPadding(0, dp(4), 0, 0);
        sumCol.addView(tvSummary1);
        sumCol.addView(tvSummary2);
        sumCard.addView(sumCol, new LinearLayout.LayoutParams(0, -2, 1.0f));
        MascotView mascot = new MascotView(this);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(dp(56), dp(60));
        mlp.leftMargin = dp(4);
        sumCard.addView(mascot, mlp);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.setMargins(dp(12), dp(2), dp(12), dp(6));
        root.addView(sumCard, slp);

        // ── 列表 ──
        scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        scroll.setOverScrollMode(2);
        scroll.setVerticalScrollBarEnabled(true);
        listCol = new LinearLayout(this);
        listCol.setOrientation(LinearLayout.VERTICAL);
        listCol.setPadding(dp(12), dp(6), dp(12), dp(12));
        scroll.addView(listCol, new ScrollView.LayoutParams(-1, -2));
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1.0f));

        // ── 翻页条 ──
        LinearLayout pagerOuter = new LinearLayout(this);
        pagerOuter.setPadding(dp(12), dp(2), dp(12), dp(12));
        LinearLayout pager = new LinearLayout(this);
        pager.setOrientation(LinearLayout.HORIZONTAL);
        pager.setGravity(Gravity.CENTER_VERTICAL);
        pager.setBackground(Mbe.box(this, Mbe.WHITE, 20f));
        pager.setPadding(dp(10), dp(8), dp(10), dp(8));
        btnPrev = pagerBtn("上一页", Mbe.WHITE);
        btnNext = pagerBtn("下一页", Mbe.ORANGE);
        tvPage = Mbe.chip(this, "第 1 / 1 页", Mbe.TEAL_SOFT, Mbe.TEAL_DARK);
        btnPrev.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (page > 1) {
                    loadPage(page - 1, false);
                }
            }
        });
        btnNext.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (page < totalPages) {
                    loadPage(page + 1, false);
                }
            }
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, -2, 1.0f);
        pager.addView(btnPrev, blp);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-2, -2);
        plp.leftMargin = dp(8);
        plp.rightMargin = dp(8);
        pager.addView(tvPage, plp);
        pager.addView(btnNext, new LinearLayout.LayoutParams(0, -2, 1.0f));
        pagerOuter.addView(pager, new LinearLayout.LayoutParams(-1, -2));
        root.addView(pagerOuter);

        setContentView(root);
        Sketch.applyFonts(root);
        loadPage(1, false);
    }

    private Button pagerBtn(String text, int fill) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(13.0f);
        b.setAllCaps(false);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER);
        b.setBackground(Mbe.buttonBg(this, fill, 14f));
        b.setTextColor(Mbe.INK);
        b.setMinHeight(dp(42));
        b.setMinimumHeight(dp(42));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(8), dp(7), dp(8), dp(8));
        try {
            b.setStateListAnimator(null);
        } catch (Throwable unused) {
        }
        Sketch.press(b);
        return b;
    }

    private void updatePager() {
        tvPage.setText("第 " + page + " / " + Math.max(1, totalPages) + " 页");
        boolean canPrev = page > 1 && !loading;
        boolean canNext = page < totalPages && !loading;
        btnPrev.setEnabled(canPrev);
        btnPrev.setAlpha(canPrev ? 1.0f : 0.40f);
        btnNext.setEnabled(canNext);
        btnNext.setAlpha(canNext ? 1.0f : 0.40f);
    }

    private void showLoading() {
        listCol.removeAllViews();
        TextView tv = new TextView(this);
        tv.setText("正在读取乐跑记录…");
        tv.setTextSize(13.0f);
        tv.setTextColor(Mbe.INK2);
        tv.setGravity(Gravity.CENTER);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(0, dp(40), 0, dp(40));
        listCol.addView(tv, new LinearLayout.LayoutParams(-1, -2));
        updatePager();
    }

    private void loadPage(final int want, boolean force) {
        if (loading) {
            return;
        }
        int p = Math.max(1, want);
        if (!force && cache.containsKey(Integer.valueOf(p))) {
            page = p;
            render(cache.get(Integer.valueOf(p)));
            return;
        }
        loading = true;
        page = p;
        showLoading();
        final String ident = Mine.identOf(this);
        final int seq = ++reqSeq;
        new Thread(new Runnable() {
            @Override
            public void run() {
                String err = null;
                JSONObject data = null;
                try {
                    if (ident == null || ident.length() == 0) {
                        err = "还没有身份 —— 先点「提取令牌」";
                    } else {
                        Ledao ledao = new Ledao(Mine.QUIET);
                        ledao.parseIdentity(ident);
                        TreeMap<String, String> q = new TreeMap<>();
                        q.put("page", String.valueOf(page));
                        q.put("year", Mine.yearNow());
                        JSONObject resp = ledao.callReadOnly("Run2/allRecordList", q, 0, false);
                        int st = resp == null ? -1 : resp.optInt("status", -1);
                        if (st != 1) {
                            err = Mine.failText(resp, "乐跑记录");
                        } else {
                            data = resp.optJSONObject("data");
                            if (data == null) {
                                err = "服务端没有返回记录";
                            }
                        }
                    }
                } catch (Throwable th) {
                    err = "读取失败：" + Err.one(th);
                }
                final String fErr = err;
                final JSONObject fData = data;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing() || seq != reqSeq) {
                            return;
                        }
                        loading = false;
                        if (fErr != null || fData == null) {
                            showError(fErr == null ? "没有数据" : fErr);
                        } else {
                            cache.put(Integer.valueOf(page), fData);
                            render(fData);
                        }
                    }
                });
            }
        }, "rec-list").start();
    }

    private void showError(String msg) {
        listCol.removeAllViews();
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Mbe.box(this, Mbe.CREAM, 18f));
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        TextView tv = new TextView(this);
        tv.setText(msg);
        tv.setTextSize(12.5f);
        tv.setTextColor(Mbe.RED_DARK);
        tv.setLineSpacing(dp(3), 1.12f);
        card.addView(tv);
        Button retry = Mbe.dialogBtn(this, "重新加载", Mbe.TEAL, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                loadPage(page, true);
            }
        });
        card.addView(retry);
        listCol.addView(card, new LinearLayout.LayoutParams(-1, -2));
        updatePager();
    }

    private void render(JSONObject data) {
        JSONArray list = data.optJSONArray("list");
        String totalNum = data.has("total_num") ? data.optString("total_num", "—") : "—";
        String totalDist = data.has("total_distance") ? data.optString("total_distance", "—") : "—";
        tvSummary1.setText("累计 " + totalNum + " 次 · 总里程 " + totalDist + " km");
        if (data.has("total_score_num") || data.has("total_score_distance")) {
            tvSummary2.setText("有效 " + data.optString("total_score_num", "—") + " 次 · "
                    + data.optString("total_score_distance", "—") + " km");
        } else {
            tvSummary2.setText("累计 " + totalNum + " 次");
        }
        int total = Mine.parseInt(totalNum, 0);
        int n = list == null ? 0 : list.length();
        if (page == 1 && n > 0) {
            pageSize = n;
        }
        if (total > 0 && pageSize > 0) {
            totalPages = Math.max(1, (total + pageSize - 1) / pageSize);
        } else if (n >= 10) {
            totalPages = Math.max(totalPages, page + 1);
        } else {
            totalPages = Math.max(1, page);
        }
        listCol.removeAllViews();
        if (list == null || n == 0) {
            TextView tv = new TextView(this);
            tv.setText("暂无记录");
            tv.setTextSize(13.0f);
            tv.setTextColor(Mbe.INK2);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(0, dp(36), 0, dp(36));
            listCol.addView(tv, new LinearLayout.LayoutParams(-1, -2));
            updatePager();
            return;
        }
        for (int i = 0; i < n; i++) {
            JSONObject o = list.optJSONObject(i);
            if (o != null) {
                listCol.addView(buildItem(o));
            }
        }
        TextView foot = UiKit.label(this, "第 " + page + " 页 · 每页 " + pageSize + " 条 · 点任意一条看详情", 10.5f);
        foot.setTextColor(Mbe.INK2);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, dp(2), 0, dp(6));
        listCol.addView(foot);
        scroll.scrollTo(0, 0);
        updatePager();
    }

    private LinearLayout buildItem(final JSONObject o) {
        final String id = o.optString("id", o.optString("record_id", ""));
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(Mbe.box(this, Mbe.WHITE, 18f));
        card.setPadding(dp(10), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
        clp.bottomMargin = dp(10);
        card.setLayoutParams(clp);

        final ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setBackground(Mbe.box(this, Mbe.GRAY, 14f));
        iv.setClipToOutline(true);
        iv.setOutlineProvider(new RoundOutline(dp(13)));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(74), dp(74));
        ilp.rightMargin = dp(11);
        card.addView(iv, ilp);
        String img = o.optString("file_img", "");
        if (img != null && img.startsWith("http")) {
            loadThumb(iv, img);
        } else {
            iv.setImageDrawable(new MbeIcon(this, "map", 28f));
        }

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1.0f));

        // 第一行：日期 + 状态徽章
        LinearLayout r1 = new LinearLayout(this);
        r1.setOrientation(LinearLayout.HORIZONTAL);
        r1.setGravity(Gravity.CENTER_VERTICAL);
        TextView date = UiKit.label(this, Mine.fmtTime(o.optString("start_time", "")), 13.0f);
        date.setTypeface(Typeface.DEFAULT_BOLD);
        date.setTextColor(Mbe.INK);
        date.setSingleLine(true);
        r1.addView(date, new LinearLayout.LayoutParams(0, -2, 1.0f));
        int rs = o.optInt("record_status", -1);
        boolean scored = rs == 1;
        TextView badge = Mbe.chip(this, scored ? "已计分" : "未计分",
                scored ? Mbe.TEAL_SOFT : Mbe.ORANGE_SOFT, scored ? Mbe.TEAL_DARK : Mbe.ORANGE_DARK);
        r1.addView(badge);
        right.addView(r1);

        // 第二行：距离 · 用时 · 配速
        LinearLayout r2 = new LinearLayout(this);
        r2.setOrientation(LinearLayout.HORIZONTAL);
        r2.setGravity(Gravity.CENTER_VERTICAL);
        r2.setPadding(0, dp(4), 0, 0);
        String dist = o.optString("distance", "—");
        String used = o.optString("used_time", "");
        TextView tvDist = UiKit.label(this, dist + " km", 19.0f);
        tvDist.setTypeface(Typeface.DEFAULT_BOLD);
        tvDist.setTextColor(Mbe.TEAL_DARK);
        tvDist.setSingleLine(true);
        r2.addView(tvDist);
        TextView tvRest = UiKit.label(this, "  ·  " + Mine.fmtDuration(used) + "  ·  " + Mine.fmtPace(dist, used), 11.5f);
        tvRest.setTextColor(Mbe.INK2);
        tvRest.setTypeface(Typeface.DEFAULT_BOLD);
        tvRest.setSingleLine(true);
        r2.addView(tvRest);
        right.addView(r2);

        // 第三行：跑区 · 标签
        String title = o.optString("title", "");
        String tag = o.optString("tag", "");
        String line3 = title;
        if (tag.length() > 0) {
            line3 = line3.length() > 0 ? (line3 + " · " + tag) : tag;
        }
        TextView tvSub = UiKit.label(this, line3.length() > 0 ? line3 : "—", 11.0f);
        tvSub.setTextColor(Mbe.INK2);
        tvSub.setPadding(0, dp(3), 0, 0);
        tvSub.setSingleLine(true);
        tvSub.setEllipsize(TextUtils.TruncateAt.END);
        right.addView(tvSub);

        // 第四行：查看详情提示
        TextView more = UiKit.label(this, "点击查看详情 ›", 10.5f);
        more.setTextColor(Mbe.ORANGE_DARK);
        more.setTypeface(Typeface.DEFAULT_BOLD);
        more.setPadding(0, dp(4), 0, 0);
        right.addView(more);

        card.addView(right);
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (id != null && id.length() > 0) {
                    RecordDetailActivity.start(RecordListActivity.this, id);
                }
            }
        });
        return card;
    }

    // ───────────────────────── 缩略图 ─────────────────────────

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

    private void loadThumb(final ImageView iv, final String url) {
        iv.setTag(url);
        Bitmap cached = THUMB_CACHE.get(url);
        if (cached != null) {
            iv.setImageBitmap(cached);
            return;
        }
        final int reqPx = dp(220);
        THUMB_POOL.execute(new Runnable() {
            @Override
            public void run() {
                Bitmap bmp = null;
                try {
                    HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
                    conn.setConnectTimeout(10000);
                    conn.setReadTimeout(15000);
                    conn.setRequestProperty("User-Agent", "Dalvik/2.1.0 (Linux; U; Android 10; MI 8 UD)");
                    if (conn.getResponseCode() == 200) {
                        InputStream in = conn.getInputStream();
                        ByteArrayOutputStream bos = new ByteArrayOutputStream();
                        byte[] buf = new byte[8192];
                        int n;
                        int total = 0;
                        while ((n = in.read(buf)) > 0 && total < 4 * 1024 * 1024) {
                            bos.write(buf, 0, n);
                            total += n;
                        }
                        in.close();
                        byte[] data = bos.toByteArray();
                        BitmapFactory.Options opts = new BitmapFactory.Options();
                        opts.inJustDecodeBounds = true;
                        BitmapFactory.decodeByteArray(data, 0, data.length, opts);
                        int sample = 1;
                        int maxSide = Math.max(opts.outWidth, opts.outHeight);
                        while (maxSide / sample > reqPx * 2) {
                            sample *= 2;
                        }
                        BitmapFactory.Options o2 = new BitmapFactory.Options();
                        o2.inSampleSize = sample;
                        bmp = BitmapFactory.decodeByteArray(data, 0, data.length, o2);
                    }
                    conn.disconnect();
                } catch (Throwable unused) {
                }
                final Bitmap out = bmp;
                if (out != null) {
                    THUMB_CACHE.put(url, out);
                }
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) {
                            return;
                        }
                        if (url.equals(iv.getTag())) {
                            if (out != null) {
                                iv.setImageBitmap(out);
                            } else {
                                iv.setImageDrawable(new MbeIcon(RecordListActivity.this, "map", 28f));
                            }
                        }
                    }
                });
            }
        });
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
