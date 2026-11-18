package dev.paraf0x.signhelper.edit;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

class PasteTest {
    Predicate<String> any = s -> true, max5 = s -> s.length() <= 5;

    @Test void splitsWindowsLineEndingsAndDropsTrailingEmpty() { assertEquals(List.of("a", "b"), Paste.split("a\r\nb\r\n")); }
    @Test void tabBecomesSpace() { assertEquals(List.of("a b"), Paste.split("a\tb")); }
    @Test void keepsInnerEmptyLine() { assertEquals(List.of("a", "", "b"), Paste.split("a\n\nb")); }
    @Test void loneCarriageReturnIsLineBreak() { assertEquals(List.of("a", "b"), Paste.split("a\rb")); }
    @Test void negativeCursorLineClampsToZero() {
        assertEquals(List.of("1", "", "", ""), Paste.apply(List.of("", "", "", ""), -2, List.of("1"), any).get());
    }
    @Test void emptyClipboardGivesNoLines() { assertEquals(List.of(), Paste.split("")); }
    @Test void fillsFromCursorLineAndIgnoresOverflow() {
        assertEquals(List.of("x", "1", "2", "3"), Paste.apply(List.of("x", "", "", ""), 1, List.of("1", "2", "3", "4", "5"), any).get());
    }
    @Test void tooWideFilledLineRejects() { assertTrue(Paste.apply(List.of("", "", "", ""), 0, List.of("waytoolong"), max5).isEmpty()); }
    @Test void tooWideLineBeyondSignIsNotChecked() {
        assertTrue(Paste.apply(List.of("", "", "", ""), 3, List.of("ok", "waytoolong"), max5).isPresent());
    }
    @Test void filterDropsSectionSignAndControlChars() { assertEquals("acb", Paste.filter("a§cb\u0007")); }
    @Test void filterDropsDelAndKeepsPrintable() { assertEquals("a&1 é", Paste.filter("a\u007f&1 é\u0000")); }
    @Test void splitFiltersEveryLine() { assertEquals(List.of("ab", "c"), Paste.split("a§b\nc\u0001")); }
}
