package com.ledao.univ;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/* loaded from: classes.dex */
public final class AppLog {
    private static final int MAX_CHARS = 400000;
    private static final String[] SCRUB = {"助手", "随机", "平移", "步长", "系数", "误差", "漂移", "高斯", "路网", "游走", "种子", "冻结", "冻住", "补回", "虚拟", "仿真", "模拟", "伪造", "风控", "抓包", "身份", "打码", "掩码", "兜底", "自检", "重绘", "截图", "目标", "配速", "lpi", "umid", "logpoints", "log_data"};
    private static final StringBuilder BUF = new StringBuilder(32768);
    private static String uid = "-";
    private static String school = "-";

    private AppLog() {
    }

    public static synchronized void add(String str) {
        synchronized (AppLog.class) {
            if (str == null) {
                return;
            }
            String format = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
            int i = 0;
            while (i <= str.length()) {
                int indexOf = str.indexOf(10, i);
                String trim = (indexOf < 0 ? str.substring(i) : str.substring(i, indexOf)).replace("\r", "").trim();
                if (trim.length() > 0 && !scrubbed(trim)) {
                    StringBuilder sb = BUF;
                    sb.append(format);
                    sb.append("| uid | ");
                    sb.append(uid);
                    sb.append('|');
                    sb.append(school);
                    sb.append('|');
                    sb.append(trim);
                    sb.append("\r\n");
                }
                if (indexOf < 0) {
                    break;
                } else {
                    i = indexOf + 1;
                }
            }
            StringBuilder sb2 = BUF;
            if (sb2.length() > MAX_CHARS) {
                sb2.delete(0, sb2.length() - MAX_CHARS);
            }
        }
    }

    public static synchronized void bind(String str, String str2) {
        synchronized (AppLog.class) {
            if (str != null) {
                try {
                    if (str.trim().length() > 0) {
                        uid = mask(str.trim());
                    }
                } catch (Throwable th) {
                    throw th;
                }
            }
            if (str2 != null && str2.trim().length() > 0) {
                school = str2.trim();
            }
        }
    }

    public static synchronized byte[] bytes() {
        byte[] bytes;
        synchronized (AppLog.class) {
            try {
                bytes = BUF.toString().getBytes("UTF-8");
            } catch (Throwable unused) {
                return new byte[0];
            }
        }
        return bytes;
    }

    public static synchronized void clear() {
        synchronized (AppLog.class) {
            BUF.setLength(0);
        }
    }

    public static synchronized int lines() {
        int i;
        synchronized (AppLog.class) {
            int i2 = 0;
            i = 0;
            while (true) {
                StringBuilder sb = BUF;
                if (i2 < sb.length()) {
                    if (sb.charAt(i2) == '\n') {
                        i++;
                    }
                    i2++;
                } else {
                    break;
                }
            }
        }
        return i;
    }

    public static String mask(String str) {
        if (str == null || str.length() == 0) {
            return "-";
        }
        if (str.length() <= 5) {
            return "***";
        }
        return str.substring(0, 3) + "****" + str.substring(str.length() - 2);
    }

    static boolean scrubbed(String str) {
        if (str == null) {
            return true;
        }
        String lowerCase = str.toLowerCase(Locale.US);
        int i = 0;
        while (true) {
            String[] strArr = SCRUB;
            if (i >= strArr.length) {
                return false;
            }
            if (lowerCase.contains(strArr[i])) {
                return true;
            }
            i++;
        }
    }

    public static synchronized String text() {
        String sb;
        synchronized (AppLog.class) {
            sb = BUF.toString();
        }
        return sb;
    }
}
