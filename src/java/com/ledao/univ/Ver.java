package com.ledao.univ;

import android.content.Context;

/**
 * 版本号的唯一出处 = AndroidManifest.xml 的 versionName
 * （build_apk.py 里 manifest_info() 也是从那儿读的，别在界面里再写死一份 ——
 *  以前 strings.xml 里写死 app_version="v5.0.0"，发新版忘了改，界面就一直报旧版本号）。
 */
public final class Ver {
    private Ver() {
    }

    public static String name(Context context) {
        try {
            return "v" + context.getPackageManager()
                    .getPackageInfo(context.getPackageName(), 0).versionName;
        } catch (Throwable unused) {
            return "v?";
        }
    }
}
