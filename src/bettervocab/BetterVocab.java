package bettervocab;

import basemod.BaseMod;
import basemod.interfaces.*;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.evacipated.cardcrawl.modthespire.Loader;
import com.evacipated.cardcrawl.modthespire.ModInfo;
import com.evacipated.cardcrawl.modthespire.lib.*;
import com.megacrit.cardcrawl.actions.AbstractGameAction;
import com.megacrit.cardcrawl.actions.common.DrawCardAction;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.helpers.RelicLibrary;
import com.megacrit.cardcrawl.helpers.TipHelper;
import com.megacrit.cardcrawl.monsters.AbstractMonster;
import com.megacrit.cardcrawl.rooms.AbstractRoom;
import java.io.IOException;
import java.nio.file.Paths;

@SpireInitializer
public final class BetterVocab implements PostInitializeSubscriber, OnPlayerTurnStartPostDrawSubscriber,
        PostBattleSubscriber {
    private static BetterVocab instance;
    private Study study;
    private ProgressFile file;
    private AbstractGameAction pendingDraw;
    private WordPrompt prompt;
    private AbstractRoom room;
    boolean saveFailed;

    public static void initialize() {
        instance = new BetterVocab();
        BaseMod.subscribe(instance);
    }

    @Override
    public void receivePostInitialize() {
        try {
            file = new ProgressFile(Paths.get(SpireConfig.makeFilePath("BetterVocab", "study", "json")));
            study = new Study(new Lexicon(), file.load());
            for (ModInfo info : Loader.MODINFOS) {
                if (!"BetterVocab".equals(info.ID)) continue;
                BaseMod.registerModBadge(RelicLibrary.getRelic("Enchiridion").img, info.Name,
                        String.join(", ", info.Authors), info.Description, new VocabularyPanel(study, this));
                break;
            }
        } catch (IOException | RuntimeException failure) {
            failure.printStackTrace();
            study = null;
        }
    }

    void save() {
        try {
            file.save(study.data);
            saveFailed = false;
        } catch (IOException | RuntimeException failure) {
            saveFailed = true;
            failure.printStackTrace();
        }
    }

    @Override
    public void receiveOnPlayerTurnStartPostDraw() {
        pendingDraw = null;
        if (study == null || !study.data.enabled || prompt != null) return;
        // Both the opening hand and later turns queue the draw before this callback.
        // Remember the action itself so a mid-turn draw can never trigger another prompt.
        for (AbstractGameAction action : AbstractDungeon.actionManager.actions) {
            if (action instanceof DrawCardAction) {
                room = AbstractDungeon.getCurrRoom();
                pendingDraw = action;
                break;
            }
        }
    }

    private void beforeDraw() {
        pendingDraw = null;
        if (!inCombat()) return;
        int monsters = 0;
        if (room.monsters != null) {
            for (AbstractMonster monster : room.monsters.monsters) {
                if (!monster.isDeadOrEscaped() && !monster.halfDead && !monster.isDying
                        && !monster.isEscaping && !monster.escaped && monster.currentHealth > 0) monsters++;
            }
        }
        try {
            WordPrompt turn = new WordPrompt(study, Study.today(), monsters);
            if (turn.cards.isEmpty()) return;
            prompt = turn;
        } catch (RuntimeException failure) {
            failure.printStackTrace();
        }
    }

    private void close() {
        if (prompt != null) prompt.cancelAim();
        pendingDraw = null;
        prompt = null;
        room = null;
    }

    @Override
    public void receivePostBattle(AbstractRoom ended) { close(); }

    private boolean inCombat() {
        if (AbstractDungeon.currMapNode == null || room == null || room != AbstractDungeon.getCurrRoom()
                || room.phase != AbstractRoom.RoomPhase.COMBAT || room.isBattleOver
                || AbstractDungeon.player == null || AbstractDungeon.player.currentHealth <= 0) {
            close();
            return false;
        }
        return true;
    }

    private boolean visible() {
        if (prompt == null || !inCombat()) return false;
        if (AbstractDungeon.isScreenUp) {
            prompt.cancelAim();
            return false;
        }
        return true;
    }

    // The game flushes all queued tooltips here, after BaseMod's render hook and before the cursor.
    @SpirePatch(clz = TipHelper.class, method = "render")
    public static class PromptLayer {
        public static void Postfix(SpriteBatch sb) {
            if (instance != null && instance.visible()) instance.prompt.render(new Ui(sb));
        }
    }

    private void update() {
        if (prompt.update(new Ui(null))) save();
        if (prompt.cards.isEmpty()) close();
    }

    // Keep game input bookkeeping running. Pause only the dungeon while the prompt is visible,
    // including the release frame, without changing screen flags, actions, energy or the hand.
    @SpirePatch(clz = AbstractDungeon.class, method = "update")
    public static class Modal {
        public static SpireReturn<Void> Prefix() {
            if (instance == null) return SpireReturn.Continue();
            if (instance.pendingDraw != null && !AbstractDungeon.isScreenUp
                    && AbstractDungeon.actionManager.currentAction == instance.pendingDraw) {
                instance.beforeDraw();
                if (instance.prompt != null) return SpireReturn.Return();
            }
            if (!instance.visible()) return SpireReturn.Continue();
            instance.update();
            return SpireReturn.Return();
        }
    }
}
