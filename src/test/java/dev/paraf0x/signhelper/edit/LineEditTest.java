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
}
