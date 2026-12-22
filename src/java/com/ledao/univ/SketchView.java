package com.ledao.univ;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * SketchView —— 路线规划那块全屏画布
 *
 * 底图跟主界面同一套高德瓦片（TileCache），上面叠四层：
 *   1) 跑区边框（服务端下发的范围）
 *   2) 打卡点：进界面前就刷出来；其中按乐跑规则随机抽的「必过打卡点」加粗加重画（红底白圈 + 「必过」标签）
 *   3) 手指笔画：单指划，每移动 6 px 采一个点，抬手成笔；拖动过程中就实时画出来
 *   4) 整条路线的起点（蓝）和终点（红）—— 多笔会自动按 4 m 插值接成一条，所以永远只有一进一出
 *
 * 手势分工很干脆：一根手指永远是在画线，两根手指才是缩放/平移 —— 这样不会出现
 * 「想画短线结果把地图拖走了」。双指落下的瞬间会把正在画的那半笔收掉，不会留半截。
 */
public final class SketchView extends View {

    public interface Listener {
        void onStroke(int strokeCount, int pointCount, double lengthM, int cpHit, int cpTotal);

        void onTapEmpty();

        /** ★ v5.0.49：选点模式下点中了一个可选的本跑区打卡点（cps 下标） */
        void onPickPoint(int idx);

        /** ★ v5.0.49：选点模式下点到的是本跑区之外的打卡点（不可选） */
        void onPickNotInZone();
    }

    private static final float SAMPLE_PX = 6.0f;
    private static final double CP_HIT_M = 25.0d;
    private static final double JOIN_STEP_M = 4.0d;
    /** ★ v5.0.21：13 → 10 —— 多跑区学校的点可能铺开好几公里，缩不到 10 级就看不全（Campus.fitZoom 也放到 10.2） */
    private static final double MIN_ZOOM = 10.0d;
    private static final double MAX_ZOOM = 19.5d;

    private final List<List<double[]>> strokes = new ArrayList<List<double[]>>();
    private final List<double[]> cps = new ArrayList<double[]>();
    private final List<String> cpNames = new ArrayList<String>();
    private boolean[] cpHit = new boolean[0];
    /** 每个打卡点「第一次被踩到」是在折线的第几个采样点（-1 = 没踩到），用来排报点顺序 */
    private int[] cpAt = new int[0];
    /** 上一场用过的那几个打卡点（下标）—— ★ v5.0.20 起**只当内部参考，不再画任何标记** */
    private int[] usedIdx = new int[0];
    /** 刚点亮的那一个：做一个 700 ms 的扩散光晕（★ v5.0.49 起不再震动） */
    private int pulseIdx = -1;
    private long pulseStartMs;
    /** 必过打卡点（在 cps 里的下标），由 RouteSketchActivity 按规则随机抽 */
    private int[] must = new int[0];

    /** ★ v5.0.49：手动选点模式 —— 单指点击只选点不画线；双指仍可缩放平移 */
    private boolean picking;
    /** 选点模式下可点的本跑区打卡点（cps 下标） */
    private int[] pickPool = new int[0];
    /** 选点模式下当前已选中的打卡点 */
    private int[] pickSel = new int[0];
    /** 本场要选几个 */
    private int pickNeed = 2;
    private float pickDownX, pickDownY;
    private boolean pickMoved;

    private final Paint pBg = new Paint();
    private final Paint pTile = new Paint(2);
    private final Paint pLine = new Paint(1);
    private final Paint pHead = new Paint(1);
    private final Paint pCp = new Paint(1);
    private final Paint pCpDone = new Paint(1);
    private final Paint pCpRing = new Paint(1);
    private final Paint pCpNum = new Paint(1);
    private final Paint pIdleFill = new Paint(1);
    private final Paint pIdleRing = new Paint(1);
    private final Paint pIdleNum = new Paint(1);
    private final Paint pLitFill = new Paint(1);
    private final Paint pLitHalo = new Paint(1);
    private final Paint pLitTick = new Paint(1);
    private final Paint pLitTag = new Paint(1);
    private final Paint pUsedFill = new Paint(1);
    private final Paint pUsedRing = new Paint(1);
    private final Paint pUsedNum = new Paint(1);
    private final Paint pUsedTag = new Paint(1);
    private final Paint pStart = new Paint(1);
    private final Paint pEnd = new Paint(1);
    private final Paint pMustFill = new Paint(1);
    private final Paint pMustDone = new Paint(1);
    private final Paint pMustRing = new Paint(1);
    private final Paint pMustHalo = new Paint(1);
    private final Paint pMustNum = new Paint(1);
    private final Paint pMustTag = new Paint(1);
    private final Paint pHint = new Paint(1);
    private final Paint pZone = new Paint(1);
    /* ★ v5.0.49：手动选点模式里「本跑区可点但还没选」的圆标 */
    private final Paint pPickFill = new Paint(1);
    private final Paint pPickRing = new Paint(1);
    private final Paint pPickNum = new Paint(1);
    private final Paint pPickName = new Paint(1);

    private final TileCache tiles;
    private Campus campus;
    private Listener listener;

    private double centerLat = Double.NaN;
    private double centerLon = Double.NaN;
    private double zoom = 17.0d;

    private boolean pinching;
    /** 用户自己缩放过/拖过 —— 之后再 onSizeChanged 就不强行跳回全校视野了 */
    private boolean userMoved;
    private float pinchDist;
    private double pinchLat;
    private double pinchLon;
    private float pinchMidX;
    private float pinchMidY;
    private double pinchZoom;

    private List<double[]> cur;
    private float lastPx = -1.0f;
    private float lastPy = -1.0f;
    private long lastLiveMs;

