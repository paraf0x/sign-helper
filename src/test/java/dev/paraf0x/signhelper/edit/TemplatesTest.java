package dev.paraf0x.signhelper.edit;

import static org.junit.jupiter.api.Assertions.*;

import dev.paraf0x.signhelper.history.SignEntry;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TemplatesTest {
    SignEntry t = new SignEntry(List.of("&1{item} Shop", "&aB {kauf} : S {verkauf}", "{item}", ""));

    @Test void namesAreDistinctInOrder() { assertEquals(List.of("item", "kauf", "verkauf"), Templates.names(t)); }
    @Test void isTemplate() {
        assertTrue(Templates.isTemplate(t));
        assertFalse(Templates.isTemplate(new SignEntry(List.of("plain", "", "", ""))));
    }
    @Test void fillSameNameSameValue() {
        var f = Templates.fill(t, Map.of("item", "Iron", "kauf", "16"));
        assertEquals("&1Iron Shop", f.lines().get(0));
        assertEquals("&aB 16 : S ", f.lines().get(1));
        assertEquals("Iron", f.lines().get(2));
    }
    @Test void keepsWoodAndHanging() {
        var f = Templates.fill(new SignEntry(List.of("{a}"), "cherry", true), Map.of());
        assertEquals("cherry", f.wood());
        assertTrue(f.hanging());
        assertEquals("", f.lines().get(0));
    }
    @Test void valueWithDollarAndBackslashIsLiteral() {
        assertEquals("$1\\x", Templates.fill(new SignEntry(List.of("{a}")), Map.of("a", "$1\\x")).lines().get(0));
    }
}
