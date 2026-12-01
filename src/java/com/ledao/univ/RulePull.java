package com.ledao.univ;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;
import java.util.TreeMap;

/**
 * RulePull —— 单独去服务端要一次本校规则（Run2/beforeRunV260），不启动跑步、不碰任何运行状态。
 *
 * 规划界面的「🔄 刷新点」就用它：学校改了打卡点、换了跑区，本地缓存那份就过期了；
 * 拿旧点表报点，服务端只认它自己那份 id，等于白跑。
 *
 * 只做一件事：parseIdentity → callReadOnly("Run2/beforeRunV260") → SchoolRule.parse → 落盘。
 * Ledao.Log 那一堆回调这里全部空实现 —— 拉规则不需要它们。
 */
public final class RulePull implements Ledao.Log {

    private static final String TAG = "LedaoTester";

    /** 一次拉取的结果 */
    public static final class Out {
        public SchoolRule rule;
        public int points;
        public int status = -1;
        public String msg = "";
        public double[] zone;

        public boolean ok() {
            return this.rule != null && this.points > 0;
        }
    }

    public static Out pull(Context ctx, String ident) {
        Out out = new Out();
        if (ctx == null) {
            out.msg = "没有上下文";
            return out;
        }
        try {
            Ledao ledao = new Ledao(new RulePull());
            ledao.parseIdentity(ident == null ? "" : ident);
            JSONObject resp = ledao.callReadOnly("Run2/beforeRunV260", null, 2, true);
            JSONObject data = resp == null ? null : resp.optJSONObject("data");
            out.status = resp == null ? -1 : resp.optInt("status");
            if (data == null) {
                if (out.status == 101 || out.status == 102) {
                    out.msg = "令牌失效了（status=" + out.status + "）—— 去步道乐跑重新登录一次，再回来点「📲 提取令牌」";
                } else if (out.status <= 0) {
                    /* ★ v5.0.20：连不上（TLS/代理/断网）时说得直白点 —— 规划页这时已经按本地点表换了一组点 */
                    out.msg = "没连上服务端（网络 / 抓包代理没通）—— 已按本地点表换了一组点";
                } else {
                    out.msg = "没拿到规则（status=" + out.status
                            + "，" + resp.optString("info", "") + "）—— 已按本地点表换了一组点";
                }
                return out;
            }
            SchoolRule sr = SchoolRule.parse(data);
            /* ★★★ v5.0.19：有的学校 beforeRunV260 只下发跑区、不下发点表
               （run_line_info.point_list 空）。这时规划页画不出任何真实打卡点，
               以前只能退成「跑区里撒 12 个候选」—— 用户看到的就是
               「路线规划里显示的打卡点不对」。这里按服务端本场那条跑区补拉一次
               Run/GetZonePoints，剔除电子围栏后落盘给规划页用。 */
            if (sr.ptList.isEmpty()) {
                int got = fillPointsFromZoneApi(ledao, ctx, sr);
                if (got <= 0) {
                    Log.i(TAG, "   [点表] 这次一个坐标都没拿到 —— 规划页只能按跑区撒候选");
                }
            }
            /* ★ v5.0.21：多跑区学校的点表可能混着几条跑区的点 —— 这里**一个都不动**
               （用户 2026-11-30：「服务器下发几个标注几个」）。只记一行日志，
               真正的约束在抽「本场必过点」那一步：只在 game_id == 本场 run_zone_id 里挑。 */
            int[] zp = sr.zonePts();
            if (zp.length < sr.ptList.size()) {
                Log.i(TAG, "   [点表] " + sr.ptList.size() + " 个点里有 " + (sr.ptList.size() - zp.length)
                        + " 个属于别条跑区（map 全画，本场必过只从另外 " + zp.length + " 个里抽）");
            }
            /* ★ v5.0.20：不管点表是 beforeRun 给的还是按跑区补拉的，都单独存一份。
               以前只在「补拉的」那一支存，而 beforeRun 给坐标、又没有刷脸字段的学校走
               saveView()（不写 raw）→ 「🔄 刷新点」拉回来的新点表落不了盘，重启又退回旧表。
               ⚠ 必须放在 save()/saveView() **之后**：这两处会写 at 时间戳，
                 SchoolRule.attachAuxPoints 按「谁新听谁的」判，aux 的时间得比 raw 新。 */
            /* 带刷脸三个值的就是实拉证据 → 连证据一起存；不带就只刷面板，别把旧证据盖掉 */
            if (sr.hasFaceFlags) {
                sr.live = true;
                sr.save(ctx);
            } else {
                sr.saveView(ctx);
            }
            sr.saveAuxPoints(ctx, sr.ptsFromZoneApi);
            out.rule = sr;
            out.zone = sr.zone;
            out.points = sr.ptList == null ? 0 : sr.ptList.size();
            out.msg = out.points > 0
                    ? ("拉到了：本校打卡点 " + out.points + " 个"
                            + (sr.ptsFromZoneApi ? "（beforeRun 没给坐标，按跑区补拉的）" : ""))
                    : "服务端这次没下发打卡点坐标（point_list 空，补拉也没拿到）";
        } catch (Throwable th) {
            String s = String.valueOf(th);
            out.msg = "拉取失败：" + Err.one(th);
            if (s.contains("SSLHandshake") || s.contains("Trust anchor") || s.contains("SSL")) {
                out.msg = out.msg + "（本机没走抓包代理 —— 回主界面把证书/代理弄好，或用「📲 提取令牌」顺带拉一次）";
            }
        }
        return out;
    }

