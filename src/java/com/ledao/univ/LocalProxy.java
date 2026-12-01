package com.ledao.univ;

import android.content.Context;
import android.util.Base64;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.BindException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.security.KeyFactory;
import java.security.Principal;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.GZIPInputStream;
import javax.net.ssl.KeyManager;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509KeyManager;
import javax.net.ssl.X509TrustManager;

/* loaded from: classes.dex */
public class LocalProxy {
    private static final int BUF = 32768;
    private static volatile LocalProxy INSTANCE = null;
    public static final int PORT = 8899;
    private final Context ctx;
    private SSLContext mitmCtx;
    private final int port;
    private ServerSocket server;
    private volatile Sink sink;
    private volatile boolean running = false;
    private final ExecutorService pool = Executors.newCachedThreadPool();
    private final AtomicInteger conns = new AtomicInteger();
    private final AtomicInteger hits = new AtomicInteger();

    public interface Sink {

        /* renamed from: com.ledao.univ.LocalProxy$Sink$-CC, reason: invalid class name */
        public final /* synthetic */ class CC {
            public static void $default$onResp(Sink sink, String str, String str2, String str3) {
            }
        }

        boolean onHttp(String str, String str2, String str3);

        boolean onHttp2(String str, String str2, String str3, String str4);

        void onLog(String str);

        void onResp(String str, String str2, String str3);
    }

    public LocalProxy(Context context, int i, Sink sink) {
        this.ctx = context;
        this.port = i;
        this.sink = sink;
    }

    public static synchronized LocalProxy acquire(Context context, int i, Sink sink) throws Exception {
        synchronized (LocalProxy.class) {
            LocalProxy localProxy = INSTANCE;
            if (localProxy != null && localProxy.running && localProxy.port == i) {
                localProxy.sink = sink;
                localProxy.lg("[proxy] 复用已在监听的 127.0.0.1:" + i + "（端口占用自愈）");
                return localProxy;
            }
            if (localProxy != null) {
                try {
                    localProxy.stop();
                } catch (Throwable unused) {
                }
                INSTANCE = null;
            }
            LocalProxy localProxy2 = new LocalProxy(context.getApplicationContext(), i, sink);
            localProxy2.start();
            INSTANCE = localProxy2;
            return localProxy2;
        }
    }

    private SSLContext buildLooseClientContext() throws Exception {
        X509TrustManager x509TrustManager = new X509TrustManager() { // from class: com.ledao.univ.LocalProxy.2
            @Override // javax.net.ssl.X509TrustManager
            public void checkClientTrusted(X509Certificate[] x509CertificateArr, String str) {
            }

            @Override // javax.net.ssl.X509TrustManager
            public void checkServerTrusted(X509Certificate[] x509CertificateArr, String str) {
            }

            @Override // javax.net.ssl.X509TrustManager
            public X509Certificate[] getAcceptedIssuers() {
                return new X509Certificate[0];
            }
        };
        SSLContext sSLContext = SSLContext.getInstance("TLS");
        sSLContext.init(null, new TrustManager[]{x509TrustManager}, new SecureRandom());
        return sSLContext;
    }

    private SSLContext buildMitmContext() throws Exception {
        final PrivateKey loadPkcs8PrivateKey = loadPkcs8PrivateKey(readAsset("ledao-key.pem"));
        final X509Certificate loadCert = loadCert(readAsset("ledao-cert.pem"));
        X509KeyManager x509KeyManager = new X509KeyManager() { // from class: com.ledao.univ.LocalProxy.1
            @Override // javax.net.ssl.X509KeyManager
            public String chooseClientAlias(String[] strArr, Principal[] principalArr, Socket socket) {
                return null;
            }

            @Override // javax.net.ssl.X509KeyManager
            public String chooseServerAlias(String str, Principal[] principalArr, Socket socket) {
                return AppPrefs.NAME;
            }

            @Override // javax.net.ssl.X509KeyManager
            public X509Certificate[] getCertificateChain(String str) {
                return new X509Certificate[]{loadCert};
            }

            @Override // javax.net.ssl.X509KeyManager
            public String[] getClientAliases(String str, Principal[] principalArr) {
                return null;
            }

            @Override // javax.net.ssl.X509KeyManager
            public PrivateKey getPrivateKey(String str) {
                return loadPkcs8PrivateKey;
            }

            @Override // javax.net.ssl.X509KeyManager
            public String[] getServerAliases(String str, Principal[] principalArr) {
                return new String[]{AppPrefs.NAME};
            }
        };
        SSLContext sSLContext = SSLContext.getInstance("TLS");
        sSLContext.init(new KeyManager[]{x509KeyManager}, null, new SecureRandom());
        return sSLContext;
    }

