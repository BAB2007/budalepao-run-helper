package com.ledao.univ;

import android.content.Context;
import com.ledao.univ.Ledao;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.Thread;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

/* loaded from: classes.dex */
public final class Err {
    private static volatile Context appCtx = null;
    private static volatile boolean installed = false;

    private Err() {
    }

    public static String[] advise(String str) {
        if (str == null) {
            str = "";
        }
        /* ★ v5.0.21：服务端「非法请求4」（status=0）—— 用户 2026-11-30 反馈的多校区学校跑完就撞这句。
           这类错误不是配速 / 里程 / 文件格式的事，是「这一场上报的数据跟服务端手上的那条跑区对不上」。
           以前落到最底下那句「再点一次试试」，用户只能反复重跑。 */
        if (str.contains("非法请求")) {
            return new String[]{"服务端不认这次上报（非法请求）",
                    "跑是跑完了，但服务端把这一场的数据判成「非法请求」——它没把这次当成一条合法记录。\n"
                            + "这句话跟配速、里程、文件格式都无关，最常见的是「点位对不上」：\n"
                            + "· 这一场报上去的打卡点里，混进了不属于本场这条跑区的点（多校区学校最容易碰到：服务端会把别条跑区的点一起塞进点表）\n"
                            + "· 起点或轨迹跑出了本场跑区范围（服务端自己还会再判一次）",
                    "① 回主界面 →「🗺 路线规划」→ 点右上角「🔄 刷新点」，让点表按本场这条跑区重取一遍\n"
                            + "② 看规划页抬头那句「本次跑区」是不是你要跑的那个；点表里混进来的别条跑区的点，这一版会自动剔掉\n"
                            + "③ 线要整个画在绿框里面（出框会被判非法），再点保存\n"
                            + "④ 回去重跑一次\n"
                            + "还是这句的话：点「复制日志」发到 QQ 3855962053 —— 日志里有这一场实际报上去的每个字段。"};
        }
        if (str.contains("上传数据失败") || str.contains("\"status\":100")) {
            return new String[]{"这次没算数（服务端拒收）", "服务端回的是「上传数据失败」——它没把这次上传当成一条有效记录。\n最常见的三种原因：\n· 这场跑步的登记令牌过期了（中途停太久再接着跑最容易碰到）\n· 上传的三段文件（轨迹 / 截图 / 陀螺仪）有一段落空\n· 服务端那头刚好在抽风", "再点一次「▶ 开始跑步」重跑一遍就行 —— 路线、里程、配速都会重新生成。\n如果连着两三次都是这句话：点下面的「复制日志」，把日志发到 QQ 3855962053。"};
        }
        if (str.contains("人脸照片验证不合格") || str.contains("\"status\":59")) {
            return new String[]{"这次没算数（人脸核验没通过）", "跑完了，但服务端说这一场的人脸核验链不完整 —— 它回的是「人脸照片验证不合格」。这条「跟轨迹、配速、打卡点都没关系」，别去改那些。", "先看一眼首页那两颗键（这一场要验两次脸，各用一张）：\n· 「🧑 跑前人脸识别」—— 起跑前那次用的\n· 「🧑 跑中人脸识别」—— 中途那次用的\n哪张没设就补哪张，而且两张必须是不一样的两张照片；\n背景一定要在户外（照片是整张存进服务端、会人工审查的）。\n补好再重跑一次。"};
        }
        if (str.contains("打卡次数过少") || str.contains("\"status\":8")) {
            return new String[]{"这次没算数（打卡点没跑到）", "服务端按本校规则数打卡点（这所学校要求几个就是几个，不是固定 2 个），这次它数出来不够。\n多半是中途网络断了，打卡上报没发出去。", "重跑一次即可（每次开跑服务端都会重新指派本场的打卡点，路线会自动从那些点旁边过）。"};
        }
        if ((str.contains("102") && str.contains("其他手机登录")) || str.contains("\"status\":102")) {
            return new String[]{"账号在别处登录了，会话被顶掉", "步道乐跑是「单会话」登录：它自己在后台刷了一次令牌，我们手上这份就作废了（服务端原话「该账号已在其他手机登录」）。\n继续跑下去也没用 —— 后面每一个请求都会被拒。", "① 点「📲 提取令牌」重新抓一次身份（会自己打开步道乐跑，全自动）\n② 抓完再点「▶ 开始跑步」\n★ 跑步期间不要同时打开步道乐跑，一开就会把会话抢走。"};
        }
        if (str.contains("\"status\":101") || str.contains("登录失效") || str.contains("登录已过期")) {
            return new String[]{"登录状态失效了", "服务端说这份身份已经过期（status=101）。", "点「📲 提取令牌」重新抓一次身份，再点「▶ 开始跑步」。"};
        }
        if (str.contains("拿不到 OSS STS") || str.contains("OSS 凭证")) {
            return new String[]{"上传通道没打开", "上传轨迹需要一个临时凭证（OSS STS），服务端这次没给。\n一般是网络不稳，或者会话刚好在这时候到期。", "重跑一次；如果每次都在这里失败，先点「📲 提取令牌」换一份身份。"};
        }
        if (str.contains("HTTP 4") || str.contains("HTTP 5") || str.contains("HTTP 0") || str.contains("HTTP -1")) {
            return new String[]{"文件上传失败（网络）", "轨迹 / 截图 / 陀螺仪有一段没传上去：" + oneLine(str) + "\n这是网络层的事，不是跑步数据本身的问题。", "① 确认手机能上网（如果开着 VPN 或代理，先关掉）\n② 再点一次「▶ 开始跑步」重跑一遍\n换 Wi-Fi 或换流量再试，通常就好了。"};
        }
        if (str.contains("SocketTimeout") || str.contains("UnknownHost") || str.contains("ConnectException") || str.contains("SocketException")) {
            return new String[]{"连不上服务器", oneLine(str) + "\n手机没网、或者网络被切走了。", "① 确认手机能上网（开关一次飞行模式，或者换个 Wi-Fi）\n② 再点一次「▶ 开始跑步」重跑一遍\n如果开了 VPN / 代理，先关掉再试。"};
        }
        if (str.contains("未找到跑区")) {
            return new String[]{"没找到你的跑区", "服务端返回的跑区列表里，没有一条的 school_id 跟你身份里的对得上。", "点「📲 提取令牌」重新抓一次；如果这个身份是从别的手机弄过来的，那台机的学校跟这台不一样就会这样。"};
        }
        if (str.contains("跑前人脸核验没通过")) {
            return new String[]{"人脸核验没通过", str, "点首页「🧑 跑前人脸识别」重新设一张跑前的正脸照（光线足、脸占满画面），然后重跑。"};
        }
        if (str.contains("轨迹序列化")) {
            return new String[]{"轨迹整理失败（本机的问题）", str + "\n这一段是纯本机计算，跟网络和服务端都无关。", "点「复制日志」发给开发者 QQ 3855962053。"};
        }
        if (!str.contains("异常:") && !str.contains("异常：")) {
            return str.contains("已手动停止") ? new String[]{"已停止", "你点了「停止跑步」，这一场没有生成记录。", "想重跑就再点一次「▶ 开始跑步」。"} : new String[]{"这一场没成功", oneLine(str), "再点一次「▶ 开始跑步」试试。\n如果每次都一样：点下面的「复制日志」，把日志发到 QQ 3855962053。"};
        }
        return new String[]{"跑步中途出错了，已经停下", "出错位置的原始描述是：\n" + oneLine(str).replace(": null", "") + "\n（这一行也写进了日志，开发者按它就能定位到具体哪一步。）", "先原样再点一次「▶ 开始跑步」试试 —— 有些错误是服务端偶发的，重跑就好。\n如果每次都停在同一个地方，点下面的「复制日志」把日志发到 QQ 3855962053。"};
    }

