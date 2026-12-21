package com.ledao.tester;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * RunCheckEngine —— 4.3.3 `run_check`（CheatMonitoringRule）回传口径（v5.0.29 对齐 RunHelper.S/T/U/V）。
 *
 * 背景：beforeRunV260 里的 run_check 是一组监控计划（plan 1/4/5/6）。
 * 官方 App 在跑动中按规则采样，收尾时把每条规则的采样结果打包成
 * UploadRunCheckData{uid,plan,inteval_result,inteval_value,is_stop,is_cheat}
 * 塞进 stopRunV278 的 run_check_res；没有规则时官方也不是发 "[]"，而是发一条
 * plan=0 的兜底（d.s5()）。本类把这段口径独立出来，方便离线单测。
 *
 * 对齐点（v5.0.29）：
 *  - 只在前 75% 最小里程内判定（f43758g &lt; min_distance*0.75），之后写 "-2"；
 *  - plan 1 每秒把传感器状态加入窗口，到 inteval_time 整秒取均值，均值==3 记命中；
 *  - plan 4/5 按 GPS 累计里程每 inteval_distance 触发一次；
 *  - plan 6 按传感器累计里程（官方 f43802x1）触发，而不是 GPS 里程；
 *  - plan 4/6 判定 `总步数 &gt; 0 && 窗口步数 &lt;= step_num`（窗口 0 步也算命中，与官方一致）；
 *  - plan 5 额外要求窗口秒数 &lt;= used_time。
 *
 * 说明：官方 plan 1 的采样源是硬件计步器状态（z9.b.a.d(int)），本助手没有真实
 * 传感器回调，采样值固定 0（正常，不触发 size==3 的 abnormal 分支）；plan 6 的
 * 传感器累计里程由调用方用估算步数换算（无硬件计步时与 GPS 里程同源）。
 */
public final class RunCheckEngine {

    public static final class Rule {
        public int plan;
        public int intervalTime;
        public int checkNum;
        public int isStop;
        public int intervalDistance;
        public int stepNum;
        public int usedTime;
        public int indexNum;
        public int isCheat;
        public int isStopResult;
        public String intervalResult;
        public String intervalValue;
        final List<Integer> samples = new ArrayList<Integer>();
    }

    private final List<Rule> rules = new ArrayList<Rule>();
    private final double minDistanceM;

    private int ticks = 0;
    private int sensorStatus = 0;
    private double lastDist4 = 0, lastDist5 = 0, lastDist6 = 0;
    private int lastSteps4 = 0, lastSteps5 = 0, lastSteps6 = 0;
    private int lastSeconds5 = 0;
    private double lastSampleDist = 0;
    private int lastSampleSec = 0;

    private RunCheckEngine(double minDistanceM) {
        this.minDistanceM = Math.max(0.0d, minDistanceM);
    }

    public static RunCheckEngine empty(double minDistanceM) {
        return new RunCheckEngine(minDistanceM);
    }

