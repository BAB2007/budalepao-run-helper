package com.ledao.univ;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.json.JSONObject;

/* loaded from: classes.dex */
public class RoadGrid {
    private static final int CENTER_R = 5;
    private static final float CENTER_W = 0.5f;
    private static final int[] DX8 = {1, -1, 0, 0, 1, 1, -1, -1};
    private static final int[] DY8 = {0, 0, 1, -1, 1, -1, 1, -1};
    private final byte[] cells;
    private final int h;
    private float[] hF;
    private int[] hNode;
    private final double lat0;
    private final double lat1;
    private final double lon0;
    private final double lon1;
    private int[] sCame;
    private int[] sGs;
    private int[] sStamp;
    private final int w;
    private byte[] zoneMask = null;
    private int[] comp = null;
    private int[] compSize = null;
    private int mainComp = -1;
    private byte[] centerPull = null;
    private int visitId = 0;
    private final Object lock = new Object();

    private RoadGrid(int i, int i2, byte[] bArr, double d, double d2, double d3, double d4) {
        this.w = i;
        this.h = i2;
        this.cells = bArr;
        this.lon0 = d;
        this.lon1 = d2;
        this.lat0 = d3;
        this.lat1 = d4;
    }

    public static double[] clampInto(double d, double d2, List<double[]> list) {
        if (list == null || list.size() < 3 || pointInPoly(d, d2, list)) {
            return new double[]{d, d2};
        }
        double d3 = 0.0d;
        double d4 = 0.0d;
        double d5 = 0.0d;
        for (double[] dArr : list) {
            d4 += dArr[0];
            d5 += dArr[1];
        }
        double size = d4 / list.size();
        double size2 = d5 / list.size();
        double d6 = 1.0d;
        int i = 0;
        while (i < 28) {
            double d7 = (d3 + d6) / 2.0d;
            double d8 = d3;
            int i2 = i;
            if (!pointInPoly(size + ((d - size) * d7), size2 + ((d2 - size2) * d7), list)) {
                d6 = d7;
                d7 = d8;
            }
            i = i2 + 1;
            d3 = d7;
        }
        double d9 = d3;
        return new double[]{size + ((d - size) * d9), size2 + ((d2 - size2) * d9)};
    }

    public static List<int[]> collapse(List<int[]> list) {
        ArrayList arrayList = new ArrayList();
        if (list != null && !list.isEmpty()) {
            arrayList.add(list.get(0));
            int i = Integer.MIN_VALUE;
            int i2 = Integer.MIN_VALUE;
            for (int i3 = 1; i3 < list.size(); i3++) {
                int i4 = i3 - 1;
                int signum = Integer.signum(list.get(i3)[0] - list.get(i4)[0]);
                int signum2 = Integer.signum(list.get(i3)[1] - list.get(i4)[1]);
                if (signum != i || signum2 != i2) {
                    if (i3 > 1) {
                        arrayList.add(list.get(i4));
                    }
                    i = signum;
                    i2 = signum2;
                }
            }
            arrayList.add(list.get(list.size() - 1));
        }
        return arrayList;
    }

