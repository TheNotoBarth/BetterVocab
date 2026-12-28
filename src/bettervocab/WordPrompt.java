package bettervocab;

import bettervocab.Memory.Answer;
import com.badlogic.gdx.graphics.Color;
import com.megacrit.cardcrawl.core.CardCrawlGame;
import com.megacrit.cardcrawl.core.GameCursor;
import com.megacrit.cardcrawl.core.Settings;
import com.megacrit.cardcrawl.helpers.ImageMaster;
import com.megacrit.cardcrawl.helpers.input.InputActionSet;
import com.megacrit.cardcrawl.helpers.input.InputHelper;
import java.util.ArrayList;
import java.util.List;

/** One batch of words with its own selection and targeting state, separate from the hand. */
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
    private boolean keyboard, dragging, hidingCursor, wasHidden;
    private int choice = -1, pressedButton = -1, previewDay;
    private String preview;
    private final long started, maxMillis;
    private long recordedMillis;

    WordPrompt(Study study, int day, int monsters) {
        this.study = study;
        Ui ui = new Ui(null);
        for (String word : study.turn(day, monsters)) {
            Lexicon.Entry entry = study.dictionary.find(word);
            if (entry == null) continue;
            Memory memory = study.progress().learned.get(word);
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
        float scale = Math.min(0.92f, Math.min(1760f / (columns * 346), 792f / (rows * 454)));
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
                zoom = 1f;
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

    private void hideCursor(boolean hide) {
        if (hide == hidingCursor) return;
        if (hide) wasHidden = GameCursor.hidden;
        GameCursor.hidden = hide || wasHidden;
        hidingCursor = hide;
    }

    void cancelAim() {
        focus(null);
    }

    boolean hasSelection() { return held != null; }

    private void focus(WordCard card) {
        keyboard = card != null;
        hideCursor(keyboard);
        hovered = card;
        held = null;
        arrow = null;
        dragging = false;
        choice = pressedButton = -1;
    }

    private WordCard underMouse(Ui ui) {
        WordCard nearest = null;
        float closest = Float.MAX_VALUE;
        for (WordCard card : cards) {
            if (!card.over(ui)) continue;
            float dx = ui.mx - card.x, dy = ui.my - card.y;
            float distance = dx * dx + dy * dy;
            if (distance < closest) {
                nearest = card;
                closest = distance;
            }
        }
        return nearest;
    }

    private static int buttonAt(Ui ui) {
        for (int i = 0; i < ANSWERS.length; i++) {
            if (ui.over(buttonX(i), BUTTON_Y, 342, 132)) return i;
        }
        return -1;
    }

    private void aim(WordCard card, boolean drag) {
        held = hovered = card;
        dragging = drag;
        pressedButton = choice = -1;
        arrow = new TargetArrow();
        CardCrawlGame.sound.play("UI_CLICK_2");
    }

    private void highlight(int target) {
        if (target < 0) {
            choice = -1;
            return;
        }
        int day = Study.today();
        if (choice == target && previewDay == day) return;
        if (choice != target) CardCrawlGame.sound.play("UI_HOVER");
        choice = target;
        previewDay = day;
        String word = (held != null ? held : cards.get(0)).entry.word;
        preview = study.previewAnswer(word, ANSWERS[choice], day);
    }

    private boolean submit() {
        WordCard card = held != null ? held : cards.get(0);
        int index = cards.indexOf(card);
        int day = Study.today();
        long totalMillis = Math.min(maxMillis, (System.nanoTime() - started) / 1_000_000L);
        study.answer(card.entry.word, ANSWERS[choice], day, totalMillis - recordedMillis);
        recordedMillis = totalMillis;
        cards.remove(index);
        if (study.finished(day)) cards.clear();
        focus(keyboard && !cards.isEmpty() ? cards.get(Math.min(index, cards.size() - 1)) : null);
        CardCrawlGame.sound.play("UI_CLICK_1");
        return true;
    }

    private static int cycle(int current, int direction, int count) {
        if (current < 0) return direction < 0 ? count - 1 : 0;
        return (current + direction + count) % count;
    }

    private WordCard hotkey() {
        int count = Math.min(cards.size(), InputActionSet.selectCardActions.length);
        for (int i = 0; i < count; i++) {
            if (InputActionSet.selectCardActions[i].isJustPressed()) return cards.get(i);
        }
        return null;
    }

    boolean update(Ui ui) {
        if (InputHelper.pressedEscape) {
            InputHelper.pressedEscape = false;
            cancelAim();
            cards.clear();
            return false;
        }
        if (InputHelper.justClickedRight) {
            WordCard card = hovered != null && hovered.over(ui) ? hovered : underMouse(ui);
            if (card != null && card.entry.reading == null) Pronunciation.speak(card.entry.word);
            else cancelAim();
            layout(ui, false);
            return false;
        }
        WordCard shortcut = hotkey();
        if (InputActionSet.releaseCard.isJustPressed() || (shortcut != null && shortcut == held)) {
            focus(keyboard ? held : null);
            layout(ui, false);
            return false;
        }

        int direction = InputActionSet.left.isJustPressed() ? -1 : InputActionSet.right.isJustPressed() ? 1 : 0;
        boolean confirm = InputActionSet.confirm.isJustPressed();
        if (InputHelper.didMoveMouse() || (held == null && InputHelper.justClickedLeft)) keyboard = false;
        if (shortcut != null) {
            aim(shortcut, false);
            if (keyboard) highlight(0);
        } else if (direction != 0) {
            if (held == null) {
                int current = keyboard ? cards.indexOf(hovered) : -1;
                focus(cards.get(cycle(current, direction, cards.size())));
            } else {
                keyboard = true;
                highlight(cycle(choice, direction, ANSWERS.length));
            }
        } else if (confirm) {
            if (held != null && !keyboard) highlight(buttonAt(ui));
            if (held != null && choice >= 0) return submit();
            if (held == null) aim(hovered != null ? hovered : cards.get(0), false);
            keyboard = true;
            highlight(0);
        }

        if (!keyboard) {
            if (held == null) {
                hovered = underMouse(ui);
                if (hovered != null && InputHelper.justClickedLeft) aim(hovered, true);
            }
            highlight(held != null || cards.size() == 1 ? buttonAt(ui) : -1);
        }

        if (held == null) {
            hideCursor(keyboard);
            if (InputHelper.justClickedLeft) pressedButton = choice;
            if (InputHelper.justReleasedClickLeft && pressedButton >= 0 && pressedButton == choice) return submit();
            if (!InputHelper.isMouseDown) pressedButton = -1;
        } else {
            boolean targetByKey = keyboard && choice >= 0;
            boolean outside = targetByKey || !held.over(ui);
            hideCursor(outside);
            arrow.update(targetByKey ? ui.x(buttonX(choice)) : InputHelper.mX,
                    targetByKey ? ui.y(BUTTON_Y + 36) : InputHelper.mY, outside, choice >= 0);
            if (dragging ? InputHelper.justReleasedClickLeft : InputHelper.justClickedLeft) {
                if (choice >= 0) return submit();
                cancelAim();
            } else if (dragging && !InputHelper.isMouseDown) {
                cancelAim();
            }
        }
        layout(ui, false);
        return false;
    }

    void render(Ui ui) {
        ui.rect(0, 0, Settings.WIDTH / ui.scale, Settings.HEIGHT / ui.scale, VEIL);
        for (int i = 0; i < cards.size(); i++) {
            WordCard card = cards.get(i);
            if (card != hovered) card.draw(ui, i, false, false, false);
        }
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
        if (choice >= 0) ui.label(preview, buttonX(choice), BUTTON_Y - 83, 330, 21, Settings.CREAM_COLOR);
        if (hovered != null) hovered.draw(ui, cards.indexOf(hovered), true, held != null, keyboard);
    }
}
