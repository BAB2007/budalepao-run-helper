package com.ledao.univ;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * ★ v5.0.47：MBE 粗描边卡通风视觉中心 —— 配色、卡片、按钮、徽章、进度条、图标挂载、弹窗。
 *
 * 设计口径（按 2026-12-21 需求）：
 *   · 底色浅米奶白；主色青绿 + 辅助暖橙；色块平涂，无复杂渐变、无写实阴影；
 *   · 所有卡片 / 按钮 / 徽章 / 图标统一连续均匀粗黑轮廓 + 大圆角；
 *   · 小星星点缀（4 角星，纯矢量平涂）；奶茶 IP 在 MascotView；
 *   · 字体圆润无衬线（系统 sans-serif），不搞复杂特效。
 */
public final class Mbe {

    // ── MBE 调色板 ──
    public static final int INK = 0xFF2B2621;
    public static final int INK2 = 0xFF7B6E5D;
    public static final int BG = 0xFFFFF4E2;
    public static final int WHITE = 0xFFFFFFFF;
    public static final int CREAM = 0xFFFFFBF3;
    public static final int PAPER = 0xFFFFF9EE;
    public static final int TEAL = 0xFF2BB8A6;
    public static final int TEAL_DARK = 0xFF13897C;
    public static final int TEAL_SOFT = 0xFFD2F3ED;
    public static final int ORANGE = 0xFFFFA23F;
    public static final int ORANGE_DARK = 0xFFCF7419;
    public static final int ORANGE_SOFT = 0xFFFFE7C8;
    public static final int YELLOW = 0xFFFFD75E;
    public static final int YELLOW_SOFT = 0xFFFFF4C9;
    public static final int RED = 0xFFF26B5E;
    public static final int RED_DARK = 0xFFC63A30;
    public static final int RED_SOFT = 0xFFFFE2DD;
    public static final int PINK = 0xFFFFC9D2;
    public static final int PINK_SOFT = 0xFFFFE7EB;
    public static final int LILAC = 0xFFE7DEFF;
    public static final int GRAY = 0xFFF1E8D8;

    private Mbe() {
    }

    public static int alpha(int color, float a) {
        return Sketch.alpha(color, a);
    }

    public static int dp(Context c, float v) {
        return Sketch.dp(c, v);
    }

    // ───────────────────────── 背景 / 框 ─────────────────────────

    /** 普通 MBE 卡片框（白底/纸色底 + 粗黑轮廓 + 大圆角） */
    public static Drawable box(Context c, int fill, float radiusDp) {
        return Sketch.card(c, fill, INK, radiusDp < 16f ? 16f : radiusDp);
    }

    /** 带小星星点缀的 MBE 卡片框 */
    public static Drawable cardStars(Context c, int fill, float radiusDp) {
        return new CardBg(Sketch.density(c), fill, radiusDp < 16f ? 16f : radiusDp, true);
    }

    /** MBE 按钮底：纯色平涂 + 粗黑轮廓 + 一小段白色高光 */
    public static Drawable buttonBg(Context c, int fill, float radiusDp) {
        return Sketch.button(c, fill, INK, radiusDp < 12f ? 12f : radiusDp);
    }

    /** 药丸徽章底（999 圆角） */
    public static Drawable pillBg(Context c, int fill) {
        return Sketch.flat(c, fill, INK, 999f).gloss(false);
    }

    /** 奶白内容框（日志/代码/表格内嵌面板用） */
    public static Drawable inset(Context c, int fill) {
        return Sketch.flat(c, fill, INK, 16f);
    }

    // ───────────────────────── 图标 ─────────────────────────

    /** 给按钮挂一颗 MBE 图标（保留文字，图标在文字左边） */
    public static void icon(Button b, String name) {
        icon(b, name, 19f);
    }

    public static void icon(Button b, String name, float sizeDp) {
        if (b == null || name == null) {
            return;
        }
        Context c = b.getContext();
        b.setCompoundDrawablesWithIntrinsicBounds(new MbeIcon(c, name, sizeDp), null, null, null);
        b.setCompoundDrawablePadding(dp(c, 6));
        b.setGravity(Gravity.CENTER);
        int pl = b.getPaddingLeft();
        int pr = b.getPaddingRight();
        int wantL = dp(c, 10);
        int wantR = dp(c, 12);
        if (b.getText() == null || b.getText().length() == 0) {
            wantL = 0;
            wantR = 0;
        }
        b.setPadding(Math.max(pl, wantL), b.getPaddingTop(), Math.max(pr, wantR), b.getPaddingBottom());
    }

