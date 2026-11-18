package dev.paraf0x.signhelper.ui;

import dev.paraf0x.signhelper.format.Emojis;
import dev.paraf0x.signhelper.mixin.FontAccessor;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.network.chat.Style;

/** Asks the game font whether it has a real glyph for a code point. */
public final class FontGlyphs {
    /** A noncharacter no font covers, so the font returns its missing-glyph box for it. */
    private static final int MISSING_PROBE = 0xFFFF;

    private FontGlyphs() {}

    /** True when the default font returns a glyph other than its missing-glyph box for {@code cp}. */
    public static boolean has(Font font, int cp) {
        GlyphSource source = ((FontAccessor) font).signhelper$provider().glyphs(Style.EMPTY.getFont());
        return source.getGlyph(cp) != source.getGlyph(MISSING_PROBE);
    }

    public static List<String> emojis(Font font) {
        return Emojis.available(cp -> has(font, cp));
    }
}
