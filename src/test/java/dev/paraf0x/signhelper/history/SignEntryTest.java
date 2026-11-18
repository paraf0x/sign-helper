package dev.paraf0x.signhelper.history;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class SignEntryTest {
    private static final List<String> L = List.of("a", "", "", "");

    @Test void convenienceConstructorIsOakNotHanging() {
        var e = new SignEntry(L);
        assertEquals("oak", e.wood());
        assertFalse(e.hanging());
    }
    @Test void equalityComparesLinesOnly() {
        var a = new SignEntry(L, "oak", false);
        var b = new SignEntry(L, "cherry", true);
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, new SignEntry(List.of("b", "", "", "")));
    }
}