    public static RunCheckEngine from(JSONArray arr, double minDistanceM) {
        RunCheckEngine e = new RunCheckEngine(minDistanceM);
        if (arr == null) {
            return e;
        }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) {
                continue;
            }
            Rule r = new Rule();
            r.plan = intOf(o, "plan", 0);
            r.intervalTime = intOf(o, "inteval_time", intOf(o, "interval_time", 1));
            r.checkNum = intOf(o, "check_num", 0);
            r.isStop = intOf(o, "is_stop", 0);
            r.intervalDistance = intOf(o, "inteval_distance", intOf(o, "interval_distance", 100));
            r.stepNum = intOf(o, "step_num", 0);
            r.usedTime = intOf(o, "used_time", 0);
            if (r.intervalTime <= 0) {
                r.intervalTime = 1;
            }
            if (r.intervalDistance <= 0) {
                r.intervalDistance = 100;
            }
            if (r.checkNum <= 0) {
                r.checkNum = 1;
            }
            e.rules.add(r);
        }
        return e;
    }

    public boolean hasRules() {
        return !rules.isEmpty();
    }

    public int ruleCount() {
        return rules.size();
    }

    public List<Rule> rules() {
        return rules;
    }

    /** 测试/诊断用：plan 1 的传感器状态采样值（官方来自 z9.b.a.d(int)） */
    public void setSensorStatus(int status) {
        this.sensorStatus = status;
    }

    /** 每拍调用：seconds=已跑秒数，totalM=累计里程（米），stepCount=累计步数 */
    public void onProgress(double totalM, int stepCount, int seconds) {
        onProgress(totalM, stepCount, seconds, totalM);
    }

    /**
     * 每拍调用（带 plan 6 的传感器累计里程）。
     *
     * @param totalM     GPS/路线累计里程（米），用于 plan 1/4/5 的 75% 门限与 plan 4/5 触发
     * @param stepCount  累计步数
     * @param seconds    已跑秒数
     * @param sensorDistM 传感器累计里程（米），用于 plan 6 触发；传负数则退回 totalM
     */
    public synchronized void onProgress(double totalM, int stepCount, int seconds, double sensorDistM) {
        double distM = Math.max(0.0d, totalM);
        double sensorM = sensorDistM < 0.0d ? distM : Math.max(0.0d, sensorDistM);
        int sec = Math.max(0, seconds);
        int steps = Math.max(0, stepCount);

        double speed = (sec > lastSampleSec)
                ? Math.max(0.0d, (distM - lastSampleDist) / (double) (sec - lastSampleSec))
                : 0.0d;

        /* plan 1：官方在 1 秒 Timer tick 里先入队 sensorStatus，usedTime % inteval_time == 0 时 S() */
        while (ticks < sec) {
            ticks++;
            for (int i = 0; i < rules.size(); i++) {
                Rule r = rules.get(i);
                if (r.plan == 1) {
                    r.samples.add(Integer.valueOf(sensorStatus));
                    if (ticks % r.intervalTime == 0 && !r.samples.isEmpty()) {
                        evalPlan1(r, distM, speed);
                    }
                }
            }
        }
        lastSampleDist = distM;
        lastSampleSec = sec;

        for (int i = 0; i < rules.size(); i++) {
            Rule r = rules.get(i);
            if (r.plan == 4) {
                if (distM - lastDist4 >= r.intervalDistance) {
                    int delta = Math.max(0, steps - lastSteps4);
                    appendValue(r, String.valueOf(delta));
                    if (belowThreshold(distM)) {
                        /* 官方：c = totalSteps; c > 0 && c - lastSteps <= step_num */
                        if (steps > 0 && delta <= r.stepNum) {
                            hit(r);
                        } else {
                            miss(r);
                        }
                    } else {
                        appendResult(r, "-2");
                    }
                    lastSteps4 = steps;
                    lastDist4 = distM;
                }
            } else if (r.plan == 5) {
                if (distM - lastDist5 >= r.intervalDistance) {
                    int deltaSteps = Math.max(0, steps - lastSteps5);
                    int deltaTime = Math.max(0, ticks - lastSeconds5);
                    appendValue(r, deltaTime + "-" + deltaSteps);
                    if (belowThreshold(distM)) {
                        /* 官方：deltaTime <= used_time && totalSteps > 0 && deltaSteps <= step_num */
                        if (deltaTime <= r.usedTime && steps > 0 && deltaSteps <= r.stepNum) {
                            hit(r);
                        } else {
                            miss(r);
                        }
                    } else {
                        appendResult(r, "-2");
                    }
                    lastSteps5 = steps;
                    lastSeconds5 = ticks;
                    lastDist5 = distM;
                }
            } else if (r.plan == 6) {
                /* 官方 plan 6 用 f43802x1（传感器累计里程）判断触发间隔 */
                if (sensorM - lastDist6 >= r.intervalDistance) {
                    int delta = Math.max(0, steps - lastSteps6);
                    appendValue(r, String.valueOf(delta));
                    if (belowThreshold(distM)) {
                        if (steps > 0 && delta <= r.stepNum) {
                            hit(r);
                        } else {
                            miss(r);
                        }
                    } else {
                        appendResult(r, "-2");
                    }
                    lastSteps6 = steps;
                    lastDist6 = sensorM;
                }
            }
        }
    }

    private void evalPlan1(Rule r, double distM, double speed) {
        int sum = 0;
        for (int i = 0; i < r.samples.size(); i++) {
            sum += r.samples.get(i).intValue();
        }
        int avg = r.samples.isEmpty() ? 0 : sum / r.samples.size();
        r.samples.clear();
        appendValue(r, avg + "-" + Float.toString((float) speed));
        if (belowThreshold(distM)) {
            /* 官方 S() 里 size == 3 记命中；size 是窗口均值 */
            if (avg == 3) {
                hit(r);
            } else {
                miss(r);
            }
        } else {
            appendResult(r, "-2");
        }
    }

    private boolean belowThreshold(double distM) {
        if (minDistanceM <= 0.0d) {
            return true;
        }
        /* 官方 f43758g < min_distance * 0.75（f43758g 单位 km） */
        return distM < minDistanceM * 0.75d;
    }

    private static void hit(Rule r) {
        r.indexNum++;
        appendResult(r, "1");
        if (r.indexNum >= r.checkNum) {
            r.isCheat = 1;
            if (r.isStop == 1) {
                r.isStopResult = 1;
            }
        }
    }

    private static void miss(Rule r) {
        appendResult(r, "0");
    }

    private static void appendResult(Rule r, String s) {
        r.intervalResult = r.intervalResult == null ? s : (r.intervalResult + "," + s);
    }

    private static void appendValue(Rule r, String s) {
        r.intervalValue = r.intervalValue == null ? s : (r.intervalValue + "," + s);
    }

    /** 官方没有 run_check 时的兜底（d.s5()）：一条 plan=0 的占位，不是 "[]" */
    public static String fallbackJson(String uid) {
        try {
            JSONArray a = new JSONArray();
            JSONObject o = new JSONObject();
            o.put("uid", uid == null ? "" : uid);
            o.put("plan", 0);
            o.put("inteval_result", "0");
            o.put("inteval_value", "0");
            o.put("is_stop", 0);
            o.put("is_cheat", 0);
            a.put(o);
            return a.toString();
        } catch (Throwable t) {
            return "[]";
        }
    }

    /** 收尾 stopRunV278 的 run_check_res（与 l0.c() 同字段；null 字段按 Gson 默认省略） */
    public synchronized String toJson(String uid) {
        if (rules.isEmpty()) {
            return fallbackJson(uid);
        }
        try {
            JSONArray a = new JSONArray();
            for (int i = 0; i < rules.size(); i++) {
                Rule r = rules.get(i);
                JSONObject o = new JSONObject();
                o.put("uid", uid == null ? "" : uid);
                o.put("plan", r.plan);
                if (r.intervalResult != null) {
                    o.put("inteval_result", r.intervalResult);
                }
                if (r.intervalValue != null) {
                    o.put("inteval_value", r.intervalValue);
                }
                o.put("is_stop", r.isStopResult);
                o.put("is_cheat", r.isCheat);
                a.put(o);
            }
            return a.toString();
        } catch (Throwable t) {
            return fallbackJson(uid);
        }
    }

    private static int intOf(JSONObject o, String key, int dflt) {
        if (o == null || !o.has(key)) {
            return dflt;
        }
        String v = o.optString(key, "");
        if (v == null || v.trim().length() == 0) {
            return dflt;
        }
        try {
            return (int) Double.parseDouble(v.trim());
        } catch (Throwable t) {
            return dflt;
        }
    }
}
