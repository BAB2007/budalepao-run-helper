package com.ledao.univ;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;

/**
 * ★ v5.0.22：全量日志落盘 —— 一行都不丢。
 *
 * 为什么要有这个类：
 *   界面那块日志框是有上限的（{@code MainActivity.logLine} 里超过 20 万字就从头上裁掉一半），
 *   那一份**只是最近的显示缓冲**，不是完整日志。以前「📋 复制日志」复制就是这份缓冲，
 *   所以复制出来的东西永远像「中间少了一截」—— 早的那段（往往正是本场开跑那几行）已经没了。
 *
 * 现在的分工：
 *   · 界面上那块 → 最近的 20 万字，裁过头时在顶上明写一句「上面已经滚走 N 行」
 *   · 复制 / 导出   → 读这个类写的盘上文件，当前 {@value #MAX_BYTES} 字节 + 上一份，一行不少
 *
 * 落盘策略：每写一行就 flush（跟 {@link RunLog} 一个脾气，进程被杀也不丢最后一行）；
 *   到 3 MB 就改名成 log_full.1.log，新的从头写 —— 加锁、原子（tmp 不涉及，rename 是原子的）。
 */
public final class LogStore {
    public static final String NAME = "log_full.log";
    public static final String PREV = "log_full.1.log";
    public static final long MAX_BYTES = 3145728L;

    private static File dirRef;
    private static FileOutputStream out;
    private static long written;
    /** 更老的那一份被滚掉时丢掉的字节数（只影响「最老的那一段」，不影响最近两圈） */
    private static long lostBytes;
    private static String lastErr = "";

    private LogStore() {
    }

    /** 启动时调一次；后面每行 {@link #append} 都会自己保证文件是开着的 */
    public static synchronized void ensure(File file) {
        if (file == null) {
            return;
        }
        dirRef = file;
        if (out == null) {
            open(file, true);
        }
    }

    private static void open(File file, boolean append) {
        try {
            File file2 = new File(file, NAME);
            out = new FileOutputStream(file2, append);
            written = append ? file2.length() : 0L;
            lastErr = "";
        } catch (Throwable th) {
            out = null;
            lastErr = String.valueOf(th);
        }
    }

    public static synchronized void append(String str) {
        if (str == null) {
            return;
        }
        if (out == null) {
            if (dirRef == null) {
                return;
            }
            open(dirRef, true);
            if (out == null) {
                return;
            }
        }
        try {
            if (written > MAX_BYTES) {
                rotate();
                if (out == null) {
                    return;
                }
            }
            byte[] bytes = (str + "\n").getBytes("UTF-8");
            out.write(bytes);
            out.flush();
            written += bytes.length;
        } catch (Throwable th) {
            lastErr = String.valueOf(th);
            try {
                if (out != null) {
                    out.close();
                }
            } catch (Throwable unused) {
            }
            out = null;
        }
    }

    private static void rotate() {
        try {
            if (out != null) {
                out.close();
            }
        } catch (Throwable unused) {
        }
        out = null;
        if (dirRef == null) {
            return;
        }
        File file = new File(dirRef, PREV);
        if (file.exists()) {
            lostBytes += file.length();
        }
        file.delete();
        new File(dirRef, NAME).renameTo(file);
        open(dirRef, false);
        if (out != null) {
            try {
                byte[] bytes = "——— 上面那份已经到 3 MB，滚到了 log_full.1.log（这里开始是新的一段）———\n".getBytes("UTF-8");
                out.write(bytes);
                out.flush();
                written += bytes.length;
            } catch (Throwable unused2) {
            }
        }
    }

    /** 清空（首页「🧹 清空日志」和自检会用） */
    public static synchronized void reset(File file) {
        try {
            if (out != null) {
                out.close();
            }
        } catch (Throwable unused) {
        }
        out = null;
        written = 0L;
        lostBytes = 0L;
        if (file != null) {
            dirRef = file;
            new File(file, NAME).delete();
            new File(file, PREV).delete();
            open(file, false);
        }
    }

    /** 盘上那一份的完整内容：先上一份、再当前这份，最多读 2×3 MB */
    public static String readAll(File file) {
        if (file == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(8192);
        long j = (MAX_BYTES * 2) + 65536;
        long read = read(new File(file, PREV), sb, j);
        read(new File(file, NAME), sb, j - read);
        return sb.toString();
    }

    private static long read(File file, StringBuilder sb, long j) {
        if (file == null || j <= 0 || !file.exists() || file.length() == 0) {
            return 0L;
        }
        long j2 = 0;
        try {
            FileInputStream fileInputStream = new FileInputStream(file);
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream(16384);
            byte[] bArr = new byte[16384];
            while (true) {
                int read = fileInputStream.read(bArr);
                if (read <= 0) {
                    break;
                }
                long j3 = j - j2;
                if (j3 <= 0) {
                    break;
                }
                int min = (int) Math.min(read, j3);
                byteArrayOutputStream.write(bArr, 0, min);
                j2 += min;
                if (min < read) {
                    break;
                }
            }
            fileInputStream.close();
            sb.append(new String(byteArrayOutputStream.toByteArray(), "UTF-8"));
        } catch (Throwable unused) {
        }
        return j2;
    }

    public static synchronized long written() {
        return written;
    }

    public static synchronized long lost() {
        return lostBytes;
    }

    public static synchronized String error() {
        return lastErr;
    }
}
