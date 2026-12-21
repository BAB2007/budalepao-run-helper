package com.ledao.univ;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.File;

/* loaded from: classes.dex */
public final class Q {
    /* ★ v5.0.47：改良 MBE 粗描边卡通风配色（浅米奶白底 + 青绿主色 + 暖橙辅助） */
    public static final int BG = Mbe.BG;
    public static final int CORAL = Mbe.ORANGE;
    public static final int DANGER = Mbe.RED;
    public static final int GRAPE = Mbe.LILAC;
    public static final int GRAY = Mbe.GRAY;
    public static final int INK = Mbe.INK;
    public static final int INK2 = Mbe.INK2;
    public static final int LEMON = Mbe.YELLOW;
    public static final int MINT = Mbe.TEAL;
    public static final int PANEL = Mbe.WHITE;
    public static final int PANEL2 = Mbe.PAPER;
    public static final int PINK = Mbe.PINK;
    public static final int R_CARD = 20;
    public static final int R_PILL = 24;
    public static final int R_TAG = 10;
    public static final int SKY = Mbe.TEAL_SOFT;
    public static final int STROKE = Mbe.INK;

    private Q() {
    }

    public static int alpha(int i, float f) {
        return (i & 16777215) | (((int) (f * 255.0f)) << 24);
    }

    public static ImageView avatar(Activity activity, File file, int i) {
        ImageView imageView = new ImageView(activity);
        int dp = dp(activity, i);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(dp, dp);
        layoutParams.rightMargin = dp(activity, 9);
        imageView.setLayoutParams(layoutParams);
        Bitmap faceThumb = UiKit.faceThumb(file, dp);
        if (faceThumb != null) {
            imageView.setImageBitmap(faceThumb);
            imageView.setBackground(Mbe.box(activity, Mbe.PAPER, 16f));
            imageView.setPadding(dp(activity, 3), dp(activity, 3), dp(activity, 3), dp(activity, 3));
            return imageView;
        }
        imageView.setBackground(roundRect(activity, PANEL2, STROKE, 16));
        imageView.setImageDrawable(null);
        return imageView;
    }

    public static Button btn(Activity activity, String str, int i) {
        return btn(activity, str, i, 12.5f);
    }

    public static Button btn(Activity activity, String str, int i, float f) {
        Button button = new Button(activity);
        button.setText(str);
        button.setTextSize(f);
        button.setAllCaps(false);
        button.setGravity(17);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setTag(Integer.valueOf(i));
        button.setBackground(pillBg(activity, i));
        button.setTextColor(cleanFg(i));
        button.setPadding(dp(activity, 12), dp(activity, 7), dp(activity, 12), dp(activity, 8));
        button.setMinHeight(dp(activity, 40));
        button.setMinimumHeight(dp(activity, 40));
        try {
            button.setStateListAnimator(null);
        } catch (Throwable unused) {
        }
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
        layoutParams.rightMargin = dp(activity, 7);
        layoutParams.bottomMargin = dp(activity, 3);
        button.setLayoutParams(layoutParams);
        Sketch.font(button);
        Sketch.press(button);
        return button;
    }

    public static LinearLayout card(Activity activity) {
        LinearLayout col = UiKit.col(activity);
        col.setBackground(Mbe.box(activity, Mbe.WHITE, 20f));
        col.setPadding(dp(activity, 14), dp(activity, 12), dp(activity, 14), dp(activity, 13));
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.bottomMargin = dp(activity, 10);
        col.setLayoutParams(layoutParams);
        return col;
    }

