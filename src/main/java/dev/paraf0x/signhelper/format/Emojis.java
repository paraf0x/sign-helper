package dev.paraf0x.signhelper.format;

import java.util.List;
import java.util.function.IntPredicate;

/** Single BMP characters that the default font or its unifont fallback usually covers. */
public final class Emojis {
    private Emojis() {}

    public static final List<String> CANDIDATES = List.of(
        // arrows
        "\u2190", "\u2191", "\u2192", "\u2193", "\u2194", "\u279C", "\u21D2",
        // stars and shapes
        "\u2605", "\u2606", "\u2726", "\u2727", "\u25C6", "\u25C7", "\u25CF", "\u25CB", "\u25A0", "\u25A1", "\u25B2", "\u25BC", "\u2666",
        // weather and nature
        "\u2600", "\u2601", "\u2602", "\u2603", "\u2744", "\u26A1", "\u2618", "\u273F", "\u2740",
        // faces and hands
        "\u263A", "\u2639", "\u263B", "\u270C", "\u261D",
        // symbols
        "\u2665", "\u2661", "\u2660", "\u2663", "\u266A", "\u266B", "\u2691", "\u2690", "\u2714", "\u2718", "\u271A", "\u26A0", "\u2620", "\u2694", "\u26CF", "\u2692", "\u231B", "\u231A", "\u2615", "\u2693", "\u262F", "\u262E", "\u267B", "\u221E", "\u20AC", "\u0024", "\u00A3", "\u00A5", "\u00A9", "\u00AE", "\u2122", "\u00B0", "\u00B6"
    );

    /** Candidates for which {@code hasGlyph} accepts the code point, in list order. */
    public static List<String> available(IntPredicate hasGlyph) {
        return CANDIDATES.stream().filter(s -> hasGlyph.test(s.codePointAt(0))).toList();
    }
}
