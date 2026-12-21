package com.ledao.univ;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * ★ v5.0.47：软萌奶茶卡通 IP 形象（纯矢量 + 改良 MBE 粗描边）。
 *
 * 一杯带表情的珍珠奶茶：奶白杯身 + 青绿杯套 + 暖橙吸管 + 圆滚滚珍珠，
 * 周围点缀小星星。全部平涂纯色、粗黑连续轮廓，无渐变无写实阴影。
 */
public final class MascotView extends View {

    private static final int INK = Mbe.INK;
    private static final int CREAM = Mbe.CREAM;
    private static final int TEAL = Mbe.TEAL;
    private static final int TEAL_SOFT = Mbe.TEAL_SOFT;
    private static final int ORANGE = Mbe.ORANGE;
    private static final int YELLOW = Mbe.YELLOW;
    private static final int WHITE = Mbe.WHITE;
    private static final int TEA = 0xFFF3D2A6;
    private static final int BOBA = 0xFF7B5237;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Path body = new Path();
    private final RectF rf = new RectF();

    public MascotView(Context context) {
        super(context);
        fill.setStyle(Paint.Style.FILL);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
    }

    private void shape(int color, float strokeW) {
        fill.setColor(color);
        canvas.drawPath(path, fill);
        line.setColor(INK);
        line.setStrokeWidth(strokeW);
        canvas.drawPath(path, line);
    }

    private Canvas canvas;

    private void roundRect(float l, float t, float r, float b, float rad, int color, float strokeW) {
        rf.set(l, t, r, b);
        path.reset();
        path.addRoundRect(rf, rad, rad, Path.Direction.CW);
        shape(color, strokeW);
    }

    private void strokeLine(float x1, float y1, float x2, float y2, float w, int color) {
        line.setColor(color);
        line.setStrokeWidth(w);
        canvas.drawLine(x1, y1, x2, y2, line);
    }

    private void sparkle(float cx, float cy, float r, int color, float strokeW) {
        float k = r * 0.22f;
        path.reset();
        path.moveTo(cx, cy - r);
        path.quadTo(cx + k, cy - k, cx + r, cy);
        path.quadTo(cx + k, cy + k, cx, cy + r);
        path.quadTo(cx - k, cy + k, cx - r, cy);
        path.quadTo(cx - k, cy - k, cx, cy - r);
        path.close();
        shape(color, strokeW);
    }

