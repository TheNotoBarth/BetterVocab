package bettervocab;

import bettervocab.Lexicon.Book;
import bettervocab.Memory.Answer;
import java.time.LocalDate;
import java.util.*;

final class Study {
    static final class Day {
        int known, fuzzy, forgot, fresh, shown;
        long millis;
        int total() { return known + fuzzy + forgot; }
    }

    static final class Data {
        boolean enabled = true;
        Book book = Book.CET4;
        int target = 50;
        Set<String> selected = new LinkedHashSet<>();
        Map<String, Memory> learned = new LinkedHashMap<>();
        Map<Integer, Day> history = new TreeMap<>();
    }

    static final class Batch {
        final List<String> accepted = new ArrayList<>();
        final List<String> missing = new ArrayList<>();
        int duplicates;
    }

    final Data data;
    final Lexicon dictionary;

    Study(Lexicon dictionary, Data data) {
        this.dictionary = dictionary;
        this.data = data;
    }

    static int today() { return (int) LocalDate.now().toEpochDay(); }

    Day stats(int day) { return data.history.getOrDefault(day, new Day()); }

    Batch preview(String text) {
        Batch batch = new Batch();
        Set<String> keys = new LinkedHashSet<>();
        for (String line : text.split("\\R")) {
            String key = Lexicon.key(line.replace("\uFEFF", ""));
            if (!key.isEmpty() && !keys.add(key)) batch.duplicates++;
        }
        dictionary.resolve(keys).forEach((key, word) -> {
            if (word == null) batch.missing.add(key);
            else if (data.learned.containsKey(word) || data.selected.contains(word)) batch.duplicates++;
            else batch.accepted.add(word);
        });
        return batch;
    }

    List<String> bookWords() {
        return data.book == Book.MANUAL ? new ArrayList<>(data.selected) : dictionary.words(data.book);
    }

    boolean isNew(String word) {
        return !data.learned.containsKey(word) && !data.selected.contains(word);
    }

    int select(int count, boolean random) {
        List<String> pool = new ArrayList<>(bookWords());
        if (random) Collections.shuffle(pool);
        int added = 0;
        for (String word : pool) {
            if (added >= count) break;
            if (isNew(word) && data.selected.add(word)) added++;
        }
        return added;
    }

    String next(int day) {
        if (!data.enabled) return null;
        Day today = stats(day);
        String retry = null, review = null;
        int earliest = Integer.MAX_VALUE;
        double lowest = Double.POSITIVE_INFINITY;
        for (Map.Entry<String, Memory> item : data.learned.entrySet()) {
            Memory m = item.getValue();
            if (m.mastered) continue;
            if (m.lastDay == day) {
                if (m.retryAt > 0 && m.retryAt < earliest) {
                    retry = item.getKey();
                    earliest = m.retryAt;
                }
            } else if (m.dueDay <= day) {
                double p = m.recall(day);
                if (p < lowest) {
                    review = item.getKey();
                    lowest = p;
                }
            }
        }
        if (earliest <= today.shown) return retry;
        if (review != null) return review;
        if (today.total() < data.target) {
            if (!data.selected.isEmpty()) return data.selected.iterator().next();
            for (String word : dictionary.words(data.book)) {
                if (!data.learned.containsKey(word)) return word;
            }
        }
        // With no other words available, the next player turn is the next practice opportunity.
        return retry;
    }

    int due(int day, boolean includeOverdue) {
        int count = 0;
        for (Memory m : data.learned.values()) {
            if (!m.mastered && (m.dueDay == day || includeOverdue && m.dueDay < day)) count++;
        }
        return count;
    }

    int newSlots(int day) {
        return Math.max(0, data.target - stats(day).total() - due(day, true));
    }

    int pending(int day) {
        int remaining = due(day, true);
        for (Memory m : data.learned.values()) {
            if (!m.mastered && m.lastDay == day && m.retryAt > 0) remaining++;
        }
        int slots = newSlots(day);
        int count = data.selected.size();
        if (count < slots) {
            for (String word : dictionary.words(data.book)) {
                if (isNew(word) && ++count >= slots) break;
            }
        }
        return remaining + Math.min(count, slots);
    }

    void answer(String word, Answer answer, int day, long millis) {
        Day today = data.history.computeIfAbsent(day, n -> new Day());
        Memory m = data.learned.computeIfAbsent(word, w -> new Memory());
        data.selected.remove(word);
        today.shown++;
        today.millis += millis;
        if (m.reviewDays == 0 || m.lastDay != day) {
            if (m.reviewDays == 0) today.fresh++;
            switch (answer) {
                case KNOWN: today.known++; break;
                case FUZZY: today.fuzzy++; break;
                case FORGOT: today.forgot++; break;
            }
        }
        m.record(day, answer, dictionary.difficulty(word), today.shown);
    }
}
