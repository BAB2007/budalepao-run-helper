package com.ledao.univ;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.Base64;
import com.ledao.univ.Ledao;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/* loaded from: classes.dex */
public class MapShot {
    static final double CAM_ZOOM = 17.16d;
    private static final String TILE = "https://wprd0%d.is.autonavi.com/appmaptile?lang=zh_cn&size=1&style=7&x=%d&y=%d&z=%d";
    private static final int TS = 256;

    public static class P {
        public double lat;
        public double lon;
        public double spd;

        public P(double d, double d2, double d3) {
            this.lat = d;
            this.lon = d2;
            this.spd = d3;
        }
    }

    public static class Rec {
        public double km = 0.0d;
        public long usedSec = 0;
        public int hits = 0;
        public int total = 0;
        public long endSec = 0;
        public double cadence = 0.0d;
        public double stride = 0.0d;
    }

    public static String clock(long j) {
        if (j <= 0) {
            j = System.currentTimeMillis() / 1000;
        }
        return new SimpleDateFormat("HH:mm", Locale.US).format(new Date(j * 1000));
    }

    public static String dayText(long j) {
        if (j <= 0) {
            j = System.currentTimeMillis() / 1000;
        }
        return new SimpleDateFormat("yyyy.MM.dd", Locale.US).format(new Date(j * 1000));
    }

    /**
     * 高德地图标记（官方 logo@2x 里的 40×40 图标：四格圆角底 + 蓝色纸飞机）。
     * v5.0.32：旧版按想象画几何图形（绿方块 + 蓝弧线 + 两片三角），实机截图里明显走样；
     * 现直接内嵌官方图标位图，按真机尺寸等比缩放，右侧仍写灰字「高德地图」。
     */
    private static final String AMAP_ICON_B64 =
            "iVBORw0KGgoAAAANSUhEUgAAACgAAAAoCAYAAACM/rhtAAAFjUlEQVR42sWYW2xUVRSGv3Vuc2sLlLYDpVAslFvFUigqiXiB"
            + "GBMhgJpo9AWN0RhjYmJ4MaKRmJDAizGRxPiiYGKMCV5iQESQAAqlIgSpQSWGdoaWay9QemamM3O2D9PCTGemc1oKXU9zTtbZ"
            + "65u917/32kvIYW3qxMpI8tpGW/U0xpXtjxMTpZQM9bvPXEWJBG8+R+NxbkSjuDERUSLiaCJ9hqYd1XX9Pb9lNWf5pT9cUqeD"
            + "VxMX9ner9gVKOVIoyO0A5gK2DKO52OtdKSJ9g++1wR8hdXJpOPHPuS4nXOcGbqxNKSWxePyBHtvuiCpVmwF4UZ2quJz472DE"
            + "ueZjnC2RTJZEbPt3pZTvJmBn4tL+8YRLKuhLZEBO6I1GdwNoreqPFd2qvW684H5p01nzpQdTy3zfn0g8EovF5hnR5PWN45Fz"
            + "v7XrbD5iEQ4nqK7WsLTsnOx3nPeMiOppvJtgRzp0tjRZHDmvU9ETwQ76aAjGc/o6jvOYEVO2/26AHbugs+WYxeGwDgqmdtnE"
            + "K7zc6If68mTu3ISJRoKYdifBjl/U2HrMw4GQPrB2MK3L5prP5EYyFbq+Iplv6zGNXCfEWNjJSxpbmz3sa9XTIqbg2m2BySYA"
            + "AQtqJqm8+7cx1mCnrqRmbO85fch0DMB1Ouhzi0gOMN1XlmS4JRwzwFOX4d2DOj+czZHSCqZ19dHekcRYUEwibcLqg86w4942"
            + "YMsV2PQr7PwbcmbLIFw4CTV+EnqmTz6B3DZga+cEPmyawLd/g1J5ckhBVWcf588nIeiBkuxw9RVjPIOhrhI+O9rA/jM1qEGK"
            + "QnDFBkzxZLkETJg1aYwAz3cX8/nRBn4+U4NTSPgKqroG4CyBat+Qwi5lC8uHF4grwI6eYrY31bPnr9mFwdLhwslUKTLTD0bu"
            + "7xYVEMiwgBevB9h+dBE/ttSSdLtVpsMBVHrBr+d1LySQnICXegPsaKpn1+k5JEdSQyiY0W0TGoQrNaHMGvaTQgLJAFTAJ4ca"
            + "+fp4HQlnhKefguruCG2hgaLOq8H04ctLNwLJKPkFeG5JC6sWnkUXNSK4md0R2kIDFYkO1PhzimKkAskABCgNRNnw+BF2vPQN"
            + "y2tD7uB6IrSG0sqlaj9Zxd0olzcLcNBmlF5n89r9bHt+F3WVV/LnXE8vrW1pcHk249EKBEBa4nsKrufef4N8dKiWti7/TbjK"
            + "7k46QuYtpyIdZgUKLu2gNa+PMbdUFbqKxkTlPaeG3LYUfHoS3j8EgXY7c+ZMgTkBsi4W+QRiCdc34CYHr7iWqyHw+mL46Skn"
            + "E04DqizXcAANQVdw+XNw2MGrNe6dcWvzlVIFEzwjGmPJVPe+xtXe3hFXMqsWK1pCoEVsjNA1+ssD4HFfd4S98MGFwn5+ncmj"
            + "uo+sXZpSgmbbGP90ENx3gvV1CnGpkMrJ7mNpIiPZlVNWOwXmT0sBii7s+mQBn6/V+OIFqCofHtI0hLKJ7uLooDRNxBnNLK5Z"
            + "KuixCO+8VcuShcUAzK+AV1bDuocEvzc36NTJ7hPfp9GvaSK9owFc1wjLGop5+9WqrH7e4lp48xm4f74gIqNe3ok6VzVD1w+P"
            + "BrC6DL7/eHb+f2/B6gfhtTUwI3gLsrLMfYwKk91awOPZqGnaiPPQNAWvizN3aim8/CQ8/bAQ8InrGSw1cBYWsckQkT/t/v4D"
            + "fdHoijvVXRBg0SyYNx0sy023FRb7+apc5IIG4DPNtV7T7LzT/Rmv5U4gS/20LQvw4s2TRERuFHm9DT7Lujye3VURWF5E6xMl"
            + "NIpIPLNgFQkHPJ5ZJT7fd6auq7sNd48H59lStj9azFwRuZqzy5/WVapNOM4b8URijVKqwkn1i7N8fR4Peto20toPpyKu81J5"
            + "hb4ijYszveysNNgmIuGhfv8D6pMUDBlsLNEAAAAASUVORK5CYII=";

