package com.ledao.univ;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;

/**
 * FaceUploadActivity —— 「🧑 人脸上传」独立页面。
 *
 * 布局：
 *   ① 顶部：本校区规则（beforeRunV260 实拉的那份，含 run_face_verify_config 原文）
 *   ② 中间：按服务端字段自动规划出来的人脸框（跑前 / 跑中×N / 跑后），每个框自带名字和时机说明
 *   ③ 底部：只在本场用一次、必须换背景之类的提醒
 *
 * 「几个框」完全由服务端决定，本地不写死：
 *   start_status=1 → 跑前 1 个
 *   middle_status=1 → 跑中 middle_num 个（基准 middle_distance 米）
 *   stop_status=1 → 跑后 1 个
 * 学校把 middle_num 改成 2，重新提取一次令牌，这里立刻多出「跑中·第2次」。
 *
 * 照片存的文件名跟引擎（原版 v1.0.65 的 Ledao）完全一致：
 *   face_pre.jpg / face_mid.jpg（第 2 次起 face_mid2.jpg…）/ face_post.jpg
 * 所以在这里选的照片，就是跑起来真正会上传的那一张 —— 原图一字节不改（只裁尾部 0 填充）。
 */
public final class FaceUploadActivity extends Activity {

    private static final int REQ_PICK = 24071;
    private static final long MAX_BYTES = 8L * 1024L * 1024L;

    private LinearLayout boxWrap;
    private TextView tvPanel;
    private TextView tvConfig;
    private TextView tvCount;
    private TextView tvWhy;
    private TextView tvVault;

    private SchoolRule rule;
    private String pendingKey = "";
    private String pendingName = "";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(Sketch.paper(this, Q.BG));

