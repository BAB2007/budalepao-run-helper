package com.ledao.univ;

import android.content.Context;
import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * RouteUsed —— 「上一场已经跑掉的那条线」的账本（一场一废）
 *
 * 通用版口径：成功跑完一场后路线存档清空，下一场重新画；本账本用于提示和抽点参考。
 *   1) 签章 sig     —— 整条折线按 0.11 m（1e-6 度）量化后的 64 位哈希；
 *   2) 报给服务端的两个打卡点 cp；
 *   3) 48 点粗样    —— 判断「下次画的是不是同一条路」用，不存全量；
 *   4) 里程 km + 时间 t。
 *
 * 下次画线时：
 *   · cp 里的那几个点抽点时优先避开（★ v5.0.20 起地图上不再单独标记，画出来都一样）；
 *   · 新线与粗样的平均距离 < 3 m、且长度差 < 50 m 仅作提示，v5.0.31 起不再拦截
 *     （有的学校点少、场地小，允许与上一场同点/同线）。
 *
 * 只有**成功**（服务端回 record_status=1 / 打卡踩满）才写。中途失败、自己退出都不写 ——
 * 一次网络抖动不该把画好的线白白废掉。
 *
 * 文件：/data/data/com.ledao.univ/files/route_used.txt（纯文本，坏了大不了当没有）
 */
public final class RouteUsed {

    private static final String TAG = "LedaoTester";
    private static final String NAME = "route_used.txt";
    private static final String MAGIC = "LDUSED1";
    /** 粗样点数：48 个点足够判断「是不是同一条路」 */
    private static final int COARSE_N = 48;
    /** 同一个点的判等半径（米） */
    public static final double SAME_POINT_M = 30.0d;
    /** 两条线算「同一条路」的平均距离门限（米） */
    public static final double SAME_LINE_M = 3.0d;
    /** 长度差超过这个数（米）就不算同一条路 */
    public static final double SAME_LEN_M = 50.0d;

    /** 上一场那一份账 */
    public static final class Rec {
        public long t;
        public double km;
        public int[] cp = new int[0];
        public String sig = "";
        public final List<double[]> pts = new ArrayList<double[]>();

        public boolean has() {
            return this.t > 0L && this.sig.length() > 0;
        }

        public String brief() {
            if (!has()) {
                return "";
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < this.cp.length; i++) {
                if (i > 0) {
                    sb.append('、');
                }
                sb.append('#').append(this.cp[i] + 1);
            }
            return String.format(Locale.US, "%.2f 公里 · %s", Double.valueOf(this.km),
                    sb.length() == 0 ? "没记打卡点" : sb.toString());
        }
    }

    private RouteUsed() {
    }

    private static File file(Context context) {
        return new File(context.getFilesDir(), NAME);
    }

