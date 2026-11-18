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

/** 16 color swatches and 6 style buttons. A click inserts the code at the cursor. */
public final class FormatToolbar extends AbstractWidget {
    private static final int CELL_H = Layout.TOOLBAR_CELL_H;
    private static final int ROW_GAP = Layout.TOOLBAR_ROW_GAP;
    /** Display order of the styles; the letter is what the button shows. */
    private static final String STYLE_ORDER = "lonmkr";

    private record Cell(Rect rect, FormatCodes.Code code) {}

    private final Font font;
    private final SignActions actions;
    private final List<Cell> cells = new ArrayList<>();

    public FormatToolbar(Rect r, Font font, SignActions actions) {
        super(r.x(), r.y(), r.w(), r.h(), Component.literal("Formatting"));
        this.font = font;
        this.actions = actions;
        buildCells();
    }

    private void buildCells() {
        int perRow = Layout.toolbarCols(getWidth());
        List<FormatCodes.Code> colors = FormatCodes.COLORS;
        for (int i = 0; i < colors.size(); i++) {
            int row = i / perRow, col = i % perRow;
            int x0 = getX() + col * getWidth() / perRow, x1 = getX() + (col + 1) * getWidth() / perRow;
            cells.add(new Cell(new Rect(x0, getY() + row * (CELL_H + ROW_GAP), x1 - x0 - 1, CELL_H), colors.get(i)));
        }
        int styleRow = (colors.size() + perRow - 1) / perRow;
        int n = STYLE_ORDER.length();
        for (int i = 0; i < n; i++) {
            char key = STYLE_ORDER.charAt(i);
            FormatCodes.Code code = FormatCodes.STYLES.stream().filter(c -> c.key() == key).findFirst().orElseThrow();
            int x0 = getX() + i * getWidth() / n, x1 = getX() + (i + 1) * getWidth() / n;
            cells.add(new Cell(new Rect(x0, getY() + styleRow * (CELL_H + ROW_GAP), x1 - x0 - 1, CELL_H), code));
        }
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        Cell hovered = null;
        for (Cell c : cells) {
            Rect r = c.rect();
            boolean hover = r.contains(mx, my);
            if (hover) hovered = c;
            if (c.code().rgb() >= 0) {
                g.fill(r.x(), r.y(), r.right(), r.bottom(), 0xFF000000 | c.code().rgb());
            } else {
                g.fill(r.x(), r.y(), r.right(), r.bottom(), hover ? Theme.ROW_HOVER : Theme.ROW);
                Component label = Component.literal(styleLetter(c.code().key())).withStyle(styleFor(c.code().key()));
                g.text(font, label, r.x() + (r.w() - font.width(label)) / 2, r.y() + (r.h() - font.lineHeight) / 2 + 1,
                    Theme.TEXT);
            }
            g.outline(r.x(), r.y(), r.w(), r.h(), hover ? Theme.TEXT : 0xFF202020);
        }
        if (hovered != null) {
            g.setTooltipForNextFrame(font, Component.literal("&" + hovered.code().key() + "  " + hovered.code().label()),
                mx, my);
        }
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
            if (c.rect().contains(event.x(), event.y())) {
                actions.insertCode(c.code().key());
                playButtonClickSound(Minecraft.getInstance().getSoundManager());
                return;
            }
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out) {
        defaultButtonNarrationText(out);
    }
}
