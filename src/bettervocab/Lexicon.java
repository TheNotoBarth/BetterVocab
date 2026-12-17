package bettervocab;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;
import java.util.zip.CRC32;

final class Lexicon {
    enum Book {
        CET4("四级"), CET6("六级"), KY("考研"), GK("高考"), ZK("中考"),
        IELTS("雅思"), TOEFL("托福"), GRE("GRE"), OXFORD("牛津"), MANUAL("只学已选");

        final String title;
        Book(String title) { this.title = title; }
    }

    static final class Entry {
        final String word, meaning;
        Entry(String word, String meaning) {
            this.word = word;
            this.meaning = meaning;
        }
    }

    private static final Pattern SPACE = Pattern.compile("(?U)\\s+");
    private final Map<Book, List<String>> books = new EnumMap<>(Book.class);
    private final Map<String, Integer> ranks = new HashMap<>();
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
                ranks.put(cols[0], Integer.valueOf(cols[1]));
                for (String tag : cols[2].split(" ")) {
                    books.get(Book.valueOf(tag.toUpperCase(Locale.ROOT))).add(cols[0]);
                }
            }
        }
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
                entries.put(word.toLowerCase(Locale.ROOT), new Entry(word, row.substring(tab + 1)));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        cache.put(id, entries);
        return entries;
    }

    Entry find(String input) {
        String key = key(input);
        return section(bucket(key)).get(key);
    }

    // Read each bucket once, then restore the original line order, including misses.
    Map<String, String> resolve(Collection<String> keys) {
        Map<Integer, List<String>> groups = new HashMap<>();
        Map<String, String> result = new LinkedHashMap<>();
        for (String key : keys) {
            result.put(key, null);
            groups.computeIfAbsent(bucket(key), i -> new ArrayList<>()).add(key);
        }
        for (Map.Entry<Integer, List<String>> group : groups.entrySet()) {
            Map<String, Entry> entries = section(group.getKey());
            for (String key : group.getValue()) {
                Entry entry = entries.get(key);
                if (entry != null) result.put(key, entry.word);
            }
        }
        return result;
    }
}
