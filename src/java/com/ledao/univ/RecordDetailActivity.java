package com.ledao.univ;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.TreeMap;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * ★ v5.0.47：跑步记录详情页（步道乐跑本体那种：地图轨迹 + 打卡点 + 详情卡片）。
 * ★ v5.0.48：按步道乐跑官方记录页的「轨迹 / 详情」两页结构重做，但**样式跟助手自己的
 *   MBE 粗描边卡通 UI 走**（奶茶色底、墨色粗轮廓、青绿主色、暖橙/黄辅助、圆角卡片）：
 *
 *   顶栏：返回 | 标题 | 刷新；下面一颗白色分段条：轨迹 / 详情（当前页 = 青绿软底 + 墨字）
 *   轨迹页：MBE 白卡托着圆角地图（压暗高德底图 + 墨色描边按配速渐变着色轨迹 + 灰色缺口虚线
 *           + 编号打卡点 +「始」「终」+ 右下核验气泡和三个圆按钮）
 *           + 底部 MBE 汇总卡（大号里程 + 奶茶 IP + 日期 + 慢—快渐变条 + 三格软色指标）
 *   详情页：两张 MBE 白卡
 *           · 配速卡：平均/最快 chip、每公里横条（青绿 MBE 按钮条）+ 用时、最后不足一公里配速
 *           · 步数卡：步数 + 步频面积图（step_info.list / interval，青绿渐变）
 *
 * 数据：
 *   Run/recordDetailV270（明文 + 签名A）拿记录详情 + `file`（轨迹 OSS 链接）+ `point_list`（打卡点）
 *   `file` 下载后是 Base64(AES-CBC(Wet2C8d34f62ndi3/K6iv85jBD8jgf32D)) 的轨迹 JSON
 *   （[{"o":经度,"a":纬度,"s":速度 m/s,"p":缺口,"b":公里,"c":配速秒}]）
 *   轨迹解不出来时退回 `file_img`（跑步截图），或者只画打卡点。
 *
 * 调试回放（不需要令牌，本机自检用）：
 *   adb shell am start -n com.ledao.univ/.RecordDetailActivity \
 *       --es record_id LOCAL --es local_detail /data/data/com.ledao.univ/files/preview_detail.json \
 *       --es local_track /data/data/com.ledao.univ/files/preview_track.json
 */
public final class RecordDetailActivity extends Activity {

    private static final String KEY_CRYPTO = "Wet2C8d34f62ndi3";
    private static final String IV_CRYPTO = "K6iv85jBD8jgf32D";

    public static void start(Activity a, String recordId) {
        if (a == null || recordId == null || recordId.length() == 0) {
            return;
        }
        try {
            Intent it = new Intent(a, RecordDetailActivity.class);
            it.putExtra("record_id", recordId);
            a.startActivity(it);
        } catch (Throwable unused) {
        }
    }

    private String recordId;
    private String localDetailPath = "";
    private String localTrackPath = "";
    private boolean loading = false;
    private int currentTab = 0;

    private TrackMapView map;
    private TextView mapLoading;
    private ImageView fallbackImg;
    private LinearLayout pageTrack;
    private FrameLayout frameDetail;
    private ScrollView detailScroll;
    private TextView detailLoading;

    private TextView tvDist;
    private TextView tvDate;
    private TextView tvAvg;
    private TextView tvTime;
    private TextView tvCp;

    private TextView tvAvgHeader;
    private TextView tvFastest;
    private LinearLayout paceTableHeader;
    private LinearLayout paceRowsBox;
    private TextView tvStepNum;
    private StepChartView stepChart;
    private TextView tvFootnote;

