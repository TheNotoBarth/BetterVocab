package bettervocab;

import bettervocab.Memory.Answer;
import com.badlogic.gdx.graphics.Color;
import com.megacrit.cardcrawl.core.CardCrawlGame;
import com.megacrit.cardcrawl.core.Settings;
import com.megacrit.cardcrawl.helpers.ImageMaster;
import com.megacrit.cardcrawl.helpers.input.InputHelper;
import java.util.ArrayList;
import java.util.List;

/** One player turn, with a single mouse capture shared by all visible words. */
final class WordPrompt {
    private static final float STEP = 365, BUTTON_Y = -406;
    private static final Color PLATE = Color.valueOf("29414aff");
    private static final Color EDGE = Color.valueOf("76929aff");
    private static final Color VEIL = new Color(.02f, .03f, .06f, .53f);
    private static final Color SHADE = new Color(.02f, .03f, .06f, .28f);
    private static final Answer[] ANSWERS = Answer.values();

    final List<WordCard> cards = new ArrayList<>();
    private final Study study;
    private WordCard held, hovered;
    private TargetArrow arrow;
    private int choice = -1;
    private final long started, maxMillis;
    private long recordedMillis;

    WordPrompt(Study study, int day, int monsters) {
        this.study = study;
        Ui ui = new Ui(null);
        for (String word : study.turn(day, monsters)) {
            Lexicon.Entry entry = study.dictionary.find(word);
            if (entry == null) continue;
            Memory memory = study.data.learned.get(word);
            String type = memory == null ? "新学" : memory.lastDay == day ? "巩固" : "复习";
            cards.add(new WordCard(entry, type, ui));
        }
        layout(ui, true);
        // All answers share one time limit based on the cards actually shown at opening.
        maxMillis = cards.size() * 60_000L;
        started = System.nanoTime();
    }

    private static float buttonX(int index) {
        return (index - 1) * STEP;
    }

    private void layout(Ui ui, boolean opening) {
        int n = cards.size();
        if (n == 0) return;
        int rows = n <= 5 ? 1 : Math.max(2, (int) Math.round(Math.sqrt(n / 3.0)));
        int columns = (n + rows - 1) / rows;
        float scale = Math.min(1.01f, Math.min(1760f / (columns * 346), 792f / (rows * 454)));
        for (int i = 0; i < n; i++) {
            WordCard card = cards.get(i);
            int row = i / columns, inRow = Math.min(columns, n - row * columns);
            float x = (i % columns - (inRow - 1) / 2f) * 346 * scale;
            float y = rows == 1 ? 0 : 88 + ((rows - 1) / 2f - row) * 454 * scale;
            if (opening) {
                card.place(x, y, scale);
                continue;
            }
            float zoom = scale;
            if (card == hovered) {
                x = Math.max(-756, Math.min(756, x));
                y = Math.max(card == held ? -24 : -76, Math.min(245, y));
                zoom = card == held ? 1.12f : 1.09f;
            }
            if (card == held && choice >= 0) {
                // Offset from the card's resting center, so holding still never accumulates drift.
                float dx = buttonX(choice) - x, dy = BUTTON_Y - y;
                float shift = 18f / (float) Math.hypot(dx, dy);
                x += dx * shift;
                y += dy * shift;
            }
            card.move(ui, x, y, zoom);
        }
    }

    void cancelAim() {
        if (arrow != null) arrow.show(false);
        arrow = null;
        held = hovered = null;
        choice = -1;
    }

    boolean update(Ui ui) {
        if (InputHelper.pressedEscape) {
            InputHelper.pressedEscape = false;
            cancelAim();
            cards.clear();
            return false;
        }
        if (held == null) {
            hovered = null;
            float nearest = Float.MAX_VALUE;
            for (WordCard card : cards) {
                if (!card.over(ui)) continue;
                float dx = ui.mx - card.x, dy = ui.my - card.y;
                float distance = dx * dx + dy * dy;
                if (distance < nearest) {
                    hovered = card;
                    nearest = distance;
                }
            }
            if (hovered != null && InputHelper.justClickedLeft) {
                held = hovered;
                arrow = new TargetArrow();
                CardCrawlGame.sound.play("UI_CLICK_2");
            }
        }
        if (InputHelper.justClickedRight) cancelAim();
        if (held != null) {
            int target = -1;
            for (int i = 0; i < ANSWERS.length; i++) {
                if (ui.over(buttonX(i), BUTTON_Y, 342, 132)) target = i;
            }
            if (target >= 0 && target != choice) CardCrawlGame.sound.play("UI_HOVER");
            choice = target;
            arrow.update(!held.over(ui), choice >= 0);
            if (InputHelper.justReleasedClickLeft || !InputHelper.isMouseDown) {
                WordCard card = held;
                cancelAim();
                if (target >= 0 && InputHelper.justReleasedClickLeft) {
                    CardCrawlGame.sound.play("UI_CLICK_1");
                    int day = Study.today();
                    long totalMillis = Math.min(maxMillis, (System.nanoTime() - started) / 1_000_000L);
                    study.answer(card.entry.word, ANSWERS[target], day, totalMillis - recordedMillis);
                    recordedMillis = totalMillis;
                    cards.remove(card);
                    if (study.finished(day)) cards.clear();
                    return true;
                }
            }
        }
        layout(ui, false);
        return false;
    }

    void render(Ui ui) {
        ui.rect(0, 0, Settings.WIDTH / ui.scale, Settings.HEIGHT / ui.scale, VEIL);
        for (WordCard card : cards) if (card != hovered) card.draw(ui, false);
        if (held != null && cards.size() > 1) {
            ui.rect(0, 0, Settings.WIDTH / ui.scale, Settings.HEIGHT / ui.scale, SHADE);
        }
        for (int i = 0; i < ANSWERS.length; i++) {
            float bx = buttonX(i);
            boolean active = i == choice;
            ui.image(ImageMaster.REWARD_SCREEN_ITEM, bx, BUTTON_Y, active ? 329 : 318,
                    active ? 111 : 100, active ? Ui.GRADES[i] : EDGE);
            ui.image(ImageMaster.REWARD_SCREEN_ITEM, bx, BUTTON_Y, 311, 92, PLATE);
        }
        if (held != null) arrow.draw(ui, held.x, held.y - 118 * held.zoom);
        for (int i = 0; i < ANSWERS.length; i++) {
            ui.title(ANSWERS[i].text, buttonX(i), BUTTON_Y + 2, 200,
                    choice == i ? 27 : 24, choice == i ? Color.WHITE : Ui.GRADES[i]);
        }
        if (hovered != null) hovered.draw(ui, held != null);
    }
}
