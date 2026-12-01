package com.ledao.univ;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * SketchPlan —— 把手指在屏幕上画的那几笔变成一条「能跑、能上报、能踩点」的完整路线
 *
 * 输入是原始笔迹（每笔一串 lat/lon，手指抬起就断开），输出跟 RouteGen.Path 同构：
 *   pts（每 5 m 一个点）+ cum（累计里程）+ length
 * 另外给出每条路段的瞬时速度 speed[]，直接喂 CadencePlan 出步频。
 *
 * 七道工序：
 *   1. 去重      1.2 m 内的点算同一个
 *   2. 补缝      两笔之间或采样缺口 > 55 m 就按 5 m 插点（协议不收超长间隔）
 *   3. 简化      RDP，3 m 容差 —— 手指抖动全在这里丢掉
 *   4. 重采样     固定 5 m 步长，长度统计才稳
 *   5. 闭合成环   首尾 <2 m 直接算闭合；<45 m 或 <12% 长度就直线接上；
 *                差得多就「原路返回 + 10 m 横向偏移」，画一条直线也能得到一条窄长环
 *   6. 补到目标   不够 min_distance 就整圈重跑，每圈 ±2.5 m 抖动（不会两条轨迹严丝合缝）
 *   7. 踩点      每个打卡点找线上最近点，25 m 以内就把那个点换成打卡点本身，保证真经过
 *
 * 最后按 1000/秒每公里 的配速铺速度曲线：前 12% 热身慢 12%，后 8% 收尾慢 6%，
 * 转角按夹角降 6%~14%，再叠 ±2% 的呼吸起伏，5 点滑动平均抹平突变 —— 不是每段跳一个值。
 */
public final class SketchPlan {

    public static final double RESAMPLE_M = 5.0d;
    public static final double SIMPLIFY_M = 3.0d;
    public static final double MAX_GAP_M = 55.0d;
    public static final double CP_SNAP_M = 25.0d;
    public static final double MIN_LEN_M = 150.0d;
    public static final int MAX_LOOPS = 10;

    public static final class Result {
        public final List<double[]> pts;
        public final double[] cum;
        public final double[] speed;
        public final double length;
        public final int cpTotal;
        public final int cpHit;
        public final int loops;
        public final double maxGap;

        Result(List<double[]> p, double[] c, double[] s, double len, int ct, int ch, int lp, double mg) {
            this.pts = p;
            this.cum = c;
            this.speed = s;
            this.length = len;
            this.cpTotal = ct;
            this.cpHit = ch;
            this.loops = lp;
            this.maxGap = mg;
        }

        public boolean ok() {
            return pts.size() >= 2 && length >= MIN_LEN_M;
        }

        public RouteGen.Path toPath() {
            RouteGen.Path path = new RouteGen.Path();
            path.pts.addAll(pts);
            for (int i = 0; i < cum.length; i++) {
                path.cum.add(Double.valueOf(cum[i]));
            }
            path.length = length;
            return path;
        }

        public String info() {
            StringBuilder sb = new StringBuilder();
            sb.append(String.format(Locale.US, "%.2f 公里 · %d 点", length / 1000.0d, pts.size()));
            if (loops > 1) {
                sb.append(String.format(Locale.US, " · 补了 %d 圈", loops - 1));
            }
            if (cpTotal > 0) {
                sb.append(String.format(Locale.US, " · 打卡点 %d/%d", cpHit, cpTotal));
            }
            if (maxGap > MAX_GAP_M + 1.0d) {
                sb.append(String.format(Locale.US, " · 最大间隔 %.0f m", maxGap));
            }
            return sb.toString();
        }

        /** 起点坐标，起跑时要用 */
        public double[] start() {
            return pts.isEmpty() ? new double[]{0.0d, 0.0d} : pts.get(0);
        }
    }

