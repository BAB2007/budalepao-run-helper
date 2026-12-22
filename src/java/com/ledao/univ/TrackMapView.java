package com.ledao.univ;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.Base64;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * ★ v5.0.48：跑步记录详情地图（对齐步道乐跑官方 App 4.3.3 的轨迹页）。
 *
 * 参照官方反编译源码（utils/b.java r()/F()/j()/c()/o()）还原：
 *   · 底图压暗去色（灰底），整条轨迹按瞬时速度 s 渐变着色：
 *       pace=(1000/s)/60 分钟每公里；<3 红 / <6 橙 / <9 黄 / ≥9 绿，0 亮绿
 *       （官方色板 FFFF0D0D / FFFF7E0D / FFFFFB0D / FF0DFF4D / FF00FF00）
 *   · p=1 的缺口段画灰色虚线（官方 dashed / dotted 段）
 *   · 起点「始」= 左上小标签 + 深蓝圆点，终点「终」= 深蓝圆点；打卡点 = 深蓝圆标 + 编号
 *   · 右下三个白色圆按钮 + 「自动确认有效」白气泡；左下「高德地图」署名
 * 只读展示，支持拖动/双指缩放；点右侧圆按钮回到整条轨迹。
 */
public final class TrackMapView extends View {

    private static final double MIN_Z = 12.0d;
    private static final double MAX_Z = 19.0d;

    /** 官方色板（utils/b.java f48263c）：快→慢 红 / 橙 / 黄 / 绿 / 亮绿 */
    private static final int C_RED = 0xFFFF0D0D;
    private static final int C_ORANGE = 0xFFFF7E0D;
    private static final int C_YELLOW = 0xFFFFFB0D;
    private static final int C_GREEN = 0xFF0DFF4D;
    private static final int C_BRIGHT_GREEN = 0xFF00FF00;

    /** v5.0.48：标记/描边改成助手 MBE 的墨色，白圈垫底像贴纸 */
    private static final int INK = 0xFF2B2621;
    private static final int MAP_BG = 0xFF717372;
    private static final int MAP_GRID = 0xFF7D7F7E;

    private final TileCache tiles;
    private final List<double[]> track = new ArrayList<>();   // [lat, lon, p(缺口), s(速度 m/s)]
    private final List<double[]> cps = new ArrayList<>();     // [lat, lon, index]
    private String statusText = "";
    private double centerLat = 0.0d;
    private double centerLon = 0.0d;
    private double zoom = 16.0d;
    private boolean pendingFit = false;
    private boolean hasData = false;

    private final Paint pTile = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint pGrid = new Paint();
    private final Paint pTrackInk = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pSeg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pGap = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pWhiteRim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pFloatStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pMarkFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pMarkRing = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pMarkTxt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pTagTxt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pFloatFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pFloatIcon = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pFloatTxt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pBubbleFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pBubbleTxt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pHint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pLogoText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pCheck = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final DashPathEffect gapDash = new DashPathEffect(new float[]{dp(5.0f), dp(5.0f)}, 0f);
    private Bitmap logoIcon;

    private final float[] btnX = new float[3];
    private final float[] btnY = new float[3];
    private float btnR;

    private float lastX;
    private float lastY;
    private float downX;
    private float downY;
    private boolean dragging;
    private boolean pinching;
    private float pinchStartDist;
    private double pinchStartZoom;
    private double pinchFocusLat;
    private double pinchFocusLon;

