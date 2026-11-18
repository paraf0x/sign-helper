package dev.paraf0x.signhelper.ui;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Renderable;

/**
 * Popup with a grid of characters (8 columns) near the emoji button: right of the editor, above {@code maxBottom}.
 * A click on a cell hands the character to {@code onPick}. The sign screen routes clicks and Esc here.
 */
public final class EmojiGrid implements Renderable {
    public static final int COLS = 8;
    private static final int CELL = 14;
    private static final int PAD = 3;

    private final Font font;
    private final List<String> emojis;
    private final Consumer<String> onPick;
    private final Rect rect;

    public EmojiGrid(Font font, List<String> emojis, Rect anchor, int minX, int maxBottom, int screenW, int screenH,
                     Consumer<String> onPick) {
        this.font = font;
        this.emojis = emojis;
        this.onPick = onPick;
        int rows = (emojis.size() + COLS - 1) / COLS;
        int w = COLS * CELL + 2 * PAD, h = Math.max(1, rows) * CELL + 2 * PAD;
        // Right of the editor when the screen is wide enough, so the grid covers the preview and not the sign;
        // above maxBottom (the Done button) so it never covers that either.
        int x = Math.clamp(anchor.x(), 2, Math.max(2, screenW - w - 2));
        if (minX + w <= screenW - 2) x = Math.max(x, minX);
        int y = anchor.bottom() + 2;
        if (y + h > maxBottom) y = Math.max(2, maxBottom - h);
        rect = new Rect(x, y, w, h);
    }

    public Rect rect() { return rect; }

    public List<String> emojis() { return emojis; }

    private Rect cell(int i) {
        return new Rect(rect.x() + PAD + (i % COLS) * CELL, rect.y() + PAD + (i / COLS) * CELL, CELL, CELL);
    }

    /** True when the click landed on the grid. A click on a cell also picks it. */
    public boolean mouseClicked(double x, double y) {
        if (!rect.contains(x, y)) return false;
        for (int i = 0; i < emojis.size(); i++) {
            if (cell(i).contains(x, y)) {
                AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
                onPick.accept(emojis.get(i));
                break;
            }
        }
        return true;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        g.fill(rect.x(), rect.y(), rect.right(), rect.bottom(), Theme.POPUP);
        for (int i = 0; i < emojis.size(); i++) {
            Rect c = cell(i);
            boolean over = c.contains(mx, my);
            if (over) g.fill(c.x(), c.y(), c.right(), c.bottom(), Theme.BUTTON_HOVER);
            String s = emojis.get(i);
            g.text(font, s, c.x() + (CELL - font.width(s)) / 2, c.y() + (CELL - font.lineHeight) / 2 + 1,
                over ? Theme.ACCENT : Theme.TEXT);
        }
    }
}
