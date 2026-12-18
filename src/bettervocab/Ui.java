package bettervocab;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.*;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.megacrit.cardcrawl.core.Settings;
import com.megacrit.cardcrawl.helpers.FontHelper;
import com.megacrit.cardcrawl.helpers.ImageMaster;
import com.megacrit.cardcrawl.helpers.input.InputHelper;
import java.util.ArrayList;
import java.util.List;

/** Shared drawing and pointer coordinates, in 1920 x 1080 units. */
final class Ui {
    static final Color MUTED = Color.valueOf("b1bdbeff");
    static final Color SHADOW = Color.valueOf("0a1019bb");
    static final Color RULE = Color.valueOf("f2e5c044");
    static final Color[] GRADES = {Color.valueOf("88e3b7ff"), Color.valueOf("ffca66ff"), Color.valueOf("ff957fff")};
    private static BitmapFont chinese;
    private final GlyphLayout layout = new GlyphLayout();
    private final Color old = new Color();
    final SpriteBatch sb;
    final float scale, mx, my, originY;
    private final boolean smoothText;

    Ui(SpriteBatch sb) { this(sb, false); }

    static Ui panel(SpriteBatch sb) { return new Ui(sb, true); }

    private Ui(SpriteBatch sb, boolean panel) {
        this.sb = sb;
        scale = Math.min(Settings.WIDTH / 1920f, Settings.HEIGHT / 1080f);
        smoothText = panel && scale < 1;
        originY = Settings.HEIGHT / 2f - (panel ? 30 * scale : 0);
        mx = (InputHelper.mX - Settings.WIDTH / 2f) / scale;
        my = (InputHelper.mY - originY) / scale;
    }

    float x(float x) { return Settings.WIDTH / 2f + x * scale; }
    float y(float y) { return originY + y * scale; }

    boolean over(float x, float y, float w, float h) {
        return Math.abs(mx - x) < w / 2 && Math.abs(my - y) < h / 2;
    }

    void image(Texture texture, float x, float y, float w, float h, Color color) {
        if (sb == null) return;
        sb.setColor(color);
        sb.draw(texture, x(x - w / 2), y(y - h / 2), w * scale, h * scale);
        sb.setColor(Color.WHITE);
    }

    void rect(float x, float y, float w, float h, Color color) {
        image(ImageMaster.WHITE_SQUARE_IMG, x, y, w, h, color);
    }

    void region(TextureAtlas.AtlasRegion region, float x, float y, float z, Color color) {
        float left = x + z * (region.offsetX - region.originalWidth / 2f);
        float bottom = y + z * (region.offsetY - region.originalHeight / 2f);
        sb.setColor(color);
        sb.draw(region, x(left), y(bottom), z * region.packedWidth * scale, z * region.packedHeight * scale);
        sb.setColor(Color.WHITE);
    }

    private BitmapFont font(BitmapFont normal) {
        if (!smoothText && Settings.language == Settings.GameLanguage.ZHS) return normal;
        if (chinese == null) {
            FreeTypeFontGenerator generator = new FreeTypeFontGenerator(
                    Gdx.files.internal("font/zhs/SourceHanSerifSC-Bold.otf"));
            FreeTypeFontGenerator.FreeTypeFontParameter p = new FreeTypeFontGenerator.FreeTypeFontParameter();
            p.incremental = true;
            p.size = Math.max(26, Math.round(26 * Settings.scale));
            p.minFilter = p.magFilter = Texture.TextureFilter.Linear;
            chinese = generator.generateFont(p);
            chinese.setUseIntegerPositions(false);
        }
        return chinese;
    }

    void label(String text, float x, float y, float width, float size, Color color) {
        text(FontHelper.tipBodyFont, text, x, y, width, size, color, true);
    }

    void title(String text, float x, float y, float width, float size, Color color) {
        text(FontHelper.buttonLabelFont, text, x, y, width, size, color, true);
    }

    void text(BitmapFont base, String text, float x, float y, float width, float size, Color color, boolean shadow) {
        text(base, text, x, y, width, size, color, shadow, true);
    }

    void leftLabel(String text, float x, float y, float width, float size, Color color) {
        text(FontHelper.cardDescFont_N, text, x, y, width, size, color, true, false);
    }

    void text(BitmapFont base, String text, float x, float y, float width, float size, Color color,
              boolean shadow, boolean centered) {
        drawText(base, text, x, y, width, size, 0, color, shadow, centered, false);
    }

