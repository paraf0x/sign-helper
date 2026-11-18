package dev.paraf0x.signhelper.ui;

import java.util.ArrayList;
import java.util.List;

/**
 * Places the panels around the sign editor. Pure geometry, no Minecraft types.
 * Order when space runs out: lists shrink to MIN_LIST, then the preview moves below the editor,
 * then it is hidden (width 0). The lists never hide.
 */
public final class Layout {
    public static final int GAP = 4;
    public static final int EDGE = 2;
    public static final int MIN_LIST = 90;
    public static final int LIST_W = 160;
    public static final int BUTTON_H = 16;
    /** From this width on the toolbar draws all 16 swatches in one row. */
    public static final int TOOLBAR_WIDE_MIN = 192;
    public static final int TOOLBAR_WIDE_MAX = 256;
    public static final int TOOLBAR_CELL_H = 14;
    public static final int TOOLBAR_ROW_GAP = 2;
    public static final int MIN_CELL_W = 12;
    /** B I U S K R, remove style, paste, emoji. */
    public static final int TOOLBAR_BUTTONS = 9;
    /** Width bar right of an editor line: gap to the editor, width, height. */
    public static final int BAR_GAP = 3;
    public static final int BAR_W = 12;
    public static final int BAR_H = 2;
    private static final int MIN_LIST_H = 50;
    /** Narrowest shared list column when the screen is too small for MIN_LIST. */
    private static final int MIN_COLUMN = 40;

    private Layout() {}

    /** {@code backdrop} is the dark panel behind both stacks: full screen height, never over the editor or the title. */
    public record Result(Rect saved, Rect preview, Rect recent, Rect toolbar, Rect copyButton, Rect backdrop) {}

    public static Result compute(int screenW, int screenH, Rect editor, List<Rect> reserved) {
        return compute(screenW, screenH, editor, reserved, new Rect(0, 0, 0, 0));
    }

    /**
     * {@code title} is the vanilla title text above the sign; nothing may cover it.
     * Left of the editor: Recent at the far left edge, Saved (with the save button on top) next to the editor.
     * Right of the editor: the preview, as large as fits. Toolbar under the editor.
     * Narrow screens: both lists shrink to MIN_LIST, then share one column (Saved above Recent), the preview
     * shrinks, and it is hidden last.
     */
    public static Result compute(int screenW, int screenH, Rect editor, List<Rect> reserved, Rect title) {
        int bottomLimit = screenH - EDGE;
        boolean hasTitle = !title.isEmpty();

        // Only widgets level with the sign narrow the sides. Others (a bar below the sign) cut the columns
        // vertically through clipVertical, so they do not hide the preview.
        int leftLimit = EDGE, rightLimit = screenW - EDGE;
        for (Rect r : reserved) {
            if (r.bottom() <= editor.y() || r.y() >= editor.bottom()) continue;
            if (r.right() <= editor.x()) leftLimit = Math.max(leftLimit, r.right() + GAP);
            else if (r.x() >= editor.right()) rightLimit = Math.min(rightLimit, r.x() - GAP);
        }

        List<Rect> obstacles = new ArrayList<>(reserved);
        if (hasTitle) obstacles.add(title);

        // Left zone: ends before the editor and before the title text.
        int leftEnd = (hasTitle ? Math.min(editor.x(), title.x()) : editor.x()) - GAP;
        int avail = leftEnd - leftLimit;
        boolean twoColumns = avail >= 2 * MIN_LIST + GAP;
        int listW = twoColumns ? Math.clamp((avail - GAP) / 2, MIN_LIST, LIST_W) : Math.clamp(avail, MIN_COLUMN, LIST_W);
        int savedX = Math.max(0, leftEnd - listW);
        int recentX = twoColumns ? leftLimit : savedX;

        Rect savedColumn = clipVertical(new Rect(savedX, EDGE, listW, screenH - 2 * EDGE), reserved);
        Rect copy = new Rect(savedColumn.x(), savedColumn.y(), savedColumn.w(), Math.min(BUTTON_H, savedColumn.h()));
        int belowCopy = copy.bottom() + GAP;
        Rect saved, recent;
        if (twoColumns) {
            saved = new Rect(savedColumn.x(), belowCopy, savedColumn.w(), Math.max(0, savedColumn.bottom() - belowCopy));
            recent = clipVertical(new Rect(recentX, EDGE, listW, screenH - 2 * EDGE), reserved);
        } else {
            int rest = Math.max(0, savedColumn.bottom() - belowCopy - GAP);
            int savedH = rest * 55 / 100;
            saved = new Rect(savedColumn.x(), belowCopy, savedColumn.w(), savedH);
            recent = new Rect(savedColumn.x(), saved.bottom() + GAP, savedColumn.w(), rest - savedH);
        }

        int rx0 = editor.right() + BAR_GAP + BAR_W + GAP;

        // Toolbar: under the editor, else between the editor and the preview (the preview shifts right), else
        // above the title, above the editor, last resort clamped on screen. The preview never moves down.
        List<Rect> taken = new ArrayList<>(obstacles);
        taken.add(editor);
        int tw = editor.w();
        int th = toolbarHeight(tw);
        Rect below = new Rect(editor.x(), editor.bottom() + GAP, tw, th);
        int rw = Math.min(tw, rightLimit - rx0);
        Rect beside = new Rect(rx0, editor.y(), rw, toolbarHeight(Math.max(rw, 1)));
        Rect aboveTitle = hasTitle ? new Rect(editor.x(), title.y() - GAP - th, tw, th) : null;
        Rect aboveEditor = new Rect(editor.x(), editor.y() - GAP - th, tw, th);
        Rect toolbar;
        if (fits(below, screenW, bottomLimit, taken)) toolbar = below;
        else if (rw >= 4 * MIN_CELL_W && fits(beside, screenW, bottomLimit, taken)) toolbar = beside;
        else if (aboveTitle != null && fits(aboveTitle, screenW, bottomLimit, taken)) toolbar = aboveTitle;
        else if (fits(aboveEditor, screenW, bottomLimit, taken)) toolbar = aboveEditor;
        else toolbar = new Rect(aboveEditor.x(), Math.clamp(aboveEditor.y(), 0, Math.max(0, bottomLimit - th)), tw, th);

        // Preview right of the editor (right of the toolbar when that sits beside), same aspect, up to 3x the
        // editor size, the largest that fits.
        int px = toolbar == beside ? toolbar.right() + GAP : rx0;
        Rect preview = new Rect(Math.min(px, screenW), editor.y(), 0, 0);
        int maxW = Math.min(rightLimit - px, editor.w() * 3);
        int minW = Math.max(24, editor.w() / 2);
        for (int pw = maxW; pw >= minW; pw--) {
            Rect cand = new Rect(px, editor.y(), pw, Math.round(pw * (float) editor.h() / editor.w()));
            if (fits(cand, screenW, bottomLimit, taken)) {
                preview = cand;
                break;
            }
        }

        // Backdrop: full screen height from the screen edge to just before the editor. Widgets in that strip
        // (Done, other mods) draw above it, so it is never cut.
        int bx0 = Math.max(0, Math.min(recent.x(), saved.x()) - EDGE);
        int bx1 = leftEnd + EDGE;
        Rect backdrop = new Rect(bx0, 0, Math.max(0, bx1 - bx0), screenH);

        return new Result(saved, preview, recent, toolbar, copy, backdrop);
    }

