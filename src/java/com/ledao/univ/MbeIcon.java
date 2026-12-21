package com.ledao.univ;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * ★ v5.0.47：一套移动端功能图标（改良 MBE 粗描边卡通风）。
 *
 * 统一 24×24 网格、统一线宽、平涂纯色、圆角柔和：
 *   run(跑步) / map(地图) / doc(文档规则) / token(令牌) / log(日志) / user(用户)
 *   / rank(排行榜) / refresh(刷新)
 * 以及同风格的少量功能补充：face(人脸) / window(小窗) / clear(清空) / table(对照表)
 *   / book(使用说明·抽屉) / download(下载) / back(返回) / pin(定位) 。
 */
public final class MbeIcon extends Drawable {

    public static final int INK = 0xFF2B2621;
    public static final int TEAL = 0xFF2BB8A6;
    public static final int TEAL_DARK = 0xFF13897C;
    public static final int TEAL_SOFT = 0xFFD2F3ED;
    public static final int ORANGE = 0xFFFFA23F;
    public static final int ORANGE_DARK = 0xFFD97A1C;
    public static final int ORANGE_SOFT = 0xFFFFE7C8;
    public static final int YELLOW = 0xFFFFD75E;
    public static final int CREAM = 0xFFFFFBF3;
    public static final int WHITE = 0xFFFFFFFF;
    public static final int RED = 0xFFF26B5E;

    private final String name;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rf = new RectF();
    private final RectF rf2 = new RectF();
    private final int sizePx;
    private float alphaMul = 1.0f;
    private Canvas canvas;