    public SketchView(Context context) {
        super(context);
        this.tiles = new TileCache(context);
        pBg.setColor(Color.parseColor("#F7EFDD"));
        pLine.setColor(Mbe.TEAL);
        pLine.setStyle(Paint.Style.STROKE);
        pLine.setStrokeWidth(dp(6.0f));
        pLine.setStrokeCap(Paint.Cap.ROUND);
        pLine.setStrokeJoin(Paint.Join.ROUND);
        pHead.setColor(Mbe.TEAL_SOFT);
        pHead.setStyle(Paint.Style.STROKE);
        pHead.setStrokeWidth(dp(12.0f));
        pHead.setStrokeCap(Paint.Cap.ROUND);
        pHead.setStrokeJoin(Paint.Join.ROUND);
        pHead.setAlpha(110);
        pCp.setColor(Color.parseColor("#A38F79"));
        pCpDone.setColor(Mbe.TEAL_DARK);
        pCpRing.setColor(-1);
        pCpRing.setStyle(Paint.Style.STROKE);
        pCpRing.setStrokeWidth(dp(2.0f));
        pCpNum.setColor(-1);
        pCpNum.setTextSize(dp(9.0f));
        pCpNum.setTextAlign(Paint.Align.CENTER);
        pCpNum.setFakeBoldText(true);
        pStart.setColor(Mbe.TEAL_DARK);
        pEnd.setColor(Mbe.RED_DARK);
        /* 必过打卡点：红底 + 白粗圈 + 光晕 + 「必过」标签，比普通打卡点大三圈 */
        pMustFill.setColor(Mbe.ORANGE);
        pMustDone.setColor(Mbe.TEAL_DARK);
        pMustRing.setColor(-1);
        pMustRing.setStyle(Paint.Style.STROKE);
        pMustRing.setStrokeWidth(dp(3.0f));
        pMustHalo.setColor(Color.parseColor("#66FFA23F"));
        pMustHalo.setStyle(Paint.Style.FILL);
        pMustNum.setColor(-1);
        pMustNum.setTextSize(dp(11.0f));
        pMustNum.setTextAlign(Paint.Align.CENTER);
        pMustNum.setFakeBoldText(true);
        pMustTag.setColor(Mbe.ORANGE_DARK);
        pMustTag.setTextSize(dp(9.0f));
        pMustTag.setTextAlign(Paint.Align.CENTER);
        pMustTag.setFakeBoldText(true);
        /* 没踩到的点：灰褐小点，压得比线暗，一眼就能看出「还没亮」 */
        pIdleFill.setColor(Color.parseColor("#A8957F"));
        pIdleRing.setColor(Mbe.CREAM);
        pIdleRing.setStyle(Paint.Style.STROKE);
        pIdleRing.setStrokeWidth(dp(1.6f));
        pIdleNum.setColor(-1);
        pIdleNum.setTextSize(dp(8.5f));
        pIdleNum.setTextAlign(Paint.Align.CENTER);
        pIdleNum.setFakeBoldText(true);
        /* 踩到了：亮绿 + 白圈 + ✓ + 名字标签 + 扩散光晕（就是你画线时「打卡点变亮」那一下） */
        pLitFill.setColor(Mbe.TEAL);
        pLitHalo.setColor(Color.parseColor("#5540C9B8"));
        pLitHalo.setStyle(Paint.Style.FILL);
        pLitTick.setColor(-1);
        pLitTick.setTextSize(dp(12.0f));
        pLitTick.setTextAlign(Paint.Align.CENTER);
        pLitTick.setFakeBoldText(true);
        pLitTag.setColor(Mbe.TEAL_DARK);
        pLitTag.setTextSize(dp(9.5f));
        pLitTag.setTextAlign(Paint.Align.CENTER);
        pLitTag.setFakeBoldText(true);
        /* 上一场用过的点：★ v5.0.20 起不再画（这几只画笔留着只为不改构造顺序，没有画面上用到的地方） */
        pUsedFill.setColor(Color.parseColor("#9AA5A0"));
        pUsedRing.setColor(Color.parseColor("#EEF2EF"));
        pUsedRing.setStyle(Paint.Style.STROKE);
        pUsedRing.setStrokeWidth(dp(1.6f));
        pUsedNum.setColor(-1);
        pUsedNum.setTextSize(dp(8.5f));
        pUsedNum.setTextAlign(Paint.Align.CENTER);
        pUsedNum.setFakeBoldText(true);
        pUsedTag.setColor(Color.parseColor("#6B7A70"));
        pUsedTag.setTextSize(dp(9.0f));
        pUsedTag.setTextAlign(Paint.Align.CENTER);
        pUsedTag.setFakeBoldText(true);
        pHint.setColor(Mbe.INK2);
        pHint.setTextSize(dp(13.0f));
        pHint.setTextAlign(Paint.Align.CENTER);
        pHint.setAntiAlias(true);
        pZone.setColor(Mbe.TEAL_DARK);
        pZone.setAlpha(46);
        pZone.setStyle(Paint.Style.STROKE);
        pZone.setStrokeWidth(dp(1.5f));
        pZone.setPathEffect(new DashPathEffect(new float[]{dp(9.0f), dp(7.0f)}, 0.0f));
        /* 手动选点模式：白底墨边大圆，一眼看出「这个点能点」 */
        pPickFill.setColor(Mbe.CREAM);
        pPickRing.setColor(Mbe.INK);
        pPickRing.setStyle(Paint.Style.STROKE);
        pPickRing.setStrokeWidth(dp(2.4f));
        pPickNum.setColor(Mbe.INK);
        pPickNum.setTextSize(dp(10.5f));
        pPickNum.setTextAlign(Paint.Align.CENTER);
        pPickNum.setFakeBoldText(true);
        pPickName.setColor(Mbe.INK);
        pPickName.setTextSize(dp(9.0f));
        pPickName.setTextAlign(Paint.Align.CENTER);
        pPickName.setFakeBoldText(true);
        setBackgroundColor(Color.parseColor("#F7EFDD"));
    }

