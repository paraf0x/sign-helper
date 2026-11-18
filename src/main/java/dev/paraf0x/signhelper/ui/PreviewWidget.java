package dev.paraf0x.signhelper.ui;

import dev.paraf0x.signhelper.format.FormatCodes;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/**
 * A second sign that shows the lines with codes applied. It replays the screen's own sign drawing
 * (background of the edited wood type, scaled text) moved and scaled into its rectangle.
 */
public final class PreviewWidget extends AbstractWidget {
    /** Everything the preview needs from the sign screen. */
    public record Source(Rect editor, float yOffset, float textScaleX, float textScaleY, int lineHeight,
                         int textColor, int screenWidth, Consumer<GuiGraphicsExtractor> background,
                         Supplier<String[]> messages) {}

    private final Font font;
    private final Source src;

    public PreviewWidget(Rect r, Font font, Source src) {
        super(r.x(), r.y(), r.w(), r.h(), Component.literal("Preview"));
        this.font = font;
        this.src = src;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        Rect e = src.editor();
        if (e.isEmpty() || getWidth() <= 0) return;
        float k = Math.min(getWidth() / (float) e.w(), getHeight() / (float) e.h());
        float ecx = e.x() + e.w() / 2f, ecy = e.y() + e.h() / 2f;
        float pcx = getX() + getWidth() / 2f, pcy = getY() + getHeight() / 2f;

        g.pose().pushMatrix();
        // Map the editor's sign rectangle onto this widget, then draw the sign the way the screen does.
        g.pose().translate(pcx, pcy);
        g.pose().scale(k, k);
        g.pose().translate(-ecx, -ecy);
        g.pose().translate(src.screenWidth() / 2f, src.yOffset());

        g.pose().pushMatrix();
        src.background().accept(g);
        g.pose().popMatrix();

        g.pose().scale(src.textScaleX(), src.textScaleY());
        String[] lines = src.messages().get();
        int lh = src.lineHeight();
        for (int i = 0; i < lines.length; i++) {
            Component c = FormatCodes.toComponent(lines[i]);
            int y = i * lh - lines.length * lh / 2;
            g.text(font, c, -font.width(c) / 2, y, src.textColor(), false);
        }
        g.pose().popMatrix();
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        return false;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out) {}
}