    /**
     * ★ v5.0.19：按跑区补拉点表（beforeRun 没给坐标时才走）。
     * 排除规则与引擎 fillZonePoints 一致：type=3（电子围栏）/ status≠1 / 名字带「电子围栏」。
     *
     * @return 补到的点数（0 = 没补到）
     */
    private static int fillPointsFromZoneApi(Ledao ledao, Context ctx, SchoolRule sr) {
        try {
            String zid = sr.zoneId == null ? "" : sr.zoneId;
            if (zid.length() == 0) {
                JSONObject az = ledao.callReadOnly("Run/GetAllZone", null, 0, false);
                JSONArray zl = az.optJSONObject("data") != null
                        ? az.optJSONObject("data").optJSONArray("zone_list") : null;
                String want = SchoolRule.schoolIdOfIdent(ctx);
                if (zl != null) {
                    for (int i = 0; i < zl.length(); i++) {
                        JSONObject z = zl.getJSONObject(i);
                        if (z.optString("school_id").equals(want)) {
                            zid = z.optString("id");
                            sr.zoneName = z.optString("name");
                            sr.zoneId = zid;
                            break;
                        }
                    }
                }
            }
            if (zid.length() == 0) {
                Log.i(TAG, "   [点表] 连跑区 id 都没有，补不了");
                return 0;
            }
            TreeMap<String, String> q = new TreeMap<>();
            q.put("zone_id", zid);
            JSONObject zp = ledao.callReadOnly("Run/GetZonePoints", q, 0, false);
            JSONArray pl = zp.optJSONObject("data") != null
                    ? zp.optJSONObject("data").optJSONArray("point_list") : null;
            if (pl == null || pl.length() == 0) {
                Log.i(TAG, "   [点表] 跑区 " + zid + " 没有点表");
                return 0;
            }
            int skip = 0;
            for (int i = 0; i < pl.length(); i++) {
                JSONObject o = pl.optJSONObject(i);
                if (o == null) {
                    skip++;
                    continue;
                }
                String st = o.optString("status", "").trim();
                String tp = o.optString("type", "").trim();
                if ("3".equals(tp) || (st.length() > 0 && !"1".equals(st))
                        || o.optString("name", "").indexOf("电子围栏") >= 0) {
                    skip++;
                    continue;
                }
                String[] xy = o.optString("jingwei", "").split(",");
                if (xy.length < 2) {
                    skip++;
                    continue;
                }
                try {
                    double lat = Double.parseDouble(xy[0].trim());
                    double lon = Double.parseDouble(xy[1].trim());
                    if (lat < -90.0d || lat > 90.0d || lon < -180.0d || lon > 180.0d) {
                        skip++;
                        continue;
                    }
                    sr.ptList.add(new double[]{lat, lon});
                    sr.ptName.add(o.optString("name", o.optString("exact_address", "")).trim());
                    /* ★ v5.0.21：这批点是「按 zone_id 定向拉回来的」，归属就是那条跑区 ——
                       标上，后面 filterToZone() 才不会把它们当「没归属」而漏判 */
                    sr.ptGame.add(zid);
                } catch (Throwable bad) {
                    skip++;
                }
            }
            if (!sr.ptList.isEmpty()) {
                sr.ptsFromZoneApi = true;
                Log.i(TAG, "   [点表] beforeRun 没给坐标 → 已按跑区 " + zid + " 补拉 "
                        + sr.ptList.size() + " 个打卡点（跳过 " + skip + " 条围栏/停用点）");
            }
            return sr.ptList.size();
        } catch (Throwable th) {
            Log.i(TAG, "   [点表] 补拉失败：" + Err.one(th));
            return 0;
        }
    }

    @Override
    public void log(String str) {
        Log.i(TAG, "   [点表] " + str);
    }

    @Override
    public void onFaceDone(double d, boolean z, int i, String str) {
    }

    @Override
    public void onFaceInvalid(double d, double d2) {
    }

    @Override
    public void onFacePre(boolean z, int i, String str) {
    }

    @Override
    public void onFaceScan(double d) {
    }

    @Override
    public void onFlash(String str, boolean z) {
    }

    @Override
    public void onKeyPoints(List<double[]> list, List<String> list2) {
    }

    @Override
    public void onPlan(List<double[]> list, List<double[]> list2) {
    }

    @Override
    public void onRoute(List<double[]> list, List<double[]> list2, double d, double d2, int i) {
    }

    @Override
    public void onRoute(List<double[]> list, List<double[]> list2, double d, double d2, int i, double d3) {
    }

    @Override
    public void onTermStats(int i, int i2) {
    }

    @Override
    public void onTick(double d, double d2, long j, int i) {
    }
}
