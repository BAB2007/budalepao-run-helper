package com.ledao.univ;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import android.util.Log;

/* loaded from: classes.dex */
public class RouteGen {
    private static List<double[]> CAMPUS_ZONE = null;
    public static final double MAX_GAP_M = 60.0d;
    public static final double MAX_LOOP_M = 8000.0d;
    public static final double MIN_LOOP_M = 2200.0d;

    public static class Audit {
        public double length;
        public double maxGap;
        public int maxGapAt;
        public boolean ok;
        public String reason = "";

        public String toString() {
            return this.ok ? String.format(Locale.US, "几何✔ 长 %.0f m，最大直连段 %.1f m", Double.valueOf(this.length), Double.valueOf(this.maxGap)) : String.format(Locale.US, "几何✘ %s（最大直连段 %.1f m @第%d点，总长 %.0f m）", this.reason, Double.valueOf(this.maxGap), Integer.valueOf(this.maxGapAt), Double.valueOf(this.length));
        }
    }

    public static class Path {
        public final List<double[]> pts = new ArrayList();
        public final List<Double> cum = new ArrayList();
        public double length = 0.0d;

        public double[] at(double d) {
            if (this.pts.isEmpty()) {
                return new double[]{0.0d, 0.0d};
            }
            if (d <= 0.0d) {
                return this.pts.get(0);
            }
            if (d >= this.length) {
                List<double[]> list = this.pts;
                return list.get(list.size() - 1);
            }
            int size = this.cum.size() - 1;
            int i = 0;
            while (i < size - 1) {
                int i2 = (i + size) >>> 1;
                if (this.cum.get(i2).doubleValue() <= d) {
                    i = i2;
                } else {
                    size = i2;
                }
            }
            double doubleValue = this.cum.get(i).doubleValue();
            double doubleValue2 = this.cum.get(size).doubleValue() - doubleValue;
            double d2 = doubleValue2 >= 1.0E-9d ? (d - doubleValue) / doubleValue2 : 0.0d;
            double[] dArr = this.pts.get(i);
            double[] dArr2 = this.pts.get(size);
            double d3 = dArr[0];
            double d4 = d3 + ((dArr2[0] - d3) * d2);
            double d5 = dArr[1];
            return new double[]{d4, d5 + ((dArr2[1] - d5) * d2)};
        }
    }

    private static List<int[]> astarCached(RoadGrid roadGrid, int[] iArr, int[] iArr2, HashMap<Long, List<int[]>> hashMap) {
        List<int[]> astar;
        Long key = key(iArr, iArr2);
        List<int[]> list = hashMap.get(key);
        if (list != null) {
            return list;
        }
        List<int[]> astar2 = roadGrid.astar(iArr, iArr2);
        if (astar2 == null && (astar = roadGrid.astar(iArr2, iArr)) != null) {
            Collections.reverse(astar);
            astar2 = astar;
        }
        if (astar2 != null) {
            hashMap.put(key, astar2);
            ArrayList arrayList = new ArrayList(astar2);
            Collections.reverse(arrayList);
            hashMap.put(key(iArr2, iArr), arrayList);
        }
        return astar2;
    }

    public static Audit audit(Path path) {
        Audit audit = audit(path == null ? null : path.pts);
        if (audit.ok && path != null && Math.abs(audit.length - path.length) > 1.0d) {
            audit.ok = false;
            audit.reason = String.format(Locale.US, "累计里程表对不上：cum 末值 %.1f m，几何长度 %.1f m", Double.valueOf(path.length), Double.valueOf(audit.length));
        }
        return audit;
    }

    public static Audit audit(List<double[]> list) {
        Audit audit = new Audit();
        if (list == null || list.size() < 2) {
            audit.ok = false;
            audit.reason = "点数不足";
            return audit;
        }
        double d = 0.0d;
        for (int i = 1; i < list.size(); i++) {
            double dist = dist(list.get(i - 1), list.get(i));
            d += dist;
            if (dist > audit.maxGap) {
                audit.maxGap = dist;
                audit.maxGapAt = i;
            }
        }
        audit.length = d;
        if (audit.maxGap <= 60.0d) {
            audit.ok = true;
            return audit;
        }
        audit.ok = false;
        audit.reason = "有 " + String.format(Locale.US, "%.0f", Double.valueOf(audit.maxGap)) + " m 的直线段（上限 60 m）—— 会看起来像瞬移";
        return audit;
    }

