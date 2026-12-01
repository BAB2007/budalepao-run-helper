package com.ledao.univ;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;

/* loaded from: classes.dex */
public final class RunLog {
    private static final long MAX_BYTES = 3145728;
    public static final String NAME = "run.log";
    public static final String PREV = "run_prev.log";
    private static FileOutputStream out;
    private static long written;

    private RunLog() {
    }

    public static synchronized boolean active() {
        boolean z;
        synchronized (RunLog.class) {
            z = out != null;
        }
        return z;
    }

    public static synchronized void append(String str) {
        synchronized (RunLog.class) {
            if (out != null && str != null) {
                if (written > MAX_BYTES) {
                    return;
                }
                try {
                    try {
                        byte[] bytes = (str + "\n").getBytes("UTF-8");
                        out.write(bytes);
                        out.flush();
                        written = written + ((long) bytes.length);
                    } catch (Throwable unused) {
                        out = null;
                    }
                } catch (Throwable unused2) {
                    try {
                        out.close();
                    } catch (Throwable unused3) {
                    }
                    out = null;
                }
            }
        }
    }

    public static synchronized void archive(File file) {
        File file2 = null;
        synchronized (RunLog.class) {
            if (out != null || file == null) {
                return;
            }
            try {
                file2 = new File(file, NAME);
            } catch (Throwable unused) {
            }
            if (file2.exists() && file2.length() != 0) {
                File file3 = new File(file, PREV);
                file3.delete();
                file2.renameTo(file3);
            }
        }
    }

    /** 上一次那份已经回放进日志框了，就把它删掉 —— 不然每次启动都会再放一遍（老内容会误导人） */
    public static synchronized void dropPrev(File file) {
        if (file == null) {
            return;
        }
        try {
            new File(file, PREV).delete();
        } catch (Throwable unused) {
        }
    }

    private static String readTail(File file, int i) {
        int indexOf;
        try {
            if (file.exists() && file.length() != 0) {
                long length = file.length();
                int min = (int) Math.min(length, Math.max(4096, i));
                FileInputStream fileInputStream = new FileInputStream(file);
                long j = length - min;
                long j2 = 0;
                while (j2 < j) {
                    long skip = fileInputStream.skip(j - j2);
                    if (skip <= 0) {
                        break;
                    }
                    j2 += skip;
                }
                byte[] bArr = new byte[min];
                int i2 = 0;
                while (i2 < min) {
                    int read = fileInputStream.read(bArr, i2, min - i2);
                    if (read <= 0) {
                        break;
                    }
                    i2 += read;
                }
                fileInputStream.close();
                String str = new String(bArr, 0, i2, "UTF-8");
                return (j <= 0 || (indexOf = str.indexOf(10)) < 0) ? str : str.substring(indexOf + 1);
            }
        } catch (Throwable unused) {
        }
        return "";
    }

    public static synchronized void start(File file, String str) {
        synchronized (RunLog.class) {
            stop();
            if (file == null) {
                return;
            }
            try {
                File file2 = new File(file, NAME);
                File file3 = new File(file, PREV);
                if (file2.exists()) {
                    file3.delete();
                    file2.renameTo(file3);
                }
                out = new FileOutputStream(file2, false);
                written = 0L;
                append(str);
            } catch (Throwable unused) {
                out = null;
            }
        }
    }

    public static synchronized void stop() {
        synchronized (RunLog.class) {
            try {
                FileOutputStream fileOutputStream = out;
                if (fileOutputStream != null) {
                    fileOutputStream.close();
                }
            } catch (Throwable unused) {
            }
            out = null;
        }
    }

    public static String tail(File file, int i) {
        if (file == null) {
            return "";
        }
        String readTail = readTail(new File(file, NAME), i);
        return readTail.length() == 0 ? readTail(new File(file, PREV), i) : readTail;
    }
}
