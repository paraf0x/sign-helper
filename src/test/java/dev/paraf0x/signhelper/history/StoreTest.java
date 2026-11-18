package dev.paraf0x.signhelper.history;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StoreTest {
    @TempDir Path dir;

    @Test void roundTrip() {
        var f = dir.resolve("sign-helper.json");
        var h = new History();
        h.recordFinished(new SignEntry(List.of("&1Hi", "there", "", "")));
        h.save(new SignEntry(List.of("Shop", "", "", "x")));
        Store.write(f, h);
        assertEquals(h.saved(), Store.load(f).saved());
        assertEquals(h.recent(), Store.load(f).recent());
    }
    @Test void v1FileLoadsAsOak() throws IOException {
        var f = dir.resolve("sign-helper.json");
        Files.writeString(f, "{\"version\":1,\"recent\":[[\"r\",\"\",\"\",\"\"]],\"saved\":[[\"s\",\"\",\"\",\"\"]]}");
        var h = Store.load(f);
        assertEquals("oak", h.recent().get(0).wood());
        assertFalse(h.recent().get(0).hanging());
        assertEquals("oak", h.saved().get(0).wood());
        assertFalse(h.saved().get(0).hanging());
        assertTrue(brokenFiles().isEmpty());
    }
    @Test void writesVersion2() throws IOException {
        var f = dir.resolve("sign-helper.json");
        var h = new History();
        h.save(new SignEntry(List.of("a", "", "", ""), "birch", true));
        Store.write(f, h);
        var root = com.google.gson.JsonParser.parseString(Files.readString(f)).getAsJsonObject();
        assertEquals(2, root.get("version").getAsInt());
        var row = root.getAsJsonArray("saved").get(0).getAsJsonObject();
        assertEquals(4, row.getAsJsonArray("lines").size());
        assertEquals("birch", row.get("wood").getAsString());
        assertTrue(row.get("hanging").getAsBoolean());
    }
    @Test void roundTripKeepsWoodAndHanging() {
        var f = dir.resolve("sign-helper.json");
        var h = new History();
        h.recordFinished(new SignEntry(List.of("r", "", "", ""), "cherry", true));
        h.save(new SignEntry(List.of("s", "", "", ""), "crimson", false));
        Store.write(f, h);
        var back = Store.load(f);
        assertEquals("cherry", back.recent().get(0).wood());
        assertTrue(back.recent().get(0).hanging());
        assertEquals("crimson", back.saved().get(0).wood());
        assertFalse(back.saved().get(0).hanging());
    }
    @Test void missingFileGivesEmpty() { assertTrue(Store.load(dir.resolve("nope.json")).recent().isEmpty()); }
    @Test void brokenFileIsMovedAside() throws IOException {
        var f = dir.resolve("sign-helper.json");
        Files.writeString(f, "{not json");
        var h = Store.load(f);
        assertTrue(h.saved().isEmpty());
        assertEquals(1, brokenFiles().size());
        assertFalse(Files.exists(f));
    }
    @Test void secondBrokenLoadKeepsFirstBackup() throws IOException, InterruptedException {
        var f = dir.resolve("sign-helper.json");
        Files.writeString(f, "{first");
        Store.load(f);
        Thread.sleep(5);
        Files.writeString(f, "{second");
        Store.load(f);
        var broken = brokenFiles();
        assertEquals(2, broken.size());
        var contents = new java.util.HashSet<String>();
        for (Path p : broken) contents.add(Files.readString(p));
        assertEquals(java.util.Set.of("{first", "{second"), contents);
    }
    @Test void badRowsAreSkippedAndGoodRowsKept() throws IOException {
        var f = dir.resolve("sign-helper.json");
        Files.writeString(f, "{\"version\":1,\"recent\":[],\"saved\":["
            + "[\"a\",\"b\",\"c\",\"d\",\"e\"],"
            + "[\"ok\",null,\"\",\"\"],"
            + "[\"fine\",\"\",\"\",\"\"]]}");
        var h = Store.load(f);
        assertEquals(List.of(new SignEntry(List.of("ok", "", "", "")), new SignEntry(List.of("fine", "", "", ""))),
            h.saved());
        assertTrue(brokenFiles().isEmpty());
        assertTrue(Files.exists(f));
    }
    @Test void failedWriteLeavesNoTempFile() throws IOException {
        var target = dir.resolve("sign-helper.json");
        Files.createDirectory(target);
        Files.writeString(target.resolve("keep"), "x"); // a non-empty directory cannot be replaced
        var h = new History();
        h.save(new SignEntry(List.of("a", "", "", "")));
        assertThrows(java.io.UncheckedIOException.class, () -> Store.write(target, h));
        try (var s = Files.list(dir)) {
            assertEquals(List.of("sign-helper.json"), s.map(p -> p.getFileName().toString()).toList());
        }
    }
    private List<Path> brokenFiles() throws IOException {
        try (var s = Files.list(dir)) {
            return s.filter(p -> p.getFileName().toString().startsWith("sign-helper.json.broken-")).toList();
        }
    }
    @Test void emptyFileGivesEmpty() throws IOException {
        var f = dir.resolve("sign-helper.json");
        Files.writeString(f, "");
        assertTrue(Store.load(f).saved().isEmpty());
    }
    @Test void writingOverV1CopiesItOnce() throws IOException {
        var f = dir.resolve("sign-helper.json");
        var v1 = "{\"version\":1,\"recent\":[[\"r\",\"\",\"\",\"\"]],\"saved\":[]}";
        Files.writeString(f, v1);
        Store.write(f, Store.load(f));
        var copy = dir.resolve("sign-helper.v1.json");
        assertEquals(v1, Files.readString(copy));
        assertEquals(2, com.google.gson.JsonParser.parseString(Files.readString(f)).getAsJsonObject().get("version").getAsInt());
        // A second write over v2 and a stale v1 copy leave the copy alone.
        Files.writeString(copy, "keep");
        Files.writeString(f, v1);
        Store.write(f, Store.load(f));
        assertEquals("keep", Files.readString(copy));
    }
    @Test void v2WritesCreateNoV1Copy() {
        var f = dir.resolve("sign-helper.json");
        Store.write(f, new History());
        Store.write(f, new History());
        assertFalse(Files.exists(dir.resolve("sign-helper.v1.json")));
    }
    @Test void nonStringWoodLoadsAsOakAndKeepsLines() throws IOException {
        var f = dir.resolve("sign-helper.json");
        Files.writeString(f, "{\"version\":2,\"recent\":[],\"saved\":[{\"lines\":[\"a\",\"b\",\"\",\"\"],\"wood\":{\"x\":1},\"hanging\":true},"
            + "{\"lines\":[\"c\",\"\",\"\",\"\"],\"wood\":[\"oak\"]}]}");
        var h = Store.load(f);
        assertEquals(2, h.saved().size());
        assertEquals("oak", h.saved().get(0).wood());
        assertEquals("a", h.saved().get(0).lines().get(0));
        assertTrue(h.saved().get(0).hanging());
        assertEquals("c", h.saved().get(1).lines().get(0));
    }
}
