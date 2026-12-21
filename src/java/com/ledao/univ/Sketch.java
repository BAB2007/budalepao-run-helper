package com.ledao.univ;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.TextView;

/**
 * Sketch —— 矢量框工具箱（★ v5.0.47：改良 MBE 粗描边卡通风）。
 *
 * 这一版只保留干净、可预测的矢量绘制：
 *   1) 所有框都是「连续均匀的粗黑轮廓 + 纯色平涂 + 大圆角」；
 *   2) 有颜色的按钮 / 徽章加一小段白色高光（MBE 常见语汇，仍是纯矢量平涂，不用渐变/写实阴影）；
 *   3) 系统圆润无衬线字体，不再套手写体；按压缩放保留（轻量，不复杂）。
 */
public final class Sketch {

    /** MBE 墨线（暖黑，比纯黑柔和一点） */
    public static final int INK = 0xFF2B2621;
    /** 按钮上的墨字 */
    public static final int INK_TEXT = 0xFF2B2621;
    /** 卡片纸白 */
    public static final int PAPER = 0xFFFFFFFF;
    /** 胶带黄（旧素材，保留常量） */
    public static final int TAPE = 0xCFF2D277;

    /** 统一粗描边线宽（dp） */
    public static final float STROKE_DP = 2.4f;

    private static Typeface sHand;
    private static boolean sHandTried = false;
    /** View 的 keyed tag：是否已经挂过按压回弹（不能碰普通的 setTag，那里存的是按钮颜色串） */
    private static final int KEY_FEEDBACK = 0x7f0f0001;

    private Sketch() {
    }

    // ───────────────────────── 基础工具 ─────────────────────────

    public static float density(Context c) {
        return c.getResources().getDisplayMetrics().density;
    }

    public static int dp(Context c, float v) {
        return (int) (v * density(c) + 0.5f);
    }

    /** 按比例调 alpha（和原 alpha 相乘） */
    public static int alpha(int color, float a) {
        if (a < 0f) {
            a = 0f;
        }
        if (a > 1f) {
            a = 1f;
        }
        int na = (int) (Color.alpha(color) * a + 0.5f);
        return (color & 0x00FFFFFF) | (na << 24);
    }

    private static double lum(int color) {
        return (Color.red(color) * 0.299d) + (Color.green(color) * 0.587d) + (Color.blue(color) * 0.114d);
    }

    /** 亮底一律墨字，深底才白字 */
    public static int onColor(int fill) {
        return lum(fill) > 118.0d ? INK_TEXT : 0xFFFFFFFF;
    }

    // ───────────────────────── 字体 ─────────────────────────

    public static Typeface hand(Context c) {
        if (!sHandTried) {
            sHandTried = true;
            try {
                Context app = c.getApplicationContext();
                sHand = Typeface.createFromAsset((app != null ? app : c).getAssets(), "fonts/ZCOOLKuaiLe-Regular.ttf");
            } catch (Throwable unused) {
                sHand = null;
            }
        }
        return sHand;
    }

    /** ★ v5.0.47：圆润无衬线系统字体（等宽日志保持原样） */
    public static void font(TextView tv) {
        if (tv == null) {
            return;
        }
        try {
            Typeface cur = tv.getTypeface();
            if (cur == Typeface.MONOSPACE) {
                return;
            }
            int style = (cur != null && cur.isBold()) ? Typeface.BOLD : Typeface.NORMAL;
            tv.setTypeface(Typeface.create("sans-serif", style));
        } catch (Throwable unused) {
        }
    }

