package com.ledao.univ;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/* loaded from: classes.dex */
public final class FaceVault {
    private static final long DAY_MS = 86400000;
    public static final String DIR = "face_vault";
    private static final String FMT = "yyyyMMdd-HHmmss";
    public static final int KEEP_DAYS = 10;
    private static final int STAMP_LEN = 15;

    private FaceVault() {
    }

    public static int count(File file, long j) {
        return list(file, j).size();
    }

    public static File dir(File file) {
        if (file == null) {
            return null;
        }
        File file2 = new File(file, DIR);
        if (!file2.isDirectory()) {
            file2.mkdirs();
        }
        return file2;
    }

    public static File findSame(File file, File file2, long j) {
        if (file2 != null && file2.isFile() && file2.length() > 0) {
            List<File> list = list(file, j);
            for (int size = list.size() - 1; size >= 0; size--) {
                if (sameImage(file2, list.get(size))) {
                    return list.get(size);
                }
            }
        }
        return null;
    }

    public static float[] fingerprint(File file) {
        try {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), options);
            if (options.outWidth > 0 && options.outHeight > 0) {
                options.inJustDecodeBounds = false;
                options.inSampleSize = Math.max(1, Math.min(options.outWidth, options.outHeight) / 96);
                Bitmap decodeFile = BitmapFactory.decodeFile(file.getAbsolutePath(), options);
                if (decodeFile == null) {
                    return null;
                }
                Bitmap createScaledBitmap = Bitmap.createScaledBitmap(decodeFile, 24, 24, true);
                float[] fArr = new float[576];
                for (int i = 0; i < 24; i++) {
                    for (int i2 = 0; i2 < 24; i2++) {
                        int pixel = createScaledBitmap.getPixel(i2, i);
                        fArr[(i * 24) + i2] = (Color.red(pixel) * 0.299f) + (Color.green(pixel) * 0.587f) + (Color.blue(pixel) * 0.114f);
                    }
                }
                if (createScaledBitmap != decodeFile) {
                    createScaledBitmap.recycle();
                }
                decodeFile.recycle();
                return fArr;
            }
        } catch (Throwable unused) {
        }
        return null;
    }

    private static boolean isJpg(File file) {
        String lowerCase = file.getName().toLowerCase(Locale.US);
        return lowerCase.endsWith(".jpg") || lowerCase.endsWith(".jpeg");
    }

    public static long keepMs() {
        return 864000000L;
    }

    public static List<File> list(File file, long j) {
        prune(file, j);
        ArrayList arrayList = new ArrayList();
        File[] listFiles = new File(file, DIR).listFiles();
        if (listFiles == null) {
            return arrayList;
        }
        for (File file2 : listFiles) {
            if (file2 != null && file2.isFile() && isJpg(file2)) {
                arrayList.add(file2);
            }
        }
        Collections.sort(arrayList, new Comparator<File>() { // from class: com.ledao.univ.FaceVault.1
            @Override // java.util.Comparator
            public int compare(File file3, File file4) {
                long tsOf = FaceVault.tsOf(file3, 0L);
                long tsOf2 = FaceVault.tsOf(file4, 0L);
                if (tsOf < tsOf2) {
                    return -1;
                }
                return tsOf > tsOf2 ? 1 : 0;
            }
        });
        return arrayList;
    }

    public static int prune(File file, long j) {
        File[] listFiles;
        File file2 = new File(file, DIR);
        if (!file2.isDirectory() || (listFiles = file2.listFiles()) == null) {
            return 0;
        }
        long keepMs = j - keepMs();
        int i = 0;
        for (File file3 : listFiles) {
            if (file3 != null && file3.isFile()) {
                long tsOf = tsOf(file3, 0L);
                if (tsOf > 0 && tsOf < keepMs && file3.delete()) {
                    i++;
                }
            }
        }
        return i;
    }

    public static File put(File file, File file2, String str, long j) {
        File dir;
        FileInputStream fileInputStream;
        FileOutputStream fileOutputStream;
        if (file2 == null || !file2.isFile() || file2.length() <= 0 || (dir = dir(file)) == null) {
            return null;
        }
        prune(file, j);
        String stamp = stamp(j);
        if (str == null || str.length() == 0) {
            str = "x";
        }
        String str2 = stamp + "_" + str;
        File file3 = new File(dir, str2 + ".jpg");
        for (int i = 2; file3.exists() && i < 100; i++) {
            file3 = new File(dir, str2 + "-" + i + ".jpg");
        }
        try {
            fileInputStream = new FileInputStream(file2);
            try {
                fileOutputStream = new FileOutputStream(file3, false);
                try {
                    byte[] bArr = new byte[8192];
                    while (true) {
                        int read = fileInputStream.read(bArr);
                        if (read <= 0) {
                            break;
                        }
                        fileOutputStream.write(bArr, 0, read);
                    }
                    fileOutputStream.flush();
                    fileOutputStream.close();
                    fileInputStream.close();
                    if (file3.length() > 0) {
                        return file3;
                    }
                    return null;
                } catch (Throwable unused) {
                    try {
                        if (file3.exists() && !file3.isDirectory()) {
                            file3.delete();
                        }
                        if (fileOutputStream != null) {
                            try {
                                fileOutputStream.close();
                            } catch (Throwable unused2) {
                            }
                        }
                        if (fileInputStream != null) {
                            try {
                                fileInputStream.close();
                            } catch (Throwable unused3) {
                            }
                        }
                        return null;
                    } finally {
                    }
                }
            } catch (Throwable unused4) {
                fileOutputStream = null;
            }
        } catch (Throwable unused5) {
            fileInputStream = null;
            fileOutputStream = null;
        }
        return null;
    }

    private static byte[] readFileBytes(File file) {
        FileInputStream fileInputStream;
        try {
            fileInputStream = new FileInputStream(file);
            try {
                int max = Math.max(1, (int) Math.min(file.length(), 16777216L));
                byte[] bArr = new byte[max];
                int i = 0;
                while (i < max) {
                    int read = fileInputStream.read(bArr, i, max - i);
                    if (read <= 0) {
                        break;
                    }
                    i += read;
                }
                if (i != max) {
                    bArr = Arrays.copyOf(bArr, i);
                }
                try {
                    fileInputStream.close();
                } catch (Throwable unused) {
                }
                return bArr;
            } catch (Throwable unused2) {
                if (fileInputStream != null) {
                    try {
                        fileInputStream.close();
                    } catch (Throwable unused3) {
                    }
                }
                return null;
            }
        } catch (Throwable unused4) {
            fileInputStream = null;
        }
        return null;
    }

    public static boolean sameImage(File file, File file2) {
        if (file == null || file2 == null) {
            return false;
        }
        try {
            if (file.length() == file2.length()) {
                byte[] readFileBytes = readFileBytes(file);
                byte[] readFileBytes2 = readFileBytes(file2);
                if (readFileBytes != null && readFileBytes2 != null) {
                    if (Arrays.equals(readFileBytes, readFileBytes2)) {
                        return true;
                    }
                }
            }
        } catch (Throwable unused) {
        }
        try {
            float[] fingerprint = fingerprint(file);
            float[] fingerprint2 = fingerprint(file2);
            if (fingerprint != null && fingerprint2 != null) {
                double d = 0.0d;
                for (int i = 0; i < fingerprint.length; i++) {
                    d += Math.abs(fingerprint[i] - fingerprint2[i]);
                }
                return d / ((double) fingerprint.length) <= 3.0d;
            }
            return false;
        } catch (Throwable unused2) {
            return false;
        }
    }

    /** 逐字节相同（不看指纹）—— 用来剔除「选照片时被误记进来」的那些，不会误杀旧的真照片 */
    public static boolean sameBytes(File file, File file2) {
        if (file == null || file2 == null || !file.isFile() || !file2.isFile()) {
            return false;
        }
        if (file.length() != file2.length() || file.length() == 0) {
            return false;
        }
        byte[] a = readFileBytes(file);
        byte[] b = readFileBytes(file2);
        return a != null && b != null && Arrays.equals(a, b);
    }

    /**
     * 把留存库里「和这张图逐字节相同」的条目删掉，返回删掉的条数。
     * 只给「选照片时被误记」那种情况收尾用 —— 真正跑完一场留进来的照片，槽里那张已经被
     * wipeFacePhotos 删掉了，所以不会匹配到。
     */
    public static int forgetSameBytes(File file, File photo, long j) {
        if (photo == null || !photo.isFile() || photo.length() == 0) {
            return 0;
        }
        int n = 0;
        List<File> list = list(file, j);
        for (int i = list.size() - 1; i >= 0; i--) {
            File f = list.get(i);
            if (sameBytes(photo, f) && f.delete()) {
                n++;
            }
        }
        return n;
    }

    /** 清空整个留存库（用户自己按的「清空查重库」） */
    public static int clearAll(File file) {
        File[] listFiles;
        File file2 = new File(file, DIR);
        if (!file2.isDirectory() || (listFiles = file2.listFiles()) == null) {
            return 0;
        }
        int n = 0;
        for (File f : listFiles) {
            if (f != null && f.isFile() && f.delete()) {
                n++;
            }
        }
        return n;
    }

    public static String slotOf(File file) {
        String name = file == null ? "" : file.getName();
        int indexOf = name.indexOf(95);
        String substring = indexOf > 0 ? name.substring(indexOf + 1) : "";
        int indexOf2 = substring.indexOf(46);
        if (indexOf2 > 0) {
            substring = substring.substring(0, indexOf2);
        }
        int indexOf3 = substring.indexOf(45);
        if (indexOf3 > 0) {
            substring = substring.substring(0, indexOf3);
        }
        return "mid".equals(substring) ? "mid" : "pre";
    }

    private static String stamp(long j) {
        return new SimpleDateFormat(FMT, Locale.US).format(new Date(j));
    }

    static long tsOf(File file, long j) {
        if (file == null) {
            return j;
        }
        String name = file.getName();
        int indexOf = name.indexOf(95);
        String substring = indexOf > 0 ? name.substring(0, indexOf) : "";
        if (substring.length() == STAMP_LEN) {
            try {
                return new SimpleDateFormat(FMT, Locale.US).parse(substring).getTime();
            } catch (Throwable unused) {
            }
        }
        long lastModified = file.lastModified();
        return lastModified > 0 ? lastModified : j;
    }

    public static String when(File file) {
        long tsOf = tsOf(file, 0L);
        return tsOf <= 0 ? "最近某一场" : new SimpleDateFormat("MM-dd HH:mm", Locale.US).format(new Date(tsOf));
    }
}
