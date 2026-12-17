package bettervocab;

import java.nio.file.Paths;
import java.util.*;
import static bettervocab.Memory.Answer.*;

public final class StudyTest {
    public static void main(String[] args) throws Exception {
        long start = System.currentTimeMillis();
        Lexicon dict = new Lexicon();
        ProgressFile file = new ProgressFile(Paths.get(args[0], "跨日学习记录.json"));
        Study s = new Study(dict, file.load());
        int day = 20700;
        Study.Batch batch = s.preview("\uFEFFtake off\r\n Apple \nTAKE    OFF\n\r\nin spite of\n"
                + "a piece of cake\nice cream\rlook up\nbook\nruler\nzzzxxyy-unknown\nbook ruler");
        assert batch.accepted.equals(Arrays.asList("take off", "apple", "in spite of", "a piece of cake",
                "ice cream", "look up", "book", "ruler")) : batch.accepted;
        assert batch.duplicates == 1 && batch.missing.size() == 2;
        assert dict.find("take off").meaning.contains("起飞");
        assert dict.find("ice cream").meaning.contains("冰淇淋");
        s.data.selected.addAll(batch.accepted);
        s.data.book = Lexicon.Book.MANUAL;
        assert s.next(day).equals("take off");
        s.answer(s.next(day), FORGOT, day, 3200);
        s.answer(s.next(day), FUZZY, day, 1200);
        s.answer(s.next(day), KNOWN, day, 800);
        assert s.next(day).equals("take off");
        file.save(s.data);
        s = new Study(dict, file.load());
        assert s.next(day).equals("take off");
        Memory lapse = s.data.learned.get("take off");
        double stored = lapse.halfLife;
        s.answer("take off", KNOWN, day, 2100);
        assert lapse.halfLife == stored && lapse.dueDay == day + 1 && lapse.firstAnswer == FORGOT;
        assert s.preview("TAKE OFF\nbook").duplicates == 2;
        assert s.stats(day).total() == 3 && s.stats(day).millis == 7300;
        assert s.stats(day).forgot == 1 && s.stats(day).known == 1;
        for (int i = 0; i < 3; i++) s.answer(s.next(day), KNOWN, day, 500);
        assert s.next(day).equals("apple");
        while (s.next(day) != null) s.answer(s.next(day), KNOWN, day, 500);
        assert s.stats(day).total() == 8 && s.stats(day).shown == 10;
        assert s.pending(day) == 0;
        s.data.book = Lexicon.Book.CET4;
        s.data.target = 8;
        assert s.next(day) == null;
        assert s.next(day + 1).equals("take off");
        s.answer("take off", KNOWN, day + 1, 1000);
        assert lapse.reviewDays == 2 && lapse.dueDay > day + 1;
        assert s.stats(day + 1).fresh == 0 && s.stats(day).total() == 8;
        assert s.select(10, false) == 10;
        file.save(s.data);
        assert file.load().learned.size() == 8;
        for (Lexicon.Book book : Lexicon.Book.values()) {
            if (book == Lexicon.Book.MANUAL) continue;
            List<String> words = dict.words(book);
            assert words.size() > 1000;
            for (String word : words.subList(0, 3)) assert dict.find(word).word.equals(word);
        }
        // Simulate missed days, changing books and a mixture of successful and failed recalls.
        int answered = 0;
        Random rng = new Random(17);
        for (int d = day + 2; d <= day + 100; d++) {
            if (d % 7 == 0) continue;
            if (d == day + 21) s.data.book = Lexicon.Book.IELTS;
            String word;
            while ((word = s.next(d)) != null) {
                Memory m = s.data.learned.get(word);
                if (m != null) assert m.dueDay <= d || (m.lastDay == d && m.retryAt > 0);
                int r = rng.nextInt(10);
                s.answer(word, r < 7 ? KNOWN : r == 7 ? FUZZY : FORGOT, d, 900);
                answered++;
                assert answered < 10000;
            }
            assert s.pending(d) == 0;
        }
        System.out.println("通过：真实词典、逐行短语、优先队列、换书、重启、日内与跨日调度、统计。"
                + answered + " 次模拟反馈，" + (System.currentTimeMillis() - start) + " ms");
    }
}
