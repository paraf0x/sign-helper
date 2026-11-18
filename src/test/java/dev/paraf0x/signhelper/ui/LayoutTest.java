package dev.paraf0x.signhelper.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LayoutTest {
    // GUI-scaled sizes: 1280x720 at scale 2 = 640x360, scale 3 = 427x240, scale 4 = 320x180
    private static boolean inside(Rect p, int w, int h) {
        return p.x() >= 0 && p.y() >= 0 && p.right() <= w && p.bottom() <= h;
    }

    private static List<Rect> panels(Layout.Result r) {
        return List.of(r.saved(), r.preview(), r.recent(), r.toolbar());
    }

    private static void assertNoMutualOverlap(Layout.Result r) {
        List<Rect> all = List.of(r.saved(), r.preview(), r.recent(), r.toolbar(), r.copyButton());
        for (int i = 0; i < all.size(); i++)
            for (int j = i + 1; j < all.size(); j++)
                assertFalse(all.get(i).overlaps(all.get(j)), all.get(i) + " overlaps " + all.get(j));
    }

    @ParameterizedTest
    @CsvSource({"640,360", "427,240", "320,180"})
    void panelsStayOnScreenAndOffEditor(int w, int h) {
        Rect editor = new Rect(w / 2 - 60, 40, 120, 70);
        var r = Layout.compute(w, h, editor, List.of());
        for (Rect p : panels(r)) {
            assertTrue(inside(p, w, h), p + " outside " + w + "x" + h);
            assertFalse(p.overlaps(editor), p + " overlaps editor");
        }
        assertTrue(inside(r.copyButton(), w, h));
        assertFalse(r.copyButton().overlaps(editor));
        assertNoMutualOverlap(r);
    }

    @Test
    void avoidsReservedRects() {
        Rect bsw = new Rect(500, 40, 120, 200);
        var r = Layout.compute(640, 360, new Rect(260, 40, 120, 70), List.of(bsw));
        for (Rect p : panels(r)) assertFalse(p.overlaps(bsw), p + " overlaps reserved");
        assertFalse(r.copyButton().overlaps(bsw));
        assertNoMutualOverlap(r);
    }

    @Test
    void narrowScreenDropsPreviewBeforeLists() {
        var r = Layout.compute(320, 180, new Rect(100, 30, 120, 70), List.of());
        assertTrue(r.saved().w() > 0 && r.recent().w() > 0);
        assertTrue(r.saved().w() >= 90 && r.recent().w() >= 90);
    }

    @Test
    void recentFarLeftSavedBesideEditorPreviewRight() {
        Rect editor = new Rect(273, 66, 94, 101);
        var r = Layout.compute(640, 360, editor, List.of(), new Rect(270, 40, 100, 9));
        assertTrue(r.recent().x() == Layout.EDGE, "recent at the far left edge: " + r.recent());
        assertTrue(r.saved().x() > r.recent().x() && r.saved().right() <= editor.x() - Layout.GAP);
        assertTrue(r.recent().right() <= r.saved().x());
        assertTrue(r.preview().x() >= editor.right() + Layout.GAP);
        assertTrue(r.preview().w() > editor.w(), "preview larger than the editor: " + r.preview());
        assertTrue(r.copyButton().x() == r.saved().x() && r.copyButton().bottom() <= r.saved().y(),
            "save button on top of saved");
        assertNoMutualOverlap(r);
    }

    @Test
    void narrowScreenSharesOneColumnThenKeepsPreview() {
        Rect editor = new Rect(133, 66, 94, 101);
        var r = Layout.compute(427, 240, editor, List.of(), new Rect(130, 40, 100, 9));
        assertTrue(r.saved().x() == r.recent().x() && r.saved().bottom() <= r.recent().y(), "stacked");
        assertTrue(r.preview().w() > 0, "preview hidden before the lists were merged: " + r.preview());
        assertNoMutualOverlap(r);
    }

    @Test
    void listsAvoidBottomReservedRect() {
        Rect done = new Rect(220, 234, 200, 20);
        var r = Layout.compute(640, 360, new Rect(260, 40, 120, 70), List.of(done));
        for (Rect p : panels(r)) assertFalse(p.overlaps(done), p + " overlaps done");
    }

    // Real 26.3 editors: standing board 94x101 at y66, hanging board 72x72 at y76, Done 200x20 at h/4+144.
    @ParameterizedTest
    @CsvSource({"427,240,standing", "320,180,standing", "427,240,hanging", "320,180,hanging",
        "640,360,standing", "640,360,hanging"})
    void realEditorKeepsToolbarOffDoneAndOnScreen(int w, int h, String kind) {
        Rect editor = kind.equals("standing")
            ? new Rect(w / 2 - 47, 66, 94, 101) : new Rect(w / 2 - 36, 76, 72, 72);
        Rect done = new Rect(w / 2 - 100, h / 4 + 144, 200, 20);
        Rect title = new Rect(w / 2 - 50, 40, 100, 9);
        var r = Layout.compute(w, h, editor, List.of(done), title);
        for (Rect p : panels(r)) {
            assertTrue(inside(p, w, h), p + " outside " + w + "x" + h);
            assertFalse(p.overlaps(editor), p + " overlaps editor");
            assertFalse(p.overlaps(done), p + " overlaps done");
            assertFalse(p.overlaps(title), p + " overlaps title");
        }
        assertFalse(r.copyButton().overlaps(title));
        assertTrue(inside(r.copyButton(), w, h));
        assertTrue(r.toolbar().h() > 0 && r.toolbar().w() > 0);
        assertNoMutualOverlap(r);
    }

    @Test
    void toolbarAvoidsReservedUnderEditorWithPreviewRight() {
        Rect editor = new Rect(260, 40, 120, 70);
        Rect bsw = new Rect(250, 112, 140, 30);
        var r = Layout.compute(640, 360, editor, List.of(bsw));
        assertFalse(r.toolbar().overlaps(bsw));
        assertFalse(r.toolbar().overlaps(editor));
    }

    @ParameterizedTest
    @CsvSource({"640,360", "427,240"})
    void barBelowTheSignDoesNotHideThePreview(int w, int h) {
        // Big Sign Writer: one row of buttons and a font box under the sign, approx x203-437, y210-230 at 640x360.
        Rect editor = new Rect(w / 2 - 47, 66, 94, 47);
        Rect bar = new Rect(w / 2 - 117, h == 360 ? 210 : 140, 234, 20);
        var r = Layout.compute(w, h, editor, List.of(bar));
        if (w == 640) assertTrue(r.preview().w() > 0, "preview hidden");
        for (Rect p : panels(r)) {
            assertTrue(inside(p, w, h), p + " outside");
            assertFalse(p.overlaps(editor), p + " overlaps editor");
            assertFalse(p.overlaps(bar), p + " overlaps bar");
        }
        assertFalse(r.copyButton().overlaps(bar));
        assertNoMutualOverlap(r);
    }

    @Test
    void listsGrowWhenThereIsRoom() {
        var r = Layout.compute(1000, 400, new Rect(453, 66, 94, 101), List.of());
        assertTrue(r.saved().w() == 160 && r.recent().w() == 160, r.saved().w() + "/" + r.recent().w());
    }

    @Test
    void hangingEditorWithBswBarKeepsPreviewBesideTheEditor() {
        Rect editor = new Rect(284, 76, 72, 72);
        Rect bar = new Rect(203, 210, 234, 20);
        Rect done = new Rect(220, 234, 200, 20);
        Rect title = new Rect(256, 40, 128, 9);
        var r = Layout.compute(640, 360, editor, List.of(bar, done), title);
        assertTrue(r.preview().y() <= editor.y() + editor.h() / 2, "preview pushed down: " + r.preview());
        assertTrue(r.preview().w() >= editor.w(), "preview too small: " + r.preview());
        for (Rect p : panels(r)) {
            assertFalse(p.overlaps(bar) || p.overlaps(done) || p.overlaps(editor) || p.overlaps(title), p.toString());
        }
        assertNoMutualOverlap(r);
    }

    @Test
    void widthBarsKeepTheirStripRightOfTheEditorFree() {
        Rect editor = new Rect(273, 66, 94, 101);
        var r = Layout.compute(640, 360, editor, List.of(), new Rect(270, 40, 100, 9));
        assertTrue(r.preview().x() >= editor.right() + Layout.BAR_GAP + Layout.BAR_W, "preview: " + r.preview());
    }

    @ParameterizedTest
    @CsvSource({"640,360", "427,240", "320,180"})
    void backdropCoversBothListsAndStaysOffTheEditor(int w, int h) {
        Rect editor = new Rect(w / 2 - 47, 66, 94, 101);
        Rect title = new Rect(w / 2 - 50, 40, 100, 9);
        var r = Layout.compute(w, h, editor, List.of(), title);
        Rect b = r.backdrop();
        assertFalse(b.overlaps(editor), b + " overlaps editor");
        assertFalse(b.overlaps(title), b + " overlaps title");
        for (Rect p : List.of(r.saved(), r.recent(), r.copyButton())) {
            assertTrue(p.x() >= b.x() && p.right() <= b.right() && p.y() >= b.y() && p.bottom() <= b.bottom(),
                p + " outside backdrop " + b);
        }
    }

    @ParameterizedTest
    @CsvSource({"640,360", "427,240", "320,180"})
    void backdropRunsFullHeightEvenWithWidgetsInTheStrip(int w, int h) {
        Rect editor = new Rect(w / 2 - 47, 66, 94, 101);
        Rect done = new Rect(w / 2 - 100, h * 13 / 20, 200, 20);
        Rect bsw = new Rect(60, 200, 80, 20);
        var r = Layout.compute(w, h, editor, List.of(done, bsw), new Rect(w / 2 - 50, 40, 100, 9));
        assertEquals(0, r.backdrop().y());
        assertEquals(h, r.backdrop().bottom());
        assertFalse(r.backdrop().overlaps(editor));
    }

    @Test
    void toolbarFitsNineButtonsAndSixteenSwatchesAtEditorWidth() {
        assertTrue(Layout.toolbarCols(94) * ((16 + Layout.toolbarCols(94) - 1) / Layout.toolbarCols(94)) >= 16);
        assertTrue(Layout.toolbarButtonCols(94) * 2 >= Layout.TOOLBAR_BUTTONS && Layout.toolbarButtonCols(94) <= 5);
        assertTrue(Layout.toolbarButtonCols(200) == 9);
        assertTrue(Layout.toolbarHeight(94) > Layout.toolbarHeight(200));
    }
}