    public static Result build(List<double[]> stroke, List<double[]> cps, double targetM,
                               double capM, double secPerKm, long seed) {
        ArrayList<double[]> raw = new ArrayList<double[]>();
        if (stroke != null) {
            for (int i = 0; i < stroke.size(); i++) {
                double[] q = stroke.get(i);
                if (q == null || q.length < 2) {
                    continue;
                }
                raw.add(new double[]{q[0], q[1]});
            }
        }
        if (raw.size() < 2) {
            return new Result(new ArrayList<double[]>(), new double[0], new double[0], 0.0d,
                    cps == null ? 0 : cps.size(), 0, 0, 0.0d);
        }

        List<double[]> p = dedup(raw);
        p = fillGaps(p);
        if (p.size() >= 3) {
            p = rdp(p, SIMPLIFY_M);
        }
        p = resample(p, RESAMPLE_M);
        p = closeLoop(p);
        p = fillGaps(p);
        p = resample(p, RESAMPLE_M);

        int[] lp = new int[1];
        double len0 = totalLen(p);
        if (len0 < MIN_LEN_M) {
            return new Result(p, cumOf(p), new double[p.size()], len0,
                    cps == null ? 0 : cps.size(), 0, 1, maxGap(p));
        }
        if (targetM > len0) {
            p = grow(p, targetM, seed, lp);
        } else if (capM > 0.0d && len0 > capM) {
            p = truncate(p, capM);
        }
        p = fillGaps(p);
        p = resample(p, RESAMPLE_M);

        int[] hit = new int[]{0};
        if (cps != null && !cps.isEmpty()) {
            p = snapCps(p, cps, hit);
        }
        double[] cum = cumOf(p);
        double length = cum.length == 0 ? 0.0d : cum[cum.length - 1];
        double[] speed = speedCurve(p, cum, secPerKm);
        return new Result(p, cum, speed, length,
                cps == null ? 0 : cps.size(), hit[0], Math.max(1, lp[0]), maxGap(p));
    }

    /* ───────────────────────── 严格模式：只跑你画的那条 ─────────────────────────
     *
     * build() 是「凑出一条能跑的路线」—— 会补圈、会自己闭合、会把采样点硬拽到打卡点上。
     * 通用版现在的口径相反：线就是线，不补、不闭合、不拽点，只做去重/补缝/抽稀/重采样，
     * 偏差控制在 1 m 量级；不达标就**拦下来**，让人重画（绝不偷偷改成另一条路）。
     *
     * 抽稀容差 0.8 m、重采样 2 m：一条 3 km 的线约 1500 点，弦误差 ~0.1 m 级。
     */

    /** 严格模式的抽稀容差（米）—— 比 build() 的 3 m 小得多，代价是点数多 */
    public static final double STRICT_SIMPLIFY_M = 0.8d;
    /** 严格模式的重采样步长（米）—— 2 m 一步，折线基本等于原笔迹 */
    public static final double STRICT_RESAMPLE_M = 2.0d;
    /** 打卡点「已经踩到」的判定半径（米）；引擎判 30 m，这里留 2 m 余量 */
    public static final double CP_REACH_M = 28.0d;

    /** 严格模式的结果：why == null 才算通过 */
    public static final class Strict {
        public final List<double[]> pts;
        public final double length;
        public final String why;

        Strict(List<double[]> p, double len, String why) {
            this.pts = p;
            this.length = len;
            this.why = why;
        }

        public boolean ok() {
            return this.why == null && this.pts != null && this.pts.size() >= 2;
        }
    }

    /**
     * 只整理、不改形：去重 → 补缝 → 抽稀 → 重采样，然后按里程上下限判定。
     * 不合格就带 why 返回，由界面决定「禁止开跑」并说清原因。
     */
    public static Strict buildStrict(List<double[]> stroke, double minM, double maxM) {
        ArrayList<double[]> raw = new ArrayList<double[]>();
        if (stroke != null) {
            for (int i = 0; i < stroke.size(); i++) {
                double[] q = stroke.get(i);
                if (q == null || q.length < 2) {
                    continue;
                }
                raw.add(new double[]{q[0], q[1]});
            }
        }
        if (raw.size() < 2) {
            return new Strict(new ArrayList<double[]>(), 0.0d, "还没画线");
        }
        List<double[]> p = dedup(raw);
        p = fillGaps(p);
        if (p.size() >= 3) {
            p = rdp(p, STRICT_SIMPLIFY_M);
        }
        p = resample(p, STRICT_RESAMPLE_M);
        double len = totalLen(p);
        if (minM > 0.0d && len < minM) {
            return new Strict(p, len, String.format(Locale.US,
                    "线只有 %.2f 公里，本校最低 %.2f 公里 —— 接着画长一点",
                    Double.valueOf(len / 1000.0d), Double.valueOf(minM / 1000.0d)));
        }
        if (maxM > 0.0d && len > maxM) {
            return new Strict(p, len, String.format(Locale.US,
                    "线有 %.2f 公里，超过本校上限 %.2f 公里 —— 删掉一截再完成",
                    Double.valueOf(len / 1000.0d), Double.valueOf(maxM / 1000.0d)));
        }
        return new Strict(p, len, null);
    }