    /** 递归套字体：盖住直接 new TextView/Button 构建的那些界面（抽屉、弹窗、提示） */
    public static void applyFonts(View v) {
        if (v == null) {
            return;
        }
        if (v instanceof TextView) {
            font((TextView) v);
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0, n = g.getChildCount(); i < n; i++) {
                applyFonts(g.getChildAt(i));
            }
        }
    }

    // ───────────────────────── 按压回弹（轻量） ─────────────────────────

    public static void press(View v) {
        if (v == null || v.getTag(KEY_FEEDBACK) != null) {
            return;
        }
        v.setTag(KEY_FEEDBACK, Boolean.TRUE);
        final float dy = dp(v.getContext(), 1.4f);
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View view, MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    view.animate().cancel();
                    view.animate().scaleX(0.96f).scaleY(0.96f).translationY(dy)
                            .setDuration(60L).setInterpolator(new DecelerateInterpolator()).start();
                } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    view.animate().cancel();
                    view.animate().scaleX(1.0f).scaleY(1.0f).translationY(0.0f)
                            .setDuration(240L).setInterpolator(new OvershootInterpolator(2.0f)).start();
                }
                return false;
            }
        });
    }

    /** 旧版首屏入场动画：保留接口，直接 no-op（不要复杂特效） */
    public static void enter(ViewGroup container) {
    }

    // ───────────────────────── 工厂：MBE 矢量框 ─────────────────────────

    /** MBE 粗描边框：纯色平涂 + 统一粗黑轮廓 + 大圆角 */
    public static Box flat(Context c, int fill, int stroke, float radiusDp) {
        return flat(density(c), fill, stroke, radiusDp);
    }

    public static Box flat(float density, int fill, int stroke, float radiusDp) {
        Box b = new Box(density);
        b.fillColor = fill;
        b.strokeColor = stroke != 0 ? INK : 0;
        b.strokePx = stroke != 0 ? STROKE_DP * density : 0f;
        float r = radiusDp;
        if (r < 9f) {
            r = 9f;
        }
        b.radiusPx = r * density;
        return b;
    }

    /** 卡片：白底/纸色底 + 粗黑轮廓 + 大圆角 */
    public static Box card(Context c, int fill, int stroke, float radiusDp) {
        return card(density(c), fill, stroke, radiusDp);
    }

    public static Box card(float density, int fill, int stroke, float radiusDp) {
        Box b = flat(density, fill, stroke != 0 ? stroke : INK, radiusDp < 16f ? 16f : radiusDp);
        return b;
    }

    /** 按钮：比卡片小一号的圆角，纯色块 + 粗黑轮廓 + 一小段白色高光 */
    public static Box button(Context c, int fill, int stroke, float radiusDp) {
        return button(density(c), fill, stroke, radiusDp);
    }

    public static Box button(float density, int fill, int stroke, float radiusDp) {
        Box b = flat(density, fill, stroke != 0 ? stroke : INK, radiusDp < 12f ? 12f : radiusDp);
        if (Color.alpha(fill) > 200) {
            b.gloss = true;
        }
        return b;
    }

    /** 状态条 / 提示条 */
    public static Box note(Context c, int fill, int stroke) {
        return note(density(c), fill, stroke);
    }

    public static Box note(float density, int fill, int stroke) {
        return flat(density, fill, stroke != 0 ? stroke : INK, 14f);
    }

    /** 圆点 / 圆形色块 */
    public static Box dot(Context c, int fill, int stroke) {
        return dot(density(c), fill, stroke);
    }

    public static Box dot(float density, int fill, int stroke) {
        return flat(density, fill, stroke != 0 ? stroke : INK, 999f);
    }

    // ───────────────────────── 底色 ─────────────────────────

    public static Drawable paper(Context c, int bg) {
        return new android.graphics.drawable.ColorDrawable(bg);
    }

    public static Drawable lined(Context c, int bg, int lineColor, float radiusDp) {
        return flat(c, bg, lineColor, radiusDp);
    }

    public static Drawable tape(Context c) {
        return new Tape(density(c));
    }

    // ───────────────────────── MBE 框 Drawable ─────────────────────────

    public static final class Box extends Drawable {
        private final float density;
        private int fillColor;
        private int strokeColor;
        private float radiusPx;
        private float strokePx;
        private boolean gloss;
        private long seed = 1001L;
        private float alphaMul = 1.0f;

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final Rect boundsCache = new Rect();
        private final RectF work = new RectF();
        private final RectF innerWork = new RectF();
        private boolean built = false;

        Box(float density) {
            this.density = density;
        }

        /** 换个填充色 */
        public Box fill(int color) {
            this.fillColor = color;
            return this;
        }

        /** 换个描边色（有描边就画，传 0 表示取消描边） */
        public Box stroke(int color) {
            this.strokeColor = color;
            return this;
        }

        /** 是否画 MBE 白色高光 */
        public Box gloss(boolean g) {
            this.gloss = g;
            return this;
        }

        public Box seed(long s) {
            this.seed = s;
            return this;
        }

        @Override
        protected void onBoundsChange(Rect bounds) {
            super.onBoundsChange(bounds);
            built = false;
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.width() <= 0 || b.height() <= 0) {
                return;
            }
            if (!built || !boundsCache.equals(b)) {
                rebuild();
            }
            final float am = alphaMul;
            // 1) 纯色平涂
            if (Color.alpha(fillColor) > 0) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(mulAlpha(fillColor, am));
                canvas.drawPath(path, paint);
            }
            // 2) MBE 白色高光（短短一段弧线，纯矢量）
            if (gloss && Color.alpha(fillColor) > 60) {
                float w = b.width();
                float h = b.height();
                float insetX = Math.max(strokePx * 1.1f, Math.min(w * 0.10f, h * 0.26f));
                float insetY = Math.max(strokePx * 1.0f, h * 0.20f);
                innerWork.set(b.left + insetX, b.top + insetY, b.right - insetX, b.bottom - insetY);
                if (innerWork.width() > 4f && innerWork.height() > 4f) {
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeCap(Paint.Cap.ROUND);
                    paint.setStrokeWidth(Math.max(1.6f * density, Math.min(h * 0.085f, w * 0.03f)));
                    paint.setColor(mulAlpha(0xB3FFFFFF, am));
                    canvas.drawArc(innerWork, 196f, 46f, false, paint);
                }
            }
            // 3) 连续均匀粗黑轮廓
            if (strokePx > 0f && Color.alpha(strokeColor) > 0) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeJoin(Paint.Join.ROUND);
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeWidth(strokePx);
                paint.setColor(mulAlpha(strokeColor, am));
                canvas.drawPath(path, paint);
            }
        }

        private static int mulAlpha(int color, float mul) {
            int a = (int) (Color.alpha(color) * mul + 0.5f);
            return (color & 0x00FFFFFF) | (a << 24);
        }

        private void rebuild() {
            Rect b = getBounds();
            boundsCache.set(b);
            built = true;
            float inset = strokePx * 0.5f + 0.5f;
            work.set(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset);
            if (work.width() <= 0f || work.height() <= 0f) {
                path.reset();
                return;
            }
            float maxRad = Math.min(work.width(), work.height()) * 0.5f;
            float rad = Math.min(radiusPx, maxRad);
            path.reset();
            path.addRoundRect(work, rad, rad, Path.Direction.CW);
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
            paint.setColorFilter(colorFilter);
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    // ───────────────────────── 旧胶带素材（保留，不再用于主界面） ─────────────────────────

    private static final class Tape extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float density;
        private final Path path = new Path();
        private final Rect cached = new Rect();

        Tape(float density) {
            this.density = density;
        }

        @Override
        protected void onBoundsChange(Rect bounds) {
            super.onBoundsChange(bounds);
            cached.set(bounds);
            build(bounds);
        }

        private void build(Rect b) {
            path.reset();
            float l = b.left;
            float r = b.right;
            float t = b.top + 1.5f * density;
            float bo = b.bottom - 1.5f * density;
            float tooth = Math.max(2.2f, 2.6f * density);
            int teeth = 4;
            float h = bo - t;
            path.moveTo(l + tooth, t);
            path.lineTo(r - tooth, t);
            for (int i = 0; i < teeth; i++) {
                float y1 = t + h * (i + 0.5f) / teeth;
                float y2 = t + h * (i + 1f) / teeth;
                path.lineTo(r, y1);
                path.lineTo(r - tooth, y2);
            }
            path.lineTo(l + tooth, bo);
            for (int i = teeth - 1; i >= 0; i--) {
                float y0 = t + h * i / teeth;
                float y1 = t + h * (i + 0.5f) / teeth;
                path.lineTo(l, y1);
                path.lineTo(l + tooth, y0);
            }
            path.close();
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (!cached.equals(b)) {
                cached.set(b);
                build(b);
            }
            canvas.save();
            canvas.rotate(-2.6f, b.exactCenterX(), b.exactCenterY());
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(TAPE);
            canvas.drawPath(path, paint);
            canvas.restore();
        }

        @Override
        public void setAlpha(int a) {
            paint.setAlpha(a);
            invalidateSelf();
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            paint.setColorFilter(colorFilter);
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
