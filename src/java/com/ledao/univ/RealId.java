package com.ledao.univ;

import android.content.Context;
import com.ledao.univ.Ledao;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/* loaded from: classes.dex */
public class RealId {
    public static final String KNOWN_ID = "ffffffff-af0e-5497-ffff-ffffef05ac4a";
    private static final Pattern P = Pattern.compile("mobileDeviceId=([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})");
    public static final String PKG = "com.lptiyu.tanke";

    public static class Result {
        public int pid = 0;
        public int regions = 0;
        public long ms = 0;
        public final Map<String, Integer> mem = new LinkedHashMap();
        public final Map<String, Integer> web = new LinkedHashMap();
        public final Map<String, Integer> aux = new LinkedHashMap();
        public String id = "";
        public String source = "";
        public String raw = "";
        public final StringBuilder trace = new StringBuilder();

        public boolean isKnown() {
            return "ffffffff-af0e-5497-ffff-ffffef05ac4a".equals(this.id);
        }

        public boolean ok() {
            return this.id.length() == 36;
        }

        public void say(String str) {
            StringBuilder sb = this.trace;
            sb.append(str);
            sb.append('\n');
        }

        public boolean trusted() {
            if (ok()) {
                return "MEM".equals(this.source) || "WEB".equals(this.source);
            }
            return false;
        }
    }

