package cn.meng.pingpong;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class MainActivity extends Activity {
    private MatchStore store;
    private Palette p;
    private LinearLayout root, content;
    private boolean historyPage;
    private int historyFilter;
    private Dialog currentDialog;

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new MatchStore(this);
        if (savedInstanceState != null) historyPage = savedInstanceState.getBoolean("history");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        render();
        immersive();
        if (store.recoveryWarning) toast("部分本地记录无法读取，已恢复其余记录");
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putBoolean("history", historyPage);
        super.onSaveInstanceState(out);
    }

    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) immersive();
    }

    private void immersive() {
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                controller.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(5894);
        }
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams attrs = getWindow().getAttributes();
            attrs.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(attrs);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        // Refresh wallpaper colors when returning from system personalization settings.
        if (store != null && p != null && !p.sameColors(currentPalette())) {
            if (currentDialog != null) currentDialog.dismiss();
            render();
        }
    }

    private boolean darkMode(int theme) {
        boolean systemDark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        return theme == 2 || (theme == 0 && systemDark);
    }

    private Palette currentPalette() { return new Palette(this, darkMode(store.theme), store.colorScheme); }

    private void render() {
        p = currentPalette();
        root = row();
        root.setBackgroundColor(p.background);
        root.setPadding(dp(12), dp(8), dp(20), dp(8));
        if (Build.VERSION.SDK_INT >= 28) root.setOnApplyWindowInsetsListener((v, insets) -> {
            int left = 0, right = 0;
            if (insets.getDisplayCutout() != null) {
                left = insets.getDisplayCutout().getSafeInsetLeft();
                right = insets.getDisplayCutout().getSafeInsetRight();
            }
            root.setPadding(dp(12) + left, dp(8), dp(20) + right, dp(8));
            return insets;
        });
        setContentView(root);
        root.addView(navigation(), lp(72, -1));
        content = column();
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, -1, 1);
        cp.leftMargin = dp(16);
        root.addView(content, cp);
        if (historyPage) renderHistory(); else renderScore();
    }

    private LinearLayout navigation() {
        LinearLayout rail = column();
        rail.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView logo = icon("paddle", p.primary, 32);
        LinearLayout.LayoutParams logoLp = lp(36, 36);
        logoLp.topMargin = dp(13); logoLp.bottomMargin = dp(25);
        rail.addView(logo, logoLp);
        rail.addView(navItem("score", "记分", !historyPage, () -> { historyPage = false; render(); }), lp(68, 66));
        space(rail, 6);
        rail.addView(navItem("history", "历史", historyPage, () -> { historyPage = true; render(); }), lp(68, 66));
        rail.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1));
        LinearLayout mode = action("", p.dark ? "sun" : "moon", p.surfaceHigh, p.muted, this::themeDialog);
        mode.setContentDescription("切换主题");
        rail.addView(mode, lp(48, 48));
        space(rail, 8);
        return rail;
    }

    private LinearLayout navItem(String symbol, String label, boolean selected, Runnable onClick) {
        LinearLayout item = column(); item.setGravity(Gravity.CENTER);
        LinearLayout bubble = row(); bubble.setGravity(Gravity.CENTER);
        bubble.setBackground(round(selected ? p.primaryContainer : p.background, 24));
        bubble.addView(icon(symbol, selected ? p.onPrimaryContainer : p.muted, 24), lp(24, 24));
        item.addView(bubble, lp(60, 32));
        TextView title = text(label, 12, selected ? p.primary : p.muted, selected);
        title.setGravity(Gravity.CENTER); item.addView(title, lp(-1, 27));
        clickable(item, selected ? p.primaryContainer : p.background, 20, onClick);
        item.setContentDescription(label.equals("记分") ? "比赛记分" : "历史比赛");
        return item;
    }

    private void renderScore() {
        Match m = store.active;
        LinearLayout bar = row(); bar.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titles = column();
        titles.addView(text("乒乓记分", 23, p.text, true));
        bar.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));
        bar.addView(action("新比赛", "plus", p.primary, p.onPrimary, this::newMatchDialog), lp(108, 42));
        View more = action("", "more", p.background, p.muted, null);
        more.setContentDescription("比赛选项");
        more.setOnClickListener(v -> options(v));
        LinearLayout.LayoutParams moreLp = lp(42, 42); moreLp.leftMargin = dp(8); bar.addView(more, moreLp);
        content.addView(bar, lp(-1, 56));

        LinearLayout meta = row(); meta.setGravity(Gravity.CENTER_VERTICAL);
        meta.addView(pill(m.complete ? "已完赛" : m.gameOver ? "本局结束" : "进行中", m.complete ? p.primaryContainer : p.surfaceHigh,
                m.complete ? p.primary : p.muted), lp(-2, 25));
        TextView rules = text("  " + bestOfLabel(m.bestOf) + "  ·  " + m.target + " 分制  ·  领先 2 分获胜", 11, p.muted, false);
        meta.addView(rules, new LinearLayout.LayoutParams(0, -2, 1));
        TextView auto = text("●  已自动保存", 10, p.primary, false); meta.addView(auto);
        content.addView(meta, lp(-1, 36));

        LinearLayout board = row(); board.setGravity(Gravity.CENTER_VERTICAL);
        int left = m.swapped ? 1 : 0;
        board.addView(scoreCard(left), new LinearLayout.LayoutParams(0, -1, 1));
        board.addView(matchCenter(), lp(112, -1));
        board.addView(scoreCard(1 - left), new LinearLayout.LayoutParams(0, -1, 1));
        content.addView(board, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout bottom = row(); bottom.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout undo = action("撤销上一分", "undo", p.surfaceHigh, m.hasPoints() ? p.text : p.muted, () -> {
            int game = m.currentGame();
            if (m.undo()) {
                if (m.currentGame() < game) m.swapped = !m.swapped;
                persist(); render();
            }
        });
        undo.setEnabled(m.hasPoints()); undo.setAlpha(m.hasPoints() ? 1f : .45f);
        bottom.addView(undo, lp(126, 40));
        LinearLayout swap = action("交换场地", "swap", p.background, p.muted, () -> {
            m.swapped = !m.swapped; persist(); render();
        });
        LinearLayout.LayoutParams swapLp = lp(120, 40); swapLp.leftMargin = dp(8); bottom.addView(swap, swapLp);
        LinearLayout gameScores = row(); gameScores.setGravity(Gravity.CENTER_VERTICAL);
        if (m.games.isEmpty()) {
            gameScores.addView(text("点击选手区域，记下每一分", 11, p.muted, false));
        } else {
            TextView label = text("局分  ", 11, p.muted, false); gameScores.addView(label);
            for (int i = 0; i < m.games.size(); i++) {
                int[] g = m.games.get(i);
                TextView score = pill(g[left] + " : " + g[1 - left], p.surface, p.muted);
                score.setContentDescription("第" + (i + 1) + "局，" + m.names[left] + g[left] + "比" + g[1-left]);
                LinearLayout.LayoutParams sl = lp(-2, 28); sl.leftMargin = dp(5); gameScores.addView(score, sl);
            }
        }
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false); scroll.setFillViewport(true);
        gameScores.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        scroll.addView(gameScores, new ViewGroup.LayoutParams(-1, -1));
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(0, dp(40), 1); gl.leftMargin = dp(12);
        bottom.addView(scroll, gl);
        LinearLayout.LayoutParams bottomLp = lp(-1, 52); bottomLp.topMargin = dp(4); content.addView(bottom, bottomLp);
    }

    private LinearLayout scoreCard(int player) {
        Match m = store.active;
        int container = player == 0 ? p.primaryContainer : p.secondaryContainer;
        int ink = player == 0 ? p.onPrimaryContainer : p.onSecondaryContainer;
        LinearLayout card = column(); card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(20), dp(14), dp(20), dp(12));
        clickable(card, container, 28, () -> {
            if (m.addPoint(player)) {
                card.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
                persist(); render();
            }
        });
        card.setContentDescription(m.names[player] + "加一分");
        if (m.gameOver) card.setOnClickListener(null);
        LinearLayout top = row(); top.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = text(m.names[player], 18, ink, true);
        name.setSingleLine(); name.setEllipsize(TextUtils.TruncateAt.END);
        top.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        if (!m.gameOver && m.server() == player) {
            TextView serve = pill("● 发球", p.surface, ink);
            top.addView(serve, lp(64, 27));
        } else if (m.complete && m.winner() == player) {
            top.addView(icon("trophy", ink, 24), lp(24, 24));
        }
        card.addView(top, lp(-1, 32));
        TextView score = text(String.valueOf(m.points[player]), 120, ink, false);
        score.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        score.setGravity(Gravity.CENTER); score.setIncludeFontPadding(false);
        score.setAutoSizeTextTypeUniformWithConfiguration(40, 164, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        card.addView(score, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout footer = row(); footer.setGravity(Gravity.CENTER);
        if (!m.gameOver) {
            footer.addView(icon("plus", ink, 19), lp(19, 19));
            TextView caption = text("  记 1 分", 12, ink, true); footer.addView(caption);
        } else {
            footer.addView(text(m.points[player] > m.points[1 - player] ? "本局获胜" : "本局结束", 12, ink, true));
        }
        card.addView(footer, lp(-1, 25));
        return card;
    }

    private LinearLayout matchCenter() {
        Match m = store.active;
        int left = m.swapped ? 1 : 0;
        boolean compact = getResources().getConfiguration().screenHeightDp < 360;
        LinearLayout center = column(); center.setGravity(Gravity.CENTER);
        TextView game = pill("第 " + m.currentGame() + " 局", p.surfaceHigh, p.muted);
        center.addView(game, lp(-2, compact ? 22 : 28));
        space(center, compact ? 4 : 10);
        TextView big = text(m.wins[left] + " : " + m.wins[1 - left], compact ? 30 : 34, p.text, true);
        big.setGravity(Gravity.CENTER); big.setContentDescription("大比分 " + m.wins[left] + "比" + m.wins[1-left]);
        center.addView(big, lp(-1, compact ? 40 : 46));
        TextView caption = text("大比分", 11, p.muted, false); caption.setGravity(Gravity.CENTER);
        center.addView(caption);
        space(center, compact ? 4 : 12);
        String status;
        if (m.complete) status = "比赛结束";
        else if (m.gameOver) status = "本局已结束";
        else if (m.isDeuce()) status = m.points[0] == m.points[1] ? "平分 · 逐分换发" : "局点 · 逐分换发";
        else if (m.isGamePoint(0) || m.isGamePoint(1)) status = "局点";
        else status = "先赢 " + (m.bestOf / 2 + 1) + " 局获胜";
        TextView statusText = text(status, 10, m.isDeuce() || m.isGamePoint(0) || m.isGamePoint(1) ? p.primary : p.muted, false);
        statusText.setGravity(Gravity.CENTER); center.addView(statusText);
        if (m.gameOver) {
            space(center, compact ? 6 : 12);
            LinearLayout next = action(m.complete ? "查看结果" : "下一局", m.complete ? null : "chevron",
                    p.primary, p.onPrimary, () -> {
                        if (m.complete) showDetail(m);
                        else { m.nextGame(); m.swapped = !m.swapped; persist(); render(); }
                    });
            center.addView(next, lp(98, compact ? 34 : 40));
        }
        return center;
    }

    private void options(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add("修改选手名字");
        menu.getMenu().add("比赛规则");
        menu.getMenu().add("外观主题");
        menu.getMenu().add("结束并保存");
        menu.setOnMenuItemClickListener(item -> {
            switch (item.getTitle().toString()) {
                case "修改选手名字": renameDialog(); break;
                case "比赛规则": rulesDialog(); break;
                case "外观主题": themeDialog(); break;
                case "结束并保存":
                    if (!store.active.hasPoints()) toast("记下第一分后就可以保存比赛");
                    else if (store.active.complete) { historyPage = true; render(); }
                    else endDialog();
                    break;
            }
            return true;
        });
        menu.show();
    }

    private void renderHistory() {
        LinearLayout header = row(); header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titles = column();
        titles.addView(text("比赛历史", 23, p.text, true));
        titles.addView(text("留住每一次交锋。", 11, p.muted, false));
        header.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));
        header.addView(action("继续记分", "back", p.primaryContainer, p.onPrimaryContainer,
                () -> { historyPage = false; render(); }), lp(116, 42));
        content.addView(header, lp(-1, 58));
        int complete = 0; for (Match match : store.history) if (match.complete) complete++;
        LinearLayout summary = row(); summary.setGravity(Gravity.CENTER_VERTICAL);
        summary.addView(text("共 " + store.history.size() + " 场比赛", 12, p.text, true));
        TextView count = text("  /  " + complete + " 场已完成", 11, p.muted, false);
        summary.addView(count, new LinearLayout.LayoutParams(0, -2, 1));
        String[] filters = {"全部", "已完成", "未完赛"};
        for (int i = 0; i < filters.length; i++) {
            final int filter = i;
            LinearLayout button = action(filters[i], null, historyFilter == i ? p.primaryContainer : p.background,
                    historyFilter == i ? p.primary : p.muted, () -> { historyFilter = filter; render(); });
            summary.addView(button, lp(76, 32));
        }
        content.addView(summary, lp(-1, 48));
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true); scroll.setVerticalScrollBarEnabled(false);
        LinearLayout list = column(); list.setPadding(0, dp(4), 0, dp(8));
        scroll.addView(list, new ViewGroup.LayoutParams(-1, -1));
        int visible = 0;
        for (Match match : store.history) {
            if (historyFilter == 1 && !match.complete || historyFilter == 2 && match.complete) continue;
            LinearLayout.LayoutParams rowLp = lp(-1, 100); rowLp.bottomMargin = dp(10);
            list.addView(historyCard(match), rowLp); visible++;
        }
        if (visible == 0) {
            list.setGravity(Gravity.CENTER);
            LinearLayout circle = row(); circle.setGravity(Gravity.CENTER); circle.setBackground(round(p.primaryContainer, 24));
            circle.addView(icon("history", p.primary, 32), lp(32, 32)); list.addView(circle, lp(64, 64));
            space(list, 14);
            list.addView(text(store.history.isEmpty() ? "你的第一场比赛，值得被记住" : "这里还没有比赛", 17, p.text, true));
            space(list, 6);
            list.addView(text("完赛或手动结束后，比分会自动收录在这里", 12, p.muted, false));
            space(list, 16);
            list.addView(action("去记一场", "plus", p.primary, p.onPrimary,
                    () -> { historyPage = false; render(); }), lp(128, 42));
        }
        content.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        TextView local = text("仅保存在此设备  ·  无需登录", 10, p.muted, false);
        local.setGravity(Gravity.CENTER); content.addView(local, lp(-1, 24));
    }

    private LinearLayout historyCard(Match m) {
        LinearLayout card = column(); card.setPadding(dp(18), dp(12), dp(16), dp(10));
        clickable(card, p.surface, 22, () -> showDetail(m));
        LinearLayout top = row(); top.setGravity(Gravity.CENTER_VERTICAL);
        TextView date = text(date(m.startedAt, "MM 月 dd 日  HH:mm") + "  ·  " + bestOfLabel(m.bestOf), 10, p.muted, false);
        top.addView(date, new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(pill(m.complete ? "已完成" : "未完赛", m.complete ? p.primaryContainer : p.surfaceHigh,
                m.complete ? p.primary : p.muted), lp(-2, 23));
        card.addView(top, lp(-1, 25));
        LinearLayout match = row(); match.setGravity(Gravity.CENTER_VERTICAL);
        TextView a = text(m.names[0], 17, m.winner() == 0 ? p.primary : p.text, true);
        a.setSingleLine(); a.setEllipsize(TextUtils.TruncateAt.END);
        match.addView(a, new LinearLayout.LayoutParams(0, -2, 1));
        TextView wins = text(m.wins[0] + " : " + m.wins[1], 26, p.text, true); wins.setGravity(Gravity.CENTER);
        match.addView(wins, lp(100, -2));
        TextView b = text(m.names[1], 17, m.winner() == 1 ? p.primary : p.text, true);
        b.setGravity(Gravity.RIGHT); b.setSingleLine(); b.setEllipsize(TextUtils.TruncateAt.END);
        match.addView(b, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams arrow = lp(18, 18); arrow.leftMargin = dp(14);
        match.addView(icon("chevron", p.muted, 18), arrow);
        card.addView(match, lp(-1, 35));
        StringBuilder scores = new StringBuilder();
        for (int[] game : m.games) { if (scores.length() > 0) scores.append("    "); scores.append(game[0]).append("–").append(game[1]); }
        if (!m.gameOver && m.hasPoints()) scores.append(scores.length() > 0 ? "    " : "").append(m.points[0]).append("–").append(m.points[1]).append("（未结束）");
        TextView detail = text(scores.toString(), 10, p.muted, false); detail.setSingleLine(); detail.setEllipsize(TextUtils.TruncateAt.END);
        card.addView(detail);
        return card;
    }

    private void showDetail(Match m) {
        LinearLayout body = column();
        LinearLayout summary = row(); summary.setGravity(Gravity.CENTER);
        TextView a = text(m.names[0], 18, p.primary, true); a.setGravity(Gravity.CENTER); a.setMaxLines(2);
        summary.addView(a, new LinearLayout.LayoutParams(0, -2, 1));
        TextView wins = text(m.wins[0] + " : " + m.wins[1], 40, p.text, true); wins.setGravity(Gravity.CENTER);
        summary.addView(wins, lp(110, 60));
        TextView b = text(m.names[1], 18, p.onSecondaryContainer, true); b.setGravity(Gravity.CENTER); b.setMaxLines(2);
        summary.addView(b, new LinearLayout.LayoutParams(0, -2, 1)); body.addView(summary, lp(-1, 64));
        space(body, 10);
        for (int i = 0; i < m.games.size(); i++) body.addView(gameRow("第 " + (i + 1) + " 局", m.games.get(i), true), lp(-1, 42));
        if (!m.gameOver) body.addView(gameRow("第 " + m.currentGame() + " 局 · 未结束", m.points, false), lp(-1, 42));
        space(body, 12);
        long duration = Math.max(0, (m.endedAt > 0 ? m.endedAt : System.currentTimeMillis()) - m.startedAt) / 60000;
        body.addView(text(date(m.startedAt, "yyyy 年 MM 月 dd 日 HH:mm") + "  ·  " + (duration < 1 ? "不足 1 分钟" : duration + " 分钟"), 11, p.muted, false));
        String title = m.complete ? "比赛结果" : "未完赛记录";
        String subtitle = m.complete ? m.names[m.winner()] + " 赢下了这场比赛" : "已保留局分与结束时的小比分";
        showDialog(title, subtitle, body, "完成", () -> currentDialog.dismiss(), "删除记录", () -> {
            currentDialog.dismiss(); deleteDialog(m);
        });
    }

    private LinearLayout gameRow(String title, int[] score, boolean finished) {
        LinearLayout line = row(); line.setGravity(Gravity.CENTER_VERTICAL);
        TextView label = text(title, 12, p.muted, false); line.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
        TextView a = text(String.valueOf(score[0]), 19, finished && score[0] > score[1] ? p.primary : p.text, true); a.setGravity(Gravity.CENTER);
        TextView sep = text(":", 15, p.muted, false); sep.setGravity(Gravity.CENTER);
        TextView b = text(String.valueOf(score[1]), 19, finished && score[1] > score[0] ? p.primary : p.text, true); b.setGravity(Gravity.CENTER);
        line.addView(a, lp(50, -2)); line.addView(sep, lp(20, -2)); line.addView(b, lp(50, -2));
        return line;
    }

    private void newMatchDialog() {
        Match old = store.active;
        LinearLayout body = column();
        EditText[] names = nameFields(body, old.names[0], old.names[1]);
        int[] bestOf = {old.bestOf}, target = {old.target}, first = {0};
        label(body, "赛制");
        body.addView(choices(new String[]{"一局定胜", "三局两胜", "五局三胜", "七局四胜"},
                new int[]{1, 3, 5, 7}, bestOf), lp(-1, 40));
        label(body, "每局分数");
        body.addView(choices(new String[]{"11 分制", "21 分制"}, new int[]{11, 21}, target), lp(-1, 40));
        label(body, "首局先发球");
        body.addView(choices(new String[]{"左侧选手（A）", "右侧选手（B）"}, new int[]{0, 1}, first), lp(-1, 40));
        if (old.hasPoints() && !old.complete) {
            space(body, 12); body.addView(text("当前比赛将保存为未完赛记录。", 11, p.muted, false));
        }
        showDialog("开始一场新比赛", "选好对手，把注意力交给球台。", body, "开始记分", () -> {
            String a = validName(names[0], "选手 A"), b = validName(names[1], "选手 B");
            boolean saved = store.newMatch(MatchStore.fresh(a, b, bestOf[0], target[0], first[0]));
            if (!saved) toast("保存失败，请检查设备存储空间");
            currentDialog.dismiss(); historyPage = false; render();
        }, "取消", () -> currentDialog.dismiss());
    }

    private void renameDialog() {
        LinearLayout body = column();
        EditText[] names = nameFields(body, store.active.names[0], store.active.names[1]);
        showDialog("修改选手名字", "名字会与这场比赛一起保存。", body, "保存", () -> {
            store.active.names[0] = validName(names[0], "选手 A");
            store.active.names[1] = validName(names[1], "选手 B");
            persist(); currentDialog.dismiss(); render();
        }, "取消", () -> currentDialog.dismiss());
    }

    private EditText[] nameFields(LinearLayout body, String a, String b) {
        LinearLayout inputs = row();
        LinearLayout left = column(), right = column();
        label(left, "选手 A"); label(right, "选手 B");
        EditText inputA = input(a), inputB = input(b);
        left.addView(inputA, lp(-1, 48)); right.addView(inputB, lp(-1, 48));
        LinearLayout.LayoutParams one = new LinearLayout.LayoutParams(0, -2, 1); one.rightMargin = dp(8);
        LinearLayout.LayoutParams two = new LinearLayout.LayoutParams(0, -2, 1); two.leftMargin = dp(8);
        inputs.addView(left, one); inputs.addView(right, two); body.addView(inputs);
        return new EditText[]{inputA, inputB};
    }

    private EditText input(String value) {
        EditText input = new EditText(this); input.setText(value); input.setTextSize(15); input.setTextColor(p.text);
        input.setSingleLine(); input.setSelectAllOnFocus(true); input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(12)});
        input.setPadding(dp(14), 0, dp(14), 0); input.setBackground(round(p.surfaceHigh, 12));
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        return input;
    }

    private String validName(EditText input, String fallback) { String name = input.getText().toString().trim(); return name.isEmpty() ? fallback : name; }

    private LinearLayout choices(String[] labels, int[] values, int[] selected) {
        return choices(labels, values, selected, null);
    }

    private LinearLayout choices(String[] labels, int[] values, int[] selected, Runnable onChange) {
        LinearLayout group = row(); group.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < labels.length; i++) {
            final int value = values[i];
            TextView button = text(labels[i], 12, selected[0] == value ? p.onPrimaryContainer : p.muted, selected[0] == value);
            button.setGravity(Gravity.CENTER); button.setSingleLine();
            button.setBackground(round(selected[0] == value ? p.primaryContainer : p.surfaceHigh, 20));
            LinearLayout.LayoutParams b = new LinearLayout.LayoutParams(0, -1, 1); if (i > 0) b.leftMargin = dp(6);
            group.addView(button, b); button.setOnClickListener(v -> {
                selected[0] = value;
                for (int j = 0; j < group.getChildCount(); j++) {
                    TextView child = (TextView) group.getChildAt(j); boolean active = values[j] == value;
                    child.setBackground(round(active ? p.primaryContainer : p.surfaceHigh, 20));
                    child.setTextColor(active ? p.onPrimaryContainer : p.muted);
                    child.setTypeface(Typeface.create("sans-serif", active ? Typeface.BOLD : Typeface.NORMAL));
                    child.setSelected(active);
                }
                if (onChange != null) onChange.run();
            });
            button.setSelected(selected[0] == value);
        }
        return group;
    }

    private void themeDialog() {
        LinearLayout body = column();
        boolean compact = getResources().getConfiguration().screenHeightDp < 360;
        int[] theme = {store.theme};
        int[] scheme = {store.colorScheme};
        LinearLayout swatches = row();
        if (!compact) label(body, "明暗模式");
        body.addView(choices(new String[]{"跟随系统", "浅色", "深色"}, new int[]{0, 1, 2}, theme,
                () -> paletteChoices(swatches, scheme, theme)), lp(-1, compact ? 36 : 40));
        if (compact) space(body, 8); else label(body, "配色方案");
        paletteChoices(swatches, scheme, theme);
        body.addView(swatches, lp(-1, compact ? 68 : 84));
        space(body, compact ? 8 : 10);
        body.addView(text(Build.VERSION.SDK_INT >= 31 ? "动态配色随系统壁纸变化，双方使用不同色调。"
                : "动态配色支持 Android 12 及以上；此设备使用薄荷绿替代。", 11, p.muted, false));
        showDialog("外观主题", "选择明暗模式，为双方配上喜欢的颜色。", body, "应用", () -> {
            store.theme = theme[0]; store.colorScheme = scheme[0];
            persist(); currentDialog.dismiss(); render();
        }, "取消", () -> currentDialog.dismiss());
    }

    private void paletteChoices(LinearLayout group, int[] selected, int[] theme) {
        group.removeAllViews();
        for (int i = 0; i < Palette.NAMES.length; i++) {
            final int scheme = i;
            Palette preview = new Palette(this, darkMode(theme[0]), i);
            boolean active = selected[0] == i;
            LinearLayout card = column(); card.setGravity(Gravity.CENTER);
            GradientDrawable outline = round(active ? p.primaryContainer : p.surfaceHigh, 16);
            outline.setStroke(dp(active ? 2 : 1), active ? p.primary : p.line);
            card.setBackground(outline); card.setSelected(active); card.setFocusable(true);
            card.setContentDescription(Palette.NAMES[i] + "主题");
            LinearLayout dots = row(); dots.setGravity(Gravity.CENTER);
            View a = new View(this), b = new View(this);
            GradientDrawable aBorder = round(preview.primaryContainer, 24); aBorder.setStroke(dp(1), preview.onPrimaryContainer);
            GradientDrawable bBorder = round(preview.secondaryContainer, 24); bBorder.setStroke(dp(1), preview.onSecondaryContainer);
            a.setBackground(aBorder); b.setBackground(bBorder);
            dots.addView(a, lp(24, 24));
            LinearLayout.LayoutParams gap = lp(24, 24); gap.leftMargin = dp(3); dots.addView(b, gap);
            card.addView(dots, lp(-1, 34));
            TextView title = text(Palette.NAMES[i], 10, active ? p.onPrimaryContainer : p.text, active);
            title.setSingleLine(); title.setGravity(Gravity.CENTER); card.addView(title, lp(-1, 24));
            LinearLayout.LayoutParams cell = new LinearLayout.LayoutParams(0, -1, 1);
            if (i > 0) cell.leftMargin = dp(6);
            group.addView(card, cell);
            card.setOnClickListener(v -> { selected[0] = scheme; paletteChoices(group, selected, theme); });
        }
    }

    private void rulesDialog() {
        LinearLayout body = column();
        TextView rules = text("11 分制：每 2 分换发球；10 平后每 1 分换发球。\n\n21 分制：每 5 分换发球；20 平后每 1 分换发球。\n\n每局须领先 2 分获胜，局数达到赛制要求后自动结束比赛。下一局会自动交换场地，先发球选手轮换。\n\n决胜局一方先到 5 分（21 分制为 10 分）时，请点击“交换场地”。交换场地不会改变选手的得分和发球顺序。\n\n“撤销上一分”可跨局恢复比分。比赛过程中自动保存，完赛或手动结束后可在历史中查看。", 13, p.text, false);
        rules.setLineSpacing(dp(3), 1); body.addView(rules);
        showDialog("比赛规则", "单打计分 · 领先两分获胜", body, "知道了", () -> currentDialog.dismiss(), null, null);
    }

    private void endDialog() {
        LinearLayout body = column();
        body.addView(text("本场比赛的小比分和大比分会保留在历史中，并标记为未完赛。", 14, p.text, false));
        showDialog("结束当前比赛？", "比分会保存，方便以后回看。", body, "结束并保存", () -> {
            Match m = store.active;
            boolean saved = store.newMatch(MatchStore.fresh(m.names[0], m.names[1], m.bestOf, m.target, m.firstServer));
            if (!saved) toast("保存失败，请检查设备存储空间");
            currentDialog.dismiss(); historyPage = true; render();
        }, "继续比赛", () -> currentDialog.dismiss());
    }

    private void deleteDialog(Match m) {
        LinearLayout body = column();
        body.addView(text(m.names[0] + "  " + m.wins[0] + " : " + m.wins[1] + "  " + m.names[1] + "\n删除后无法恢复。", 14, p.text, false));
        showDialog("删除这场记录？", date(m.startedAt, "yyyy/MM/dd HH:mm"), body, "删除", () -> {
            if (!store.delete(m.id)) toast("保存失败，请检查设备存储空间");
            currentDialog.dismiss(); render();
        }, "取消", () -> currentDialog.dismiss());
    }

    private void showDialog(String title, String subtitle, LinearLayout body, String positive,
                            Runnable yes, String negative, Runnable no) {
        if (currentDialog != null && currentDialog.isShowing()) currentDialog.dismiss();
        Dialog dialog = new Dialog(this); dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout shell = column(); shell.setPadding(dp(24), dp(20), dp(24), dp(16));
        shell.setBackground(round(p.surface, 28));
        shell.addView(text(title, 22, p.text, true));
        TextView sub = text(subtitle, 11, p.muted, false);
        sub.setPadding(0, dp(4), 0, dp(10)); shell.addView(sub);
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int screenHeight = getResources().getDisplayMetrics().heightPixels;
        int width = Math.min(dp(560), screenWidth - dp(48));
        body.measure(View.MeasureSpec.makeMeasureSpec(width - dp(48), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int bodyHeight = Math.min(body.getMeasuredHeight(), Math.max(dp(72), screenHeight - dp(172)));
        ScrollView scroll = new ScrollView(this); scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(body); shell.addView(scroll, lp(-1, Math.max(1, (int) (bodyHeight / getResources().getDisplayMetrics().density))));
        LinearLayout actions = row(); actions.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        if (negative != null) {
            LinearLayout cancel = action(negative, null, p.surface, p.primary, no);
            actions.addView(cancel, lp(-2, 42));
            View gap = new View(this); actions.addView(gap, lp(12, 1));
        }
        actions.addView(action(positive, null, p.primary, p.onPrimary, yes), lp(-2, 42));
        LinearLayout.LayoutParams al = lp(-1, 48); al.topMargin = dp(14); shell.addView(actions, al);
        dialog.setContentView(shell);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(.35f);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        dialog.show(); if (window != null) window.setLayout(width, -2);
        currentDialog = dialog;
    }

    private void persist() { if (!store.save()) toast("保存失败，请检查设备存储空间"); }
    private void toast(String message) { Toast.makeText(this, message, Toast.LENGTH_SHORT).show(); }
    private String date(long time, String pattern) { return new SimpleDateFormat(pattern, Locale.CHINA).format(new Date(time)); }
    private String bestOfLabel(int bestOf) { return bestOf == 1 ? "一局定胜" : bestOf == 3 ? "三局两胜" : bestOf == 5 ? "五局三胜" : "七局四胜"; }

    private LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout row() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); return l; }
    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w < 0 ? w : dp(w), h < 0 ? h : dp(h)); }
    private void space(LinearLayout l, int height) { l.addView(new View(this), lp(1, height)); }
    private TextView text(String value, float size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        t.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        t.setIncludeFontPadding(false); return t;
    }
    private TextView pill(String label, int background, int color) {
        TextView t = text(label, 10, color, true); t.setGravity(Gravity.CENTER);
        t.setPadding(dp(10), 0, dp(10), 0); t.setBackground(round(background, 20)); return t;
    }
    private void label(LinearLayout l, String value) {
        TextView label = text(value, 11, p.muted, true); label.setPadding(0, dp(12), 0, dp(8)); l.addView(label);
    }
    private ImageView icon(String symbol, int color, int size) {
        ImageView image = new ImageView(this); image.setImageDrawable(new Symbol(symbol, color));
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); return image;
    }
    private GradientDrawable round(int color, int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    private void clickable(View view, int color, int radius, Runnable run) {
        view.setBackground(new RippleDrawable(ColorStateList.valueOf((p.primary & 0x00FFFFFF) | 0x22000000),
                round(color, radius), round(0xFFFFFFFF, radius)));
        view.setClipToOutline(true); view.setFocusable(true); view.setClickable(true);
        if (run != null) view.setOnClickListener(v -> run.run());
    }
    private LinearLayout action(String label, String symbol, int background, int ink, Runnable run) {
        LinearLayout button = row(); button.setGravity(Gravity.CENTER); button.setPadding(dp(14), 0, dp(14), 0);
        clickable(button, background, 24, run);
        if (symbol != null) {
            button.addView(icon(symbol, ink, 19), lp(19, 19));
            if (!label.isEmpty()) button.addView(new View(this), lp(7, 1));
        }
        if (!label.isEmpty()) {
            TextView title = text(label, 12, ink, true); title.setSingleLine(); button.addView(title);
        }
        button.setContentDescription(label); button.setMinimumWidth(dp(label.isEmpty() ? 44 : 64));
        return button;
    }

    @Override public void onBackPressed() {
        if (historyPage) { historyPage = false; render(); }
        else super.onBackPressed();
    }
}
