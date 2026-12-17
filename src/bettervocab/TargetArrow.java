package bettervocab;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.math.Bezier;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Vector2;
import com.megacrit.cardcrawl.core.GameCursor;
import com.megacrit.cardcrawl.helpers.ImageMaster;
import com.megacrit.cardcrawl.helpers.MathHelper;
import com.megacrit.cardcrawl.helpers.input.InputHelper;

/** A local targeting cursor. Never enters the player's card or monster targeting state. */
final class TargetArrow {
    private static final Color LOCKED = new Color(1, .2f, .3f, 1);
    private final Vector2 tip = new Vector2(InputHelper.mX, InputHelper.mY);
    private final Vector2 start = new Vector2(), bend = new Vector2(), point = new Vector2();
    private final Vector2 previous = new Vector2(), tmp = new Vector2();
    private boolean visible, wasHidden;
    private float pulse;

    void show(boolean show) {
        if (show == visible) return;
        if (show) wasHidden = GameCursor.hidden;
        GameCursor.hidden = show || wasHidden;
        visible = show;
    }

    void update(boolean outside, boolean locked, float x, float y) {
        tip.x = MathHelper.mouseLerpSnap(tip.x, x);
        tip.y = MathHelper.mouseLerpSnap(tip.y, y);
        pulse = locked ? Math.min(1, pulse + Gdx.graphics.getDeltaTime()) : 0;
        show(outside);
    }

    void draw(Ui ui, float fromY) {
        if (!visible) return;
        start.set(ui.x(0), ui.y(fromY));
        float dx = tip.x - start.x, dy = tip.y - start.y;
        // A straight downward drag must keep its tangent pointing at the middle choice.
        float side = Math.min(1, Math.abs(dx) / (320 * ui.scale));
        float curve = pulse > 0 ? .18f : .68f;
        bend.set(start.x - dx * .25f, tip.y + dy * (side * curve - .5f));
        ui.sb.setColor(pulse > 0 ? LOCKED : Color.WHITE);
        previous.set(start);
        float angle = tmp.set(bend).sub(start).angle() - 90;
        float reach = start.dst(tip) / ui.scale;
        float size = Math.min(1, Math.max(.65f, reach / 320));
        int count = Math.min(20, Math.max(7, Math.round(reach / (21 * size))));
        for (int i = 0; i < count - 1; i++) {
            float t = i / (float) count;
            Bezier.quadratic(point, t, start, bend, tip, tmp);
            if (i > 0) angle = tmp.set(point).sub(previous).angle() - 90;
            segment(ui, ImageMaster.TARGET_UI_CIRCLE, point, 64, size * (7.4f + 8 * t) / 18, angle);
            previous.set(point);
        }
        angle = tmp.set(tip).sub(previous).angle() - 90;
        segment(ui, ImageMaster.TARGET_UI_ARROW, tip, 128, size * Interpolation.elasticOut.apply(1, 1.2f, pulse), angle);
        ui.sb.setColor(Color.WHITE);
    }

    private void segment(Ui ui, Texture texture, Vector2 p, int half, float size, float angle) {
        int width = half * 2;
        float scale = size * ui.scale;
        ui.sb.draw(texture, p.x - half, p.y - half, half, half, width, width, scale, scale,
                angle, 0, 0, width, width, false, false);
    }
}
