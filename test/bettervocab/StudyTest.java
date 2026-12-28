package bettervocab;

import java.nio.file.Paths;
import java.util.*;
import static bettervocab.Memory.Answer.*;

public final class StudyTest {
    private static String next(Study study, int day) {
        List<String> words = study.turn(day, 1);
        return words.isEmpty() ? null : words.get(0);
    }

    private static void previews(Lexicon dictionary, int day) {
        int difficulty = dictionary.difficulty("apple");
        for (Memory.Answer choice : Memory.Answer.values()) {
            Memory m = new Memory();
            int first = m.previewDays(day, choice, difficulty);
            assert m.reviewDays == 0 && m.dueDay == 0 && m.firstAnswer == null;
            m.record(day, choice, difficulty, 1);
            assert m.dueDay == day + first;
            for (Memory.Answer retry : Memory.Answer.values())
                assert m.previewDays(day, retry, difficulty) == first;
            double life = m.halfLife;
            int level = m.difficulty, next = m.dueDay + 3;
            int later = m.previewDays(next, choice, difficulty);
            assert m.halfLife == life && m.difficulty == level && m.dueDay == day + first;
            m.record(next, choice, difficulty, 2);
            assert m.dueDay == next + later;
        }

        Study s = new Study(dictionary, new Study.Data());
        s.data.book = Lexicon.Book.MANUAL;
        s.toggle("apple");
        String preview = s.previewAnswer("apple", FUZZY, day);
        assert s.data.learned.isEmpty() && s.data.history.isEmpty();
        s.answer("apple", FUZZY, day, 300);
        Memory apple = s.data.learned.get("apple");
        assert "apple".equals(next(s, day)) && preview.equals("今日" + apple.progressPercent() + "%");
        assert s.previewAnswer("apple", FORGOT, day).equals(preview);
        assert s.previewAnswer("apple", KNOWN, day).equals((apple.dueDay - day) + "天后复习");
        s.answer("apple", KNOWN, day, 100);
        assert next(s, day) == null;

        s.data.target = 1;
        s.data.stopAtGoal = true;
        int due = apple.dueDay;
        assert s.previewAnswer("apple", FORGOT, due).equals("1天后复习");
        s.data.newOnly = true;
        assert s.previewAnswer("apple", FORGOT, due).equals("今日12%");
        s.answer("apple", FORGOT, due, 200);
        assert "apple".equals(next(s, due));
    }

    private static void progress(Lexicon dictionary, int day, ProgressFile file) throws Exception {
        Study s = new Study(dictionary, new Study.Data());
        s.data.book = Lexicon.Book.MANUAL;
        s.answer("book", KNOWN, day, 400);
        Memory book = s.data.learned.get("book");
        book.dueDay = day + 364;
        assert book.progressPercent() == 99;
        book.dueDay = day + 365;
        assert book.progressPercent() == 100;
        book.dueDay = day + 400;
        file.save(s.data);
        s = new Study(dictionary, file.load());
        book = s.data.learned.get("book");
        assert next(s, day + 330) == null && book.progressPercent() == 100;
        assert "book".equals(next(s, day + 400)) && book.progressPercent() == 100;
        s.answer("book", FORGOT, day + 400, 400);
        assert book.progressPercent() == 12 && "book".equals(next(s, day + 401));
        book.mastered = true;
        assert book.progressPercent() == 100 && next(s, day + 401) == null;
    }