    /** 仅图标方形按钮（顶栏/工具栏用） */
    public static Button iconButton(Activity a, String name, int fill) {
        Button b = new Button(a);
        b.setAllCaps(false);
        b.setText("");
        b.setGravity(Gravity.CENTER);
        b.setPadding(0, 0, 0, 0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        try {
            b.setStateListAnimator(null);
        } catch (Throwable unused) {
        }
        b.setCompoundDrawablesWithIntrinsicBounds(new MbeIcon(a, name, 22f), null, null, null);
        b.setBackground(buttonBg(a, fill, 14f));
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(a, 44), dp(a, 44)));
        Sketch.press(b);
        return b;
    }

    // ───────────────────────── 文本 / 徽章 ─────────────────────────

    /** 小胶囊标签（进度 / 状态 / 计数） */
    public static TextView chip(Context c, String text, int fill, int textColor) {
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextSize(10.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setIncludeFontPadding(false);
        tv.setTextColor(textColor);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(Sketch.flat(c, fill, INK, 999f).gloss(false));
        tv.setPadding(dp(c, 10), dp(c, 5), dp(c, 10), dp(c, 6));
        return tv;
    }

    /** 卡片标题（带一颗小星星，纯矢量；返回 TextView） */
    public static TextView heading(Context c, String text) {
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextSize(14.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(INK);
        tv.setPadding(0, 0, 0, dp(c, 6));
        return tv;
    }

    /** 弹窗卡片容器：白底 + 粗黑轮廓 + 大圆角 */
    public static LinearLayout dialogCard(Activity a) {
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setBackground(Sketch.card(a, WHITE, INK, 22f));
        col.setPadding(dp(a, 16), dp(a, 14), dp(a, 16), dp(a, 14));
        return col;
    }

    /** 弹窗卡片里的关闭/主按钮 */
    public static Button dialogBtn(Activity a, String text, int fill, View.OnClickListener l) {
        Button b = new Button(a);
        b.setText(text);
        b.setTextSize(13.5f);
        b.setAllCaps(false);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER);
        b.setBackground(buttonBg(a, fill, 14f));
        b.setTextColor(textColorOn(fill));
        b.setMinHeight(dp(a, 42));
        b.setMinimumHeight(dp(a, 42));
        b.setPadding(dp(a, 14), dp(a, 8), dp(a, 14), dp(a, 9));
        try {
            b.setStateListAnimator(null);
        } catch (Throwable unused) {
        }
        Sketch.press(b);
        if (l != null) {
            b.setOnClickListener(l);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(a, 8);
        b.setLayoutParams(lp);
        return b;
    }

    /** 彩色填充上的文字色：亮底/彩色底用墨字（MBE 卡通感），深红用白字 */
    public static int textColorOn(int fill) {
        if (fill == RED || fill == RED_DARK) {
            return 0xFFFFFFFF;
        }
        return INK;
    }

    /** 用自定义卡片 View 弹窗（透明窗口 + 90% 宽） */
    public static AlertDialog showCardDialog(Activity a, View card) {
        if (a == null || a.isFinishing()) {
            return null;
        }
        try {
            AlertDialog dlg = new AlertDialog.Builder(a).setView(card).create();
            dlg.show();
            Window w = dlg.getWindow();
            if (w != null) {
                w.setBackgroundDrawable(new ColorDrawable(0));
                WindowManager.LayoutParams lp = w.getAttributes();
                lp.width = (int) (a.getResources().getDisplayMetrics().widthPixels * 0.90d);
                w.setAttributes(lp);
            }
            return dlg;
        } catch (Throwable unused) {
            return null;
        }
    }

    // ───────────────────────── 进度条（MBE） ─────────────────────────

    /** 学期进度条：奶白轨道 + 青绿填充 + 粗黑轮廓 */
    public static final class Progress extends View {
        private int done;
        private int goal;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rf = new RectF();
        private final Path path = new Path();

        public Progress(Context c) {
            super(c);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
        }

        public void set(int done, int goal) {
            if (this.done != done || this.goal != goal) {
                this.done = done;
                this.goal = goal;
                invalidate();
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            if (w <= 2f || h <= 2f) {
                return;
            }
            float d = getResources().getDisplayMetrics().density;
            float sw = 2.2f * d;
            float inset = sw * 0.5f + 0.5f;
            float r = (h - inset * 2f) * 0.5f;
            // 轨道
            rf.set(inset, inset, w - inset, h - inset);
            path.reset();
            path.addRoundRect(rf, r, r, Path.Direction.CW);
            p.setStyle(Paint.Style.FILL);
            p.setColor(CREAM);
            canvas.drawPath(path, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(sw);
            p.setColor(INK);
            canvas.drawPath(path, p);
            // 进度
            float frac = goal > 0 ? Math.max(0f, Math.min(1f, (float) done / (float) goal)) : 0f;
            if (frac > 0f) {
                float fillW = Math.max(h - inset * 2f, (w - inset * 2f) * frac);
                rf.set(inset, inset, Math.min(w - inset, inset + fillW), h - inset);
                path.reset();
                path.addRoundRect(rf, r, r, Path.Direction.CW);
                p.setStyle(Paint.Style.FILL);
                p.setColor(TEAL);
                canvas.drawPath(path, p);
                // 白色小高光
                if (rf.width() > h * 0.8f) {
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(Math.max(1.2f * d, h * 0.12f));
                    p.setColor(0x99FFFFFF);
                    float xx = rf.left + r * 1.05f;
                    canvas.drawLine(xx, rf.top + rf.height() * 0.30f, xx + Math.min(rf.width() * 0.18f, h * 0.9f), rf.top + rf.height() * 0.30f, p);
                }
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(sw * 0.8f);
                p.setColor(INK);
                canvas.drawPath(path, p);
            }
        }
    }

    // ───────────────────────── 带小星星的卡片框 ─────────────────────────

    private static final class CardBg extends Drawable {
        private final float density;
        private final int fillColor;
        private final float radiusPx;
        private final boolean stars;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final Path starPath = new Path();
        private final RectF work = new RectF();
        private float alphaMul = 1.0f;

        CardBg(float density, int fill, float radiusDp, boolean stars) {
            this.density = density;
            this.fillColor = fill;
            this.radiusPx = radiusDp * density;
            this.stars = stars;
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.width() <= 0 || b.height() <= 0) {
                return;
            }
            float sw = Sketch.STROKE_DP * density;
            float inset = sw * 0.5f + 0.5f;
            work.set(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset);
            float rad = Math.min(radiusPx, Math.min(work.width(), work.height()) * 0.5f);
            path.reset();
            path.addRoundRect(work, rad, rad, Path.Direction.CW);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(mul(fillColor));
            canvas.drawPath(path, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(sw);
            paint.setColor(mul(INK));
            canvas.drawPath(path, paint);
            if (stars && work.width() > dp(90f) && work.height() > dp(44f)) {
                float d = density;
                float x = work.right - 15f * d;
                float y = work.top + 15f * d;
                sparkle(canvas, x, y, 5.6f * d, ORANGE, 1.4f * d);
                sparkle(canvas, x + 11f * d, y + 9f * d, 3.4f * d, TEAL, 1.2f * d);
            }
        }

        private int mul(int color) {
            int a = (int) (((color >>> 24) & 255) * alphaMul + 0.5f);
            return (color & 0x00FFFFFF) | (a << 24);
        }

        private static float dp(float v) {
            return v;
        }

        private void sparkle(Canvas canvas, float cx, float cy, float r, int fill, float strokeW) {
            float k = r * 0.20f;
            starPath.reset();
            starPath.moveTo(cx, cy - r);
            starPath.quadTo(cx + k, cy - k, cx + r, cy);
            starPath.quadTo(cx + k, cy + k, cx, cy + r);
            starPath.quadTo(cx - k, cy + k, cx - r, cy);
            starPath.quadTo(cx - k, cy - k, cx, cy - r);
            starPath.close();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(mul(fill));
            canvas.drawPath(starPath, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(strokeW);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setColor(mul(INK));
            canvas.drawPath(starPath, paint);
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
}
