package com.ledao.univ;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * ★ v5.0.48：步频面积折线图（对齐步道乐跑官方 App 4.3.3 详情页的「步/分钟」图）。
 *
 * 数据就是 recordDetailV270 的 step_info.list（每个 interval 秒的步数；interval=60 时即步/分钟）。
 * 画法参照官方 MPAndroidChart 配置：CUBIC_BEZIER 平滑曲线、绿色描边、绿色向下渐变填充、
 * 左侧 0 / 中间刻度，底部时间（分钟）刻度，右下「时间(分钟)」。
 */
public final class StepChartView extends View {

    // ★ v5.0.48：改成助手的 MBE 配色（青绿曲线 + 青绿渐变面积 + 墨色系文字）
    private static final int C_LINE = Mbe.TEAL;
    private static final int C_LABEL = Mbe.INK2;
    private static final int C_GRID = 0x1A2B2621;
    private static final int C_AXIS = 0x402B2621;

    private final List<Integer> values = new ArrayList<>();
    private int intervalSec = 60;
    private boolean hasData = false;

    private final Paint pLine = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pGrid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pAxis = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pLabel = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pHint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public StepChartView(Context context) {
        super(context);
        pLine.setStyle(Paint.Style.STROKE);
        pLine.setColor(C_LINE);
        pLine.setStrokeWidth(dp(2.2f));
        pLine.setStrokeCap(Paint.Cap.ROUND);
        pLine.setStrokeJoin(Paint.Join.ROUND);

        pFill.setStyle(Paint.Style.FILL);

        pGrid.setStyle(Paint.Style.STROKE);
        pGrid.setColor(C_GRID);
        pGrid.setStrokeWidth(Math.max(1f, dp(0.8f)));

        pAxis.setStyle(Paint.Style.STROKE);
        pAxis.setColor(C_AXIS);
        pAxis.setStrokeWidth(Math.max(1f, dp(1.0f)));

        pLabel.setColor(C_LABEL);
        pLabel.setTextSize(sp(12.0f));

        pHint.setColor(Mbe.INK2);
        pHint.setTextAlign(Paint.Align.CENTER);
        pHint.setTextSize(sp(12.5f));
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    private float sp(float v) {
        return v * getResources().getDisplayMetrics().scaledDensity;
    }

    public void setData(List<Integer> list, int intervalSec) {
        values.clear();
        if (list != null) {
            values.addAll(list);
        }
        this.intervalSec = intervalSec > 0 ? intervalSec : 60;
        hasData = !values.isEmpty();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        if (!hasData) {
            canvas.drawText("暂无步频数据", w / 2.0f, h / 2.0f + sp(4.0f), pHint);
            return;
        }
        float left = dp(40.0f);
        float right = w - dp(86.0f);
        float top = dp(10.0f);
        float bottom = h - dp(26.0f);
        float plotW = right - left;
        float plotH = bottom - top;
        if (plotW < dp(40.0f) || plotH < dp(40.0f)) {
            return;
        }

        int n = values.size();
        // interval != 60 时换算成「步/分钟」，与左侧单位一致
        double scale = 60.0d / Math.max(1, intervalSec);
        int maxVal = 0;
        for (int i = 0; i < n; i++) {
            Integer v = values.get(i);
            int sv = v == null ? 0 : (int) Math.round(v * scale);
            if (sv > maxVal) {
                maxVal = sv;
            }
        }
        int niceMax = Math.max(100, (int) Math.ceil(maxVal / 50.0d) * 50);

        // 网格 + 左侧刻度（官方只标 0 和中间一档，如 100）
        pGrid.setColor(C_GRID);
        canvas.drawLine(left, top + plotH * 0.25f, right, top + plotH * 0.25f, pGrid);
        canvas.drawLine(left, top + plotH * 0.50f, right, top + plotH * 0.50f, pGrid);
        canvas.drawLine(left, top + plotH * 0.75f, right, top + plotH * 0.75f, pGrid);
        canvas.drawLine(left, bottom, right, bottom, pAxis);
        canvas.drawLine(left, top, left, bottom, pAxis);

        Paint.FontMetrics fm = pLabel.getFontMetrics();
        pLabel.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText("0", left - dp(6.0f), bottom - (fm.ascent + fm.descent) / 2.0f, pLabel);
        canvas.drawText(String.valueOf(niceMax / 2), left - dp(6.0f),
                top + plotH * 0.50f - (fm.ascent + fm.descent) / 2.0f, pLabel);

        // 底部时间刻度（分钟）：官方 0,2,4,6,8,10
        double xMaxMin = n > 1 ? (n - 1) * (double) intervalSec / 60.0d : 0.0d;
        if (xMaxMin <= 0.0d) {
            xMaxMin = 1.0d;
        }
        double step = 1.0d;
        double[] cands = {1.0d, 2.0d, 5.0d, 10.0d, 15.0d, 20.0d, 30.0d, 60.0d};
        for (double c : cands) {
            if (xMaxMin / c <= 6.0d) {
                step = c;
                break;
            }
        }
        pLabel.setTextAlign(Paint.Align.CENTER);
        float xLabelBase = bottom + dp(18.0f);
        for (double t = 0.0d; t <= xMaxMin + 1e-6d; t += step) {
            float x = left + (float) (plotW * (t / xMaxMin));
            canvas.drawText(String.format(Locale.US, "%.0f", t), x, xLabelBase, pLabel);
        }
        // 右下单位
        pLabel.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText("时间(分钟)", w - dp(2.0f), xLabelBase, pLabel);

        // 点坐标
        float[] px = new float[n];
        float[] py = new float[n];
        for (int i = 0; i < n; i++) {
            px[i] = n == 1 ? (left + plotW * 0.5f) : (left + plotW * i / (float) (n - 1));
            double v = values.get(i) == null ? 0.0d : values.get(i) * scale;
            py[i] = bottom - (float) (plotH * (v / niceMax));
        }

        Path line = new Path();
        if (n == 1) {
            line.moveTo(left, py[0]);
            line.lineTo(right, py[0]);
        } else {
            // 单调三次 Hermite 平滑，避免普通贝塞尔在峰谷处过冲
            float[] d = new float[n - 1];
            for (int i = 0; i < n - 1; i++) {
                d[i] = py[i + 1] - py[i];
            }
            float[] m = new float[n];
            m[0] = d[0];
            m[n - 1] = d[n - 2];
            for (int i = 1; i < n - 1; i++) {
                if (d[i - 1] * d[i] <= 0f) {
                    m[i] = 0f;
                } else {
                    float avg = (d[i - 1] + d[i]) * 0.5f;
                    if (Math.abs(avg) > 3.0f * Math.abs(d[i - 1])) {
                        avg = 3.0f * d[i - 1];
                    }
                    if (Math.abs(avg) > 3.0f * Math.abs(d[i])) {
                        avg = 3.0f * d[i];
                    }
                    m[i] = avg;
                }
            }
            line.moveTo(px[0], py[0]);
            for (int i = 0; i < n - 1; i++) {
                float dx = px[i + 1] - px[i];
                // m[i] 已经是「整段」的斜率（像素/段），控制点取 1/3
                line.cubicTo(px[i] + dx / 3.0f, py[i] + m[i] / 3.0f,
                        px[i + 1] - dx / 3.0f, py[i + 1] - m[i + 1] / 3.0f,
                        px[i + 1], py[i + 1]);
            }
        }

        // 渐变面积（顶部绿 → 底部透明）
        Path area = new Path(line);
        if (n == 1) {
            area.lineTo(right, bottom);
            area.lineTo(left, bottom);
        } else {
            area.lineTo(px[n - 1], bottom);
            area.lineTo(px[0], bottom);
        }
        area.close();
        pFill.setShader(new LinearGradient(0f, top, 0f, bottom,
                new int[]{0xCC2BB8A6, 0x8A2BB8A6, 0x062BB8A6},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawPath(area, pFill);

        // 曲线
        canvas.drawPath(line, pLine);
    }
}
