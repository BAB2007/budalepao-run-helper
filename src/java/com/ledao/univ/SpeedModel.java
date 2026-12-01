package com.ledao.univ;

import java.util.Locale;
import java.util.Random;

/* loaded from: classes.dex */
public final class SpeedModel {
    private final double a1;
    private final double a2;
    private final double a3;
    private final double endRamp;
    public final double maxAccel;
    private final double mid;
    private final double p1;
    private final double p2;
    private final double p3;
    private double resumeFrom;
    private double resumeRamp;
    private double resumeT;
    private final double startRamp;
    private final double vEnd;
    private final double vHi;
    private final double vLo;
    private final double vStart;
    private final double w1;
    private final double w2;
    private final double w3;
    public double statMin = Double.MAX_VALUE;
    public double statMax = -1.7976931348623157E308d;
    public double statMaxAccel = 0.0d;
    public double statSumDs = 0.0d;
    public int statN = 0;
    public double statLastV = Double.NaN;

    private SpeedModel(double d, double d2, Random random, double d3, double d4, double d5, double d6) {
        this.resumeT = -1.0d;
        this.resumeRamp = 0.0d;
        this.resumeFrom = 0.0d;
        this.vLo = d;
        this.vHi = d2;
        this.mid = (d + d2) / 2.0d;
        double d7 = (d2 - d) / 2.0d;
        this.a1 = ((random.nextDouble() * 0.1d) + 0.34d) * d7;
        this.a2 = ((random.nextDouble() * 0.09d) + 0.18d) * d7;
        this.a3 = d7 * ((random.nextDouble() * 0.05d) + 0.05d);
        this.w1 = 6.283185307179586d / ((random.nextDouble() * 460.0d) + 520.0d);
        this.w2 = 6.283185307179586d / ((random.nextDouble() * 170.0d) + 190.0d);
        this.w3 = 6.283185307179586d / ((random.nextDouble() * 34.0d) + 38.0d);
        this.p1 = random.nextDouble() * 3.141592653589793d * 2.0d;
        this.p2 = random.nextDouble() * 3.141592653589793d * 2.0d;
        this.p3 = random.nextDouble() * 3.141592653589793d * 2.0d;
        this.maxAccel = (random.nextDouble() * 0.45d) + 0.55d;
        this.startRamp = d3;
        this.endRamp = d4;
        this.vStart = d5;
        this.vEnd = d6;
        this.resumeT = this.resumeT;
        this.resumeRamp = this.resumeRamp;
        this.resumeFrom = this.resumeFrom;
    }

    private double clampSoft(double d) {
        return this.mid + ((Math.tanh((d - this.mid) / ((this.vHi - this.vLo) / 2.0d)) * (this.vHi - this.vLo)) / 2.0d);
    }

    private double dshape(double d, double d2) {
        double d3 = this.a1;
        double d4 = this.w1;
        double cos = d3 * d4 * Math.cos((d4 * d) + this.p1);
        double d5 = this.a2;
        double d6 = this.w2;
        double cos2 = cos + (d5 * d6 * Math.cos((d6 * d) + this.p2));
        double d7 = this.a3;
        double d8 = this.w3;
        double cos3 = cos2 + (d7 * d8 * Math.cos((d8 * d) + this.p3));
        double raw = (raw(d) - this.mid) / ((this.vHi - this.vLo) / 2.0d);
        double cosh = cos3 * (1.0d / (Math.cosh(raw) * Math.cosh(raw)));
        double d9 = this.startRamp;
        if (d >= d9) {
            return cosh;
        }
        double ramp = ramp(d, d9);
        double d10 = this.startRamp;
        return (cosh * ramp) + ((clampSoft(raw(d)) - this.vStart) * (1.5707963267948966d / d10) * Math.sin((3.141592653589793d * d) / d10));
    }

    public static SpeedModel forPace(double d, double d2, Random random) {
        double d3 = 1000.0d / (60.0d * d2);
        return new SpeedModel(d3, 1000.0d / (d * 60.0d), random, (random.nextDouble() * 30.0d) + 35.0d, (random.nextDouble() * 8.0d) + 10.0d, (random.nextDouble() * 0.45d) + 0.4d, d3 * ((random.nextDouble() * 0.3d) + 0.45d));
    }

    private static double ramp(double d, double d2) {
        if (d <= 0.0d) {
            return 0.0d;
        }
        if (d >= d2) {
            return 1.0d;
        }
        return 0.5d - (Math.cos((d * 3.141592653589793d) / d2) * 0.5d);
    }

    private double raw(double d) {
        return this.mid + (this.a1 * Math.sin((this.w1 * d) + this.p1)) + (this.a2 * Math.sin((this.w2 * d) + this.p2)) + (this.a3 * Math.sin((this.w3 * d) + this.p3));
    }