    public static String[] crashSummary(Context context) {
        try {
            File file = new File(context.getFilesDir(), "crash.txt");
            if (file.exists() && file.length() != 0) {
                byte[] bArr = new byte[(int) Math.min(file.length(), MiniWindow.RUN_STALE_MARGIN_MS)];
                FileInputStream fileInputStream = new FileInputStream(file);
                int read = fileInputStream.read(bArr);
                fileInputStream.close();
                String str = new String(bArr, 0, Math.max(0, read), "UTF-8");
                int lastIndexOf = str.lastIndexOf("══════");
                if (lastIndexOf >= 0) {
                    str = str.substring(lastIndexOf);
                }
                String[] split = str.split("\n");
                ArrayList arrayList = new ArrayList();
                arrayList.add("⚠ 上次运行崩溃过 —— 以下是崩溃记录（完整记录在 files/crash.txt）");
                for (String str2 : split) {
                    if (str2.trim().length() != 0) {
                        arrayList.add("   " + str2.trim());
                        if (arrayList.size() >= 14) {
                            break;
                        }
                    }
                }
                arrayList.add("   （本行之后不再重复提示；下次崩溃会重新记录）");
                file.renameTo(new File(context.getFilesDir(), "crash.old.txt"));
                return (String[]) arrayList.toArray(new String[0]);
            }
            return new String[]{"上次运行：无崩溃记录 ✔"};
        } catch (Throwable th) {
            return new String[]{"上次运行：崩溃记录读取失败（" + hint(th) + "）"};
        }
    }

