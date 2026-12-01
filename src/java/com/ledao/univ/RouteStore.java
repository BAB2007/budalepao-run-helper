package com.ledao.univ;

import android.content.Context;
import android.util.Log;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * RouteStore —— 把「上一次规划」落到本机，退出/杀进程/重启再进来还是那一条
 *
 * 存三样东西：
 *   1) 手绘笔画（多条折线，经纬度）—— 再进「🗺 规划路线」接着改，不用从头画
 *   2) 必过打卡点下标（cps 里的序号）—— 只有点「🔄 换打卡点」才会变
 *   3) 点「完成」定下来的整条路线 + 里程/打卡统计 —— 主界面小地图直接铺出来
 *
 * 文件在 /data/data/com.ledao.univ/files/route_plan.bin，自造小二进制：
 *   int magic, int version,
 *   int 笔画数 { int 点数 { double lat, double lon } ... },
 *   int 必过个数 { int 下标 ... }, int 踩到, int 总数, double 公里,
 *   int 路线点数 { double lat, double lon ... }
 *
 * 全部先写 .tmp 再改名 —— 写到一半被杀也不会留个半截文件把地图搞花。
 */
public final class RouteStore {

    private static final String TAG = "LedaoTester";
    private static final String NAME = "route_plan.bin";
    private static final int MAGIC = 0x4C445232;   /* "LDR2" */
    /* v1: must 一组；v2: must（规划中）+ planMust（已定下来的那条），旧文件按 v1 读 */
    private static final int VER = 2;
    private static final int MAX_PTS = 400000;

    /** 一整套「上次规划」 */
    public static final class Saved {
        public final List<List<double[]>> strokes = new ArrayList<List<double[]>>();
        public final List<double[]> plan = new ArrayList<double[]>();
        /** 规划界面现在用的那一组（点「🔄 换打卡点」就换它） */
        public int[] must = new int[0];
        /** 已经点「完成」那条路线对应的那一组（小地图按它标红圈，改了没完成也不会串） */
        public int[] planMust = new int[0];
        public int cpHit;
        public int cpTotal;
        public double km;

        public boolean hasPlan() {
            return this.plan.size() >= 4;
        }

        public boolean hasStrokes() {
            return !this.strokes.isEmpty();
        }

        public boolean hasAny() {
            return hasPlan() || hasStrokes() || this.must.length > 0;
        }

        public String mustBrief() {
            return brief(this.must);
        }

        public String planMustBrief() {
            return brief(this.planMust);
        }

        private static String brief(int[] idx) {
            if (idx == null || idx.length == 0) {
                return "";
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < idx.length; i++) {
                if (i > 0) {
                    sb.append('、');
                }
                sb.append('#').append(idx[i] + 1);
            }
            return sb.toString();
        }
    }

    private RouteStore() {
    }

    private static File file(Context context) {
        return new File(context.getFilesDir(), NAME);
    }

    public static Saved load(Context context) {
        Saved out = new Saved();
        File f = file(context);
        if (!f.exists() || f.length() <= 0L) {
            return out;
        }
        DataInputStream in = null;
        try {
            in = new DataInputStream(new BufferedInputStream(new FileInputStream(f), 32768));
            if (in.readInt() != MAGIC) {
                throw new java.io.IOException("magic 不对");
            }
            int ver = in.readInt();
            if (ver != 1 && ver != VER) {
                throw new java.io.IOException("版本不对：" + ver);
            }
            int ns = in.readInt();
            if (ns < 0 || ns > 4000) {
                throw new java.io.IOException("笔画数越界：" + ns);
            }
            for (int k = 0; k < ns; k++) {
                int n = in.readInt();
                if (n < 0 || n > MAX_PTS) {
                    throw new java.io.IOException("点数越界：" + n);
                }
                ArrayList<double[]> one = new ArrayList<double[]>(n);
                for (int i = 0; i < n; i++) {
                    one.add(new double[]{in.readDouble(), in.readDouble()});
                }
                out.strokes.add(one);
            }
            int nm = in.readInt();
            if (nm < 0 || nm > 256) {
                throw new java.io.IOException("必过个数越界：" + nm);
            }
            int[] must = new int[nm];
            for (int i = 0; i < nm; i++) {
                must[i] = in.readInt();
            }
            out.must = must;
            if (ver >= 2) {
                int npm = in.readInt();
                if (npm < 0 || npm > 256) {
                    throw new java.io.IOException("已定必过个数越界：" + npm);
                }
                int[] planMust = new int[npm];
                for (int i = 0; i < npm; i++) {
                    planMust[i] = in.readInt();
                }
                out.planMust = planMust;
            } else {
                out.planMust = must.clone();
            }
            out.cpHit = in.readInt();
            out.cpTotal = in.readInt();
            out.km = in.readDouble();
            int np = in.readInt();
            if (np < 0 || np > MAX_PTS) {
                throw new java.io.IOException("路线点数越界：" + np);
            }
            for (int i = 0; i < np; i++) {
                out.plan.add(new double[]{in.readDouble(), in.readDouble()});
            }
            return out;
        } catch (Throwable th) {
            Log.i(TAG, "[存档] 上次的路线读不出来（" + Err.one(th) + "）—— 当没有处理");
            return new Saved();
        } finally {
            close(in);
        }
    }