    private void ensureCenterPull() {
        if (this.centerPull != null) {
            return;
        }
        int i = this.w * this.h;
        byte[] bArr = new byte[i];
        int[] iArr = new int[i];
        int i2 = 0;
        for (int i3 = 0; i3 < this.h; i3++) {
            int i4 = 0;
            while (true) {
                int i5 = this.w;
                if (i4 < i5) {
                    int i6 = (i5 * i3) + i4;
                    if (road(i4, i3)) {
                        bArr[i6] = 100;
                    } else {
                        bArr[i6] = 0;
                        iArr[i2] = i6;
                        i2++;
                    }
                    i4++;
                }
            }
        }
        int i7 = 0;
        while (i7 < i2) {
            int i8 = i7 + 1;
            int i9 = iArr[i7];
            int i10 = bArr[i9] + 1;
            if (i10 <= 100) {
                int i11 = this.w;
                int i12 = i9 % i11;
                int i13 = i9 / i11;
                if (i12 > 0) {
                    int i14 = i9 - 1;
                    if (bArr[i14] > i10 && i2 < i) {
                        bArr[i14] = (byte) i10;
                        iArr[i2] = i14;
                        i2++;
                    }
                }
                if (i12 < i11 - 1) {
                    int i15 = i9 + 1;
                    if (bArr[i15] > i10 && i2 < i) {
                        bArr[i15] = (byte) i10;
                        iArr[i2] = i15;
                        i2++;
                    }
                }
                if (i13 > 0 && bArr[i9 - i11] > i10 && i2 < i) {
                    bArr[i9 - i11] = (byte) i10;
                    iArr[i2] = i9 - i11;
                    i2++;
                }
                if (i13 < this.h - 1 && bArr[i9 + i11] > i10 && i2 < i) {
                    bArr[i9 + i11] = (byte) i10;
                    iArr[i2] = i9 + i11;
                    i2++;
                }
            }
            i7 = i8;
        }
        byte[] bArr2 = new byte[i];
        for (int i16 = 0; i16 < this.h; i16++) {
            int i17 = this.w * i16;
            for (int i18 = 0; i18 < this.w; i18++) {
                int min = Math.min(this.w - 1, i18 + 5);
                byte b = 0;
                for (int max = Math.max(0, i18 - 5); max <= min; max++) {
                    byte b2 = bArr[i17 + max];
                    if (b2 > b) {
                        b = b2;
                    }
                }
                bArr2[i17 + i18] = b;
            }
        }
        this.centerPull = new byte[i];
        for (int i19 = 0; i19 < this.w; i19++) {
            for (int i20 = 0; i20 < this.h; i20++) {
                int min2 = Math.min(this.h - 1, i20 + 5);
                byte b3 = 0;
                for (int max2 = Math.max(0, i20 - 5); max2 <= min2; max2++) {
                    byte b4 = bArr2[(this.w * max2) + i19];
                    if (b4 > b3) {
                        b3 = b4;
                    }
                }
                int i21 = this.w;
                int i22 = b3 - bArr[(i20 * i21) + i19];
                if (i22 < 0) {
                    i22 = 0;
                }
                if (i22 > 5) {
                    i22 = 5;
                }
                this.centerPull[(i21 * i20) + i19] = (byte) i22;
            }
        }
    }

    private void ensureComp() {
        int i;
        int i2;
        if (this.comp != null) {
            return;
        }
        int i3 = this.w * this.h;
        int[] iArr = new int[i3];
        int i4 = 0;
        for (int i5 = 0; i5 < i3; i5++) {
            iArr[i5] = -1;
        }
        int[] iArr2 = new int[64];
        int[] iArr3 = new int[i3];
        int i6 = 0;
        int i7 = 0;
        while (i6 < i3) {
            if (iArr[i6] < 0) {
                int i8 = this.w;
                if (road(i6 % i8, i6 / i8)) {
                    if (i7 == iArr2.length) {
                        int[] iArr4 = new int[iArr2.length * 2];
                        System.arraycopy(iArr2, i4, iArr4, i4, iArr2.length);
                        iArr2 = iArr4;
                    }
                    iArr3[i4] = i6;
                    iArr[i6] = i7;
                    int i9 = 1;
                    int i10 = 0;
                    while (i9 > 0) {
                        i9--;
                        int i11 = iArr3[i9];
                        i10++;
                        int i12 = this.w;
                        int i13 = i11 % i12;
                        int i14 = i11 / i12;
                        for (int i15 = 0; i15 < 8; i15++) {
                            int i16 = DX8[i15] + i13;
                            int i17 = DY8[i15] + i14;
                            if (i16 >= 0 && i17 >= 0 && i16 < (i2 = this.w) && i17 < this.h) {
                                int i18 = (i2 * i17) + i16;
                                if (iArr[i18] < 0 && road(i16, i17)) {
                                    iArr[i18] = i7;
                                    iArr3[i9] = i18;
                                    i9++;
                                }
                            }
                        }
                    }
                    iArr2[i7] = i10;
                    i7++;
                }
            }
            i6++;
            i4 = 0;
        }
        if (i7 < iArr2.length) {
            int[] iArr5 = new int[i7];
            i = 0;
            System.arraycopy(iArr2, 0, iArr5, 0, i7);
            iArr2 = iArr5;
        } else {
            i = 0;
        }
        int i19 = -1;
        int i20 = -1;
        while (i < i7) {
            int i21 = iArr2[i];
            if (i21 > i19) {
                i20 = i;
                i19 = i21;
            }
            i++;
        }
        this.comp = iArr;
        this.compSize = iArr2;
        this.mainComp = i20;
    }

