package bettervocab;

import basemod.ModPanel;
import bettervocab.Lexicon.Book;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Matrix4;
import com.megacrit.cardcrawl.core.CardCrawlGame;
import com.megacrit.cardcrawl.helpers.ImageMaster;
import com.megacrit.cardcrawl.helpers.input.InputHelper;
import java.time.LocalDate;
import java.util.*;
import static com.megacrit.cardcrawl.core.Settings.*;

final class VocabularyPanel extends ModPanel {
    private enum Tab { PICK, STATS, LEARNED }
    private static final int ROWS = 6;
    private static final Color HIGHLIGHT = Color.valueOf("f2d48823");
    private static final Color BACKDROP = Color.valueOf("060a10de");
    private final Matrix4 original = new Matrix4(), frame = new Matrix4();
    private static final String[] FILTERS = {"未选", "已选", "全部"};
    private final Study study;
    private final Study.Data data;
    private final BetterVocab mod;
    private final Chart chart;
    private final List<String> rows = new ArrayList<>();
    private Tab tab = Tab.PICK;
    private boolean books, searching;
    private int page, filter, day, unselected, slots;
    private String query = "", focus;
    private String previewWord;
    private List<String> heading, meaning, details;
    private int detailPage;
    private Study.Batch batch;
    private boolean click;
    private Ui ui;

    VocabularyPanel(Study study, BetterVocab mod) {
        this.study = study;
        this.data = study.data;
        this.mod = mod;
        chart = new Chart(study);
    }

    private void rebuild() {
        day = Study.today();
        slots = study.newSlots(day);
        rows.clear();
        unselected = 0;
        if (tab == Tab.LEARNED) {
            rows.addAll(data.learned.keySet());
            Collections.reverse(rows);
            rows.sort(Comparator.comparingInt((String w) -> data.learned.get(w).lastDay).reversed());
        } else if (tab == Tab.PICK) {
            for (String word : study.bookWords()) {
                boolean fresh = study.isNew(word);
                if (fresh) unselected++;
                if (filter == 2 || filter == 0 && fresh) rows.add(word);
            }
            if (filter == 1) rows.addAll(data.selected);
        } else {
            chart.refresh(day);
        }
        if (!query.isEmpty()) rows.removeIf(w -> !w.toLowerCase(Locale.ROOT).contains(query));
        page = Math.max(0, Math.min(page, lastPage()));
        previewWord = null;
        focus = page * ROWS < rows.size() ? rows.get(page * ROWS) : null;
    }

    private void resetList() {
        query = "";
        searching = false;
        page = 0;
        rebuild();
    }

    private void changed() {
        mod.save();
        rebuild();
    }

    private int lastPage() { return Math.max(0, (rows.size() - 1) / ROWS); }

    @Override
    public void render(SpriteBatch sb) {
        Ui layout = Ui.panel(sb);
        sb.setColor(BACKDROP);
        sb.draw(ImageMaster.WHITE_SQUARE_IMG, 0, 0, WIDTH, HEIGHT);
        // BaseMod anchors its background at (960 * Settings.scale, OPTION_Y).
        float ratio = layout.scale / scale;
        original.set(sb.getTransformMatrix());
        frame.set(original).translate(WIDTH / 2f, layout.originY, 0)
                .scale(ratio, ratio, 1).translate(-960 * scale, -OPTION_Y, 0);
        sb.setTransformMatrix(frame);
        super.renderBg(sb);
        sb.setTransformMatrix(original);
        paint(layout);
    }

    @Override
    public void update() {
        if (day != Study.today()) rebuild();
        if (InputHelper.pressedEscape && details != null) {
            InputHelper.pressedEscape = false;
            details = null;
        } else if (InputHelper.pressedEscape && (batch != null || books || searching || !query.isEmpty())) {
            InputHelper.pressedEscape = false;
            batch = null;
            books = false;
            resetList();
        }
        if (details == null && tab == Tab.PICK && !books && batch == null && InputHelper.isPasteJustPressed()) paste();
        else if (searching && batch == null && !books) type();
        click = InputHelper.justClickedLeft;
        paint(Ui.panel(null));
        super.update();
        if (!isUp) {
            day = 0;
            books = searching = false;
            batch = null;
            details = null;
            query = "";
        }
    }

