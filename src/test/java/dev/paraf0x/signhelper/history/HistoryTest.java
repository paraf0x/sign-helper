package dev.paraf0x.signhelper.history;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class HistoryTest {
    private final History h = new History();
    private final SignEntry a = e("A");
    private final SignEntry b = e("B");

    private static SignEntry e(String first) { return new SignEntry(List.of(first, "", "", "")); }

    @Test void recentKeepsTen() {
        SignEntry last = null;
        for (int i = 1; i <= 12; i++) { last = e("n" + i); h.recordFinished(last); }
        assertEquals(10, h.recent().size());
        assertEquals(last, h.recent().get(0));
    }
    @Test void duplicateMovesToTop() {
        h.recordFinished(a); h.recordFinished(b); h.recordFinished(a);
        assertEquals(List.of(a, b), h.recent());
    }
    @Test void blankIsNotRecorded() {
        h.recordFinished(new SignEntry(List.of("", " ", "", "")));
        assertTrue(h.recent().isEmpty());
    }
    @Test void savedSurvivesRecentOverflow() {
        h.save(a);
        for (int i = 0; i < 11; i++) h.recordFinished(e("x" + i));
        assertTrue(h.isSaved(a));
        assertEquals(List.of(a), h.saved());
    }
    @Test void reRecordTakesNewerWood() {
        h.recordFinished(new SignEntry(List.of("A", "", "", ""), "oak", false));
        h.recordFinished(e("B"));
        h.recordFinished(new SignEntry(List.of("A", "", "", ""), "cherry", true));
        assertEquals(2, h.recent().size());
        assertEquals("cherry", h.recent().get(0).wood());
        assertTrue(h.recent().get(0).hanging());
        assertEquals("A", h.recent().get(0).lines().get(0));
    }
    @Test void saveTwiceDifferentWoodStoresOnce() {
        h.save(new SignEntry(List.of("A", "", "", ""), "oak", false));
        h.save(new SignEntry(List.of("A", "", "", ""), "birch", true));
        assertEquals(1, h.saved().size());
        assertEquals("oak", h.saved().get(0).wood());
        assertTrue(h.isSaved(new SignEntry(List.of("A", "", "", ""), "warped", false)));
    }
    @Test void saveTwiceStoresOnce() { h.save(a); h.save(a); assertEquals(1, h.saved().size()); }
    @Test void unsaveRemoves() { h.save(a); h.unsave(a); assertFalse(h.isSaved(a)); }
    @Test void searchUsesStrippedTextIgnoringCase() {
        h.save(new SignEntry(List.of("&1&lDiamond Shop", "", "", "")));
        assertEquals(1, h.searchSaved("diamond").size());
        assertEquals(0, h.searchSaved("&1").size());
        assertEquals(1, h.searchSaved("").size());
    }
    @Test void nameStripsCodes() {
        assertEquals("Diamond Shop", new SignEntry(List.of("", "&1Diamond Shop", "", "")).name());
    }
    @Test void nameOfBlankIsEmptyMarker() { assertEquals("(empty)", new SignEntry(List.of()).name()); }
    @Test void padsToFourAndRejectsFive() {
        assertEquals(4, new SignEntry(List.of("x")).lines().size());
        assertThrows(IllegalArgumentException.class, () -> new SignEntry(List.of("1", "2", "3", "4", "5")));
    }
    @Test void listenerFiresOnChange() {
        int[] n = {0};
        h.addChangeListener(() -> n[0]++);
        h.recordFinished(a); h.save(a); h.unsave(a);
        assertEquals(3, n[0]);
    }
}