    private static void plans(Lexicon dictionary, int day, ProgressFile file) throws Exception {
        Study s = new Study(dictionary, new Study.Data());
        Study.Data data = s.data;
        data.book = Lexicon.Book.MANUAL;
        data.selected.addAll(Arrays.asList("book", "apple", "ice cream", "take off", "ruler"));
        s.answer("book", FORGOT, day - 1, 1400);
        data.perTurn = 2;
        data.target = 3;
        data.byMonsters = false;
        data.stopAtGoal = true;
        assert s.turn(day, 4).equals(Arrays.asList("book", "apple"));
        data.byMonsters = true;
        assert s.turn(day, 0).isEmpty();
        assert s.turn(day, 3).equals(Arrays.asList("book", "apple", "ice cream"));
        assert s.newSlots(day) == 2 && s.pending(day) == 3;
        data.newFirst = true;
        assert s.turn(day, 3).equals(Arrays.asList("apple", "ice cream", "take off"));
        assert s.newSlots(day) == 3;
        data.newOnly = true;
        data.newFirst = false;
        assert s.pending(day) == 4 && s.newSlots(day) == 3;
        assert s.turn(day, 3).equals(Arrays.asList("book", "apple", "ice cream", "take off"));
        s.answer("ice cream", KNOWN, day, 900);
        s.answer("book", KNOWN, day, 400);
        assert s.completed(day) == 1 && data.selected.size() == 3;
        s.answer("apple", FORGOT, day, 300);
        assert s.turn(day, 5).equals(Collections.singletonList("take off"));
        s.answer("take off", KNOWN, day, 310);
        assert s.turn(day, 5).isEmpty() && s.pending(day) == 0;
        data.stopAtGoal = false;
        assert s.turn(day, 2).equals(Arrays.asList("ruler", "apple"));
        s.toggle("apple");
        assert s.turn(day, 2).equals(Arrays.asList("apple", "ruler"));
        s.toggle("apple");
        assert data.learned.get("apple").retryAt > 0;
        s.forget("apple");
        data.book = Lexicon.Book.CET4;
        assert !s.turn(day, 3).contains("apple");
        s.toggle("apple");
        assert next(s, day).equals("apple");
        s.answer("apple", KNOWN, day, 410);
        assert s.stats(day).total() == 4 && s.completed(day) == 3;
        data.target = 0;
        assert s.turn(day, 3).isEmpty();
        data.newFirst = true;
        data.target = 1;
        s.answer("time", FORGOT, day, 450);
        assert data.learned.get("time").dueDay == day + 1;
        assert next(s, day + 1).equals("ruler");
        s.answer("ruler", KNOWN, day + 1, 200);
        assert next(s, day + 1).equals("time");
        file.save(data);
        Study loaded = new Study(dictionary, file.load());
        assert loaded.data.perTurn == 2 && loaded.data.byMonsters && loaded.data.newFirst
                && loaded.data.newOnly && !loaded.data.stopAtGoal;
        loaded.clear();
        file.save(loaded.data);
        Study.Data cleared = file.load();
        assert cleared.learned.isEmpty() && cleared.history.isEmpty() && cleared.selected.isEmpty()
                && cleared.removed.isEmpty() && cleared.perTurn == 2;
    }

    private static void overduePlan(Lexicon dictionary, int day) {
        Study s = new Study(dictionary, new Study.Data());
        s.data.book = Lexicon.Book.MANUAL;
        s.data.target = 2;
        s.data.stopAtGoal = true;
        s.data.newFirst = true;
        s.data.selected.add("ruler");
        s.answer("book", FORGOT, day - 1, 100);
        s.answer("apple", FORGOT, day - 2, 100);
        s.answer("time", FORGOT, day - 2, 100);
        s.answer("take off", FORGOT, day - 1, 100);
        s.data.learned.get("take off").mastered = true;
        s.answer("look up", KNOWN, day, 100);

        Set<String> expected = new HashSet<>(Arrays.asList("book", "apple", "time"));
        assert s.pending(day) == 3 && s.newSlots(day) == 0;
        assert new HashSet<>(s.turn(day, 5)).equals(expected);
        while (!expected.isEmpty()) {
            String word = next(s, day);
            assert expected.remove(word) : word;
            s.answer(word, KNOWN, day, 100);
            assert s.pending(day) == expected.size();
        }
        assert s.finished(day) && next(s, day) == null && s.data.selected.contains("ruler");
    }

    private static void languages(Lexicon dictionary, int day, ProgressFile file) throws Exception {
        Study s = new Study(dictionary, new Study.Data());
        s.answer("apple", KNOWN, day, 300);
        s.toggle("book");
        s.data.book = Lexicon.Book.N5;
        Study.Batch words = s.preview("学校\nがっこう\n開く\napple");
        assert words.accepted.containsAll(Arrays.asList("学校（がっこう）", "開く（あく）", "開く（ひらく）"));
        assert words.missing.equals(Collections.singletonList("apple"));
        s.progress().selected.addAll(words.accepted);
        assert "学校（がっこう）".equals(next(s, day));
        s.answer(next(s, day), KNOWN, day, 500);
        file.save(s.data);
        s = new Study(dictionary, file.load());
        s.data.book = Lexicon.Book.JA_MANUAL;
        assert s.stats(day).millis == 500 && !s.progress().selected.contains("book");
        s.clear();
        assert next(s, day) == null;
        s.data.book = Lexicon.Book.MANUAL;
        assert "book".equals(next(s, day)) && s.stats(day).millis == 300;
        assert s.progress().learned.containsKey("apple");
    }