    /** 一条折线到某个点的最近距离（米） */
    public static double closestM(List<double[]> line, double lat, double lon) {
        double best = Double.MAX_VALUE;
        if (line == null) {
            return best;
        }
        for (int i = 0; i < line.size(); i++) {
            double[] q = line.get(i);
            if (q == null || q.length < 2) {
                continue;
            }
            double d = distM(q[0], q[1], lat, lon);
            if (d < best) {
                best = d;
            }
        }
        return best;
    }

    /**
     * 线踩到了哪些打卡点 —— 按**沿线顺序**返回下标（越靠近起点越靠前）。
     * 变亮的判定和报点顺序都用这一份，界面跟跑起来之后服务端看到的一致。
     */
    public static int[] hitsAlong(List<double[]> line, List<double[]> cps, double radiusM) {
        if (line == null || cps == null || cps.isEmpty()) {
            return new int[0];
        }
        int n = cps.size();
        int[] at = new int[n];
        for (int c = 0; c < n; c++) {
            at[c] = -1;
            double[] cp = cps.get(c);
            if (cp == null || cp.length < 2) {
                continue;
            }
            for (int i = 0; i < line.size(); i++) {
                double[] q = line.get(i);
                if (q == null || q.length < 2) {
                    continue;
                }
                if (distM(q[0], q[1], cp[0], cp[1]) <= radiusM) {
                    at[c] = i;
                    break;
                }
            }
        }
        ArrayList<Integer> idx = new ArrayList<Integer>();
        for (int c = 0; c < n; c++) {
            if (at[c] >= 0) {
                idx.add(Integer.valueOf(c));
            }
        }
        /* 按第一次靠近的位置排序（插入排序，点数很少） */
        for (int i = 1; i < idx.size(); i++) {
            int v = idx.get(i).intValue();
            int j = i - 1;
            while (j >= 0 && at[idx.get(j).intValue()] > at[v]) {
                idx.set(j + 1, idx.get(j));
                j--;
            }
            idx.set(j + 1, Integer.valueOf(v));
        }
        int[] out = new int[idx.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = idx.get(i).intValue();
        }
        return out;
    }

    /** 一个坐标是否在跑区矩形里（tolM 是容差：线贴着边线走也算在区内） */
    public static boolean insideZone(double[] zone, double lat, double lon, double tolM) {
        if (zone == null || zone.length != 4) {
            return false;
        }
        double dLat = Math.max(0.0d, tolM) / 111320.0d;
        double k = Math.cos(Math.toRadians((zone[0] + zone[2]) * 0.5d));
        double dLon = Math.max(0.0d, tolM) / Math.max(1.0E-6d, 111320.0d * k);
        double top = zone[0] + dLat;
        double bottom = zone[2] - dLat;
        double left = zone[1] - dLon;
        double right = zone[3] + dLon;
        return lat <= top && lat >= bottom && lon >= left && lon <= right;
    }

    /** 两点间米数（等距近似，几公里内误差 < 0.1%） */
    public static double distM(double lat1, double lon1, double lat2, double lon2) {
        double dy = (lat2 - lat1) * 111320.0d;
        double dx = (lon2 - lon1) * 111320.0d * Math.cos(Math.toRadians((lat1 + lat2) * 0.5d));
        return Math.sqrt((dx * dx) + (dy * dy));
    }

