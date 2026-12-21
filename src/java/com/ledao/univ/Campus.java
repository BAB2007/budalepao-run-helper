package com.ledao.univ;

import android.content.Context;
import android.graphics.Bitmap;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Campus —— 「这一套坐标属于哪块场地」的唯一出处（通用版：一个字节的学校数据都不写死）
 *
 * 原版把某一所学校的场地写死在四个地方：
 *   1) CampusMapView 构造里的 centerLat = 36.6559 / centerLon = 114.599
 *   2) RouteView.CAMPUS 那 14 个点（既当跑区又当打卡点池）
 *   3) assets 里的 roadgrid.bin / routenet.bin / watergrid.bin（只有这一所学校有）
 *   4) RoutePlan 的街口随机游走（只认那一套街口编号）
 * 于是不管有没有提取令牌，一打开就是那所学校的地图；换个学校，路线还照着老地方的街道走。
 *
 * 通用版只认两样东西，全部来自服务端：
 *   跑区   ← SchoolRule.zone（run_zone_latlng）
 *   打卡点 ← SchoolRule.ptList（beforeRunV260 的 point_list 真实经纬度）
 *          服务端没下发坐标时，才在跑区里确定性撒点当候选
 *
 * 路线不再由程序「猜路网」生成：地图上把跑区和打卡点摆出来，学生在全屏地图里自己画
 * （RouteSketchActivity / SketchPlan），画完就按那条跑。本类只管场地，不管路线。
 *
 * 没有跑区（没提取令牌 / 这所学校没下发）= 一条学校数据都不画，界面提示先去提取。
 */
public final class Campus {

    /** 跑区涂色的颜色与透明度（原版 WalkMask 用的同一个绿） */
    public static final int MASK_COLOR = 0xFF2E9E6B;
    public static final int MASK_ALPHA = 96;

    /** 跑区四角 {latTop, lonLeft, latBottom, lonRight}，没有就是 null */
    public final double[] zone;
    /** 打卡点（lat, lon）：服务端下发的真实坐标，没下发才是跑区内撒的候选 */
    public final List<double[]> cps;
    /** 与 cps 一一对应的打卡点名字（服务端 address 字段，可能是空串） */
    public final List<String> cpNames;
    /** 一句话说明这套坐标哪来的，塞日志用 */
    public final String source;
    /** 打卡点是不是服务端下发的真坐标（false = 服务端没下发，不能规划计分路线） */
    public final boolean cpsReal;
    /** ★ v5.0.27：跑区真实多边形 {lat,lon} 与禁跑区（来自 SchoolRule.poly / invalidPoly） */
    public final List<double[]> poly;
    public final List<double[]> invalidPoly;

    private Campus(double[] z, List<double[]> c, List<String> n, boolean real, String s,
                   List<double[]> poly, List<double[]> bad) {
        this.zone = z;
        this.cps = c;
        this.cpNames = n;
        this.cpsReal = real;
        this.source = s;
        this.poly = poly == null ? new ArrayList<double[]>() : poly;
        this.invalidPoly = bad == null ? new ArrayList<double[]>() : bad;
    }

    public static Campus empty(String why) {
        return new Campus(null, new ArrayList<double[]>(), new ArrayList<String>(), false, why, null, null);
    }

    /** 第 i 个打卡点的名字；没有就是空串（界面上退回 "#n"） */
    public String cpName(int i) {
        if (this.cpNames == null || i < 0 || i >= this.cpNames.size()) {
            return "";
        }
        String s = this.cpNames.get(i);
        return s == null ? "" : s.trim();
    }

