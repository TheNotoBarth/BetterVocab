package bettervocab;

import com.badlogic.gdx.graphics.Color;
import static com.megacrit.cardcrawl.core.Settings.*;

final class Chart {
    private static final int COUNT = 14, LEFT = -483, STEP = 79, BASE = -182, HEIGHT = 251;
    private static final Color KNOWN = Color.valueOf("92ae58ff");
    private static final Color FUZZY = Color.valueOf("e4aa3fff");
    private static final Color FORGOT = Color.valueOf("d96343ff");
    private static final Color REVIEW = Color.valueOf("5899c1ff");
    private static final Color PENDING = Color.valueOf("586570ff");
    private static final Color LIGHT = Color.valueOf("fff3bd55");
    private static final Color SHADE = Color.valueOf("17122460");
    private static final Color FOCUS = Color.valueOf("dfc98524");
    private final Study study;
    private final int[] pending = new int[COUNT];
    private final Study.Day[] days = new Study.Day[COUNT];
    private int today, offset, first, max;
    boolean split;

    Chart(Study study) { this.study = study; }

    void shift(int delta) {
        offset = delta == 0 ? 0 : offset + delta;
        refresh(today);
    }

    void refresh(int today) {
        this.today = today;
        first = today - 10 + offset;
        max = 1;
        for (int i = 0; i < COUNT; i++) {
            int day = first + i;
            days[i] = study.stats(day);
            pending[i] = day < today ? 0 : day == today ? study.pending(day) : study.due(day, false);
            max = Math.max(max, days[i].total() + pending[i]);
        }
        int step = max <= 10 ? 1 : max <= 100 ? 10 : 50;
        max = ((max + step - 1) / step) * step;
    }

    void draw(Ui ui) {
        if (ui.sb == null) return;
        int selected = Math.max(0, Math.min(COUNT - 1, today - first));
        for (int i = 0; i < COUNT; i++) {
            if (ui.over(LEFT + STEP * i, -64, STEP, 352)) selected = i;
        }
        for (int line = 0; line <= 4; line++) {
            float y = BASE + HEIGHT * line / 4f;
            ui.rect(30, y, 1105, 1.5f, Ui.RULE);
            if (line == 0 || line == 4 || line == 2 && max % 2 == 0) {
                ui.label(Integer.toString(max * line / 4), -564, y, 65, 14, Ui.MUTED);
            }
        }
        for (int i = 0; i < COUNT; i++) {
            Study.Day d = days[i];
            int x = LEFT + STEP * i, date = first + i;
            if (i == selected) ui.rect(x, -66, STEP - 8, 334, FOCUS);
            float top = BASE;
            if (split) {
                top = bar(ui, x, top, d.total() - d.fresh, REVIEW);
                top = bar(ui, x, top, d.fresh, FUZZY);
            } else {
                top = bar(ui, x, top, d.known, KNOWN);
                top = bar(ui, x, top, d.fuzzy, FUZZY);
                top = bar(ui, x, top, d.forgot, FORGOT);
            }
            top = bar(ui, x, top, pending[i], PENDING);
            if (d.total() + pending[i] > 0) ui.label(Integer.toString(d.total() + pending[i]), x, top + 16, 70, 15, CREAM_COLOR);
            ui.label(date == today ? "今天" : VocabularyPanel.date(date), x, BASE - 28, 72, 15,
                    i == selected || date == today ? GOLD_COLOR : Ui.MUTED);
        }
        Study.Day d = days[selected];
        ui.title(first + selected == today ? "今天" : VocabularyPanel.date(first + selected), -523, -286, 120, 18, GOLD_COLOR);
        if (!split) {
            ui.label("认识 " + d.known, -344, -286, 156, 17, KNOWN);
            ui.label("模糊 " + d.fuzzy, -155, -286, 156, 17, FUZZY);
            ui.label("忘记 " + d.forgot, 34, -286, 156, 17, FORGOT);
        } else {
            ui.label("复习 " + (d.total() - d.fresh), -288, -286, 215, 17, REVIEW);
            ui.label("新学 " + d.fresh, -35, -286, 215, 17, FUZZY);
        }
        ui.label("待学 " + pending[selected], 237, -286, 181, 17, Ui.MUTED);
        long seconds = d.millis / 1000;
        ui.label("时长 " + (seconds < 60 ? seconds + " 秒" : seconds / 60 + " 分"), 476, -286, 210, 17, CREAM_COLOR);
    }

    private float bar(Ui ui, float x, float base, int value, Color color) {
        if (value == 0) return base;
        float h = value * HEIGHT / (float) max;
        ui.rect(x, base + h / 2, 49, h, color);
        ui.rect(x - 22, base + h / 2, 3, h, LIGHT);
        ui.rect(x + 22, base + h / 2, 5, h, SHADE);
        if (h > 6) ui.rect(x - 2, base + h - 1, 44, 2, LIGHT);
        return base + h;
    }
}
