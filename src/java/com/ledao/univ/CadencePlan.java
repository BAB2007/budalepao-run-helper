package com.ledao.univ;

import java.util.Locale;
import java.util.Random;

/**
 * CadencePlan —— 按「这一条路线」自动规划步频（需求 3）
 *
 * 原版只有一个全局常数：Ledao.lastCadence 由 perStep(时长, 里程) 一次性算出，
 * 整场不变。真实跑者不是这样：起跑慢、中段稳、掉头/上坡掉一点、冲刺抬一点，
 * 步频和步幅都跟着瞬时速度走。这个类把「路线」翻译成一条步频曲线：
 *
 *   ① 逐点目标速度   v[i]（由 SketchPlan 的配速规划给出，单位 m/s）
 *   ② 步幅           stride(v) —— 与 Ledao.perStep 里那条分段线性公式同形：
 *                    v≤0.49 → 1.01 m；1.2 → 1.21；3.34 → 1.32；再往上封顶 1.55
 *   ③ 瞬时步频       spm = 60 · v / stride(v)   （步/分）
 *   ④ 每分钟汇总     每分钟步数 = 该分钟内步数之和，末分钟按比例截断
 *   ⑤ 生理抖动       每步 ±1.5% 的步幅扰动 + 每分钟 ±1.2 spm 的漂移（同一种子可复现）
 *
 * 产出直接对齐服务端那两个字段：
 *   step_info = {"interval":60,"list":[每分钟步数,…]}
 *   step_num  = 总步数
 *
 * 另外附带 {@link #accel}：按步频合成的竖向加速度采样（50 Hz），
 * 幅度随步频、落地冲击、路面抖动变化 —— 供「路线 → 传感器波形」这一段使用。
 */
public final class CadencePlan {

    /** 每分钟步数 */
    public final int[] perMin;
    /** 总步数 */
    public final int stepNum;
    /** 平均步频（步/分） */
    public final double avgSpm;
    /** 平均步幅（米） */
    public final double avgStride;
    /** 总时长（秒） */
    public final double seconds;
    /** 总里程（米） */
    public final double meters;

    private CadencePlan(int[] perMin, int stepNum, double avgSpm, double avgStride, double seconds, double meters) {
        this.perMin = perMin;
        this.stepNum = stepNum;
        this.avgSpm = avgSpm;
        this.avgStride = avgStride;
        this.seconds = seconds;
        this.meters = meters;
    }

    /** 与 Ledao.perStep 同形的步幅模型（米/步） */
    public static double stride(double v, double scale) {
        double s;
        if (v <= 0.49d) {
            s = 1.01d;
        } else if (v < 1.2d) {
            s = 1.01d + ((v - 0.49d) * 0.19d) / 0.71d;
        } else if (v < 3.34d) {
            s = 1.2d + ((v - 1.2d) * 0.12d) / 2.14d;
        } else {
            s = 1.32d;
        }
        s *= scale;
        return Math.max(1.0d, Math.min(1.55d, s));
    }

    /**
     * @param cum   逐点累计里程（米，长度 = 点数）
     * @param speed 逐点瞬时速度（m/s，同上）
     * @param seed  同一种子 → 同一条曲线（预览与实跑必须一致）
     */
    public static CadencePlan build(double[] cum, double[] speed, long seed) {
        if (cum == null || speed == null || cum.length < 2 || speed.length != cum.length) {
            return new CadencePlan(new int[]{0}, 0, 0d, 0d, 0d, 0d);
        }
        Random rnd = new Random(seed * 31 + 7);
        double scale = 0.97d + rnd.nextDouble() * 0.07d;   // 个人步幅尺度 0.97~1.04

        double total = cum[cum.length - 1];
        double t = 0d;
        int maxMin = Math.max(1, (int) Math.ceil(estSeconds(cum, speed) / 60d) + 1);
        double[] stepInMin = new double[maxMin];
        double sumStride = 0d;
        int nSeg = 0;
        int steps = 0;

        for (int i = 1; i < cum.length; i++) {
            double ds = cum[i] - cum[i - 1];
            if (ds <= 0d) {
                continue;
            }
            double v = Math.max(0.5d, (speed[i] + speed[i - 1]) / 2d);
            double st = stride(v, scale) * (1d + (rnd.nextDouble() - 0.5d) * 0.03d);
            double dt = ds / v;
            double spm = 60d * v / st;
            spm *= 1d + (rnd.nextDouble() - 0.5d) * 0.024d;      // 每分钟 ±1.2 spm
            double stepsHere = spm * dt / 60d;                   // 本段走了几步
            steps += (int) Math.round(stepsHere);
            sumStride += st;
            nSeg++;

            // 把本段的步数按秒摊到它跨过的分钟里
            double cursor = t;
            double remain = dt;
            while (remain > 1e-6) {
                int m = (int) (cursor / 60d);
                if (m >= stepInMin.length) {
                    break;
                }
                double left = (m + 1) * 60d - cursor;
                double use = Math.min(left, remain);
                stepInMin[m] += stepsHere * (use / dt);
                cursor += use;
                remain -= use;
            }
            t += dt;
        }

        int[] perMin = new int[Math.max(1, (int) Math.ceil(t / 60d))];
        for (int i = 0; i < perMin.length; i++) {
            perMin[i] = (int) Math.round(i < stepInMin.length ? stepInMin[i] : 0);
        }
        // 末分钟不足 60 秒 → 按比例缩，别让它虚高
        double tailSec = t - (perMin.length - 1) * 60d;
        if (perMin.length > 0 && tailSec > 0.5d && tailSec < 59.5d) {
            perMin[perMin.length - 1] = (int) Math.round(perMin[perMin.length - 1] * (tailSec / 60d));
        }
        int sum = 0;
        for (int v : perMin) {
            sum += v;
        }
        double avgSpm = t > 1d ? (sum / t) * 60d : 0d;
        double avgStride = nSeg > 0 ? sumStride / nSeg : 0d;
        return new CadencePlan(perMin, sum, avgSpm, avgStride, t, total);
    }