    public void setListener(Listener l) {
        this.listener = l;
    }

    public void setCampus(Campus c) {
        this.campus = c;
        this.cps.clear();
        if (c != null && c.cps != null) {
            this.cps.addAll(c.cps);
        }
        this.cpNames.clear();
        for (int i = 0; i < this.cps.size(); i++) {
            String nm = c == null ? "" : c.cpName(i);
            this.cpNames.add(nm == null ? "" : nm);
        }
        this.cpHit = new boolean[this.cps.size()];
        this.cpAt = new int[this.cps.size()];
        for (int i = 0; i < this.cpAt.length; i++) {
            this.cpAt[i] = -1;
        }
        /* 点表换了一份（刷新点 / 重进界面）：旧下标的选点状态一律作废 */
        if (!this.picking) {
            this.pickPool = new int[0];
            this.pickSel = new int[0];
        }
        if (c != null && c.has()) {
            this.centerLat = c.centerLat();
            this.centerLon = c.centerLon();
            this.zoom = c.fitZoom(Math.max(600, getWidth()));
        } else if (!hasPos() && c != null) {
            this.centerLat = Double.NaN;
        }
        invalidate();
        notifyStroke();
    }

    /** 打卡点名字（跟 cps 一一对应）—— 点亮时直接标在地图上 */
    public void setNames(List<String> names) {
        this.cpNames.clear();
        if (names != null) {
            for (int i = 0; i < names.size(); i++) {
                String s = names.get(i);
                this.cpNames.add(s == null ? "" : s.trim());
            }
        }
        invalidate();
    }

    public String nameOf(int i) {
        if (i < 0 || i >= this.cpNames.size()) {
            return "";
        }
        String s = this.cpNames.get(i);
        return s == null ? "" : s.trim();
    }

    /** 上一场用过的那几个点：只留作内部参考（★ v5.0.49 起抽点不再避开，画面上也不区分） */
    public void setUsed(int[] idx) {
        this.usedIdx = idx == null ? new int[0] : idx.clone();
        invalidate();
    }

    /** 这个点上一场用过没有（只给内部逻辑用，不再影响画法） */
    public boolean isUsed(int i) {
        for (int k = 0; k < this.usedIdx.length; k++) {
            if (this.usedIdx[k] == i) {
                return true;
            }
        }
        return false;
    }

    /** 第 i 个点踩到了没有（只有本场必过点会是 true） */
    public boolean isHit(int i) {
        return i >= 0 && i < this.cpHit.length && this.cpHit[i];
    }

    /** 已经踩到的打卡点，按沿线先后排好（报点顺序就用这一份） */
    public int[] hitOrdered() {
        java.util.ArrayList<int[]> list = new java.util.ArrayList<int[]>();
        for (int i = 0; i < this.cps.size(); i++) {
            if (i < this.cpHit.length && this.cpHit[i]) {
                list.add(new int[]{i, this.cpAt.length > i ? this.cpAt[i] : 0});
            }
        }
        for (int i = 1; i < list.size(); i++) {
            int[] v = list.get(i);
            int j = i - 1;
            while (j >= 0 && list.get(j)[1] > v[1]) {
                list.set(j + 1, list.get(j));
                j--;
            }
            list.set(j + 1, v);
        }
        int[] out = new int[list.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = list.get(i)[0];
        }
        return out;
    }

    /** 第 i 个打卡点到线的最近距离（米）；没画线就是 MAX */
    public double closestM(int i) {
        if (i < 0 || i >= this.cps.size()) {
            return Double.MAX_VALUE;
        }
        double[] cp = this.cps.get(i);
        double best = Double.MAX_VALUE;
        for (int k = 0; k < this.strokes.size(); k++) {
            List<double[]> one = this.strokes.get(k);
            for (int j = 0; j < one.size(); j++) {
                double d = SketchPlan.distM(one.get(j)[0], one.get(j)[1], cp[0], cp[1]);
                if (d < best) {
                    best = d;
                }
            }
        }
        if (this.cur != null) {
            for (int j = 0; j < this.cur.size(); j++) {
                double d = SketchPlan.distM(this.cur.get(j)[0], this.cur.get(j)[1], cp[0], cp[1]);
                if (d < best) {
                    best = d;
                }
            }
        }
        return best;
    }

    public List<double[]> checkpoints() {
        return cps;
    }

    /** 本场必过点（cps 下标），进场就选好；换了就立刻按新的一组重算谁被踩到了 */
    public void setMustPass(int[] idx) {
        this.must = idx == null ? new int[0] : idx.clone();
        recomputeHits();
        invalidate();
        notifyStroke();
    }

    public int[] mustPass() {
        return this.must;
    }

    public boolean isMust(int i) {
        for (int k = 0; k < must.length; k++) {
            if (must[k] == i) {
                return true;
            }
        }
        return false;
    }

    /** 必过打卡点已经踩到几个 */
    public int mustHitCount() {
        int n = 0;
        for (int k = 0; k < must.length; k++) {
            int i = must[k];
            if (i >= 0 && i < cpHit.length && cpHit[i]) {
                n++;
            }
        }
        return n;
    }

    // ──────────────────────────────────────────────────────────────
    //  ★ v5.0.49：手动选择打卡点模式
    // ──────────────────────────────────────────────────────────────

