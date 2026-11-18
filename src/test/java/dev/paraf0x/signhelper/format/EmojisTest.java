package dev.paraf0x.signhelper.format;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class EmojisTest {
    @Test void everyCandidateIsOneBmpCodePoint() {
        for (String c : Emojis.CANDIDATES) {
            assertEquals(1, c.codePointCount(0, c.length()), c);
            assertEquals(1, c.length(), c);
        }
    }
    @Test void noSectionSign() { assertFalse(Emojis.CANDIDATES.contains("\u00A7")); }
    @Test void noDuplicates() { assertEquals(Emojis.CANDIDATES.size(), new HashSet<>(Emojis.CANDIDATES).size()); }
    @Test void aboutSixty() { assertTrue(Emojis.CANDIDATES.size() >= 55 && Emojis.CANDIDATES.size() <= 75); }
    @Test void availableKeepsOrderAndFilters() {
        var all = Emojis.available(cp -> true);
        assertEquals(Emojis.CANDIDATES, all);
        var some = Emojis.available(cp -> cp != '★');
        assertFalse(some.contains("★"));
        assertEquals(all.size() - 1, some.size());
        List<String> expected = new java.util.ArrayList<>(all);
        expected.remove("★");
        assertEquals(expected, some);
    }
}
