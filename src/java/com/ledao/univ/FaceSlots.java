package com.ledao.univ;

import android.content.Context;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * FaceSlots —— 「这一场要刷几次脸、每次叫什么、照片存哪个文件」全部按服务端现算。
 *
 * 唯一依据是 beforeRunV260 / Rule 回包里的 run_face_verify_config：
 *   start_status=1            → 跑前 1 次
 *   middle_status=1           → 跑中 middle_num 次，基准里程 middle_distance
 *   stop_status=1             → 跑后 1 次
 * 本地不写死任何次数；学校把 middle_num 改成 2，这里就自动多出「跑中·第2次」的框。
 *
 * 文件命名保持和引擎（Ledao / 原版 v1.0.65）一致：
 *   跑前 → face_pre.jpg    跑中第1次 → face_mid.jpg
 *   跑中第k次 → face_midk.jpg   跑后 → face_post.jpg
 * 这样存进去就是引擎真正会上传的那两张，不需要二次搬运。
 */
public final class FaceSlots {

    public static final String PRE = "pre";
    public static final String POST = "post";

    /** 一个框 = 一次刷脸 */
    public static final class Slot {
        public final String key;    // pre / mid1 / mid2 / post
        public final String name;   // 跑前 / 跑中·第1次 / 跑后
        public final String hint;   // 时机说明（用户看的）
        /** 本版引擎真的会发这一次吗（v5.0.28 起全部槽位都会发） */
        public final boolean engine;

        Slot(String key, String name, String hint, boolean engine) {
            this.key = key;
            this.name = name;
            this.hint = hint;
            this.engine = engine;
        }
    }

    private FaceSlots() {
    }

    /** 槽位 → 文件名（跟 Ledao.FACE_PRE_NAME / FACE_MID_NAME 同名同目录） */
    public static String fileName(String key) {
        if (key == null || key.length() == 0) {
            return "face_x.jpg";
        }
        if (PRE.equals(key)) {
            return Ledao.FACE_PRE_NAME;
        }
        if ("mid1".equals(key)) {
            return Ledao.FACE_MID_NAME;
        }
        if (POST.equals(key)) {
            return "face_post.jpg";
        }
        return "face_" + key + ".jpg";
    }

    public static File file(Context c, String key) {
        return new File(c.getFilesDir(), fileName(key));
    }

    public static boolean has(Context c, String key) {
        File f = file(c, key);
        return f.isFile() && f.length() > 0;
    }

    public static long kb(Context c, String key) {
        File f = file(c, key);
        return f.isFile() ? Math.max(1L, f.length() / 1024L) : 0L;
    }

    /**
     * 按服务端配置规划这一场的全部框。
     * 没拿到实拉规则 / 本校未注册 / 三个开关全 0 → 返回空表（页面据此显示「不用刷脸」）。
     */
    public static List<Slot> plan(SchoolRule r) {
        ArrayList<Slot> out = new ArrayList<Slot>();
        if (r == null || !r.faceKnown() || !r.faceRegistered()) {
            return out;
        }
        /* ★ v5.0.29：face_verify_type=2 走支付宝小程序核验，不用本地照片槽 */
        if (r.faceAlipay()) {
            return out;
        }
        if (r.faceStart) {
            out.add(new Slot(PRE, "跑前", "起跑那一下核验（点「开始跑步」就验）", true));
        }
        if (r.faceMiddle) {
            int n = Math.max(1, r.middleNum);
            for (int k = 1; k <= n; k++) {
                StringBuilder hint = new StringBuilder();
                if (n == 1) {
                    hint.append("跑到 ≥").append(r.middleDistance > 0 ? r.middleDistance : 500).append(" m 后随机点核验（type=2）");
                } else {
                    hint.append("全程第 ").append(k).append("/").append(n).append(" 次途中核验（type=2，规则区间内现抽点位）");
                    if (k == 1) hint.append("，下界 ≥").append(r.middleDistance > 0 ? r.middleDistance : 500).append(" m");
                }
                if (r.timeoutSec > 0) {
                    hint.append("，超时 ").append(r.timeoutSec).append(" s");
                }
                if (r.vibrationNum > 0 && r.vibrationInterval > 0) {
                    hint.append("，服务端要求每 ").append(r.vibrationInterval).append(" s 震 ").append(r.vibrationNum).append(" 下（助手静默，不震）");
                }
                out.add(new Slot("mid" + k, "跑中·第" + k + "次", hint.toString(), true));
            }
        }
        if (r.faceStop) {
            out.add(new Slot(POST, "跑后", "结束跑步那一下核验（type=1，带链上上一枚 run_face_verify_id）", true));
        }
        return out;
    }

    /** 引擎这一场真正会发的次数（v5.0.28 起：跑前 + 跑中×N + 跑后全部会发） */
    public static int engineCount(List<Slot> slots) {
        int n = 0;
        for (int i = 0; slots != null && i < slots.size(); i++) {
            if (slots.get(i).engine) {
                n++;
            }
        }
        return n;
    }

    public static int haveCount(Context c, List<Slot> slots) {
        int n = 0;
        for (int i = 0; slots != null && i < slots.size(); i++) {
            if (has(c, slots.get(i).key)) {
                n++;
            }
        }
        return n;
    }

    /** 「①②③…」序号 */
    public static String mark(int i) {
        String s = "①②③④⑤⑥⑦⑧⑨⑩⑪⑫";
        return i >= 0 && i < s.length() ? s.substring(i, i + 1) : "(" + (i + 1) + ")";
    }
}