    /** 当前场地：跑区/打卡点读 SchoolRule 缓存（服务端真实坐标），没下发才退回撒点 */
    public static Campus of(Context ctx) {
        SchoolRule r = SchoolRule.load(ctx);
        double[] z = r == null ? null : r.zone;
        if (z == null || z.length != 4) {
            return empty(r == null ? "还没提取令牌，没有任何学校数据" : "本校没下发跑区（run_zone_latlng 空）");
        }
        int n = r.cpNum > 0 ? r.cpNum : 12;
        List<double[]> cps;
        List<String> names = new ArrayList<String>();
        boolean real;
        String cpSrc;
        if (r.ptList != null && !r.ptList.isEmpty()) {
            cps = new ArrayList<double[]>(r.ptList);
            real = true;
            cpSrc = "服务端打卡点 " + cps.size() + " 个";
            for (int i = 0; i < cps.size(); i++) {
                String nm = r.ptName != null && i < r.ptName.size() ? r.ptName.get(i) : null;
                names.add(nm == null ? "" : nm.trim());
            }
        } else {
            /* ★ v5.0.27：服务端没下发打卡点坐标时**不再撒假候选点** ——
               撒出来的点没有服务端 point_id/game_id，跑完必被判「点位不合规/打卡点异常」。
               这里给空表，界面提示「先补拉点表/换校区」，startRun 也据此拦下开跑。 */
            cps = new ArrayList<double[]>();
            real = false;
            cpSrc = "服务端没下发打卡点坐标（不再撒候选点；先点「🔄 刷新点」或重新提取令牌）";
        }
        /* ★★★ v5.0.19 多校区：跑区框和点表可能不是同一块地
           （服务端 run_zone_latlng 给一条、point_list 给另一条），这时按框定位的地图会把
           点全画到屏幕外 —— 用户看到的就是「路线规划里显示不出打卡点」。
           处理：点表与框**不重叠** → 直接把框换成点表包围盒（真的换校区了）；
           只是有点出框 → 框扩成「框 ∪ 包围盒」。 */
        double[] box = bounds(cps);
        String zAdj = "";
        if (box != null) {
            boolean disjoint = box[0] < z[2] || box[2] > z[0] || box[3] < z[1] || box[1] > z[3];
            boolean outside = box[0] > z[0] || box[2] < z[2] || box[1] < z[1] || box[3] > z[3];
            if (disjoint) {
                z = new double[]{box[0], box[1], box[2], box[3]};
                zAdj = "（点表与跑区框不重叠 → 多校区，框按点表重算）";
            } else if (outside) {
                z = new double[]{Math.max(z[0], box[0]), Math.min(z[1], box[1]),
                                 Math.min(z[2], box[2]), Math.max(z[3], box[3])};
                zAdj = "（框已扩到覆盖全部打卡点）";
            }
        }
        String src = String.format(Locale.US, "beforeRunV260 跑区 %.5f~%.5f / %.5f~%.5f · %s%s",
                z[2], z[0], z[1], z[3], cpSrc, zAdj);
        return new Campus(z, cps, names, real, src, r.poly, r.invalidPoly);
    }

    public boolean has() {
        return zone != null && zone.length == 4;
    }

    public double latTop() {
        return has() ? zone[0] : 0d;
    }

    public double latBottom() {
        return has() ? zone[2] : 0d;
    }

    public double lonLeft() {
        return has() ? zone[1] : 0d;
    }

    public double lonRight() {
        return has() ? zone[3] : 0d;
    }

    public double centerLat() {
        return has() ? (zone[0] + zone[2]) / 2.0d : 0d;
    }

    public double centerLon() {
        return has() ? (zone[1] + zone[3]) / 2.0d : 0d;
    }

    /** 南北向米数 */
    public double heightM() {
        return has() ? (zone[0] - zone[2]) * 111320.0d : 0d;
    }

    /** 东西向米数（按中心纬度缩） */
    public double widthM() {
        return has() ? (zone[3] - zone[1]) * 111320.0d * Math.cos(Math.toRadians(centerLat())) : 0d;
    }

    public boolean contains(double lat, double lon) {
        if (!has()) {
            return false;
        }
        if (!(lat <= zone[0] && lat >= zone[2] && lon >= zone[1] && lon <= zone[3])) {
            return false;
        }
        /* ★ v5.0.27：有真实多边形顶点时按多边形判（非矩形跑区），并排除禁跑区 */
        if (poly != null && poly.size() >= 3) {
            if (!SchoolRule.pointInPoly(poly, lat, lon)) {
                return false;
            }
            if (invalidPoly != null && invalidPoly.size() >= 3
                    && SchoolRule.pointInPoly(invalidPoly, lat, lon)) {
                return false;
            }
        }
        return true;
    }

    /** 缩到跑区里的最近点；跑区外就拉回边界内 3 m */
    public double[] clampInto(double lat, double lon) {
        if (!has()) {
            return new double[]{lat, lon};
        }
        double mLat = 3.0d / 111320.0d;
        double mLon = 3.0d / (111320.0d * Math.cos(Math.toRadians(centerLat())));
        return new double[]{
                Math.min(zone[0] - mLat, Math.max(zone[2] + mLat, lat)),
                Math.min(zone[3] - mLon, Math.max(zone[1] + mLon, lon))};
    }

    /** 建议的地图缩放级别：让整块跑区刚好铺满约 0.8 屏 */
    public double fitZoom(int px) {
        if (!has()) {
            return 16.0d;
        }
        double spanM = Math.max(60.0d, Math.max(widthM(), heightM()));
        double pxPerM = ((px <= 0 ? 1080 : px) * 0.8d) / spanM;
        /* 瓦片地图：z 级下每像素 = 156543.03392 * cos(lat) / 2^z 米
           → 像素/米 = 2^z / (156543 * cos) → z = log2(像素/米 * 156543 * cos)
           以前这里多除了个 256，等于永远少 8 级放大（整座城市都看得见）。 */
        double z = Math.log(pxPerM * 156543.03392d * Math.cos(Math.toRadians(centerLat()))) / Math.log(2.0d);
        /* ★ v5.0.21：下限从 15 放到 10.2。
           多跑区学校（比如两个校区相距 5 km、服务端又把点表混在一起）时，按跨度算出来的
           z 只有 14 左右，被 clamp 到 15 就等于「屏幕只装得下 4 km」—— 另一个校区的点
           全画在屏幕外，用户看到的就是「点了路线规划，一个打卡点都没有」。
           放宽之后，多大的场地都能一屏装下（最小 10.2 级 ≈ 一屏 30 km）。 */
        return Math.min(19.0d, Math.max(10.2d, z));
    }