    public static Result capture(Context context, boolean z, Ledao.Log log) {
        int i;
        Result result = new Result();
        long currentTimeMillis = System.currentTimeMillis();
        if (Identity.hasRoot()) {
            int pidOf = pidOf();
            if (pidOf == 0 && z) {
                result.say("① 步道乐跑没在跑 —— 现在载入它");
                Identity.su("monkey -p com.lptiyu.tanke -c android.intent.category.LAUNCHER 1");
                for (int i2 = 0; i2 < 25 && pidOf == 0; i2++) {
                    try {
                        Thread.sleep(1000L);
                    } catch (Exception unused) {
                    }
                    pidOf = pidOf();
                }
                if (pidOf != 0) {
                    result.say("   进程起来了 pid=" + pidOf + " —— 等 8 秒，让它把带 mobileDeviceId 的 H5 页面加载出来");
                    try {
                        Thread.sleep(8000L);
                    } catch (Exception unused2) {
                    }
                }
            }
            if (pidOf == 0) {
                result.say("✗ 步道乐跑没在跑，也拉不起来（装了没？）");
                if (log != null) {
                    log.log(result.trace.toString());
                }
            } else {
                result.pid = pidOf;
                result.say("① 目标进程 pid=" + pidOf);
                String writeScript = writeScript(context, 1);
                if (writeScript == null) {
                    result.say("✗ 采集脚本写不进私有目录");
                    if (log != null) {
                        log.log(result.trace.toString());
                    }
                } else {
                    String run = run("sh '" + writeScript + "'", 300000L);
                    result.raw = run;
                    result.ms = System.currentTimeMillis() - currentTimeMillis;
                    if (run.length() == 0) {
                        result.say("✗ 采集脚本没有输出（su 被拒了？）");
                        if (log != null) {
                            log.log(result.trace.toString());
                        }
                    } else {
                        for (String str : run.split("\n")) {
                            String trim = str.trim();
                            if (trim.startsWith("MEMREG=")) {
                                try {
                                    int parseInt = Integer.parseInt(trim.substring(7).trim());
                                    if (parseInt > result.regions) {
                                        result.regions = parseInt;
                                    }
                                } catch (Exception unused3) {
                                }
                            } else {
                                Map<String, Integer> map = trim.startsWith("MEM ") ? result.mem : trim.startsWith("WEB ") ? result.web : trim.startsWith("AUX ") ? result.aux : null;
                                if (map != null) {
                                    Matcher matcher = P.matcher(trim);
                                    if (matcher.find()) {
                                        try {
                                            i = Integer.parseInt(trim.split("\\s+")[1]);
                                        } catch (Exception unused4) {
                                            i = 1;
                                        }
                                        String group = matcher.group(1);
                                        Integer num = map.get(group);
                                        if (num != null) {
                                            i += num.intValue();
                                        }
                                        map.put(group, Integer.valueOf(i));
                                    }
                                }
                            }
                        }
                        if (result.mem.size() > 0) {
                            result.id = pickMost(result.mem);
                            result.source = "MEM";
                        } else if (result.web.size() > 0) {
                            result.id = pickMost(result.web);
                            result.source = "WEB";
                        }
                        result.say("② 内存：扫了 " + result.regions + " 个 rw 段，命中 " + result.mem.size() + " 个取值" + (result.mem.isEmpty() ? "（可能它还没加载带参 H5 页面）" : "  " + String.valueOf(result.mem)));
                        result.say("   WebView 缓存：命中 " + result.web.size() + " 个取值" + (result.web.isEmpty() ? "" : "  " + String.valueOf(result.web)));
                        if (!result.aux.isEmpty()) {
                            result.say("   ⚠ files/shared_prefs 里另有 " + result.aux.size() + " 个「像设备号但不是」的值（.system_id.log 就在这里，真机请求里出现 0 次）：" + String.valueOf(result.aux) + " —— 已忽略");
                        }
                        if (result.ok()) {
                            result.say("③ 取到 mobileDeviceId = " + result.id + "   （来源 " + result.source + (result.trusted() ? "，可信" : "，不可信") + "）");
                            result.say(result.isKnown() ? "   ✅ 就是真机一直在用的那个值，服务端一定认" : "   ⚠ 和已知值不一样 —— 真机换过标识（重装/清数据）？以这次取到的为准");
                        } else {
                            result.say("✗ 内存和 WebView 缓存里都没有 —— 先手动打开一次步道乐跑、随便点进一个页面，再回来点一次");
                        }
                        result.say("   用时 " + result.ms + " ms");
                        if (result.trusted()) {
                            Identity.su("am force-stop com.lptiyu.tanke");
                            result.say("④ 已结束步道乐跑的进程（它启动一次就会刷一次令牌，不关掉会把我们顶下线）");
                            try {
                                Thread.sleep(1500L);
                            } catch (Exception unused5) {
                            }
                            result.say("   等 1.5 秒让它把新令牌写进 MMKV —— 调用方随后要重新提取一次身份");
                        }
                        if (log != null) {
                            log.log(result.trace.toString());
                        }
                    }
                }
            }
        } else {
            result.say("✗ 没有 root —— 取不了（这条路要读真机进程内存和它的私有目录）");
            result.say("   " + Identity.rootDiagnosis());
            if (log != null) {
                log.log(result.trace.toString());
                return result;
            }
        }
        return result;
    }

    public static String harvest(Context context, Ledao.Log log) {
        Result capture = capture(context, true, log);
        return capture.trusted() ? capture.id : "";
    }

    private static String pickMost(Map<String, Integer> map) {
        String str = null;
        int i = -1;
        for (Map.Entry<String, Integer> entry : map.entrySet()) {
            if (entry.getValue().intValue() > i) {
                i = entry.getValue().intValue();
                str = entry.getKey();
            }
        }
        return str == null ? "" : str;
    }

    private static int pidOf() {
        String su = Identity.su("pidof com.lptiyu.tanke");
        if (su == null) {
            return 0;
        }
        String[] split = su.trim().split("\\s+");
        for (int i = 0; i < split.length; i++) {
            try {
                return Integer.parseInt(split[i].trim());
            } catch (Exception unused) {
            }
        }
        return 0;
    }