    private void paste() {
        String text = Gdx.app.getClipboard().getContents();
        batch = study.preview(text == null ? "" : text);
        searching = false;
        page = 0;
    }

    private void type() {
        String before = query;
        if (Gdx.input.isKeyJustPressed(Keys.ENTER)) searching = false;
        if (!query.isEmpty() && Gdx.input.isKeyJustPressed(Keys.BACKSPACE))
            query = query.substring(0, query.length() - 1);
        if (!InputHelper.isShortcutModifierKeyPressed()) {
            for (int key = Keys.A; key <= Keys.Z; key++) {
                if (Gdx.input.isKeyJustPressed(key)) query += (char) ('a' + key - Keys.A);
            }
            if (Gdx.input.isKeyJustPressed(Keys.SPACE)) query += " ";
            if (Gdx.input.isKeyJustPressed(Keys.MINUS)) query += "-";
            if (Gdx.input.isKeyJustPressed(Keys.APOSTROPHE)) query += "'";
        }
        if (!before.equals(query)) {
            page = 0;
            rebuild();
        }
    }

    private boolean hit(float x, float y, float w, float h) {
        if (ui.sb != null || !click || !ui.over(x, y, w, h)) return false;
        click = false;
        CardCrawlGame.sound.play("UI_CLICK_1");
        return true;
    }

    private boolean button(String text, float x, float y, float width, boolean selected) {
        boolean hover = ui.over(x, y, width, 48);
        if (hover) ui.rect(x, y, width, 44, HIGHLIGHT);
        ui.title(text, x, y, width - 12, 18, selected || hover ? GOLD_COLOR : CREAM_COLOR);
        if (selected) ui.rect(x, y - 22, width - 22, 3, GOLD_COLOR);
        return hit(x, y, width, 48);
    }

    private void paint(Ui context) {
        ui = context;
        if (day == 0) rebuild();
        if (details != null) { definitions(); return; }
        if (batch != null) { importPreview(); return; }
        if (books) { bookPicker(); return; }
        String[] tabs = {"选词", "统计", "已学 " + data.learned.size()};
        for (int i = 0; i < tabs.length; i++) {
            if (button(tabs[i], -507 + i * 159, 251, 140, tab.ordinal() == i)) {
                tab = Tab.values()[i];
                resetList();
            }
        }
        if (button("−", 105, 251, 58, false)) {
            data.target = Math.max(0, data.target - 5);
            changed();
        }
        ui.title("每日 " + data.target, 220, 251, 150, 18, GOLD_COLOR);
        if (button("+", 335, 251, 58, false)) {
            data.target += 5;
            changed();
        }
        toggle(418, 251, data.enabled);
        if (button("回合背词", 518, 251, 145, false) || hit(418, 251, 48, 48)) {
            data.enabled = !data.enabled;
            changed();
        }
        ui.rect(0, 211, 1170, 2, Ui.RULE);
        if (tab == Tab.STATS) {
            if (button("认知情况", -480, 157, 161, !chart.split)) chart.split = false;
            if (button("复习 / 新学", -302, 157, 161, chart.split)) chart.split = true;
            if (button("上周", 260, 157, 110, false)) chart.shift(-7);
            if (button("今天", 385, 157, 110, false)) chart.shift(0);
            if (button("下周", 510, 157, 110, false)) chart.shift(7);
            chart.draw(ui);
        } else {
            words();
        }
        if (mod.saveFailed) ui.label("学习记录保存失败", 0, -385, 400, 18, RED_TEXT_COLOR);
    }

    private void toggle(float x, float y, boolean on) {
        ui.image(ImageMaster.OPTION_TOGGLE, x, y, 34, 34, Color.WHITE);
        if (on) ui.image(ImageMaster.OPTION_TOGGLE_ON, x, y, 34, 34, Color.WHITE);
    }