    private static float hcost(int i, int i2, int[] iArr) {
        int abs = Math.abs(i - iArr[0]);
        int abs2 = Math.abs(i2 - iArr[1]);
        return abs + abs2 + (Math.min(abs, abs2) * 0.41421357f);
    }

    public static RoadGrid load(Context context) {
        try {
            JSONObject jSONObject = new JSONObject(new String(readAll(context.getAssets().open("roadgrid.json")), "UTF-8"));
            int i = jSONObject.getInt("w");
            int i2 = jSONObject.getInt("h");
            byte[] readAll = readAll(context.getAssets().open("roadgrid.bin"));
            int i3 = i * i2;
            if (readAll.length < (i3 + 7) / 8) {
                return null;
            }
            byte[] bArr = new byte[i3];
            for (int i4 = 0; i4 < i3; i4++) {
                bArr[i4] = (byte) ((readAll[i4 >> 3] >> (i4 & 7)) & 1);
            }
            return new RoadGrid(i, i2, bArr, jSONObject.getDouble("lon_left"), jSONObject.getDouble("lon_right"), jSONObject.getDouble("lat_top"), jSONObject.getDouble("lat_bottom"));
        } catch (Throwable unused) {
            return null;
        }
    }

    public static RoadGrid loadFromDir(String str) {
        try {
            JSONObject jSONObject = new JSONObject(new String(readAll(new FileInputStream(new File(str, "roadgrid.json"))), "UTF-8"));
            int i = jSONObject.getInt("w");
            int i2 = jSONObject.getInt("h");
            byte[] readAll = readAll(new FileInputStream(new File(str, "roadgrid.bin")));
            int i3 = i * i2;
            if (readAll.length < (i3 + 7) / 8) {
                return null;
            }
            byte[] bArr = new byte[i3];
            for (int i4 = 0; i4 < i3; i4++) {
                bArr[i4] = (byte) ((readAll[i4 >> 3] >> (i4 & 7)) & 1);
            }
            return new RoadGrid(i, i2, bArr, jSONObject.getDouble("lon_left"), jSONObject.getDouble("lon_right"), jSONObject.getDouble("lat_top"), jSONObject.getDouble("lat_bottom"));
        } catch (Throwable unused) {
            return null;
        }
    }

    public static boolean pointInPoly(double d, double d2, List<double[]> list) {
        int size = list.size();
        int i = size - 1;
        boolean z = false;
        for (int i2 = 0; i2 < size; i2++) {
            double d3 = list.get(i2)[0];
            double d4 = list.get(i2)[1];
            double d5 = list.get(i)[0];
            double d6 = list.get(i)[1];
            if ((d3 > d) != (d5 > d) && d2 < (((d6 - d4) * (d - d3)) / (d5 - d3)) + d4) {
                z = !z;
            }
            i = i2;
        }
        return z;
    }

    private static byte[] readAll(InputStream inputStream) throws Exception {
        try {
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            byte[] bArr = new byte[8192];
            while (true) {
                int read = inputStream.read(bArr);
                if (read <= 0) {
                    break;
                }
                byteArrayOutputStream.write(bArr, 0, read);
            }
            return byteArrayOutputStream.toByteArray();
        } finally {
            try {
                inputStream.close();
            } catch (Throwable unused) {
            }
        }
    }

