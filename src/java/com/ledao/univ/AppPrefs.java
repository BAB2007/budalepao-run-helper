package com.ledao.univ;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Locale;

/* loaded from: classes.dex */
public class AppPrefs {
    public static final String K_ACCENT = "th_accent";
    public static final String K_AUTO = "auto_mode";
    public static final String K_AVATAR = "marker_avatar";
    public static final String K_BG = "th_bg";
    public static final String K_BGIMG = "th_bgimg";
    public static final String K_CUSTOM = "marker_custom";
    public static final String K_DIST = "p_dist";
    public static final String K_FG = "th_fg";
    public static final String K_MARKER = "marker";
    public static final String K_MINI = "mini_win";
    public static final String K_PACE_HI = "p_pace_hi";
    public static final String K_PACE_LO = "p_pace_lo";
    public static final String K_ROUTE_EDIT = "route_edit";
    public static final String K_ROUTE_OPEN = "route_open";
    public static final String K_TERM_DONE = "term_done";
    public static final String K_TERM_GOAL = "term_goal";
    public static final String NAME = "ledao";
    public static final String[][] THEMES = {new String[]{"经典绿", "#F2F5F3", "#1F2A22", "#1B7A4B"}, new String[]{"夜间黑", "#12161A", "#E6EDF3", "#2E9E6B"}, new String[]{"暖阳橙", "#FFF7EF", "#4A3423", "#E06C1B"}, new String[]{"海洋蓝", "#F0F6FF", "#17304D", "#1565C0"}, new String[]{"樱花粉", "#FFF3F7", "#4A2433", "#D81B60"}};
    public static final String[] PACES = {"3.5", "4.0", "4.5", "5.0", "5.5", "6.0"};
    public static final String[] DISTS = {"2.0", "2.5", "3.0", "3.5", "4.0", "4.5", "5.0"};

    public static int accent(Context context) {
        return sp(context).getInt(K_ACCENT, -14976437);
    }

    public static int alpha(int i, float f) {
        return (i & 16777215) | (Math.max(0, Math.min(255, Math.round(f * 255.0f))) << 24);
    }

    public static boolean autoMode(Context context) {
        return sp(context).getBoolean(K_AUTO, true);
    }

    public static String avatar(Context context) {
        return sp(context).getString(K_AVATAR, "");
    }

    public static int bg(Context context) {
        return sp(context).getInt(K_BG, -854541);
    }

    public static String bgImage(Context context) {
        return sp(context).getString(K_BGIMG, "");
    }

    public static int blend(int i, int i2, float f) {
        float f2 = 1.0f - f;
        return ((int) (((i & 255) * f2) + ((i2 & 255) * f))) | (((int) ((((i >> 16) & 255) * f2) + (((i2 >> 16) & 255) * f))) << 16) | (-16777216) | (((int) ((((i >> 8) & 255) * f2) + (((i2 >> 8) & 255) * f))) << 8);
    }

    public static int card(int i) {
        return dark(i) ? 587202559 : -855638017;
    }

    public static String customMarker(Context context) {
        return sp(context).getString(K_CUSTOM, "");
    }

    public static boolean dark(int i) {
        return lum(i) <= 150.0d;
    }

    public static int darken(int i, float f) {
        return ((int) ((i & 255) * f)) | ((i >>> 24) << 24) | (((int) (((i >> 16) & 255) * f)) << 16) | (((int) (((i >> 8) & 255) * f)) << 8);
    }

    public static float dist(Context context) {
        return sp(context).getFloat(K_DIST, 2.5f);
    }

    public static int fg(Context context) {
        return sp(context).getInt(K_FG, -14734814);
    }

    public static String hex(int i) {
        return String.format(Locale.US, "#%08X", Integer.valueOf(i));
    }

    public static double lum(int i) {
        return (((i >> 16) & 255) * 0.299d) + (((i >> 8) & 255) * 0.587d) + ((i & 255) * 0.114d);
    }

    public static String marker(Context context) {
        return sp(context).getString(K_MARKER, "c:#1B7A4B");
    }

    public static int onColor(int i) {
        return lum(i) > 150.0d ? -14734814 : -1643021;
    }

    public static float paceHi(Context context) {
        return sp(context).getFloat(K_PACE_HI, 5.6f);
    }

    public static float paceLo(Context context) {
        return sp(context).getFloat(K_PACE_LO, 4.3f);
    }

    public static int panel(int i, boolean z) {
        return ((dark(i) ? z ? 66 : 48 : z ? 158 : 240) << 24) | 16777215;
    }

    public static int panelStrong(int i, boolean z) {
        return ((dark(i) ? z ? 112 : 80 : z ? 196 : 250) << 24) | 16777215;
    }

    public static SharedPreferences sp(Context context) {
        return context.getSharedPreferences(NAME, 0);
    }
}
