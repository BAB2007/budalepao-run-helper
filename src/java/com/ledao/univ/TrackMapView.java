package com.ledao.univ;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * ★ v5.0.47：跑步记录详情地图（步道乐跑本体那种「轨迹 + 打卡点」的展示）。
 *
 * 只读展示：高德瓦片（复用 {@link TileCache}）+ MBE 风格粗描边轨迹 + 起终/打卡点标记。
 * 支持单指拖动、两指缩放；画面不进任何上传链路。
 */
public final class TrackMapView extends View {

    private static final double MIN_Z = 12.0d;
    private static final double MAX_Z = 19.0d;

    private final TileCache tiles;
    private final List<double[]> track = new ArrayList<>();   // [lat, lon, p]
    private final List<double[]> cps = new ArrayList<>();     // [lat, lon, index]
    private double centerLat = 0.0d;
    private double centerLon = 0.0d;
    private double zoom = 16.0d;
    private boolean pendingFit = false;
    private boolean hasData = false;

    private final Paint pTile = new Paint(2);
    private final Paint pGrid = new Paint();
    private final Paint pInk = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pTeal = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pGap = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pCpFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pCpRing = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pCpTxt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pPinInk = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pPinFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pPinTxt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pHint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pWhite = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final DashPathEffect gapDash = new DashPathEffect(new float[]{dp(4.5f), dp(4.5f)}, 0f);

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
        pGrid.setColor(0xFFEDE5D1);
        pGrid.setStrokeWidth(1f);
        pInk.setStyle(Paint.Style.STROKE);
        pInk.setColor(Mbe.INK);
        pInk.setStrokeCap(Paint.Cap.ROUND);
        pInk.setStrokeJoin(Paint.Join.ROUND);
        pTeal.setStyle(Paint.Style.STROKE);
        pTeal.setColor(Mbe.TEAL);
        pTeal.setStrokeCap(Paint.Cap.ROUND);
        pTeal.setStrokeJoin(Paint.Join.ROUND);
        pGap.setStyle(Paint.Style.STROKE);
        pGap.setColor(0xFF9C9280);
        pGap.setStrokeCap(Paint.Cap.ROUND);
        pGap.setPathEffect(gapDash);
        pCpFill.setStyle(Paint.Style.FILL);
        pCpFill.setColor(Mbe.ORANGE);
        pCpRing.setStyle(Paint.Style.STROKE);
        pCpRing.setColor(Mbe.INK);
        pCpRing.setStrokeWidth(dp(1.8f));
        pCpTxt.setColor(Color.WHITE);
        pCpTxt.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        pCpTxt.setTextAlign(Paint.Align.CENTER);
        pCpTxt.setTextSize(sp(8.5f));
        pPinInk.setStyle(Paint.Style.STROKE);
        pPinInk.setColor(Mbe.INK);
        pPinInk.setStrokeWidth(dp(2.2f));
        pPinFill.setStyle(Paint.Style.FILL);
        pPinTxt.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        pPinTxt.setTextAlign(Paint.Align.CENTER);
        pPinTxt.setTextSize(sp(10.0f));
        pWhite.setStyle(Paint.Style.FILL);
        pWhite.setColor(Color.WHITE);
        pHint.setColor(Mbe.INK2);
        pHint.setTextAlign(Paint.Align.CENTER);
        pHint.setTextSize(sp(12.0f));
        setLayerType(1, null);
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    private float sp(float v) {
        return v * getResources().getDisplayMetrics().scaledDensity;
    }

    public void setData(List<double[]> tr, List<double[]> checkpoints) {
        track.clear();
        if (tr != null) {
            track.addAll(tr);
        }
        cps.clear();
        if (checkpoints != null) {
            cps.addAll(checkpoints);
        }
        hasData = !track.isEmpty() || !cps.isEmpty();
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
        int w = getWidth();
        int h = getHeight();
        double z = MAX_Z;
        while (z >= MIN_Z) {
            double wx = worldX(maxLon, z) - worldX(minLon, z);
            double wy = worldY(minLat, z) - worldY(maxLat, z);
            if (wx <= w * 0.80d && wy <= h * 0.70d) {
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
        canvas.drawColor(0xFFF4EFE1);
        if (!hasData) {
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

        // 轨迹：先整条粗黑描边，再整条青绿内芯（避免逐段画被下一段的黑边盖成「糖葫芦」）
        Path line = new Path();
        boolean started = false;
        for (int i = 1; i < track.size(); i++) {
            double[] a = track.get(i - 1);
            double[] b = track.get(i);
            float x1 = sx(a[1], ox);
            float y1 = sy(a[0], oy);
            float x2 = sx(b[1], ox);
            float y2 = sy(b[0], oy);
            if (x1 < -80 && x2 < -80 || y1 < -80 && y2 < -80 || x1 > w + 80 && x2 > w + 80 || y1 > h + 80 && y2 > h + 80) {
                started = false;
                continue;
            }
            boolean gap = a.length > 2 && a[2] > 0.5d;
            if (gap) {
                started = false;
                pGap.setStrokeWidth(dp(2.4f));
                canvas.drawLine(x1, y1, x2, y2, pGap);
            } else {
                if (!started) {
                    line.moveTo(x1, y1);
                    started = true;
                }
                line.lineTo(x2, y2);
            }
        }
        pInk.setStrokeWidth(dp(7.5f));
        canvas.drawPath(line, pInk);
        pTeal.setStrokeWidth(dp(3.8f));
        canvas.drawPath(line, pTeal);

        // 打卡点（画在轨迹上面，避免被轨迹盖住）
        for (double[] q : cps) {
            float x = sx(q[1], ox);
            float y = sy(q[0], oy);
            if (x < -40 || y < -40 || x > w + 40 || y > h + 40) {
                continue;
            }
            canvas.drawCircle(x, y, dp(9.5f), pCpFill);
            canvas.drawCircle(x, y, dp(9.5f), pCpRing);
            String s = q.length > 2 && q[2] > 0 ? String.valueOf(((int) q[2]) % 100) : "·";
            canvas.drawText(s, x, y + sp(3.2f), pCpTxt);
        }

        // 起 / 终
        if (!track.isEmpty()) {
            double[] s0 = track.get(0);
            double[] s1 = track.get(track.size() - 1);
            drawPin(canvas, sx(s0[1], ox), sy(s0[0], oy), "起", Mbe.TEAL);
            if (track.size() > 1) {
                drawPin(canvas, sx(s1[1], ox), sy(s1[0], oy), "终", Mbe.ORANGE);
            }
        }
    }

    private void drawPin(Canvas canvas, float x, float y, String text, int color) {
        float r = dp(11.5f);
        pPinFill.setColor(color);
        canvas.drawCircle(x, y, r, pPinFill);
        canvas.drawCircle(x, y, r, pPinInk);
        pPinTxt.setColor(textColor(color));
        canvas.drawText(text, x, y + sp(3.6f), pPinTxt);
    }

    private static int textColor(int color) {
        return color == Mbe.ORANGE ? Mbe.INK : Color.WHITE;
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