    public static String faceAdvice(int i, String str) {
        if (str == null) {
            str = "";
        }
        return (i != -1 || str.length() <= 0) ? (i == -1 || str.length() == 0 || str.contains("未拍到完整人脸")) ? "点首页那颗「🧑 跑前人脸识别」重新选一张：\n· 正脸、光线足、背景是户外（跑步数据会人工审查，室内一眼就露馅）\n· 脸要占满画面（别用全身照或远景）\n· 它和「跑中人脸识别」那张必须不一样\n选完再点「▶ 开始跑步」。" : (str.contains("请稍后重试") || str.contains("系统错误")) ? "这次不用换照片（换了也没用）。等十几分钟再点一次「▶ 开始跑步」，服务端缓过来就好了。\n如果一整天都是这句话，点「复制日志」发到 QQ 3855962053 让开发者看看。" : "点首页那颗「🧑 跑前人脸识别」换一张正脸照（户外、光线足），再点「▶ 开始跑步」。" : "别再选刚才那一张（再选一次还是同一个文件，结果一样）。\n① 点首页「🧑 跑前人脸识别」（或「跑中」那颗）→ 选完点「预览这张」→「🔧 试试修复这张」：尾部有 0 填充的会无损裁掉（图片本体一个字节不动），缺结尾标记的会按能解出来的部分重编码\n② 那里还有「↩ 用回上次通过核验的那张」—— 上次服务端认过的照片留着备份\n③ 换相册里另一张正脸近照；如果这张是从云端 / 网盘 / 微信 / QQ 来的，先在相册里打开确认能看到一张完整的脸、再「另存为」一份选它\n④ 要是每张都这样，点「复制日志」发到 QQ 3855962053 让开发者看看";
    }

    public static String faceReason(int i, String str) {
        if (str == null) {
            str = "";
        }
        if (i == -1) {
            if (str.length() == 0) {
                return "这一次根本没发出去 —— 本地检查就没过：多半是「还没设置人脸照片」。";
            }
            return "本地检查把这一次拦下了 —— 照片「没有」发给服务端，服务端还不知道这件事。\n它给出的原因：" + str;
        }
        if (str.length() == 0) {
            return "服务端没给原因（status=" + i + "）。";
        }
        if (str.contains("请稍后重试") || str.contains("系统错误")) {
            return "服务端自己没跑通 —— 它回的是「" + str + "」。\n「这不是你照片的问题」：有实测证据，真机自己的那张原图在服务端抽风时同样被这句话顶回来，而且每枪要等 6~13 秒（正常只要 0.4 秒）。";
        }
        if (str.contains("未拍到完整人脸")) {
            return "服务端说画面里找不到一张完整的人脸 —— 它回的是「" + str + "」。\n这一次确实是照片的事。";
        }
        return "服务端回的是「" + str + "」（status=" + i + "）。";
    }

