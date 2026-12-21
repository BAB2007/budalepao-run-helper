package com.ledao.univ;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/* loaded from: classes.dex */
public class CampusMapView extends View {
    private static final double MAX_Z = 19.0d;
    private static final double MIN_Z = 13.0d;
    private static final double TRACE_GAP_M = 25.0d;
    private Bitmap avatarBmp;
    /** 还没有本校跑区：整块地图只画一句提示，不拉任何一张瓦片 */
    private boolean blank = false;
    private String avatarLoadedFor;
    private String avatarSpec;
    private double centerLat;
    private double centerLon;
    private final List<double[]> cps;
    private double curLat;
    private double curLon;
    private long downT;
    private float downX;
    private float downY;
    private boolean dragging;
    private boolean editMode;
    private final DashPathEffect gapDash;
    private boolean hasCur;
    private final List<String> keyIds;
    private final List<double[]> keyPts;
    private float lastMarkerX;
    private float lastMarkerY;
    private float lastX;
    private float lastY;
    private Listener listener;
    private String markerSpec;
    private Bitmap maskBmp;
    private double maskDLat;
    private double maskDLon;
    private double maskLat0;
    private double maskLon0;
    private int[] netBreaks;
    private float[] netLL;
    private double netOx;
    private double netOy;
    private Path netPath;
    private double netZoom;
    private final Paint pCp;
    private final Paint pCpHalo;
    private final Paint pCpTxt;
    private final Paint pGrid;
    private final Paint pHint;
    private final Paint pKeyFill;
    private final Paint pKeyRing;
    private final Paint pKeyTxt;
    private final Paint pMark;
    private final Paint pMask;
    private final Paint pNet;
    private final Paint pRoute;
    private final Paint pRouteHalo;
    private final Paint pTile;
    private final Paint pTrace;
    private final Paint pTraceGap;
    private boolean pendingFit;
    private double pinchFocusLat;
    private double pinchFocusLon;
    private float pinchStartDist;
    private double pinchStartZoom;
    private boolean pinching;
    private final List<double[]> route;
    private boolean showMask;
    private boolean showNet;
    private final TileCache tiles;
    private final List<double[]> trace;
    private boolean userMoved;
    private double zoom;

    public interface Listener {
        void onMapTap(double d, double d2);

        void onMarkerClick(double d, double d2);
    }

    public CampusMapView(Context context) {
        super(context);
        this.pTile = new Paint(2);
        Paint paint = new Paint();
        this.pGrid = paint;
        Paint paint2 = new Paint(1);
        this.pRouteHalo = paint2;
        Paint paint3 = new Paint(1);
        this.pRoute = paint3;
        Paint paint4 = new Paint(1);
        this.pTrace = paint4;
        DashPathEffect dashPathEffect = new DashPathEffect(new float[]{sp(5.0f), sp(5.0f)}, 0.0f);
        this.gapDash = dashPathEffect;
        Paint paint5 = new Paint(1);
        this.pTraceGap = paint5;
        Paint paint6 = new Paint(1);
        this.pCp = paint6;
        Paint paint7 = new Paint(1);
        this.pCpTxt = paint7;
        Paint paint8 = new Paint(1);
        this.pCpHalo = paint8;
        this.pMark = new Paint(1);
        Paint paint9 = new Paint(1);
        this.pHint = paint9;
        this.centerLat = 0.0d;
        this.centerLon = 0.0d;
        this.zoom = 16.4d;
        this.cps = new ArrayList();
        this.route = new ArrayList();
        this.trace = new ArrayList();
        this.hasCur = false;
        this.markerSpec = "c:#2BB8A6";
        this.editMode = false;
        this.userMoved = false;
        this.lastMarkerX = -999.0f;
        this.lastMarkerY = -999.0f;
        this.keyPts = new ArrayList();
        this.keyIds = new ArrayList();
        this.pKeyRing = new Paint(1);
        this.pKeyFill = new Paint(1);
        this.pKeyTxt = new Paint(1);
        this.showNet = false;
        Paint paint10 = new Paint(1);
        this.pNet = paint10;
        this.netOx = Double.NaN;
        this.netOy = Double.NaN;
        this.netZoom = Double.NaN;
        this.maskLon0 = Double.NaN;
        this.showMask = true;
        this.pMask = new Paint(2);
        this.pendingFit = false;
        this.avatarSpec = "";
        this.avatarLoadedFor = null;
        this.tiles = new TileCache(context);
        paint.setColor(587202559);
        paint.setStrokeWidth(1.0f);
        paint2.setColor(-1);
        paint2.setStyle(Paint.Style.STROKE);
        paint2.setStrokeCap(Paint.Cap.ROUND);
        paint2.setStrokeJoin(Paint.Join.ROUND);
        paint3.setColor(0xFF2BB8A6);
        paint3.setStyle(Paint.Style.STROKE);
        paint3.setStrokeCap(Paint.Cap.ROUND);
        paint3.setStrokeJoin(Paint.Join.ROUND);
        paint4.setColor(-1086464);
        paint4.setStyle(Paint.Style.STROKE);
        paint4.setStrokeCap(Paint.Cap.ROUND);
        paint4.setStrokeJoin(Paint.Join.ROUND);
        paint5.setColor(-6381922);
        paint5.setStyle(Paint.Style.STROKE);
        paint5.setStrokeCap(Paint.Cap.ROUND);
        paint5.setPathEffect(dashPathEffect);
        paint6.setColor(-6641762);
        paint7.setColor(-12300214);
        paint7.setTextSize(sp(8.0f));
        paint7.setTextAlign(Paint.Align.CENTER);
        paint8.setColor(-1);
        paint9.setColor(-872415232);
        paint9.setTextSize(sp(10.0f));
        paint10.setColor(Color.parseColor("#13897C"));
        paint10.setAlpha(90);
        paint10.setStyle(Paint.Style.STROKE);
        paint10.setStrokeCap(Paint.Cap.ROUND);
        paint10.setStrokeJoin(Paint.Join.ROUND);
        setLayerType(1, null);
    }

