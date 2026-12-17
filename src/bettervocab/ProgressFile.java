package bettervocab;

import com.google.gson.Gson;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import static java.nio.file.StandardCopyOption.*;

final class ProgressFile {
    private final Path path;
    private final Gson gson = new Gson();

    ProgressFile(Path path) { this.path = path; }

    Study.Data load() throws IOException {
        if (Files.notExists(path)) return new Study.Data();
        try (Reader in = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            Study.Data data = gson.fromJson(in, Study.Data.class);
            if (data == null) throw new IOException("学习记录为空 " + path);
            return data;
        }
    }

    void save(Study.Data data) throws IOException {
        Path tmp = path.resolveSibling(path.getFileName() + ".tmp");
        try (Writer out = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
            gson.toJson(data, out);
        }
        Files.move(tmp, path, REPLACE_EXISTING, ATOMIC_MOVE);
    }
}