    static double totalLen(List<double[]> pts) {
        double s = 0.0d;
        for (int i = 1; i < pts.size(); i++) {
            s += distM(pts.get(i - 1)[0], pts.get(i - 1)[1], pts.get(i)[0], pts.get(i)[1]);
        }
        return s;
    }

    static double maxGap(List<double[]> pts) {
        double m = 0.0d;
        for (int i = 1; i < pts.size(); i++) {
            m = Math.max(m, distM(pts.get(i - 1)[0], pts.get(i - 1)[1], pts.get(i)[0], pts.get(i)[1]));
        }
        return m;
    }

    static double[] cumOf(List<double[]> pts) {
        double[] c = new double[pts.size()];
        for (int i = 1; i < pts.size(); i++) {
            c[i] = c[i - 1] + distM(pts.get(i - 1)[0], pts.get(i - 1)[1], pts.get(i)[0], pts.get(i)[1]);
        }
        return c;
    }

    private static List<double[]> dedup(List<double[]> pts) {
        ArrayList<double[]> out = new ArrayList<double[]>();
        for (int i = 0; i < pts.size(); i++) {
            double[] q = pts.get(i);
            if (out.isEmpty()) {
                out.add(q);
                continue;
            }
            double[] last = out.get(out.size() - 1);
            if (distM(last[0], last[1], q[0], q[1]) >= 1.2d) {
                out.add(q);
            }
        }
        return out;
    }

    private static List<double[]> fillGaps(List<double[]> pts) {
        ArrayList<double[]> out = new ArrayList<double[]>();
        if (pts.isEmpty()) {
            return out;
        }
        out.add(pts.get(0));
        for (int i = 1; i < pts.size(); i++) {
            double[] a = pts.get(i - 1);
            double[] b = pts.get(i);
            double d = distM(a[0], a[1], b[0], b[1]);
            if (d > MAX_GAP_M) {
                int n = (int) Math.ceil(d / RESAMPLE_M);
                for (int j = 1; j < n; j++) {
                    double f = j / (double) n;
                    out.add(new double[]{a[0] + ((b[0] - a[0]) * f), a[1] + ((b[1] - a[1]) * f)});
                }
            }
            out.add(b);
        }
        return out;
    }

    /** Ramer-Douglas-Peucker，平面用米制近似 */
    private static List<double[]> rdp(List<double[]> pts, double eps) {
        int n = pts.size();
        if (n < 3) {
            return new ArrayList<double[]>(pts);
        }
        double lat0 = pts.get(0)[0];
        double kx = 111320.0d * Math.cos(Math.toRadians(lat0));
        double[] xs = new double[n];
        double[] ys = new double[n];
        for (int i = 0; i < n; i++) {
            xs[i] = pts.get(i)[1] * kx;
            ys[i] = pts.get(i)[0] * 111320.0d;
        }
        boolean[] keep = new boolean[n];
        keep[0] = true;
        keep[n - 1] = true;
        rdpRec(xs, ys, 0, n - 1, eps, keep);
        ArrayList<double[]> out = new ArrayList<double[]>();
        for (int i = 0; i < n; i++) {
            if (keep[i]) {
                out.add(pts.get(i));
            }
        }
        return out;
    }

    private static void rdpRec(double[] xs, double[] ys, int a, int b, double eps, boolean[] keep) {
        if (b - a < 2) {
            return;
        }
        double ax = xs[a];
        double ay = ys[a];
        double bx = xs[b];
        double by = ys[b];
        double dx = bx - ax;
        double dy = by - ay;
        double nn = Math.sqrt((dx * dx) + (dy * dy));
        double best = -1.0d;
        int bi = -1;
        for (int i = a + 1; i < b; i++) {
            double d;
            if (nn < 1.0E-9d) {
                double ex = xs[i] - ax;
                double ey = ys[i] - ay;
                d = Math.sqrt((ex * ex) + (ey * ey));
            } else {
                d = Math.abs((dy * (xs[i] - ax)) - (dx * (ys[i] - ay))) / nn;
            }
            if (d > best) {
                best = d;
                bi = i;
            }
        }
        if (bi > 0 && best > eps) {
            keep[bi] = true;
            rdpRec(xs, ys, a, bi, eps, keep);
            rdpRec(xs, ys, bi, b, eps, keep);
        }
    }

