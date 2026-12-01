package com.ledao.univ;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/* loaded from: classes.dex */
public class TileCache {
    public static final int TILE = 256;
    private static final String URL_FMT = "https://wprd0%d.is.autonavi.com/appmaptile?lang=zh_cn&size=1&style=7&x=%d&y=%d&z=%d";
    private final File dir;
    private final LruCache<String, Bitmap> mem = new LruCache<String, Bitmap>(160) { // from class: com.ledao.univ.TileCache.1
        /* JADX INFO: Access modifiers changed from: protected */
        @Override // android.util.LruCache
        public int sizeOf(String str, Bitmap bitmap) {
            if (bitmap == null) {
                return 0;
            }
            return bitmap.getByteCount() / 1024;
        }
    };
    private final ExecutorService pool = Executors.newFixedThreadPool(4);
    private final Set<String> inflight = Collections.synchronizedSet(new HashSet());
    private final Handler ui = new Handler(Looper.getMainLooper());
    private volatile boolean networkOK = true;

    public TileCache(Context context) {
        File externalCacheDir = context.getExternalCacheDir();
        File file = new File(externalCacheDir == null ? context.getCacheDir() : externalCacheDir, "amap");
        this.dir = file;
        file.mkdirs();
    }

    private Bitmap download(int i, int i2, int i3) {
        HttpURLConnection httpURLConnection;
        if (!this.networkOK) {
            return null;
        }
        try {
            httpURLConnection = (HttpURLConnection) new URL(String.format(Locale.US, URL_FMT, Integer.valueOf(((i2 + i3) % 4) + 1), Integer.valueOf(i2), Integer.valueOf(i3), Integer.valueOf(i))).openConnection();
            try {
                httpURLConnection.setConnectTimeout(12000);
                httpURLConnection.setReadTimeout(12000);
                httpURLConnection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10)");
                httpURLConnection.setRequestProperty("Referer", "https://www.amap.com/");
                if (httpURLConnection.getResponseCode() != 200) {
                    this.networkOK = false;
                    if (httpURLConnection != null) {
                        httpURLConnection.disconnect();
                    }
                    return null;
                }
                InputStream inputStream = httpURLConnection.getInputStream();
                Bitmap decodeStream = BitmapFactory.decodeStream(inputStream);
                inputStream.close();
                if (httpURLConnection != null) {
                    httpURLConnection.disconnect();
                }
                return decodeStream;
            } catch (Throwable unused) {
                if (httpURLConnection != null) {
                    httpURLConnection.disconnect();
                }
                return null;
            }
        } catch (Throwable unused2) {
            httpURLConnection = null;
        }
        return null;
    }

    private static String key(int i, int i2, int i3) {
        return i + "/" + i2 + "/" + i3;
    }

    public static int[] tileOf(double d, double d2, int i) {
        double d3 = 1 << i;
        int floor = (int) Math.floor(((d2 + 180.0d) / 360.0d) * d3);
        double sin = Math.sin(Math.toRadians(d));
        return new int[]{floor, (int) Math.floor((0.5d - (Math.log((sin + 1.0d) / (1.0d - sin)) / 12.566370614359172d)) * d3)};
    }

    /* renamed from: lambda$request$0$com-ledao-tester-TileCache, reason: not valid java name */
    /* synthetic */ void m142lambda$request$0$comledaotesterTileCache(int i, int i2, int i3, String str, Runnable runnable) {
        try {
            Bitmap download = download(i, i2, i3);
            if (download != null) {
                this.mem.put(str, download);
                try {
                    FileOutputStream fileOutputStream = new FileOutputStream(new File(this.dir, i + "_" + i2 + "_" + i3 + ".png"));
                    try {
                        download.compress(Bitmap.CompressFormat.PNG, 100, fileOutputStream);
                        fileOutputStream.close();
                    } finally {
                    }
                } catch (Throwable unused) {
                }
                this.ui.post(runnable);
            }
        } finally {
            this.inflight.remove(str);
        }
    }

    public Bitmap peek(int i, int i2, int i3) {
        if (i >= 3 && i <= 19) {
            int i4 = 1 << i;
            if (i2 >= 0 && i3 >= 0 && i2 < i4 && i3 < i4) {
                String key = key(i, i2, i3);
                Bitmap bitmap = this.mem.get(key);
                if (bitmap != null) {
                    return bitmap;
                }
                File file = new File(this.dir, i + "_" + i2 + "_" + i3 + ".png");
                if (file.exists()) {
                    try {
                        Bitmap decodeFile = BitmapFactory.decodeFile(file.getAbsolutePath());
                        if (decodeFile != null) {
                            this.mem.put(key, decodeFile);
                            return decodeFile;
                        }
                        file.delete();
                    } catch (Throwable unused) {
                    }
                }
            }
        }
        return null;
    }

    public void request(final int i, final int i2, final int i3, final Runnable runnable) {
        if (peek(i, i2, i3) != null) {
            return;
        }
        int i4 = 1 << i;
        if (i < 3 || i > 19 || i2 < 0 || i3 < 0 || i2 >= i4 || i3 >= i4) {
            return;
        }
        final String key = key(i, i2, i3);
        if (this.inflight.add(key)) {
            this.pool.execute(new Runnable() { // from class: com.ledao.univ.TileCache$$ExternalSyntheticLambda0
                @Override // java.lang.Runnable
                public final void run() {
                    TileCache.this.m142lambda$request$0$comledaotesterTileCache(i, i2, i3, key, runnable);
                }
            });
        }
    }
}
