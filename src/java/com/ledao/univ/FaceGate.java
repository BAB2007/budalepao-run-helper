package com.ledao.univ;

import android.content.Context;

/**
 * 刷脸闸门。本校到底有没有注册刷脸服务，只认服务端实拉的返回值
 * （beforeRunV260 的 is_register_face / is_check_face / is_face）。
 *
 * 未注册 → {@link #off()} 为 true：整场不核验、一个刷脸包都不发，
 * 人脸相关日志也只留一次判定说明，后面全部静音。
 */
public final class FaceGate {

    private static volatile boolean off;
    private static volatile boolean noted;

    private FaceGate() {
    }

    /** 本校未注册刷脸服务（没人脸这回事） */
    public static boolean off() {
        return off;
    }

    /**
     * 每次拿到服务端规则就调一次。
     *
     * @param known      有没有实拉证据（内置兜底不算）
     * @param registered 三个值里有没有 1
     * @param ev         原始证据，写进日志
     */
    public static void apply(boolean known, boolean registered, String ev, Ledao l) {
        off = known && !registered;
        if (!off) {
            noted = false;
            return;
        }
        if (noted || l == null) {
            return;
        }
        noted = true;
        log(l, "🧑 [人脸] 服务端回 " + ev + " → 本校未注册刷脸服务：整场不核验、不发包"
                + "（report/getOssSts / OSS / Run2/faceVerify 全停，run_face_verify_id=0）；人脸日志到此为止");
    }

    /** 界面刷新时按「上次实拉的那份」定案，不用等开跑（不打日志，静音先立起来） */
    public static void sync(Context ctx) {
        SchoolRule r = SchoolRule.loadFaceEvidence(ctx);
        apply(r != null && r.faceKnown(), r != null && r.faceRegistered(), null, null);
    }

    /** 人脸日志口子：静音时一句话都不打 */
    public static void log(Ledao l, String s) {
        if (!off && l != null) {
            l.logLine(s);
        }
    }
}