    public TrackMapView(Context context) {
        super(context);
        tiles = new TileCache(context);

        // 底图压暗成官方参考图那种灰底（去色 88% + 亮度压到 ~44%）
        ColorMatrix cm = new ColorMatrix();
        cm.setSaturation(0.12f);
        ColorMatrix dim = new ColorMatrix(new float[]{
                0.44f, 0f, 0f, 0f, 11f,
                0f, 0.44f, 0f, 0f, 11f,
                0f, 0f, 0.44f, 0f, 11f,
                0f, 0f, 0f, 1f, 0f
        });
        cm.postConcat(dim);
        pTile.setColorFilter(new ColorMatrixColorFilter(cm));

        pGrid.setColor(MAP_GRID);
        pGrid.setStyle(Paint.Style.FILL);

        // MBE：轨迹先铺一层墨色粗描边，再叠彩色渐变内芯
        pTrackInk.setStyle(Paint.Style.STROKE);
        pTrackInk.setColor(INK);
        pTrackInk.setStrokeWidth(dp(6.4f));
        pTrackInk.setStrokeCap(Paint.Cap.ROUND);
        pTrackInk.setStrokeJoin(Paint.Join.ROUND);

        pSeg.setStyle(Paint.Style.STROKE);
        pSeg.setStrokeCap(Paint.Cap.ROUND);
        pSeg.setStrokeJoin(Paint.Join.ROUND);

        pGap.setStyle(Paint.Style.STROKE);
        pGap.setColor(0xFFCFC6B8);
        pGap.setStrokeWidth(dp(3.6f));
        pGap.setStrokeCap(Paint.Cap.BUTT);
        pGap.setPathEffect(gapDash);

        pWhiteRim.setStyle(Paint.Style.FILL);
        pWhiteRim.setColor(0xFFFFFBF3);

        pMarkFill.setStyle(Paint.Style.FILL);
        pMarkFill.setColor(INK);
        pMarkRing.setStyle(Paint.Style.STROKE);
        pMarkRing.setColor(0x33FFFBF3);
        pMarkRing.setStrokeWidth(dp(1.0f));
        pMarkTxt.setColor(Color.WHITE);
        pMarkTxt.setTypeface(Typeface.DEFAULT_BOLD);
        pMarkTxt.setTextAlign(Paint.Align.CENTER);
        pTagTxt.setColor(Color.WHITE);
        pTagTxt.setTypeface(Typeface.DEFAULT_BOLD);
        pTagTxt.setTextAlign(Paint.Align.CENTER);

        pFloatFill.setStyle(Paint.Style.FILL);
        pFloatFill.setColor(Color.WHITE);
        pFloatFill.setShadowLayer(dp(3.0f), 0f, dp(1.2f), 0x40000000);
        pFloatStroke.setStyle(Paint.Style.STROKE);
        pFloatStroke.setColor(INK);
        pFloatStroke.setStrokeWidth(dp(1.8f));
        pFloatIcon.setStyle(Paint.Style.STROKE);
        pFloatIcon.setColor(INK);
        pFloatIcon.setStrokeWidth(dp(1.7f));
        pFloatIcon.setStrokeCap(Paint.Cap.ROUND);
        pFloatIcon.setStrokeJoin(Paint.Join.ROUND);
        pFloatTxt.setColor(INK);
        pFloatTxt.setTypeface(Typeface.DEFAULT_BOLD);
        pFloatTxt.setTextAlign(Paint.Align.CENTER);

        pBubbleFill.setStyle(Paint.Style.FILL);
        pBubbleFill.setColor(Color.WHITE);
        pBubbleFill.setShadowLayer(dp(3.0f), 0f, dp(1.2f), 0x3A000000);
        pBubbleTxt.setColor(INK);
        pBubbleTxt.setTypeface(Typeface.DEFAULT_BOLD);
        pBubbleTxt.setTextAlign(Paint.Align.LEFT);

        pHint.setColor(0xFFF6EEDD);
        pHint.setTextAlign(Paint.Align.CENTER);
        pHint.setTypeface(Typeface.DEFAULT_BOLD);

        pLogoText.setColor(0xFFEADFCB);
        pLogoText.setTextAlign(Paint.Align.LEFT);

        pCheck.setStyle(Paint.Style.STROKE);
        pCheck.setColor(Color.WHITE);
        pCheck.setStrokeWidth(dp(1.5f));
        pCheck.setStrokeCap(Paint.Cap.ROUND);
        pCheck.setStrokeJoin(Paint.Join.ROUND);

        try {
            byte[] raw = Base64.decode(MapShot.AMAP_ICON_B64, Base64.DEFAULT);
            logoIcon = BitmapFactory.decodeByteArray(raw, 0, raw.length);
        } catch (Throwable ignore) {
        }
        setLayerType(1, null);
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    private float sp(float v) {
        return v * getResources().getDisplayMetrics().scaledDensity;
    }

    /** 官方 utils.b.o() + F()：速度 m/s → 配速(分钟/公里) → 色板 */
    static int trackColor(double speed) {
        double pace;
        if (speed <= 0.0d) {
            pace = 0.0d;
        } else {
            pace = Math.abs((1000.0d / speed) / 60.0d);
        }
        if (pace == 0.0d) {
            return C_BRIGHT_GREEN;
        }
        if (pace < 3.0d) {
            return C_RED;
        }
        if (pace < 6.0d) {
            return C_ORANGE;
        }
        if (pace < 9.0d) {
            return C_YELLOW;
        }
        return C_GREEN;
    }

    /**
     * @param tr          轨迹点：{lat, lon, p, speed(m/s)}（兼容旧的 {lat, lon, p}）
     * @param checkpoints 打卡点：{lat, lon, point_index}
     * @param status      地图右下气泡文字（record_failed_reason，如「自动确认有效」）
     */
    public void setData(List<double[]> tr, List<double[]> checkpoints, String status) {
        track.clear();
        if (tr != null) {
            for (double[] q : tr) {
                if (q == null || q.length < 2) {
                    continue;
                }
                track.add(new double[]{q[0], q[1], q.length > 2 ? q[2] : 0.0d, q.length > 3 ? q[3] : 0.0d});
            }
        }
        cps.clear();
        if (checkpoints != null) {
            cps.addAll(checkpoints);
        }
        statusText = status == null ? "" : status;
        hasData = !track.isEmpty() || !cps.isEmpty();
        pendingFit = true;
        fit();
    }

    public void fit() {
        if (getWidth() <= 0 || getHeight() <= 0) {
            pendingFit = true;
            return;
        }
        if (track.isEmpty() && cps.isEmpty()) {
            invalidate();
            return;
        }
        double minLat = 90.0d;
        double maxLat = -90.0d;
        double minLon = 180.0d;
        double maxLon = -180.0d;
        for (double[] q : track) {
            minLat = Math.min(minLat, q[0]);
            maxLat = Math.max(maxLat, q[0]);
            minLon = Math.min(minLon, q[1]);
            maxLon = Math.max(maxLon, q[1]);
        }
        for (double[] q : cps) {
            minLat = Math.min(minLat, q[0]);
            maxLat = Math.max(maxLat, q[0]);
            minLon = Math.min(minLon, q[1]);
            maxLon = Math.max(maxLon, q[1]);
        }
        centerLat = (minLat + maxLat) * 0.5d;
        centerLon = (minLon + maxLon) * 0.5d;
        // 官方整条轨迹偏上一点，给右下按钮/左下 logo 留出空间
        int w = getWidth();
        int h = getHeight();
        double z = MAX_Z;
        while (z >= MIN_Z) {
            double wx = worldX(maxLon, z) - worldX(minLon, z);
            double wy = worldY(minLat, z) - worldY(maxLat, z);
            if (wx <= w * 0.80d && wy <= h * 0.62d) {
                break;
            }
            z -= 0.1d;
        }
        zoom = Math.max(MIN_Z, z);
        pendingFit = false;
        invalidate();
    }

    private static double sc(double z) {
        return Math.pow(2.0d, z) * 256.0d;
    }

    private static double worldX(double lon, double z) {
        return ((lon + 180.0d) / 360.0d) * sc(z);
    }

    private static double worldY(double lat, double z) {
        double sin = Math.sin(Math.toRadians(lat));
        return (0.5d - (Math.log((sin + 1.0d) / (1.0d - sin)) / 12.566370614359172d)) * sc(z);
    }

    private static double lonOf(double wx, double z) {
        return ((wx / sc(z)) * 360.0d) - 180.0d;
    }

    private static double latOf(double wy, double z) {
        return Math.toDegrees(Math.atan(Math.sinh(3.141592653589793d - ((wy * 6.283185307179586d) / sc(z)))));
    }

    private float sx(double lon, double ox) {
        return (float) (worldX(lon, zoom) - ox);
    }

    private float sy(double lat, double oy) {
        return (float) (worldY(lat, zoom) - oy);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (pendingFit) {
            post(new Runnable() {
                @Override
                public void run() {
                    fit();
                }
            });
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        canvas.drawColor(MAP_BG);
        if (!hasData) {
            pHint.setTextSize(sp(12.5f));
            canvas.drawText("暂无轨迹数据", w / 2.0f, h / 2.0f + sp(4.0f), pHint);
            return;
        }
        double ox = worldX(centerLon, zoom) - (w / 2.0d);
        double oy = worldY(centerLat, zoom) - (h / 2.0d);
        int zInt = (int) Math.floor(zoom);
        double zFrac = Math.pow(2.0d, zoom - zInt);
        double tilePx = zFrac * TileCache.TILE;
        int tileN = 1 << zInt;
        double wx0 = worldX(lonOf(ox, zoom), zInt);
        double wy0 = worldY(latOf(oy, zoom), zInt);
        int tx0 = (int) Math.floor(wx0 / TileCache.TILE);
        int ty0 = (int) Math.floor(wy0 / TileCache.TILE);
        int tx1 = (int) Math.floor((wx0 + (w / zFrac)) / TileCache.TILE);
        int ty1 = (int) Math.floor((wy0 + (h / zFrac)) / TileCache.TILE);
        for (int ty = ty0; ty <= ty1; ty++) {
            for (int tx = tx0; tx <= tx1; tx++) {
                float left = (float) (((tx * TileCache.TILE) * zFrac) - ox);
                float top = (float) (((ty * TileCache.TILE) * zFrac) - oy);
                if (tx < 0 || ty < 0 || tx >= tileN || ty >= tileN) {
                    continue;
                }
                Bitmap bmp = tiles.peek(zInt, tx, ty);
                if (bmp != null) {
                    canvas.drawBitmap(bmp, new Rect(0, 0, bmp.getWidth(), bmp.getHeight()),
                            new RectF(left, top, (float) (left + tilePx), (float) (top + tilePx)), pTile);
                } else {
                    canvas.drawRect(left, top, (float) (left + tilePx), (float) (top + tilePx), pGrid);
                    final int fz = zInt;
                    final int fx = tx;
                    final int fy = ty;
                    tiles.request(fz, fx, fy, new Runnable() {
                        @Override
                        public void run() {
                            invalidate();
                        }
                    });
                }
            }
        }

        drawTrack(canvas, ox, oy);
        drawEnd(canvas, ox, oy);
        drawCheckpoints(canvas, ox, oy);
        drawStartTag(canvas, ox, oy);
        drawFloatingUi(canvas, w, h);
        drawAmapLogo(canvas, h);
    }

    private void drawTrack(Canvas canvas, double ox, double oy) {
        int n = track.size();
        if (n < 2) {
            return;
        }
        int w = getWidth();
        int h = getHeight();
        float width = dp(3.8f);
        pSeg.setStrokeWidth(width);
        // 第一遍：墨色粗描边（只描连续段，缺口留给虚线）
        for (int i = 1; i < n; i++) {
            double[] a = track.get(i - 1);
            double[] b = track.get(i);
            if (a[2] > 0.5d) {
                continue;
            }
            float x1 = sx(a[1], ox);
            float y1 = sy(a[0], oy);
            float x2 = sx(b[1], ox);
            float y2 = sy(b[0], oy);
            if (Math.abs(x1 - x2) < 0.01f && Math.abs(y1 - y2) < 0.01f) {
                continue;
            }
            if ((x1 < -80 && x2 < -80) || (y1 < -80 && y2 < -80)
                    || (x1 > w + 80 && x2 > w + 80) || (y1 > h + 80 && y2 > h + 80)) {
                continue;
            }
            canvas.drawLine(x1, y1, x2, y2, pTrackInk);
        }
        // 第二遍：按配速渐变着色内芯 + 缺口虚线
        for (int i = 1; i < n; i++) {
            double[] a = track.get(i - 1);
            double[] b = track.get(i);
            float x1 = sx(a[1], ox);
            float y1 = sy(a[0], oy);
            float x2 = sx(b[1], ox);
            float y2 = sy(b[0], oy);
            if (Math.abs(x1 - x2) < 0.01f && Math.abs(y1 - y2) < 0.01f) {
                continue;
            }
            if ((x1 < -80 && x2 < -80) || (y1 < -80 && y2 < -80)
                    || (x1 > w + 80 && x2 > w + 80) || (y1 > h + 80 && y2 > h + 80)) {
                continue;
            }
            if (a[2] > 0.5d) {
                canvas.drawLine(x1, y1, x2, y2, pGap);
            } else {
                int c1 = trackColor(a[3]);
                int c2 = trackColor(b[3]);
                if (c1 == c2) {
                    pSeg.setShader(null);
                    pSeg.setColor(c1);
                } else {
                    pSeg.setShader(new LinearGradient(x1, y1, x2, y2, c1, c2, Shader.TileMode.CLAMP));
                }
                canvas.drawLine(x1, y1, x2, y2, pSeg);
            }
        }
        pSeg.setShader(null);
    }

    private void drawCheckpoints(Canvas canvas, double ox, double oy) {
        int w = getWidth();
        int h = getHeight();
        float r = dp(8.4f);
        pMarkTxt.setTextSize(sp(9.2f));
        for (double[] q : cps) {
            float x = sx(q[1], ox);
            float y = sy(q[0], oy);
            if (x < -40 || y < -40 || x > w + 40 || y > h + 40) {
                continue;
            }
            canvas.drawCircle(x, y, r + dp(1.7f), pWhiteRim);
            canvas.drawCircle(x, y, r, pMarkFill);
            canvas.drawCircle(x, y, r, pMarkRing);
            String s = q.length > 2 && q[2] > 0 ? String.valueOf((int) q[2]) : "·";
            canvas.drawText(s, x, y - ((pMarkTxt.descent() + pMarkTxt.ascent()) / 2.0f), pMarkTxt);
        }
    }

    /** 终点：深色圆标 + 白圈垫底（官方 end 标记） */
    private void drawEnd(Canvas canvas, double ox, double oy) {
        if (track.size() < 2) {
            return;
        }
        int w = getWidth();
        int h = getHeight();
        float r = dp(8.8f);
        pMarkTxt.setTextSize(sp(8.8f));
        double[] e = track.get(track.size() - 1);
        float ex = sx(e[1], ox);
        float ey = sy(e[0], oy);
        if (ex > -40 && ey > -40 && ex < w + 40 && ey < h + 40) {
            canvas.drawCircle(ex, ey, r + dp(1.7f), pWhiteRim);
            canvas.drawCircle(ex, ey, r, pMarkFill);
            canvas.drawText("终", ex, ey - ((pMarkTxt.descent() + pMarkTxt.ascent()) / 2.0f), pMarkTxt);
        }
    }

    /**
     * 起点：只画「始」小标签（官方 start 标记不是圆标）。
     * 标签右下角压在起点坐标上——官方截图里它就是盖在起点旁那个打卡圆标(2)的左上角。
     * 所以画在打卡点之后。
     */
    private void drawStartTag(Canvas canvas, double ox, double oy) {
        if (track.isEmpty()) {
            return;
        }
        int w = getWidth();
        int h = getHeight();
        double[] s0 = track.get(0);
        float sx0 = sx(s0[1], ox);
        float sy0 = sy(s0[0], oy);
        if (sx0 < -40 || sy0 < -40 || sx0 > w + 40 || sy0 > h + 40) {
            return;
        }
        float tw = dp(15.5f);
        float th = dp(11.5f);
        float tl = sx0 - tw;
        float tt = sy0 - th;
        RectF tagRect = new RectF(tl, tt, tl + tw, tt + th);
        canvas.drawRoundRect(new RectF(tl - dp(1.7f), tt - dp(1.7f), tl + tw + dp(1.7f), tt + th + dp(1.7f)),
                dp(4.0f), dp(4.0f), pWhiteRim);
        canvas.drawRoundRect(tagRect, dp(2.5f), dp(2.5f), pMarkFill);
        pTagTxt.setTextSize(sp(7.5f));
        canvas.drawText("始", tagRect.centerX(), tagRect.centerY() - ((pTagTxt.descent() + pTagTxt.ascent()) / 2.0f), pTagTxt);
    }

    /** 右侧三个白色圆按钮 + 气泡 + 左下 logo + 版权（官方轨迹页的浮动 UI） */
    private void drawFloatingUi(Canvas canvas, int w, int h) {
        btnR = dp(16.5f);
        float right = w - dp(14.0f);
        float spacing = btnR * 2.0f + dp(12.0f);
        float bottomY = h - dp(16.0f) - btnR;
        float cx = right - btnR;
        for (int k = 0; k < 3; k++) {
            btnX[k] = cx;
            btnY[k] = bottomY - (2 - k) * spacing;
            canvas.drawCircle(btnX[k], btnY[k], btnR, pFloatFill);
            canvas.drawCircle(btnX[k], btnY[k], btnR, pFloatStroke);
        }

        // 1) 人形（定位/回到整条）
        {
            float x = btnX[0];
            float y = btnY[0];
            pFloatIcon.setStyle(Paint.Style.STROKE);
            canvas.drawCircle(x, y - dp(3.6f), dp(3.1f), pFloatIcon);
            RectF body = new RectF(x - dp(6.2f), y + dp(0.2f), x + dp(6.2f), y + dp(12.4f));
            canvas.drawArc(body, 200f, 140f, false, pFloatIcon);
        }
        // 2) 奖牌 / 计时（记录数据）
        {
            float x = btnX[1];
            float y = btnY[1];
            pFloatIcon.setStyle(Paint.Style.STROKE);
            canvas.drawCircle(x, y + dp(1.6f), dp(5.2f), pFloatIcon);
            canvas.drawLine(x - dp(3.2f), y - dp(1.0f), x - dp(5.6f), y - dp(8.2f), pFloatIcon);
            canvas.drawLine(x + dp(3.2f), y - dp(1.0f), x + dp(5.6f), y - dp(8.2f), pFloatIcon);
            pFloatIcon.setStyle(Paint.Style.FILL);
            canvas.drawCircle(x, y + dp(1.6f), dp(1.4f), pFloatIcon);
        }
        // 3) A✓（核验通过）
        {
            float x = btnX[2];
            float y = btnY[2];
            pFloatIcon.setStyle(Paint.Style.STROKE);
            RectF box = new RectF(x - dp(6.6f), y - dp(7.4f), x + dp(5.4f), y + dp(6.6f));
            canvas.drawRoundRect(box, dp(1.8f), dp(1.8f), pFloatIcon);
            pFloatTxt.setTextSize(sp(9.5f));
            canvas.drawText("A", box.centerX(), box.centerY() - ((pFloatTxt.descent() + pFloatTxt.ascent()) / 2.0f), pFloatTxt);
            // 绿勾小圆
            float gx = x + dp(6.2f);
            float gy = y + dp(6.0f);
            Paint white = new Paint(Paint.ANTI_ALIAS_FLAG);
            white.setColor(Color.WHITE);
            canvas.drawCircle(gx, gy, dp(5.2f), white);
            Paint green = new Paint(Paint.ANTI_ALIAS_FLAG);
            green.setColor(Mbe.TEAL);
            canvas.drawCircle(gx, gy, dp(4.0f), green);
            Path tick = new Path();
            tick.moveTo(gx - dp(1.9f), gy + dp(0.1f));
            tick.lineTo(gx - dp(0.5f), gy + dp(1.6f));
            tick.lineTo(gx + dp(2.1f), gy - dp(1.4f));
            canvas.drawPath(tick, pCheck);
        }

        // 气泡：record_failed_reason（如「自动确认有效」）
        if (statusText != null && statusText.length() > 0) {
            pBubbleTxt.setTextSize(sp(12.0f));
            float tw = pBubbleTxt.measureText(statusText);
            float bw = tw + dp(20.0f);
            float bh = dp(29.0f);
            float br = btnX[2] - btnR - dp(10.0f);
            float bl = br - bw;
            float bt = btnY[2] - bh / 2.0f;
            RectF brf = new RectF(bl, bt, br, bt + bh);
            canvas.drawRoundRect(brf, dp(7.0f), dp(7.0f), pBubbleFill);
            canvas.drawRoundRect(brf, dp(7.0f), dp(7.0f), pFloatStroke);
            Paint.FontMetrics fm = pBubbleTxt.getFontMetrics();
            float baseline = btnY[2] - (fm.ascent + fm.descent) / 2.0f;
            canvas.drawText(statusText, bl + dp(10.0f), baseline, pBubbleTxt);
        }
    }

    private void drawAmapLogo(Canvas canvas, int h) {
        float side = dp(17.0f);
        float x0 = dp(12.0f);
        float yb = h - dp(12.0f);
        if (logoIcon != null) {
            Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            canvas.drawBitmap(logoIcon, null, new RectF(x0, yb - side, x0 + side, yb), bp);
        }
        pLogoText.setTextSize(sp(11.0f));
        canvas.drawText("高德地图", x0 + side + dp(3.0f), yb - dp(2.0f), pLogoText);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            lastX = e.getX();
            lastY = e.getY();
            downX = lastX;
            downY = lastY;
            dragging = false;
            pinching = false;
            if (getParent() != null) {
                getParent().requestDisallowInterceptTouchEvent(true);
            }
            return true;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            if (getParent() != null) {
                getParent().requestDisallowInterceptTouchEvent(false);
            }
            if (action == MotionEvent.ACTION_UP && !dragging && !pinching) {
                for (int k = 0; k < 3; k++) {
                    if (btnR > 0f && Math.hypot(e.getX() - btnX[k], e.getY() - btnY[k]) <= btnR * 1.5f) {
                        fit();
                        break;
                    }
                }
            }
            performClick();
            return true;
        }
        if (action == MotionEvent.ACTION_POINTER_DOWN && e.getPointerCount() >= 2) {
            pinching = true;
            dragging = false;
            pinchStartDist = (float) Math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1));
            pinchStartZoom = zoom;
            float mx = (e.getX(0) + e.getX(1)) * 0.5f;
            float my = (e.getY(0) + e.getY(1)) * 0.5f;
            pinchFocusLon = lonOf(worldX(centerLon, zoom) + (mx - getWidth() / 2.0d), zoom);
            pinchFocusLat = latOf(worldY(centerLat, zoom) + (my - getHeight() / 2.0d), zoom);
            return true;
        }
        if (action == MotionEvent.ACTION_POINTER_UP) {
            pinching = false;
            return true;
        }
        if (action == MotionEvent.ACTION_MOVE) {
            if (pinching && e.getPointerCount() >= 2) {
                float d = (float) Math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1));
                if (pinchStartDist > 10f) {
                    zoom = Math.max(MIN_Z, Math.min(MAX_Z, pinchStartZoom + (Math.log(d / pinchStartDist) / Math.log(2.0d))));
                    float mx = (e.getX(0) + e.getX(1)) * 0.5f;
                    float my = (e.getY(0) + e.getY(1)) * 0.5f;
                    centerLon = lonOf(worldX(pinchFocusLon, zoom) - (mx - getWidth() / 2.0d), zoom);
                    centerLat = latOf(worldY(pinchFocusLat, zoom) - (my - getHeight() / 2.0d), zoom);
                    invalidate();
                }
                return true;
            }
            float dx = e.getX() - lastX;
            float dy = e.getY() - lastY;
            if (Math.abs(e.getX() - downX) > dp(4f) || Math.abs(e.getY() - downY) > dp(4f)) {
                dragging = true;
            }
            if (dragging) {
                centerLon = lonOf(worldX(centerLon, zoom) - dx, zoom);
                centerLat = latOf(worldY(centerLat, zoom) - dy, zoom);
                lastX = e.getX();
                lastY = e.getY();
                invalidate();
            }
            return true;
        }
        return super.onTouchEvent(e);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    public String brief() {
        return String.format(Locale.US, "pts=%d cps=%d z=%.1f", track.size(), cps.size(), zoom);
    }
}
