package com.ledao.univ;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.FileNotFoundException;

/* loaded from: classes.dex */
public class ApkProvider extends ContentProvider {
    public static final String AUTH = "com.ledao.univ.apk";
    private static final String MIME = "application/vnd.android.package-archive";
    private static final String MIME_TXT = "text/plain";

    public static File dir(Context context) {
        return new File(context.getCacheDir(), "apk");
    }

    /** ★ v5.0.22：日志导出文件的落点 —— 放外部私有目录，用户用文件管理器也翻得到 */
    public static File logDir(Context context) {
        File externalFilesDir = context.getExternalFilesDir("logs");
        if (externalFilesDir == null) {
            externalFilesDir = new File(context.getFilesDir(), "logs");
        }
        if (!externalFilesDir.exists()) {
            externalFilesDir.mkdirs();
        }
        return externalFilesDir;
    }

    public static Uri uriOf(String str) {
        return Uri.parse("content://com.ledao.univ.apk/" + str);
    }

    public static boolean validName(String str) {
        return str != null && str.matches("[A-Za-z0-9._-]{1,80}\\.apk");
    }

    /** 日志文件名：ledao-log-20261130-120102.txt 这种 */
    public static boolean validLogName(String str) {
        return str != null && str.matches("[A-Za-z0-9._-]{1,80}\\.txt");
    }

    private static File fileOf(Context context, String str) {
        if (validName(str)) {
            return new File(dir(context), str);
        }
        if (validLogName(str)) {
            return new File(logDir(context), str);
        }
        return null;
    }

    @Override // android.content.ContentProvider
    public int delete(Uri uri, String str, String[] strArr) {
        throw new UnsupportedOperationException("只读");
    }

    @Override // android.content.ContentProvider
    public String getType(Uri uri) {
        return validLogName(uri.getLastPathSegment()) ? MIME_TXT : MIME;
    }

    @Override // android.content.ContentProvider
    public Uri insert(Uri uri, ContentValues contentValues) {
        throw new UnsupportedOperationException("只读");
    }

    @Override // android.content.ContentProvider
    public boolean onCreate() {
        return true;
    }

    @Override // android.content.ContentProvider
    public ParcelFileDescriptor openFile(Uri uri, String str) throws FileNotFoundException {
        String lastPathSegment = uri.getLastPathSegment();
        File fileOf = fileOf(getContext(), lastPathSegment);
        if (fileOf == null) {
            throw new FileNotFoundException("非法文件名：" + lastPathSegment);
        }
        if (fileOf.exists()) {
            return ParcelFileDescriptor.open(fileOf, 268435456);
        }
        throw new FileNotFoundException("还没下完：" + fileOf.getName());
    }

    @Override // android.content.ContentProvider
    public Cursor query(Uri uri, String[] strArr, String str, String[] strArr2, String str2) {
        String lastPathSegment = uri.getLastPathSegment();
        File fileOf = fileOf(getContext(), lastPathSegment);
        if (fileOf == null) {
            return null;
        }
        MatrixCursor matrixCursor = new MatrixCursor(new String[]{"_display_name", "_size"});
        matrixCursor.addRow(new Object[]{lastPathSegment, Long.valueOf(fileOf.length())});
        return matrixCursor;
    }

    @Override // android.content.ContentProvider
    public int update(Uri uri, ContentValues contentValues, String str, String[] strArr) {
        throw new UnsupportedOperationException("只读");
    }
}