        root.addView(buildTopBar());

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Q.dp(this, 11), Q.dp(this, 8), Q.dp(this, 11), Q.dp(this, 18));

        col.addView(buildRuleCard());
        col.addView(buildCountCard());

        boxWrap = new LinearLayout(this);
        boxWrap.setOrientation(LinearLayout.VERTICAL);
        col.addView(boxWrap);

        col.addView(buildTipsCard());
        col.addView(buildVaultCard());
        sv.addView(col, new ViewGroup.LayoutParams(-1, -2));
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1.0f));

        setContentView(root);
        Sketch.applyFonts(root);
        Sketch.enter(col);
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    /* ══════════════════════ 顶部栏 ══════════════════════ */

    private View buildTopBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(0);
        bar.setPadding(Q.dp(this, 9), Q.dp(this, 8), Q.dp(this, 9), Q.dp(this, 8));

        Button back = Mbe.iconButton(this, "back", Mbe.WHITE);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        bar.addView(back);

        TextView t = UiKit.label(this, "人脸上传", 17.0f);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setTextColor(Q.INK);
        t.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1.0f);
        t.setLayoutParams(lp);
        bar.addView(t);

        Button rf = Q.btn(this, "规则", Q.SKY, 12.5f);
        Mbe.icon(rf, "refresh", 16f);
        rf.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                refresh();
                toast("已按最新规则重排人脸框");
            }
        });
        bar.addView(rf);
        return bar;
    }

    /* ══════════════════════ ① 本校规则 ══════════════════════ */

    private View buildRuleCard() {
        LinearLayout card = UiKit.card(this, Color.WHITE, Q.STROKE);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = UiKit.label(this, "本校区规则", 14.5f);
        title.setTextColor(Q.INK);
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1.0f));
        head.addView(Q.tag(this, "服务端实拉", Q.MINT));
        card.addView(head);

        tvPanel = UiKit.label(this, "", 10.5f);
        tvPanel.setTextColor(Q.INK);
        tvPanel.setTypeface(android.graphics.Typeface.MONOSPACE);
        tvPanel.setTextIsSelectable(true);
        tvPanel.setLineSpacing(Q.dp(this, 1), 1.0f);
        tvPanel.setBackground(Sketch.flat(this, Mbe.CREAM, Mbe.INK, 14f));
        tvPanel.setPadding(Q.dp(this, 8), Q.dp(this, 6), Q.dp(this, 8), Q.dp(this, 7));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Q.dp(this, 7);
        card.addView(tvPanel, lp);

        tvConfig = UiKit.label(this, "", 10.5f);
        tvConfig.setTextColor(Q.INK);
        tvConfig.setTypeface(android.graphics.Typeface.MONOSPACE);
        tvConfig.setTextIsSelectable(true);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(-1, -2);
        lp2.topMargin = Q.dp(this, 6);
        card.addView(tvConfig, lp2);

        tvWhy = UiKit.label(this, "", 11.5f);
        tvWhy.setTextColor(Q.INK2);
        tvWhy.setLineSpacing(Q.dp(this, 2), 1.0f);
        LinearLayout.LayoutParams lp3 = new LinearLayout.LayoutParams(-1, -2);
        lp3.topMargin = Q.dp(this, 6);
        card.addView(tvWhy, lp3);
        return card;
    }

    /* ══════════════════════ ② 本场共几次 ══════════════════════ */

    private View buildCountCard() {
        LinearLayout card = UiKit.card(this, Color.WHITE, Q.STROKE);
        tvCount = UiKit.label(this, "", 12.5f);
        tvCount.setTextColor(Q.INK);
        tvCount.setLineSpacing(Q.dp(this, 2), 1.0f);
        card.addView(tvCount);
        return card;
    }

    /* ══════════════════════ ③ 底部提醒 ══════════════════════ */

    private View buildTipsCard() {
        LinearLayout card = UiKit.card(this, Color.WHITE, Q.STROKE);
        TextView t = UiKit.label(this, "怎么拍才不被挑", 13.0f);
        t.setTextColor(Q.INK);
        card.addView(t);
        TextView body = UiKit.label(this,
                "· 每个框都要一张**不同**的照片，背景也别用同一面墙/同一扇窗\n"
                        + "· 户外现拍：画面里要有天空 / 楼 / 树 / 跑道，别在室内白墙前拍\n"
                        + "· 正脸、光线足、脸占满画面；别戴帽子墨镜、别开重美颜\n"
                        + "· 跑前、跑中这两张会一起进人工审核，同一张照片用两遍是最容易看出来的\n"
                        + "· 跑完这一场，用过的照片会从「待上传」里删掉；本机另留 10 天副本只用来查重，不上传\n"
                        + "· 只是「选好了还没跑」的照片**不占**查重名额 —— 只有真跑完、照片确实传上去了才记进库里\n"
                        + "· 照片只裁尾部 0 填充，图像本体一字节不改（原图什么样，传上去就什么样）",
                11.5f);
        body.setTextColor(Q.INK2);
        body.setLineSpacing(Q.dp(this, 2), 1.0f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Q.dp(this, 4);
        card.addView(body, lp);
        return card;
    }

    /* ══════════════════════ ④ 查重库 / 自检 ══════════════════════ */

    private View buildVaultCard() {
        LinearLayout card = UiKit.card(this, Color.WHITE, Q.STROKE);
        TextView t = UiKit.label(this, "查重库 / 自检", 13.0f);
        t.setTextColor(Q.INK);
        card.addView(t);

        tvVault = UiKit.label(this, "", 11.5f);
        tvVault.setTextColor(Q.INK2);
        tvVault.setLineSpacing(Q.dp(this, 2), 1.0f);
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1, -2);
        vp.topMargin = Q.dp(this, 4);
        card.addView(tvVault, vp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
        rp.topMargin = Q.dp(this, 6);

        Button check = Q.btn(this, "只查重（不开跑）", Q.SKY, 12.0f);
        Mbe.icon(check, "face", 16f);
        check.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dedupSelfCheck();
            }
        });
        Button clear = Q.btn(this, "清空查重库", Q.GRAY, 12.0f);
        Mbe.icon(clear, "clear", 16f);
        clear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmClearVault();
            }
        });
        row.addView(check, new LinearLayout.LayoutParams(0, -2, 1.0f));
        row.addView(clear, new LinearLayout.LayoutParams(0, -2, 1.0f));
        card.addView(row, rp);
        return card;
    }

    /* ══════════════════════ 刷新：读规则 → 重排框 ══════════════════════ */

    private void refresh() {
        rule = SchoolRule.loadFaceEvidence(this);
        boolean live = rule != null && rule.faceKnown();
        int healed = healVault();

        if (live) {
            tvPanel.setText(rule.panel());
        } else {
            tvPanel.setText("还没有实拉过本校规则。\n\n"
                    + "回主界面点「提取令牌」，等日志出现「[规则] 已记住本校规则」再回到这里 ——\n"
                    + "页面会按服务端回包里的 run_face_verify_config 自动生成本场的人脸框。");
        }

        String cfg = configJson(rule);
        tvConfig.setText(cfg.length() > 0 ? "run_face_verify_config 原文：\n" + cfg : "run_face_verify_config：（还没拿到）");

        List<FaceSlots.Slot> slots = FaceSlots.plan(rule);
        int have = FaceSlots.haveCount(this, slots);

        if (!live) {
            tvWhy.setText("状态：等规则（提取令牌后自动生效）");
            tvCount.setText("本场刷脸次数：未知 —— 规则拿到之前不生成框");
        } else if (!rule.faceRegistered()) {
            tvWhy.setText("状态：本校未注册刷脸服务 → 不生成人脸框，这一场 run_face_verify_id 传 0");
            tvCount.setText("本场刷脸次数：0 次");
        } else if (rule.faceAlipay()) {
            tvWhy.setText("状态：face_verify_type=2（支付宝小程序核验）→ 无需本地照片；起跑/途中/跑后会按规则跳转支付宝并轮询 Run2/getZfbFaceVerifyRecord");
            tvCount.setText("本场刷脸：跑前 " + (rule.faceStart ? "1 次" : "不扫")
                    + " · 跑中 " + (rule.faceMiddle ? (Math.max(1, rule.middleNum) + " 次，≥" + rule.middleDistance + " m") : "不扫")
                    + " · 跑后 " + (rule.faceStop ? "1 次" : "不扫")
                    + "\n（支付宝核验不生成下面的人脸照片框）");
        } else if (slots.isEmpty()) {
            tvWhy.setText("状态：注册了刷脸服务，但这一场三个开关都是 0 → 这一场不用扫");
            tvCount.setText("本场刷脸次数：0 次");
        } else {
            tvWhy.setText("状态：本场要扫 " + slots.size() + " 次（已设置 " + have + "/" + slots.size() + "）"
                    + (have == slots.size() ? " ✅ 可以开跑了" : ""));
            StringBuilder sb = new StringBuilder();
            sb.append("本场刷脸次数：").append(slots.size()).append(" 次 —— 下面自动生成 ").append(slots.size()).append(" 个框\n");
            sb.append("规则：跑前 ").append(rule.faceStart ? "扫 1 次" : "不扫")
                    .append(" · 跑中 ").append(rule.faceMiddle ? (rule.middleNum + " 次，≥" + rule.middleDistance + " m") : "不扫")
                    .append(" · 跑后 ").append(rule.faceStop ? "扫 1 次" : "不扫");
            int eng = FaceSlots.engineCount(slots);
            sb.append("\n引擎口径：本场 ").append(eng).append("/").append(slots.size())
                    .append(" 个槽全部会发（途中 type=2 × ").append(rule.faceMiddle ? Math.max(1, rule.middleNum) : 0)
                    .append("，跑后 type=1").append(rule.faceStop ? " × 1" : " × 0").append("）");
            tvCount.setText(sb.toString());
        }

        /* 5.0.6 的坑：选照片时把图写进了查重库 → 上面已经把它们剔掉了，这里如实说一句 */
        if (healed > 0) {
            tvWhy.setText(String.valueOf(tvWhy.getText()) + "\n（已从「10 天查重库」里剔掉 " + healed
                    + " 条「选照片时误记进来的」记录 —— 那是 5.0.6 的 bug，不是你重复上传）");
        }

        rebuildBoxes(slots);
        refreshVaultLine(slots);
    }

    /**
     * 把「和现在这两格逐字节相同」的查重库条目删掉。
     * 只有「选照片时被误记」才会出现这种重叠：真跑完一场留下的照片，槽里那张已经被清掉了。
     */
    private int healVault() {
        int n = 0;
        try {
            List<FaceSlots.Slot> slots = FaceSlots.plan(rule);
            long now = System.currentTimeMillis();
            for (int i = 0; i < slots.size(); i++) {
                File f = FaceSlots.file(this, slots.get(i).key);
                if (f.isFile() && f.length() > 0) {
                    n += FaceVault.forgetSameBytes(getFilesDir(), f, now);
                }
            }
            if (n > 0) {
                Log.i("LedaoTester", "[人脸页] 查重库自愈：剔掉 " + n + " 条「选照片时误记进来的」记录（5.0.6 的老 bug）");
            }
        } catch (Throwable th) {
            Log.w("LedaoTester", "[人脸页] 查重库自愈出错：" + th);
        }
        return n;
    }

    /** 底部那行「查重库现在几张」+ 两个按钮的当前状态 */
    private void refreshVaultLine(List<FaceSlots.Slot> slots) {
        if (tvVault == null) {
            return;
        }
        int n = FaceVault.count(getFilesDir(), System.currentTimeMillis());
        StringBuilder sb = new StringBuilder();
        sb.append("10 天查重库：本机 ").append(n).append(" 张（files/face_vault）");
        if (n == 0) {
            sb.append(" —— 空库，这一场的照片不会撞车");
        }
        tvVault.setText(sb.toString());
    }

    /** 🧪 只查重、不开跑：跑的就是起跑那一下用的同一段判定（FaceVault.findSame） */
    private void dedupSelfCheck() {
        if (rule != null && rule.faceAlipay()) {
            new AlertDialog.Builder(this)
                    .setTitle("起跑查重自检")
                    .setMessage("本校 face_verify_type=2 走支付宝小程序核验，不用本地照片，无需查重。")
                    .setPositiveButton("知道了", null)
                    .show();
            return;
        }
        List<FaceSlots.Slot> slots = FaceSlots.plan(rule);
        long now = System.currentTimeMillis();
        StringBuilder sb = new StringBuilder();
        boolean blocked = false;
        boolean missing = false;
        for (int i = 0; i < slots.size(); i++) {
            FaceSlots.Slot s = slots.get(i);
            File f = FaceSlots.file(this, s.key);
            if (!f.isFile() || f.length() == 0) {
                sb.append("「").append(s.name).append("」还没设照片\n");
                missing = true;
                continue;
            }
            File same = FaceVault.findSame(getFilesDir(), f, now);
            if (same != null) {
                blocked = true;
                sb.append("「").append(s.name).append("」❌ 会被拦下：和查重库里 ")
                        .append(same.getName()).append("（").append(FaceVault.when(same)).append("）是同一张\n");
            } else {
                sb.append("「").append(s.name).append("」✅ 不重复（").append(f.length() / 1024L).append(" KB）\n");
            }
        }
        sb.append("\n");
        if (missing) {
            sb.append("结论：还有格子没设，设满再看");
        } else if (blocked) {
            sb.append("结论：照现在这样点「开始跑步」，会在起跑前被「照片重复了」拦下（本场不开跑、一个包都不发）。\n")
                    .append("要么换一张没用过的，要么点下面「清空查重库」（清完同一张就能再用）。");
        } else {
            sb.append("结论：起跑查重这关会放过 ✅（这一枪只看本机查重库，不联网、不开跑、不发任何包）");
        }
        new AlertDialog.Builder(this)
                .setTitle("起跑查重自检")
                .setMessage(sb.toString())
                .setPositiveButton("知道了", null)
                .setNeutralButton("清空查重库", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int i) {
                        confirmClearVault();
                    }
                })
                .show();
    }

    private void confirmClearVault() {
        new AlertDialog.Builder(this)
                .setTitle("清空本机 10 天查重库？")
                .setMessage("清掉以后，同一张照片在本机就不再算「重复」（服务端那边有没有自己的查重，本机管不着）。\n\n"
                        + "正常情况下不需要清 —— 库里的照片都是「真跑完一场、真传上去了」的那些。")
                .setPositiveButton("清空", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int i) {
                        int n = FaceVault.clearAll(getFilesDir());
                        Log.i("LedaoTester", "[人脸页] 手动清空查重库：删掉 " + n + " 张");
                        toast("查重库已清空（" + n + " 张）");
                        refresh();
                    }
                })
                .setNegativeButton("算了", null)
                .show();
    }

    private void rebuildBoxes(List<FaceSlots.Slot> slots) {
        boxWrap.removeAllViews();
        if (slots.isEmpty()) {
            return;
        }
        for (int i = 0; i < slots.size(); i++) {
            boxWrap.addView(buildBox(slots.get(i), i));
        }
        updateFaceBtnsQuiet();
    }

    /** 主界面的「人脸上传」按钮文案跟着变（不依赖主界面是否在前台） */
    private void updateFaceBtnsQuiet() {
        try {
            sendBroadcast(new Intent("com.ledao.univ.FACE_SLOTS_CHANGED"));
        } catch (Throwable unused) {
        }
    }

    private View buildBox(final FaceSlots.Slot s, int idx) {
        LinearLayout card = UiKit.card(this, Color.WHITE, Q.STROKE);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        boolean has = FaceSlots.has(this, s.key);
        TextView title = UiKit.label(this, FaceSlots.mark(idx) + " " + s.name, 14.0f);
        title.setTextColor(Q.INK);
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1.0f));
        head.addView(Q.tag(this, has ? ("已设置 " + FaceSlots.kb(this, s.key) + "KB") : "未设置",
                has ? Q.MINT : Q.LEMON));
        head.addView(Q.tag(this, s.engine ? "本版会发" : "本版不发", s.engine ? Q.SKY : Q.GRAY));
        card.addView(head);

        TextView hint = UiKit.label(this, s.hint, 11.0f);
        hint.setTextColor(Q.INK2);
        hint.setPadding(0, Q.dp(this, 3), 0, Q.dp(this, 5));
        card.addView(hint);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        File f = FaceSlots.file(this, s.key);
        if (has) {
            row.addView(Q.avatar(this, f, 72));
        } else {
            ImageView ph = new ImageView(this);
            ph.setImageDrawable(new MbeIcon(this, "face", 30f));
            ph.setBackground(Mbe.box(this, Mbe.CREAM, 14f));
            ph.setPadding(Q.dp(this, 16), Q.dp(this, 16), Q.dp(this, 16), Q.dp(this, 16));
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(Q.dp(this, 72), Q.dp(this, 72));
            plp.rightMargin = Q.dp(this, 9);
            row.addView(ph, plp);
        }

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.VERTICAL);

        Button pick = Q.btn(this, has ? "换一张" : "选照片", has ? Q.SKY : Q.LEMON, 12.5f);
        Mbe.icon(pick, "face", 16f);
        pick.setMinimumHeight(Q.dp(this, 38));
        pick.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickPhoto(s);
            }
        });
        btns.addView(pick);

        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        Button pv = Q.btn(this, "预览", Q.GRAY, 11.5f);
        pv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                preview(s);
            }
        });
        Button del = Q.btn(this, "删除", Q.DANGER, 11.5f);
        del.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmDelete(s);
            }
        });
        line.addView(pv, new LinearLayout.LayoutParams(0, -2, 1.0f));
        line.addView(del, new LinearLayout.LayoutParams(0, -2, 1.0f));
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-1, -2);
        llp.topMargin = Q.dp(this, 4);
        btns.addView(line, llp);

        row.addView(btns, new LinearLayout.LayoutParams(0, -2, 1.0f));
        card.addView(row);
        return card;
    }

    /* ══════════════════════ 选图 / 预览 / 删除 ══════════════════════ */

    private void pickPhoto(FaceSlots.Slot s) {
        if (!ruleReadyForSlots()) {
            toast("先提取令牌拿到本校规则，再来设照片");
            return;
        }
        pendingKey = s.key;
        pendingName = s.name;
        Intent it = new Intent(Intent.ACTION_GET_CONTENT);
        it.setType("image/*");
        it.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(Intent.createChooser(it, "选一张「" + s.name + "」正脸照（户外）"), REQ_PICK);
        } catch (Throwable th) {
            toast("这台机器没有图库可用：" + th.getClass().getSimpleName());
        }
    }

    private boolean ruleReadyForSlots() {
        return rule != null && rule.faceKnown() && rule.faceRegistered();
    }

    private void preview(FaceSlots.Slot s) {
        File f = FaceSlots.file(this, s.key);
        if (!f.isFile() || f.length() == 0) {
            toast("「" + s.name + "」还没设照片");
            return;
        }
        Bitmap bm = UiKit.faceThumb(f, 1000);
        if (bm == null) {
            toast("这张图解不出来（文件可能坏了）");
            return;
        }
        ImageView iv = new ImageView(this);
        iv.setAdjustViewBounds(true);
        iv.setImageBitmap(bm);
        iv.setPadding(Q.dp(this, 6), Q.dp(this, 6), Q.dp(this, 6), Q.dp(this, 6));
        ScrollView sv = new ScrollView(this);
        sv.addView(iv);
        new AlertDialog.Builder(this)
                .setTitle(s.name + " · " + s.hint)
                .setView(sv)
                .setPositiveButton("换一张", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int i) {
                        pickPhoto(s);
                    }
                })
                .setNegativeButton("关闭", null)
                .show();
    }

    private void confirmDelete(final FaceSlots.Slot s) {
        if (!FaceSlots.has(this, s.key)) {
            toast("「" + s.name + "」本来就没设");
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("删掉「" + s.name + "」这张？")
                .setMessage("删了以后这一场这个框就是空的，开跑前会被拦住。")
                .setPositiveButton("删除", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int i) {
                        File f = FaceSlots.file(FaceUploadActivity.this, s.key);
                        if (f.delete()) {
                            toast("已删除「" + s.name + "」");
                        }
                        refresh();
                    }
                })
                .setNegativeButton("留着", null)
                .show();
    }

    /* ══════════════════════ 装照片（原图一字节不改） ══════════════════════ */

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_PICK || res != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        install(data.getData(), pendingKey, pendingName);
    }

    private void install(Uri uri, final String key, String name) {
        if (key == null || key.length() == 0) {
            return;
        }
        File tmp = new File(getFilesDir(), "face_slot_new.jpg");
        try {
            InputStream in = getContentResolver().openInputStream(uri);
            if (in == null) {
                toast("打不开这张图");
                return;
            }
            FileOutputStream out = new FileOutputStream(tmp);
            byte[] buf = new byte[8192];
            long total = 0L;
            while (true) {
                int n = in.read(buf);
                if (n <= 0) {
                    break;
                }
                total += n;
                if (total > MAX_BYTES) {
                    out.close();
                    in.close();
                    tmp.delete();
                    toast("这张图超过 8 MB，换一张");
                    return;
                }
                out.write(buf, 0, n);
            }
            out.close();
            in.close();
            if (total <= 0) {
                tmp.delete();
                toast("这个图库条目给不出内容，换一张");
                return;
            }

            /* 尾部 0 填充裁掉（图像本体不动） */
            String note = "";
            try {
                byte[] bytes = readBytes(tmp);
                if (bytes != null && bytes.length >= 128) {
                    byte[] trimmed = Ledao.jpegTrimZeroTail(bytes);
                    if (trimmed.length < bytes.length) {
                        FileOutputStream fo = new FileOutputStream(tmp);
                        fo.write(trimmed, 0, trimmed.length);
                        fo.close();
                        note = "（裁掉尾部 " + (bytes.length - trimmed.length) + " 字节 0 填充）";
                    } else if (Ledao.jpegEoi(bytes) < 0) {
                        note = "（⚠ 这张 JPEG 不完整，跑起来会先本地修一次）";
                    }
                }
            } catch (Throwable unused) {
            }

            /* 不许和别的框是同一张 */
            List<FaceSlots.Slot> slots = FaceSlots.plan(rule);
            for (int i = 0; i < slots.size(); i++) {
                FaceSlots.Slot s = slots.get(i);
                if (key.equals(s.key)) {
                    continue;
                }
                File other = FaceSlots.file(this, s.key);
                if (other.isFile() && other.length() > 0 && FaceVault.sameImage(tmp, other)) {
                    tmp.delete();
                    toast("这张和「" + s.name + "」是同一张 —— 两个框必须不一样，没存");
                    return;
                }
            }

            File target = FaceSlots.file(this, key);
            if (target.exists() && !target.delete()) {
                Log.w("LedaoTester", "旧人脸照片没删掉，直接覆盖：" + target.getName());
            }
            if (!tmp.renameTo(target)) {
                copy(tmp, target);
                tmp.delete();
            }
            /* ★ v5.0.28（2.7）：保存后按当前 uid 写 EXIF UserComment=MD5(uid)（失败不拦选图） */
            try {
                String uidNow = SchoolRule.valueOfIdent(
                        getSharedPreferences("ledao", 0).getString("ident", ""), "uid");
                if (uidNow.length() > 0) {
                    boolean exifOk = com.ledao.tester.Ledao.writeFaceExif(target, uidNow);
                    Log.i("LedaoTester", "[人脸页] EXIF UserComment="
                            + (exifOk ? "MD5(uid) 已写入" : "未改动（原字节保留）"));
                }
            } catch (Throwable ignoreExif) {
            }
            /* ★ 这里以前还有一句 FaceVault.put(target) —— 那是 5.0.6 的 bug：
               选照片 = 立刻把这张图写进「10 天查重库」，随后起跑查重拿它跟它自己比，
               必然命中「您的照片在最近存在重复上传」，而服务器上其实一次都没传过。
               查重库只能由「真跑完一场、照片确实传上去了」来写（MainActivity.archiveFaces）。 */
            Log.i("LedaoTester", String.format(Locale.US, "[人脸页] 「%s」已保存 %s  %d KB%s（这一步不占用 10 天查重名额）",
                    name, target.getName(), Long.valueOf(target.length() / 1024L), note));
            toast("已保存「" + name + "」" + note);
            refresh();
        } catch (Throwable th) {
            tmp.delete();
            Log.e("LedaoTester", "[人脸页] 保存失败", th);
            toast("保存失败：" + th.getClass().getSimpleName());
        }
    }

    private static void copy(File a, File b) throws Exception {
        InputStream in = new java.io.FileInputStream(a);
        FileOutputStream out = new FileOutputStream(b);
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
        }
        out.close();
        in.close();
    }

    private static byte[] readBytes(File f) {
        try {
            byte[] data = new byte[(int) f.length()];
            java.io.FileInputStream in = new java.io.FileInputStream(f);
            int off = 0;
            while (off < data.length) {
                int n = in.read(data, off, data.length - off);
                if (n <= 0) {
                    break;
                }
                off += n;
            }
            in.close();
            return data;
        } catch (Throwable unused) {
            return null;
        }
    }

    /* ══════════════════════ 小工具 ══════════════════════ */

    /** 从实拉回包里把 run_face_verify_config 那段原样抠出来（拿不到就空串） */
    private static String configJson(SchoolRule r) {
        if (r == null || r.raw == null) {
            return "";
        }
        String raw = r.raw;
        int i = raw.indexOf("\"run_face_verify_config\"");
        if (i < 0) {
            return "";
        }
        int brace = raw.indexOf('{', i);
        if (brace < 0) {
            return "";
        }
        int depth = 0;
        for (int p = brace; p < raw.length(); p++) {
            char c = raw.charAt(p);
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    return raw.substring(i, p + 1).replace(" ", "");
                }
            }
        }
        return "";
    }

    private void toast(String s) {
        try {
            Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
        } catch (Throwable unused) {
        }
    }
}
