package com.ledao.univ;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.File;
import java.util.List;

/* loaded from: classes.dex */
public final class UiKit {
    private UiKit() {
    }

    public static Button btn(Activity activity, String str, String str2, float f) {
        Button button = new Button(activity);
        button.setText(str);
        button.setTextSize(f);
        button.setAllCaps(false);
        button.setGravity(17);
        button.setTag(str2);
        button.setBackgroundColor(0);
        paintBtn(button, str2);
        button.setPadding(dp(activity, 12), dp(activity, 7), dp(activity, 12), dp(activity, 8));
        button.setMinHeight(dp(activity, 38));
        button.setMinimumHeight(dp(activity, 38));
        try {
            button.setStateListAnimator(null);
        } catch (Throwable unused) {
        }
        return button;
    }

    public static LinearLayout card(Activity activity, int i, int i2) {
        LinearLayout col = col(activity);
        col.setBackground(round(i, i2, dp(activity, 20)));
        col.setPadding(dp(activity, 13), dp(activity, 11), dp(activity, 13), dp(activity, 12));
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.bottomMargin = dp(activity, 10);
        col.setLayoutParams(layoutParams);
        return col;
    }

    public static LinearLayout col(Activity activity) {
        LinearLayout linearLayout = new LinearLayout(activity);
        linearLayout.setOrientation(1);
        return linearLayout;
    }

    public static int dp(Activity activity, int i) {
        return (int) TypedValue.applyDimension(1, i, activity.getResources().getDisplayMetrics());
    }

    public static Bitmap faceThumb(File file, int i) {
        if (file != null) {
            try {
                if (file.exists() && file.length() != 0) {
                    BitmapFactory.Options options = new BitmapFactory.Options();
                    int i2 = 1;
                    options.inJustDecodeBounds = true;
                    BitmapFactory.decodeFile(file.getAbsolutePath(), options);
                    while (options.outWidth / i2 > i && options.outHeight / i2 > i) {
                        i2 *= 2;
                    }
                    BitmapFactory.Options options2 = new BitmapFactory.Options();
                    options2.inSampleSize = i2;
                    return BitmapFactory.decodeFile(file.getAbsolutePath(), options2);
                }
            } catch (Throwable unused) {
            }
        }
        return null;
    }

    public static LinearLayout kv(Activity activity, String str, String str2, int i, int i2) {
        LinearLayout row = row(activity);
        TextView label = label(activity, str, 11.5f);
        label.setTextColor(i);
        label.setMinWidth(dp(activity, 62));
        if (str2 == null) {
            str2 = "-";
        }
        TextView label2 = label(activity, str2, 11.5f);
        label2.setTextColor(i2);
        row.addView(label);
        row.addView(label2, weight());
        return row;
    }

    public static TextView label(Activity activity, String str, float f) {
        TextView textView = new TextView(activity);
        textView.setText(str);
        textView.setTextSize(f);
        return textView;
    }

    public static void margin(View view, int i, int i2, int i3, int i4) {
        ViewGroup.LayoutParams layoutParams = view.getLayoutParams();
        if (layoutParams instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams layoutParams2 = (LinearLayout.LayoutParams) layoutParams;
            layoutParams2.leftMargin = i;
            layoutParams2.topMargin = i2;
            layoutParams2.rightMargin = i3;
            layoutParams2.bottomMargin = i4;
        }
    }

    public static void paintBtn(Button button, String str) {
        if (button == null || str == null) {
            return;
        }
        button.setTag(str);
        try {
            int parseColor = Color.parseColor(str);
            GradientDrawable gradientDrawable = new GradientDrawable();
            gradientDrawable.setShape(0);
            gradientDrawable.setColor(parseColor);
            gradientDrawable.setCornerRadius(dp((Activity) button.getContext(), 24));
            button.setBackground(gradientDrawable);
            button.setTextColor(Q.on(parseColor));
        } catch (Throwable unused) {
        }
    }

    public static GradientDrawable round(int i, int i2, int i3) {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(i);
        gradientDrawable.setCornerRadius(i3);
        if (i2 != 0) {
            gradientDrawable.setStroke(1, i2);
        }
        return gradientDrawable;
    }

    public static Bitmap routeThumb(List<double[]> list, int i, int i2, int i3, int i4) {
        List<double[]> list2 = list;
        int i5 = i;
        try {
            Bitmap createBitmap = Bitmap.createBitmap(i5, i2, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(createBitmap);
            canvas.drawColor(i4);
            if (list2 != null && list2.size() >= 2) {
                double d = -1.0E9d;
                double d2 = 1.0E9d;
                double d3 = 1.0E9d;
                double d4 = -1.0E9d;
                for (double[] dArr : list2) {
                    d2 = Math.min(d2, dArr[0]);
                    d = Math.max(d, dArr[0]);
                    d3 = Math.min(d3, dArr[1]);
                    d4 = Math.max(d4, dArr[1]);
                    createBitmap = createBitmap;
                    canvas = canvas;
                }
                Bitmap bitmap = createBitmap;
                Canvas canvas2 = canvas;
                double max = Math.max(1.0E-9d, d - d2);
                double max2 = Math.max(1.0E-9d, d4 - d3);
                Paint paint = new Paint(1);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1.5f, i5 / 60.0f));
                paint.setColor(i3);
                paint.setStrokeJoin(Paint.Join.ROUND);
                Path path = new Path();
                int i6 = 0;
                while (i6 < list2.size()) {
                    double[] dArr2 = list2.get(i6);
                    double d5 = max;
                    double d6 = i5;
                    float f = (float) ((((dArr2[1] - d3) / max2) * 0.88d * d6) + (d6 * 0.06d));
                    double d7 = i2;
                    float f2 = (float) ((((d - dArr2[0]) / d5) * 0.88d * d7) + (0.06d * d7));
                    if (i6 == 0) {
                        path.moveTo(f, f2);
                    } else {
                        path.lineTo(f, f2);
                    }
                    i6++;
                    list2 = list;
                    i5 = i;
                    max = d5;
                }
                canvas2.drawPath(path, paint);
                return bitmap;
            }
            return createBitmap;
        } catch (Throwable unused) {
            return null;
        }
    }

    public static LinearLayout row(Activity activity) {
        LinearLayout linearLayout = new LinearLayout(activity);
        linearLayout.setOrientation(0);
        linearLayout.setGravity(16);
        return linearLayout;
    }

    public static LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, -2, 1.0f);
    }

    public static LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(-2, -2);
    }
}
