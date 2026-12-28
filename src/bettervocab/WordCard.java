package bettervocab;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureAtlas.AtlasRegion;
import com.badlogic.gdx.math.Interpolation;
import com.megacrit.cardcrawl.cards.tempCards.Insight;
import com.megacrit.cardcrawl.core.Settings;
import com.megacrit.cardcrawl.helpers.*;
import com.megacrit.cardcrawl.helpers.input.InputActionSet;
import java.util.List;

/** Draws only. There is no game card instance, action or card queue item for a word. */
final class WordCard {
    private static final Color GLOW = new Color(0.2f, 0.9f, 1.0f, 0.25f);
    private static final Color HOVER_BORDER = new Color(1.0f, 0.815f, 0.314f, 0.8f);
    private static final Color FRAME_SHADOW = new Color(0f, 0f, 0f, 0.25f);
    private static final Color DIM_ART = new Color(0.26f, 0.24f, 0.32f, 1f);
    private static final Color TYPE = new Color(0.35f, 0.35f, 0.35f, 1f);
    private static final float TIP_W = 320, TIP_EDGE = 32, TIP_PAD = 12, TIP_LINE = 26;
    final Lexicon.Entry entry;
    private final String type;
    private final List<String> lines, phrase, meaningTip, phraseTip;
    private final float[] glows = new float[5];
    private final Color ringColor = new Color();
    private float glowTimer;
    float x, y, zoom;

    WordCard(Lexicon.Entry entry, String type, Ui ui) {
        this.entry = entry;
        this.type = type;
        List<String> allLines = ui.wrapNative(FontHelper.cardDescFont_L, entry.meaning, 236, 1, 18, 6);
        boolean overflow = allLines.size() > 5;
        lines = overflow ? ui.wrapNative(FontHelper.cardDescFont_L, entry.meaning, 236, 1, 18, 5) : allLines;
        meaningTip = overflow ? ui.wrapNative(FontHelper.tipBodyFont, entry.meaning, 276, 1, 17, 28) : null;
        if (entry.spelling.length() > 15) {
            List<String> allPhrase = ui.wrapNative(FontHelper.cardTitleFont, entry.spelling, 218, 0.87f, 18, 5);
            boolean phraseOverflow = allPhrase.size() > 4;
            phrase = phraseOverflow ? ui.wrapNative(FontHelper.cardTitleFont, entry.spelling, 218, 0.87f, 18, 4) : allPhrase;
            phraseTip = phraseOverflow ? ui.wrapNative(FontHelper.tipBodyFont, entry.spelling, 276, 1, 17, 10) : null;
        } else {
            phrase = null;
            phraseTip = null;
        }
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
        float dt = Gdx.graphics.getDeltaTime();
        glowTimer -= dt;
        if (glowTimer < 0) {
            glowTimer = 0.3f;
            for (int i = 0; i < glows.length; i++) {
                if (glows[i] <= 0) {
                    glows[i] = 1.2f;
                    break;
                }
            }
        }
        for (int i = 0; i < glows.length; i++) {
            if (glows[i] > 0) glows[i] = Math.max(0, glows[i] - dt);
        }
    }

    void draw(Ui ui, int index, boolean hovered, boolean showMeaning, boolean focused) {
        float z = zoom;
        if (hovered) {
            ui.region(ImageMaster.CARD_SUPER_SHADOW, x, y, z * 1.15f, Settings.TWO_THIRDS_TRANSPARENT_BLACK_COLOR);
        }
        drawGlow(ui, z);
        if (focused && !showMeaning) {
            ui.region(ImageMaster.CARD_SKILL_BG_SILHOUETTE, x, y, z * 1.03f, Color.SKY);
        }
        ui.region(ImageMaster.CARD_SKILL_BG_SILHOUETTE, x + 18 * z, y - 14 * z, z, FRAME_SHADOW);
        if (showMeaning) {
            ui.region(ImageMaster.CARD_SKILL_BG_SILHOUETTE, x, y, z * 1.03f, HOVER_BORDER);
        }
        ui.region(ImageMaster.CARD_SKILL_BG_BLUE, x, y, z, Color.WHITE);
        AtlasRegion art = CardLibrary.getCard(Insight.ID).portrait;
        boolean showKana = entry.reading != null && !entry.reading.equals(entry.spelling);
        ui.sb.setColor(phrase != null || showKana ? DIM_ART : Color.WHITE);
        ui.sb.draw(art, ui.x(x - z * art.packedWidth / 2), ui.y(y + z * (72 - art.packedHeight / 2f)),
                art.packedWidth * ui.scale * z, art.packedHeight * ui.scale * z);
        ui.sb.setColor(Color.WHITE);
        ui.region(ImageMaster.CARD_FRAME_SKILL_RARE, x, y, z, Color.WHITE);
        ui.region(ImageMaster.CARD_BANNER_RARE, x, y, z, Color.WHITE);
        if (Settings.SHOW_CARD_HOTKEYS && index < InputActionSet.selectCardActions.length) {
            float labelOffset = (focused || showMeaning ? 236 : 227) * z;
            ui.cardText(FontHelper.buttonLabelFont, InputActionSet.selectCardActions[index].getKeyString(),
                    x, y, 0, labelOffset, 230 * z, z, 23, false, focused ? Settings.GOLD_COLOR : Settings.CREAM_COLOR);
        }
        String title = phrase == null ? entry.spelling : entry.spelling.contains(" ") ? "短语" : "单词";
        ui.cardText(FontHelper.cardTitleFont, title, x, y, 0, 175 * z, 240 * z, z, 20, false, Color.WHITE);
        if (showKana) {
            ui.cardText(FontHelper.cardTitleFont, entry.reading, x, y, 0, 69 * z,
                    225 * z, z, 20, false, Settings.CREAM_COLOR);
        } else if (phrase != null) {
            for (int i = 0; i < phrase.size(); i++) {
                float offset = 66 + 27 * ((phrase.size() - 1) / 2f - i);
                ui.cardText(FontHelper.cardTitleFont, phrase.get(i), x, y, 0, offset * z,
                        223 * z, 0.87f * z, 18, false, Color.WHITE);
            }
        }
        ui.cardText(FontHelper.cardTypeFont, type, x, y, 0, -22 * z, 78 * z, z, 13, false, TYPE);
        BitmapFont descFont = Math.abs(z * ui.scale / Settings.scale - 1f) < 0.001f
                ? FontHelper.cardDescFont_N : FontHelper.cardDescFont_L;
        if (showMeaning) {
            for (int i = 0; i < lines.size(); i++) {
                float offset = -111 + 26 * ((lines.size() - 1) / 2f - i);
                ui.cardText(descFont, lines.get(i), x, y, 0, offset * z,
                        245 * z, z, 18, true, Settings.CREAM_COLOR);
            }
        } else {
            boolean showSpeech = hovered && !focused && entry.reading == null;
            ui.cardText(descFont, "按住查看", x, y, 0, (showSpeech ? -94 : -109) * z,
                    202 * z, z, 18, true, Settings.CREAM_COLOR);
            if (showSpeech) {
                ui.cardText(descFont, Pronunciation.available() ? "右键发音" : "发音不可用",
                        x, y, 0, -124 * z, 202 * z, z, 18, true, Ui.MUTED);
            }
        }
        if (hovered) drawTips(ui, z, showMeaning);
    }

