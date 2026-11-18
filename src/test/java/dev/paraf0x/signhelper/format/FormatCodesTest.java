package dev.paraf0x.signhelper.format;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class FormatCodesTest {
    @Test void stripRemovesAllCodes() { assertEquals("Diamond Shop", FormatCodes.strip("&1&lDiamond &rShop")); }
    @Test void stripKeepsLoneAmpersand() { assertEquals("A & B", FormatCodes.strip("A & B")); assertEquals("x&", FormatCodes.strip("x&")); }
    @Test void stripKeepsUnknownCode() { assertEquals("&zHi", FormatCodes.strip("&zHi")); }
    @Test void upperCaseCodes() { assertEquals("Hi", FormatCodes.strip("&AHi")); }
    @Test void colorResetsStyle() {
        // &l then &c: the c segment is not bold (Java edition rule: a color code clears styles)
        var c = FormatCodes.toComponent("&lA&cB");
        assertTrue(styleOf(c, "A").isBold());
        assertFalse(styleOf(c, "B").isBold());
        assertEquals(0xFF5555, styleOf(c, "B").getColor().getValue());
    }
    @Test void resetClearsAll() { assertFalse(styleOf(FormatCodes.toComponent("&l&nA&rB"), "B").isUnderlined()); }
    @Test void sixteenColorsSixStyles() { assertEquals(16, FormatCodes.COLORS.size()); assertEquals(6, FormatCodes.STYLES.size()); }

    private static Style styleOf(Component c, String text) {
        Style[] found = {null};
        c.visit((style, s) -> {
            if (s.equals(text)) found[0] = style;
            return Optional.empty();
        }, Style.EMPTY);
        assertNotNull(found[0], "segment not found: " + text);
        return found[0];
    }
}
