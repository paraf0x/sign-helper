package dev.paraf0x.signhelper.history;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/** JSON file: {"version":1,"recent":[[4 lines],...],"saved":[[4 lines],...]}. */
public final class Store {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private Store() {}

    public static History load(Path file) {
        var h = new History();
        if (!Files.exists(file)) return h;
        try {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            if (text.isBlank()) return h;
            JsonObject root = JsonParser.parseString(text).getAsJsonObject();
            // Oldest first, so recordFinished leaves the newest on top.
            List<SignEntry> recent = entries(root.get("recent"));
            for (int i = recent.size() - 1; i >= 0; i--) h.recordFinished(recent.get(i));
            for (SignEntry e : entries(root.get("saved"))) h.save(e);
            return h;
        } catch (RuntimeException | IOException ex) {
            moveAside(file);
            return new History();
        }
    }

    public static void write(Path file, History h) {
        var root = new JsonObject();
        root.addProperty("version", 1);
        root.add("recent", toJson(h.recent()));
        root.add("saved", toJson(h.saved()));
        try {
            Path dir = file.toAbsolutePath().getParent();
            Files.createDirectories(dir);
            Path tmp = Files.createTempFile(dir, "sign-helper", ".tmp");
            try {
                Files.writeString(tmp, GSON.toJson(root), StandardCharsets.UTF_8);
                try {
                    Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException atomicFailed) {
                    Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException | RuntimeException ex) {
                try {
                    Files.deleteIfExists(tmp);
                } catch (IOException suppressed) {
                    ex.addSuppressed(suppressed);
                }
                throw ex;
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private static JsonArray toJson(List<SignEntry> entries) {
        var arr = new JsonArray();
        for (SignEntry e : entries) {
            var lines = new JsonArray();
            e.lines().forEach(lines::add);
            arr.add(lines);
        }
        return arr;
    }

    private static List<SignEntry> entries(JsonElement el) {
        var out = new ArrayList<SignEntry>();
        if (el == null || el.isJsonNull()) return out;
        for (JsonElement row : el.getAsJsonArray()) {
            try {
                var arr = row.getAsJsonArray();
                if (arr.size() > SignEntry.LINES) continue;
                var lines = new ArrayList<String>();
                for (JsonElement l : arr) lines.add(l.isJsonNull() ? "" : l.getAsString());
                out.add(new SignEntry(lines));
            } catch (RuntimeException badRow) {
                // Skip this row, keep the rest of the file.
            }
        }
        return out;
    }

    private static void moveAside(Path file) {
        try {
            Path target = file.resolveSibling(file.getFileName() + ".broken-" + System.currentTimeMillis());
            for (int n = 1; Files.exists(target); n++) {
                target = file.resolveSibling(file.getFileName() + ".broken-" + System.currentTimeMillis() + "-" + n);
            }
            Files.move(file, target);
        } catch (IOException ignored) {
            // Nothing more to do; the next write replaces the broken file.
        }
    }
}