    /* JADX WARN: Removed duplicated region for block: B:104:0x03d3  */
    /* JADX WARN: Removed duplicated region for block: B:98:0x039a  */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
    */
    public static Path build(List<double[]> list, double d, WaterGrid waterGrid, Random random, boolean z) {
        ArrayList arrayList;
        List<double[]> list2;
        int i;
        ArrayList arrayList2;
        int i2;
        WaterGrid waterGrid2 = waterGrid;
        Path path = new Path();
        if (list != null && list.size() >= 2) {
            double[] offsetFrom = offsetFrom(list.get(0), list.get(1), random, (random.nextDouble() * 50.0d) + 20.0d);
            double[] offsetFrom2 = offsetFrom(list.get(list.size() - 1), list.get(list.size() - 2), random, (random.nextDouble() * 50.0d) + 20.0d);
            ArrayList arrayList3 = new ArrayList();
            arrayList3.add(offsetFrom);
            Iterator<double[]> it = list.iterator();
            while (it.hasNext()) {
                arrayList3.add(it.next());
            }
            arrayList3.add(offsetFrom2);
            double d2 = 0.0d;
            for (int i3 = 1; i3 < arrayList3.size(); i3++) {
                d2 += dist((double[]) arrayList3.get(i3 - 1), (double[]) arrayList3.get(i3));
            }
            if (d2 >= 30.0d) {
                ArrayList arrayList4 = new ArrayList();
                double d3 = 2.0d;
                int max = Math.max(1, ((int) Math.ceil(d / (d2 * 2.0d))) + 1);
                int i4 = 0;
                while (i4 < max) {
                    boolean z2 = i4 % 2 == 0;
                    double d4 = d3;
                    for (int i5 = 0; i5 < arrayList3.size(); i5++) {
                        double[] dArr = (double[]) arrayList3.get(z2 ? i5 : (arrayList3.size() - 1) - i5);
                        if (arrayList4.isEmpty() || dist((double[]) arrayList4.get(arrayList4.size() - 1), dArr) >= 1.0d) {
                            arrayList4.add(new double[]{dArr[0], dArr[1]});
                        }
                    }
                    i4++;
                    d3 = d4;
                }
                double d5 = d3;
                if (arrayList4.size() >= 2) {
                    ArrayList arrayList5 = new ArrayList();
                    int i6 = 0;
                    while (i6 < arrayList4.size() - 1) {
                        double[] dArr2 = (double[]) arrayList4.get(Math.max(0, i6 - 1));
                        double[] dArr3 = (double[]) arrayList4.get(i6);
                        int i7 = i6 + 1;
                        double[] dArr4 = (double[]) arrayList4.get(i7);
                        double[] dArr5 = (double[]) arrayList4.get(Math.min(arrayList4.size() - 1, i6 + 2));
                        int max2 = Math.max(3, (int) (dist(dArr3, dArr4) / 5.0d));
                        int i8 = 0;
                        while (i8 < max2) {
                            double[] dArr6 = dArr3;
                            // jadx 把这里的 cast 丢了：i8 / max2 两个都是 int = 整数除法，
                            // 采样永远落在 0 处，于是每段只在起点放点、段与段之间变成一条长直线
                            // （实测 695 m 的瞬移就是这么来的）。必须按浮点算比例。
                            arrayList5.add(cr(dArr2, dArr6, dArr4, dArr5, i8 / (double) max2));
                            i8++;
                            dArr3 = dArr6;
                        }
                        i6 = i7;
                    }
                    arrayList5.add(new double[]{((double[]) arrayList4.get(arrayList4.size() - 1))[0], ((double[]) arrayList4.get(arrayList4.size() - 1))[1]});
                    double d6 = z ? 9.0d : d5;
                    double nextDouble = 6.283185307179586d / (z ? (random.nextDouble() * 140.0d) + 160.0d : 260.0d);
                    double nextDouble2 = 6.283185307179586d / (z ? (random.nextDouble() * 45.0d) + 52.0d : 90.0d);
                    double nextDouble3 = random.nextDouble() * 3.141592653589793d * d5;
                    double nextDouble4 = random.nextDouble() * 3.141592653589793d * d5;
                    ArrayList arrayList6 = new ArrayList(arrayList5.size());
                    int i9 = 0;
                    double d7 = 0.0d;
                    while (i9 < arrayList5.size()) {
                        if (i9 > 0) {
                            d7 += dist((double[]) arrayList5.get(i9 - 1), (double[]) arrayList5.get(i9));
                        }
                        double[] dArr7 = (double[]) arrayList5.get(Math.max(0, i9 - 1));
                        ArrayList arrayList7 = arrayList4;
                        int i10 = i9 + 1;
                        double[] dArr8 = (double[]) arrayList5.get(Math.min(arrayList5.size() - 1, i10));
                        double d8 = d6;
                        double d9 = dArr8[0] - dArr7[0];
                        double d10 = nextDouble;
                        double d11 = dArr8[1] - dArr7[1];
                        double hypot = Math.hypot(d9, d11);
                        if (hypot < 1.0E-12d) {
                            arrayList6.add(new double[]{((double[]) arrayList5.get(i9))[0], ((double[]) arrayList5.get(i9))[1]});
                            i2 = i10;
                        } else {
                            double d12 = (-d11) / hypot;
                            double d13 = d9 / hypot;
                            double sin = ((Math.sin((d10 * d7) + nextDouble3) * 0.62d) + (Math.sin((nextDouble2 * d7) + nextDouble4) * 0.38d)) * d8;
                            Iterator it2 = arrayList7.iterator();
                            double d14 = Double.MAX_VALUE;
                            while (it2.hasNext()) {
                                d14 = Math.min(d14, dist((double[]) arrayList5.get(i9), (double[]) it2.next()));
                                i10 = i10;
                                d12 = d12;
                            }
                            i2 = i10;
                            double min = sin * Math.min(1.0d, Math.max(0.0d, (d14 - 5.0d) / 35.0d));
                            double[] dArr9 = (double[]) arrayList5.get(i9);
                            double d15 = dArr9[0];
                            arrayList6.add(new double[]{d15 + (d12 * min * degPerMeterLat(d15)), dArr9[1] + (min * d13 * degPerMeterLon(dArr9[0]))});
                        }
                        arrayList4 = arrayList7;
                        i9 = i2;
                        d6 = d8;
                        nextDouble = d10;
                    }
                    if (waterGrid2 == null || !waterGrid2.isLoaded()) {
                        arrayList = arrayList6;
                    } else {
                        int i11 = 0;
                        int i12 = 0;
                        while (i11 < arrayList6.size()) {
                            double[] dArr10 = (double[]) arrayList6.get(i11);
                            if (waterGrid2.isWater(dArr10[0], dArr10[1])) {
                                arrayList2 = arrayList6;
                                arrayList2.set(i11, waterGrid.pushOut(dArr10[0], dArr10[1], 40.0d));
                                i12++;
                            } else {
                                arrayList2 = arrayList6;
                            }
                            i11++;
                            waterGrid2 = waterGrid;
                            arrayList6 = arrayList2;
                        }
                        arrayList = arrayList6;
                        if (i12 > 0) {
                            list2 = smooth(arrayList, (i12 / 20) + 3);
                            path.pts.add(list2.get(0));
                            path.cum.add(Double.valueOf(0.0d));
                            double d16 = 0.0d;
                            for (i = 1; i < list2.size(); i++) {
                                d16 += dist(list2.get(i - 1), list2.get(i));
                                path.pts.add(list2.get(i));
                                path.cum.add(Double.valueOf(d16));
                                if (d16 >= d) {
                                    break;
                                }
                            }
                            path.length = d16;
                            if (!audit(path).ok) {
                                return new Path();
                            }
                        }
                    }
                    list2 = arrayList;
                    path.pts.add(list2.get(0));
                    path.cum.add(Double.valueOf(0.0d));
                    double d162 = 0.0d;
                    // jadx 把累积里程那层循环体丢了（只剩下 `while (i < …) { }`）。
                    // 按本文件其它三处一模一样的写法补回来（257/502/624 行）：
                    // 注意：点也要一起加进 path.pts，否则只有 1 个点、整条路线作废。
                    for (int iCum = 1; iCum < list2.size(); iCum++) {
                        d162 += dist(list2.get(iCum - 1), list2.get(iCum));
                        path.pts.add(list2.get(iCum));
                        path.cum.add(Double.valueOf(d162));
                        if (d162 >= d) {
                            break;
                        }
                    }
                    path.length = d162;
                    Audit dbgAudit = audit(path);
                    String dbgNear = "";
                    int dbgAt = dbgAudit.maxGapAt;
                    if (dbgAt > 0 && dbgAt < path.pts.size()) {
                        double[] q1 = path.pts.get(dbgAt - 1);
                        double[] q2 = path.pts.get(dbgAt);
                        dbgNear = String.format(Locale.US, " · 断点 #%d/%d (%.5f,%.5f)→(%.5f,%.5f)",
                                Integer.valueOf(dbgAt), Integer.valueOf(path.pts.size()),
                                Double.valueOf(q1[0]), Double.valueOf(q1[1]),
                                Double.valueOf(q2[0]), Double.valueOf(q2[1]));
                    }
                    Log.i("LedaoTester", String.format(Locale.US,
                            "[RouteGen] 链长 %.0f m · 点 %d 个 · 平滑后 %d · 加抖后 %d · 落表 %d 点 / %.0f m · 最大间隔 %.0f m · 校验 %s %s",
                            Double.valueOf(d2), Integer.valueOf(arrayList3.size()), Integer.valueOf(arrayList5.size()),
                            Integer.valueOf(arrayList6.size()), Integer.valueOf(path.pts.size()),
                            Double.valueOf(path.length), Double.valueOf(dbgAudit.maxGap),
                            dbgAudit.ok ? "OK" : "NG", (dbgAudit.reason == null ? "" : dbgAudit.reason) + dbgNear));
                    if (!dbgAudit.ok) {
                        return new Path();
                    }
                }
            }
        }
        return path;
    }

