package com.ledao.univ;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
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
    public static final int BG = -2063;
    public static final int CORAL = -30117;
    public static final int DANGER = -1086356;
    public static final int GRAPE = -5335056;
    public static final int GRAY = -1187368;
    public static final int INK = -11912397;
    public static final int INK2 = -6255231;
    public static final int LEMON = -14003;
    public static final int MINT = -11023974;
    public static final int PANEL = -1;
    public static final int PANEL2 = -3610;
    public static final int PINK = -25164;
    public static final int R_CARD = 20;
    public static final int R_PILL = 24;
    public static final int R_TAG = 10;
    public static final int SKY = -10244368;
    public static final int STROKE = -793641;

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
        button.setTag(Integer.valueOf(i));
        button.setBackground(pillBg(activity, i));
        button.setTextColor(on(i));
        button.setPadding(dp(activity, 14), dp(activity, 7), dp(activity, 14), dp(activity, 8));
        button.setMinHeight(dp(activity, 38));
        button.setMinimumHeight(dp(activity, 38));
        button.setStateListAnimator(null);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
        layoutParams.rightMargin = dp(activity, 7);
        layoutParams.bottomMargin = dp(activity, 3);
        button.setLayoutParams(layoutParams);
        return button;
    }

    public static LinearLayout card(Activity activity) {
        LinearLayout col = UiKit.col(activity);
        col.setBackground(roundRect(activity, -1, STROKE, 20));
        col.setPadding(dp(activity, 13), dp(activity, 11), dp(activity, 13), dp(activity, 12));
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
        view.setBackgroundColor(STROKE);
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
        row.addView(label);
        row.addView(label2, UiKit.weight());
        row.setPadding(0, dp(activity, 2), 0, dp(activity, 2));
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

    public static GradientDrawable pillBg(Activity activity, int i) {
        return roundRect(activity, i, 0, 24);
    }

    public static GradientDrawable roundRect(Activity activity, int i, int i2, int i3) {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setShape(0);
        gradientDrawable.setColor(i);
        gradientDrawable.setCornerRadius(dp(activity, i3));
        if (i2 != 0) {
            gradientDrawable.setStroke(dp(activity, 2), i2);
        }
        return gradientDrawable;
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
        col.setBackground(roundRect(activity, PANEL2, 0, 14));
        col.setPadding(dp(activity, 10), dp(activity, 8), dp(activity, 10), dp(activity, 9));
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
            window.setBackgroundDrawable(roundRect(activity, -1, STROKE, 20));
            View decorView = window.getDecorView();
            int dp = dp(activity, 8);
            decorView.setPadding(dp, dp, dp, dp);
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
        TextView label = UiKit.label(activity, str, 10.5f);
        label.setTextColor(on(i));
        label.setBackground(roundRect(activity, i, 0, 10));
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
        label.setTextColor(INK);
        label.setPadding(0, 0, 0, dp(activity, 7));
        return label;
    }
}