    private Bitmap avatarBitmap() {
        String str = this.avatarSpec;
        if (str == null || str.length() == 0) {
            return null;
        }
        if (this.avatarBmp != null && this.avatarSpec.equals(this.avatarLoadedFor)) {
            return this.avatarBmp;
        }
        try {
            if (this.avatarSpec.startsWith("a:")) {
                String substring = this.avatarSpec.substring(2);
                if (substring.indexOf(47) < 0) {
                    substring = "avatars/" + substring;
                }
                InputStream open = getContext().getAssets().open(substring + ".png");
                this.avatarBmp = BitmapFactory.decodeStream(open);
                open.close();
            } else if (this.avatarSpec.startsWith("f:")) {
                this.avatarBmp = BitmapFactory.decodeFile(this.avatarSpec.substring(2));
            }
        } catch (Throwable unused) {
            this.avatarBmp = null;
        }
        this.avatarLoadedFor = this.avatarSpec;
        return this.avatarBmp;
    }

    private static float dist(MotionEvent motionEvent) {
        return (float) Math.hypot(motionEvent.getX(0) - motionEvent.getX(1), motionEvent.getY(0) - motionEvent.getY(1));
    }

    private float dp(float f) {
        return f * getResources().getDisplayMetrics().density;
    }

    private void drawMarker(Canvas canvas, float f, float f2) {
        int i;
        float dp = dp(13.0f);
        float f3 = f2 - (1.62f * dp);
        Bitmap avatarBitmap = avatarBitmap();
        int i2 = 0xFF2BB8A6;
        try {
            String str = this.markerSpec;
            if (str != null && str.startsWith("c:")) {
                i2 = Color.parseColor(this.markerSpec.substring(2));
            }
            i = i2;
        } catch (Throwable unused) {
            i = 0xFF2BB8A6;
        }
        this.pMark.setStyle(Paint.Style.FILL);
        this.pMark.setAntiAlias(true);
        this.pMark.setColor(855638016);
        float f4 = 0.62f * dp;
        canvas.drawOval(f - f4, f2 - dp(2.2f), f4 + f, f2 + dp(2.2f), this.pMark);
        Path path = new Path();
        path.addCircle(f, f3, dp, Path.Direction.CW);
        float f5 = dp * 0.8f;
        float f6 = f3 + (0.6f * dp);
        path.moveTo(f - f5, f6);
        float f7 = dp * 0.7f;
        float f8 = (1.3f * dp) + f3;
        float f9 = dp * 0.34f;
        float f10 = (1.78f * dp) + f3;
        path.cubicTo(f - f7, f8, f - f9, f10, f, f2);
        path.cubicTo(f + f9, f10, f + f7, f8, f + f5, f6);
        path.close();
        this.pMark.setStyle(Paint.Style.STROKE);
        this.pMark.setStrokeWidth(dp(3.2f));
        this.pMark.setColor(-1);
        canvas.drawPath(path, this.pMark);
        canvas.save();
        canvas.clipPath(path);
        if (avatarBitmap != null) {
            canvas.drawBitmap(avatarBitmap, (Rect) null, new RectF(f - dp, f3 - dp, f + dp, f3 + dp), this.pTile);
        } else {
            this.pMark.setStyle(Paint.Style.FILL);
            this.pMark.setColor(i);
            canvas.drawPath(path, this.pMark);
        }
        canvas.restore();
        this.pMark.setStyle(Paint.Style.STROKE);
        this.pMark.setStrokeWidth(dp(1.8f));
        this.pMark.setColor(i);
        canvas.drawCircle(f, f3, dp - dp(0.9f), this.pMark);
        if (avatarBitmap == null) {
            this.pMark.setStyle(Paint.Style.FILL);
            this.pMark.setColor(-1);
            canvas.drawCircle(f, f3 - (dp * 0.1f), dp(3.2f), this.pMark);
        }
    }

