package dev.paraf0x.signhelper.edit;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/** Pure clipboard-to-sign logic. Width checks come from the caller via {@code fits}. */
public final class Paste {
    private Paste() {}

    /** Drops {@code §}, control characters below U+0020 and U+007F, the same rule as vanilla's StringUtil.filterText. */
    public static String filter(String text) {
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != '\u00a7' && c >= 0x20 && c != 0x7f) sb.append(c);
        }
        return sb.toString();
    }

    /** Splits on line breaks, drops one trailing empty line, turns tabs into spaces, filters each line. */
    public static List<String> split(String clipboard) {
        List<String> parts = new ArrayList<>(Arrays.asList(clipboard.replace('\t', ' ').split("\r\n|\r|\n", -1)));
        parts.replaceAll(Paste::filter);
        if (!parts.isEmpty() && parts.get(parts.size() - 1).isEmpty()) parts.remove(parts.size() - 1);
        return parts;
    }

    /** Fills from {@code cursorLine} down; pasted lines beyond the sign are dropped. Empty if a filled line does not fit. */
    public static Optional<List<String>> apply(List<String> lines, int cursorLine, List<String> pasted, Predicate<String> fits) {
        List<String> out = new ArrayList<>(lines);
        cursorLine = Math.clamp(cursorLine, 0, Math.max(0, out.size() - 1));
        for (int i = 0; i < pasted.size() && cursorLine + i < out.size(); i++) {
            if (!fits.test(pasted.get(i))) return Optional.empty();
            out.set(cursorLine + i, pasted.get(i));
        }
        return Optional.of(out);
    }
}