    /**
     * 进入 / 退出手动选点模式。
     *
     * @param on       true = 进入（单指点击选点、不画线；双指仍可缩放平移）
     * @param pool     可选的打卡点（本跑区，cps 下标）；空 = 没得选
     * @param need     本场要选几个
     * @param selected 进入时的初始选中（通常就是当前必过点；不在 pool 里的会被丢掉）
     */
    public void setPickMode(boolean on, int[] pool, int need, int[] selected) {
        this.picking = on;
        this.pickPool = pool == null ? new int[0] : pool.clone();
        this.pickNeed = need > 0 ? need : 1;
        this.pickSel = selected == null ? new int[0] : selected.clone();
        this.pickMoved = false;
        if (on) {
            /* 进选点模式前万一手指还按着：把半截笔画收掉，别让它悬在那儿 */
            this.cur = null;
            filterPickSel();
        }
        invalidate();
    }

    public boolean isPicking() {
        return this.picking;
    }

    public int getPickNeed() {
        return this.pickNeed;
    }

    /** 当前选中的下标（升序、去重后） */
    public int[] pickSelected() {
        return this.pickSel.clone();
    }

    public void setPickSelected(int[] sel) {
        this.pickSel = sel == null ? new int[0] : sel.clone();
        filterPickSel();
        invalidate();
    }

    /** 选中集合只保留「可选的池内点」 */
    private void filterPickSel() {
        java.util.ArrayList<Integer> out = new java.util.ArrayList<Integer>();
        for (int k = 0; k < pickSel.length; k++) {
            int i = pickSel[k];
            if (inPickPool(i) && !out.contains(Integer.valueOf(i))) {
                out.add(Integer.valueOf(i));
            }
        }
        java.util.Collections.sort(out);
        int[] arr = new int[out.size()];
        for (int k = 0; k < arr.length; k++) {
            arr[k] = out.get(k).intValue();
        }
        this.pickSel = arr;
    }

    private boolean inPickPool(int idx) {
        for (int k = 0; k < pickPool.length; k++) {
            if (pickPool[k] == idx) {
                return true;
            }
        }
        return false;
    }

    private boolean isPickSel(int idx) {
        for (int k = 0; k < pickSel.length; k++) {
            if (pickSel[k] == idx) {
                return true;
            }
        }
        return false;
    }

    public boolean hasPos() {
        return !Double.isNaN(centerLat) && !Double.isNaN(centerLon);
    }

    /** 已经点亮的打卡点数 */
    public int cpHitCount() {
        int n = 0;
        for (int i = 0; i < cpHit.length; i++) {
            if (cpHit[i]) {
                n++;
            }
        }
        return n;
    }

    /**
     * 上一笔的尾巴 → 这一笔的开头，按 4 m 插值接上。
     * 这样多笔画的线在数据里就是一条连续的折线：整条路线只有一个起点、一个终点，
     * 也不会在合成路线时出现「从 A 瞬移到 B」的长直线。
     */
    private static List<double[]> joinPoints(double[] a, double[] b) {
        ArrayList<double[]> out = new ArrayList<double[]>();
        double d = SketchPlan.distM(a[0], a[1], b[0], b[1]);
        if (d < 1.0d) {
            return out;
        }
        int n = (int) Math.min(800.0d, Math.max(1.0d, Math.ceil(d / JOIN_STEP_M)));
        for (int i = 1; i <= n; i++) {
            double f = i / (double) n;
            out.add(new double[]{a[0] + ((b[0] - a[0]) * f), a[1] + ((b[1] - a[1]) * f)});
        }
        return out;
    }

    public double lengthM() {
        double s = 0.0d;
        for (int k = 0; k < strokes.size(); k++) {
            List<double[]> one = strokes.get(k);
            for (int i = 1; i < one.size(); i++) {
                s += SketchPlan.distM(one.get(i - 1)[0], one.get(i - 1)[1], one.get(i)[0], one.get(i)[1]);
            }
        }
        if (cur != null) {
            for (int i = 1; i < cur.size(); i++) {
                s += SketchPlan.distM(cur.get(i - 1)[0], cur.get(i - 1)[1], cur.get(i)[0], cur.get(i)[1]);
            }
        }
        return s;
    }

    /** 所有笔画按画的先后顺序拼成一条点串（正在画的那一笔也一起算，实时统计用） */
    public List<double[]> flat() {
        ArrayList<double[]> out = new ArrayList<double[]>();
        for (int k = 0; k < strokes.size(); k++) {
            List<double[]> one = strokes.get(k);
            for (int i = 0; i < one.size(); i++) {
                out.add(new double[]{one.get(i)[0], one.get(i)[1]});
            }
        }
        if (cur != null) {
            for (int i = 0; i < cur.size(); i++) {
                out.add(new double[]{cur.get(i)[0], cur.get(i)[1]});
            }
        }
        return out;
    }

    public int strokeCount() {
        return strokes.size();
    }

    /** 手指还按着 —— 底部要显示「正在画的那一笔」 */
    public boolean isDrawing() {
        return cur != null;
    }

    public int pointCount() {
        return flat().size();
    }

    /** 把已经画好的笔画原样装回去（杀进程再进规划界面，接着改上次那条） */
    public void setStrokes(List<List<double[]>> restored) {
        strokes.clear();
        if (restored != null) {
            for (int k = 0; k < restored.size(); k++) {
                List<double[]> one = restored.get(k);
                if (one == null || one.isEmpty()) {
                    continue;
                }
                strokes.add(new ArrayList<double[]>(one));
            }
        }
        cur = null;
        recomputeHits();
        invalidate();
        notifyStroke();
    }

