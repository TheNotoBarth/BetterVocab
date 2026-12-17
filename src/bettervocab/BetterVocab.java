package bettervocab;

import basemod.BaseMod;
import basemod.interfaces.*;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.evacipated.cardcrawl.modthespire.lib.*;
import com.megacrit.cardcrawl.characters.AbstractPlayer;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.helpers.RelicLibrary;
import com.megacrit.cardcrawl.rooms.AbstractRoom;
import java.io.IOException;
import java.nio.file.Paths;

@SpireInitializer
public final class BetterVocab implements PostInitializeSubscriber, OnPlayerTurnStartPostDrawSubscriber,
        PostRenderSubscriber, PostBattleSubscriber {
    private static BetterVocab instance;
    private Study study;
    private ProgressFile file;
    private WordCard card;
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
            BaseMod.registerModBadge(RelicLibrary.getRelic("Enchiridion").img, "更好的背词mod",
                    "Noto", "每回合一词", new VocabularyPanel(study, this));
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
        if (study == null || !study.data.enabled || card != null) return;
        String word = study.next(Study.today());
        if (word == null) return;
        try {
            Lexicon.Entry entry = study.dictionary.find(word);
            if (entry == null) return;
            Memory memory = study.data.learned.get(word);
            String type = memory == null ? "新学" : memory.lastDay == Study.today() ? "巩固" : "复习";
            room = AbstractDungeon.getCurrRoom();
            card = new WordCard(entry, type, new Ui(null));
        } catch (RuntimeException failure) {
            failure.printStackTrace();
        }
    }

    private void close() {
        if (card != null) card.cancelAim();
        card = null;
        room = null;
    }

    @Override
    public void receivePostBattle(AbstractRoom ended) { close(); }

    private boolean visible() {
        if (card == null) return false;
        if (AbstractDungeon.currMapNode == null || room == null || room != AbstractDungeon.getCurrRoom()
                || room.phase != AbstractRoom.RoomPhase.COMBAT || room.isBattleOver
                || AbstractDungeon.player == null || AbstractDungeon.player.currentHealth <= 0) {
            close();
            return false;
        }
        if (AbstractDungeon.isScreenUp) {
            card.cancelAim();
            return false;
        }
        return true;
    }

    @Override
    public void receivePostRender(SpriteBatch sb) {
        if (visible()) card.render(new Ui(sb));
    }

    private void update() {
        Memory.Answer answer = card.update(new Ui(null));
        if (answer != null) {
            study.answer(card.entry.word, answer, Study.today(), (System.nanoTime() - card.opened) / 1_000_000);
            close();
            save();
        } else if (card.skipped) {
            close();
        }
    }

    // Keep game input bookkeeping running. Pause only the dungeon while the prompt is visible,
    // including the release frame, without changing screen flags, actions, energy or the hand.
    @SpirePatch(clz = AbstractDungeon.class, method = "update")
    public static class Modal {
        public static SpireReturn<Void> Prefix() {
            if (instance == null || !instance.visible()) return SpireReturn.Continue();
            instance.update();
            return SpireReturn.Return();
        }
    }

    // The next-turn callback can also run midway through AbstractRoom.update().
    @SpirePatch(clz = AbstractPlayer.class, method = "updateInput")
    public static class OpeningFrame {
        public static SpireReturn<Void> Prefix() {
            return instance != null && instance.visible() ? SpireReturn.Return() : SpireReturn.Continue();
        }
    }
}
