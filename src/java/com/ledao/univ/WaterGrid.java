package com.ledao.univ;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import org.json.JSONObject;

/* loaded from: classes.dex */
public class WaterGrid {
    private final byte[] bits;
    private final int h;
    private final double latBottom;
    private final double latTop;
    private final double lonLeft;
    private final double lonRight;
    private boolean ok;
    private final int w;

    private WaterGrid(int i, int i2, byte[] bArr, double d, double d2, double d3, double d4, boolean z) {
        this.w = i;
        this.h = i2;
        this.bits = bArr;
        this.lonLeft = d;
        this.latTop = d2;
        this.lonRight = d3;
        this.latBottom = d4;
        this.ok = z;
    }

    public static WaterGrid load(Context context) {
        try {
            JSONObject jSONObject = new JSONObject(readText(context, "watergrid.json"));
            return new WaterGrid(jSONObject.getInt("w"), jSONObject.getInt("h"), readBytes(context, "watergrid.bin"), jSONObject.getDouble("lon_left"), jSONObject.getDouble("lat_top"), jSONObject.getDouble("lon_right"), jSONObject.getDouble("lat_bottom"), true);
        } catch (Throwable unused) {
            return new WaterGrid(1, 1, new byte[1], 0.0d, 0.0d, 0.0d, 0.0d, false);
        }
    }

    private static byte[] readBytes(Context context, String str) throws Exception {
        InputStream open = context.getAssets().open(str);
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        byte[] bArr = new byte[8192];
        while (true) {
            int read = open.read(bArr);
            if (read <= 0) {
                open.close();
                return byteArrayOutputStream.toByteArray();
            }
            byteArrayOutputStream.write(bArr, 0, read);
        }
    }

    private static String readText(Context context, String str) throws Exception {
        return new String(readBytes(context, str), "UTF-8");
    }

    public boolean isLoaded() {
        return this.ok;
    }

    public boolean isWater(double d, double d2) {
        if (!this.ok) {
            return false;
        }
        double d3 = this.lonLeft;
        double d4 = (d2 - d3) / (this.lonRight - d3);
        int i = this.w;
        int i2 = (int) (d4 * i);
        double d5 = this.latTop;
        double d6 = (d5 - d) / (d5 - this.latBottom);
        int i3 = this.h;
        int i4 = (int) (d6 * i3);
        if (i2 >= 0 && i4 >= 0 && i2 < i && i4 < i3) {
            int i5 = (i4 * i) + i2;
            if (((1 << (i5 & 7)) & this.bits[i5 >> 3]) != 0) {
                return true;
            }
        }
        return false;
    }

    public double[] pushOut(double d, double d2, double d3) {
        int i;
        if (!isWater(d, d2)) {
            return new double[]{d, d2};
        }
        double d4 = this.latTop;
        double d5 = this.latBottom;
        int i2 = this.h;
        double d6 = (d4 - d5) / i2;
        double d7 = this.lonRight;
        double d8 = this.lonLeft;
        int i3 = this.w;
        double d9 = (d7 - d8) / i3;
        int i4 = (int) (((d2 - d8) / (d7 - d8)) * i3);
        int i5 = (int) (((d4 - d) / (d4 - d5)) * i2);
        int max = (int) Math.max(4.0d, d3);
        for (int i6 = 1; i6 <= max; i6++) {
            for (int i7 = 0; i7 < 16; i7++) {
                double d10 = ((i7 * 3.141592653589793d) * 2.0d) / 16.0d;
                double d11 = i6;
                int round = ((int) Math.round(Math.cos(d10) * d11)) + i4;
                int round2 = ((int) Math.round(Math.sin(d10) * d11)) + i5;
                if (round >= 0 && round2 >= 0 && round < (i = this.w) && round2 < this.h) {
                    int i8 = (i * round2) + round;
                    if (((1 << (i8 & 7)) & this.bits[i8 >> 3]) == 0) {
                        return new double[]{(this.latTop - (round2 * d6)) - (d6 / 2.0d), this.lonLeft + (round * d9) + (d9 / 2.0d)};
                    }
                }
            }
        }
        return new double[]{d, d2};
    }
}