    /**
     * 保底路线：在跑区里画椭圆环，按目标里程决定绕几圈。
     * 不依赖路网、不依赖水体网格 —— 别的方案都失败时用它，保证「一定有一条线」。
     */
    public static Path simpleLoop(double[] zone, double wantM) {
        Path p = new Path();
        if (zone == null || zone.length != 4) {
            return p;
        }
        double latT = zone[0], lonL = zone[1], latB = zone[2], lonR = zone[3];
        double cLat = (latT + latB) / 2.0d, cLon = (lonL + lonR) / 2.0d;
        double mPerLat = 111320.0d;
        double mPerLon = 111320.0d * Math.cos(Math.toRadians(cLat));
        double ryM = Math.max(20.0d, (latT - latB) / 2.0d * mPerLat * 0.78d);
        double rxM = Math.max(20.0d, (lonR - lonL) / 2.0d * mPerLon * 0.78d);
        double perM = Math.PI * (3.0d * (rxM + ryM)
                - Math.sqrt((3.0d * rxM + ryM) * (rxM + 3.0d * ryM)));
        if (perM < 30.0d) {
            return p;
        }
        double target = wantM > 30.0d ? wantM : Math.max(2000.0d, perM);
        int laps = Math.max(1, (int) Math.ceil(target / perM));
        int steps = Math.max(24, (int) Math.round(perM / 3.0d));
        double prevLat = 0.0d, prevLon = 0.0d, acc = 0.0d;
        boolean first = true;
        outer:
        for (int lap = 0; lap < laps; lap++) {
            for (int s = 0; s < steps; s++) {
                double t = (lap * steps + s) * (2.0d * Math.PI / steps);
                double lat = cLat + (ryM * Math.sin(t)) / mPerLat;
                double lon = cLon + (rxM * Math.cos(t)) / mPerLon;
                if (!first) {
                    acc += dist(new double[]{prevLat, prevLon}, new double[]{lat, lon});
                }
                first = false;
                prevLat = lat;
                prevLon = lon;
                p.pts.add(new double[]{lat, lon});
                p.cum.add(Double.valueOf(acc));
                if (acc >= target) {
                    break outer;
                }
            }
        }
        p.length = acc;
        return p;
    }