    private static String run(String str, long j) {
        int read;
        Process process = null;
        try {
            process = Runtime.getRuntime().exec(new String[]{"su", "-c", str});
            process.getOutputStream().close();
            InputStream inputStream = process.getInputStream();
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            byte[] bArr = new byte[8192];
            long currentTimeMillis = System.currentTimeMillis() + j;
            while (System.currentTimeMillis() < currentTimeMillis && (read = inputStream.read(bArr)) > 0) {
                byteArrayOutputStream.write(bArr, 0, read);
            }
            InputStream errorStream = process.getErrorStream();
            while (errorStream != null && errorStream.read(bArr) > 0) {
            }
            process.waitFor();
            String str2 = new String(byteArrayOutputStream.toByteArray(), "UTF-8");
            if (process != null) {
                try {
                    process.destroy();
                } catch (Exception unused) {
                }
            }
            return str2;
        } catch (Exception unused2) {
            if (process != null) {
                try {
                    process.destroy();
                } catch (Exception unused3) {
                }
            }
            return "";
        } catch (Throwable th) {
            if (process != null) {
                try {
                    process.destroy();
                } catch (Exception unused4) {
                }
            }
            throw th;
        }
    }

    private static String script(int i) {
        return "PKG=com.lptiyu.tanke\nAPP=/data/data/$PKG\nWEB=$APP/app_webview_$PKG\nPAT='mobileDeviceId=[0-9a-fA-F-]\\{36\\}'\n\nPID=$(pidof $PKG | awk '{print $1}')\necho \"PID=$PID\"\n\nscan_mem() {\n  i=0; budget=0\n  for rg in $(grep -E '^[0-9a-f]+-[0-9a-f]+ rw' /proc/$PID/maps | cut -d' ' -f1); do\n    start=${rg%-*}; end=${rg#*-}\n    s=$((16#$start)); e=$((16#$end)); len=$((e-s))\n    [ \"$len\" -lt 4096 ] && continue\n    [ \"$len\" -gt 33554432 ] && len=33554432\n    i=$((i+1)); budget=$((budget + len))\n    [ \"$budget\" -gt 805306368 ] && break\n    skip=$((s/4096)); cnt=$((len/4096))\n    out=$(dd if=/proc/$PID/mem bs=4096 skip=$skip count=$cnt 2>/dev/null | grep -a -o \"$PAT\" | sort | uniq -c)\n    if [ -n \"$out\" ]; then\n      MEMHIT=1\n      echo \"$out\" | while read -r c v; do echo \"MEM $c $v $rg\"; done\n      echo \"MEMREG=$i\"\n      return 0\n    fi\n  done\n  echo \"MEMREG=$i\"\n  return 1\n}\n\nMEMHIT=\necho '==MEM=='\n[ -n \"$PID\" ] && scan_mem\n" + (i == 1 ? "if [ -z \"$MEMHIT\" ]; then\n  echo '==MEM2=='\n  sleep 6\n  [ -n \"$PID\" ] && scan_mem\nfi\n" : "") + "\necho '==WEB=='\nfor d in \"$WEB\" \"$APP/cache\"; do\n  [ -d \"$d\" ] || continue\n  grep -rhao \"$PAT\" \"$d\" 2>/dev/null | sort | uniq -c | while read -r c v; do echo \"WEB $c $v $d\"; done\ndone\n\necho '==AUX=='\nfor d in \"$APP/files\" \"$APP/shared_prefs\" \"$APP/databases\"; do\n  [ -d \"$d\" ] || continue\n  grep -rhao \"$PAT\" \"$d\" 2>/dev/null | sort | uniq -c | while read -r c v; do echo \"AUX $c $v $d\"; done\ndone\necho '==DONE=='\n";
    }

    private static String writeScript(Context context, int i) {
        try {
            File file = new File(context.getFilesDir(), "realid.sh");
            FileOutputStream fileOutputStream = new FileOutputStream(file);
            fileOutputStream.write(script(i).getBytes("UTF-8"));
            fileOutputStream.close();
            file.setReadable(true, false);
            file.setExecutable(true, false);
            return file.getAbsolutePath();
        } catch (Exception unused) {
            return null;
        }
    }
}