    /** Swatch columns of the toolbar for a given width. Shared with FormatToolbar. */
    public static int toolbarCols(int w) {
        if (w >= TOOLBAR_WIDE_MIN) return 16;
        return Math.clamp(w / 11, 4, 8);
    }

    /** Button columns: as few rows as the width allows, filled evenly (94 px gives 5 + 4). */
    public static int toolbarButtonCols(int w) {
        int max = Math.clamp(w / 14, 3, TOOLBAR_BUTTONS);
        int rows = (TOOLBAR_BUTTONS + max - 1) / max;
        return (TOOLBAR_BUTTONS + rows - 1) / rows;
    }

    /** One swatch block in rows of toolbarCols(w), then the button rows. */
    public static int toolbarHeight(int w) {
        int swatchRows = (16 + toolbarCols(w) - 1) / toolbarCols(w);
        int buttonRows = (TOOLBAR_BUTTONS + toolbarButtonCols(w) - 1) / toolbarButtonCols(w);
        int rows = swatchRows + buttonRows;
        return rows * TOOLBAR_CELL_H + (rows - 1) * TOOLBAR_ROW_GAP;
    }

    private static boolean fits(Rect p, int screenW, int bottomLimit, List<Rect> obstacles) {
        if (p.x() < 0 || p.right() > screenW || p.bottom() > bottomLimit) return false;
        for (Rect o : obstacles) if (p.overlaps(o)) return false;
        return true;
    }

    /** Cuts a column above or below any obstacle that crosses it. */
    private static Rect clipVertical(Rect col, List<Rect> obstacles) {
        int top = col.y(), bottom = col.bottom();
        for (Rect o : obstacles) {
            if (!new Rect(col.x(), top, col.w(), bottom - top).overlaps(o)) continue;
            if (o.y() - GAP - top >= MIN_LIST_H) bottom = Math.min(bottom, o.y() - GAP);
            else top = Math.max(top, o.bottom() + GAP);
        }
        return new Rect(col.x(), top, col.w(), Math.max(0, bottom - top));
    }
}
