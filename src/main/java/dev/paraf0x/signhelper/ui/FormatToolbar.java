package dev.paraf0x.signhelper.ui;

import dev.paraf0x.signhelper.format.FormatCodes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/**
 * One block of 16 color swatches, then small buttons: B I U S K R, remove style, paste, emoji.
 * A swatch or style button inserts its code at the cursor.
 */
public final class FormatToolbar extends AbstractWidget {
    private static final int CELL_H = Layout.TOOLBAR_CELL_H;
    private static final int ROW_GAP = Layout.TOOLBAR_ROW_GAP;
    /** Display order of the styles; the letter is what the button shows. */
    private static final String STYLE_ORDER = "lonmkr";

    private enum Kind { CODE, REMOVE_STYLE, PASTE, EMOJI }

    private record Cell(Rect rect, Kind kind, FormatCodes.Code code, String tip, Component label) {}

    private final Font font;
    private final SignActions actions;
    private final Runnable toggleEmoji;
    private final List<Cell> cells = new ArrayList<>();
    private Rect emojiRect = new Rect(0, 0, 0, 0);
    private Rect pasteRect = new Rect(0, 0, 0, 0);
    private Rect removeRect = new Rect(0, 0, 0, 0);

    public FormatToolbar(Rect r, Font font, SignActions actions, Runnable toggleEmoji) {
        super(r.x(), r.y(), r.w(), r.h(), Component.literal("Formatting"));
        this.font = font;
        this.actions = actions;
        this.toggleEmoji = toggleEmoji;
        buildCells();
    }

    /** Where the emoji button sits; the grid opens under it. */
    public Rect emojiRect() { return emojiRect; }

    public Rect pasteRect() { return pasteRect; }

    public Rect removeStyleRect() { return removeRect; }

    private void buildCells() {
        int perRow = Layout.toolbarCols(getWidth());
        List<FormatCodes.Code> colors = FormatCodes.COLORS;
        for (int i = 0; i < colors.size(); i++) {
            int row = i / perRow, col = i % perRow;
            int x0 = getX() + col * getWidth() / perRow, x1 = getX() + (col + 1) * getWidth() / perRow;
            FormatCodes.Code c = colors.get(i);
            cells.add(new Cell(new Rect(x0, getY() + row * (CELL_H + ROW_GAP), x1 - x0 - 1, CELL_H), Kind.CODE, c,
                "&" + c.key() + "  " + c.label(), null));
        }
        int firstButtonRow = (colors.size() + perRow - 1) / perRow;
        int bCols = Layout.toolbarButtonCols(getWidth());
        int n = Layout.TOOLBAR_BUTTONS;
        for (int i = 0; i < n; i++) {
            int row = firstButtonRow + i / bCols, col = i % bCols;
            int x0 = getX() + col * getWidth() / bCols, x1 = getX() + (col + 1) * getWidth() / bCols;
            Rect rect = new Rect(x0, getY() + row * (CELL_H + ROW_GAP), x1 - x0 - 1, CELL_H);
            if (i < STYLE_ORDER.length()) {
                char key = STYLE_ORDER.charAt(i);
                FormatCodes.Code code = FormatCodes.STYLES.stream().filter(c -> c.key() == key).findFirst().orElseThrow();
                cells.add(new Cell(rect, Kind.CODE, code, "&" + key + "  " + code.label(),
                    Component.literal(styleLetter(key)).withStyle(styleFor(key))));
            } else if (i == STYLE_ORDER.length()) {
                removeRect = rect;
                cells.add(new Cell(rect, Kind.REMOVE_STYLE, null, "Remove style (selection, or the whole sign)",
                    Component.literal(glyphOr("⌫", "Clr"))));
            } else if (i == STYLE_ORDER.length() + 1) {
                pasteRect = rect;
                cells.add(new Cell(rect, Kind.PASTE, null, "Paste lines from the clipboard",
                    Component.literal(glyphOr("⎘", "Pst"))));
            } else {
                emojiRect = rect;
                cells.add(new Cell(rect, Kind.EMOJI, null, "Emoji", Component.literal(glyphOr("☺", ":)"))));
            }
        }
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        Cell hovered = null;
        for (Cell c : cells) {
            Rect r = c.rect();
            boolean hover = r.contains(mx, my);
            if (hover) hovered = c;
            if (c.kind() == Kind.CODE && c.code().rgb() >= 0) {
                g.fill(r.x(), r.y(), r.right(), r.bottom(), 0xFF000000 | c.code().rgb());
                if (hover) g.outline(r.x(), r.y(), r.w(), r.h(), Theme.TEXT);
                continue;
            }
            g.fill(r.x(), r.y(), r.right(), r.bottom(), hover ? Theme.BUTTON_HOVER : Theme.BUTTON);
            Component label = c.label();
            g.text(font, label, r.x() + (r.w() - font.width(label)) / 2, r.y() + (r.h() - font.lineHeight) / 2 + 1,
                hover ? Theme.ACCENT : Theme.TEXT);
        }
        if (hovered != null) g.setTooltipForNextFrame(font, Component.literal(hovered.tip()), mx, my);
    }

    /** The symbol when the game font has it, else plain letters. */
    private String glyphOr(String symbol, String fallback) {
        return FontGlyphs.has(font, symbol.codePointAt(0)) ? symbol : fallback;
    }

    private static String styleLetter(char key) {
        return switch (key) {
            case 'l' -> "B";
            case 'o' -> "I";
            case 'n' -> "U";
            case 'm' -> "S";
            case 'k' -> "K";
            default -> "R";
        };
    }

    private static Style styleFor(char key) {
        return switch (key) {
            case 'l' -> Style.EMPTY.withBold(true);
            case 'o' -> Style.EMPTY.withItalic(true);
            case 'n' -> Style.EMPTY.withUnderlined(true);
            case 'm' -> Style.EMPTY.withStrikethrough(true);
            default -> Style.EMPTY;
        };
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        for (Cell c : cells) {
            if (!c.rect().contains(event.x(), event.y())) continue;
            switch (c.kind()) {
                case CODE -> actions.insertCode(c.code().key());
                case REMOVE_STYLE -> actions.removeStyle();
                case PASTE -> actions.paste();
                case EMOJI -> toggleEmoji.run();
            }
            playButtonClickSound(Minecraft.getInstance().getSoundManager());
            return;
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out) {
        defaultButtonNarrationText(out);
    }
}
