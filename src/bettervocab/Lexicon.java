package bettervocab;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;
import java.util.zip.CRC32;

final class Lexicon {
    enum Book {
        CET4("四级"), CET6("六级"), KY("考研"), GK("高考"), ZK("中考"),
        IELTS("雅思"), TOEFL("托福"), GRE("GRE"), OXFORD("牛津"), MANUAL("只学已选"),
        N5("日语 N5", true), N4("日语 N4", true), N3("日语 N3", true),
        N2("日语 N2", true), N1("日语 N1", true), JA_MANUAL("日语自选", true);

        final String title;
        final boolean japanese;
        Book(String title) { this(title, false); }
        Book(String title, boolean japanese) {
            this.title = title;
            this.japanese = japanese;
        }

        boolean manual() { return this == MANUAL || this == JA_MANUAL; }
    }

    static final class Entry {
        final String word, spelling, reading, meaning;
        Entry(String spelling, String reading, String meaning) {
            this.spelling = spelling;
            this.reading = reading;
            // Different readings of the same spelling have separate review schedules.
            this.word = reading == null || reading.equals(spelling) ? spelling : spelling + "（" + reading + "）";
            this.meaning = meaning;
        }
    }

    private static final Pattern SPACE = Pattern.compile("(?U)\\s+");
    private final Map<Book, List<String>> books = new EnumMap<>(Book.class);
    private final Map<String, Integer> ranks = new HashMap<>();
    private final Map<String, Entry> japanese = new LinkedHashMap<>();
    // Only decode the needed sections of ECDICT in the game's limited Java heap.
    private final Map<Integer, Map<String, Entry>> cache =
        new LinkedHashMap<Integer, Map<String, Entry>>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Integer, Map<String, Lexicon.Entry>> eldest) {
                return size() > 8;
            }
        };

    Lexicon() throws IOException {
        for (Book b : Book.values()) books.put(b, new ArrayList<>());
        try (BufferedReader reader = resource("books")) {
            String row;
            while ((row = reader.readLine()) != null) {
                String[] cols = row.split("\t");
                index(cols[0], cols[1], cols[2]);
            }
        }
        try (BufferedReader reader = resource("japanese")) {
            String row;
            while ((row = reader.readLine()) != null) {
                String[] cols = row.split("\t");
                Entry entry = new Entry(cols[2], cols[3], cols[4]);
                japanese.put(entry.word, entry);
                index(entry.word, cols[1], cols[0]);
            }
        }
    }

    private void index(String word, String rank, String tags) {
        ranks.put(word, Integer.valueOf(rank));
        for (String tag : tags.split(" ")) books.get(Book.valueOf(tag.toUpperCase(Locale.ROOT))).add(word);
    }

    private static BufferedReader resource(String name) throws IOException {
        InputStream stream = Lexicon.class.getResourceAsStream("/bettervocab/" + name + ".tsv");
        if (stream == null) throw new FileNotFoundException(name + ".tsv");
        return new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
    }

    List<String> words(Book book) { return books.get(book); }

    int difficulty(String word) {
        int rank = ranks.getOrDefault(word, 999999);
        return rank <= 1500 ? 2 : rank <= 5000 ? 4 : rank <= 10000 ? 6 : 8;
    }

    static String key(String input) {
        return SPACE.matcher(input).replaceAll(" ").trim().toLowerCase(Locale.ROOT);
    }

    private static int bucket(String key) {
        CRC32 crc = new CRC32();
        crc.update(key.getBytes(StandardCharsets.UTF_8));
        return (int) crc.getValue() & 255;
    }

    private Map<String, Entry> section(int id) {
        Map<String, Entry> entries = cache.get(id);
        if (entries != null) return entries;
        entries = new HashMap<>();
        try (BufferedReader reader = resource(String.valueOf(id))) {
            String row;
            while ((row = reader.readLine()) != null) {
                int tab = row.indexOf('\t');
                String word = row.substring(0, tab);
                entries.put(word.toLowerCase(Locale.ROOT), new Entry(word, null, row.substring(tab + 1)));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        cache.put(id, entries);
        return entries;
    }

    Entry find(String input) {
        Entry entry = japanese.get(input);
        if (entry != null) return entry;
        String key = key(input);
        return section(bucket(key)).get(key);
    }

    Map<String, List<String>> resolve(Set<String> keys, Book book) {
        Map<String, List<String>> result = new LinkedHashMap<>();
        for (String key : keys) result.put(key, new ArrayList<>(1));
        if (book.japanese) {
            // A spelling or kana reading may match several words. Preview all of them.
            for (Entry entry : japanese.values()) {
                addMatch(result, entry.word, entry);
                if (!entry.spelling.equals(entry.reading)) {
                    addMatch(result, entry.spelling, entry);
                    addMatch(result, entry.reading, entry);
                }
            }
            return result;
        }
        // Read each ECDICT bucket once, preserving input order in the preview.
        Map<Integer, List<String>> groups = new HashMap<>();
        for (String key : keys) {
            groups.computeIfAbsent(bucket(key), i -> new ArrayList<>()).add(key);
        }
        for (Map.Entry<Integer, List<String>> group : groups.entrySet()) {
            Map<String, Entry> entries = section(group.getKey());
            for (String key : group.getValue()) {
                Entry entry = entries.get(key);
                if (entry != null) result.get(key).add(entry.word);
            }
        }
        return result;
    }

    private static void addMatch(Map<String, List<String>> result, String text, Entry entry) {
        List<String> matches = result.get(text.toLowerCase(Locale.ROOT));
        if (matches != null) matches.add(entry.word);
    }
}
