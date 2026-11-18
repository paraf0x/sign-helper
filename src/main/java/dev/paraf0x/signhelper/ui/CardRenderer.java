package dev.paraf0x.signhelper.ui;

import dev.paraf0x.signhelper.format.FormatCodes;
import dev.paraf0x.signhelper.history.SignEntry;
import java.util.Set;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Draws one sign card: the board of the vanilla sign texture for its wood type (standing sign or hanging sign),
 * stretched to the card, with the four lines on top in the vanilla sign text color.
 */
final class CardRenderer {
    /** Y of the first line inside a card, and the distance between lines. */
    static final int PAD_TOP = 2;
    /** 12 GUI px: the hit height of one line; four lines fill the 52 px card from PAD_TOP 2. */
    static final int PITCH = 12;
    private static final int TEXT_PAD = 4;
    /** The vanilla max line width of a standing sign; longer lines would be clipped on the card. */
    private static final float FULL_LINE_W = 90f;

    /** WoodType values of 26.3, checked against the game jar: poplar is a real 26.3 wood with its own sign textures. */
    private static final Set<String> WOODS = Set.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak",
        "mangrove", "cherry", "pale_oak", "bamboo", "crimson", "warped", "poplar");

    private CardRenderer() {}

    /** textures/gui/signs/&lt;wood&gt;.png (24x26, board in the top 24x12) or textures/gui/hanging_signs/&lt;wood&gt;.png (16x16). */
    static Identifier texture(String wood, boolean hanging) {
        String w = WOODS.contains(wood) ? wood : SignEntry.DEFAULT_WOOD;
        return Identifier.withDefaultNamespace("textures/gui/" + (hanging ? "hanging_signs/" : "signs/") + w + ".png");
    }

    /**
     * {@code visibleH} is how much of the card shows above the next card. A line shows once half of it is
     * uncovered, so a closed card shows only its first line and an opening card reveals the rest as it slides.
     */
    static void draw(GuiGraphicsExtractor g, Font font, SignEntry e, int x, int y, int w, int h, float visibleH) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        if (e.hanging()) {
            // Board of the hanging sign without the chains: x1..15, y6..16.
            g.pose().scale(w / 14f, h / 10f);
            g.blit(RenderPipelines.GUI_TEXTURED, texture(e.wood(), true), 0, 0, 1f, 6f, 14, 10, 16, 16);
        } else {
            g.pose().scale(w / 24f, h / 12f);
            g.blit(RenderPipelines.GUI_TEXTURED, texture(e.wood(), false), 0, 0, 0f, 0f, 24, 12, 24, 26);
        }
        g.pose().popMatrix();

        float k = Math.min(1f, (w - 2 * TEXT_PAD) / FULL_LINE_W);
        for (int i = 0; i < SignEntry.LINES; i++) {
            String raw = e.lines().get(i);
            if (raw.isEmpty() || PAD_TOP + i * PITCH + PITCH / 2f > visibleH) continue;
            Component c = FormatCodes.toComponent(raw);
            int tw = font.width(c);
            g.pose().pushMatrix();
            g.pose().translate(x + w / 2f, y + PAD_TOP + i * PITCH + (PITCH - 8 * k) / 2f - 1);
            g.pose().scale(k, k);
            g.text(font, c, -tw / 2, 0, Theme.SIGN_TEXT, false);
            g.pose().popMatrix();
        }
    }
}