    private static List<double[]> resample(List<double[]> pts, double step) {
        ArrayList<double[]> out = new ArrayList<double[]>();
        if (pts.size() < 2) {
            out.addAll(pts);
            return out;
        }
        out.add(pts.get(0));
        double carry = 0.0d;
        for (int i = 1; i < pts.size(); i++) {
            double[] a = pts.get(i - 1);
            double[] b = pts.get(i);
            double seg = distM(a[0], a[1], b[0], b[1]);
            if (seg < 1.0E-6d) {
                continue;
            }
            double t = step - carry;
            while (t <= seg) {
                double f = t / seg;
                out.add(new double[]{a[0] + ((b[0] - a[0]) * f), a[1] + ((b[1] - a[1]) * f)});
                t += step;
            }
            carry = seg - (t - step);
        }
        double[] last = pts.get(pts.size() - 1);
        double[] tail = out.get(out.size() - 1);
        if (distM(tail[0], tail[1], last[0], last[1]) > step * 0.35d) {
            out.add(last);
        }
        return out;
    }

    /** i 点的法向单位偏移（米 → 度），用于回程偏移和补圈抖动 */
    private static double[] normalAt(List<double[]> pts, int i, double d) {
        int a = Math.max(0, i - 1);
        int b = Math.min(pts.size() - 1, i + 1);
        double lat = pts.get(i)[0];
        double k = Math.cos(Math.toRadians(lat));
        double ex = (pts.get(b)[1] - pts.get(a)[1]) * k;
        double ey = pts.get(b)[0] - pts.get(a)[0];
        double n = Math.sqrt((ex * ex) + (ey * ey));
        if (n < 1.0E-12d) {
            return new double[]{0.0d, 0.0d};
        }
        double nx = -ey / n;
        double ny = ex / n;
        return new double[]{(ny * d) / 111320.0d, (nx * d) / (111320.0d * k)};
    }

    private static List<double[]> closeLoop(List<double[]> pts) {
        if (pts.size() < 3) {
            return pts;
        }
        double[] first = pts.get(0);
        double[] last = pts.get(pts.size() - 1);
        double gap = distM(first[0], first[1], last[0], last[1]);
        if (gap < 2.0d) {
            return pts;
        }
        double len = totalLen(pts);
        ArrayList<double[]> out = new ArrayList<double[]>(pts);
        if (gap <= Math.max(45.0d, len * 0.12d)) {
            int n = (int) Math.max(1, Math.round(gap / RESAMPLE_M));
            for (int i = 1; i < n; i++) {
                double f = i / (double) n;
                out.add(new double[]{last[0] + ((first[0] - last[0]) * f), last[1] + ((first[1] - last[1]) * f)});
            }
            out.add(new double[]{first[0], first[1]});
            return out;
        }
        // 差得远：原路返回，去程右侧 10 m，形成窄长环
        for (int i = pts.size() - 1; i >= 0; i--) {
            double[] q = pts.get(i);
            double[] n = normalAt(pts, i, 10.0d);
            out.add(new double[]{q[0] + n[0], q[1] + n[1]});
        }
        return out;
    }

    private static List<double[]> grow(List<double[]> base, double targetM, long seed, int[] loopsOut) {
        Random rnd = new Random(seed);
        ArrayList<double[]> out = new ArrayList<double[]>(base);
        int loops = 1;
        while (totalLen(out) < targetM && loops < MAX_LOOPS) {
            for (int i = 1; i < base.size(); i++) {
                double[] q = base.get(i);
                double[] n = normalAt(base, i, (rnd.nextDouble() - 0.5d) * 5.0d);
                out.add(new double[]{q[0] + n[0], q[1] + n[1]});
            }
            loops++;
        }
        if (totalLen(out) > targetM + 40.0d) {
            out = new ArrayList<double[]>(truncate(out, targetM));
        }
        loopsOut[0] = loops;
        return out;
    }