    public static String full(Throwable th) {
        if (th == null) {
            return "(无异常)";
        }
        StringBuilder sb = new StringBuilder(one(th));
        sb.append('\n');
        StringWriter stringWriter = new StringWriter();
        th.printStackTrace(new PrintWriter(stringWriter));
        for (String str : stringWriter.toString().split("\n")) {
            String trim = str.trim();
            if (trim.length() != 0) {
                sb.append("        ");
                sb.append(trim);
                sb.append('\n');
            }
        }
        return sb.toString();
    }

    public static String hint(Throwable th) {
        if (th == null) {
            return "未知错误";
        }
        Throwable rootCause = rootCause(th);
        String name = rootCause.getClass().getName();
        String str = "";
        String message = rootCause.getMessage() == null ? "" : rootCause.getMessage();
        if (name.endsWith("NullPointerException")) {
            return "空指针：某个该有值的东西是 null（多半是接口没返回字段 / 身份缺项）";
        }
        if (name.endsWith("SocketTimeoutException")) {
            return "网络超时：服务端没在超时时间内回，检查手机网络或代理是否还开着";
        }
        if (name.endsWith("UnknownHostException")) {
            return "DNS 解析失败：手机没网，或系统/VPN 代理指向了一个不通的地址";
        }
        if (name.endsWith("ConnectException")) {
            return "连接被拒：本地代理端口没在监听，或目标端口不通";
        }
        if (name.endsWith("SSLHandshakeException") || name.endsWith("CertificateException")) {
            return "证书握手失败：被本机抓包代理拦了，或系统时间不对";
        }
        if (name.endsWith("JSONException")) {
            return "JSON 解析失败：服务端返回的不是预期格式（多半是被拦了/返回了 HTML）";
        }
        if (name.endsWith("NumberFormatException")) {
            return "数字解析失败：字段是空串或非数字（注意服务端有时发数字、有时发字符串）";
        }
        if (name.endsWith("BadPaddingException") || name.endsWith("IllegalBlockSizeException")) {
            return "解密失败：密钥/IV/通道用错了，或响应体根本不是密文";
        }
        if (name.endsWith("FileNotFoundException") || name.endsWith("IOException")) {
            return "文件/流异常：路径不存在或没有读写权限（" + message + "）";
        }
        if (name.endsWith("SecurityException")) {
            return "权限不足：被系统拦了（root 命令、后台限制、代理设置）";
        }
        if (name.endsWith("OutOfMemoryError")) {
            return "内存不足：图片/轨迹太大，或某处无限累加";
        }
        if (name.endsWith("StackOverflowError")) {
            return "栈溢出：递归没收住";
        }
        if (name.endsWith("InterruptedException")) {
            return "线程被中断：多半是用户点了停止";
        }
        if (name.endsWith("IllegalStateException")) {
            return "状态不对：调用顺序错了（" + message + "）";
        }
        if (name.endsWith("IllegalArgumentException")) {
            return "参数不合法：" + message;
        }
        if (name.endsWith("IndexOutOfBoundsException")) {
            return "下标越界：列表比预期短（接口返回条数变了）";
        }
        String simpleName = rootCause.getClass().getSimpleName();
        if (message.length() > 0) {
            str = "：" + message;
        }
        return simpleName + str;
    }

