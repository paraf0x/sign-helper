package dev.paraf0x.signhelper.edit;

import static org.junit.jupiter.api.Assertions.*;

import dev.paraf0x.signhelper.history.SignEntry;
import dev.paraf0x.signhelper.edit.LineEdit.EditResult;
import java.util.List;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

class LineEditTest {
    Predicate<String> any = s -> true, max5 = s -> s.length() <= 5;

    @Test void insertAtCursor() { assertEquals(new EditResult("ab&lc", 4, 4), LineEdit.insertCode("abc", 2, 2, 'l', any).get()); }
    @Test void wrapSelection() { assertEquals(new EditResult("a&cbc&r", 7, 7), LineEdit.insertCode("abc", 1, 3, 'c', any).get()); }
    @Test void reversedSelection() { assertEquals("a&cbc&r", LineEdit.insertCode("abc", 3, 1, 'c', any).get().text()); }
    @Test void resetWithSelectionDoesNotWrap() { assertEquals("a&rbc", LineEdit.insertCode("abc", 1, 3, 'r', any).get().text()); }
    @Test void tooWideInsertRejected() { assertTrue(LineEdit.insertCode("abcd", 4, 4, 'l', max5).isEmpty()); }
    @Test void tooWideLineRejected() { assertTrue(LineEdit.replaceLine("abcdef", max5).isEmpty()); }
    @Test void replaceAllRejectsIfOneLineTooWide() { assertTrue(LineEdit.replaceAll(new SignEntry(List.of("ok", "toolong", "", "")), max5).isEmpty()); }

    @Test void stripCursorInsideCodeMapsToCodeStart() { assertEquals(0, LineEdit.stripCodes("&cab", 1, 1).cursor()); }
    @Test void stripWholeLine() { assertEquals("Diamond Shop", LineEdit.stripCodes("&1&lDiamond Shop", 0, 0).text()); }
    @Test void stripKeepsUnknownCodeAndLoneAmp() { assertEquals("&zA&", LineEdit.stripCodes("&zA&", 0, 0).text()); }
    @Test void stripSelectionWidensHalfCode() { assertEquals("&1Dia mond", LineEdit.stripCodes("&1Dia&c mond", 5, 6).text()); }
    @Test void stripSelectionWidensOtherHalf() { assertEquals("&1Dia mond", LineEdit.stripCodes("&1Dia&c mond", 6, 7).text()); }
    @Test void stripSelectionLeavesOutside() { assertEquals("&1ab&c", LineEdit.stripCodes("&1a&lb&c", 2, 6).text()); }
    @Test void widthRatioDivides() { assertEquals(0.5, LineEdit.widthRatio(45, 90), 1e-9); assertEquals(0.0, LineEdit.widthRatio(5, 0), 1e-9); }
    @Test void barColors() {
        assertEquals(0xFF6BD68A, LineEdit.barColor(0.79));
        assertEquals(0xFFF5B83D, LineEdit.barColor(0.80));
        assertEquals(0xFFF5B83D, LineEdit.barColor(0.94));
        assertEquals(0xFFFF6B6B, LineEdit.barColor(0.95));
        assertEquals(0xFFFF6B6B, LineEdit.barColor(1.2));
    }

    @Test void insertTextAtCursor() { assertEquals(new EditResult("ab\u2605c", 3, 3), LineEdit.insertText("abc", 2, 2, "\u2605", any).get()); }
    @Test void insertTextReplacesSelection() { assertEquals(new EditResult("a\u2605", 2, 2), LineEdit.insertText("abc", 3, 1, "\u2605", any).get()); }
    @Test void insertTextRejectedWhenTooWide() { assertTrue(LineEdit.insertText("abcde", 5, 5, "x", max5).isEmpty()); }
}
