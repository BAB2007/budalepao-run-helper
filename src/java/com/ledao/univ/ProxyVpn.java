package com.ledao.univ;

import android.content.Intent;
import android.net.ProxyInfo;
import android.net.VpnService;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import java.io.FileInputStream;

/* loaded from: classes.dex */
public class ProxyVpn extends VpnService {
    public static final String ACTION_START = "com.ledao.univ.VPN_START";
    public static final String ACTION_STOP = "com.ledao.univ.VPN_STOP";
    private static final String VPN_ADDR = "10.111.0.2";
    private static final int VPN_PREFIX = 32;
    public static volatile String lastError = "";
    public static volatile boolean running = false;
    private static volatile ProxyVpn instance;
    private Thread drain;
    private ParcelFileDescriptor tun;

    @Override // android.app.Service
    public void onCreate() {
        super.onCreate();
        instance = this;
    }

    /**
     * 主界面直接把它掐掉：服务没来得及处理 ACTION_STOP 时用这个兜底。
     * @return 有没有抓到实例
     */
    public static boolean forceStop() {
        ProxyVpn p = instance;
        if (p == null) {
            running = false;
            return false;
        }
        try {
            p.stopVpn();
        } catch (Throwable unused) {
        }
        try {
            p.stopSelf();
        } catch (Throwable unused2) {
        }
        return true;
    }

    private void closeTun() {
        try {
            ParcelFileDescriptor parcelFileDescriptor = this.tun;
            if (parcelFileDescriptor != null) {
                parcelFileDescriptor.close();
            }
        } catch (Exception unused) {
        }
        this.tun = null;
    }

    static /* synthetic */ void lambda$startDrain$0(ParcelFileDescriptor parcelFileDescriptor) {
        try {
            FileInputStream fileInputStream = new FileInputStream(parcelFileDescriptor.getFileDescriptor());
            byte[] bArr = new byte[32768];
            while (running && fileInputStream.read(bArr) > 0) {
            }
        } catch (Exception unused) {
        }
    }

    private void startDrain() {
        final ParcelFileDescriptor parcelFileDescriptor = this.tun;
        if (parcelFileDescriptor == null) {
            return;
        }
        Thread thread = new Thread(new Runnable() { // from class: com.ledao.univ.ProxyVpn$$ExternalSyntheticLambda0
            @Override // java.lang.Runnable
            public final void run() {
                ProxyVpn.lambda$startDrain$0(parcelFileDescriptor);
            }
        }, "vpn-drain");
        this.drain = thread;
        thread.setDaemon(true);
        this.drain.start();
    }

    private void startVpn() {
        if (this.tun != null) {
            return;
        }
        if (!supported()) {
            lastError = "Android 版本低于 10，不支持 VPN 代理（请改用系统代理）";
            return;
        }
        try {
            VpnService.Builder builder = new VpnService.Builder();
            builder.setSession("乐跑测试助手");
            builder.addAddress(VPN_ADDR, VPN_PREFIX);
            builder.addDnsServer("8.8.8.8");
            builder.addRoute("0.0.0.0", 0);
            try {
                builder.addDisallowedApplication(getPackageName());
            } catch (Exception unused) {
            }
            builder.setHttpProxy(ProxyInfo.buildDirectProxy("127.0.0.1", LocalProxy.PORT));
            ParcelFileDescriptor establish = builder.establish();
            this.tun = establish;
            if (establish == null) {
                lastError = "establish() 返回 null（VPN 权限被拒绝？）";
                running = false;
            } else {
                running = true;
                startDrain();
            }
        } catch (Exception e) {
            lastError = String.valueOf(e);
            running = false;
            closeTun();
        }
    }

    public static boolean supported() {
        return Build.VERSION.SDK_INT >= 29;
    }

    @Override // android.app.Service
    public void onDestroy() {
        stopVpn();
        instance = null;
        super.onDestroy();
    }

    @Override // android.net.VpnService
    public void onRevoke() {
        stopVpn();
        super.onRevoke();
    }

    @Override // android.app.Service
    public int onStartCommand(Intent intent, int i, int i2) {
        if (intent == null || !ACTION_STOP.equals(intent.getAction())) {
            lastError = "";
            startVpn();
            return 1;
        }
        stopVpn();
        stopSelf();
        return 2;
    }

    public void stopVpn() {
        running = false;
        closeTun();
        Thread thread = this.drain;
        if (thread != null) {
            thread.interrupt();
            this.drain = null;
        }
    }
}
