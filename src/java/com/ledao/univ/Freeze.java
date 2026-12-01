package com.ledao.univ;

import java.util.Locale;

/* loaded from: classes.dex */
public final class Freeze {
    public static final long MIN_MS = 2000;
    private long ms = 0;
    private int times = 0;
    private long maxMs = 0;
    private int logged = 0;

    public static double catchUpM(double d, long j, double d2) {
        if (j <= 0 || d2 <= 0.0d) {
            return 0.0d;
        }
        return Math.min((j / 1000.0d) * Math.max(0.2d, d), d2);
    }

    public static long overshoot(long j, long j2) {
        return j - j2;
    }

    public String add(long j) {
        if (j < MIN_MS) {
            return null;
        }
        this.ms += j;
        int i = this.times + 1;
        this.times = i;
        if (j > this.maxMs) {
            this.maxMs = j;
        }
        this.logged++;
        if (i <= 3 || i % 50 == 0) {
            return String.format(Locale.US, "      ⚠ 系统把助手冻住了 %.1f 秒（第 %d 次）—— 这段时间照常算用时，人还在跑就把路程补回来（轨迹上会留一段没有采样点的直线缺口）；想让后台不被冻，到首页把「📌 迷你小窗」开上（切走时右上角挂个小窗）", Double.valueOf(j / 1000.0d), Integer.valueOf(this.times));
        }
        return null;
    }

    public boolean frozen() {
        return this.times > 0;
    }

    public int frozenSec() {
        return (int) (this.ms / 1000);
    }

    public long maxMs() {
        return this.maxMs;
    }

    public long ms() {
        return this.ms;
    }

    public String summary() {
        if (this.times == 0) {
            return null;
        }
        return String.format(Locale.US, "      ★ 本场被系统冻了 %d 次、共 %.1f 秒（最长一次 %.1f 秒）—— 那几段人还在跑：用时如实计入、路程按当时速度补回，轨迹上对应几处没有采样点的缺口（真机 GPS 断档同形状）。冻住 = 这台机器没放开助手的后台：先把「📌 迷你小窗」开上（多数机器有可见窗口就不冻了），还不行就在那个向导里点第 ④ 个按钮，把系统那层自启动全打开", Integer.valueOf(this.times), Double.valueOf(this.ms / 1000.0d), Double.valueOf(this.maxMs / 1000.0d));
    }

    public int times() {
        return this.times;
    }
}