    private static double latOf(double d, double d2) {
        return Math.toDegrees(Math.atan(Math.sinh(3.141592653589793d - ((d * 6.283185307179586d) / sc(d2)))));
    }

    private static double latSpanOfOnePx(double d, double d2) {
        return Math.abs(latOf(worldY(d2, d) - 0.5d, d) - latOf(worldY(d2, d) + 0.5d, d));
    }

    private static double lonOf(double d, double d2) {
        return ((d / sc(d2)) * 360.0d) - 180.0d;
    }

    private static double metersPerPixel(double d, double d2) {
        return latSpanOfOnePx(d, d2) * 111132.0d;
    }

    private Path networkPath(double d, double d2) {
        if (this.netLL == null || this.netBreaks == null) {
            return null;
        }
        Path path = this.netPath;
        if (path != null && d == this.netOx && d2 == this.netOy && this.zoom == this.netZoom) {
            return path;
        }
        Path path2 = new Path();
        int i = 0;
        while (true) {
            int i2 = i + 1;
            int[] iArr = this.netBreaks;
            if (i2 >= iArr.length) {
                this.netPath = path2;
                this.netOx = d;
                this.netOy = d2;
                this.netZoom = this.zoom;
                return path2;
            }
            int i3 = iArr[i];
            int i4 = iArr[i2];
            if (i4 - i3 >= 2) {
                int i5 = i3 * 2;
                path2.moveTo(sx(this.netLL[i5 + 1], d), sy(this.netLL[i5], d2));
                while (true) {
                    i3++;
                    if (i3 < i4) {
                        int i6 = i3 * 2;
                        path2.lineTo(sx(this.netLL[i6 + 1], d), sy(this.netLL[i6], d2));
                    }
                }
            }
            i = i2;
        }
    }

    private static double sc(double d) {
        return Math.pow(2.0d, d) * 256.0d;
    }

    private float sp(float f) {
        return f * getResources().getDisplayMetrics().scaledDensity;
    }

    private float sx(double d, double d2) {
        return (float) (worldX(d, this.zoom) - d2);
    }

    private float sy(double d, double d2) {
        return (float) (worldY(d, this.zoom) - d2);
    }

    private static int traceColor(double d, double d2) {
        if (d < 0.0d) {
            return -1086464;
        }
        double max = Math.max(0.0d, Math.min(1.0d, d / Math.max(0.1d, d2)));
        int[] iArr = {-12730790, -3745477, -670440, -30165, -1556438};
        double d3 = max * 4;
        int floor = (int) Math.floor(d3);
        if (floor > 3) {
            floor = 3;
        }
        int i = iArr[floor];
        int i2 = iArr[floor + 1];
        double d4 = d3 - floor;
        int i3 = (i >> 16) & 255;
        int i4 = (i >> 8) & 255;
        return ((int) ((i & 255) + (((i2 & 255) - (i & 255)) * d4))) | (-16777216) | (((int) (i3 + ((((i2 >> 16) & 255) - i3) * d4))) << 16) | (((int) (i4 + ((((i2 >> 8) & 255) - i4) * d4))) << 8);
    }

    private static double worldX(double d, double d2) {
        return ((d + 180.0d) / 360.0d) * sc(d2);
    }

    private static double worldY(double d, double d2) {
        double sin = Math.sin(Math.toRadians(d));
        return (0.5d - (Math.log((sin + 1.0d) / (1.0d - sin)) / 12.566370614359172d)) * sc(d2);
    }