    public MbeIcon(Context context, String name, float sizeDp) {
        this.name = name == null ? "run" : name;
        float d = context.getResources().getDisplayMetrics().density;
        this.sizePx = Math.max(1, (int) (sizeDp * d + 0.5f));
        this.fill.setStyle(Paint.Style.FILL);
        this.line.setStyle(Paint.Style.STROKE);
        this.line.setStrokeWidth(2.0f);
        this.line.setStrokeCap(Paint.Cap.ROUND);
        this.line.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override
    public int getIntrinsicWidth() {
        return sizePx;
    }

    @Override
    public int getIntrinsicHeight() {
        return sizePx;
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        if (b.width() <= 0 || b.height() <= 0) {
            return;
        }
        float s = Math.min(b.width(), b.height());
        float ox = b.left + (b.width() - s) * 0.5f;
        float oy = b.top + (b.height() - s) * 0.5f;
        this.canvas = canvas;
        canvas.save();
        canvas.translate(ox, oy);
        canvas.scale(s / 24.0f, s / 24.0f);
        drawIcon(canvas, name);
        canvas.restore();
    }

    // ───────────────────────── 画笔小工具（全部按 24 网格坐标） ─────────────────────────

    private int col(int color) {
        int a = (int) (((color >>> 24) & 255) * alphaMul + 0.5f);
        return (color & 0x00FFFFFF) | (a << 24);
    }

    private void fillPath(Path p, int color, boolean stroke) {
        fill.setColor(col(color));
        canvas.drawPath(p, fill);
        if (stroke) {
            line.setColor(col(INK));
            line.setStrokeWidth(2.0f);
            canvas.drawPath(p, line);
        }
    }

    private void roundRect(float l, float t, float r, float bt, float rad, int color, float strokeW) {
        rf.set(l, t, r, bt);
        path.reset();
        path.addRoundRect(rf, rad, rad, Path.Direction.CW);
        fillPath(path, color, strokeW > 0f);
        if (strokeW > 0f && strokeW != 2.0f) {
            line.setStrokeWidth(strokeW);
            line.setColor(col(INK));
            canvas.drawPath(path, line);
        }
    }

    private void circle(float cx, float cy, float r, int color, float strokeW) {
        if (strokeW > 0f) {
            fill.setColor(col(color));
            canvas.drawCircle(cx, cy, r, fill);
            line.setColor(col(INK));
            line.setStrokeWidth(strokeW);
            canvas.drawCircle(cx, cy, r, line);
        } else {
            fill.setColor(col(color));
            canvas.drawCircle(cx, cy, r, fill);
        }
    }

    private void stroke(float x1, float y1, float x2, float y2, float w, int color) {
        line.setColor(col(color));
        line.setStrokeWidth(w);
        canvas.drawLine(x1, y1, x2, y2, line);
    }

    private void arc(float l, float t, float r, float b, float start, float sweep, float w, int color) {
        rf.set(l, t, r, b);
        line.setColor(col(color));
        line.setStrokeWidth(w);
        canvas.drawArc(rf, start, sweep, false, line);
    }

    private void star(float cx, float cy, float outer, float inner, int color) {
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
        fill.setColor(col(color));
        canvas.drawPath(path, fill);
    }

    private void arrowArc(float startDeg, float sweepDeg, float radius) {
        float cx = 12f;
        float cy = 12f;
        // 墨线打底 + 青色内芯
        arc(cx - radius, cy - radius, cx + radius, cy + radius, startDeg, sweepDeg, 4.2f, INK);
        arc(cx - radius, cy - radius, cx + radius, cy + radius, startDeg, sweepDeg, 2.0f, TEAL);
        float end = (float) Math.toRadians(startDeg + sweepDeg);
        // Android 角度：0°=三点钟，顺时针为正（y 向下）
        float px = cx + (float) Math.cos(end) * radius;
        float py = cy + (float) Math.sin(end) * radius;
        float tx = -(float) Math.sin(end);
        float ty = (float) Math.cos(end);
        float nx = (float) Math.cos(end);
        float ny = (float) Math.sin(end);
        float hw = 2.3f;
        float hl = 3.4f;
        path.reset();
        path.moveTo(px + nx * hw, py + ny * hw);
        path.lineTo(px - nx * hw, py - ny * hw);
        path.lineTo(px + tx * hl, py + ty * hl);
        path.close();
        fillPath(path, TEAL, true);
    }

    private void drawIcon(Canvas canvas, String n) {
        this.canvas = canvas;
        if ("run".equals(n)) {
            // 运动鞋（跑步）
            stroke(1.4f, 10.6f, 3.6f, 10.6f, 1.8f, ORANGE);
            stroke(1.0f, 13.2f, 3.0f, 13.2f, 1.8f, ORANGE);
            path.reset();
            path.moveTo(4.8f, 16.0f);
            path.lineTo(4.9f, 12.2f);
            path.quadTo(5.0f, 10.7f, 6.5f, 10.6f);
            path.lineTo(9.6f, 10.4f);
            path.quadTo(10.6f, 10.4f, 11.3f, 11.4f);
            path.lineTo(12.8f, 13.2f);
            path.quadTo(13.5f, 14.0f, 14.8f, 14.0f);
            path.lineTo(19.2f, 14.0f);
            path.quadTo(20.6f, 14.0f, 20.8f, 15.4f);
            path.lineTo(21.0f, 16.0f);
            path.close();
            fillPath(path, TEAL, true);
            stroke(6.2f, 12.1f, 7.6f, 12.1f, 1.4f, WHITE);
            stroke(6.1f, 13.6f, 7.8f, 13.6f, 1.4f, WHITE);
            roundRect(3.8f, 15.7f, 21.2f, 19.0f, 1.7f, WHITE, 0f);
            line.setColor(col(INK));
            line.setStrokeWidth(2.0f);
            rf.set(3.8f + 1f, 15.7f + 1f, 21.2f - 1f, 19.0f - 1f);
            path.reset();
            path.addRoundRect(rf, 1.4f, 1.4f, Path.Direction.CW);
            canvas.drawPath(path, line);
        } else if ("map".equals(n)) {
            // 折叠地图 + 定位针
            path.reset();
            path.moveTo(3.0f, 6.8f);
            path.lineTo(8.6f, 5.2f);
            path.lineTo(8.6f, 18.2f);
            path.lineTo(3.0f, 19.6f);
            path.close();
            fillPath(path, TEAL_SOFT, true);
            path.reset();
            path.moveTo(8.6f, 5.2f);
            path.lineTo(15.2f, 7.2f);
            path.lineTo(15.2f, 20.0f);
            path.lineTo(8.6f, 18.2f);
            path.close();
            fillPath(path, WHITE, true);
            path.reset();
            path.moveTo(15.2f, 7.2f);
            path.lineTo(21.0f, 5.4f);
            path.lineTo(21.0f, 18.6f);
            path.lineTo(15.2f, 20.0f);
            path.close();
            fillPath(path, ORANGE_SOFT, true);
            path.reset();
            path.moveTo(12.2f, 14.8f);
            path.cubicTo(10.4f, 12.4f, 9.2f, 11.1f, 9.2f, 9.4f);
            path.arcTo(new RectF(9.2f, 6.4f, 15.2f, 12.4f), 180f, 180f, true);
            path.cubicTo(15.2f, 11.1f, 14.0f, 12.4f, 12.2f, 14.8f);
            path.close();
            // 用整圆 + 小尾巴的简化方式更稳
            path.reset();
            path.moveTo(12.2f, 15.0f);
            path.cubicTo(10.6f, 12.8f, 9.3f, 11.3f, 9.3f, 9.4f);
            path.cubicTo(9.3f, 7.8f, 10.6f, 6.5f, 12.2f, 6.5f);
            path.cubicTo(13.8f, 6.5f, 15.1f, 7.8f, 15.1f, 9.4f);
            path.cubicTo(15.1f, 11.3f, 13.8f, 12.8f, 12.2f, 15.0f);
            path.close();
            fillPath(path, ORANGE, true);
            circle(12.2f, 9.4f, 1.2f, WHITE, 0f);
        } else if ("doc".equals(n)) {
            // 文档规则：纸页 + 折角 + 勾
            roundRect(5.4f, 3.4f, 18.8f, 20.6f, 2.4f, CREAM, 2.0f);
            path.reset();
            path.moveTo(14.0f, 3.4f);
            path.lineTo(18.8f, 8.2f);
            path.lineTo(14.0f, 8.2f);
            path.close();
            fillPath(path, ORANGE_SOFT, true);
            stroke(8.3f, 11.4f, 15.8f, 11.4f, 1.5f, INK);
            stroke(8.3f, 14.2f, 15.8f, 14.2f, 1.5f, INK);
            stroke(8.3f, 17.0f, 12.0f, 17.0f, 1.5f, INK);
            circle(17.2f, 17.2f, 2.4f, ORANGE, 1.8f);
            stroke(16.2f, 17.2f, 17.0f, 18.0f, 1.3f, WHITE);
            stroke(17.0f, 18.0f, 18.3f, 16.5f, 1.3f, WHITE);
        } else if ("token".equals(n)) {
            // 令牌：钥匙
            circle(8.0f, 12.0f, 4.6f, ORANGE, 2.0f);
            circle(8.0f, 12.0f, 1.9f, CREAM, 1.8f);
            stroke(6.0f, 9.4f, 6.9f, 8.5f, 1.3f, WHITE);
            roundRect(12.2f, 10.6f, 21.0f, 13.4f, 1.4f, ORANGE, 2.0f);
            roundRect(15.6f, 13.1f, 17.4f, 16.1f, 0.9f, ORANGE, 1.8f);
            roundRect(18.4f, 13.1f, 20.0f, 15.5f, 0.9f, ORANGE, 1.8f);
        } else if ("log".equals(n)) {
            // 日志：活页本
            roundRect(4.6f, 4.0f, 19.4f, 20.0f, 2.3f, CREAM, 2.0f);
            roundRect(4.6f, 4.0f, 8.4f, 20.0f, 2.0f, TEAL, 2.0f);
            circle(8.4f, 8.0f, 1.15f, WHITE, 1.6f);
            circle(8.4f, 12.0f, 1.15f, WHITE, 1.6f);
            circle(8.4f, 16.0f, 1.15f, WHITE, 1.6f);
            stroke(11.4f, 9.0f, 16.8f, 9.0f, 1.5f, INK);
            stroke(11.4f, 12.4f, 16.8f, 12.4f, 1.5f, INK);
            stroke(11.4f, 15.8f, 14.6f, 15.8f, 1.5f, INK);
        } else if ("user".equals(n)) {
            // 用户：圆头 + 肩膀 + 小表情
            path.reset();
            path.moveTo(4.8f, 20.6f);
            path.quadTo(4.8f, 14.9f, 12.0f, 14.9f);
            path.quadTo(19.2f, 14.9f, 19.2f, 20.6f);
            path.close();
            fillPath(path, TEAL, true);
            circle(12.0f, 8.8f, 4.7f, CREAM, 2.0f);
            circle(10.3f, 8.4f, 0.72f, INK, 0f);
            circle(13.7f, 8.4f, 0.72f, INK, 0f);
            arc(10.3f, 9.2f, 13.7f, 11.6f, 20f, 140f, 1.2f, INK);
            fill.setColor(col(Sketch.alpha(ORANGE, 0.85f)));
            canvas.drawCircle(8.9f, 10.0f, 0.85f, fill);
            canvas.drawCircle(15.1f, 10.0f, 0.85f, fill);
        } else if ("rank".equals(n)) {
            // 排行榜：奖杯
            circle(6.4f, 8.4f, 2.7f, WHITE, 2.0f);
            circle(17.6f, 8.4f, 2.7f, WHITE, 2.0f);
            roundRect(11.0f, 15.0f, 13.0f, 18.4f, 0.8f, ORANGE, 2.0f);
            roundRect(8.0f, 18.0f, 16.0f, 20.6f, 1.3f, ORANGE, 2.0f);
            path.reset();
            path.moveTo(7.2f, 4.6f);
            path.lineTo(16.8f, 4.6f);
            path.lineTo(16.2f, 10.8f);
            path.quadTo(15.8f, 14.8f, 12.0f, 15.6f);
            path.quadTo(8.2f, 14.8f, 7.8f, 10.8f);
            path.close();
            fillPath(path, ORANGE, true);
            star(12.0f, 9.5f, 2.7f, 1.15f, WHITE);
        } else if ("refresh".equals(n)) {
            // 刷新：两段环形箭头
            arrowArc(200f, 108f, 6.6f);
            arrowArc(20f, 108f, 6.6f);
        } else if ("face".equals(n)) {
            // 人脸：笑脸 + 腮红
            circle(12.0f, 12.0f, 8.2f, CREAM, 2.0f);
            circle(9.4f, 11.2f, 1.0f, INK, 0f);
            circle(14.6f, 11.2f, 1.0f, INK, 0f);
            arc(9.4f, 12.4f, 14.6f, 16.4f, 18f, 144f, 1.6f, INK);
            fill.setColor(col(Sketch.alpha(ORANGE, 0.85f)));
            canvas.drawCircle(7.6f, 14.2f, 1.35f, fill);
            canvas.drawCircle(16.4f, 14.2f, 1.35f, fill);
            arc(9.2f, 5.6f, 14.0f, 9.6f, 200f, 90f, 2.0f, TEAL);
        } else if ("window".equals(n)) {
            // 迷你小窗
            roundRect(3.4f, 5.2f, 20.6f, 18.8f, 2.4f, WHITE, 2.0f);
            roundRect(4.6f, 6.2f, 19.4f, 10.0f, 1.4f, TEAL, 1.8f);
            circle(6.9f, 8.1f, 0.72f, WHITE, 0f);
            circle(9.3f, 8.1f, 0.72f, ORANGE, 0f);
            circle(11.7f, 8.1f, 0.72f, WHITE, 0f);
            roundRect(6.2f, 12.2f, 17.8f, 15.6f, 1.2f, ORANGE_SOFT, 1.7f);
        } else if ("clear".equals(n)) {
            // 清空：垃圾桶
            path.reset();
            path.moveTo(9.4f, 6.0f);
            path.quadTo(9.4f, 4.0f, 12.0f, 4.0f);
            path.quadTo(14.6f, 4.0f, 14.6f, 6.0f);
            line.setColor(col(INK));
            line.setStrokeWidth(2.0f);
            canvas.drawPath(path, line);
            roundRect(5.2f, 6.2f, 18.8f, 8.8f, 1.2f, ORANGE, 2.0f);
            path.reset();
            path.moveTo(6.8f, 9.0f);
            path.lineTo(17.2f, 9.0f);
            path.lineTo(16.3f, 20.2f);
            path.quadTo(16.2f, 21.0f, 15.2f, 21.0f);
            path.lineTo(8.8f, 21.0f);
            path.quadTo(7.8f, 21.0f, 7.7f, 20.2f);
            path.close();
            fillPath(path, WHITE, true);
            stroke(10.2f, 11.8f, 10.4f, 18.2f, 1.5f, INK);
            stroke(13.8f, 11.8f, 13.6f, 18.2f, 1.5f, INK);
        } else if ("table".equals(n)) {
            // 数据对照表
            roundRect(3.6f, 4.4f, 20.4f, 19.6f, 2.4f, WHITE, 2.0f);
            roundRect(4.8f, 5.4f, 19.2f, 9.6f, 1.4f, TEAL, 1.8f);
            stroke(10.0f, 10.2f, 10.0f, 19.0f, 1.3f, INK);
            stroke(14.4f, 10.2f, 14.4f, 19.0f, 1.3f, INK);
            stroke(5.2f, 14.5f, 19.2f, 14.5f, 1.3f, INK);
        } else if ("book".equals(n)) {
            // 使用说明：摊开的书
            path.reset();
            path.moveTo(3.8f, 6.0f);
            path.quadTo(7.8f, 4.6f, 11.6f, 5.8f);
            path.lineTo(11.6f, 18.8f);
            path.quadTo(7.8f, 17.6f, 3.8f, 19.2f);
            path.close();
            fillPath(path, WHITE, true);
            path.reset();
            path.moveTo(12.4f, 5.8f);
            path.quadTo(16.2f, 4.6f, 20.2f, 6.0f);
            path.lineTo(20.2f, 19.2f);
            path.quadTo(16.2f, 17.6f, 12.4f, 18.8f);
            path.close();
            fillPath(path, TEAL_SOFT, true);
            stroke(6.0f, 9.0f, 9.4f, 9.6f, 1.4f, INK);
            stroke(6.0f, 12.0f, 9.4f, 12.6f, 1.4f, INK);
            stroke(14.6f, 9.6f, 18.0f, 9.0f, 1.4f, INK);
            stroke(14.6f, 12.6f, 18.0f, 12.0f, 1.4f, INK);
        } else if ("download".equals(n)) {
            // 下载
            roundRect(10.7f, 3.6f, 13.3f, 12.8f, 1.0f, ORANGE, 2.0f);
            path.reset();
            path.moveTo(8.2f, 10.4f);
            path.lineTo(12.0f, 14.6f);
            path.lineTo(15.8f, 10.4f);
            path.close();
            fillPath(path, ORANGE, true);
            path.reset();
            path.moveTo(4.4f, 14.4f);
            path.lineTo(4.4f, 18.0f);
            path.quadTo(4.4f, 20.4f, 6.8f, 20.4f);
            path.lineTo(17.2f, 20.4f);
            path.quadTo(19.6f, 20.4f, 19.6f, 18.0f);
            path.lineTo(19.6f, 14.4f);
            line.setColor(col(INK));
            line.setStrokeWidth(2.1f);
            canvas.drawPath(path, line);
        } else if ("back".equals(n)) {
            // 返回
            roundRect(5.2f, 10.7f, 19.6f, 13.3f, 1.0f, TEAL, 2.0f);
            path.reset();
            path.moveTo(9.8f, 6.0f);
            path.lineTo(4.0f, 12.0f);
            path.lineTo(9.8f, 18.0f);
            path.close();
            fillPath(path, TEAL, true);
        } else if ("pin".equals(n)) {
            // 定位
            path.reset();
            path.moveTo(12.0f, 21.0f);
            path.cubicTo(9.6f, 17.2f, 6.6f, 14.4f, 6.6f, 10.0f);
            path.cubicTo(6.6f, 7.0f, 9.0f, 4.6f, 12.0f, 4.6f);
            path.cubicTo(15.0f, 4.6f, 17.4f, 7.0f, 17.4f, 10.0f);
            path.cubicTo(17.4f, 14.4f, 14.4f, 17.2f, 12.0f, 21.0f);
            path.close();
            fillPath(path, ORANGE, true);
            circle(12.0f, 10.0f, 2.0f, WHITE, 1.8f);
        } else {
            // 未知名字：画一个小方块星星兜底
            star(12f, 12f, 7f, 3f, YELLOW);
            circle(12f, 12f, 6.5f, TEAL_SOFT, 2.0f);
        }
    }

    @Override
    public void setAlpha(int alpha) {
        float v = alpha / 255.0f;
        if (v != alphaMul) {
            alphaMul = v;
            invalidateSelf();
        }
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