    public static Path buildLoop(RoadGrid roadGrid, List<double[]> list, int i, int i2, double[] dArr, double d, Random random, StringBuilder sb) {
        List<double[]> list2 = list;
        int i3 = i2;
        StringBuilder sb2 = sb;
        if (roadGrid == null || list2 == null || list2.size() < 2 || dArr == null) {
            return null;
        }
        int size = list2.size();
        int[] iArr = {30, 60, 100};
        ArrayList arrayList = new ArrayList();
        arrayList.add(dArr);
        int i4 = 0;
        arrayList.add(new double[]{(list.get(i)[0] + list2.get(i3)[0]) / 2.0d, (list.get(i)[1] + list2.get(i3)[1]) / 2.0d});
        double d2 = 0.0d;
        double d3 = 0.0d;
        for (double[] dArr2 : list2) {
            d2 += dArr2[0];
            d3 += dArr2[1];
        }
        int i5 = size;
        arrayList.add(new double[]{d2 / list2.size(), d3 / list2.size()});
        RoadGrid roadGrid2 = roadGrid;
        int[] nearestMain = roadGrid2.nearestMain(dArr[0], dArr[1], 200);
        if (nearestMain != null) {
            arrayList.add(0, roadGrid2.toLL(nearestMain[0], nearestMain[1]));
            if (sb2 != null) {
                double dist = dist(dArr, (double[]) arrayList.get(0));
                sb2.append("起跑点吸附到主连通块（挪 ");
                sb2.append((int) dist);
                sb2.append(" m）");
            }
        } else if (sb2 != null) {
            sb2.append("⚠ 200 格内找不到主连通块的路");
        }
        while (i4 < 3) {
            int i6 = i5;
            int[][] iArr2 = new int[i6][];
            int i7 = 0;
            while (i7 < i6) {
                int[][] iArr3 = iArr2;
                int i8 = i7;
                int[] cell = roadGrid2.toCell(list2.get(i7)[0], list2.get(i7)[1]);
                int[] snap = roadGrid2.snap(cell[0], cell[1], iArr[i4]);
                if (snap != null) {
                    cell = snap;
                }
                iArr3[i8] = cell;
                i7 = i8 + 1;
                iArr2 = iArr3;
            }
            int[][] iArr4 = iArr2;
            if (iArr4[i] != null && iArr4[i3] != null) {
                int i9 = 0;
                while (i9 < arrayList.size()) {
                    int[][] iArr5 = iArr4;
                    Path tryLoop = tryLoop(roadGrid2, list2, iArr5, i, i3, (double[]) arrayList.get(i9), d, random, i4, i9, sb2);
                    if (tryLoop != null) {
                        return tryLoop;
                    }
                    i9++;
                    roadGrid2 = roadGrid;
                    list2 = list;
                    i3 = i2;
                    sb2 = sb;
                    iArr4 = iArr5;
                }
            }
            i4++;
            roadGrid2 = roadGrid;
            list2 = list;
            i3 = i2;
            sb2 = sb;
            i5 = i6;
        }
        return null;
    }