    /* JADX WARN: Removed duplicated region for block: B:28:0x00c7 A[Catch: all -> 0x0215, TryCatch #0 {, blocks: (B:14:0x0026, B:16:0x0030, B:17:0x004a, B:19:0x009a, B:21:0x00a4, B:22:0x00af, B:24:0x00b9, B:28:0x00c7, B:88:0x00f4, B:90:0x00fb, B:92:0x010d, B:93:0x0110, B:36:0x0112, B:39:0x0125, B:43:0x0202, B:44:0x0139, B:46:0x0146, B:49:0x0150, B:51:0x0162, B:52:0x0167, B:54:0x0171, B:55:0x0176, B:57:0x0180, B:58:0x0185, B:60:0x0199, B:61:0x01a2, B:63:0x01aa, B:67:0x01b7, B:71:0x01ca, B:73:0x01de, B:75:0x01ed, B:32:0x00d6, B:100:0x0213), top: B:13:0x0026 }] */
    /* JADX WARN: Removed duplicated region for block: B:32:0x00d6 A[Catch: all -> 0x0215, LOOP:1: B:22:0x00af->B:32:0x00d6, LOOP_END, TryCatch #0 {, blocks: (B:14:0x0026, B:16:0x0030, B:17:0x004a, B:19:0x009a, B:21:0x00a4, B:22:0x00af, B:24:0x00b9, B:28:0x00c7, B:88:0x00f4, B:90:0x00fb, B:92:0x010d, B:93:0x0110, B:36:0x0112, B:39:0x0125, B:43:0x0202, B:44:0x0139, B:46:0x0146, B:49:0x0150, B:51:0x0162, B:52:0x0167, B:54:0x0171, B:55:0x0176, B:57:0x0180, B:58:0x0185, B:60:0x0199, B:61:0x01a2, B:63:0x01aa, B:67:0x01b7, B:71:0x01ca, B:73:0x01de, B:75:0x01ed, B:32:0x00d6, B:100:0x0213), top: B:13:0x0026 }] */
    /* JADX WARN: Removed duplicated region for block: B:33:0x00d5 A[EDGE_INSN: B:33:0x00d5->B:34:0x00d5 BREAK  A[LOOP:1: B:22:0x00af->B:32:0x00d6], SYNTHETIC] */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
    */
    public List<int[]> astar(int[] iArr, int[] iArr2) {
        int i;
        if (iArr == null || iArr2 == null) {
            return null;
        }
        char c = 0;
        if (iArr[0] == iArr2[0] && iArr[1] == iArr2[1]) {
            ArrayList arrayList = new ArrayList();
            arrayList.add(iArr);
            return arrayList;
        }
        synchronized (this.lock) {
            int i2 = this.w * this.h;
            if (this.sGs == null) {
                this.sGs = new int[i2];
                this.sCame = new int[i2];
                this.sStamp = new int[i2];
                int min = Math.min(i2, 1048576);
                this.hNode = new int[min];
                this.hF = new float[min];
            }
            int length = this.hNode.length;
            ensureCenterPull();
            byte[] bArr = this.centerPull;
            int i3 = this.visitId + 1;
            this.visitId = i3;
            int[] iArr3 = {1, -1, 0, 0, 1, 1, -1, -1};
            int[] iArr4 = {0, 0, 1, -1, 1, -1, 1, -1};
            int i4 = (iArr[1] * this.w) + iArr[0];
            this.sStamp[i4] = i3;
            this.sGs[i4] = Float.floatToIntBits(0.0f);
            int i5 = -1;
            this.sCame[i4] = -1;
            this.hNode[0] = i4;
            this.hF[0] = hcost(iArr[0], iArr[1], iArr2);
            int i6 = (iArr2[1] * this.w) + iArr2[0];
            int i7 = 1;
            while (i7 > 0) {
                int[] iArr5 = this.hNode;
                int i8 = iArr5[c];
                i7--;
                if (i7 > 0) {
                    iArr5[c] = iArr5[i7];
                    float[] fArr = this.hF;
                    fArr[c] = fArr[i7];
                    int i9 = 0;
                    while (true) {
                        int i10 = i9 * 2;
                        int i11 = i10 + 1;
                        int i12 = i10 + 2;
                        if (i11 < i7) {
                            float[] fArr2 = this.hF;
                            if (fArr2[i11] < fArr2[i9]) {
                                if (i12 < i7) {
                                    float[] fArr3 = this.hF;
                                    if (fArr3[i12] < fArr3[i11]) {
                                        if (i12 == i9) {
                                            break;
                                        }
                                        int[] iArr6 = this.hNode;
                                        int i13 = iArr6[i9];
                                        iArr6[i9] = iArr6[i12];
                                        iArr6[i12] = i13;
                                        float[] fArr4 = this.hF;
                                        float f = fArr4[i9];
                                        fArr4[i9] = fArr4[i12];
                                        fArr4[i12] = f;
                                        i9 = i12;
                                    }
                                }
                                i12 = i11;
                                if (i12 == i9) {
                                }
                            }
                        }
                        i11 = i9;
                        if (i12 < i7) {
                        }
                        i12 = i11;
                        if (i12 == i9) {
                        }
                    }
                }
                if (i8 == i6) {
                    ArrayList arrayList2 = new ArrayList();
                    while (i8 != i5) {
                        int i14 = this.w;
                        arrayList2.add(new int[]{i8 % i14, i8 / i14});
                        i8 = this.sCame[i8];
                    }
                    Collections.reverse(arrayList2);
                    return arrayList2;
                }
                int i15 = this.w;
                int i16 = i8 % i15;
                int i17 = i8 / i15;
                float intBitsToFloat = Float.intBitsToFloat(this.sGs[i8]);
                int i18 = 0;
                while (i18 < 8) {
                    int i19 = i16 + iArr3[i18];
                    int i20 = i6;
                    int i21 = i17 + iArr4[i18];
                    if (road(i19, i21)) {
                        i = i8;
                        int i22 = (this.w * i21) + i19;
                        float f2 = (iArr3[i18] == 0 || iArr4[i18] == 0) ? 1.0f : 1.4142135f;
                        boolean road = road(i19 + 1, i21);
                        int i23 = road(i19 + (-1), i21) ? (road ? 1 : 0) + 1 : road ? 1 : 0;
                        int i24 = road(i19, i21 + 1) ? i23 + 1 : i23;
                        float f3 = f2 * ((((4 - (road(i19, i21 + (-1)) ? i24 + 1 : i24)) * 0.35f) / 4.0f) + 1.0f);
                        byte b = bArr[i22];
                        if (b > 0) {
                            f3 *= (b * CENTER_W) + 1.0f;
                        }
                        float f4 = intBitsToFloat + f3;
                        if (this.sStamp[i22] != i3 || Float.intBitsToFloat(this.sGs[i22]) > f4) {
                            this.sStamp[i22] = i3;
                            this.sGs[i22] = Float.floatToIntBits(f4);
                            this.sCame[i22] = i;
                            if (i7 < length) {
                                int i25 = i7 + 1;
                                this.hNode[i7] = i22;
                                this.hF[i7] = f4 + hcost(i19, i21, iArr2);
                                while (i7 > 0) {
                                    int i26 = (i7 - 1) >> 1;
                                    float[] fArr5 = this.hF;
                                    float f5 = fArr5[i26];
                                    float f6 = fArr5[i7];
                                    if (f5 <= f6) {
                                        break;
                                    }
                                    int[] iArr7 = this.hNode;
                                    int i27 = iArr7[i26];
                                    iArr7[i26] = iArr7[i7];
                                    iArr7[i7] = i27;
                                    fArr5[i26] = f6;
                                    fArr5[i7] = f5;
                                    i7 = i26;
                                }
                                i7 = i25;
                            }
                        }
                    } else {
                        i = i8;
                    }
                    i18++;
                    i8 = i;
                    i6 = i20;
                }
                c = 0;
                i5 = -1;
            }
            return null;
        }
    }

