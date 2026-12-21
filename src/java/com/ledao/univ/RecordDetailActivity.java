package com.ledao.univ;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Outline;
import android.graphics.Typeface;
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
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeMap;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * ★ v5.0.47：跑步记录详情页（步道乐跑本体那种：地图轨迹 + 打卡点 + 详情卡片）。
 *
 * 数据：
 *   Run/recordDetailV270（明文 + 签名A）拿记录详情 + `file`（轨迹 OSS 链接）+ `point_list`（打卡点）
 *   `file` 下载后是 Base64(AES-CBC(Wet2C8d34f62ndi3/K6iv85jBD8jgf32D)) 的轨迹 JSON（[{"o":经度,"a":纬度,"p":缺口...}]）
 *   轨迹解不出来时退回 `file_img`（跑步截图），或者只画打卡点。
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
    private TrackMapView map;
    private FrameLayout mapInner;
    private TextView mapLoading;
    private ImageView fallbackImg;
    private LinearLayout contentCol;
    private TextView tvTitle;
    private TextView tvDate;
    private TextView tvDist;
    private TextView tvTime;
    private TextView tvPace;
    private TextView tvStatus;
    private LinearLayout summaryCard;
    private LinearLayout infoCard;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        recordId = getIntent() == null ? "" : getIntent().getStringExtra("record_id");
        if (recordId == null) {
            recordId = "";
        }
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Mbe.BG);

        // 顶栏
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
        TextView title = UiKit.label(this, "跑步记录详情", 18.5f);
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
        root.addView(top);

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(false);
        sv.setOverScrollMode(2);
        contentCol = new LinearLayout(this);
        contentCol.setOrientation(LinearLayout.VERTICAL);
        contentCol.setPadding(dp(12), dp(2), dp(12), dp(16));
        sv.addView(contentCol, new ScrollView.LayoutParams(-1, -2));

        // 地图卡片
        FrameLayout mapFrame = new FrameLayout(this);
        mapFrame.setBackground(Mbe.box(this, Mbe.WHITE, 22f));
        mapFrame.setPadding(dp(6), dp(6), dp(6), dp(6));
        mapInner = new FrameLayout(this);
        mapInner.setBackground(Mbe.box(this, Mbe.GRAY, 16f));
        mapInner.setClipToOutline(true);
        mapInner.setOutlineProvider(new RoundOutline(dp(15)));
        map = new TrackMapView(this);
        mapInner.addView(map, new FrameLayout.LayoutParams(-1, -1));
        mapLoading = UiKit.label(this, "正在读取轨迹…", 12.5f);
        mapLoading.setTextColor(Mbe.INK2);
        mapLoading.setTypeface(Typeface.DEFAULT_BOLD);
        mapLoading.setGravity(Gravity.CENTER);
        mapInner.addView(mapLoading, new FrameLayout.LayoutParams(-1, -1));
        fallbackImg = new ImageView(this);
        fallbackImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        fallbackImg.setVisibility(View.GONE);
        mapInner.addView(fallbackImg, new FrameLayout.LayoutParams(-1, -1));
        Button fitBtn = new Button(this);
        fitBtn.setText("整条");
        fitBtn.setTextSize(11.0f);
        fitBtn.setAllCaps(false);
        fitBtn.setTypeface(Typeface.DEFAULT_BOLD);
        fitBtn.setTextColor(Mbe.INK);
        fitBtn.setPadding(dp(9), dp(4), dp(9), dp(5));
        fitBtn.setMinWidth(0);
        fitBtn.setMinimumWidth(0);
        fitBtn.setMinHeight(0);
        fitBtn.setMinimumHeight(0);
        fitBtn.setBackground(Mbe.buttonBg(this, Mbe.WHITE, 12f));
        try {
            fitBtn.setStateListAnimator(null);
        } catch (Throwable unused) {
        }
        fitBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                map.fit();
            }
        });
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(-2, -2);
        flp.gravity = Gravity.TOP | Gravity.END;
        flp.topMargin = dp(8);
        flp.rightMargin = dp(8);
        mapInner.addView(fitBtn, flp);
        mapFrame.addView(mapInner, new FrameLayout.LayoutParams(-1, dp(268)));
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-1, -2);
        mlp.topMargin = dp(4);
        mlp.bottomMargin = dp(10);
        contentCol.addView(mapFrame, mlp);

        // 汇总卡片
        summaryCard = new LinearLayout(this);
        summaryCard.setOrientation(LinearLayout.VERTICAL);
        summaryCard.setBackground(Mbe.box(this, Mbe.WHITE, 22f));
        summaryCard.setPadding(dp(14), dp(12), dp(14), dp(13));
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout headCol = new LinearLayout(this);
        headCol.setOrientation(LinearLayout.VERTICAL);
        tvTitle = UiKit.label(this, "正在读取记录…", 14.0f);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setTextColor(Mbe.INK);
        tvTitle.setSingleLine(true);
        tvTitle.setEllipsize(TextUtils.TruncateAt.END);
        tvDate = UiKit.label(this, "", 11.0f);
        tvDate.setTextColor(Mbe.INK2);
        tvDate.setPadding(0, dp(3), 0, 0);
        headCol.addView(tvTitle);
        headCol.addView(tvDate);
        head.addView(headCol, new LinearLayout.LayoutParams(0, -2, 1.0f));
        tvStatus = Mbe.chip(this, "…", Mbe.GRAY, Mbe.INK);
        head.addView(tvStatus);
        summaryCard.addView(head);

        LinearLayout metrics = new LinearLayout(this);
        metrics.setOrientation(LinearLayout.HORIZONTAL);
        metrics.setPadding(0, dp(11), 0, 0);
        tvDist = addMetric(metrics, "距离", "—", Mbe.TEAL_SOFT);
        tvTime = addMetric(metrics, "用时", "—", Mbe.ORANGE_SOFT);
        tvPace = addMetric(metrics, "平均配速", "—", Mbe.YELLOW_SOFT);
        summaryCard.addView(metrics);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.bottomMargin = dp(10);
        contentCol.addView(summaryCard, slp);

        // 详细数据卡片
        infoCard = new LinearLayout(this);
        infoCard.setOrientation(LinearLayout.VERTICAL);
        infoCard.setBackground(Mbe.box(this, Mbe.WHITE, 22f));
        infoCard.setPadding(dp(14), dp(12), dp(14), dp(13));
        LinearLayout ih = new LinearLayout(this);
        ih.setOrientation(LinearLayout.HORIZONTAL);
        ih.setGravity(Gravity.CENTER_VERTICAL);
        ImageView docIcon = new ImageView(this);
        docIcon.setImageDrawable(new MbeIcon(this, "doc", 20f));
        ih.addView(docIcon, new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView ihT = UiKit.label(this, "详细数据", 14.0f);
        ihT.setTypeface(Typeface.DEFAULT_BOLD);
        ihT.setTextColor(Mbe.INK);
        LinearLayout.LayoutParams ihlp = new LinearLayout.LayoutParams(0, -2, 1.0f);
        ihlp.leftMargin = dp(7);
        ih.addView(ihT, ihlp);
        infoCard.addView(ih);
        TextView infoLoad = UiKit.label(this, "正在读取记录详情…", 12.5f);
        infoLoad.setTextColor(Mbe.INK2);
        infoLoad.setPadding(0, dp(10), 0, dp(6));
        infoCard.addView(infoLoad);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(-1, -2);
        ilp.bottomMargin = dp(10);
        contentCol.addView(infoCard, ilp);

        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1.0f));
        setContentView(root);
        Sketch.applyFonts(root);
        loadDetail();
    }

    private TextView addMetric(LinearLayout row, String label, String value, int fill) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setBackground(Sketch.flat(this, fill, Mbe.INK, 14f));
        box.setPadding(dp(4), dp(8), dp(4), dp(9));
        TextView tv = new TextView(this);
        tv.setText(value);
        tv.setTextSize(17.0f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(Mbe.INK);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        box.addView(tv);
        TextView lb = new TextView(this);
        lb.setText(label);
        lb.setTextSize(10.5f);
        lb.setTextColor(Mbe.INK2);
        lb.setGravity(Gravity.CENTER);
        lb.setPadding(0, dp(2), 0, 0);
        box.addView(lb);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1.0f);
        lp.leftMargin = dp(3);
        lp.rightMargin = dp(3);
        row.addView(box, lp);
        return tv;
    }

    private void loadDetail() {
        mapLoading.setVisibility(View.VISIBLE);
        mapLoading.setText("正在读取轨迹…");
        fallbackImg.setVisibility(View.GONE);
        loadDetailInner();
    }

    private void loadDetailInner() {
        final String ident = Mine.identOf(this);
        if (ident.length() == 0 || recordId.length() == 0) {
            mapLoading.setText("缺少记录编号或身份");
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                String err = null;
                JSONObject detail = null;
                ArrayList<double[]> track = new ArrayList<>();
                ArrayList<double[]> cps = new ArrayList<>();
                String trackNote = "";
                Bitmap shot = null;
                try {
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
                            // 打卡点
                            JSONArray pl = detail.optJSONArray("point_list");
                            if (pl != null) {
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
                            // 轨迹文件
                            String fileUrl = detail.optString("file", "");
                            if (fileUrl != null && fileUrl.startsWith("http")) {
                                try {
                                    String b64 = fetchText(fileUrl);
                                    String json = decodeTrack(b64);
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
                                        track.add(new double[]{lat, lon, p.optInt("p", 0)});
                                    }
                                } catch (Throwable th) {
                                    trackNote = "轨迹文件没取到（" + Err.one(th) + "）";
                                }
                            } else {
                                trackNote = "这条记录没有轨迹文件";
                            }
                            // 轨迹没有 → 用上传的跑步截图兜底
                            if (track.isEmpty()) {
                                String imgUrl = detail.optString("file_img", "");
                                if (imgUrl != null && imgUrl.startsWith("http")) {
                                    try {
                                        shot = fetchBitmap(imgUrl);
                                    } catch (Throwable unused) {
                                    }
                                }
                                if (detail.optString("record_img", "").startsWith("http") && shot == null) {
                                    try {
                                        shot = fetchBitmap(detail.optString("record_img", ""));
                                    } catch (Throwable unused) {
                                    }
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
                final String fNote = trackNote;
                final Bitmap fShot = shot;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) {
                            return;
                        }
                        if (fErr != null || fDetail == null) {
                            mapLoading.setVisibility(View.VISIBLE);
                            mapLoading.setText(fErr == null ? "没有数据" : fErr);
                            tvTitle.setText("读取失败");
                            tvDate.setText("");
                            return;
                        }
                        renderDetail(fDetail, fTrack, fCps, fNote, fShot);
                    }
                });
            }
        }, "rec-detail").start();
    }

    private void renderDetail(JSONObject d, ArrayList<double[]> track, ArrayList<double[]> cps, String trackNote, Bitmap shot) {
        // 地图
        if (!track.isEmpty() || !cps.isEmpty()) {
            map.setData(track, cps);
            map.setVisibility(View.VISIBLE);
            if (track.isEmpty()) {
                mapLoading.setVisibility(View.VISIBLE);
                mapLoading.setText(cps.isEmpty() ? "暂无轨迹数据" : "暂无轨迹文件，只显示打卡点");
            } else {
                mapLoading.setVisibility(View.GONE);
            }
            fallbackImg.setVisibility(View.GONE);
        } else if (shot != null) {
            map.setVisibility(View.GONE);
            mapLoading.setVisibility(View.GONE);
            fallbackImg.setImageBitmap(shot);
            fallbackImg.setVisibility(View.VISIBLE);
        } else {
            mapLoading.setVisibility(View.VISIBLE);
            mapLoading.setText(trackNote.length() > 0 ? trackNote : "暂无轨迹数据");
        }

        String zone = d.optString("run_zone_name", "");
        if (zone.length() == 0) {
            zone = "跑步记录";
        }
        String tag = d.optString("tag", "");
        String title = tag.length() > 0 ? (zone + " · " + tag) : zone;
        tvTitle.setText(title);
        tvDate.setText(Mine.fmtTime(d.optString("start_time", "")));

        String distance = d.optString("distance", "—");
        String used = d.optString("time", d.optString("used_time", ""));
        int rs = d.optInt("record_status", -1);
        boolean scored = rs == 1;
        tvStatus.setText(scored ? "已计分" : "未计分");
        tvStatus.setBackground(Sketch.flat(this, scored ? Mbe.TEAL_SOFT : Mbe.ORANGE_SOFT, Mbe.INK, 999f));
        tvStatus.setTextColor(scored ? Mbe.TEAL_DARK : Mbe.ORANGE_DARK);
        tvDist.setText(distance + " km");
        tvTime.setText(Mine.fmtDuration(used));
        tvPace.setText(Mine.fmtPace(distance, used));

        // 详细数据
        ArrayList<String[]> rows = new ArrayList<>();
        rows.add(new String[]{"跑区", zone});
        if (tag.length() > 0) {
            rows.add(new String[]{"标签", tag});
        }
        rows.add(new String[]{"开始时间", Mine.fmtFullTime(d.optString("start_time", ""))});
        rows.add(new String[]{"结束时间", Mine.fmtFullTime(d.optString("end_time", ""))});
        rows.add(new String[]{"用时", Mine.fmtDuration(used)});
        rows.add(new String[]{"平均配速", Mine.fmtPace(distance, used)});
        String orig = d.optString("original_distance", "");
        String distTxt = distance + " km";
        if (orig.length() > 0 && !orig.equals(distance)) {
            distTxt = distTxt + "（原始里程 " + orig + " km）";
        }
        rows.add(new String[]{"距离", distTxt});
        String stepNum = d.optString("step_num", "");
        if (stepNum.length() > 0 && !"0".equals(stepNum)) {
            String stepTxt = stepNum + " 步";
            JSONObject si = d.optJSONObject("step_info");
            if (si != null) {
                JSONArray arr = si.optJSONArray("list");
                if (arr != null && arr.length() > 0) {
                    stepTxt += "（每 " + si.optInt("interval", 60) + " 秒一段 · " + arr.length() + " 段）";
                }
            }
            rows.add(new String[]{"步数", stepTxt});
        }
        String cal = d.optString("cal", "");
        String calDesc = d.optString("calDesc", "");
        if (cal.length() > 0 && !"0".equals(cal)) {
            rows.add(new String[]{"消耗", cal + " 千卡" + (calDesc.length() > 0 ? " · " + calDesc : "")});
        }
        String logNum = d.optString("log_num", "");
        if (logNum.length() > 0) {
            rows.add(new String[]{"打卡次数", logNum + " 次"});
        }
        String cpTxt = "";
        JSONArray pl = d.optJSONArray("point_list");
        if (pl != null && pl.length() > 0) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < pl.length(); i++) {
                JSONObject o = pl.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                if (sb.length() > 0) {
                    sb.append("、");
                }
                int idx = o.optInt("point_index", i + 1);
                sb.append("#").append(idx).append("（")
                        .append(String.format(Locale.US, "%.5f", o.optDouble("longtitude", o.optDouble("longitude", 0.0))))
                        .append(", ")
                        .append(String.format(Locale.US, "%.5f", o.optDouble("latitude", 0.0)))
                        .append("）");
            }
            cpTxt = sb.toString();
            rows.add(new String[]{"打卡点", cpTxt});
        }
        String reason = d.optString("record_failed_reason", "");
        String stateTxt = scored ? "已计分" : "未计分";
        if (reason.length() > 0) {
            stateTxt = stateTxt + "（" + reason + "）";
        }
        rows.add(new String[]{"记录状态", stateTxt});
        JSONArray prizes = d.optJSONArray("prize_list");
        if (prizes != null && prizes.length() > 0) {
            StringBuilder psb = new StringBuilder();
            for (int i = 0; i < prizes.length(); i++) {
                JSONObject o = prizes.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                String t = o.optString("title", "");
                if (t.length() > 0) {
                    if (psb.length() > 0) {
                        psb.append("、");
                    }
                    psb.append(t);
                }
            }
            if (psb.length() > 0) {
                rows.add(new String[]{"奖励", psb.toString()});
            }
        }
        if (trackNote.length() > 0) {
            rows.add(new String[]{"轨迹", trackNote});
        }
        rows.add(new String[]{"记录编号", recordId});

        infoCard.removeAllViews();
        LinearLayout ih = new LinearLayout(this);
        ih.setOrientation(LinearLayout.HORIZONTAL);
        ih.setGravity(Gravity.CENTER_VERTICAL);
        ImageView docIcon = new ImageView(this);
        docIcon.setImageDrawable(new MbeIcon(this, "doc", 20f));
        ih.addView(docIcon, new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView ihT = UiKit.label(this, "详细数据", 14.0f);
        ihT.setTypeface(Typeface.DEFAULT_BOLD);
        ihT.setTextColor(Mbe.INK);
        LinearLayout.LayoutParams ihlp = new LinearLayout.LayoutParams(0, -2, 1.0f);
        ihlp.leftMargin = dp(7);
        ih.addView(ihT, ihlp);
        infoCard.addView(ih);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(Sketch.flat(this, Mbe.CREAM, Mbe.INK, 16f));
        box.setPadding(dp(11), dp(7), dp(11), dp(7));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, -2);
        blp.topMargin = dp(8);
        infoCard.addView(box, blp);
        for (int i = 0; i < rows.size(); i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.TOP);
            row.setPadding(0, dp(5), 0, dp(5));
            TextView k = UiKit.label(this, rows.get(i)[0], 11.5f);
            k.setTextColor(Mbe.INK2);
            k.setMinWidth(dp(66));
            row.addView(k);
            TextView v = UiKit.label(this, rows.get(i)[1], 12.5f);
            v.setTextColor(Mbe.INK);
            v.setTypeface(Typeface.DEFAULT_BOLD);
            v.setLineSpacing(dp(2), 1.1f);
            row.addView(v, new LinearLayout.LayoutParams(0, -2, 1.0f));
            box.addView(row);
            if (i < rows.size() - 1) {
                View div = new View(this);
                div.setBackgroundColor(Sketch.alpha(Mbe.INK, 0.12f));
                box.addView(div, new LinearLayout.LayoutParams(-1, Math.max(1, dp(1))));
            }
        }
    }

    // ───────────────────────── 网络 / 解密 ─────────────────────────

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

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