    public static void main(String[] args) throws Exception {
        long start = System.currentTimeMillis();
        Lexicon dict = new Lexicon();
        ProgressFile file = new ProgressFile(Paths.get(args[0], "跨日学习记录.json"));
        Study s = new Study(dict, file.load());
        int day = 20700;
        assert s.data.target == 50 && s.turn(day, 1).size() == 1 && s.turn(day, 3).size() == 3;
        Study.Batch batch = s.preview("\uFEFFtake off\r\n Apple \nTAKE    OFF\n\r\nin spite of\n"
                + "a piece of cake\nice cream\rlook up\nbook\nruler\nzzzxxyy-unknown\nbook ruler");
        assert batch.accepted.equals(Arrays.asList("take off", "apple", "in spite of", "a piece of cake",
                "ice cream", "look up", "book", "ruler")) : batch.accepted;
        assert batch.duplicates == 1 && batch.missing.size() == 2;
        assert dict.find("take off").meaning.contains("起飞");
        assert dict.find("ice cream").meaning.contains("冰淇淋");
        s.data.selected.addAll(batch.accepted);
        s.data.book = Lexicon.Book.MANUAL;
        assert next(s, day).equals("take off");
        s.answer(next(s, day), FORGOT, day, 3200);
        s.answer(next(s, day), FUZZY, day, 1200);
        s.answer(next(s, day), KNOWN, day, 800);
        assert next(s, day).equals("take off");
        file.save(s.data);
        s = new Study(dict, file.load());
        assert next(s, day).equals("take off");
        Memory lapse = s.data.learned.get("take off");
        double stored = lapse.halfLife;
        s.answer("take off", KNOWN, day, 2100);
        assert lapse.halfLife == stored && lapse.dueDay == day + 1 && lapse.firstAnswer == FORGOT;
        assert s.preview("TAKE OFF\nbook").duplicates == 2;
        assert s.stats(day).total() == 3 && s.stats(day).millis == 7300;
        assert s.stats(day).forgot == 1 && s.stats(day).known == 1;
        for (int i = 0; i < 3; i++) s.answer(next(s, day), KNOWN, day, 500);
        assert next(s, day).equals("apple");
        while (next(s, day) != null) s.answer(next(s, day), KNOWN, day, 500);
        assert s.stats(day).total() == 8 && s.stats(day).shown == 10;
        assert s.pending(day) == 0;
        s.data.book = Lexicon.Book.CET4;
        s.data.target = 8;
        assert s.turn(day, 2).size() == 2 && s.pending(day) == 0;
        s.data.stopAtGoal = true;
        s.data.byMonsters = false;
        file.save(s.data);
        Study saved = new Study(dict, file.load());
        assert saved.turn(day, 2).isEmpty() && saved.turn(day + 1, 2).size() == 1;
        assert next(s, day) == null;
        assert next(s, day + 1).equals("take off");
        s.answer("take off", KNOWN, day + 1, 1000);
        assert lapse.reviewDays == 2 && lapse.dueDay > day + 1;
        assert s.stats(day + 1).fresh == 0 && s.stats(day).total() == 8;
        assert s.select(10, false) == 10;
        file.save(s.data);
        assert file.load().learned.size() == 8;
        for (Lexicon.Book book : Lexicon.Book.values()) {
            if (book.manual()) continue;
            List<String> words = dict.words(book);
            assert words.size() > (book.japanese ? 500 : 1000);
            for (String word : words.subList(0, 3)) assert dict.find(word).word.equals(word);
        }
        // Simulate missed days, changing books and a mixture of successful and failed recalls.
        int answered = 0;
        Random rng = new Random(17);
        for (int d = day + 2; d <= day + 100; d++) {
            if (d % 7 == 0) continue;
            if (d == day + 21) s.data.book = Lexicon.Book.IELTS;
            String word;
            while ((word = next(s, d)) != null) {
                Memory m = s.data.learned.get(word);
                if (m != null) assert m.dueDay <= d || (m.lastDay == d && m.retryAt > 0);
                int r = rng.nextInt(10);
                s.answer(word, r < 7 ? KNOWN : r == 7 ? FUZZY : FORGOT, d, 900);
                answered++;
                assert answered < 10000;
            }
            assert s.pending(d) == 0;
        }
        previews(dict, day);
        progress(dict, day, file);
        plans(dict, day, file);
        overduePlan(dict, day);
        languages(dict, day, file);
        System.out.println("通过：真实词典、逐行短语、选词、多卡、每日指标、学习顺序、移出及清空、换书、重启、日内与跨日调度、统计。"
                + answered + " 次模拟反馈，" + (System.currentTimeMillis() - start) + " ms");
    }
}