    public static void save(Context context, Saved s) {
        if (s == null) {
            return;
        }
        File f = file(context);
        File tmp = new File(f.getAbsolutePath() + ".tmp");
        DataOutputStream out = null;
        try {
            out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(tmp), 32768));
            out.writeInt(MAGIC);
            out.writeInt(VER);
            out.writeInt(s.strokes.size());
            for (int k = 0; k < s.strokes.size(); k++) {
                List<double[]> one = s.strokes.get(k);
                int n = one == null ? 0 : one.size();
                out.writeInt(n);
                for (int i = 0; i < n; i++) {
                    double[] q = one.get(i);
                    out.writeDouble(q[0]);
                    out.writeDouble(q[1]);
                }
            }
            int[] must = s.must == null ? new int[0] : s.must;
            out.writeInt(must.length);
            for (int i = 0; i < must.length; i++) {
                out.writeInt(must[i]);
            }
            int[] planMust = s.planMust == null ? new int[0] : s.planMust;
            out.writeInt(planMust.length);
            for (int i = 0; i < planMust.length; i++) {
                out.writeInt(planMust[i]);
            }
            out.writeInt(s.cpHit);
            out.writeInt(s.cpTotal);
            out.writeDouble(s.km);
            out.writeInt(s.plan.size());
            for (int i = 0; i < s.plan.size(); i++) {
                double[] q = s.plan.get(i);
                out.writeDouble(q[0]);
                out.writeDouble(q[1]);
            }
            out.flush();
            out.close();
            out = null;
            if (f.exists() && !f.delete()) {
                Log.i(TAG, "[存档] 旧文件删不掉：" + f.getAbsolutePath());
            }
            if (!tmp.renameTo(f)) {
                Log.i(TAG, "[存档] 改名失败 —— 直接写正本");
                java.io.FileOutputStream fos = new java.io.FileOutputStream(f);
                java.io.FileInputStream fis = new java.io.FileInputStream(tmp);
                byte[] buf = new byte[8192];
                int r;
                while ((r = fis.read(buf)) > 0) {
                    fos.write(buf, 0, r);
                }
                fis.close();
                fos.close();
                tmp.delete();
            }
        } catch (Throwable th) {
            Log.i(TAG, "[存档] 存路线失败：" + Err.one(th));
        } finally {
            close(out);
        }
    }

    /** 只更新笔画 + 必过（规划界面退出时用），不动已经定下来的那条路线 */
    public static void saveDraft(Context context, List<List<double[]>> strokes, int[] must) {
        Saved s = load(context);
        s.strokes.clear();
        if (strokes != null) {
            for (int k = 0; k < strokes.size(); k++) {
                List<double[]> one = strokes.get(k);
                if (one == null || one.isEmpty()) {
                    continue;
                }
                s.strokes.add(new ArrayList<double[]>(one));
            }
        }
        s.must = must == null ? new int[0] : must.clone();
        save(context, s);
    }

    /** 点「完成」：把整条路线定下来（主界面小地图就用它） */
    public static void savePlan(Context context, List<double[]> pts, double km, int cpHit, int cpTotal, int[] must) {
        Saved s = load(context);
        s.plan.clear();
        if (pts != null) {
            for (int i = 0; i < pts.size(); i++) {
                double[] q = pts.get(i);
                if (q != null && q.length >= 2) {
                    s.plan.add(new double[]{q[0], q[1]});
                }
            }
        }
        s.km = km;
        s.cpHit = cpHit;
        s.cpTotal = cpTotal;
        if (must != null) {
            s.must = must.clone();
            s.planMust = must.clone();
        }
        save(context, s);
    }

    public static void wipe(Context context) {
        File f = file(context);
        if (f.exists() && !f.delete()) {
            Log.i(TAG, "[存档] 清不掉：" + f.getAbsolutePath());
        }
        File tmp = new File(f.getAbsolutePath() + ".tmp");
        if (tmp.exists()) {
            tmp.delete();
        }
    }

    /** 给日志用：一条路线存了多少、必过是哪几个 */
    public static String brief(Context context) {
        Saved s = load(context);
        return String.format(Locale.US, "笔画 %d 条 · 路线 %d 点 · %.2f 公里 · 必过 %s",
                Integer.valueOf(s.strokes.size()), Integer.valueOf(s.plan.size()), Double.valueOf(s.km),
                s.planMust.length == 0 ? "（无）" : s.planMustBrief());
    }

    private static void close(java.io.Closeable c) {
        if (c == null) {
            return;
        }
        try {
            c.close();
        } catch (Throwable unused) {
        }
    }
}