    private void star5(float cx, float cy, float outer, float inner, int color) {
        path.reset();
        for (int i = 0; i < 10; i++) {
            double a = Math.toRadians(-90 + i * 36);
            float rad = (i % 2 == 0) ? outer : inner;
            float x = cx + (float) Math.cos(a) * rad;
            float y = cy + (float) Math.sin(a) * rad;
            if (i == 0) {
                path.moveTo(x, y);
            } else {
                path.lineTo(x, y);
            }
        }
        path.close();
        fill.setColor(color);
        canvas.drawPath(path, fill);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        float s = Math.min(w, h);
        float ox = (w - s) * 0.5f;
        float oy = (h - s) * 0.5f;
        canvas = c;
        canvas.save();
        canvas.translate(ox, oy);
        canvas.scale(s / 100.0f, s / 100.0f);

        // 小星星点缀（在杯子后面）
        sparkle(11f, 20f, 5.4f, ORANGE, 1.8f);
        sparkle(89f, 15f, 6.4f, YELLOW, 1.9f);
        sparkle(86f, 44f, 3.6f, TEAL, 1.5f);
        sparkle(9f, 58f, 3.4f, YELLOW, 1.5f);
        sparkle(77f, 8f, 2.6f, ORANGE, 1.3f);

        // 吸管（沿斜向上）
        canvas.save();
        canvas.rotate(-14f, 64f, 28f);
        roundRect(58.2f, 1.5f, 67.4f, 35f, 4.2f, ORANGE, 3.0f);
        strokeLine(60.8f, 7.5f, 60.8f, 14.5f, 1.9f, 0xCCFFFFFF);
        canvas.restore();

        // 奶盖顶
        path.reset();
        path.moveTo(25f, 31f);
        path.quadTo(25f, 16f, 40f, 15f);
        path.lineTo(60f, 15f);
        path.quadTo(75f, 16f, 75f, 31f);
        path.close();
        shape(TEAL_SOFT, 3.0f);

        // 杯身
        body.reset();
        body.moveTo(23f, 37f);
        body.lineTo(77f, 37f);
        body.lineTo(70.8f, 90f);
        body.quadTo(70.0f, 95.8f, 63.6f, 95.8f);
        body.lineTo(36.4f, 95.8f);
        body.quadTo(30.0f, 95.8f, 29.2f, 90f);
        body.close();

        canvas.save();
        canvas.clipPath(body);
        // 杯内奶白底
        fill.setColor(CREAM);
        canvas.drawRect(20f, 35f, 80f, 98f, fill);
        // 奶茶液面（波浪）
        path.reset();
        path.moveTo(18f, 77f);
        path.quadTo(29f, 72f, 40f, 78f);
        path.quadTo(50f, 83f, 60f, 77f);
        path.quadTo(71f, 72f, 82f, 78f);
        path.lineTo(82f, 100f);
        path.lineTo(18f, 100f);
        path.close();
        fill.setColor(TEA);
        canvas.drawPath(path, fill);
        // 珍珠
        float[][] bobas = {{38f, 88.5f, 3.5f}, {47.5f, 83.5f, 3.1f}, {56.5f, 88.5f, 3.5f}, {64.5f, 84.0f, 3.1f}, {45f, 91.5f, 2.7f}, {60.5f, 92.2f, 2.6f}};
        for (float[] b : bobas) {
            fill.setColor(BOBA);
            canvas.drawCircle(b[0], b[1], b[2], fill);
            line.setColor(INK);
            line.setStrokeWidth(1.5f);
            canvas.drawCircle(b[0], b[1], b[2], line);
            fill.setColor(0x99FFFFFF);
            canvas.drawCircle(b[0] - b[2] * 0.32f, b[1] - b[2] * 0.32f, b[2] * 0.24f, fill);
        }
        canvas.restore();

        // 杯身轮廓（在内容之后描，保证连续）
        line.setColor(INK);
        line.setStrokeWidth(3.2f);
        canvas.drawPath(body, line);

        // 杯口
        roundRect(19f, 27.5f, 81f, 40f, 6f, TEAL, 3.2f);
        strokeLine(26f, 32.2f, 37f, 32.2f, 2.0f, 0xBBFFFFFF);

        // 杯套
        roundRect(29.2f, 58f, 70.8f, 76f, 6f, TEAL, 3.0f);
        star5(41.5f, 67f, 4.4f, 1.9f, WHITE);
        strokeLine(53f, 63.4f, 64f, 63.4f, 2.0f, 0xCCFFFFFF);
        strokeLine(53f, 70.8f, 61f, 70.8f, 1.6f, 0x88FFFFFF);

        // 表情（眼睛 + 腮红 + 微笑）
        fill.setColor(INK);
        canvas.drawOval(oval(37.6f, 45.2f, 43.4f, 52.0f), fill);
        canvas.drawOval(oval(56.6f, 45.2f, 62.4f, 52.0f), fill);
        fill.setColor(WHITE);
        canvas.drawCircle(41.4f, 47.0f, 0.95f, fill);
        canvas.drawCircle(60.4f, 47.0f, 0.95f, fill);
        glow.setColor(Mbe.alpha(ORANGE, 0.85f));
        canvas.drawCircle(33.8f, 51.5f, 3.0f, glow);
        canvas.drawCircle(66.2f, 51.5f, 3.0f, glow);
        rf.set(45.4f, 45.8f, 54.6f, 55.0f);
        line.setColor(INK);
        line.setStrokeWidth(2.3f);
        canvas.drawArc(rf, 28f, 124f, false, line);

        canvas.restore();
    }

    private RectF oval(float l, float t, float r, float b) {
        rf.set(l, t, r, b);
        return rf;
    }
}