    private static void close(Socket socket) {
        if (socket != null) {
            try {
                socket.close();
            } catch (Exception unused) {
            }
        }
    }

    private Socket connectReal(String str, int i) throws IOException {
        Socket socket = new Socket();
        socket.connect(new InetSocketAddress(str, i), 15000);
        return socket;
    }

    public static LocalProxy current() {
        return INSTANCE;
    }

    static String decodeMaybeGzip(byte[] bArr, boolean z) {
        if (z || (bArr.length > 2 && (bArr[0] & 255) == 31 && (bArr[1] & 255) == 139)) {
            try {
                GZIPInputStream gZIPInputStream = new GZIPInputStream(new ByteArrayInputStream(bArr));
                ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
                byte[] bArr2 = new byte[8192];
                while (true) {
                    int read = gZIPInputStream.read(bArr2);
                    if (read <= 0) {
                        break;
                    }
                    byteArrayOutputStream.write(bArr2, 0, read);
                }
                gZIPInputStream.close();
                bArr = byteArrayOutputStream.toByteArray();
            } catch (Exception unused) {
            }
        }
        try {
            return new String(bArr, "UTF-8");
        } catch (Exception unused2) {
            return "";
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* renamed from: handle, reason: merged with bridge method [inline-methods] */
    public void m6lambda$start$1$comledaotesterLocalProxy(Socket socket) {
        // jadx 把局部变量一律提到方法开头且不带初值，javac 的"明确赋值"分析过不去。
        // 补默认值对真实路径完全等价（每条路径都会先赋值再用）。
        Socket socket2 = null;
        LocalProxy localProxy = null;
        String str = null;
        InputStream inputStream = null;
        OutputStream outputStream = null;
        String readLine = null;
        StringBuilder sb = null;
        String str2 = null;
        Socket socket3 = null;
        String[] strArr = null;
        int i = 0;
        LocalProxy localProxy2 = null;
        SSLSocket sSLSocket = null;
        SSLSocket sSLSocket2 = null;
        String str3 = null;
        try {
            try {
                try {
                    socket.setSoTimeout(60000);
                    try {
                        inputStream = socket.getInputStream();
                        str = null;
                        try {
                            outputStream = socket.getOutputStream();
                            readLine = readLine(inputStream);
                        } catch (Exception e) {
                            socket2 = socket;
                            localProxy = this;
                            str3 = str;
                            localProxy.lg("[proxy] 处理异常(" + str3 + "): " + String.valueOf(e));
                            close(socket2);
                        }
                        try {
                        } catch (Exception e2) {
                            Exception e = e2;
                            socket2 = socket;
                            str3 = str;
                            localProxy = this;
                            localProxy.lg("[proxy] 处理异常(" + str3 + "): " + String.valueOf(e));
                            close(socket2);
                        }
                    } catch (Exception e3) {
                        Exception e = e3;
                        socket2 = socket;
                        str = null;
                    }
                } catch (Exception e4) {
                    Exception e = e4;
                    socket2 = socket;
                }
                if (readLine == null) {
                    close(socket);
                    close(socket);
                    return;
                }
                String[] split = readLine.split(" ");
                if (split.length < 2) {
                    close(socket);
                    close(socket);
                    return;
                }
                int i2 = 0;
                String str4 = split[0];
                String str5 = split[1];
                StringBuilder sb2 = new StringBuilder();
                while (true) {
                    String readLine2 = readLine(inputStream);
                    if (readLine2 == null || readLine2.length() <= 0) {
                        break;
                    }
                    sb2.append(readLine2);
                    sb2.append("\r\n");
                }
                if ("CONNECT".equalsIgnoreCase(str4)) {
                    str = str5.split(":")[0].toLowerCase(Locale.US);
                    try {
                        i = Integer.parseInt(str5.split(":")[1]);
                    } catch (Exception unused) {
                        i = 443;
                    }
                    if (!isTarget(str)) {
                        localProxy2 = this;
                        try {
                            localProxy2.tunnel(socket, inputStream, outputStream, str, i);
                            close(socket);
                            return;
                        } catch (Exception e5) {
                            Exception e = e5;
                            socket2 = socket;
                            localProxy = localProxy2;
                            str3 = str;
                            localProxy.lg("[proxy] 处理异常(" + str3 + "): " + String.valueOf(e));
                            close(socket2);
                        } catch (Throwable th) {
                            socket2 = socket;
                            close(socket2);
                            throw th;
                        }
                    }
                    localProxy2 = this;
                    socket2 = socket;
                    try {
                        try {
                            outputStream.write("HTTP/1.1 200 Connection Established\r\n\r\n".getBytes("UTF-8"));
                            outputStream.flush();
                            sSLSocket = (SSLSocket) localProxy2.mitmCtx.getSocketFactory().createSocket(socket2, str, i, false);
                            sSLSocket.setUseClientMode(false);
                            sSLSocket.setSoTimeout(60000);
                            sSLSocket.startHandshake();
                            localProxy2.lg("[proxy] 中间人已解密 " + str);
                            sSLSocket2 = (SSLSocket) localProxy2.buildLooseClientContext().getSocketFactory().createSocket(localProxy2.connectReal(str, i), str, i, true);
                            sSLSocket2.setSoTimeout(60000);
                            sSLSocket2.startHandshake();
                            try {
                                localProxy2.serveHttp(sSLSocket.getInputStream(), sSLSocket.getOutputStream(), sSLSocket2.getInputStream(), sSLSocket2.getOutputStream(), str);
                                localProxy = localProxy2;
                                str = str;
                            } catch (Exception e6) {
                                Exception e = e6;
                                localProxy = localProxy2;
                                str = str;
                            }
                        } catch (Exception e7) {
                            Exception e = e7;
                            localProxy = localProxy2;
                            str3 = str;
                            localProxy.lg("[proxy] 处理异常(" + str3 + "): " + String.valueOf(e));
                            close(socket2);
                        }
                        try {
                            close(sSLSocket);
                            close(sSLSocket2);
                            close(socket2);
                            return;
                        } catch (Exception e8) {
                            Exception e = e8;
                            str3 = str;
                            localProxy.lg("[proxy] 处理异常(" + str3 + "): " + String.valueOf(e));
                            close(socket2);
                        }
                    } catch (Throwable th2) {
                        Throwable th = th2;
                        close(socket2);
                        throw th;
                    }
                }
                socket2 = socket;
                localProxy = this;
                try {
                    URL url = new URL(str5);
                    str = url.getHost().toLowerCase(Locale.US);
                    int port = url.getPort() > 0 ? url.getPort() : 80;
                    String[] split2 = sb2.toString().split("\r\n");
                    int length = split2.length;
                    int i3 = -1;
                    boolean z = false;
                    while (true) {
                        sb = sb2;
                        if (i2 >= length) {
                            break;
                        }
                        int i4 = i2;
                        String str6 = split2[i4];
                        int i5 = length;
                        String lowerCase = str6.toLowerCase(Locale.US);
                        if (lowerCase.startsWith("content-length:")) {
                            try {
                                i3 = Integer.parseInt(str6.substring(str6.indexOf(58) + 1).trim());
                            } catch (Exception unused2) {
                            }
                        } else if (lowerCase.startsWith("transfer-encoding:") && lowerCase.contains("chunked")) {
                            z = true;
                        }
                        i2 = i4 + 1;
                        sb2 = sb;
                        length = i5;
                    }
                    byte[] bArr = new byte[0];
                    if (z) {
                        bArr = readChunkedBody(inputStream);
                    } else {
                        int i6 = i3;
                        if (i6 > 0) {
                            bArr = readN(inputStream, i6);
                        }
                    }
                    if (isTarget(str) && bArr.length > 0) {
                        try {
                            String str7 = new String(bArr, "UTF-8");
                            if (str7.length() > 0) {
                                localProxy.http2(str, str4 + " " + str5, str7, sb.toString());
                            }
                        } catch (Exception unused3) {
                        }
                    }
                    Socket socket4 = new Socket();
                    socket4.connect(new InetSocketAddress(str, port), 15000);
                    int i7 = 0;
                    try {
                        socket4.setSoTimeout(0);
                    } catch (Exception unused4) {
                    }
                    String path = url.getPath();
                    if (url.getQuery() != null) {
                        str2 = "?" + url.getQuery();
                    } else {
                        str2 = "";
                    }
                    String str8 = path + str2;
                    OutputStream outputStream2 = socket4.getOutputStream();
                    StringBuilder sb3 = new StringBuilder();
                    sb3.append(str4);
                    sb3.append(' ');
                    sb3.append(str8);
                    sb3.append(" HTTP/1.1\r\n");
                    String[] split3 = sb.toString().split("\r\n");
                    int length2 = split3.length;
                    while (i7 < length2) {
                        String str9 = split3[i7];
                        if (str9.trim().isEmpty()) {
                            socket3 = socket4;
                            strArr = split3;
                        } else {
                            socket3 = socket4;
                            String lowerCase2 = str9.toLowerCase(Locale.US);
                            strArr = split3;
                            if (!lowerCase2.startsWith("proxy-connection:") && !lowerCase2.startsWith("connection:") && !lowerCase2.startsWith("transfer-encoding:") && !lowerCase2.startsWith("content-length:")) {
                                sb3.append(str9);
                                sb3.append("\r\n");
                            }
                        }
                        i7++;
                        socket4 = socket3;
                        split3 = strArr;
                    }
                    Socket socket5 = socket4;
                    if (bArr.length > 0) {
                        sb3.append("Content-Length: ");
                        sb3.append(bArr.length);
                        sb3.append("\r\n");
                    }
                    sb3.append("Connection: close\r\n\r\n");
                    outputStream2.write(sb3.toString().getBytes("UTF-8"));
                    if (bArr.length > 0) {
                        outputStream2.write(bArr);
                    }
                    outputStream2.flush();
                    relay(socket5.getInputStream(), outputStream);
                    close(socket2);
                    close(socket5);
                } catch (Exception unused5) {
                    str3 = str;
                    try {
                        close(socket2);
                    } catch (Exception e9) {
                        Exception e = e9;
                        localProxy.lg("[proxy] 处理异常(" + str3 + "): " + String.valueOf(e));
                        close(socket2);
                    }
                }
                close(socket2);
            } catch (Throwable th3) {
                Throwable th = th3;
                socket2 = socket;
            }
        } catch (Throwable th4) {
            Throwable th = th4;
        }
    }

    private boolean http(String str, String str2, String str3) {
        Sink sink = this.sink;
        if (sink == null) {
            return false;
        }
        try {
            return sink.onHttp(str, str2, str3);
        } catch (Throwable unused) {
            return false;
        }
    }

    private boolean http2(String str, String str2, String str3, String str4) {
        Sink sink = this.sink;
        if (sink == null) {
            return false;
        }
        try {
            return sink.onHttp2(str, str2, str3, str4);
        } catch (Throwable unused) {
            return false;
        }
    }

    private static boolean isTarget(String str) {
        if (str != null) {
            return str.endsWith(".lptiyu.com") || str.equals("lptiyu.com");
        }
        return false;
    }

    static /* synthetic */ void lambda$tunnel$0(InputStream inputStream, Socket socket, Socket socket2) {
        try {
            relay(inputStream, socket.getOutputStream());
        } catch (Exception unused) {
        } finally {
            close(socket);
            close(socket2);
        }
    }

    static /* synthetic */ void lambda$tunnel$1(Socket socket, OutputStream outputStream, Socket socket2) {
        try {
            relay(socket.getInputStream(), outputStream);
        } catch (Exception unused) {
        } finally {
            close(socket);
            close(socket2);
        }
    }

    private void lg(String str) {
        Sink sink = this.sink;
        if (sink == null) {
            return;
        }
        try {
            sink.onLog(str);
        } catch (Throwable unused) {
        }
    }

    public static boolean listening() {
        LocalProxy localProxy = INSTANCE;
        return localProxy != null && localProxy.running;
    }

    private static X509Certificate loadCert(String str) throws Exception {
        return (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(str.getBytes("UTF-8")));
    }

    private static PrivateKey loadPkcs8PrivateKey(String str) throws Exception {
        return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(pemBody(str, "PRIVATE KEY")));
    }

    private static byte[] pemBody(String str, String str2) {
        String str3 = "-----BEGIN " + str2 + "-----";
        int indexOf = str.indexOf(str3);
        int indexOf2 = str.indexOf("-----END " + str2 + "-----");
        if (indexOf < 0 || indexOf2 < 0) {
            return null;
        }
        return Base64.decode(str.substring(indexOf + str3.length(), indexOf2).replaceAll("\\s", ""), 0);
    }

    private String readAsset(String str) throws IOException {
        InputStream open = this.ctx.getAssets().open(str);
        try {
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            byte[] bArr = new byte[8192];
            while (true) {
                int read = open.read(bArr);
                if (read <= 0) {
                    return new String(byteArrayOutputStream.toByteArray(), "UTF-8");
                }
                byteArrayOutputStream.write(bArr, 0, read);
            }
        } finally {
            open.close();
        }
    }

    private static byte[] readChunkedBody(InputStream inputStream) throws IOException {
        String readLine;
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        while (true) {
            String readLine2 = readLine(inputStream);
            if (readLine2 == null) {
                break;
            }
            String trim = readLine2.trim();
            if (!trim.isEmpty()) {
                try {
                    int parseInt = Integer.parseInt(trim.split(";")[0].trim(), 16);
                    if (parseInt == 0) {
                        do {
                            readLine = readLine(inputStream);
                            if (readLine == null) {
                                break;
                            }
                        } while (readLine.length() > 0);
                    } else {
                        byte[] readN = readN(inputStream, parseInt);
                        byteArrayOutputStream.write(readN, 0, readN.length);
                        readLine(inputStream);
                    }
                } catch (Exception unused) {
                }
            }
        }
        return byteArrayOutputStream.toByteArray();
    }

    private static String readLine(InputStream inputStream) throws IOException {
        int read;
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        do {
            read = inputStream.read();
            if (read == -1 || read == 10) {
                break;
            }
            if (read != 13) {
                byteArrayOutputStream.write(read);
            }
        } while (byteArrayOutputStream.size() <= 65536);
        if (read == -1 && byteArrayOutputStream.size() == 0) {
            return null;
        }
        return new String(byteArrayOutputStream.toByteArray(), "ISO-8859-1");
    }

    private static byte[] readN(InputStream inputStream, int i) throws IOException {
        byte[] bArr = new byte[i];
        int i2 = 0;
        while (i2 < i) {
            int read = inputStream.read(bArr, i2, i - i2);
            if (read < 0) {
                break;
            }
            i2 += read;
        }
        if (i2 == i) {
            return bArr;
        }
        byte[] bArr2 = new byte[i2];
        System.arraycopy(bArr, 0, bArr2, 0, i2);
        return bArr2;
    }

    private static byte[] readUntilClose(InputStream inputStream, int i) {
        try {
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            long currentTimeMillis = System.currentTimeMillis() + i;
            while (System.currentTimeMillis() < currentTimeMillis && byteArrayOutputStream.size() < 8192) {
                if (inputStream.available() > 0) {
                    int read = inputStream.read();
                    if (read < 0) {
                        break;
                    }
                    byteArrayOutputStream.write(read);
                } else {
                    Thread.sleep(20L);
                }
            }
            return byteArrayOutputStream.toByteArray();
        } catch (Exception unused) {
            return new byte[0];
        }
    }

    /**
     * chunked 回包：**每一块的数据都要原样搬过去**。
     * 老实现只搬了块头、没搬数据 → 客户端一直等 body（步道乐跑就是卡在「加载中…」＋「服务器开了点小差」）。
     */
    private static void relayChunked(InputStream in, OutputStream out) throws IOException {
        while (true) {
            String sizeLine = readLine(in);
            if (sizeLine == null) {
                return;
            }
            out.write((sizeLine + "\r\n").getBytes("UTF-8"));
            int n;
            try {
                n = Integer.parseInt(sizeLine.trim().split(";")[0], 16);
            } catch (Exception unused) {
                return;
            }
            if (n <= 0) {
                /* 结束块：后面可能还有 trailer，一路搬到空行为止 */
                while (true) {
                    String trailer = readLine(in);
                    if (trailer == null) {
                        return;
                    }
                    out.write((trailer + "\r\n").getBytes("UTF-8"));
                    if (trailer.length() == 0) {
                        out.flush();
                        return;
                    }
                }
            }
            out.write(readN(in, n));
            out.write("\r\n".getBytes("UTF-8"));
            readLine(in);
        }
    }

    private static void relay(InputStream inputStream, OutputStream outputStream) throws IOException {
        byte[] bArr = new byte[BUF];
        while (true) {
            int read = inputStream.read(bArr);
            if (read <= 0) {
                return;
            }
            outputStream.write(bArr, 0, read);
            outputStream.flush();
        }
    }

    private void resp(String str, String str2, String str3) {
        Sink sink = this.sink;
        if (sink == null) {
            return;
        }
        try {
            sink.onResp(str, str2, str3);
        } catch (Throwable unused) {
        }
    }

    /* JADX WARN: Removed duplicated region for block: B:110:0x0270 A[LOOP:4: B:101:0x0205->B:110:0x0270, LOOP_END] */
    /* JADX WARN: Removed duplicated region for block: B:111:0x0240 A[SYNTHETIC] */
    /* JADX WARN: Removed duplicated region for block: B:122:0x02b0  */
    /* JADX WARN: Removed duplicated region for block: B:125:0x02b6 A[SYNTHETIC] */
    /* JADX WARN: Removed duplicated region for block: B:158:0x02b5 A[EDGE_INSN: B:158:0x02b5->B:159:0x02b5 BREAK  A[LOOP:0: B:2:0x000c->B:124:0x000c], SYNTHETIC] */
    /* JADX WARN: Removed duplicated region for block: B:161:0x0141  */
    /* JADX WARN: Removed duplicated region for block: B:44:0x00d1  */
    /* JADX WARN: Removed duplicated region for block: B:63:0x0156  */
    /* JADX WARN: Removed duplicated region for block: B:66:0x0164  */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
    */
    private void serveHttp(InputStream inputStream, OutputStream outputStream, InputStream inputStream2, OutputStream outputStream2, String str) throws IOException {
        String readLine = null;
        String str2 = null;
        StringBuilder sb = null;
        String readLine2 = null;
        boolean z = false;
        LocalProxy localProxy = null;
        int i = 0;
        int i2 = 0;
        LocalProxy localProxy2 = this;
        OutputStream outputStream3 = outputStream2;
        while (localProxy2.running && (readLine = readLine(inputStream)) != null) {
            if (!readLine.trim().isEmpty()) {
                StringBuilder sb2 = new StringBuilder();
                int i3 = -1;
                boolean z2 = false;
                while (true) {
                    String readLine3 = readLine(inputStream);
                    str2 = "content-length:";
                    if (readLine3 == null || readLine3.length() <= 0) {
                        break;
                    }
                    boolean z3 = z2;
                    String lowerCase = readLine3.toLowerCase(Locale.US);
                    if (lowerCase.startsWith("content-length:")) {
                        try {
                            i3 = Integer.parseInt(readLine3.split(":")[1].trim());
                        } catch (Exception unused) {
                        }
                    }
                    z = (lowerCase.startsWith("transfer-encoding:") && lowerCase.contains("chunked")) ? true : z3;
                    if (!lowerCase.startsWith("proxy-connection:")) {
                        sb2.append(readLine3);
                        sb2.append("\r\n");
                    }
                    z2 = z;
                }
                boolean z4 = z2;
                byte[] bArr = new byte[0];
                if (z4) {
                    bArr = readChunkedBody(inputStream);
                } else if (i3 > 0) {
                    bArr = readN(inputStream, i3);
                }
                try {
                    String str3 = new String(bArr, "UTF-8");
                    if (str3.length() <= 0 || str == null) {
                        sb = sb2;
                    } else {
                        sb = sb2;
                        try {
                            localProxy2.hits.incrementAndGet();
                            localProxy2.http2(str, readLine, str3, sb.toString());
                        } catch (Exception unused2) {
                            outputStream3.write((readLine + "\r\n").getBytes("UTF-8"));
                            if (z4) {
                            }
                            outputStream3.write("\r\n".getBytes("UTF-8"));
                            if (bArr.length > 0) {
                            }
                            outputStream3.flush();
                            readLine2 = readLine(inputStream2);
                            if (readLine2 != null) {
                            }
                        }
                    }
                } catch (Exception unused3) {
                    sb = sb2;
                }
                outputStream3.write((readLine + "\r\n").getBytes("UTF-8"));
                if (z4) {
                    outputStream3.write(sb.toString().getBytes("UTF-8"));
                } else {
                    String[] split = sb.toString().split("\r\n");
                    int length = split.length;
                    int i4 = 0;
                    while (i4 < length) {
                        int i5 = i4;
                        String str4 = split[i5];
                        if (str4.trim().isEmpty()) {
                            i2 = length;
                        } else {
                            i2 = length;
                            if (!str4.toLowerCase(Locale.US).startsWith("transfer-encoding:") && !str4.toLowerCase(Locale.US).startsWith("content-length:")) {
                                outputStream3.write((str4 + "\r\n").getBytes("UTF-8"));
                            }
                        }
                        i4 = i5 + 1;
                        length = i2;
                    }
                    outputStream3.write(("Content-Length: " + bArr.length + "\r\n").getBytes("UTF-8"));
                }
                outputStream3.write("\r\n".getBytes("UTF-8"));
                if (bArr.length > 0) {
                    outputStream3.write(bArr);
                }
                outputStream3.flush();
                readLine2 = readLine(inputStream2);
                if (readLine2 != null) {
                    break;
                }
                StringBuilder sb3 = new StringBuilder();
                boolean z5 = false;
                int i6 = -1;
                boolean z6 = false;
                while (true) {
                    String readLine4 = readLine(inputStream2);
                    if (readLine4 == null || readLine4.length() <= 0) {
                        break;
                    }
                    String lowerCase2 = readLine4.toLowerCase(Locale.US);
                    if (lowerCase2.startsWith(str2)) {
                        try {
                            i6 = Integer.parseInt(readLine4.split(":")[1].trim());
                        } catch (Exception unused4) {
                        }
                    }
                    if (lowerCase2.startsWith("transfer-encoding:") && lowerCase2.contains("chunked")) {
                        z6 = true;
                    }
                    String str5 = str2;
                    if (lowerCase2.startsWith("content-encoding:") && lowerCase2.contains("gzip")) {
                        z5 = true;
                    }
                    if (!lowerCase2.startsWith("connection:")) {
                        sb3.append(readLine4);
                        sb3.append("\r\n");
                    }
                    str2 = str5;
                }
                z = !z6 && i6 < 0;
                outputStream.write((readLine2 + "\r\n").getBytes("UTF-8"));
                outputStream.write(sb3.toString().getBytes("UTF-8"));
                outputStream.write((z ? "Connection: close\r\n\r\n" : "Connection: keep-alive\r\n\r\n").getBytes("UTF-8"));
                outputStream.flush();
                if (z6) {
                    relayChunked(inputStream2, outputStream);
                    return;
                }
                {
                    if (i6 > 0) {
                        byte[] readN = readN(inputStream2, i6);
                        outputStream.write(readN);
                        if (str != null) {
                            try {
                                if (str.contains("lptiyu")) {
                                    String decodeMaybeGzip = decodeMaybeGzip(readN, z5);
                                    localProxy = this;
                                    try {
                                        localProxy.resp(str, readLine, decodeMaybeGzip);
                                    } catch (Exception unused7) {
                                        outputStream.flush();
                                        if (z) {
                                        }
                                    }
                                }
                            } catch (Exception unused8) {
                                localProxy = this;
                            }
                        }
                    } else {
                        localProxy = this;
                        if (z) {
                            relay(inputStream2, outputStream);
                        }
                    }
                    outputStream.flush();
                    if (z) {
                        return;
                    }
                    localProxy2 = localProxy;
                    outputStream3 = outputStream2;
                }
                localProxy = this;
                outputStream.flush();
                if (z) {
                }
            }
        }
    }

    public static synchronized void shutdown() {
        synchronized (LocalProxy.class) {
            LocalProxy localProxy = INSTANCE;
            INSTANCE = null;
            if (localProxy != null) {
                try {
                    localProxy.stop();
                } catch (Throwable unused) {
                }
            }
        }
    }

    private void tunnel(final Socket socket, final InputStream inputStream, final OutputStream outputStream, String str, int i) throws IOException {
        final Socket socket2 = new Socket();
        socket2.connect(new InetSocketAddress(str, i), 15000);
        try {
            socket.setSoTimeout(0);
        } catch (Exception unused) {
        }
        try {
            socket2.setSoTimeout(0);
        } catch (Exception unused2) {
        }
        outputStream.write("HTTP/1.1 200 Connection Established\r\n\r\n".getBytes("UTF-8"));
        outputStream.flush();
        this.pool.execute(new Runnable() { // from class: com.ledao.univ.LocalProxy$$ExternalSyntheticLambda0
            @Override // java.lang.Runnable
            public final void run() {
                LocalProxy.lambda$tunnel$0(inputStream, socket2, socket);
            }
        });
        this.pool.execute(new Runnable() { // from class: com.ledao.univ.LocalProxy$$ExternalSyntheticLambda1
            @Override // java.lang.Runnable
            public final void run() {
                LocalProxy.lambda$tunnel$1(socket2, outputStream, socket);
            }
        });
    }

    public int getHits() {
        return this.hits.get();
    }

    public int getPort() {
        return this.port;
    }

    public boolean isRunning() {
        return this.running;
    }

    /* renamed from: lambda$start$0$com-ledao-tester-LocalProxy, reason: not valid java name */
    /* synthetic */ void m5lambda$start$0$comledaotesterLocalProxy() {
        while (this.running) {
            try {
                final Socket accept = this.server.accept();
                this.conns.incrementAndGet();
                this.pool.execute(new Runnable() { // from class: com.ledao.univ.LocalProxy$$ExternalSyntheticLambda3
                    @Override // java.lang.Runnable
                    public final void run() {
                        LocalProxy.this.m6lambda$start$1$comledaotesterLocalProxy(accept);
                    }
                });
            } catch (IOException e) {
                if (this.running) {
                    lg("[proxy] accept 异常: " + String.valueOf(e));
                }
            }
        }
    }

    public void setSink(Sink sink) {
        this.sink = sink;
    }

    public void start() throws Exception {
        this.mitmCtx = buildMitmContext();
        ServerSocket serverSocket = new ServerSocket();
        this.server = serverSocket;
        serverSocket.setReuseAddress(true);
        try {
            this.server.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), this.port), 100);
            this.running = true;
            this.pool.execute(new Runnable() { // from class: com.ledao.univ.LocalProxy$$ExternalSyntheticLambda2
                @Override // java.lang.Runnable
                public final void run() {
                    LocalProxy.this.m5lambda$start$0$comledaotesterLocalProxy();
                }
            });
            lg("[proxy] 已启动，监听 127.0.0.1:" + this.port);
        } catch (BindException e) {
            throw new IllegalStateException("端口 " + this.port + " 被占用（EADDRINUSE）。通常是上一轮抓包没退干净 —— 已尝试自愈，若仍失败请「强制停止」本应用后重开。", e);
        }
    }

    public void stop() {
        this.running = false;
        try {
            ServerSocket serverSocket = this.server;
            if (serverSocket != null) {
                serverSocket.close();
            }
        } catch (Exception unused) {
        }
        this.pool.shutdownNow();
    }
}