    private void drawGlow(Ui ui, float z) {
        ui.sb.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        ui.region(ImageMaster.CARD_SKILL_BG_SILHOUETTE, x, y, z * 1.04f, GLOW);
        for (float duration : glows) {
            if (duration <= 0) continue;
            float ring = z * (1f + Interpolation.pow2Out.apply(0.03f, 0.11f, 1f - duration));
            ringColor.set(GLOW.r, GLOW.g, GLOW.b, duration / 2f);
            ui.region(ImageMaster.CARD_SKILL_BG_SILHOUETTE, x, y, ring, ringColor);
        }
        ui.sb.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
    }

    private void drawTips(Ui ui, float z, boolean showMeaning) {
        boolean hasPhrase = phraseTip != null;
        boolean hasMeaning = showMeaning && meaningTip != null;
        if (!hasPhrase && !hasMeaning) return;
        float total = 0;
        if (hasPhrase) total += tipTotalHeight(phraseTip);
        if (hasMeaning) total += (total > 0 ? TIP_PAD : 0) + tipTotalHeight(meaningTip);
        float bx = x + 150 * z + TIP_PAD;
        if (bx + TIP_W > 940) bx = x - 150 * z - TIP_PAD - TIP_W;
        float by = y + 210 * z - TIP_EDGE;
        if (by + TIP_EDGE - total < -340) by = -340 + total - TIP_EDGE;
        if (by > 484) by = 484;
        if (hasPhrase) by = drawTipBox(ui, bx, by, "完整词条", phraseTip);
        if (hasMeaning) drawTipBox(ui, bx, by, "完整释义", meaningTip);
    }

    private static float tipBodyHeight(List<String> content) {
        return Math.max(TIP_LINE, content.size() * TIP_LINE - 6);
    }

    private static float tipTotalHeight(List<String> content) {
        return tipBodyHeight(content) + TIP_EDGE * 3;
    }

    private static float drawTipBox(Ui ui, float bx, float by, String header, List<String> content) {
        float bodyH = tipBodyHeight(content);
        drawTipShell(ui, bx + 9, by - 14, bodyH, Settings.TOP_PANEL_SHADOW_COLOR);
        drawTipShell(ui, bx, by, bodyH, Color.WHITE);
        ui.nativeText(FontHelper.tipHeaderFont, header, bx + 22, by + 3, 276, 1, 18, Settings.GOLD_COLOR, false, true);
        for (int i = 0; i < content.size(); i++) {
            ui.nativeText(FontHelper.tipBodyFont, content.get(i), bx + 22, by - 28.5f - i * TIP_LINE,
                    276, 1, 17, Settings.CREAM_COLOR, false, true);
        }
        return by - bodyH - TIP_EDGE * 3 - TIP_PAD;
    }

    private static void drawTipShell(Ui ui, float bx, float by, float bodyH, Color color) {
        float px = Math.round(ui.x(bx)), pw = Math.round(TIP_W * ui.scale);
        float y1 = Math.round(ui.y(by - bodyH - TIP_EDGE * 2));
        float y2 = Math.round(ui.y(by - bodyH - TIP_EDGE));
        float y3 = Math.round(ui.y(by));
        float y4 = Math.round(ui.y(by + TIP_EDGE));
        ui.sb.setColor(color);
        ui.sb.draw(ImageMaster.KEYWORD_TOP, px, y3, pw, y4 - y3);
        ui.sb.draw(ImageMaster.KEYWORD_BODY, px, y2, pw, y3 - y2);
        ui.sb.draw(ImageMaster.KEYWORD_BOT, px, y1, pw, y2 - y1);
        ui.sb.setColor(Color.WHITE);
    }
}