    public static View divider(Activity activity) {
        View view = new View(activity);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, Math.max(1, dp(activity, 1)));
        layoutParams.topMargin = dp(activity, 7);
        layoutParams.bottomMargin = dp(activity, 7);
        view.setLayoutParams(layoutParams);
        view.setBackgroundColor(Sketch.alpha(Sketch.INK, 0.16f));
        return view;
    }

    public static int dp(Activity activity, int i) {
        return (int) TypedValue.applyDimension(1, i, activity.getResources().getDisplayMetrics());
    }

    public static void gap(View view, int i) {
        ViewGroup.LayoutParams layoutParams = view.getLayoutParams();
        if (layoutParams instanceof LinearLayout.LayoutParams) {
            ((LinearLayout.LayoutParams) layoutParams).topMargin = i;
        }
    }

    public static LinearLayout kv(Activity activity, String str, String str2) {
        return kv(activity, str, str2, INK);
    }

    public static LinearLayout kv(Activity activity, String str, String str2, int i) {
        LinearLayout row = UiKit.row(activity);
        TextView label = UiKit.label(activity, str, 12.0f);
        label.setTextColor(INK2);
        label.setMinWidth(dp(activity, 68));
        if (str2 == null) {
            str2 = "—";
        }
        TextView label2 = UiKit.label(activity, str2, 12.0f);
        label2.setTextColor(i);
        label2.setTypeface(Typeface.DEFAULT_BOLD);
        row.addView(label);
        row.addView(label2, UiKit.weight());
        row.setPadding(0, dp(activity, 3), 0, dp(activity, 3));
        return row;
    }

    public static int mix(int i, int i2, float f) {
        return ((int) (Color.blue(i) + ((Color.blue(i2) - Color.blue(i)) * f))) | (((int) (Color.red(i) + ((Color.red(i2) - Color.red(i)) * f))) << 16) | (-16777216) | (((int) (Color.green(i) + ((Color.green(i2) - Color.green(i)) * f))) << 8);
    }

    public static int on(int i) {
        if ((Color.red(i) * 0.299d) + (Color.green(i) * 0.587d) + (Color.blue(i) * 0.114d) > 165.0d) {
            return INK;
        }
        return -1;
    }

    /**
     * ★ v5.0.47：MBE 语义色 —— 青绿主操作 / 暖橙辅助 / 浅青与奶白次操作 / 红危险。
     * 不管调用方传的是哪颗旧色，都统一收口成这套平涂色块。
     */
    public static int cleanFill(int i) {
        if (i == MINT) return Mbe.TEAL;
        if (i == CORAL) return Mbe.ORANGE;
        if (i == DANGER) return Mbe.RED;
        if (i == LEMON) return Mbe.YELLOW;
        if (i == GRAPE) return Mbe.LILAC;
        if (i == PINK) return Mbe.PINK;
        if (i == GRAY) return Mbe.GRAY;
        if (i == SKY) return Mbe.TEAL_SOFT;
        return Mbe.WHITE;
    }

    public static int cleanStroke(int i) {
        return INK;
    }

    public static int cleanFg(int i) {
        return Mbe.textColorOn(cleanFill(i));
    }

    public static Drawable pillBg(Activity activity, int i) {
        return Mbe.buttonBg(activity, cleanFill(i), 15f);
    }

    /** MBE 圆角框：有描边就描粗黑线，没描边就是平涂色块 */
    public static Drawable roundRect(Activity activity, int i, int i2, int i3) {
        return Sketch.flat(activity, i, i2 == 0 ? 0 : INK, i3 < 12 ? 12f : i3);
    }

    public static LinearLayout row(Activity activity, View... viewArr) {
        LinearLayout row = UiKit.row(activity);
        for (View view : viewArr) {
            row.addView(view);
        }
        return row;
    }

    public static LinearLayout soft(Activity activity) {
        LinearLayout col = UiKit.col(activity);
        col.setBackground(Sketch.flat(activity, Mbe.CREAM, INK, 16f));
        col.setPadding(dp(activity, 11), dp(activity, 9), dp(activity, 11), dp(activity, 10));
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.bottomMargin = dp(activity, 7);
        col.setLayoutParams(layoutParams);
        return col;
    }

    public static LinearLayout stat(Activity activity, String str, String str2, int i) {
        LinearLayout col = UiKit.col(activity);
        col.setGravity(17);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1.0f));
        TextView label = UiKit.label(activity, str, 19.0f);
        label.setTextColor(i);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setGravity(17);
        TextView label2 = UiKit.label(activity, str2, 10.5f);
        label2.setTextColor(INK2);
        label2.setGravity(17);
        col.addView(label);
        col.addView(label2);
        return col;
    }

    public static void style(Activity activity, AlertDialog alertDialog) {
        if (activity == null || alertDialog == null) {
            return;
        }
        try {
            Window window = alertDialog.getWindow();
            if (window == null) {
                return;
            }
            window.setBackgroundDrawable(Sketch.card(activity, Mbe.WHITE, Mbe.INK, 22f));
            View decorView = window.getDecorView();
            int dp = dp(activity, 10);
            decorView.setPadding(dp, dp, dp, dp);
            Sketch.applyFonts(decorView);
        } catch (Throwable unused) {
        }
    }

    public static TextView sub(Activity activity, String str) {
        TextView label = UiKit.label(activity, str, 11.5f);
        label.setTextColor(INK2);
        label.setPadding(0, dp(activity, 2), 0, dp(activity, 3));
        return label;
    }

    public static TextView tag(Activity activity, String str, int i) {
        int fill;
        int fg;
        if (i == MINT) {
            fill = Mbe.TEAL_SOFT;
            fg = Mbe.TEAL_DARK;
        } else if (i == DANGER) {
            fill = Mbe.RED_SOFT;
            fg = Mbe.RED_DARK;
        } else if (i == CORAL) {
            fill = Mbe.ORANGE_SOFT;
            fg = Mbe.ORANGE_DARK;
        } else if (i == LEMON) {
            fill = Mbe.YELLOW_SOFT;
            fg = Mbe.INK;
        } else if (i == SKY) {
            fill = Mbe.TEAL_SOFT;
            fg = Mbe.TEAL_DARK;
        } else if (i == GRAY) {
            fill = Mbe.GRAY;
            fg = Mbe.INK;
        } else {
            fill = Mbe.PINK_SOFT;
            fg = Mbe.INK;
        }
        TextView label = UiKit.label(activity, str, 10.5f);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setTextColor(fg);
        label.setBackground(Sketch.flat(activity, fill, Sketch.INK, 999f));
        label.setPadding(dp(activity, 8), dp(activity, 3), dp(activity, 8), dp(activity, 4));
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
        layoutParams.rightMargin = dp(activity, 6);
        layoutParams.topMargin = dp(activity, 2);
        label.setLayoutParams(layoutParams);
        return label;
    }

    public static TextView text(Activity activity, String str, float f) {
        TextView label = UiKit.label(activity, str, f);
        label.setTextColor(INK);
        return label;
    }

    public static TextView title(Activity activity, String str) {
        TextView label = UiKit.label(activity, str, 14.5f);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setTextColor(INK);
        label.setPadding(0, 0, 0, dp(activity, 7));
        return label;
    }
}