    /**
     * ★ v5.0.21：打卡点铺开多大（米，包围盒对角线）。规划页用它判断「点是不是散到屏幕外了」。
     * 没有点或只有一个点返回 0。
     */
    public double ptsSpanM() {
        double[] b = bounds(cps);
        if (b == null) {
            return 0.0d;
        }
        double mLat = (b[0] - b[2]) * 111320.0d;
        double mLon = (b[3] - b[1]) * 111320.0d
                * Math.cos(Math.toRadians((b[0] + b[2]) * 0.5d));
        return Math.sqrt((mLat * mLat) + (mLon * mLon));
    }

    public String describe() {
        if (!has()) {
            return source;
        }
        return String.format(Locale.US, "跑区 %.0f × %.0f m · 打卡点 %d 个（%s）",
                widthM(), heightM(), cps.size(), cpsReal ? "服务端下发" : "服务端没下发，不能规划");
    }

    /**
     * 跑区涂色：把服务端给的跑区范围铺成一张半透明位图，地图上就是「可跑区」。
     * 原版这张位图是从 routenet.bin 里读的涂鸦掩膜 —— 那是某一所学校的资产，
     * 通用版改成按本校跑区现画，哪所学校都能画对。
     */
    public Bitmap zoneMask(int cells) {
        if (!has()) {
            return null;
        }
        int w = Math.max(16, Math.min(256, cells));
        int h = Math.max(16, Math.min(256, cells));
        int argb = (MASK_COLOR & 0xFFFFFF) | ((MASK_ALPHA & 255) << 24);
        int[] px = new int[w * h];
        Arrays.fill(px, argb);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        bmp.setPixels(px, 0, w, 0, 0, w, h);
        return bmp;
    }

    /**
     * 跑区里撒 n 个打卡点候选：网格 + 抖动，四周内缩 10%，同一个 seed 结果稳定。
     * 只在服务端没下发 point_list 坐标时才用 —— 真实打卡点是跑起来之后服务端抽的，
     * 这里只要给出「够密、够匀、都在跑区内」的候选，画的线经过其中一部分就算踩点。
     */
    public static List<double[]> scatter(double[] z, int n, long seed) {
        ArrayList<double[]> out = new ArrayList<double[]>();
        if (z == null || z.length != 4 || n <= 0) {
            return out;
        }
        n = Math.min(n, 40);
        double latTop = z[0];
        double latBot = z[2];
        double lonLeft = z[1];
        double lonRight = z[3];
        double dLat = (latTop - latBot) * 0.10d;
        double dLon = (lonRight - lonLeft) * 0.10d;
        latTop -= dLat;
        latBot += dLat;
        lonLeft += dLon;
        lonRight -= dLon;
        if (latTop <= latBot || lonRight <= lonLeft) {
            latTop = z[0];
            latBot = z[2];
            lonLeft = z[1];
            lonRight = z[3];
        }
        int cols = Math.max(2, (int) Math.ceil(Math.sqrt(n)));
        int rows = Math.max(2, (int) Math.ceil(n / (double) cols));
        Random rnd = new Random(seed);
        for (int r = 0; r < rows && out.size() < n; r++) {
            for (int c = 0; c < cols && out.size() < n; c++) {
                double fy = rows <= 1 ? 0.5d : r / (double) (rows - 1);
                double fx = cols <= 1 ? 0.5d : c / (double) (cols - 1);
                double jy = (rnd.nextDouble() - 0.5d) * 0.40d / rows;
                double jx = (rnd.nextDouble() - 0.5d) * 0.40d / cols;
                double lat = latBot + (latTop - latBot) * clamp01(fy + jy);
                double lon = lonLeft + (lonRight - lonLeft) * clamp01(fx + jx);
                out.add(new double[]{lat, lon});
            }
        }
        return out;
    }

    /**
     * 点表包围盒 {latTop, lonLeft, latBottom, lonRight}（与 zone 同一套顺序）。
     * 空表/坏数据返回 null。v5.0.19 起给「框按点表校正」用。
     */
    static double[] bounds(List<double[]> pts) {
        if (pts == null || pts.isEmpty()) {
            return null;
        }
        double latTop = -90.0d, latBot = 90.0d, lonLeft = 180.0d, lonRight = -180.0d;
        int n = 0;
        for (double[] p : pts) {
            if (p == null || p.length < 2) {
                continue;
            }
            n++;
            if (p[0] > latTop) {
                latTop = p[0];
            }
            if (p[0] < latBot) {
                latBot = p[0];
            }
            if (p[1] < lonLeft) {
                lonLeft = p[1];
            }
            if (p[1] > lonRight) {
                lonRight = p[1];
            }
        }
        if (n == 0 || latTop < latBot || lonLeft > lonRight) {
            return null;
        }
        return new double[]{latTop, lonLeft, latBot, lonRight};
    }

    static double clamp01(double d) {
        return d < 0.0d ? 0.0d : (d > 1.0d ? 1.0d : d);
    }
}
