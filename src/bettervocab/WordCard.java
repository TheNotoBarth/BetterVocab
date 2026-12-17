package bettervocab;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.TextureAtlas.AtlasRegion;
import com.megacrit.cardcrawl.cards.tempCards.Insight;
import com.megacrit.cardcrawl.core.Settings;
import com.megacrit.cardcrawl.helpers.*;
import com.megacrit.cardcrawl.helpers.input.InputActionSet;
import java.util.List;

/** Draws only. There is no game card instance, action or card queue item for a word. */
final class WordCard {
    private static final Color AIM = Color.valueOf("70e8eef0");
    private static final Color TYPE = Color.valueOf("29211aff");
    final Lexicon.Entry entry;
    private final String type;
    private final List<String> lines, phrase;
    float x, y, zoom;

    WordCard(Lexicon.Entry entry, String type, Ui ui) {
        this.entry = entry;
        this.type = type;
        lines = ui.wrap(entry.meaning, 236, 17, 5);
        phrase = entry.word.length() > 15 ? ui.wrap(entry.word, 218, 18, 4) : null;
    }

    void place(float cx, float cy, float scale) {
        x = cx;
        y = cy - 28 * scale;
        zoom = .74f * scale;
    }

    boolean over(Ui ui) {
        return ui.over(x, y, 296 * zoom, 412 * zoom);
    }

    void move(Ui ui, float cx, float cy, float scale) {
        x = MathHelper.cardLerpSnap(x * ui.scale, cx * ui.scale) / ui.scale;
        y = MathHelper.cardLerpSnap(y * ui.scale, cy * ui.scale) / ui.scale;
        zoom = MathHelper.cardScaleLerpSnap(zoom, scale);
    }

    void draw(Ui ui, int index, boolean showMeaning, boolean focused) {
        float z = zoom;
        if (focused || showMeaning) ui.region(ImageMaster.CARD_SKILL_BG_SILHOUETTE, x, y, z * 1.04f, AIM);
        ui.region(ImageMaster.CARD_SUPER_SHADOW, x + 9 * z, y - 14 * z, z, Ui.SHADOW);
        ui.region(ImageMaster.CARD_SKILL_BG_BLUE, x, y, z, Color.WHITE);
        AtlasRegion art = CardLibrary.getCard(Insight.ID).portrait;
        if (phrase != null) ui.sb.setColor(0.26f, 0.24f, 0.32f, 1f);
        ui.sb.draw(art, ui.x(x - z * art.packedWidth / 2), ui.y(y + z * (72 - art.packedHeight / 2f)),
                art.packedWidth * ui.scale * z, art.packedHeight * ui.scale * z);
        ui.region(ImageMaster.CARD_FRAME_SKILL_RARE, x, y, z, Color.WHITE);
        ui.region(ImageMaster.CARD_BANNER_RARE, x, y, z, Color.WHITE);
        if (Settings.SHOW_CARD_HOTKEYS && index < InputActionSet.selectCardActions.length) {
            float labelY = y + (focused || showMeaning ? 236 : 227) * z;
            ui.title(InputActionSet.selectCardActions[index].getKeyString(), x, labelY, 230 * z,
                    23 * z, focused ? Settings.GOLD_COLOR : Settings.CREAM_COLOR);
        }
        String title = phrase == null ? entry.word : entry.word.contains(" ") ? "短语" : "单词";
        ui.text(FontHelper.cardTitleFont, title, x, y + 175 * z, 244 * z, 23 * z, Color.WHITE, true);
        if (phrase != null) {
            for (int i = 0; i < phrase.size(); i++) {
                float offset = 66 + 27 * ((phrase.size() - 1) / 2f - i);
                ui.title(phrase.get(i), x, y + offset * z, 223 * z, 18 * z, Color.WHITE);
            }
        }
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