    private void bookPicker() {
        ui.title("选择词书", 0, 239, 400, 26, GOLD_COLOR);
        int i = 0;
        for (Book b : Book.values()) {
            float x = (i % 2 == 0 ? -1 : 1) * 255;
            float y = 141 - 83 * (i / 2);
            int count = b == Book.MANUAL ? data.selected.size() : study.dictionary.words(b).size();
            if (button(b.title + "   " + count, x, y, 355, b == data.book)) {
                data.book = b;
                filter = b == Book.MANUAL ? 1 : 0;
                books = false;
                mod.save();
                resetList();
            }
            i++;
        }
        if (button("返回", 0, -297, 160, false)) books = false;
    }

    private void importPreview() {
        ui.title("每行一个单词或短语", 0, 246, 690, 24, GOLD_COLOR);
        ui.label("可添加 " + batch.accepted.size(), -336, 167, 285, 20, GREEN_TEXT_COLOR);
        ui.label("重复或已学 " + batch.duplicates, 0, 167, 310, 20, Ui.MUTED);
        ui.label("未收录 " + batch.missing.size(), 336, 167, 285, 20, RED_TEXT_COLOR);
        ui.rect(0, 126, 1050, 2, Ui.RULE);
        int max = Math.max(batch.accepted.size(), batch.missing.size());
        if (ui.sb == null) page = scroll(page, Math.max(0, (max - 1) / 7));
        for (int i = 0; i < 7; i++) {
            int n = page * 7 + i;
            if (n < batch.accepted.size()) ui.label(batch.accepted.get(n), -336, 85 - 44 * i, 393, 17, CREAM_COLOR);
            if (n < batch.missing.size()) ui.label(batch.missing.get(n), 336, 85 - 44 * i, 393, 17, Ui.MUTED);
        }
        if (max > 7) ui.label((page + 1) + " / " + ((max + 6) / 7), 0, -145, 165, 18, Ui.MUTED);
        if (button("取消", -325, -288, 190, false)) {
            batch = null;
            resetList();
            return;
        }
        if (button("重新粘贴", 0, -288, 190, false)) paste();
        if (!batch.accepted.isEmpty() && button("加入优先词", 325, -288, 210, true)) {
            data.selected.addAll(batch.accepted);
            batch = null;
            filter = 1;
            mod.save();
            resetList();
        }
    }

    private int scroll(int current, int max) {
        int change = InputHelper.scrolledDown ? 1 : InputHelper.scrolledUp ? -1 : 0;
        return Math.max(0, Math.min(max, current + change));
    }

    private void openWord() {
        searching = false;
        details = ui.wrap(study.dictionary.find(focus).meaning, 950, 21, Integer.MAX_VALUE);
        detailPage = 0;
    }

    private void definitions() {
        ui.title(focus, 0, 243, 1040, 29, GOLD_COLOR);
        ui.rect(0, 192, 1080, 2, Ui.RULE);
        int last = (details.size() - 1) / 9;
        if (ui.sb == null) detailPage = scroll(detailPage, last);
        int start = detailPage * 9, count = Math.min(9, details.size() - start);
        for (int i = 0; i < count; i++) {
            ui.label(details.get(start + i), 0, -20 + ((count - 1) / 2f - i) * 45, 1030, 21, CREAM_COLOR);
        }
        if (detailPage > 0 && button("上一页", -350, -282, 170, false)) detailPage--;
        if (detailPage < last && button("下一页", 350, -282, 170, false)) detailPage++;
        if (button("返回", 0, -282, 180, false)) details = null;
    }

    private void preview() {
        if (!focus.equals(previewWord)) {
            Lexicon.Entry entry = study.dictionary.find(focus);
            heading = ui.wrap(entry.word, 352, 23, 2);
            meaning = ui.wrap(entry.meaning, 352, 18, 7);
            previewWord = focus;
        }
        for (int i = 0; i < heading.size(); i++) {
            ui.title(heading.get(i), 385, 78 + ((heading.size() - 1) / 2f - i) * 36, 352, 23, GOLD_COLOR);
        }
        ui.rect(385, 30, 352, 1.5f, Ui.RULE);
        for (int i = 0; i < meaning.size(); i++) {
            ui.leftLabel(meaning.get(i), 209, -4 - i * 33, 352, 18, CREAM_COLOR);
        }
    }