    public static Path buildStreet(RoadGrid roadGrid, List<double[]> list, int i, int i2, double d, Random random, StringBuilder sb) {
        char c;
        int i3;
        int i4 = i;
        if (roadGrid == null || list == null || list.size() < 2) {
            return null;
        }
        int size = list.size();
        int[][] iArr = new int[size][];
        char c2 = 0;
        int i5 = 0;
        while (i5 < size) {
            int i6 = i5;
            int[] cell = roadGrid.toCell(list.get(i5)[c2], list.get(i5)[1]);
            int[] snap = roadGrid.snap(cell[0], cell[1], 30);
            if (snap != null) {
                cell = snap;
            }
            iArr[i6] = cell;
            i5 = i6 + 1;
            c2 = 0;
        }
        if (iArr[i4] == null || iArr[i2] == null) {
            return null;
        }
        HashMap hashMap = new HashMap();
        HashMap hashMap2 = new HashMap();
        ArrayList arrayList = new ArrayList();
        arrayList.add(iArr[i4]);
        arrayList.add(iArr[i2]);
        double legLen = legLen(roadGrid, iArr[i4], iArr[i2], hashMap, hashMap2);
        if (legLen < 0.0d) {
            return null;
        }
        int i7 = 0;
        while (true) {
            if (legLen >= 0.92d * d) {
                c = 1;
                break;
            }
            c = 1;
            if (arrayList.size() >= 8) {
                break;
            }
            int i8 = i7 + 1;
            if (i7 >= 10) {
                break;
            }
            int i9 = -1;
            int[][] iArr2 = iArr;
            double abs = Math.abs(legLen - d);
            int i10 = 0;
            int i11 = -1;
            double d2 = legLen;
            while (i10 < 5) {
                int i12 = i10;
                int nextInt = random.nextInt(size);
                if (nextInt == i4 || nextInt == i2 || iArr2[nextInt] == null) {
                    i3 = size;
                } else {
                    Iterator it = arrayList.iterator();
                    while (true) {
                        if (it.hasNext()) {
                            i3 = size;
                            if (((int[]) it.next()) == iArr2[nextInt]) {
                                break;
                            }
                            size = i3;
                        } else {
                            i3 = size;
                            int i13 = 1;
                            while (i13 < arrayList.size()) {
                                int i14 = i13 - 1;
                                int i15 = i9;
                                int i16 = nextInt;
                                double legLen2 = legLen(roadGrid, (int[]) arrayList.get(i14), iArr2[i16], hashMap, hashMap2);
                                double legLen3 = legLen(roadGrid, iArr2[i16], (int[]) arrayList.get(i13), hashMap, hashMap2);
                                if (legLen2 >= 0.0d && legLen3 >= 0.0d) {
                                    double legLen4 = (legLen - legLen(roadGrid, (int[]) arrayList.get(i14), (int[]) arrayList.get(i13), hashMap, hashMap2)) + legLen2 + legLen3;
                                    if (legLen4 <= 5000.0d) {
                                        double abs2 = Math.abs(legLen4 - d);
                                        if (abs2 < abs - 1.0E-6d) {
                                            d2 = legLen4;
                                            i11 = i16;
                                            abs = abs2;
                                            i9 = i13;
                                            i13++;
                                            nextInt = i16;
                                        }
                                    }
                                }
                                i9 = i15;
                                i13++;
                                nextInt = i16;
                            }
                        }
                    }
                }
                i10 = i12 + 1;
                i4 = i;
                size = i3;
            }
            int i17 = size;
            if (i9 < 0) {
                break;
            }
            arrayList.add(i9, iArr2[i11]);
            i4 = i;
            i7 = i8;
            legLen = d2;
            iArr = iArr2;
            size = i17;
        }
        ArrayList arrayList2 = new ArrayList();
        int i18 = 0;
        while (true) {
            int i19 = i18 + 1;
            if (i19 >= arrayList.size()) {
                if (arrayList2.size() < 2) {
                    return null;
                }
                double d3 = list.get(i)[0];
                double d4 = list.get(i)[c];
                double[] dArr = new double[2];
                dArr[0] = d3;
                dArr[c] = d4;
                arrayList2.set(0, dArr);
                int size2 = arrayList2.size() - 1;
                double d5 = list.get(i2)[0];
                double d6 = list.get(i2)[c];
                double[] dArr2 = new double[2];
                dArr2[0] = d5;
                dArr2[c] = d6;
                arrayList2.set(size2, dArr2);
                List<double[]> chaikin = chaikin(arrayList2, 3);
                Path path = new Path();
                path.pts.add(chaikin.get(0));
                path.cum.add(Double.valueOf(0.0d));
                double d7 = 0.0d;
                for (int i20 = 1; i20 < chaikin.size(); i20++) {
                    d7 += dist(chaikin.get(i20 - 1), chaikin.get(i20));
                    path.pts.add(chaikin.get(i20));
                    path.cum.add(Double.valueOf(d7));
                }
                path.length = d7;
                if (sb != null) {
                    sb.append("街道链 ");
                    sb.append(arrayList.size());
                    sb.append(" 点，单程 ");
                    sb.append((int) d7);
                    sb.append(" 米（目标 ");
                    sb.append((int) d);
                    sb.append("）");
                }
                return path;
            }
            List<int[]> astarCached = astarCached(roadGrid, (int[]) arrayList.get(i18), (int[]) arrayList.get(i19), hashMap);
            if (astarCached == null) {
                return null;
            }
            List<int[]> collapse = RoadGrid.collapse(astarCached);
            for (int i21 = 0; i21 < collapse.size(); i21++) {
                if (i18 <= 0 || i21 != 0) {
                    int[] iArr3 = collapse.get(i21);
                    arrayList2.add(roadGrid.toLL(iArr3[0], iArr3[c]));
                }
            }
            i18 = i19;
        }
    }

    public static List<double[]> chaikin(List<double[]> list, int i) {
        int i2 = 0;
        List<double[]> list2 = list;
        int i3 = 0;
        while (i3 < i && list2.size() >= 3) {
            ArrayList arrayList = new ArrayList();
            arrayList.add(list2.get(i2));
            int i4 = 0;
            // jadx 把退出条件丢了：`while (true) { i5 = i4+1; if (i5 < size) { … } }` → 死循环
            while (i4 + 1 < list2.size()) {
                int i5 = i4 + 1;
                {
                    double[] dArr = list2.get(i4);
                    double[] dArr2 = list2.get(i5);
                    arrayList.add(new double[]{(dArr[i2] * 0.75d) + (dArr2[i2] * 0.25d), (dArr[1] * 0.75d) + (dArr2[1] * 0.25d)});
                    arrayList.add(new double[]{(dArr[0] * 0.25d) + (dArr2[0] * 0.75d), (dArr[1] * 0.25d) + (dArr2[1] * 0.75d)});
                    i4 = i5;
                    i2 = 0;
                }
            }
            arrayList.add(list2.get(list2.size() - 1));
            i3++;
            list2 = arrayList;
            i2 = 0;
        }
        return list2;
    }

    private static double[] cr(double[] dArr, double[] dArr2, double[] dArr3, double[] dArr4, double d) {
        double d2 = d * d;
        double d3 = d2 * d;
        double[] dArr5 = new double[2];
        int i = 0;
        for (int i2 = 2; i < i2; i2 = 2) {
            double d4 = dArr2[i];
            double d5 = dArr[i];
            double[] dArr6 = dArr5;
            double d6 = dArr3[i];
            double d7 = dArr4[i];
            dArr6[i] = ((d4 * 2.0d) + (((-d5) + d6) * d) + (((((2.0d * d5) - (5.0d * d4)) + (4.0d * d6)) - d7) * d2) + (((((-d5) + (d4 * 3.0d)) - (d6 * 3.0d)) + d7) * d3)) * 0.5d;
            i++;
            dArr5 = dArr6;
        }
        return dArr5;
    }