    /** 左下角「高德地图」署名（图标位图 + 灰字；位置/字号按 540×1059 真机原图量）。 */
    private static void drawAmapLogo(Canvas cv, int w, int h) {
        float u = w * 0.0325f;                    // 一个 u = 17.6 px @540（字高）
        float x0 = w * 0.0155f;
        float yb = h - w * 0.0205f;               // 文字基线
        float side = u * 1.06f;                   // 图标边长 ≈18.6 px（真机实测约 18×18）

        Bitmap ic = null;
        try {
            byte[] raw = Base64.decode(AMAP_ICON_B64, Base64.DEFAULT);
            ic = BitmapFactory.decodeByteArray(raw, 0, raw.length);
        } catch (Throwable ignore) { }
        if (ic != null) {
            Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            cv.drawBitmap(ic, null, new RectF(x0, yb - side, x0 + side, yb), bp);
            ic.recycle();
        }

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.parseColor("#7E868F"));  // 「高德地图」
        p.setTextSize(u);
        p.setTextAlign(Paint.Align.LEFT);
        cv.drawText("高德地图", x0 + side + u * 0.18f, yb - u * 0.08f, p);
    }

    private static void drawEndMark(Canvas canvas, float f, float f2, int i) {
        float f3 = i;
        float f4 = 0.0315f * f3;
        Paint paint = new Paint(1);
        paint.setColor(1040187391);
        canvas.drawCircle(f, f2, 1.28f * f4, paint);
        paint.setColor(1293067374);
        canvas.drawCircle(f, f2, f4, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(0.0046f * f3);
        paint.setColor(Color.parseColor("#12A46E"));
        canvas.drawCircle(f, f2, f4, paint);
        Path path = new Path();
        path.moveTo(f - (0.42f * f4), (0.02f * f4) + f2);
        path.lineTo(f - (0.12f * f4), (0.32f * f4) + f2);
        path.lineTo(f + (0.44f * f4), f2 - (f4 * 0.28f));
        paint.setColor(-1);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(f3 * 0.0069f);
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private static void drawMap(Canvas canvas, List<P> list, int i, int i2, int i3, Random random, Ledao.Log log) {
        ExecutorService executorService;
        int i4;
        ArrayList arrayList;
        int i5;
        int i6;
        int i7;
        int i8 = i3 - i2;
        final int ceil = (int) Math.ceil(17.159999d);
        float pow = (float) Math.pow(2.0d, CAM_ZOOM - ceil);
        if (pow > 1.0f) {
            pow = 1.0f;
        }
        P p = list.get(0);
        double d = pow;
        double lon2x = lon2x(p.lon, ceil) - ((i / d) / 2.0d);
        float f = pow;
        double lat2y = lat2y(p.lat, ceil) - ((i8 / d) / 2.0d);
        int floor = (int) Math.floor(lon2x / 256.0d);
        float f2 = i;
        int floor2 = (int) Math.floor(((f2 / f) + lon2x) / 256.0d);
        int floor3 = (int) Math.floor(lat2y / 256.0d);
        int floor4 = (int) Math.floor(((i8 / f) + lat2y) / 256.0d);
        int i9 = 1 << ceil;
        Paint paint = new Paint(2);
        float f3 = 256.0f * f;
        ArrayList arrayList2 = new ArrayList();
        int i10 = floor;
        while (i10 <= floor2) {
            int i11 = floor2;
            int i12 = floor3;
            while (i12 <= floor4) {
                if (i10 < 0 || i12 < 0 || i10 >= i9 || i12 >= i9) {
                    i7 = floor4;
                } else {
                    i7 = floor4;
                    arrayList2.add(new int[]{i10, i12});
                }
                i12++;
                floor4 = i7;
            }
            i10++;
            floor2 = i11;
        }
        int size = arrayList2.size();
        Bitmap[] bitmapArr = new Bitmap[size];
        ExecutorService newFixedThreadPool = Executors.newFixedThreadPool(6);
        try {
            ArrayList arrayList3 = new ArrayList();
            int i13 = 0;
            while (i13 < size) {
                double d2 = lon2x;
                final int i14 = ((int[]) arrayList2.get(i13))[0];
                final int i15 = ((int[]) arrayList2.get(i13))[1];
                int i16 = i13;
                arrayList3.add(newFixedThreadPool.submit(new Callable<Bitmap>() { // from class: com.ledao.univ.MapShot.1
                    /* JADX WARN: Can't rename method to resolve collision */
                    @Override // java.util.concurrent.Callable
                    public Bitmap call() {
                        return MapShot.tile(i14, i15, ceil);
                    }
                }));
                i13 = i16 + 1;
                lon2x = d2;
            }
            double d3 = lon2x;
            int i17 = 0;
            while (i17 < size) {
                try {
                    i6 = i17;
                    executorService = newFixedThreadPool;
                    try {
                        bitmapArr[i6] = (Bitmap) ((Future) arrayList3.get(i17)).get(15L, TimeUnit.SECONDS);
                    } catch (Exception unused) {
                    } catch (Throwable th) {
                        executorService.shutdown();
                        throw th;
                    }
                } catch (Exception unused2) {
                    i6 = i17;
                    executorService = newFixedThreadPool;
                }
                i17 = i6 + 1;
                newFixedThreadPool = executorService;
            }
            newFixedThreadPool.shutdown();
            int i18 = 0;
            int i19 = 0;
            while (i18 < size) {
                Bitmap bitmap = bitmapArr[i18];
                if (bitmap == null) {
                    i5 = i18;
                } else {
                    i19++;
                    float f4 = (float) (((((int[]) arrayList2.get(i18))[0] * 256) - d3) * d);
                    arrayList2 = arrayList2;
                    float f5 = (float) (i2 + (((((int[]) arrayList2.get(i18))[1] * 256) - lat2y) * d));
                    i5 = i18;
                    canvas.drawBitmap(bitmap, (Rect) null, new RectF(f4, f5, f4 + f3, f5 + f3), paint);
                    bitmap.recycle();
                }
                i18 = i5 + 1;
            }
            int i20 = size - i19;
            if (i20 > 0) {
                int i21 = 0;
                int i22 = 0;
                while (i21 < size) {
                    if (bitmapArr[i21] != null) {
                        i4 = i21;
                    } else {
                        int i23 = i22 + 1;
                        if (i22 >= 3) {
                            break;
                        }
                        Bitmap tile = tile(((int[]) arrayList2.get(i21))[0], ((int[]) arrayList2.get(i21))[1], ceil);
                        if (tile == null) {
                            i4 = i21;
                            i22 = i23;
                        } else {
                            float f6 = (float) (((((int[]) arrayList2.get(i21))[0] * 256) - d3) * d);
                            i4 = i21;
                            float f7 = (float) (i2 + (((((int[]) arrayList2.get(i21))[1] * 256) - lat2y) * d));
                            arrayList = arrayList2;
                            canvas.drawBitmap(tile, (Rect) null, new RectF(f6, f7, f6 + f3, f7 + f3), paint);
                            tile.recycle();
                            i22 = i23;
                            i19++;
                            i21 = i4 + 1;
                            arrayList2 = arrayList;
                        }
                    }
                    arrayList = arrayList2;
                    i21 = i4 + 1;
                    arrayList2 = arrayList;
                }
            }
            if (log != null) {
                log.log("      底图瓦片 " + i19 + "/" + size + "  z=" + ceil + " 缩放 " + String.format(Locale.US, "%.3f", Float.valueOf(f)) + "（相机 zoom " + String.format(Locale.US, "%.2f", Double.valueOf(CAM_ZOOM)) + " = 0.86 m/px，起点居中，真机实测" + (i20 > 0 ? "，补拉 " + i20 + " 张" : "") + "）");
            }
            if (i19 == 0) {
                drawStreetGrid(canvas, i, i2, i8, random);
            }
            Paint paint2 = new Paint();
            paint2.setColor(1895825407);
            canvas.drawRect(0.0f, i2, f2, i3, paint2);
            int size2 = list.size();
            float[] fArr = new float[size2];
            int size3 = list.size();
            float[] fArr2 = new float[size3];
            for (int i24 = 0; i24 < list.size(); i24++) {
                P p2 = list.get(i24);
                fArr[i24] = (float) ((lon2x(p2.lon, ceil) - d3) * d);
                fArr2[i24] = (float) (i2 + ((lat2y(p2.lat, ceil) - lat2y) * d));
            }
            Path path = new Path();
            path.moveTo(fArr[0], fArr2[0]);
            for (int i25 = 1; i25 < size2; i25++) {
                path.lineTo(fArr[i25], fArr2[i25]);
            }
            Paint paint3 = new Paint(1);
            paint3.setStyle(Paint.Style.STROKE);
            paint3.setStrokeCap(Paint.Cap.ROUND);
            paint3.setStrokeJoin(Paint.Join.ROUND);
            paint3.setStrokeWidth(0.019f * f2);
            paint3.setColor(Color.rgb(0, 255, 0));
            canvas.drawPath(path, paint3);
            float f8 = fArr[size2 - 1];
            float f9 = fArr2[size3 - 1];
            if (Math.hypot(f8 - fArr[0], f9 - fArr2[0]) > 0.045f * f2) {
                drawEndMark(canvas, f8, f9, i);
            }
            drawStartMark(canvas, fArr[0], fArr2[0], i);
        } catch (Throwable th2) {
            Throwable th = th2;
            executorService = newFixedThreadPool;
        }
    }

    private static void drawStartMark(Canvas canvas, float f, float f2, int i) {
        float f3 = i * 0.025f;
        Paint paint = new Paint(1);
        paint.setColor(1442840575);
        canvas.drawCircle(f, f2, 1.55f * f3, paint);
        paint.setColor(Color.parseColor("#18BA7E"));
        canvas.drawCircle(f, f2, f3, paint);
        Path path = new Path();
        path.moveTo(f, f2 - (0.58f * f3));
        float f4 = 0.48f * f3;
        float f5 = (0.44f * f3) + f2;
        path.lineTo(f + f4, f5);
        path.lineTo(f, f2 + (f3 * 0.14f));
        path.lineTo(f - f4, f5);
        path.close();
        paint.setColor(-1);
        canvas.drawPath(path, paint);
    }

    private static void drawStreetGrid(Canvas canvas, int i, int i2, int i3, Random random) {
        float f;
        float f2;
        float f3 = i2;
        float f4 = i;
        float f5 = i2 + i3;
        canvas.drawRect(0.0f, f3, f4, f5, tint("#E9EDE7"));
        float f6 = f5;
        int nextInt = random.nextInt(4) + 5;
        int i4 = 0;
        while (i4 < nextInt) {
            Paint paint = new Paint(1);
            paint.setColor(random.nextBoolean() ? Color.parseColor("#FFFFFF") : Color.parseColor("#F6F1DC"));
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth((random.nextFloat() * 5.0f) + 3.0f);
            if (random.nextBoolean()) {
                float f7 = i3;
                float nextFloat = (random.nextFloat() * f7) + f3;
                float nextFloat2 = ((random.nextFloat() - 0.5f) * f7 * 0.2f) + nextFloat;
                float f8 = f4;
                canvas.drawLine(0.0f, nextFloat, f8, nextFloat2, paint);
                f = f8;
                f2 = f6;
            } else {
                f = f4;
                float nextFloat3 = random.nextFloat() * f;
                f2 = f6;
                canvas.drawLine(nextFloat3, f3, ((random.nextFloat() - 0.5f) * f * 0.2f) + nextFloat3, f2, paint);
            }
            i4++;
            f6 = f2;
            f4 = f;
        }
        float f9 = f4;
        for (int i5 = 0; i5 < 4; i5++) {
            Paint tint = tint("#D6E6D2");
            float nextFloat4 = random.nextFloat() * f9 * 0.8f;
            float f10 = i3;
            float nextFloat5 = f3 + (random.nextFloat() * f10 * 0.8f);
            canvas.drawRect(nextFloat4, nextFloat5, nextFloat4 + (0.12f * f9), nextFloat5 + (f10 * 0.1f), tint);
        }
    }

    public static byte[] fallback(int i, int i2) {
        return fallback(i, i2, null, null);
    }

    public static byte[] fallback(int i, int i2, Rec rec, Random random) {
        if (random == null) {
            try {
                random = new Random();
            } catch (Throwable unused) {
                return null;
            }
        }
        Bitmap createBitmap = Bitmap.createBitmap(i, i2, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(createBitmap);
        canvas.drawColor(Color.parseColor("#F3F4F0"));
        drawStreetGrid(canvas, i, 0, i2, random);
        drawAmapLogo(canvas, i, i2);
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        createBitmap.compress(Bitmap.CompressFormat.JPEG, 80, byteArrayOutputStream);
        createBitmap.recycle();
        return byteArrayOutputStream.toByteArray();
    }

    public static String fmtDur(long j) {
        if (j < 0) {
            j = 0;
        }
        long j2 = j / 3600;
        long j3 = (j % 3600) / 60;
        long j4 = j % 60;
        return j2 > 0 ? String.format(Locale.US, "%d:%02d:%02d", Long.valueOf(j2), Long.valueOf(j3), Long.valueOf(j4)) : String.format(Locale.US, "%d:%02d", Long.valueOf(j3), Long.valueOf(j4));
    }

    public static String fmtPace(int i) {
        if (i < 0) {
            i = 0;
        }
        return String.format(Locale.US, "%d'%02d\"", Integer.valueOf(i / 60), Integer.valueOf(i % 60));
    }

    private static double lat2y(double d, int i) {
        double radians = Math.toRadians(d);
        return ((1.0d - (Math.log(Math.tan(radians) + (1.0d / Math.cos(radians))) / 3.141592653589793d)) / 2.0d) * 256.0d * (1 << i);
    }

    private static double lon2x(double d, int i) {
        return ((d + 180.0d) / 360.0d) * 256.0d * (1 << i);
    }

    public static byte[] render(List<P> list, int i, int i2, Ledao.Log log) {
        return render(list, i, i2, null, null, log);
    }

    public static byte[] render(List<P> list, int i, int i2, Rec rec, Random random, Ledao.Log log) {
        if (list == null || list.size() < 2) {
            return null;
        }
        if (random == null) {
            random = new Random();
        }
        Random random2 = random;
        Bitmap createBitmap = Bitmap.createBitmap(i, i2, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(createBitmap);
        canvas.drawColor(Color.parseColor("#E3EDF5"));
        drawMap(canvas, list, i, 0, i2, random2, log);
        drawAmapLogo(canvas, i, i2);
        double d = rec != null ? rec.km : 0.0d;
        long j = rec != null ? rec.usedSec : 0L;
        int max = (int) (j / Math.max(0.001d, d));
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        createBitmap.compress(Bitmap.CompressFormat.JPEG, 80, byteArrayOutputStream);
        createBitmap.recycle();
        byte[] byteArray = byteArrayOutputStream.toByteArray();
        if (log != null) {
            log.log("      截图生成完成 " + i + "x" + i2 + "  JPEG " + byteArray.length + " 字节（整幅地图：底图 + 纯绿轨迹 + 起终点，无界面元素；本场 " + fmtDur(j) + " / " + String.format(Locale.US, "%.2f", Double.valueOf(d)) + " km / " + fmtPace(max) + "）");
        }
        return byteArray;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static Bitmap tile(int i, int i2, int i3) {
        // jadx 把这个「换镜像域名重试 4 次」的循环摊成了一堆前后不接的 try/catch，
        // 变量也没了初值。按原始意图重写成 for 循环：最多 4 次，每次换一个镜像子域。
        for (int i4 = 0; i4 < 4; i4++) {
            HttpURLConnection httpURLConnection = null;
            try {
                httpURLConnection = (HttpURLConnection) new URL(String.format(Locale.US, TILE, Integer.valueOf(((i + i2 + i4) & 3) + 1), Integer.valueOf(i), Integer.valueOf(i2), Integer.valueOf(i3))).openConnection(Proxy.NO_PROXY);
                httpURLConnection.setConnectTimeout(8000);
                httpURLConnection.setReadTimeout(8000);
                httpURLConnection.setRequestProperty("User-Agent", "Dalvik/2.1.0 (Linux; U; Android 10)");
                if (httpURLConnection.getResponseCode() != 200) {
                    continue;
                }
                InputStream inputStream = httpURLConnection.getInputStream();
                ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
                byte[] bArr = new byte[8192];
                while (true) {
                    int read = inputStream.read(bArr);
                    if (read <= 0) {
                        break;
                    }
                    byteArrayOutputStream.write(bArr, 0, read);
                }
                inputStream.close();
                byte[] byteArray = byteArrayOutputStream.toByteArray();
                if (byteArray.length >= 60) {
                    return BitmapFactory.decodeByteArray(byteArray, 0, byteArray.length);
                }
            } catch (Throwable unused) {
                // 网络异常 → 换下一个镜像再来
            } finally {
                if (httpURLConnection != null) {
                    try {
                        httpURLConnection.disconnect();
                    } catch (Throwable unused2) {
                    }
                }
            }
        }
        return null;
    }

    private static Paint tint(String str) {
        Paint paint = new Paint();
        paint.setColor(Color.parseColor(str));
        return paint;
    }
}