    public void animateTo(final double d, final double d2, final double d3) {
        final double d4 = this.centerLat;
        final double d5 = this.centerLon;
        final double d6 = this.zoom;
        final long currentTimeMillis = System.currentTimeMillis();
        final Handler handler = new Handler(Looper.getMainLooper());
        handler.post(new Runnable() { // from class: com.ledao.univ.CampusMapView.1
            @Override // java.lang.Runnable
            public void run() {
                float min = Math.min(1.0f, (System.currentTimeMillis() - currentTimeMillis) / 420.0f);
                CampusMapView campusMapView = CampusMapView.this;
                double d7 = d4;
                double d8 = min * min * (3.0f - (2.0f * min));
                campusMapView.centerLat = d7 + ((d - d7) * d8);
                CampusMapView campusMapView2 = CampusMapView.this;
                double d9 = d5;
                campusMapView2.centerLon = d9 + ((d2 - d9) * d8);
                CampusMapView campusMapView3 = CampusMapView.this;
                double d10 = d6;
                campusMapView3.zoom = d10 + ((d3 - d10) * d8);
                CampusMapView.this.userMoved = true;
                CampusMapView.this.invalidate();
                if (min < 1.0f) {
                    handler.postDelayed(this, 16L);
                }
            }
        });
    }

    public void clearTrace() {
        this.trace.clear();
        this.hasCur = false;
        this.userMoved = false;
        invalidate();
    }

    public void fitRoute() {
        char c;
        double d;
        if (getWidth() <= 0 || getHeight() <= 0) {
            this.pendingFit = true;
            return;
        }
        ArrayList<double[]> arrayList = new ArrayList();
        arrayList.addAll(this.cps);
        arrayList.addAll(this.route);
        if (arrayList.isEmpty()) {
            return;
        }
        double d2 = 90.0d;
        double d3 = -90.0d;
        double d4 = 180.0d;
        double d5 = -180.0d;
        for (double[] dArr : arrayList) {
            d2 = Math.min(d2, dArr[0]);
            d3 = Math.max(d3, dArr[0]);
            d4 = Math.min(d4, dArr[1]);
            d5 = Math.max(d5, dArr[1]);
        }
        this.centerLat = (d2 + d3) / 2.0d;
        this.centerLon = (d4 + d5) / 2.0d;
        int width = getWidth();
        int height = getHeight();
        double d6 = MAX_Z;
        while (true) {
            if (d6 < MIN_Z) {
                c = 0;
                d = 13.0d;
                break;
            }
            double worldX = worldX(d5, d6) - worldX(d4, d6);
            double worldY = worldY(d2, d6) - worldY(d3, d6);
            double d7 = d6;
            c = 0;
            if (worldX <= width * 0.78d && worldY <= height * 0.55d) {
                d = d7;
                break;
            }
            d6 = d7 - 0.1d;
        }
        this.zoom = d;
        this.userMoved = true;
        Locale locale = Locale.US;
        Integer valueOf = Integer.valueOf(arrayList.size());
        Double valueOf2 = Double.valueOf(d2);
        Double valueOf3 = Double.valueOf(d3);
        Double valueOf4 = Double.valueOf(d4);
        Double valueOf5 = Double.valueOf(d5);
        Double valueOf6 = Double.valueOf(this.centerLat);
        Double valueOf7 = Double.valueOf(this.centerLon);
        Double valueOf8 = Double.valueOf(this.zoom);
        Integer valueOf9 = Integer.valueOf(getWidth());
        Integer valueOf10 = Integer.valueOf(getHeight());
        Object[] objArr = new Object[10];
        objArr[c] = valueOf;
        objArr[1] = valueOf2;
        objArr[2] = valueOf3;
        objArr[3] = valueOf4;
        objArr[4] = valueOf5;
        objArr[5] = valueOf6;
        objArr[6] = valueOf7;
        objArr[7] = valueOf8;
        objArr[8] = valueOf9;
        objArr[9] = valueOf10;
        Log.i("LedaoTester", String.format(locale, "[map] fitRoute 点数=%d lat %.5f..%.5f lon %.5f..%.5f -> 中心 %.5f,%.5f z=%.2f 视口 %dx%d", objArr));
        invalidate();
    }

    public void focusOn(double d, double d2, double d3, boolean z) {
        this.centerLat = d;
        this.centerLon = d2;
        if (d3 > 0.0d) {
            this.zoom = Math.max(MIN_Z, Math.min(MAX_Z, d3));
        }
        this.userMoved = z;
        invalidate();
    }

    public double getCenterLat() {
        return this.centerLat;
    }

    public double getCenterLon() {
        return this.centerLon;
    }

    public double getCurLat() {
        return this.curLat;
    }

    public double getCurLon() {
        return this.curLon;
    }

    public double getZoom() {
        return this.zoom;
    }

    public boolean hasMask() {
        return this.maskBmp != null;
    }

