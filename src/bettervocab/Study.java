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
        int perTurn = 1;
        boolean byMonsters = true;
        boolean newFirst, newOnly, stopAtGoal;
        Set<String> selected = new LinkedHashSet<>();
        Map<String, Memory> learned = new LinkedHashMap<>();
        // Don't auto-pick a removed word again. Keep only its last date for today's count.
        Map<String, Integer> removed = new HashMap<>();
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
        // Keep the book shuffle independent of both the run and Java's shared shuffle stream.
        if (random) Collections.shuffle(pool, new Random(System.nanoTime()));
        int added = 0;
        for (String word : pool) {
            if (added >= count) break;
            if (isNew(word) && data.selected.add(word)) added++;
        }
        return added;
    }

    void toggle(String word) {
        if (!data.selected.remove(word)) data.selected.add(word);
    }

    void forget(String word) {
        Memory old = data.learned.remove(word);
        data.selected.remove(word);
        if (old != null) data.removed.put(word, old.lastDay);
    }

    void clear() {
        data.learned.clear();
        data.selected.clear();
        data.removed.clear();
        data.history.clear();
    }

    int completed(int day) {
        Day d = stats(day);
        return data.newOnly ? d.fresh : d.total();
    }

    private int remaining(int day) {
        return remaining(day, data.newOnly || data.target == 0 ? 0 : pendingReviews(day));
    }

    private int remaining(int day, int reviews) {
        if (data.target == 0) return Integer.MAX_VALUE;
        if (reviewOverflow(day, reviews)) return reviews;
        return Math.max(0, data.target - completed(day));
    }

    private boolean reviewOverflow(int day, int reviews) {
        Day done = stats(day);
        return !data.newOnly && reviews + done.total() - done.fresh > data.target;
    }

    private int pendingReviews(int day) {
        int count = 0;
        for (Map.Entry<String, Memory> entry : data.learned.entrySet()) {
            Memory m = entry.getValue();
            if (m.lastDay != day && (data.selected.contains(entry.getKey())
                    || !m.mastered && m.dueDay <= day)) count++;
        }
        return count;
    }

    boolean finished(int day) {
        return data.stopAtGoal && remaining(day) == 0;
    }

    private boolean studiedToday(String word, Memory m, int day) {
        return m == null || m.reviewDays == 0 ? Objects.equals(data.removed.get(word), day) : m.lastDay == day;
    }

    int selectedNew(int day) {
        int count = 0;
        for (String word : data.selected) {
            if (!data.learned.containsKey(word) && !Objects.equals(data.removed.get(word), day)) count++;
        }
        return count;
    }

    List<String> turn(int day, int monsters) {
        if (!data.enabled) return Collections.emptyList();
        long count = Math.max(1, data.perTurn) * (data.byMonsters ? (long) monsters : 1L);
        if (count <= 0) return Collections.emptyList();
        return new Plan(day, (int) Math.min(Integer.MAX_VALUE, count), false).words;
    }

    // Reserve distinct words without consuming the queue. Only a submitted rating changes memory.
    private final class Plan {
        final List<String> words = new ArrayList<>();
        final int limit;
        int left;

        Plan(int day, int limit, boolean forecast) {
            this.limit = limit;
            int reviewsLeft = data.newOnly || data.target == 0 ? 0 : pendingReviews(day);
            left = forecast || data.stopAtGoal ? remaining(day, reviewsLeft) : Integer.MAX_VALUE;
            if (full()) return;
            List<String> reviews = new ArrayList<>(), retries = new ArrayList<>();
            int shown = stats(day).shown;
            for (String word : data.selected) {
                if (!forecast && studiedToday(word, data.learned.get(word), day)) {
                    words.add(word);
                    if (full()) return;
                }
            }
            data.learned.forEach((word, m) -> {
                if (m.mastered || data.selected.contains(word)) return;
                if (m.lastDay == day) {
                    if (!forecast && m.retryAt > 0) retries.add(word);
                } else if (m.dueDay <= day) reviews.add(word);
            });
            retries.sort(Comparator.comparingInt(w -> data.learned.get(w).retryAt));
            reviews.sort(Comparator.comparingDouble(w -> data.learned.get(w).recall(day)));
            int i = 0;
            while (!full() && i < retries.size() && data.learned.get(retries.get(i)).retryAt <= shown)
                words.add(retries.get(i++));
            // After the daily target, serve overdue reviews before extra book words.
            boolean freshFirst = data.newFirst && completed(day) < data.target && !reviewOverflow(day, reviewsLeft);
            if (freshFirst) addNew(day);
            for (String word : data.selected) {
                if (full()) return;
                Memory m = data.learned.get(word);
                if (m != null && m.lastDay != day) add(word, !data.newOnly);
            }
            for (String word : reviews) {
                if (full()) return;
                add(word, !data.newOnly);
            }
            if (!freshFirst) addNew(day);
            while (!full() && i < retries.size()) words.add(retries.get(i++));
        }

        private boolean full() { return words.size() >= limit || left <= 0; }

        private void add(String word, boolean counted) {
            words.add(word);
            if (counted) left--;
        }

        private void addNew(int day) {
            if (data.target == 0) return;
            for (String word : data.selected) {
                if (full()) return;
                if (!data.learned.containsKey(word) && !Objects.equals(data.removed.get(word), day)) add(word, true);
            }
            for (String word : dictionary.words(data.book)) {
                if (full()) return;
                if (isNew(word) && !data.removed.containsKey(word)) add(word, true);
            }
        }
    }

    int due(int day) {
        int count = 0;
        for (Memory m : data.learned.values()) {
            if (!m.mastered && m.dueDay == day) count++;
        }
        return count;
    }

    int newSlots(int day) {
        if (data.target == 0) return 0;
        int reviews = data.newOnly ? 0 : pendingReviews(day);
        if (reviewOverflow(day, reviews)) return 0;
        return Math.max(0, data.target - completed(day) - (data.newFirst ? 0 : reviews));
    }

    int pending(int day) {
        return new Plan(day, Integer.MAX_VALUE, true).words.size();
    }

    String previewAnswer(String word, Answer answer, int day) {
        Memory m = data.learned.get(word);
        if (m == null) m = new Memory();
        if (m.mastered) return "暂停复习";
        int days = m.previewDays(day, answer, dictionary.difficulty(word));
        if (answer.retryAfter > 0) {
            boolean counts = !studiedToday(word, m, day) && (!data.newOnly || m.reviewDays == 0);
            if (!data.stopAtGoal || remaining(day) > (counts ? 1 : 0))
                return "今日" + Memory.progressPercent(days) + "%";
        }
        return days + "天后复习";
    }

    void answer(String word, Answer answer, int day, long millis) {
        Day today = data.history.computeIfAbsent(day, n -> new Day());
        Memory m = data.learned.computeIfAbsent(word, w -> new Memory());
        data.selected.remove(word);
        today.shown++;
        today.millis += millis;
        if (!studiedToday(word, m, day)) {
            if (m.reviewDays == 0) today.fresh++;
            switch (answer) {
                case KNOWN: today.known++; break;
                case FUZZY: today.fuzzy++; break;
                case FORGOT: today.forgot++; break;
            }
        }
        data.removed.remove(word);
        m.record(day, answer, dictionary.difficulty(word), today.shown);
    }
}
