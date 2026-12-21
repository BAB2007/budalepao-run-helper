package com.ledao.univ;

import android.content.Context;

/**
 * v5.0.35：只保存 Application Context。
 * 原 TokenLease.appContext() 的调用点（读本体版本 / 检测多开路径 / 取 MAC / 震动 / 支付宝人脸）改到这里；
 * TokenLease 连同「令牌保活 / 自动锁死」整套已删除。
 */
public final class AppCtx {
    private static volatile Context app;

    private AppCtx() {
    }

    public static void init(Context c) {
        if (c != null) {
            app = c.getApplicationContext();
        }
    }

    public static Context get() {
        return app;
    }
}