    private static double degPerMeterLat(double d) {
        return 8.98311174991017E-6d;
    }

    private static double degPerMeterLon(double d) {
        return 1.0d / (Math.cos(Math.toRadians(d)) * 111320.0d);
    }

    public static double dist(double[] dArr, double[] dArr2) {
        double radians = Math.toRadians(dArr2[0] - dArr[0]);
        double d = radians / 2.0d;
        double radians2 = Math.toRadians(dArr2[1] - dArr[1]) / 2.0d;
        return 1.2742E7d * Math.asin(Math.min(1.0d, Math.sqrt((Math.sin(d) * Math.sin(d)) + (Math.cos(Math.toRadians(dArr[0])) * Math.cos(Math.toRadians(dArr2[0])) * Math.sin(radians2) * Math.sin(radians2)))));
    }

    public static void extendEnds(Path path, Random random) {
        if (path == null || path.pts.size() < 3) {
            return;
        }
        List<double[]> list = path.pts;
        double[] dArr = list.get(0);
        double[] dArr2 = list.get(1);
        double dist = dist(dArr, dArr2);
        if (dist > 1.0E-6d) {
            double nextDouble = ((random.nextDouble() * 20.0d) + 20.0d) / dist;
            double d = dArr[0];
            double d2 = d + ((d - dArr2[0]) * nextDouble);
            double d3 = dArr[1];
            list.add(0, new double[]{d2, d3 + ((d3 - dArr2[1]) * nextDouble)});
        }
        int size = list.size();
        double[] dArr3 = list.get(size - 1);
        double[] dArr4 = list.get(size - 2);
        double dist2 = dist(dArr4, dArr3);
        if (dist2 > 1.0E-6d) {
            double nextDouble2 = ((random.nextDouble() * 20.0d) + 20.0d) / dist2;
            double d4 = dArr3[0];
            double d5 = d4 + ((d4 - dArr4[0]) * nextDouble2);
            double d6 = dArr3[1];
            list.add(new double[]{d5, d6 + ((d6 - dArr4[1]) * nextDouble2)});
        }
        path.cum.clear();
        double d7 = 0.0d;
        path.cum.add(Double.valueOf(0.0d));
        for (int i = 1; i < list.size(); i++) {
            d7 += dist(list.get(i - 1), list.get(i));
            path.cum.add(Double.valueOf(d7));
        }
        path.length = d7;
    }

    private static Long key(int[] iArr, int[] iArr2) {
        return Long.valueOf(iArr2[1] | (iArr[0] << 40) | (iArr[1] << 20) | (iArr2[0] << 10));
    }

    private static double legLen(RoadGrid roadGrid, int[] iArr, int[] iArr2, HashMap<Long, List<int[]>> hashMap, HashMap<Long, Double> hashMap2) {
        List<int[]> astarCached = astarCached(roadGrid, iArr, iArr2, hashMap);
        if (astarCached == null) {
            return -1.0d;
        }
        double d = 0.0d;
        for (int i = 1; i < astarCached.size(); i++) {
            int i2 = i - 1;
            int i3 = astarCached.get(i)[0] - astarCached.get(i2)[0];
            int i4 = astarCached.get(i)[1] - astarCached.get(i2)[1];
            d += Math.sqrt((i3 * i3) + (i4 * i4));
        }
        double metersPerCell = d * roadGrid.metersPerCell();
        hashMap2.put(key(iArr, iArr2), Double.valueOf(metersPerCell));
        return metersPerCell;
    }

    private static double[] offsetFrom(double[] dArr, double[] dArr2, Random random, double d) {
        double atan2 = Math.atan2(dArr[0] - dArr2[0], dArr[1] - dArr2[1]) + ((random.nextDouble() - 0.5d) * 1.4d);
        return new double[]{dArr[0] + (Math.sin(atan2) * d * degPerMeterLat(dArr[0])), dArr[1] + (Math.cos(atan2) * d * degPerMeterLon(dArr[0]))};
    }

    private static boolean sameCell(int[] iArr, int[] iArr2) {
        return iArr != null && iArr2 != null && iArr[0] == iArr2[0] && iArr[1] == iArr2[1];
    }

    public static void setCampusZone(List<double[]> list) {
        CAMPUS_ZONE = (list == null || list.size() < 3) ? null : new ArrayList(list);
    }

    private static List<double[]> smooth(List<double[]> list, int i) {
        List<double[]> list2 = list;
        int i2 = 0;
        while (i2 < i) {
            ArrayList arrayList = new ArrayList(list2.size());
            arrayList.add(list2.get(0));
            int i3 = 1;
            while (i3 < list2.size() - 1) {
                double[] dArr = list2.get(i3 - 1);
                double[] dArr2 = list2.get(i3);
                i3++;
                double[] dArr3 = list2.get(i3);
                arrayList.add(new double[]{((dArr[0] + (dArr2[0] * 2.0d)) + dArr3[0]) / 4.0d, ((dArr[1] + (dArr2[1] * 2.0d)) + dArr3[1]) / 4.0d});
            }
            if (list2.size() > 1) {
                arrayList.add(list2.get(list2.size() - 1));
            }
            i2++;
            list2 = arrayList;
        }
        return list2;
    }