    public boolean hasPosition() {
        return this.hasCur;
    }

    public boolean isEditMode() {
        return this.editMode;
    }

    public boolean isShowMask() {
        return this.showMask;
    }

    public boolean isShowNetwork() {
        return this.showNet;
    }

    @Override // android.view.View
    protected void onDraw(Canvas canvas) {
        double d;
        int i;
        Path networkPath;
        int i2;
        int i3;
        int i4;
        double d2;
        double d3;
        int i5;
        int i6;
        Canvas canvas2 = canvas;
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }
        if (this.blank) {
            canvas2.drawColor(Color.parseColor("#F7EFDD"));
            this.pHint.setTextAlign(Paint.Align.CENTER);
            canvas2.drawText("还没拿到这所学校的跑区", width / 2.0f, height / 2.0f - dp(8.0f), this.pHint);
            canvas2.drawText("点「提取令牌」取一次就行", width / 2.0f, height / 2.0f + dp(14.0f), this.pHint);
            return;
        }
        canvas2.drawColor(Color.parseColor("#F7EFDD"));
        double d4 = width;
        double worldX = worldX(this.centerLon, this.zoom) - (d4 / 2.0d);
        double d5 = height;
        double worldY = worldY(this.centerLat, this.zoom) - (d5 / 2.0d);
        int floor = (int) Math.floor(this.zoom);
        double d6 = floor;
        int i7 = width;
        double pow = Math.pow(2.0d, this.zoom - d6);
        double d7 = pow * 256.0d;
        int i8 = 1 << floor;
        double worldX2 = worldX(lonOf(worldX, this.zoom), d6);
        double worldY2 = worldY(latOf(worldY, this.zoom), d6);
        int floor2 = (int) Math.floor(worldX2 / 256.0d);
        double d8 = worldY;
        int floor3 = (int) Math.floor(worldY2 / 256.0d);
        int floor4 = (int) Math.floor((worldX2 + (d4 / pow)) / 256.0d);
        int floor5 = (int) Math.floor((worldY2 + (d5 / pow)) / 256.0d);
        int i9 = floor3;
        while (i9 <= floor5) {
            int i10 = floor2;
            while (i10 <= floor4) {
                if (i10 < 0 || i9 < 0 || i10 >= i8 || i9 >= i8) {
                    i2 = floor5;
                    i3 = i8;
                    i4 = i7;
                    d2 = worldX;
                    d3 = d8;
                    i5 = i9;
                    i6 = i10;
                } else {
                    Bitmap peek = this.tiles.peek(floor, i10, i9);
                    int i11 = i10;
                    float f = (float) (((i10 * TileCache.TILE) * pow) - worldX);
                    i2 = floor5;
                    int i12 = i9;
                    float f2 = (float) (((i9 * TileCache.TILE) * pow) - d8);
                    if (peek != null) {
                        i3 = i8;
                        i4 = i7;
                        d2 = worldX;
                        canvas2.drawBitmap(peek, new Rect(0, 0, peek.getWidth(), peek.getHeight()), new RectF(f, f2, (float) (f + d7), (float) (f2 + d7)), this.pTile);
                        i6 = i11;
                        i5 = i12;
                        d3 = d8;
                    } else {
                        i3 = i8;
                        i4 = i7;
                        d2 = worldX;
                        i6 = i11;
                        i5 = i12;
                        d3 = d8;
                        canvas2.drawRect(f, f2, (float) (f + d7), (float) (f2 + d7), this.pGrid);
                        this.tiles.request(floor, i6, i5, new Runnable() { // from class: com.ledao.univ.CampusMapView$$ExternalSyntheticLambda1
                            @Override // java.lang.Runnable
                            public final void run() {
                                CampusMapView.this.invalidate();
                            }
                        });
                    }
                }
                i10 = i6 + 1;
                i9 = i5;
                d8 = d3;
                floor5 = i2;
                i8 = i3;
                i7 = i4;
                worldX = d2;
            }
            i9++;
            i8 = i8;
            worldX = worldX;
        }
        int i13 = i7;
        double d9 = worldX;
        double d10 = d8;
        if (!this.showMask || this.maskBmp == null || this.zoom < 13.2d) {
            d = d9;
        } else {
            d = d9;
            float sx = sx(this.maskLon0, d);
            float sy = sy(this.maskLat0, d10);
            float sx2 = sx(this.maskLon0 + (this.maskDLon * this.maskBmp.getWidth()), d);
            float sy2 = sy(this.maskLat0 - (this.maskDLat * this.maskBmp.getHeight()), d10);
            if (sx2 > -8.0f && sy2 > -8.0f && sx < i13 + 8 && sy < height + 8) {
                canvas2.drawBitmap(this.maskBmp, new Rect(0, 0, this.maskBmp.getWidth(), this.maskBmp.getHeight()), new RectF(sx, sy, sx2, sy2), this.pMask);
            }
        }
        if (this.showNet && this.zoom >= 13.5d && (networkPath = networkPath(d, d10)) != null) {
            this.pNet.setStrokeWidth(dp(1.1f));
            canvas2.drawPath(networkPath, this.pNet);
        }
        if (this.route.size() >= 2) {
            this.pRouteHalo.setStrokeWidth(dp(7.0f));
            this.pRoute.setStrokeWidth(dp(3.2f));
            Path path = new Path();
            int i14 = 0;
            while (i14 < this.route.size()) {
                float sx3 = sx(this.route.get(i14)[1], d);
                int i15 = height;
                float sy3 = sy(this.route.get(i14)[0], d10);
                if (i14 == 0) {
                    path.moveTo(sx3, sy3);
                } else {
                    path.lineTo(sx3, sy3);
                }
                i14++;
                height = i15;
            }
            i = height;
            canvas2.drawPath(path, this.pRouteHalo);
            canvas2.drawPath(path, this.pRoute);
        } else {
            i = height;
        }
        if (this.trace.size() >= 2) {
            double max = TRACE_GAP_M / Math.max(1.0E-6d, metersPerPixel(this.zoom, this.centerLat));
            this.pTrace.setStrokeWidth(dp(3.0f));
            this.pTraceGap.setStrokeWidth(dp(2.4f));
            int i16 = 1;
            while (i16 < this.trace.size()) {
                double[] dArr = this.trace.get(i16 - 1);
                double[] dArr2 = this.trace.get(i16);
                float sx4 = sx(dArr[1], d);
                float sy4 = sy(dArr[0], d10);
                float sx5 = sx(dArr2[1], d);
                float sy5 = sy(dArr2[0], d10);
                int i17 = i;
                int i18 = i16;
                if (Math.hypot(sx5 - sx4, sy5 - sy4) > max) {
                    canvas2 = canvas;
                    canvas2.drawLine(sx4, sy4, sx5, sy5, this.pTraceGap);
                } else {
                    double d11 = dArr2.length > 2 ? dArr2[2] : -1.0d;
                    if (d11 >= 0.0d) {
                        this.pTrace.setColor(traceColor(d11, 4.6d));
                    }
                    canvas2 = canvas;
                    canvas2.drawLine(sx4, sy4, sx5, sy5, this.pTrace);
                }
                i16 = i18 + 1;
                i = i17;
            }
        }
        int i19 = i;
        this.pCpHalo.setStrokeWidth(dp(1.6f));
        this.pCpHalo.setStyle(Paint.Style.STROKE);
        for (double[] dArr3 : this.cps) {
            float sx6 = sx(dArr3[1], d);
            float sy6 = sy(dArr3[0], d10);
            if (sx6 >= -40.0f && sy6 >= -40.0f && sx6 <= i13 + 40 && sy6 <= i19 + 40) {
                canvas2.drawCircle(sx6, sy6, dp(4.5f), this.pCpHalo);
                canvas2.drawCircle(sx6, sy6, dp(3.2f), this.pCp);
            }
        }
        for (double[] dArr4 : this.cps) {
            float sx7 = sx(dArr4[1], d);
            float sy7 = sy(dArr4[0], d10);
            if (sx7 >= -40.0f && sy7 >= -40.0f && sx7 <= i13 + 40) {
                if (sy7 <= i19 + 40) {
                    double d12 = dArr4[2];
                    String valueOf = d12 > 0.0d ? String.valueOf(((int) d12) % 100) : "";
                    if (valueOf.length() > 0) {
                        canvas2.drawText(valueOf, sx7, sy7 - dp(7.0f), this.pCpTxt);
                    }
                }
            }
        }
        int i20 = 0;
        while (i20 < this.keyPts.size()) {
            double[] dArr5 = this.keyPts.get(i20);
            float sx8 = sx(dArr5[1], d);
            float sy8 = sy(dArr5[0], d10);
            if (sx8 >= -60.0f && sy8 >= -60.0f && sx8 <= i13 + 60 && sy8 <= i19 + 60) {
                int i21 = i20 == 0 ? -2937041 : -15374912;
                this.pKeyRing.setColor(1426063360);
                this.pKeyRing.setStyle(Paint.Style.STROKE);
                this.pKeyRing.setStrokeWidth(dp(2.5f));
                canvas2.drawCircle(sx8, sy8, dp(13.0f), this.pKeyRing);
                this.pKeyRing.setColor(-1);
                canvas2.drawCircle(sx8, sy8, dp(11.5f), this.pKeyRing);
                this.pKeyFill.setColor(i21);
                canvas2.drawCircle(sx8, sy8, dp(9.5f), this.pKeyFill);
                this.pKeyTxt.setColor(-1);
                this.pKeyTxt.setTextSize(sp(11.0f));
                canvas2.drawText(String.valueOf(i20 + 1), sx8, sy8 + sp(4.0f), this.pKeyTxt);
            }
            i20++;
        }
        if (this.hasCur) {
            float sx9 = sx(this.curLon, d);
            float sy9 = sy(this.curLat, d10);
            this.lastMarkerX = sx9;
            this.lastMarkerY = sy9;
            drawMarker(canvas2, sx9, sy9);
        } else {
            this.lastMarkerY = -999.0f;
            this.lastMarkerX = -999.0f;
        }
        if (this.editMode) {
            canvas2.drawText("编辑模式：点地图上的位置可把路线端点挪过去", dp(8.0f), i19 - dp(8.0f), this.pHint);
        }
    }

    @Override // android.view.View
    protected void onSizeChanged(int i, int i2, int i3, int i4) {
        super.onSizeChanged(i, i2, i3, i4);
        if (!this.pendingFit || this.cps.size() + this.route.size() <= 0) {
            return;
        }
        this.pendingFit = false;
        post(new Runnable() { // from class: com.ledao.univ.CampusMapView$$ExternalSyntheticLambda0
            @Override // java.lang.Runnable
            public final void run() {
                CampusMapView.this.fitRoute();
            }
        });
    }

    @Override // android.view.View
    public boolean onTouchEvent(MotionEvent motionEvent) {
        int actionMasked = motionEvent.getActionMasked();
        if (actionMasked == 0) {
            float x = motionEvent.getX();
            this.lastX = x;
            this.downX = x;
            float y = motionEvent.getY();
            this.lastY = y;
            this.downY = y;
            this.downT = System.currentTimeMillis();
            this.dragging = false;
            this.pinching = false;
            if (getParent() != null) {
                getParent().requestDisallowInterceptTouchEvent(true);
            }
            return true;
        }
        if (actionMasked == 1) {
            if (getParent() != null) {
                getParent().requestDisallowInterceptTouchEvent(false);
            }
            long currentTimeMillis = System.currentTimeMillis() - this.downT;
            if (!this.dragging && currentTimeMillis < 400) {
                float x2 = motionEvent.getX();
                float y2 = motionEvent.getY();
                if (this.hasCur && Math.hypot(x2 - this.lastMarkerX, y2 - this.lastMarkerY) < dp(26.0f)) {
                    Listener listener = this.listener;
                    if (listener != null) {
                        listener.onMarkerClick(this.curLat, this.curLon);
                    }
                    return true;
                }
                if (this.editMode && this.listener != null) {
                    this.listener.onMapTap(latOf((worldY(this.centerLat, this.zoom) - (getHeight() / 2.0d)) + y2, this.zoom), lonOf((worldX(this.centerLon, this.zoom) - (getWidth() / 2.0d)) + x2, this.zoom));
                }
            }
            return true;
        }
        if (actionMasked != 2) {
            if (actionMasked != 5) {
                if (actionMasked != 6) {
                    return super.onTouchEvent(motionEvent);
                }
                this.pinching = false;
                return true;
            }
            if (motionEvent.getPointerCount() >= 2) {
                this.pinching = true;
                this.dragging = false;
                this.pinchStartDist = dist(motionEvent);
                double d = this.zoom;
                this.pinchStartZoom = d;
                this.pinchFocusLat = latOf((worldY(this.centerLat, d) + ((motionEvent.getY(0) + motionEvent.getY(1)) / 2.0d)) - (getHeight() / 2.0d), this.zoom);
                this.pinchFocusLon = lonOf((worldX(this.centerLon, this.zoom) + ((motionEvent.getX(0) + motionEvent.getX(1)) / 2.0d)) - (getWidth() / 2.0d), this.zoom);
            }
            return true;
        }
        if (!this.pinching || motionEvent.getPointerCount() < 2) {
            float x3 = motionEvent.getX() - this.lastX;
            float y3 = motionEvent.getY() - this.lastY;
            if (Math.abs(motionEvent.getX() - this.downX) > dp(4.0f) || Math.abs(motionEvent.getY() - this.downY) > dp(4.0f)) {
                this.dragging = true;
            }
            if (this.dragging) {
                this.centerLon = lonOf(worldX(this.centerLon, this.zoom) - x3, this.zoom);
                this.centerLat = latOf(worldY(this.centerLat, this.zoom) - y3, this.zoom);
                this.lastX = motionEvent.getX();
                this.lastY = motionEvent.getY();
                this.userMoved = true;
                invalidate();
            }
            return true;
        }
        float dist = dist(motionEvent);
        if (this.pinchStartDist > 10.0f) {
            this.zoom = Math.max(MIN_Z, Math.min(MAX_Z, this.pinchStartZoom + (Math.log(dist / this.pinchStartDist) / Math.log(2.0d))));
            double worldX = worldX(this.pinchFocusLon, this.zoom) - (((motionEvent.getX(0) + motionEvent.getX(1)) / 2.0d) - (getWidth() / 2.0d));
            double worldY = worldY(this.pinchFocusLat, this.zoom) - (((motionEvent.getY(0) + motionEvent.getY(1)) / 2.0d) - (getHeight() / 2.0d));
            this.centerLon = lonOf(worldX + (getWidth() / 2.0d), this.zoom);
            this.centerLat = latOf(worldY + (getHeight() / 2.0d), this.zoom);
            this.userMoved = true;
            invalidate();
        }
        return true;
    }

    @Override // android.view.View
    public boolean performClick() {
        return super.performClick();
    }

    public void setAvatarSpec(String str) {
        if (str == null) {
            str = "";
        }
        this.avatarSpec = str;
        this.avatarBmp = null;
        this.avatarLoadedFor = null;
        invalidate();
    }

    public void setCheckpoints(List<double[]> list) {
        this.cps.clear();
        if (list != null) {
            for (double[] dArr : list) {
                this.cps.add(new double[]{dArr[0], dArr[1], dArr.length > 2 ? dArr[2] : 0.0d});
            }
        }
        invalidate();
    }

    public void setEditMode(boolean z) {
        this.editMode = z;
        invalidate();
    }

    public void setKeyPoints(List<double[]> list, List<String> list2) {
        this.keyPts.clear();
        this.keyIds.clear();
        if (list != null) {
            for (double[] dArr : list) {
                this.keyPts.add(new double[]{dArr[0], dArr[1]});
            }
        }
        if (list2 != null) {
            this.keyIds.addAll(list2);
        }
        invalidate();
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setMarkerSpec(String str) {
        if (str == null) {
            str = "c:#2BB8A6";
        }
        this.markerSpec = str;
        invalidate();
    }

    public void setMask(Bitmap bitmap, double d, double d2, double d3, double d4) {
        this.maskBmp = bitmap;
        this.maskLon0 = d;
        this.maskLat0 = d2;
        this.maskDLon = d3;
        this.maskDLat = d4;
        invalidate();
    }

    public void setNetwork(float[] fArr, int[] iArr) {
        this.netLL = fArr;
        this.netBreaks = iArr;
        this.netPath = null;
        invalidate();
    }

    public void setProgress(double d, double d2) {
        setProgress(d, d2, -1.0d);
    }

    public void setProgress(double d, double d2, double d3) {
        this.curLat = d;
        this.curLon = d2;
        this.hasCur = true;
        this.trace.add(new double[]{d, d2, d3});
        if (this.trace.size() > 1500) {
            this.trace.remove(0);
        }
        if (!this.userMoved) {
            this.centerLat = d;
            this.centerLon = d2;
        }
        invalidate();
    }

    public void setRoute(List<double[]> list) {
        this.route.clear();
        if (list != null) {
            for (double[] dArr : list) {
                this.route.add(new double[]{dArr[0], dArr[1]});
            }
        }
        invalidate();
    }

    /** 没有本校跑区时：整块只画提示，不拉任何瓦片 */
    public void setBlank(boolean z) {
        this.blank = z;
        if (z) {
            this.route.clear();
            this.keyPts.clear();
        }
        invalidate();
    }

    public boolean isBlank() {
        return this.blank;
    }

    /** 直接把视野中心挪到某个坐标（换学校时用） */
    public void setCenter(double d, double d2) {
        this.centerLat = d;
        this.centerLon = d2;
        invalidate();
    }

    public void setShowMask(boolean z) {
        this.showMask = z;
        invalidate();
    }

    public void setShowNetwork(boolean z) {
        this.showNet = z;
        invalidate();
    }

    public void zoomBy(double d) {
        this.zoom = Math.max(MIN_Z, Math.min(MAX_Z, this.zoom + d));
        this.userMoved = true;
        invalidate();
    }
}