    public static Rec load(Context context) {
        Rec rec = new Rec();
        File f = file(context);
        if (!f.exists() || f.length() <= 0L) {
            return rec;
        }
        BufferedReader br = null;
        try {
            br = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"), 8192);
            String l = br.readLine();
            if (l == null || !MAGIC.equals(l.trim())) {
                Log.i(TAG, "[作废] route_used.txt 头不对，当没有");
                return rec;
            }
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.length() == 0) {
                    continue;
                }
                if (line.charAt(0) == 'P' || line.charAt(0) == 'p') {
                    double[] q = parsePt(line);
                    if (q != null) {
                        rec.pts.add(q);
                    }
                    continue;
                }
                int eq = line.indexOf('=');
                if (eq <= 0) {
                    continue;
                }
                String k = line.substring(0, eq).trim();
                String v = line.substring(eq + 1).trim();
                if ("t".equals(k)) {
                    rec.t = parseLong(v);
                } else if ("km".equals(k)) {
                    rec.km = parseDouble(v);
                } else if ("cp".equals(k)) {
                    rec.cp = parseCp(v);
                } else if ("sig".equals(k)) {
                    rec.sig = v;
                }
            }
        } catch (Throwable th) {
            Log.i(TAG, "[作废] 读 route_used.txt 失败：" + Err.one(th));
        } finally {
            close(br);
        }
        return rec;
    }

    /** 成功跑完一场 → 记账。pts 传整条路线（会自己抽粗样），cp 传报给服务端的那两个 id */
    public static void mark(Context context, double km, int[] cp, List<double[]> pts) {
        Rec rec = new Rec();
        rec.t = System.currentTimeMillis();
        rec.km = km;
        rec.cp = cp == null ? new int[0] : cp.clone();
        rec.sig = sigOf(pts);
        Rec old = load(context);
        rec.pts.addAll(coarse(pts, COARSE_N));
        StringBuilder sb = new StringBuilder(1024);
        sb.append(MAGIC).append('\n');
        sb.append("t=").append(rec.t).append('\n');
        sb.append("km=").append(String.format(Locale.US, "%.3f", Double.valueOf(km))).append('\n');
        sb.append("cp=");
        for (int i = 0; i < rec.cp.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(rec.cp[i]);
        }
        sb.append('\n');
        sb.append("sig=").append(rec.sig).append('\n');
        for (int i = 0; i < rec.pts.size(); i++) {
            sb.append("P ").append(String.format(Locale.US, "%.7f,%.7f",
                    Double.valueOf(rec.pts.get(i)[0]), Double.valueOf(rec.pts.get(i)[1]))).append('\n');
        }
        File tmp = new File(context.getFilesDir(), NAME + ".tmp");
        OutputStreamWriter w = null;
        try {
            w = new OutputStreamWriter(new FileOutputStream(tmp), "UTF-8");
            w.write(sb.toString());
            w.flush();
            w.close();
            w = null;
            File dst = file(context);
            if (dst.exists() && !dst.delete()) {
                Log.i(TAG, "[作废] 旧账删不掉，直接覆盖");
            }
            if (!tmp.renameTo(dst)) {
                Log.i(TAG, "[作废] 改名失败：" + dst.getAbsolutePath());
            }
        } catch (Throwable th) {
            Log.i(TAG, "[作废] 记账失败：" + Err.one(th));
        } finally {
            close(w);
            if (tmp.exists()) {
                tmp.delete();
            }
        }
        Log.i(TAG, "[作废] 这一场记下了：" + rec.brief() + " · 签章 " + rec.sig
                + " · 粗样 " + rec.pts.size() + " 点"
                + (old.has() ? "（上一份是 " + old.brief() + "）" : ""));
    }

    /** 把账本抹掉（换学校、手动清空时用） */
    public static void clear(Context context) {
        File f = file(context);
        if (f.exists() && !f.delete()) {
            Log.i(TAG, "[作废] 删不掉：" + f.getAbsolutePath());
        }
    }

    /**
     * 签章：每个点量化到 1e-6 度（≈0.11 m）后 FNV-1a 折成 64 位。
     * 同一条线画两遍、只要没挪动超过 0.11 m，签章就一样。
     */
    public static String sigOf(List<double[]> pts) {
        if (pts == null || pts.isEmpty()) {
            return "";
        }
        long h = -3750763034362895579L;   /* 0xcbf29ce484222325L */
        for (int i = 0; i < pts.size(); i++) {
            double[] q = pts.get(i);
            if (q == null || q.length < 2) {
                continue;
            }
            h = (h ^ Math.round(q[0] * 1000000.0d)) * 1099511628211L;
            h = (h ^ Math.round(q[1] * 1000000.0d)) * 1099511628211L;
        }
        return String.format(Locale.US, "%016x", Long.valueOf(h));
    }

    /** 均匀抽 n 个点当粗样（首尾一定留） */
    public static List<double[]> coarse(List<double[]> pts, int n) {
        ArrayList<double[]> out = new ArrayList<double[]>();
        if (pts == null || pts.isEmpty() || n <= 0) {
            return out;
        }
        int size = pts.size();
        if (size <= n) {
            for (int i = 0; i < size; i++) {
                double[] q = pts.get(i);
                if (q != null && q.length >= 2) {
                    out.add(new double[]{q[0], q[1]});
                }
            }
            return out;
        }
        for (int k = 0; k < n; k++) {
            int i = (int) Math.round((k * (size - 1)) / (double) (n - 1));
            double[] q = pts.get(Math.max(0, Math.min(size - 1, i)));
            if (q != null && q.length >= 2) {
                out.add(new double[]{q[0], q[1]});
            }
        }
        return out;
    }

    /** 新线跟上一场那条的平均距离（米）：上一场粗样每个点到新线的最近距离取平均 */
    public static double avgDistM(Rec rec, List<double[]> now) {
        if (rec == null || rec.pts.isEmpty() || now == null || now.isEmpty()) {
            return Double.MAX_VALUE;
        }
        double sum = 0.0d;
        for (int i = 0; i < rec.pts.size(); i++) {
            double[] a = rec.pts.get(i);
            double best = Double.MAX_VALUE;
            for (int j = 0; j < now.size(); j++) {
                double[] b = now.get(j);
                if (b == null || b.length < 2) {
                    continue;
                }
                double d = SketchPlan.distM(a[0], a[1], b[0], b[1]);
                if (d < best) {
                    best = d;
                }
            }
            sum += best;
        }
        return sum / rec.pts.size();
    }

    /** 两组打卡点是不是同一对（跟顺序无关） */
    public static boolean samePair(int[] a, int[] b) {
        if (a == null || b == null) {
            return false;
        }
        if (a.length != b.length) {
            return false;
        }
        if (a.length == 0) {
            return false;
        }
        for (int i = 0; i < a.length; i++) {
            boolean found = false;
            for (int j = 0; j < b.length; j++) {
                if (a[i] == b[j]) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                return false;
            }
        }
        return true;
    }

    public static boolean in(int[] arr, int v) {
        if (arr == null) {
            return false;
        }
        for (int i = 0; i < arr.length; i++) {
            if (arr[i] == v) {
                return true;
            }
        }
        return false;
    }

    private static double[] parsePt(String line) {
        try {
            int sp = line.indexOf(' ');
            if (sp <= 0) {
                return null;
            }
            String body = line.substring(sp + 1).trim();
            int comma = body.indexOf(',');
            if (comma <= 0) {
                return null;
            }
            double lat = Double.parseDouble(body.substring(0, comma).trim());
            double lon = Double.parseDouble(body.substring(comma + 1).trim());
            if (Double.isNaN(lat) || Double.isNaN(lon)) {
                return null;
            }
            return new double[]{lat, lon};
        } catch (Throwable th) {
            return null;
        }
    }

    private static int[] parseCp(String v) {
        if (v == null || v.length() == 0) {
            return new int[0];
        }
        String[] parts = v.split(",");
        ArrayList<Integer> list = new ArrayList<Integer>();
        for (int i = 0; i < parts.length; i++) {
            try {
                list.add(Integer.valueOf(Integer.parseInt(parts[i].trim())));
            } catch (Throwable unused) {
            }
        }
        int[] out = new int[list.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = list.get(i).intValue();
        }
        return out;
    }

    private static long parseLong(String v) {
        try {
            return Long.parseLong(v.trim());
        } catch (Throwable th) {
            return 0L;
        }
    }

    private static double parseDouble(String v) {
        try {
            return Double.parseDouble(v.trim());
        } catch (Throwable th) {
            return 0.0d;
        }
    }

    private static void close(java.io.Closeable c) {
        if (c != null) {
            try {
                c.close();
            } catch (Throwable unused) {
            }
        }
    }
}