    /** 依次拿每一笔的点串（保存用；跟 flat() 不同，这里保留「一笔」的边界，回退才能一笔一笔撤） */
    public List<List<double[]>> strokeList() {
        ArrayList<List<double[]>> out = new ArrayList<List<double[]>>();
        for (int k = 0; k < strokes.size(); k++) {
            out.add(new ArrayList<double[]>(strokes.get(k)));
        }
        return out;
    }

    public void undo() {
        if (strokes.isEmpty()) {
            return;
        }
        strokes.remove(strokes.size() - 1);
        recomputeHits();
        invalidate();
        notifyStroke();
    }

    public void clear() {
        strokes.clear();
        for (int i = 0; i < cpHit.length; i++) {
            cpHit[i] = false;
        }
        for (int i = 0; i < cpAt.length; i++) {
            cpAt[i] = -1;
        }
        pulseIdx = -1;
        invalidate();
        notifyStroke();
    }

    public void fitCampus() {
        if (campus == null || !campus.has()) {
            return;
        }
        centerLat = campus.centerLat();
        centerLon = campus.centerLon();
        zoom = campus.fitZoom(Math.max(600, getWidth()));
        invalidate();
    }

    private void notifyStroke() {
        if (listener != null) {
            listener.onStroke(strokes.size(), pointCount(), lengthM(), cpHitCount(), cps.size());
        }
    }

    private void recomputeHits() {
        int n = cps.size();
        boolean[] hit = new boolean[n];
        int[] at = new int[n];
        for (int c = 0; c < n; c++) {
            at[c] = -1;
            hit[c] = false;
        }
        /* 只有本场必过的那几个点会被点亮 —— 没选中的点路过也不亮（静默） */
        if (this.must.length > 0 && n > 0) {
            int offset = 0;
            for (int k = 0; k < strokes.size(); k++) {
                List<double[]> one = strokes.get(k);
                for (int i = 0; i < one.size(); i++) {
                    for (int m = 0; m < this.must.length; m++) {
                        int c = this.must[m];
                        if (c < 0 || c >= n || hit[c]) {
                            continue;
                        }
                        double[] cp = cps.get(c);
                        if (SketchPlan.distM(one.get(i)[0], one.get(i)[1], cp[0], cp[1]) <= CP_HIT_M) {
                            hit[c] = true;
                            at[c] = offset + i;
                        }
                    }
                }
                offset += one.size();
            }
            if (this.cur != null) {
                for (int i = 0; i < this.cur.size(); i++) {
                    for (int m = 0; m < this.must.length; m++) {
                        int c = this.must[m];
                        if (c < 0 || c >= n || hit[c]) {
                            continue;
                        }
                        double[] cp = cps.get(c);
                        if (SketchPlan.distM(this.cur.get(i)[0], this.cur.get(i)[1], cp[0], cp[1]) <= CP_HIT_M) {
                            hit[c] = true;
                            at[c] = offset + i;
                        }
                    }
                }
            }
        }
        /* 刚点亮的那一个：只做光晕扩散（★ v5.0.49 起踩点不震动，保持静默） */
        for (int c = 0; c < n; c++) {
            boolean was = c < cpHit.length && cpHit[c];
            if (hit[c] && !was) {
                this.pulseIdx = c;
                this.pulseStartMs = System.currentTimeMillis();
                invalidate();
                break;
            }
        }
        cpHit = hit;
        cpAt = at;
    }

    /** 光晕动画推进：700 ms 内一直重绘，画完就停（不常驻刷新） */
    private void pulseTick() {
        if (this.pulseIdx < 0) {
            return;
        }
        if (System.currentTimeMillis() - this.pulseStartMs > 700L) {
            this.pulseIdx = -1;
            invalidate();
            return;
        }
        postInvalidateOnAnimation();
    }

    private float dp(float f) {
        return f * getResources().getDisplayMetrics().density;
    }

    private static double worldSize(double z) {
        return 256.0d * Math.pow(2.0d, z);
    }

    private static double lon2wx(double lon, double z) {
        return ((lon + 180.0d) / 360.0d) * worldSize(z);
    }

    private static double lat2wy(double lat, double z) {
        double s = Math.sin(Math.toRadians(lat));
        return (0.5d - (Math.log((1.0d + s) / (1.0d - s)) / 12.566370614359172d)) * worldSize(z);
    }

    private static double wx2lon(double wx, double z) {
        return ((wx / worldSize(z)) * 360.0d) - 180.0d;
    }

    private static double wy2lat(double wy, double z) {
        double n = Math.PI * (1.0d - ((2.0d * wy) / worldSize(z)));
        return Math.toDegrees(Math.atan(Math.sinh(n)));
    }

    private double ox() {
        return lon2wx(centerLon, zoom) - (getWidth() / 2.0d);
    }

    private double oy() {
        return lat2wy(centerLat, zoom) - (getHeight() / 2.0d);
    }

    private float px(double lat, double lon) {
        return (float) (lon2wx(lon, zoom) - ox());
    }

    private float py(double lat, double lon) {
        return (float) (lat2wy(lat, zoom) - oy());
    }