    public static void installCrashHandler(Context context, final Ledao.Log log) {
        appCtx = context == null ? null : context.getApplicationContext();
        if (installed) {
            return;
        }
        installed = true;
        final Thread.UncaughtExceptionHandler defaultUncaughtExceptionHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() { // from class: com.ledao.univ.Err$$ExternalSyntheticLambda0
            @Override // java.lang.Thread.UncaughtExceptionHandler
            public final void uncaughtException(Thread thread, Throwable th) {
                Err.lambda$installCrashHandler$0(log, defaultUncaughtExceptionHandler, thread, th);
            }
        });
    }

    static /* synthetic */ void lambda$installCrashHandler$0(Ledao.Log log, Thread.UncaughtExceptionHandler uncaughtExceptionHandler, Thread thread, Throwable th) {
        try {
            String where = where(th);
            if (log != null) {
                log.log("");
                log.log("╔══════════════════════════════════════════════════════╗");
                log.log("║ 💥 未捕获异常 —— 这一局到这里就断了                  ║");
                log.log("╚══════════════════════════════════════════════════════╝");
                log.log("   线程   : " + (thread == null ? "?" : thread.getName()));
                log.log("   位置   : " + (where.length() > 0 ? where : "(不在本工程代码里)"));
                log.log("   原因   : " + hint(th));
                log.log("   原始   : " + String.valueOf(th));
                log.log("   完整栈 :");
                log.log(full(th));
                log.log("   ★ 把这段「复制日志」发给开发者即可定位。");
            }
            saveCrash(thread, th, where);
        } catch (Throwable unused) {
        }
        if (uncaughtExceptionHandler != null) {
            uncaughtExceptionHandler.uncaughtException(thread, th);
        }
    }

    public static String one(Throwable th) {
        if (th == null) {
            return "(无异常)";
        }
        String where = where(th);
        StringBuilder sb = new StringBuilder();
        if (where.length() > 0) {
            sb.append(where);
            sb.append(" | ");
        }
        sb.append(hint(th));
        Throwable rootCause = rootCause(th);
        sb.append(" | 原始：");
        sb.append(rootCause.getClass().getSimpleName());
        if (rootCause.getMessage() != null && rootCause.getMessage().length() > 0) {
            sb.append(": ");
            sb.append(rootCause.getMessage());
        }
        return sb.toString();
    }

    private static String oneLine(String str) {
        if (str == null) {
            return "";
        }
        String trim = str.replace('\n', ' ').trim();
        if (trim.length() <= 300) {
            return trim;
        }
        return trim.substring(0, 300) + "…";
    }

    public static Throwable rootCause(Throwable th) {
        int i = 0;
        while (th.getCause() != null && th.getCause() != th) {
            int i2 = i + 1;
            if (i >= 20) {
                break;
            }
            th = th.getCause();
            i = i2;
        }
        return th;
    }

    private static void saveCrash(Thread thread, Throwable th, String str) {
        if (appCtx == null) {
            return;
        }
        try {
            File file = new File(appCtx.getFilesDir(), "crash.txt");
            if (file.exists() && file.length() > 400000) {
                file.renameTo(new File(appCtx.getFilesDir(), "crash.old.txt"));
            }
            FileOutputStream fileOutputStream = new FileOutputStream(file, true);
            StringBuilder sb = new StringBuilder("\n══════ ");
            sb.append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date()));
            sb.append(" ══════\n线程   : ");
            sb.append(thread == null ? "?" : thread.getName());
            sb.append("\n位置   : ");
            sb.append(str);
            sb.append("\n原因   : ");
            sb.append(hint(th));
            sb.append('\n');
            sb.append(full(th));
            sb.append('\n');
            fileOutputStream.write(sb.toString().getBytes("UTF-8"));
            fileOutputStream.close();
        } catch (Throwable unused) {
        }
    }

    public static String where(Throwable th) {
        if (th == null) {
            return "";
        }
        try {
            StackTraceElement[] stackTrace = th.getStackTrace();
            if (stackTrace == null) {
                return "";
            }
            for (StackTraceElement stackTraceElement : stackTrace) {
                String className = stackTraceElement.getClassName();
                if (className != null && className.startsWith("com.ledao.univ")) {
                    return className.substring(className.lastIndexOf(46) + 1) + "." + stackTraceElement.getMethodName() + ":" + stackTraceElement.getLineNumber();
                }
            }
            StackTraceElement stackTraceElement2 = stackTrace.length > 0 ? stackTrace[0] : null;
            if (stackTraceElement2 == null) {
                return "";
            }
            String className2 = stackTraceElement2.getClassName();
            return (className2 == null ? "?" : className2.substring(className2.lastIndexOf(46) + 1)) + "." + stackTraceElement2.getMethodName() + ":" + stackTraceElement2.getLineNumber();
        } catch (Throwable unused) {
            return "";
        }
    }
}