    private void words() {
        boolean pick = tab == Tab.PICK;
        if (pick) {
            if (button("词书  " + data.book.title, -475, 159, 230, true)) { books = true; return; }
            for (int i = 0; i < 3; i++) {
                int count = i == 0 ? unselected : i == 1 ? data.selected.size() : study.bookWords().size();
                if (button(FILTERS[i] + " " + count, -253 + 166 * i, 159, 154, filter == i)) {
                    filter = i;
                    resetList();
                }
            }
        } else {
            ui.title("最近学习", -469, 159, 232, 20, GOLD_COLOR);
            ui.label("下次复习", 41, 159, 173, 17, Ui.MUTED);
        }
        String search = query.isEmpty() && !searching ? "搜索" : query + (searching ? "|" : "");
        if (button(search, 373, 159, 320, searching)) searching = !searching;
        if (!query.isEmpty() && button("×", 558, 159, 56, false)) resetList();
        if (ui.sb == null) {
            int target = scroll(page, lastPage());
            if (page != target) {
                page = target;
                focus = rows.get(page * ROWS);
            }
        }
        ui.rect(183, -53, 2, 345, Ui.RULE);
        if (rows.isEmpty()) ui.label("暂无单词", -215, -42, 340, 20, Ui.MUTED);
        for (int i = 0; i < ROWS && page * ROWS + i < rows.size(); i++) {
            String word = rows.get(page * ROWS + i);
            int y = 89 - 55 * i;
            Memory m = data.learned.get(word);
            boolean hover = ui.over(-220, y, 730, 53);
            if (hover && ui.sb == null) focus = word;
            if (hover || word.equals(focus)) ui.rect(-220, y, 730, 51, HIGHLIGHT);
            ui.rect(-220, y - 27, 727, 1.4f, Ui.RULE);
            if (pick) toggle(-548, y, m != null || data.selected.contains(word));
            else ui.label(m.mastered ? "熟知" : m.firstAnswer.text, -521, y, 113, 16,
                    m.mastered ? BLUE_TEXT_COLOR : Ui.GRADES[m.firstAnswer.ordinal()]);
            ui.label(word, -260, y, 380, 19, CREAM_COLOR);
            String status = pick ? m != null ? "已学" : data.selected.contains(word) ? "已选" : ""
                    : m.mastered ? "—" : m.dueDay <= day ? "今天" : date(m.dueDay);
            ui.label(status, 48, y, 165, 16, Ui.MUTED);
            if (hit(-220, y, 730, 53)) {
                if (pick && m == null) {
                    if (!data.selected.remove(word)) data.selected.add(word);
                    changed();
                    return;
                }
                focus = word;
                openWord();
                return;
            }
        }
        if (focus != null && hit(385, -53, 370, 345)) {
            openWord();
            return;
        }
        if (focus != null && ui.sb != null) preview();
        if (button("<", -551, -284, 61, false) && page > 0) { page--; focus = rows.get(page * ROWS); }
        ui.label((page + 1) + " / " + (lastPage() + 1), -438, -284, 152, 16, CREAM_COLOR);
        if (button(">", -327, -284, 61, false) && page < lastPage()) { page++; focus = rows.get(page * ROWS); }
        if (pick) {
            if (data.book != Book.MANUAL) {
                if (button("顺选", -218, -284, 100, false)) choose(false);
                if (button("随机", -100, -284, 100, false)) choose(true);
            }
            ui.label("今日待选 " + Math.max(0, slots - data.selected.size()) + " / " + slots,
                    98, -284, 253, 17, Ui.MUTED);
            if (button("粘贴优先词  Ctrl+V", 405, -284, 326, false)) paste();
        } else if (focus != null) {
            Memory m = data.learned.get(focus);
            ui.label("初学 " + date(m.firstDay) + "    已学 " + m.reviewDays + " 天", -38, -284, 413, 16, Ui.MUTED);
            if (button(m.mastered ? "恢复复习" : "标记熟知", 385, -284, 240, false)) {
                m.mastered = !m.mastered;
                mod.save();
            }
        }
    }

    private void choose(boolean random) {
        study.select(Math.max(0, slots - data.selected.size()), random);
        filter = 1;
        mod.save();
        resetList();
    }

    static String date(int epoch) {
        LocalDate d = LocalDate.ofEpochDay(epoch);
        return d.getMonthValue() + "/" + d.getDayOfMonth();
    }
}