    private double[] latLonAt(float x, float y) {
        double wx = ox() + x;
        double wy = oy() + y;
        return new double[]{wy2lat(wy, zoom), wx2lon(wx, zoom)};
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        /* 第一帧布局完才知道真实宽高：这里按真宽重算缩放。
           （setCampus 那一刻 getWidth() 还是 0，只能按 600 px 估 —— 不在这儿补一次两边对不上） */
        if (!this.userMoved && campus != null && campus.has()) {
            fitCampus();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        canvas.drawColor(Color.parseColor("#F7EFDD"));
        if (!hasPos()) {
            canvas.drawText("还没有跑区数据", w / 2.0f, h / 2.0f - dp(10.0f), pHint);
            canvas.drawText("先回主界面点「提取令牌」再进来", w / 2.0f, h / 2.0f + dp(14.0f), pHint);
            return;
        }
        drawTiles(canvas, w, h);
        drawZone(canvas);
        drawCps(canvas);
        drawStrokes(canvas);
        pulseTick();
    }

    private void drawTiles(Canvas canvas, int w, int h) {
        int tz = (int) Math.floor(zoom);
        if (tz < 3 || tz > 19) {
            return;
        }
        double factor = Math.pow(2.0d, zoom - tz);
        float tilePx = (float) (256.0d * factor);
        double left = ox();
        double top = oy();
        int tx0 = (int) Math.floor(left / tilePx);
        int ty0 = (int) Math.floor(top / tilePx);
        int tx1 = (int) Math.floor((left + w) / tilePx);
        int ty1 = (int) Math.floor((top + h) / tilePx);
        int max = (1 << tz) - 1;
        for (int ty = ty0; ty <= ty1; ty++) {
            if (ty < 0 || ty > max) {
                continue;
            }
            for (int tx = tx0; tx <= tx1; tx++) {
                int wx = ((tx % (max + 1)) + (max + 1)) % (max + 1);
                Bitmap bmp = tiles.peek(tz, wx, ty);
                float dx = (float) (tx * tilePx - left);
                float dy = (float) (ty * tilePx - top);
                if (bmp != null) {
                    canvas.drawBitmap(bmp, null, new android.graphics.RectF(dx, dy, dx + tilePx, dy + tilePx), pTile);
                } else {
                    tiles.request(tz, wx, ty, new Runnable() {
                        @Override
                        public void run() {
                            SketchView.this.invalidate();
                        }
                    });
                }
            }
        }
    }

    private void drawZone(Canvas canvas) {
        if (campus == null || !campus.has()) {
            return;
        }
        Path path = new Path();
        path.moveTo(px(campus.latTop(), campus.lonLeft()), py(campus.latTop(), campus.lonLeft()));
        path.lineTo(px(campus.latTop(), campus.lonRight()), py(campus.latTop(), campus.lonRight()));
        path.lineTo(px(campus.latBottom(), campus.lonRight()), py(campus.latBottom(), campus.lonRight()));
        path.lineTo(px(campus.latBottom(), campus.lonLeft()), py(campus.latBottom(), campus.lonLeft()));
        path.close();
        canvas.drawPath(path, pZone);
    }

    private void drawCps(Canvas canvas) {
        if (this.picking) {
            drawPickCps(canvas);
            return;
        }
        /* 三档，一层压一层：
             ① 本场没选中的点 —— 灰褐小点，静默：线从旁边过也不亮，长得全都一样
             ② 本场必过、还没踩 —— 橙红大点 + 白圈 + 光晕 + 「必过」+ 名字（最显眼的标识）
             ③ 本场必过、已踩到 —— 亮绿 + ✓ + 名字
           这一场的考点就 ②③ 那几个，其余一律不参与。
           ★ v5.0.20：不再给「上一场用过的点」单独上灰底 + 「已用」——
             那只是内部参考（v5.0.49 起连抽点都不再避开），画在图上只会让人问「为什么这几个不一样」。 */
        for (int pass = 0; pass < 3; pass++) {
            for (int i = 0; i < cps.size(); i++) {
                double[] cp = cps.get(i);
                if (cp == null || cp.length < 2) {
                    continue;
                }
                boolean lit = isHit(i);
                boolean mate = isMust(i);
                int kind;
                if (lit) {
                    kind = 2;
                } else if (mate) {
                    kind = 1;
                } else {
                    kind = 0;
                }
                if (kind != pass) {
                    continue;
                }
                float x = px(cp[0], cp[1]);
                float y = py(cp[0], cp[1]);
                String nm = nameOf(i);
                if (kind == 2) {
                    float ph = 1.0f;
                    if (i == this.pulseIdx) {
                        long dt = System.currentTimeMillis() - this.pulseStartMs;
                        ph = dt <= 0L ? 0.0f : Math.min(1.0f, dt / 700.0f);
                        pLitHalo.setAlpha((int) (150.0f * (1.0f - ph)));
                    } else {
                        pLitHalo.setAlpha(70);
                    }
                    float hr = dp(16.0f) + (i == this.pulseIdx ? dp(24.0f) * ph : 0.0f);
                    canvas.drawCircle(x, y, hr, pLitHalo);
                    canvas.drawCircle(x, y, dp(12.0f), pLitFill);
                    canvas.drawCircle(x, y, dp(12.0f), pCpRing);
                    canvas.drawText("✓", x, y + dp(4.2f), pLitTick);
                    canvas.drawText(nm.length() == 0 ? ("#" + (i + 1) + " 已踩") : nm, x, y - dp(16.0f), pLitTag);
                } else if (kind == 1) {
                    canvas.drawCircle(x, y, dp(18.0f), pMustHalo);
                    canvas.drawCircle(x, y, dp(12.5f), pMustFill);
                    canvas.drawCircle(x, y, dp(12.5f), pMustRing);
                    canvas.drawText(String.valueOf(i + 1), x, y + dp(4.2f), pMustNum);
                    canvas.drawText("必过", x, y - dp(17.0f), pMustTag);
                    if (nm.length() > 0) {
                        canvas.drawText(nm, x, y + dp(23.0f), pMustTag);
                    }
                } else {
                    canvas.drawCircle(x, y, dp(7.0f), pIdleFill);
                    canvas.drawCircle(x, y, dp(7.0f), pIdleRing);
                    canvas.drawText(String.valueOf(i + 1), x, y + dp(3.0f), pIdleNum);
                }
            }
        }
    }

    /**
     * ★ v5.0.49：选点模式的地图画法。
     *   · 本跑区的点放大成可点圆标：未选 = 白底墨边 + 编号 + 名字；已选 = 橙红「已选」大点
     *   · 其它跑区的点照旧灰褐小点（点它们会提示「不属于本跑区」）
     */
    private void drawPickCps(Canvas canvas) {
        for (int i = 0; i < cps.size(); i++) {
            double[] cp = cps.get(i);
            if (cp == null || cp.length < 2 || inPickPool(i)) {
                continue;
            }
            float x = px(cp[0], cp[1]);
            float y = py(cp[0], cp[1]);
            canvas.drawCircle(x, y, dp(7.0f), pIdleFill);
            canvas.drawCircle(x, y, dp(7.0f), pIdleRing);
            canvas.drawText(String.valueOf(i + 1), x, y + dp(3.0f), pIdleNum);
        }
        /* 未选先画、已选后画 —— 选中的压在没选的上面，别被盖住 */
        for (int pass = 0; pass < 2; pass++) {
            for (int k = 0; k < pickPool.length; k++) {
                int i = pickPool[k];
                if (i < 0 || i >= cps.size()) {
                    continue;
                }
                double[] cp = cps.get(i);
                if (cp == null || cp.length < 2) {
                    continue;
                }
                boolean sel = isPickSel(i);
                if ((pass == 1) != sel) {
                    continue;
                }
                float x = px(cp[0], cp[1]);
                float y = py(cp[0], cp[1]);
                String nm = nameOf(i);
                if (sel) {
                    canvas.drawCircle(x, y, dp(19.0f), pMustHalo);
                    canvas.drawCircle(x, y, dp(12.5f), pMustFill);
                    canvas.drawCircle(x, y, dp(12.5f), pMustRing);
                    canvas.drawText(String.valueOf(i + 1), x, y + dp(4.2f), pMustNum);
                    canvas.drawText("已选", x, y - dp(17.0f), pMustTag);
                    if (nm.length() > 0) {
                        canvas.drawText(nm, x, y + dp(23.0f), pMustTag);
                    }
                } else {
                    canvas.drawCircle(x, y, dp(13.5f), pPickFill);
                    canvas.drawCircle(x, y, dp(13.5f), pPickRing);
                    canvas.drawText(String.valueOf(i + 1), x, y + dp(4.0f), pPickNum);
                    if (nm.length() > 0) {
                        canvas.drawText(nm, x, y + dp(24.0f), pPickName);
                    }
                }
            }
        }
    }

    private void drawStrokes(Canvas canvas) {
        for (int k = 0; k < strokes.size(); k++) {
            drawOne(canvas, strokes.get(k));
        }
        /* 手指还按着的时候也要画出来 —— 路线是跟着手指实时长出来的 */
        if (cur != null) {
            drawOne(canvas, cur);
        }
        List<double[]> all = flat();
        if (all.isEmpty()) {
            return;
        }
        /* 整条路线只标一个起点、一个终点 */
        double[] s = all.get(0);
        float sx = px(s[0], s[1]);
        float sy = py(s[0], s[1]);
        canvas.drawCircle(sx, sy, dp(10.0f), pStart);
        canvas.drawCircle(sx, sy, dp(10.0f), pCpRing);
        canvas.drawText("起", sx, sy + dp(3.4f), pCpNum);
        if (all.size() > 1) {
            double[] e = all.get(all.size() - 1);
            float ex = px(e[0], e[1]);
            float ey = py(e[0], e[1]);
            canvas.drawCircle(ex, ey, dp(9.0f), pEnd);
            canvas.drawCircle(ex, ey, dp(9.0f), pCpRing);
            canvas.drawText("终", ex, ey + dp(3.4f), pCpNum);
        }
    }

    private void drawOne(Canvas canvas, List<double[]> one) {
        if (one == null || one.isEmpty()) {
            return;
        }
        if (one.size() < 2) {
            canvas.drawPoint(px(one.get(0)[0], one.get(0)[1]), py(one.get(0)[0], one.get(0)[1]), pLine);
            return;
        }
        Path path = new Path();
        path.moveTo(px(one.get(0)[0], one.get(0)[1]), py(one.get(0)[0], one.get(0)[1]));
        for (int i = 1; i < one.size(); i++) {
            path.lineTo(px(one.get(i)[0], one.get(i)[1]), py(one.get(i)[0], one.get(i)[1]));
        }
        canvas.drawPath(path, pHead);
        canvas.drawPath(path, pLine);
    }

    private boolean isPinch(MotionEvent e) {
        return e.getPointerCount() >= 2;
    }

    private static float spacing(MotionEvent e) {
        if (e.getPointerCount() < 2) {
            return 0.0f;
        }
        float dx = e.getX(0) - e.getX(1);
        float dy = e.getY(0) - e.getY(1);
        return (float) Math.sqrt((dx * dx) + (dy * dy));
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (!hasPos()) {
            if (e.getActionMasked() == MotionEvent.ACTION_UP && listener != null) {
                listener.onTapEmpty();
            }
            return true;
        }
        if (isPinch(e)) {
            handlePinch(e);
            return true;
        }
        if (this.picking) {
            return handlePickTouch(e);
        }
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (getParent() != null) {
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                lastPx = e.getX();
                lastPy = e.getY();
                double[] first = latLonAt(lastPx, lastPy);
                cur = new ArrayList<double[]>();
                /* 已经有笔画了：先把上一笔的尾巴接过来（按 4 m 插值），
                   这样多笔在数据里是一条连续的线 —— 整条路线只有一个起点一个终点。 */
                if (!strokes.isEmpty()) {
                    List<double[]> prev = strokes.get(strokes.size() - 1);
                    if (prev != null && !prev.isEmpty()) {
                        List<double[]> join = joinPoints(prev.get(prev.size() - 1), first);
                        if (!join.isEmpty()) {
                            cur.addAll(join);
                        }
                    }
                }
                cur.add(first);
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (cur == null) {
                    return true;
                }
                float dx = e.getX() - lastPx;
                float dy = e.getY() - lastPy;
                if ((dx * dx) + (dy * dy) < SAMPLE_PX * SAMPLE_PX) {
                    return true;
                }
                lastPx = e.getX();
                lastPy = e.getY();
                cur.add(latLonAt(lastPx, lastPy));
                invalidate();
                /* 实时刷新底部里程/打卡数（限流 120 ms，别把主线程刷爆） */
                long nowMs = System.currentTimeMillis();
                if (nowMs - lastLiveMs >= 120L) {
                    lastLiveMs = nowMs;
                    recomputeHits();
                    notifyStroke();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (cur != null) {
                    if (cur.size() >= 2) {
                        strokes.add(cur);
                        recomputeHits();
                    }
                    cur = null;
                }
                if (getParent() != null) {
                    getParent().requestDisallowInterceptTouchEvent(false);
                }
                invalidate();
                notifyStroke();
                return true;
            default:
                return true;
        }
    }

    private void handlePinch(MotionEvent e) {
        float dist = spacing(e);
        float mx = (e.getX(0) + e.getX(1)) / 2.0f;
        float my = (e.getY(0) + e.getY(1)) / 2.0f;
        if (!pinching) {
            pinching = true;
            userMoved = true;
            /* ★ v5.0.49：两指缩放后剩下的那一根手指抬起不算「点选」 */
            pickMoved = true;
            cur = null;
            pinchDist = dist;
            pinchZoom = zoom;
            pinchMidX = mx;
            pinchMidY = my;
            pinchLat = centerLat;
            pinchLon = centerLon;
            return;
        }
        if (dist > 1.0f && pinchDist > 1.0f) {
            double nz = pinchZoom + (Math.log(dist / pinchDist) / Math.log(2.0d));
            zoom = Math.min(MAX_ZOOM, Math.max(MIN_ZOOM, nz));
        }
        float adx = mx - pinchMidX;
        float ady = my - pinchMidY;
        double wx = lon2wx(pinchLon, zoom) - adx;
        double wy = lat2wy(pinchLat, zoom) - ady;
        centerLon = wx2lon(wx, zoom);
        centerLat = wy2lat(wy, zoom);
        invalidate();
        if (e.getActionMasked() == MotionEvent.ACTION_POINTER_UP) {
            pinching = false;
        }
    }

    // ──────────────────────────────────────────────────────────────
    //  ★ v5.0.49：手动选点模式的触摸 —— 单指轻点选点，拖动不画线；两指照旧缩放平移
    // ──────────────────────────────────────────────────────────────

    private boolean handlePickTouch(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (getParent() != null) {
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                pickDownX = e.getX();
                pickDownY = e.getY();
                pickMoved = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!pickMoved) {
                    float dx = e.getX() - pickDownX;
                    float dy = e.getY() - pickDownY;
                    float slop = dp(10.0f);
                    if ((dx * dx) + (dy * dy) > slop * slop) {
                        pickMoved = true;
                    }
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (getParent() != null) {
                    getParent().requestDisallowInterceptTouchEvent(false);
                }
                if (!pickMoved && listener != null) {
                    int hit = pickHitAt(e.getX(), e.getY());
                    if (hit >= 0) {
                        listener.onPickPoint(hit);
                    } else if (anyCpAt(e.getX(), e.getY()) >= 0) {
                        listener.onPickNotInZone();
                    }
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                if (getParent() != null) {
                    getParent().requestDisallowInterceptTouchEvent(false);
                }
                return true;
            default:
                return true;
        }
    }

    /** 屏幕点 (x,y) 落在哪个「可选的」打卡点上（28 dp 内取最近）；没有 = -1 */
    private int pickHitAt(float x, float y) {
        int best = -1;
        float bd = dp(28.0f);
        for (int k = 0; k < pickPool.length; k++) {
            int i = pickPool[k];
            if (i < 0 || i >= cps.size()) {
                continue;
            }
            double[] cp = cps.get(i);
            if (cp == null || cp.length < 2) {
                continue;
            }
            float dx = px(cp[0], cp[1]) - x;
            float dy = py(cp[0], cp[1]) - y;
            float d = (float) Math.sqrt((dx * dx) + (dy * dy));
            if (d <= bd) {
                bd = d;
                best = i;
            }
        }
        return best;
    }

    /** 屏幕点 (x,y) 落在任意一个打卡点上（22 dp 内取最近）—— 用来区分「点了别区的点」和「点了空白」 */
    private int anyCpAt(float x, float y) {
        int best = -1;
        float bd = dp(22.0f);
        for (int i = 0; i < cps.size(); i++) {
            double[] cp = cps.get(i);
            if (cp == null || cp.length < 2) {
                continue;
            }
            float dx = px(cp[0], cp[1]) - x;
            float dy = py(cp[0], cp[1]) - y;
            float d = (float) Math.sqrt((dx * dx) + (dy * dy));
            if (d <= bd) {
                bd = d;
                best = i;
            }
        }
        return best;
    }
}
