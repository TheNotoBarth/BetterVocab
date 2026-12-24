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
import com.megacrit.cardcrawl.helpers.input.InputAction;
import com.megacrit.cardcrawl.helpers.input.InputHelper;
import com.megacrit.cardcrawl.monsters.AbstractMonster;
import com.megacrit.cardcrawl.rooms.AbstractRoom;
import com.megacrit.cardcrawl.ui.buttons.EndTurnButton;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Paths;

@SpireInitializer
public final class BetterVocab implements PostInitializeSubscriber, OnPlayerTurnStartPostDrawSubscriber,
        PostBattleSubscriber {
    private static final String TOGETHER_IN_SPIRE = "spireTogether";
    private static BetterVocab instance;
    private Study study;
    private ProgressFile file;
    private Field multiplayerConnection;
    private AbstractGameAction pendingDraw;
    private WordPrompt prompt;
    private AbstractRoom room;
    private boolean multiplayerPrompt, closeAfterSelection;
    boolean saveFailed;

    public static void initialize() {
        instance = new BetterVocab();
        BaseMod.subscribe(instance);
    }

    @Override
    public void receivePostInitialize() {
        if (Loader.isModLoaded(TOGETHER_IN_SPIRE)) {
            try {
                multiplayerConnection = Class.forName("spireTogether.SpireTogetherMod").getField("isConnected");
            } catch (ReflectiveOperationException failure) {
                failure.printStackTrace();
            }
        }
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
        if (multiplayerPrompt) {
            closeAfterSelection = true;
            if (!prompt.hasSelection()) close();
            return;
        }
        if (study == null || !study.data.enabled || prompt != null || inMultiplayer()) return;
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

    private boolean inMultiplayer() {
        if (multiplayerConnection == null) return false;
        try {
            return multiplayerConnection.getBoolean(null);
        } catch (IllegalAccessException failure) {
            throw new IllegalStateException(failure);
        }
    }

    private void afterMultiplayerEndTurn() {
        if (study == null || !study.data.enabled || prompt != null || AbstractDungeon.isScreenUp
                || AbstractDungeon.currMapNode == null) return;
        room = AbstractDungeon.getCurrRoom();
        openPrompt(true);
    }

    private void openPrompt(boolean multiplayer) {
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
            multiplayerPrompt = multiplayer;
        } catch (RuntimeException failure) {
            failure.printStackTrace();
        }
    }

    private void close() {
        if (prompt != null) prompt.cancelAim();
        pendingDraw = null;
        prompt = null;
        room = null;
        multiplayerPrompt = closeAfterSelection = false;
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
        if (multiplayerPrompt && !inMultiplayer()) {
            close();
            return false;
        }
        if (AbstractDungeon.isScreenUp) {
            prompt.cancelAim();
            if (closeAfterSelection) close();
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
        if (prompt.cards.isEmpty() || (closeAfterSelection && !prompt.hasSelection())) close();
    }

    // Together in Spire returns early here after sending the local end-turn request.
    @SpirePatch(cls = "spireTogether.patches.network.EndTurnPatches$EndTurnPatcher", method = "Prefix",
            paramtypez = {EndTurnButton.class, boolean.class}, requiredModId = TOGETHER_IN_SPIRE)
    public static class TogetherEndTurn {
        public static SpireReturn<Void> Postfix(SpireReturn<Void> result) {
            if (result.isPresent() && instance != null) instance.afterMultiplayerEndTurn();
            return result;
        }
    }

    @SpirePatch(clz = AbstractDungeon.class, method = "update")
    public static class Modal {
        private static boolean blockGameInput;

        public static SpireReturn<Void> Prefix() {
            if (instance == null) return SpireReturn.Continue();
            if (instance.pendingDraw != null && !AbstractDungeon.isScreenUp
                    && AbstractDungeon.actionManager.currentAction == instance.pendingDraw) {
                instance.pendingDraw = null;
                instance.openPrompt(false);
                if (instance.prompt != null) return SpireReturn.Return();
            }
            if (!instance.visible()) return SpireReturn.Continue();
            boolean multiplayer = instance.multiplayerPrompt;
            instance.update();
            if (!multiplayer) return SpireReturn.Return();

            // Keep processing the shared turn while the study overlay owns local input.
            // Consume the dismissal frame too, so releasing a word cannot play a game card.
            InputHelper.updateLast();
            InputHelper.isMouseDown = InputHelper.isMouseDown_R = false;
            blockGameInput = true;
            return SpireReturn.Continue();
        }

        public static void Postfix() {
            blockGameInput = false;
        }
    }

    @SpirePatch(clz = InputAction.class, method = "isJustPressed")
    @SpirePatch(clz = InputAction.class, method = "isPressed")
    public static class PromptKeyboard {
        public static SpireReturn<Boolean> Prefix() {
            return Modal.blockGameInput ? SpireReturn.Return(false) : SpireReturn.Continue();
        }
    }
}
