package dev.paraf0x.signhelper.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TemplateDialogRowsTest {
    @Test void fewFieldsAllShow() { assertEquals(3, TemplateDialog.visibleRows(3, 240, 42)); }
    @Test void manyFieldsAreCappedToTheScreen() { assertEquals((240 - 4 - 42) / 20, TemplateDialog.visibleRows(40, 240, 42)); }
    @Test void tinyScreenKeepsOneRow() { assertEquals(1, TemplateDialog.visibleRows(5, 30, 42)); }
}