    private static double estSeconds(double[] cum, double[] speed) {
        double t = 0d;
        for (int i = 1; i < cum.length; i++) {
            double ds = cum[i] - cum[i - 1];
            if (ds > 0d) {
                t += ds / Math.max(0.5d, speed[i]);
            }
        }
        return t;
    }

    /** 服务端 step_info：{"interval":60,"list":[每分钟步数,…]} */
    public String stepInfo() {
        StringBuilder sb = new StringBuilder("{\"interval\":60,\"list\":[");
        for (int i = 0; i < perMin.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(perMin[i]);
        }
        return sb.append("]}").toString();
    }

    public String brief() {
        return String.format(Locale.US, "步频 %.1f spm · 步幅 %.2f m · %d 步 / %.0f s",
                avgSpm, avgStride, stepNum, seconds);
    }

    /**
     * 按步频合成竖向加速度采样（50 Hz）。
     *
     * 一个步态周期里竖向加速度近似「单峰 + 双谷」：落地冲击 + 腾空。
     * 这里用 sin 基波 + 二次谐波拼出来，再叠两路噪声（路面高频抖动 / 手部晃动）。
     * 归一化到 ±{@code g}，和手机加速度计量级对齐（跑步一般在 1.5~3.5 g 之间摆动）。
     *
     * @param hz    采样率，手机 SENSOR_DELAY_GAME 是 50 Hz
     * @param g     冲击幅度上限（g）
     * @return float[3][n]：x / y / z 三轴，单位 g
     */
    public float[][] accel(int hz, double g, long seed) {
        if (seconds <= 0.5d || perMin.length == 0) {
            return new float[][]{new float[0], new float[0], new float[0]};
        }
        int n = (int) (seconds * hz);
        float[][] out = new float[3][n];
        Random rnd = new Random(seed ^ 0x5DEECE66DL);
        double phase = 0d;
        double wob = 0d;
        for (int i = 0; i < n; i++) {
            double t = (double) i / hz;
            int m = Math.min(perMin.length - 1, (int) (t / 60d));
            double spm = Math.max(0.1d, perMin[m]);
            double freq = spm / 60d;                       // 每秒几步
            phase += 2d * Math.PI * freq / hz;
            if (phase > 1e6d) {
                phase -= 1e6d;
            }
            // 基波（每步一次冲击）+ 二次谐波（腾空段）
            double base = Math.sin(phase) + 0.35d * Math.sin(2d * phase + 0.7d);
            // 手部/口袋晃动：低频
            wob += 2d * Math.PI * 1.3d / hz;
            double shake = 0.12d * Math.sin(wob);
            // 路面高频抖动
            double jitter = (rnd.nextDouble() - 0.5d) * 0.10d;
            double z = (base * 0.5d + 1.0d) * g + shake + jitter;   // 重力 1 g 上叠冲击
            out[2][i] = (float) z;
            out[0][i] = (float) ((0.25d * Math.sin(phase * 0.5d)) * g + jitter);
            out[1][i] = (float) ((0.20d * Math.cos(phase * 0.5d + 1.1d)) * g + shake);
        }
        return out;
    }
}