    /* JADX WARN: Multi-variable type inference failed */
    /* JADX WARN: Removed duplicated region for block: B:17:0x0109  */
    /* JADX WARN: Removed duplicated region for block: B:26:0x013b A[SYNTHETIC] */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
    */
    private static Path tryLoop(RoadGrid roadGrid, List<double[]> list, int[][] iArr, int i, int i2, double[] dArr, double d, Random random, int i3, int i4, StringBuilder sb) {
        Path path;
        int[] iArr2;
        char c;
        int[] iArr3;
        int[] iArr4;
        ArrayList arrayList;
        int i5;
        double d2;
        int i6;
        int i7;
        int intValue;
        double legLen;
        int i8 = i;
        int i9 = i2;
        int size = list.size();
        char c2 = 0;
        int[] cell = roadGrid.toCell(dArr[0], dArr[1]);
        int[] snapMain = roadGrid.snapMain(cell[0], cell[1], 200);
        if (snapMain == null) {
            snapMain = roadGrid.snap(cell[0], cell[1], (i3 * 30) + 40);
        }
        Path path2 = null;
        if (snapMain == null) {
            return null;
        }
        if (sameCell(snapMain, iArr[i8]) || sameCell(snapMain, iArr[i9])) {
            int[] iArr5 = null;
            int i10 = 2;
            for (int i11 = 40; i10 < i11 && iArr5 == null; i11 = 40) {
                Path path3 = path2;
                int i12 = 0;
                while (true) {
                    if (i12 >= 24) {
                        iArr4 = snapMain;
                        break;
                    }
                    double d3 = ((i12 * 3.141592653589793d) * 2.0d) / 24.0d;
                    iArr4 = snapMain;
                    double d4 = i10;
                    int round = snapMain[c2] + ((int) Math.round(Math.cos(d3) * d4));
                    int round2 = iArr4[1] + ((int) Math.round(Math.sin(d3) * d4));
                    if (roadGrid.road(round, round2)) {
                        int[] iArr6 = {round, round2};
                        if (!sameCell(iArr6, iArr[i8]) && !sameCell(iArr6, iArr[i9])) {
                            iArr5 = iArr6;
                            break;
                        }
                    }
                    i12++;
                    snapMain = iArr4;
                    c2 = 0;
                }
                i10++;
                path2 = path3;
                snapMain = iArr4;
                c2 = 0;
            }
            path = path2;
            iArr2 = snapMain;
            c = 1;
            if (iArr5 != null) {
                iArr3 = iArr5;
                HashMap hashMap = new HashMap();
                HashMap hashMap2 = new HashMap();
                arrayList = new ArrayList();
                arrayList.add(iArr3);
                arrayList.add(iArr[i8]);
                arrayList.add(iArr[i9]);
                arrayList.add(iArr3);
                i5 = 0;
                d2 = 0.0d;
                while (true) {
                    i6 = i5 + 1;
                    if (i6 >= arrayList.size()) {
                        legLen = legLen(roadGrid, (int[]) arrayList.get(i5), (int[]) arrayList.get(i6), hashMap, hashMap2);
                        if (legLen < 0.0d) {
                            if (sb != null) {
                                sb.setLength(0);
                            }
                            if (sb != null) {
                                sb.append("A* 不通（吸附半径第 ");
                                sb.append(i3 + 1);
                                sb.append(" 轮）");
                            }
                            return path;
                        }
                        d2 += legLen;
                        i5 = i6;
                    } else {
                        double max = Math.max(d, 2200.0d);
                        int i13 = 0;
                        while (d2 < max) {
                            double d5 = max;
                            if (arrayList.size() >= 8) {
                                break;
                            }
                            int i14 = i13 + 1;
                            if (i13 >= 12) {
                                break;
                            }
                            double d6 = Double.MAX_VALUE;
                            double d7 = d2;
                            double d8 = d7;
                            double d9 = Double.MAX_VALUE;
                            int i15 = 0;
                            int i16 = -1;
                            int i17 = -1;
                            int i18 = -1;
                            int i19 = -1;
                            while (i15 < 6) {
                                int i20 = i15;
                                int nextInt = random.nextInt(size);
                                if (nextInt != i8 && nextInt != i9 && iArr[nextInt] != null) {
                                    Iterator it = arrayList.iterator();
                                    while (true) {
                                        if (it.hasNext()) {
                                            if (((int[]) it.next()) == iArr[nextInt]) {
                                                break;
                                            }
                                        } else {
                                            int i21 = 1;
                                            while (i21 <= arrayList.size() - 1 && i21 < arrayList.size()) {
                                                int i22 = i21 - 1;
                                                int i23 = size;
                                                int i24 = nextInt;
                                                double legLen2 = legLen(roadGrid, (int[]) arrayList.get(i22), iArr[i24], hashMap, hashMap2);
                                                if (legLen2 >= 0.0d) {
                                                    double legLen3 = legLen(roadGrid, iArr[i24], (int[]) arrayList.get(i21), hashMap, hashMap2);
                                                    if (legLen3 >= 0.0d) {
                                                        double legLen4 = legLen(roadGrid, (int[]) arrayList.get(i22), (int[]) arrayList.get(i21), hashMap, hashMap2);
                                                        if (legLen4 >= 0.0d) {
                                                            double d10 = (d2 - legLen4) + legLen2 + legLen3;
                                                            if (d10 <= 8000.0d) {
                                                                double abs = Math.abs(d10 - d);
                                                                if (d10 <= 1.15d * d) {
                                                                    if (abs < d9 - 1.0E-6d) {
                                                                        i16 = i21;
                                                                        i19 = i24;
                                                                        d9 = abs;
                                                                        d8 = d10;
                                                                    }
                                                                } else if (abs < d6 - 1.0E-6d) {
                                                                    i17 = i21;
                                                                    i18 = i24;
                                                                    d6 = abs;
                                                                    d7 = d10;
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                i21++;
                                                nextInt = i24;
                                                size = i23;
                                            }
                                        }
                                    }
                                }
                                i15 = i20 + 1;
                                i8 = i;
                                i9 = i2;
                                size = size;
                            }
                            int i25 = size;
                            if (i16 < 0) {
                                i16 = i17;
                                d2 = d7;
                            } else {
                                i18 = i19;
                                d2 = d8;
                            }
                            if (i16 < 0) {
                                break;
                            }
                            arrayList.add(i16, iArr[i18]);
                            i8 = i;
                            i9 = i2;
                            i13 = i14;
                            max = d5;
                            size = i25;
                        }
                        ArrayList arrayList2 = new ArrayList();
                        ArrayList arrayList3 = new ArrayList();
                        int i26 = 0;
                        while (true) {
                            int i27 = i26 + 1;
                            if (i27 >= arrayList.size()) {
                                if (arrayList2.size() < 8) {
                                    return path;
                                }
                                for (int i28 = 0; i28 < arrayList.size(); i28++) {
                                    if (i28 != 0 && i28 != arrayList.size() - 1) {
                                        int i29 = arrayList.get(i28) == iArr[i] ? i : arrayList.get(i28) == iArr[i2] ? i2 : -1;
                                        if (i29 >= 0 && (intValue = ((Integer) arrayList3.get(i28 - 1)).intValue()) > 0 && intValue < arrayList2.size() - 1) {
                                            double[] dArr2 = list.get(i29);
                                            List<double[]> list2 = CAMPUS_ZONE;
                                            if (list2 != null) {
                                                dArr2 = RoadGrid.clampInto(dArr2[0], dArr2[c], list2);
                                            }
                                            double d11 = dArr2[0];
                                            double d12 = dArr2[c];
                                            double[] dArr3 = new double[2];
                                            dArr3[0] = d11;
                                            dArr3[c] = d12;
                                            arrayList2.set(intValue, dArr3);
                                        }
                                    }
                                }
                                if (arrayList2.size() >= 2) {
                                    i7 = 0;
                                    arrayList2.set(arrayList2.size() - 1, (double[]) arrayList2.get(0));
                                } else {
                                    i7 = 0;
                                }
                                List<double[]> chaikin = chaikin(arrayList2, 2);
                                Path path4 = new Path();
                                path4.pts.add(chaikin.get(i7));
                                path4.cum.add(Double.valueOf(0.0d));
                                double d13 = 0.0d;
                                for (int i30 = 1; i30 < chaikin.size(); i30++) {
                                    d13 += dist(chaikin.get(i30 - 1), chaikin.get(i30));
                                    path4.pts.add(chaikin.get(i30));
                                    path4.cum.add(Double.valueOf(d13));
                                }
                                path4.length = d13;
                                Audit audit = audit(path4);
                                if (!audit.ok) {
                                    if (sb != null) {
                                        sb.setLength(0);
                                        sb.append("候选被几何校验拒掉：");
                                        sb.append(audit.reason);
                                    }
                                    return path;
                                }
                                if (sb != null) {
                                    sb.append("闭环 ");
                                    sb.append(arrayList.size() - 1);
                                    sb.append(" 段，周长 ");
                                    sb.append((int) d13);
                                    sb.append(" 米（目标 ");
                                    sb.append((int) d);
                                    sb.append("；吸附半径第 ");
                                    sb.append(i3 + 1);
                                    sb.append(" 轮，起跑候选 #");
                                    sb.append(i4 + 1);
                                    sb.append("；");
                                    sb.append(audit);
                                    sb.append("）");
                                }
                                return path4;
                            }
                            List<int[]> astarCached = astarCached(roadGrid, (int[]) arrayList.get(i26), (int[]) arrayList.get(i27), hashMap);
                            if (astarCached == null) {
                                return path;
                            }
                            for (int i31 = 0; i31 < astarCached.size(); i31++) {
                                if (i26 <= 0 || i31 != 0) {
                                    arrayList2.add(roadGrid.toLL(astarCached.get(i31)[0], astarCached.get(i31)[c]));
                                }
                            }
                            arrayList3.add(Integer.valueOf(arrayList2.size() - 1));
                            i26 = i27;
                        }
                    }
                }
            }
        } else {
            path = null;
            iArr2 = snapMain;
            c = 1;
        }
        iArr3 = iArr2;
        HashMap hashMap3 = new HashMap();
        HashMap hashMap22 = new HashMap();
        arrayList = new ArrayList();
        arrayList.add(iArr3);
        arrayList.add(iArr[i8]);
        arrayList.add(iArr[i9]);
        arrayList.add(iArr3);
        i5 = 0;
        d2 = 0.0d;
        while (true) {
            i6 = i5 + 1;
            if (i6 >= arrayList.size()) {
                break;
            }
            d2 += legLen(roadGrid, (int[]) arrayList.get(i5), (int[]) arrayList.get(i6), hashMap3, hashMap22);
            i5 = i6;
        }
        return path;
    }
}