    void nativeText(BitmapFont base, String text, float x, float y, float width, float zoom, float fallbackSize,
                    Color color, boolean centered, boolean snap) {
        drawText(base, text, x, y, width, fallbackSize * zoom, zoom, color, false, centered, snap);
    }

    void cardText(BitmapFont base, String text, float cx, float cy, float offsetX, float offsetY,
                  float width, float zoom, float fallbackSize, boolean roundY, Color color) {
        if (sb == null || text.isEmpty()) return;
        BitmapFont f = font(base);
        float sx = f.getScaleX(), sy = f.getScaleY();
        f.getData().setScale(1f);
        float target = f == base ? zoom * scale / Settings.scale : fallbackSize * zoom * scale / f.getCapHeight();
        layout.setText(f, text);
        target = Math.min(target, width * scale / Math.max(1, layout.width));
        if (Math.abs(target - 1f) < 0.001f) target = 1f;
        old.set(f.getColor());
        f.getData().setScale(target);
        FontHelper.renderRotatedText(sb, f, text, x(cx), y(cy), offsetX * scale, offsetY * scale, 0f, roundY, color);
        f.getData().setScale(sx, sy);
        f.setColor(old);
    }

    private void drawText(BitmapFont base, String text, float x, float y, float width, float size, float nativeZoom,
                          Color color, boolean shadow, boolean centered, boolean snap) {
        if (sb == null || text.isEmpty()) return;
        BitmapFont f = font(base);
        float sx = f.getScaleX(), sy = f.getScaleY();
        f.getData().setScale(1f);
        float target = nativeZoom > 0 && f == base
                ? nativeZoom * scale / Settings.scale
                : size * scale / f.getCapHeight();
        layout.setText(f, text);
        target = Math.min(target, width * scale / Math.max(1, layout.width));
        if (Math.abs(target - 1f) < 0.001f) target = 1f;
        old.set(f.getColor());
        f.getData().setScale(target);
        layout.setText(f, text);
        float left = x(x) - (centered ? layout.width / 2 : 0);
        float top = y(y) + layout.height / 2;
        if (snap || f.usesIntegerPositions()) {
            left = Math.round(left);
            top = Math.round(top);
        }
        if (shadow) {
            f.setColor(SHADOW);
            f.draw(sb, text, left + scale, top - 2 * scale);
        }
        f.setColor(color);
        f.draw(sb, text, left, top);
        f.getData().setScale(sx, sy);
        f.setColor(old);
    }

    List<String> wrap(String raw, float width, float size, int limit) {
        return wrap(FontHelper.cardDescFont_L, raw, width, size, 0, limit);
    }

    List<String> wrapNative(BitmapFont base, String raw, float width, float zoom, float fallbackSize, int limit) {
        return wrap(base, raw, width, fallbackSize * zoom, zoom, limit);
    }

    private List<String> wrap(BitmapFont base, String raw, float width, float size, float nativeZoom, int limit) {
        BitmapFont f = font(base);
        float sx = f.getScaleX(), sy = f.getScaleY();
        f.getData().setScale(1f);
        try {
            List<String> lines = new ArrayList<>();
            int start = 0;
            String value = raw.replace("\\n", "\n").replace(", ", "，").trim();
            float max = nativeZoom > 0 && f == base
                    ? width * Settings.scale / nativeZoom
                    : width * f.getCapHeight() / size;
            while (start < value.length() && lines.size() < limit) {
                int end = start + 1;
                int lastBreak = -1;
                while (end <= value.length()) {
                    char c = value.charAt(end - 1);
                    if (c == '\n') break;
                    layout.setText(f, value.substring(start, end));
                    boolean separator = "，、;；。".indexOf(c) >= 0;
                    if (layout.width > max && end > start + 1) {
                        if (!separator) {
                            end = lastBreak > start + (end - start) / 2 ? lastBreak : end - 1;
                        }
                        break;
                    }
                    if (separator || c == ' ') lastBreak = end;
                    end++;
                }
                end = Math.min(end, value.length());
                String line = value.substring(start, end).trim();
                if (!line.isEmpty()) lines.add(line);
                start = end;
                while (start < value.length() && Character.isWhitespace(value.charAt(start))) start++;
            }
            if (start < value.length()) {
                int last = lines.size() - 1;
                lines.set(last, lines.get(last) + "…");
            }
            return lines;
        } finally {
            f.getData().setScale(sx, sy);
        }
    }
}