    public static double[] selfCheck(long j, double d, double d2, double d3, double d4) {
        SpeedModel forPace = forPace(d, d2, new Random(j));
        double d5 = forPace.startRamp + 5.0d;
        double d6 = (d3 - forPace.endRamp) - 5.0d;
        double d7 = d6 <= d5 ? d5 : d6;
        double d8 = Double.NaN;
        double d9 = Double.NaN;
        double d10 = 1.0E9d;
        double d11 = -1.0E9d;
        double d12 = 0.0d;
        int i = 0;
        double d13 = 0.0d;
        double d14 = 0.0d;
        double d15 = 0.0d;
        while (d12 < d3) {
            int i2 = i;
            double d16 = d8;
            double d17 = d12;
            double limitAccel = forPace.limitAccel(forPace.nextSpeed(d12, d4, d3), d16, d4);
            boolean z = d17 >= d5 && d17 <= d7;
            if (z) {
                if (limitAccel < d10) {
                    d10 = limitAccel;
                }
                if (limitAccel > d11) {
                    d11 = limitAccel;
                }
            }
            if (!Double.isNaN(d16)) {
                double abs = Math.abs(limitAccel - d16);
                if (z) {
                    d15 += abs;
                }
                double d18 = abs / d4;
                if (d18 > d13) {
                    d13 = d18;
                }
                if (!Double.isNaN(d9)) {
                    double abs2 = Math.abs((limitAccel - (2.0d * d16)) + d9);
                    if (abs2 > d14) {
                        d14 = abs2;
                    }
                }
            }
            d8 = limitAccel;
            d9 = d16;
            d12 = d17 + d4;
            i = i2 + 1;
        }
        int i3 = i;
        return new double[]{d10, d11, d13, d14, i3 > 1 ? d15 / (i3 - 1) : 0.0d, i3};
    }

    private double shape(double d, double d2) {
        double clampSoft = clampSoft(raw(d));
        double ramp = ramp(d, this.startRamp);
        double d3 = this.vStart;
        double d4 = d3 + ((clampSoft - d3) * ramp);
        double d5 = this.resumeT;
        if (d5 > 0.0d && d >= d5) {
            double ramp2 = ramp(d - d5, this.resumeRamp);
            if (ramp2 < 1.0d) {
                double d6 = this.resumeFrom;
                d4 = ((d4 - d6) * ramp2) + d6;
            }
        }
        if (d2 > 0.0d) {
            double d7 = d2 - d;
            double d8 = this.endRamp;
            if (d7 < d8) {
                double ramp3 = ramp(d7, d8);
                double d9 = this.vEnd;
                d4 = ((d4 - d9) * ramp3) + d9;
            }
        }
        return Math.max(0.2d, Math.min(this.vHi, d4));
    }

    public double accelCap() {
        return this.maxAccel;
    }

    public double[] bounds() {
        return new double[]{this.vLo, this.vHi};
    }

    public double cruiseFromSec() {
        return this.startRamp + 5.0d;
    }

    public double endRampSec() {
        return this.endRamp;
    }

    public double limitAccel(double d, double d2, double d3) {
        if (Double.isNaN(d2) || d3 <= 0.0d) {
            return d;
        }
        double d4 = d - d2;
        double d5 = this.maxAccel * d3;
        if (d4 > d5) {
            d4 = d5;
        }
        double d6 = -d5;
        if (d4 < d6) {
            d4 = d6;
        }
        return d2 + d4;
    }

    public double nextSpeed(double d, double d2, double d3) {
        return shape(d + (d2 / 2.0d), d3);
    }

    public double peek(double d, double d2) {
        return shape(d, d2);
    }

    public double peekTemp(double d, double d2) {
        double d3 = this.resumeT;
        double d4 = this.resumeRamp;
        double d5 = this.resumeFrom;
        this.resumeT = -1.0d;
        this.resumeRamp = 0.0d;
        this.resumeFrom = 0.0d;
        double shape = shape(d, d2);
        this.resumeT = d3;
        this.resumeRamp = d4;
        this.resumeFrom = d5;
        return shape;
    }

    public void record(double d, double d2) {
        this.statN++;
        if (d < this.statMin) {
            this.statMin = d;
        }
        if (d > this.statMax) {
            this.statMax = d;
        }
        if (!Double.isNaN(this.statLastV) && d2 > 0.0d) {
            double abs = Math.abs(d - this.statLastV);
            this.statSumDs += abs;
            double d3 = abs / d2;
            if (d3 > this.statMaxAccel) {
                this.statMaxAccel = d3;
            }
        }
        this.statLastV = d;
    }

    public double resumeRampSec() {
        return this.resumeRamp;
    }

    public double startRampSec() {
        return this.startRamp;
    }

    public String stats(double d, double d2) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.US, "速度统计：%d 拍，%.2f~%.2f m/s（配速 %.1f~%.1f 分/公里）", Integer.valueOf(this.statN), Double.valueOf(this.statMin), Double.valueOf(this.statMax), Double.valueOf((1000.0d / Math.max(0.1d, this.statMax)) / 60.0d), Double.valueOf((1000.0d / Math.max(0.1d, this.statMin)) / 60.0d)));
        sb.append(String.format(Locale.US, "；相邻拍 |Δv| 均值 %.3f m/s；最大加速度 %.2f m/s²（上限 %.2f）", Double.valueOf(this.statN > 1 ? this.statSumDs / (this.statN - 1) : 0.0d), Double.valueOf(this.statMaxAccel), Double.valueOf(this.maxAccel)));
        if (d2 > 1.0d && d > 0.05d) {
            sb.append(String.format(Locale.US, "；平均配速 %.2f 分/公里", Double.valueOf((d2 / 60.0d) / d)));
        }
        return sb.toString();
    }

    public void withResume(double d, double d2) {
        if (d <= 0.0d || d2 <= 0.0d) {
            return;
        }
        this.resumeT = d;
        this.resumeRamp = d2;
        this.resumeFrom = Math.max(0.15d, this.vLo * 0.1d);
    }
}