    public int component(int i, int i2) {
        if (i < 0 || i2 < 0 || i >= this.w || i2 >= this.h) {
            return -1;
        }
        ensureComp();
        return this.comp[(i2 * this.w) + i];
    }

    public int getH() {
        return this.h;
    }

    public int getW() {
        return this.w;
    }

    public boolean hasZone() {
        return this.zoneMask != null;
    }

    public boolean inMain(int i, int i2) {
        int component = component(i, i2);
        return component >= 0 && component == this.mainComp;
    }

    public int mainComponent() {
        ensureComp();
        return this.mainComp;
    }

    public int mainComponentSize() {
        ensureComp();
        int i = this.mainComp;
        if (i >= 0) {
            return this.compSize[i];
        }
        return 0;
    }

    public double metersPerCell() {
        return ((this.lat0 - this.lat1) * 111320.0d) / this.h;
    }

    public int[] nearestMain(double d, double d2, int i) {
        int[] cell = toCell(d, d2);
        return snapMain(cell[0], cell[1], i);
    }

    public boolean road(int i, int i2) {
        int i3;
        if (i < 0 || i2 < 0 || i >= (i3 = this.w) || i2 >= this.h || this.cells[(i2 * i3) + i] == 0) {
            return false;
        }
        byte[] bArr = this.zoneMask;
        return bArr == null || bArr[(i2 * i3) + i] != 0;
    }

