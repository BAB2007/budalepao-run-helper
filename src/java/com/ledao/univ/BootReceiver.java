package com.ledao.univ;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/** 开机 / 覆盖安装后重新登记 JobScheduler + 闹钟，并把保活服务拉起来 */
public class BootReceiver extends BroadcastReceiver {
    private static final String TAG = "LedaoTester";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null) return;
        try {
            TokenLease.init(context);
            LeaseKeeper.schedule(context);
            LeaseKeeper.start(context);
        } catch (Throwable th) {
            Log.e(TAG, "[保活] 开机广播处理失败：" + String.valueOf(th));
        }
        String action = intent != null ? String.valueOf(intent.getAction()) : "";
        Log.i(TAG, "[保活] 收到 " + action + " —— 已重新登记 JobScheduler 并拉起保活服务");
    }
}