    private final TextView[] tabTitles = new TextView[2];

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            getWindow().setStatusBarColor(Mbe.BG);
            if (Build.VERSION.SDK_INT >= 23) {
                View dv = getWindow().getDecorView();
                dv.setSystemUiVisibility(dv.getSystemUiVisibility() | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
            }
        } catch (Throwable unused) {
        }
        if (getIntent() != null) {
            recordId = getIntent().getStringExtra("record_id");
            localDetailPath = getIntent().getStringExtra("local_detail");
            localTrackPath = getIntent().getStringExtra("local_track");
        }
        if (recordId == null) {
            recordId = "";
        }
        if (localDetailPath == null) {
            localDetailPath = "";
        }
        if (localTrackPath == null) {
            localTrackPath = "";
        }
        buildUi();
        selectTab(0);
        loadDetail();
    }

    // ───────────────────────── UI（MBE 粗描边卡通风） ─────────────────────────

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Mbe.BG);

        // 顶栏（和乐跑记录列表保持同一套 MBE 头）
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

        TextView title = UiKit.label(this, "乐跑记录详情", 19.5f);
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
                loadDetail();
            }
        });
        top.addView(refresh);
        root.addView(top, new LinearLayout.LayoutParams(-1, -2));

        // 分段切换：轨迹 / 详情（MBE 白框 + 青绿软底选中）
        LinearLayout segWrap = new LinearLayout(this);
        segWrap.setOrientation(LinearLayout.HORIZONTAL);
        segWrap.setBackground(Mbe.box(this, Mbe.WHITE, 18f));
        segWrap.setPadding(dp(4), dp(4), dp(4), dp(4));
        String[] names = {"轨迹", "详情"};
        for (int i = 0; i < 2; i++) {
            TextView t = new TextView(this);
            t.setText(names[i]);
            t.setTextSize(14.0f);
            t.setGravity(Gravity.CENTER);
            t.setIncludeFontPadding(false);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setTextColor(i == 0 ? Mbe.TEAL_DARK : Mbe.INK2);
            t.setPadding(0, dp(2), 0, dp(2));
            final int idx = i;
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectTab(idx);
                }
            });
            Sketch.press(t);
            segWrap.addView(t, new LinearLayout.LayoutParams(0, dp(36), 1.0f));
            tabTitles[i] = t;
        }
        LinearLayout.LayoutParams swlp = new LinearLayout.LayoutParams(-1, -2);
        swlp.leftMargin = dp(12);
        swlp.rightMargin = dp(12);
        swlp.bottomMargin = dp(8);
        root.addView(segWrap, swlp);

        FrameLayout content = new FrameLayout(this);

        // ── 轨迹页 ──
        pageTrack = new LinearLayout(this);
        pageTrack.setOrientation(LinearLayout.VERTICAL);
        pageTrack.setPadding(dp(12), dp(2), dp(12), dp(10));

        LinearLayout mapCard = new LinearLayout(this);
        mapCard.setOrientation(LinearLayout.VERTICAL);
        mapCard.setBackground(Mbe.box(this, Mbe.WHITE, 22f));
        mapCard.setPadding(dp(7), dp(7), dp(7), dp(7));

        FrameLayout mapWrap = new FrameLayout(this);
        mapWrap.setBackgroundColor(0xFF717372);
        mapWrap.setClipToOutline(true);
        mapWrap.setOutlineProvider(new RoundOutline(dp(16)));
        map = new TrackMapView(this);
        mapWrap.addView(map, new FrameLayout.LayoutParams(-1, -1));
        fallbackImg = new ImageView(this);
        fallbackImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        fallbackImg.setVisibility(View.GONE);
        mapWrap.addView(fallbackImg, new FrameLayout.LayoutParams(-1, -1));
        mapLoading = new TextView(this);
        mapLoading.setText("正在读取轨迹…");
        mapLoading.setTextSize(13.5f);
        mapLoading.setTextColor(0xFFF6EEDD);
        mapLoading.setTypeface(Typeface.DEFAULT_BOLD);
        mapLoading.setGravity(Gravity.CENTER);
        mapLoading.setPadding(dp(28), 0, dp(28), 0);
        mapLoading.setLineSpacing(dp(3), 1.15f);
        mapWrap.addView(mapLoading, new FrameLayout.LayoutParams(-1, -1));
        map.setVisibility(View.INVISIBLE);
        mapCard.addView(mapWrap, new LinearLayout.LayoutParams(-1, 0, 1.0f));
        pageTrack.addView(mapCard, new LinearLayout.LayoutParams(-1, 0, 1.0f));

        // 底部汇总卡（MBE 白卡 + 软色三格）
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Mbe.box(this, Mbe.WHITE, 22f));
        card.setPadding(dp(14), dp(12), dp(14), dp(13));

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout distGroup = new LinearLayout(this);
        distGroup.setOrientation(LinearLayout.VERTICAL);
        LinearLayout distLine = new LinearLayout(this);
        distLine.setOrientation(LinearLayout.HORIZONTAL);
        distLine.setGravity(Gravity.BOTTOM);
        tvDist = UiKit.label(this, "—", 34.0f);
        tvDist.setTextColor(Mbe.INK);
        tvDist.setTypeface(Typeface.DEFAULT_BOLD);
        tvDist.setIncludeFontPadding(false);
        distLine.addView(tvDist);
        TextView unit = UiKit.label(this, "公里", 13.0f);
        unit.setTextColor(Mbe.INK2);
        unit.setTypeface(Typeface.DEFAULT_BOLD);
        unit.setPadding(dp(5), 0, 0, dp(4));
        distLine.addView(unit);
        distGroup.addView(distLine);
        tvDate = UiKit.label(this, "步道乐跑", 12.0f);
        tvDate.setTextColor(Mbe.INK2);
        tvDate.setPadding(0, dp(4), 0, 0);
        tvDate.setSingleLine(true);
        tvDate.setEllipsize(TextUtils.TruncateAt.END);
        distGroup.addView(tvDate);
        row1.addView(distGroup, new LinearLayout.LayoutParams(0, -2, 1.0f));

        MascotView mascot = new MascotView(this);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(dp(44), dp(48));
        mlp.leftMargin = dp(4);
        row1.addView(mascot, mlp);
        card.addView(row1, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout barRow = new LinearLayout(this);
        barRow.setOrientation(LinearLayout.HORIZONTAL);
        barRow.setGravity(Gravity.CENTER_VERTICAL);
        barRow.setPadding(0, dp(10), 0, dp(10));
        TextView slow = UiKit.label(this, "慢", 12.5f);
        slow.setTextColor(0xFF3E9E55);
        slow.setTypeface(Typeface.DEFAULT_BOLD);
        barRow.addView(slow);
        GradientBarView grad = new GradientBarView(this);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(0, dp(11), 1.0f);
        glp.leftMargin = dp(9);
        glp.rightMargin = dp(9);
        barRow.addView(grad, glp);
        TextView fast = UiKit.label(this, "快", 12.5f);
        fast.setTextColor(Mbe.RED_DARK);
        fast.setTypeface(Typeface.DEFAULT_BOLD);
        barRow.addView(fast);
        card.addView(barRow, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout metrics = new LinearLayout(this);
        metrics.setOrientation(LinearLayout.HORIZONTAL);
        tvAvg = addMetric(metrics, "平均配速", Mbe.TEAL_SOFT);
        tvTime = addMetric(metrics, "用时", Mbe.ORANGE_SOFT);
        tvCp = addMetric(metrics, "已打卡", Mbe.YELLOW_SOFT);
        card.addView(metrics, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(-1, -2);
        cardLp.topMargin = dp(10);
        pageTrack.addView(card, cardLp);
        content.addView(pageTrack, new FrameLayout.LayoutParams(-1, -1));

        // ── 详情页 ──
        frameDetail = new FrameLayout(this);
        frameDetail.setVisibility(View.GONE);

        detailScroll = new ScrollView(this);
        detailScroll.setFillViewport(true);
        detailScroll.setOverScrollMode(2);
        LinearLayout detailCol = new LinearLayout(this);
        detailCol.setOrientation(LinearLayout.VERTICAL);
        detailCol.setPadding(dp(12), dp(2), dp(12), dp(14));
        detailScroll.addView(detailCol, new ScrollView.LayoutParams(-1, -2));

        // 配速卡
        LinearLayout paceCard = new LinearLayout(this);
        paceCard.setOrientation(LinearLayout.VERTICAL);
        paceCard.setBackground(Mbe.box(this, Mbe.WHITE, 22f));
        paceCard.setPadding(dp(14), dp(12), dp(14), dp(14));

        LinearLayout paceHead = new LinearLayout(this);
        paceHead.setOrientation(LinearLayout.HORIZONTAL);
        paceHead.setGravity(Gravity.CENTER_VERTICAL);
        ImageView paceIcon = new ImageView(this);
        paceIcon.setImageDrawable(new MbeIcon(this, "run", 20f));
        paceHead.addView(paceIcon, new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView paceTitle = UiKit.label(this, "配速", 15.5f);
        paceTitle.setTextColor(Mbe.INK);
        paceTitle.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams ptlp = new LinearLayout.LayoutParams(0, -2, 1.0f);
        ptlp.leftMargin = dp(6);
        paceHead.addView(paceTitle, ptlp);
        tvAvgHeader = Mbe.chip(this, "平均 —", Mbe.TEAL_SOFT, Mbe.TEAL_DARK);
        paceHead.addView(tvAvgHeader);
        tvFastest = Mbe.chip(this, "最快 —", Mbe.ORANGE_SOFT, Mbe.ORANGE_DARK);
        LinearLayout.LayoutParams ftlp = new LinearLayout.LayoutParams(-2, -2);
        ftlp.leftMargin = dp(6);
        paceHead.addView(tvFastest, ftlp);
        paceCard.addView(paceHead, new LinearLayout.LayoutParams(-1, -2));

        paceTableHeader = new LinearLayout(this);
        paceTableHeader.setOrientation(LinearLayout.HORIZONTAL);
        paceTableHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView thKm = UiKit.label(this, "公里", 12.5f);
        thKm.setTextColor(Mbe.INK2);
        thKm.setTypeface(Typeface.DEFAULT_BOLD);
        paceTableHeader.addView(thKm, new LinearLayout.LayoutParams(dp(30), -2));
        TextView thPace = UiKit.label(this, "配速", 12.5f);
        thPace.setTextColor(Mbe.INK2);
        thPace.setTypeface(Typeface.DEFAULT_BOLD);
        paceTableHeader.addView(thPace);
        LinearLayout.LayoutParams thlp = new LinearLayout.LayoutParams(-1, -2);
        thlp.topMargin = dp(12);
        paceCard.addView(paceTableHeader, thlp);

        paceRowsBox = new LinearLayout(this);
        paceRowsBox.setOrientation(LinearLayout.VERTICAL);
        paceCard.addView(paceRowsBox, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout.LayoutParams pclp = new LinearLayout.LayoutParams(-1, -2);
        pclp.bottomMargin = dp(10);
        detailCol.addView(paceCard, pclp);

        // 步数卡
        LinearLayout stepCard = new LinearLayout(this);
        stepCard.setOrientation(LinearLayout.VERTICAL);
        stepCard.setBackground(Mbe.box(this, Mbe.WHITE, 22f));
        stepCard.setPadding(dp(14), dp(12), dp(14), dp(8));

        LinearLayout stepHead = new LinearLayout(this);
        stepHead.setOrientation(LinearLayout.HORIZONTAL);
        stepHead.setGravity(Gravity.CENTER_VERTICAL);
        ImageView stepIcon = new ImageView(this);
        stepIcon.setImageDrawable(new MbeIcon(this, "table", 20f));
        stepHead.addView(stepIcon, new LinearLayout.LayoutParams(dp(24), dp(24)));
        tvStepNum = UiKit.label(this, "步数:0", 15.5f);
        tvStepNum.setTextColor(Mbe.INK);
        tvStepNum.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(0, -2, 1.0f);
        stlp.leftMargin = dp(6);
        stepHead.addView(tvStepNum, stlp);
        TextView note = UiKit.label(this, "受手机硬件限制，步频仅供参考", 10.0f);
        note.setTextColor(Mbe.INK2);
        note.setSingleLine(true);
        stepHead.addView(note);
        stepCard.addView(stepHead, new LinearLayout.LayoutParams(-1, -2));

        TextView unitY = UiKit.label(this, "步/分钟", 11.0f);
        unitY.setTextColor(Mbe.INK2);
        unitY.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams ulp2 = new LinearLayout.LayoutParams(-2, -2);
        ulp2.topMargin = dp(8);
        ulp2.leftMargin = dp(2);
        stepCard.addView(unitY, ulp2);

        stepChart = new StepChartView(this);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, dp(224));
        clp.topMargin = dp(2);
        stepCard.addView(stepChart, clp);

        LinearLayout.LayoutParams sclp = new LinearLayout.LayoutParams(-1, -2);
        sclp.bottomMargin = dp(10);
        detailCol.addView(stepCard, sclp);

        tvFootnote = UiKit.label(this, "", 11.0f);
        tvFootnote.setTextColor(Mbe.INK2);
        tvFootnote.setPadding(dp(4), dp(2), dp(4), dp(6));
        tvFootnote.setLineSpacing(dp(2), 1.15f);
        detailCol.addView(tvFootnote, new LinearLayout.LayoutParams(-1, -2));

        frameDetail.addView(detailScroll, new FrameLayout.LayoutParams(-1, -1));

        detailLoading = new TextView(this);
        detailLoading.setText("正在读取记录详情…");
        detailLoading.setTextSize(13.5f);
        detailLoading.setTextColor(Mbe.INK2);
        detailLoading.setGravity(Gravity.CENTER);
        detailLoading.setPadding(dp(28), 0, dp(28), 0);
        detailLoading.setLineSpacing(dp(3), 1.15f);
        frameDetail.addView(detailLoading, new FrameLayout.LayoutParams(-1, -1));

        content.addView(frameDetail, new FrameLayout.LayoutParams(-1, -1));
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1.0f));
        setContentView(root);
        Sketch.applyFonts(root);
        // applyFonts 会把粗体改回 sans-serif bold，保持我们设的粗体/颜色即可
    }

    private TextView addMetric(LinearLayout row, String label, int fill) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setBackground(Sketch.flat(this, fill, Mbe.INK, 14f));
        box.setPadding(dp(4), dp(8), dp(4), dp(8));
        TextView tv = new TextView(this);
        tv.setText("—");
        tv.setTextSize(17.5f);
        tv.setTextColor(Mbe.INK);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setIncludeFontPadding(false);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        box.addView(tv);
        TextView lb = new TextView(this);
        lb.setText(label);
        lb.setTextSize(10.5f);
        lb.setTextColor(Mbe.INK2);
        lb.setGravity(Gravity.CENTER);
        lb.setPadding(0, dp(3), 0, 0);
        box.addView(lb);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1.0f);
        lp.leftMargin = dp(3);
        lp.rightMargin = dp(3);
        row.addView(box, lp);
        return tv;
    }

    private void selectTab(int idx) {
        currentTab = idx;
        for (int i = 0; i < 2; i++) {
            boolean on = i == idx;
            tabTitles[i].setBackground(on ? Mbe.buttonBg(this, Mbe.TEAL_SOFT, 12f) : null);
            tabTitles[i].setTextColor(on ? Mbe.TEAL_DARK : Mbe.INK2);
        }
        pageTrack.setVisibility(idx == 0 ? View.VISIBLE : View.GONE);
        frameDetail.setVisibility(idx == 1 ? View.VISIBLE : View.GONE);
    }

    // ───────────────────────── 数据加载 ─────────────────────────

    private void loadDetail() {
        if (loading) {
            return;
        }
        loading = true;
        map.setVisibility(View.INVISIBLE);
        mapLoading.setVisibility(View.VISIBLE);
        mapLoading.setText("正在读取轨迹…");
        fallbackImg.setVisibility(View.GONE);
        detailLoading.setVisibility(View.VISIBLE);
        detailLoading.setText("正在读取记录详情…");
        detailScroll.setVisibility(View.GONE);
        loadDetailInner();
    }

    private void loadDetailInner() {
        final String ident = Mine.identOf(this);
        final boolean local = localDetailPath != null && localDetailPath.length() > 0;
        if (!local && (ident.length() == 0 || recordId.length() == 0)) {
            loading = false;
            mapLoading.setVisibility(View.VISIBLE);
            mapLoading.setText("缺少记录编号或身份");
            detailLoading.setText("缺少记录编号或身份");
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                String err = null;
                JSONObject detail = null;
                ArrayList<double[]> track = new ArrayList<>();
                ArrayList<double[]> cps = new ArrayList<>();
                ArrayList<double[]> speedMarks = new ArrayList<>();
                String trackNote = "";
                Bitmap shot = null;
                try {
                    if (local) {
                        String raw = new String(readLocalFile(localDetailPath), "UTF-8").trim();
                        JSONObject obj = new JSONObject(raw);
                        detail = obj.optJSONObject("data");
                        if (detail == null) {
                            detail = obj;
                        }
                        if (detail == null || detail.length() == 0) {
                            err = "本地预览文件里没有记录数据";
                        } else {
                            parseCps(detail, cps);
                            boolean got = false;
                            if (localTrackPath != null && localTrackPath.length() > 0) {
                                try {
                                    String tj = new String(readLocalFile(localTrackPath), "UTF-8").trim();
                                    parseTrackJson(decodeTrack(tj), track, speedMarks);
                                    got = !track.isEmpty();
                                } catch (Throwable th) {
                                    trackNote = "本地轨迹文件没读出来（" + Err.one(th) + "）";
                                }
                            }
                            if (!got) {
                                String fileUrl = detail.optString("file", "");
                                if (fileUrl != null && fileUrl.startsWith("http")) {
                                    try {
                                        String b64 = fetchText(fileUrl);
                                        parseTrackJson(decodeTrack(b64), track, speedMarks);
                                    } catch (Throwable th) {
                                        trackNote = "轨迹文件没取到（" + Err.one(th) + "）";
                                    }
                                } else if (trackNote.length() == 0) {
                                    trackNote = "这条记录没有轨迹文件";
                                }
                            }
                            if (track.isEmpty()) {
                                shot = fetchFallbackShot(detail);
                            }
                        }
                    } else {
                        Ledao ledao = new Ledao(Mine.QUIET);
                        ledao.parseIdentity(ident);
                        TreeMap<String, String> q = new TreeMap<>();
                        q.put("record_id", recordId);
                        JSONObject resp = ledao.callReadOnly("Run/recordDetailV270", q, 0, false);
                        int st = resp == null ? -1 : resp.optInt("status", -1);
                        if (st != 1) {
                            err = Mine.failText(resp, "记录详情");
                        } else {
                            detail = resp.optJSONObject("data");
                            if (detail == null) {
                                err = "服务端没有返回这条记录";
                            } else {
                                parseCps(detail, cps);
                                String fileUrl = detail.optString("file", "");
                                if (fileUrl != null && fileUrl.startsWith("http")) {
                                    try {
                                        String b64 = fetchText(fileUrl);
                                        parseTrackJson(decodeTrack(b64), track, speedMarks);
                                    } catch (Throwable th) {
                                        trackNote = "轨迹文件没取到（" + Err.one(th) + "）";
                                    }
                                } else {
                                    trackNote = "这条记录没有轨迹文件";
                                }
                                if (track.isEmpty()) {
                                    shot = fetchFallbackShot(detail);
                                }
                            }
                        }
                    }
                } catch (Throwable th) {
                    err = "读取失败：" + Err.one(th);
                }
                final String fErr = err;
                final JSONObject fDetail = detail;
                final ArrayList<double[]> fTrack = track;
                final ArrayList<double[]> fCps = cps;
                final ArrayList<double[]> fMarks = speedMarks;
                final String fNote = trackNote;
                final Bitmap fShot = shot;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        loading = false;
                        if (isFinishing()) {
                            return;
                        }
                        if (fErr != null || fDetail == null) {
                            String msg = fErr == null ? "没有数据" : fErr;
                            mapLoading.setVisibility(View.VISIBLE);
                            mapLoading.setText(msg);
                            detailLoading.setVisibility(View.VISIBLE);
                            detailLoading.setText(msg);
                            detailScroll.setVisibility(View.GONE);
                            tvDate.setText("读取失败");
                            return;
                        }
                        renderDetail(fDetail, fTrack, fCps, fMarks, fNote, fShot);
                    }
                });
            }
        }, "rec-detail").start();
    }

    private static void parseCps(JSONObject detail, ArrayList<double[]> cps) {
        JSONArray pl = detail.optJSONArray("point_list");
        if (pl == null) {
            return;
        }
        for (int i = 0; i < pl.length(); i++) {
            JSONObject o = pl.optJSONObject(i);
            if (o == null) {
                continue;
            }
            double lat = o.optDouble("latitude", Double.NaN);
            double lon = o.optDouble("longtitude", o.optDouble("longitude", Double.NaN));
            if (Double.isNaN(lat) || Double.isNaN(lon)) {
                continue;
            }
            cps.add(new double[]{lat, lon, o.optInt("point_index", i + 1)});
        }
    }

    /** 轨迹 JSON → track{lat,lon,p,s} + speeds{b(km), c(秒/公里)} */
    private static void parseTrackJson(String json, ArrayList<double[]> track, ArrayList<double[]> speeds) throws Exception {
        JSONArray arr = new JSONArray(json);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject p = arr.optJSONObject(i);
            if (p == null) {
                continue;
            }
            double lat = p.optDouble("a", Double.NaN);
            double lon = p.optDouble("o", Double.NaN);
            if (Double.isNaN(lat) || Double.isNaN(lon)) {
                continue;
            }
            double gap = p.optInt("p", 0);
            double speed = p.optDouble("s", 0.0d);
            track.add(new double[]{lat, lon, gap, speed});
            if (p.has("c")) {
                double c = p.optDouble("c", -1.0d);
                double b = p.optDouble("b", -1.0d);
                if (c > 0.0d && b > 0.0d) {
                    speeds.add(new double[]{b, c});
                }
            }
        }
    }

    private Bitmap fetchFallbackShot(JSONObject detail) {
        try {
            String imgUrl = detail.optString("file_img", "");
            if (imgUrl != null && imgUrl.startsWith("http")) {
                Bitmap bmp = fetchBitmap(imgUrl);
                if (bmp != null) {
                    return bmp;
                }
            }
            String rec = detail.optString("record_img", "");
            if (rec != null && rec.startsWith("http")) {
                return fetchBitmap(rec);
            }
        } catch (Throwable unused) {
        }
        return null;
    }

    private void renderDetail(final JSONObject d, ArrayList<double[]> track, ArrayList<double[]> cps,
                              ArrayList<double[]> marks, String trackNote, Bitmap shot) {
        // 记录状态 / 气泡文字
        int rs = d.optInt("record_status", -1);
        boolean scored = rs == 1;
        String reason = d.optString("record_failed_reason", "");
        String bubble = reason.length() > 0 ? reason : (scored ? "已计分" : "");

        // ── 地图 ──
        if (!track.isEmpty() || !cps.isEmpty()) {
            map.setVisibility(View.VISIBLE);
            map.setData(track, cps, bubble);
            fallbackImg.setVisibility(View.GONE);
            if (track.isEmpty()) {
                mapLoading.setVisibility(View.VISIBLE);
                mapLoading.setText(cps.isEmpty() ? "暂无轨迹数据" : "暂无轨迹文件，只显示打卡点");
            } else {
                mapLoading.setVisibility(View.GONE);
            }
        } else if (shot != null) {
            map.setVisibility(View.GONE);
            mapLoading.setVisibility(View.GONE);
            fallbackImg.setImageBitmap(shot);
            fallbackImg.setVisibility(View.VISIBLE);
        } else {
            mapLoading.setVisibility(View.VISIBLE);
            mapLoading.setText(trackNote.length() > 0 ? trackNote : "暂无轨迹数据");
        }

        // ── 汇总卡 ──
        String zone = d.optString("run_zone_name", "");
        String distance = d.optString("distance", "").trim();
        if (distance.length() == 0) {
            distance = "0.00";
        }
        String used = d.optString("time", d.optString("used_time", "0"));
        long usedSec = parseLong(used);
        tvDist.setText(distance);
        tvDate.setText("步道乐跑 · " + fmtCnTime(d.optString("start_time", "")));
        int avgPace = calcAvgPace(distance, usedSec);
        tvAvg.setText(avgPace > 0 ? fmtPace2(avgPace) : "—");
        tvTime.setText(usedSec > 0 ? fmtClock(usedSec) : "—");
        String logNum = d.optString("log_num", "").trim();
        tvCp.setText(logNum.length() > 0 ? logNum : "0");

        // ── 配速卡 ──
        ArrayList<double[]> full = new ArrayList<>();
        double[] tail = null;
        if (marks != null && !marks.isEmpty()) {
            for (int i = 0; i < marks.size(); i++) {
                double[] m = marks.get(i);
                boolean isLast = i == marks.size() - 1;
                if (isLast && m[0] < 0.999d) {
                    tail = m;
                } else {
                    full.add(m);
                }
            }
        }
        int fastest = avgPace > 0 ? avgPace : Integer.MAX_VALUE;
        for (int i = 0; i < full.size(); i++) {
            int p = (int) Math.round(full.get(i)[1]);
            if (p > 0 && p < fastest) {
                fastest = p;
            }
        }
        if (tail != null) {
            int p = (int) Math.round(tail[1]);
            if (p > 0 && p < fastest) {
                fastest = p;
            }
        }
        if (fastest == Integer.MAX_VALUE) {
            fastest = 0;
        }
        tvAvgHeader.setText("平均 " + (avgPace > 0 ? fmtPace2(avgPace) : "—"));
        tvFastest.setText("最快 " + (fastest > 0 ? fmtPace2(fastest) : "—"));

        paceRowsBox.removeAllViews();
        if (full.isEmpty()) {
            paceTableHeader.setVisibility(View.GONE);
        } else {
            paceTableHeader.setVisibility(View.VISIBLE);
            int maxPace = 1;
            for (int i = 0; i < full.size(); i++) {
                int p = (int) Math.round(full.get(i)[1]);
                if (p > maxPace) {
                    maxPace = p;
                }
            }
            int screenW = getResources().getDisplayMetrics().widthPixels;
            int avail = Math.max(dp(100), screenW - dp(24) - dp(28) - dp(30));
            for (int i = 0; i < full.size(); i++) {
                int pace = (int) Math.round(full.get(i)[1]);
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                TextView idx = UiKit.label(this, String.valueOf(i + 1), 16.0f);
                idx.setTextColor(Mbe.INK);
                idx.setTypeface(Typeface.DEFAULT_BOLD);
                row.addView(idx, new LinearLayout.LayoutParams(dp(30), -2));

                int bw = Math.max(dp(64), (int) Math.round(avail * pace / (double) maxPace));
                FrameLayout bar = new FrameLayout(this);
                bar.setBackground(Mbe.buttonBg(this, Mbe.TEAL, 9f));
                TextView pv = UiKit.label(this, fmtPace2(pace), 13.0f);
                pv.setTextColor(Mbe.INK);
                pv.setTypeface(Typeface.DEFAULT_BOLD);
                pv.setGravity(Gravity.CENTER_VERTICAL);
                pv.setPadding(dp(10), 0, 0, 0);
                pv.setSingleLine(true);
                bar.addView(pv, new FrameLayout.LayoutParams(-1, -1));
                row.addView(bar, new LinearLayout.LayoutParams(bw, dp(25)));
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
                rlp.topMargin = dp(10);
                paceRowsBox.addView(row, rlp);
            }
        }
        if (tail != null && tail[0] > 0.01d) {
            int tp = (int) Math.round(tail[1]);
            TextView tvTail = UiKit.label(this, "最后不足一公里，配速 " + fmtPace2(tp), 12.5f);
            tvTail.setTextColor(Mbe.INK2);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
            tlp.topMargin = dp(10);
            if (!full.isEmpty()) {
                tlp.leftMargin = dp(30);
            }
            paceRowsBox.addView(tvTail, tlp);
        } else if (full.isEmpty()) {
            TextView tvNoPace = UiKit.label(this, "暂无分段配速数据", 12.5f);
            tvNoPace.setTextColor(Mbe.INK2);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
            tlp.topMargin = dp(12);
            paceRowsBox.addView(tvNoPace, tlp);
        }

        // ── 步数 / 步频卡 ──
        String stepStr = d.optString("step_num", "0").trim();
        if (stepStr.length() == 0) {
            stepStr = "0";
        }
        tvStepNum.setText("步数:" + stepStr);
        ArrayList<Integer> steps = new ArrayList<>();
        int interval = 60;
        JSONObject si = d.optJSONObject("step_info");
        if (si != null) {
            interval = si.optInt("interval", 60);
            JSONArray arr = si.optJSONArray("list");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    steps.add(arr.optInt(i, 0));
                }
            }
        }
        stepChart.setData(steps, interval);

        // 脚注（跑区 / 状态 / 消耗）
        StringBuilder fb = new StringBuilder();
        if (zone != null && zone.length() > 0) {
            fb.append(zone);
        }
        if (reason.length() > 0) {
            if (fb.length() > 0) {
                fb.append(" · ");
            }
            fb.append(reason);
        }
        String cal = d.optString("cal", "").trim();
        if (cal.length() > 0 && !"0".equals(cal)) {
            if (fb.length() > 0) {
                fb.append(" · ");
            }
            fb.append("消耗 ").append(cal).append(" 千卡");
        }
        tvFootnote.setText(fb.toString());

        detailLoading.setVisibility(View.GONE);
        detailScroll.setVisibility(View.VISIBLE);
    }

    // ───────────────────────── 格式化 ─────────────────────────

    private static long parseLong(String raw) {
        try {
            String s = raw == null ? "" : raw.trim();
            if (s.length() == 0) {
                return 0L;
            }
            return (long) Double.parseDouble(s);
        } catch (Throwable unused) {
            return 0L;
        }
    }

    private static int calcAvgPace(String distanceKm, long usedSec) {
        try {
            double km = Double.parseDouble(distanceKm);
            if (km <= 0.05d || usedSec <= 0) {
                return 0;
            }
            return (int) Math.round(usedSec / km);
        } catch (Throwable unused) {
            return 0;
        }
    }

    /** 配速 秒/公里 → 04'42"（分钟补两位） */
    private static String fmtPace2(int sec) {
        if (sec <= 0) {
            return "—";
        }
        return String.format(Locale.US, "%02d'%02d\"", sec / 60, sec % 60);
    }

    /** 用时格式：00:10:10 */
    private static String fmtClock(long sec) {
        if (sec < 0) {
            sec = 0;
        }
        return String.format(Locale.US, "%02d:%02d:%02d", sec / 3600, (sec % 3600) / 60, sec % 60);
    }

    private static String fmtCnTime(String raw) {
        try {
            String s = raw == null ? "" : raw.trim();
            if (s.length() == 0) {
                return "—";
            }
            long v = (long) Double.parseDouble(s);
            if (v < 100000000000L) {
                v *= 1000L;
            }
            return new SimpleDateFormat("yyyy年M月d日 HH:mm", Locale.US).format(new Date(v));
        } catch (Throwable unused) {
            return raw == null || raw.length() == 0 ? "—" : raw;
        }
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    // ───────────────────────── 网络 / 解密 ─────────────────────────

    private static byte[] readLocalFile(String path) throws Exception {
        File f = new File(path);
        FileInputStream in = new FileInputStream(f);
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            int total = 0;
            while ((n = in.read(buf)) > 0 && total < 16 * 1024 * 1024) {
                bos.write(buf, 0, n);
                total += n;
            }
            return bos.toByteArray();
        } finally {
            try {
                in.close();
            } catch (Throwable unused) {
            }
        }
    }

    private static String fetchText(String url) throws Exception {
        byte[] data = fetchBytes(url);
        return new String(data, "UTF-8").trim();
    }

    private static Bitmap fetchBitmap(String url) throws Exception {
        byte[] data = fetchBytes(url);
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, o);
        int sample = 1;
        int maxSide = Math.max(o.outWidth, o.outHeight);
        while (maxSide / sample > 1600) {
            sample *= 2;
        }
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = sample;
        return BitmapFactory.decodeByteArray(data, 0, data.length, o2);
    }

    private static byte[] fetchBytes(String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        try {
            conn.setConnectTimeout(12000);
            conn.setReadTimeout(20000);
            conn.setRequestProperty("User-Agent", "Dalvik/2.1.0 (Linux; U; Android 10; MI 8 UD)");
            int code = conn.getResponseCode();
            if (code != 200) {
                throw new java.io.IOException("HTTP " + code);
            }
            InputStream in = conn.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            int total = 0;
            while ((n = in.read(buf)) > 0 && total < 12 * 1024 * 1024) {
                bos.write(buf, 0, n);
                total += n;
            }
            in.close();
            return bos.toByteArray();
        } finally {
            try {
                conn.disconnect();
            } catch (Throwable unused) {
            }
        }
    }

    /** 轨迹文件：Base64(AES-CBC(...)) 的 JSON；若本来就是明文 JSON 直接返回 */
    private static String decodeTrack(String raw) throws Exception {
        String s = raw == null ? "" : raw.trim();
        if (s.startsWith("[")) {
            return s;
        }
        String compact = s.replaceAll("\\s+", "");
        byte[] enc = android.util.Base64.decode(compact, android.util.Base64.DEFAULT);
        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.DECRYPT_MODE,
                new SecretKeySpec(KEY_CRYPTO.getBytes("UTF-8"), "AES"),
                new IvParameterSpec(IV_CRYPTO.getBytes("UTF-8")));
        byte[] plain = cipher.doFinal(enc);
        return new String(plain, "UTF-8");
    }

    // ───────────────────────── 自绘小件 ─────────────────────────

    /** MBE 渐变条：慢绿 → 黄 → 橙 → 快红，外加墨色粗边 */
    private static final class GradientBarView extends View {
        private final Paint pFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float d;

        GradientBarView(Context c) {
            super(c);
            d = c.getResources().getDisplayMetrics().density;
            pFill.setStyle(Paint.Style.FILL);
            pStroke.setStyle(Paint.Style.STROKE);
            pStroke.setColor(Mbe.INK);
            pStroke.setStrokeWidth(1.6f * d);
            pStroke.setStrokeJoin(Paint.Join.ROUND);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) {
                return;
            }
            float inset = pStroke.getStrokeWidth() / 2.0f;
            RectF r = new RectF(inset, inset, w - inset, h - inset);
            float rad = r.height() / 2.0f;
            pFill.setShader(new LinearGradient(0f, 0f, w, 0f,
                    new int[]{0xFF8FE38A, 0xFFDDF26D, 0xFFF2B05A, 0xFFE4584B},
                    null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(r, rad, rad, pFill);
            canvas.drawRoundRect(r, rad, rad, pStroke);
        }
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