    private static List<double[]> truncate(List<double[]> pts, double targetM) {
        ArrayList<double[]> out = new ArrayList<double[]>();
        if (pts.isEmpty()) {
            return out;
        }
        out.add(pts.get(0));
        double acc = 0.0d;
        for (int i = 1; i < pts.size(); i++) {
            double[] a = pts.get(i - 1);
            double[] b = pts.get(i);
            double d = distM(a[0], a[1], b[0], b[1]);
            if (acc + d >= targetM) {
                double f = (targetM - acc) / Math.max(1.0E-9d, d);
                out.add(new double[]{a[0] + ((b[0] - a[0]) * f), a[1] + ((b[1] - a[1]) * f)});
                return out;
            }
            acc += d;
            out.add(b);
        }
        return out;
    }

    /** 打卡点吸附：25 m 以内的采样点直接换成打卡点，保证轨迹真经过它 */
    private static List<double[]> snapCps(List<double[]> pts, List<double[]> cps, int[] hitOut) {
        ArrayList<double[]> out = new ArrayList<double[]>(pts);
        int hit = 0;
        for (int c = 0; c < cps.size(); c++) {
            double[] cp = cps.get(c);
            if (cp == null || cp.length < 2) {
                continue;
            }
            int bi = -1;
            double bd = Double.MAX_VALUE;
            for (int i = 0; i < out.size(); i++) {
                double d = distM(out.get(i)[0], out.get(i)[1], cp[0], cp[1]);
                if (d < bd) {
                    bd = d;
                    bi = i;
                }
            }
            if (bi < 0 || bd > CP_SNAP_M) {
                continue;
            }
            out.set(bi, new double[]{cp[0], cp[1]});
            hit++;
        }
        hitOut[0] = hit;
        return out;
    }

    private static double[] speedCurve(List<double[]> pts, double[] cum, double secPerKm) {
        int n = pts.size();
        double[] v = new double[n];
        if (n == 0) {
            return v;
        }
        double spk = secPerKm;
        if (spk < 150.0d) {
            spk = 150.0d;
        }
        if (spk > 470.0d) {
            spk = 470.0d;
        }
        double base = 1000.0d / spk;
        double total = cum.length == 0 ? 0.0d : cum[cum.length - 1];
        for (int i = 0; i < n; i++) {
            double t = total <= 1.0d ? 0.0d : cum[i] / total;
            double f = 1.0d;
            if (t < 0.12d) {
                f -= 0.12d * (1.0d - (t / 0.12d));
            }
            if (t > 0.92d) {
                f -= 0.06d * ((t - 0.92d) / 0.08d);
            }
            f *= turnFactor(pts, i);
            f += ((((i * 37) % 11) / 11.0d) - 0.5d) * 0.04d;
            v[i] = base * Math.max(0.55d, f);
        }
        double[] s = new double[n];
        for (int i = 0; i < n; i++) {
            double acc = 0.0d;
            int cnt = 0;
            for (int j = Math.max(0, i - 2); j <= Math.min(n - 1, i + 2); j++) {
                acc += v[j];
                cnt++;
            }
            s[i] = acc / cnt;
        }
        return s;
    }

    private static double turnFactor(List<double[]> pts, int i) {
        if (i <= 0 || i >= pts.size() - 1) {
            return 1.0d;
        }
        double[] a = pts.get(i - 1);
        double[] b = pts.get(i);
        double[] c = pts.get(i + 1);
        double k = Math.cos(Math.toRadians(b[0]));
        double ax = (b[1] - a[1]) * k;
        double ay = b[0] - a[0];
        double bx = (c[1] - b[1]) * k;
        double by = c[0] - b[0];
        double na = Math.sqrt((ax * ax) + (ay * ay));
        double nb = Math.sqrt((bx * bx) + (by * by));
        if (na < 1.0E-9d || nb < 1.0E-9d) {
            return 1.0d;
        }
        double cos = ((ax * bx) + (ay * by)) / (na * nb);
        if (cos > 0.7d) {
            return 1.0d;
        }
        if (cos > 0.0d) {
            return 0.94d;
        }
        return 0.86d;
    }
}
