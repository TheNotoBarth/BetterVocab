package bettervocab;

import bettervocab.Memory.Answer;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.TextureAtlas.AtlasRegion;
import com.megacrit.cardcrawl.cards.tempCards.Insight;
import com.megacrit.cardcrawl.core.CardCrawlGame;
import com.megacrit.cardcrawl.core.Settings;
import com.megacrit.cardcrawl.helpers.*;
import com.megacrit.cardcrawl.helpers.input.InputHelper;
import java.util.List;

/** Draws only. There is no game card instance, action or card queue item for a word. */
final class WordCard {
    private static final float STEP = 365, BUTTON_Y = -319;
    private static final Color PLATE = Color.valueOf("29414aff");
    private static final Color EDGE = Color.valueOf("76929aff");
    private static final Color VEIL = new Color(0.02f, 0.03f, 0.06f, 0.53f);
    private static final Color TYPE = Color.valueOf("29211aff");
    final Lexicon.Entry entry;
    final long opened = System.nanoTime();
    private final String type;
    private final List<String> lines, phrase;
    private float x, y = -28, zoom = .74f;
    private boolean held;
    private int choice = -1;
    boolean skipped;

    WordCard(Lexicon.Entry entry, String type) {
        this.entry = entry;
        this.type = type;
        Ui ui = new Ui(null);
        lines = ui.wrap(entry.meaning, 236, 17, 5);
        phrase = entry.word.length() > 15 ? ui.wrap(entry.word, 218, 18, 4) : null;
    }

    Answer update(Ui ui) {
        if (InputHelper.pressedEscape) {
            InputHelper.pressedEscape = false;
            skipped = true;
            return null;
        }
        boolean over = ui.over(x, y, 296 * zoom, 412 * zoom);
        if (!held && over && InputHelper.justClickedLeft) {
            held = true;
            CardCrawlGame.sound.play("UI_CLICK_2");
        }
        if (InputHelper.justClickedRight) held = false;
        int target = held && ui.my < -226 && Math.abs(ui.mx) < STEP * 1.5f
                ? Math.round(ui.mx / STEP) + 1 : -1;
        if (target >= 0 && target != choice) CardCrawlGame.sound.play("UI_HOVER");
        choice = target;
        if (held && (InputHelper.justReleasedClickLeft || !InputHelper.isMouseDown)) {
            held = false;
            if (choice >= 0) {
                CardCrawlGame.sound.play("UI_CLICK_1");
                return Answer.values()[choice];
            }
        }
        // Follow the pointer down to the target. Stop at the screen edge so the answer stays legible.
        float tx = held ? Math.max(-790, Math.min(790, ui.mx)) : 0;
        float ty = held ? Math.max(-276, Math.min(276, ui.my)) : 0;
        x = MathHelper.cardLerpSnap(x * ui.scale, tx * ui.scale) / ui.scale;
        y = MathHelper.cardLerpSnap(y * ui.scale, ty * ui.scale) / ui.scale;
        zoom = MathHelper.cardScaleLerpSnap(zoom, held ? 1.12f : over ? 1.09f : 1.01f);
        return null;
    }

    void render(Ui ui) {
        ui.rect(0, 0, Settings.WIDTH / ui.scale, Settings.HEIGHT / ui.scale, VEIL);
        if (held) {
            for (int i = 0; i < 3; i++) {
                float bx = (i - 1) * STEP;
                if (choice == i) continue;
                ui.image(ImageMaster.REWARD_SCREEN_ITEM, bx, BUTTON_Y, 318, 100, EDGE);
                ui.image(ImageMaster.REWARD_SCREEN_ITEM, bx, BUTTON_Y, 311, 92, PLATE);
                ui.title(Answer.values()[i].text, bx, BUTTON_Y + 2, 200, 24, Ui.GRADES[i]);
            }
        }
        if (held && choice >= 0) {
            ui.region(ImageMaster.CARD_SKILL_BG_SILHOUETTE, x, y, zoom * 1.04f, Ui.GRADES[choice]);
        }
        draw(ui, x, y, zoom, held);
        if (held && choice >= 0) {
            ui.image(ImageMaster.REWARD_SCREEN_ITEM, x, y - 24, 130, 47, Ui.GRADES[choice]);
            ui.text(FontHelper.buttonLabelFont, Answer.values()[choice].text, x, y - 22, 90, 19, Color.WHITE, true);
        }
    }

    void draw(Ui ui, float x, float y, float z, boolean showMeaning) {
        ui.region(ImageMaster.CARD_SUPER_SHADOW, x + 9 * z, y - 14 * z, z, Ui.SHADOW);
        ui.region(ImageMaster.CARD_SKILL_BG_BLUE, x, y, z, Color.WHITE);
        AtlasRegion art = CardLibrary.getCard(Insight.ID).portrait;
        if (phrase != null) ui.sb.setColor(0.26f, 0.24f, 0.32f, 1f);
        ui.sb.draw(art, ui.x(x - z * art.packedWidth / 2), ui.y(y + z * (72 - art.packedHeight / 2f)),
                art.packedWidth * ui.scale * z, art.packedHeight * ui.scale * z);
        ui.region(ImageMaster.CARD_FRAME_SKILL_RARE, x, y, z, Color.WHITE);
        ui.region(ImageMaster.CARD_BANNER_RARE, x, y, z, Color.WHITE);
        String title = phrase == null ? entry.word : entry.word.contains(" ") ? "短语" : "单词";
        ui.text(FontHelper.cardTitleFont, title, x, y + 175 * z, 244 * z, 23 * z, Color.WHITE, true);
        if (phrase != null) {
            for (int i = 0; i < phrase.size(); i++) {
                float offset = 66 + 27 * ((phrase.size() - 1) / 2f - i);
                ui.title(phrase.get(i), x, y + offset * z, 223 * z, 18 * z, Color.WHITE);
            }
        }
        if (!held || choice < 0)
            ui.text(FontHelper.cardTypeFont, type, x, y - 22 * z, 78 * z, 15 * z, TYPE, false);
        if (showMeaning) {
            for (int i = 0; i < lines.size(); i++) {
                float offset = -111 + 26 * ((lines.size() - 1) / 2f - i);
                ui.text(FontHelper.cardDescFont_N, lines.get(i), x, y + offset * z,
                        245 * z, 17 * z, Settings.CREAM_COLOR, true);
            }
        } else {
            ui.label("按住查看", x, y - 109 * z, 202 * z, 18 * z, Settings.CREAM_COLOR);
        }
    }
}