    public void setZone(List<double[]> list) {
        this.comp = null;
        this.compSize = null;
        this.mainComp = -1;
        this.centerPull = null;
        if (list == null || list.size() < 3) {
            this.zoneMask = null;
            return;
        }
        byte[] bArr = new byte[this.w * this.h];
        for (int i = 0; i < this.h; i++) {
            for (int i2 = 0; i2 < this.w; i2++) {
                double[] ll = toLL(i2, i);
                bArr[(this.w * i) + i2] = pointInPoly(ll[0], ll[1], list) ? (byte) 1 : (byte) 0;
            }
        }
        this.zoneMask = bArr;
    }

    public int[] snap(int i, int i2, int i3) {
        if (road(i, i2)) {
            return new int[]{i, i2};
        }
        for (int i4 = 1; i4 < i3; i4++) {
            for (int i5 = 0; i5 < 24; i5++) {
                double d = ((i5 * 3.141592653589793d) * 2.0d) / 24.0d;
                double d2 = i4;
                int round = ((int) Math.round(Math.cos(d) * d2)) + i;
                int round2 = ((int) Math.round(Math.sin(d) * d2)) + i2;
                if (road(round, round2)) {
                    return new int[]{round, round2};
                }
            }
        }
        return null;
    }

    public int[] snapMain(int i, int i2, int i3) {
        ensureComp();
        if (this.mainComp < 0) {
            return null;
        }
        if (inMain(i, i2)) {
            return new int[]{i, i2};
        }
        for (int i4 = 1; i4 < i3; i4++) {
            for (int i5 = 0; i5 < 24; i5++) {
                double d = ((i5 * 3.141592653589793d) * 2.0d) / 24.0d;
                double d2 = i4;
                int round = ((int) Math.round(Math.cos(d) * d2)) + i;
                int round2 = ((int) Math.round(Math.sin(d) * d2)) + i2;
                if (inMain(round, round2)) {
                    return new int[]{round, round2};
                }
            }
        }
        return null;
    }

    public int[] toCell(double d, double d2) {
        double d3 = this.lon0;
        double d4 = (d2 - d3) / (this.lon1 - d3);
        int i = this.w;
        int i2 = (int) (d4 * i);
        double d5 = this.lat0;
        double d6 = (d5 - d) / (d5 - this.lat1);
        int i3 = this.h;
        int i4 = (int) (d6 * i3);
        if (i2 < 0) {
            i2 = 0;
        }
        if (i2 >= i) {
            i2 = i - 1;
        }
        if (i4 < 0) {
            i4 = 0;
        }
        if (i4 >= i3) {
            i4 = i3 - 1;
        }
        return new int[]{i2, i4};
    }

    public double[] toLL(int i, int i2) {
        double d = this.lat0;
        double d2 = d - (((i2 + 0.5d) / this.h) * (d - this.lat1));
        double d3 = this.lon0;
        return new double[]{d2, d3 + (((i + 0.5d) / this.w) * (this.lon1 - d3))};
    }
}
