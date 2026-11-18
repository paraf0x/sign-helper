package dev.paraf0x.signhelper.edit;

import dev.paraf0x.signhelper.history.SignEntry;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/** Pure text edits for sign lines. Width checks come from the caller via {@code fits}. */
public final class LineEdit {
    private LineEdit() {}

    public record EditResult(String text, int cursor, int selection) {}

    /** Inserts "&code" at the cursor, or wraps the selection in "&code ... &r". */
    public static Optional<EditResult> insertCode(String line, int cursor, int selection, char code, Predicate<String> fits) {
        int c = Math.clamp(cursor, 0, line.length());
        int s = Math.clamp(selection, 0, line.length());
        String text;
        int end;
        if (c == s || code == 'r') {
            // No selection, or reset: a single code at the cursor.
            text = line.substring(0, c) + "&" + code + line.substring(c);
            end = c + 2;
        } else {
            int from = Math.min(c, s), to = Math.max(c, s);
            text = line.substring(0, from) + "&" + code + line.substring(from, to) + "&r" + line.substring(to);
            end = to + 4;
        }
        return fits.test(text) ? Optional.of(new EditResult(text, end, end)) : Optional.empty();
    }

    public static Optional<EditResult> replaceLine(String newText, Predicate<String> fits) {
        return fits.test(newText)
            ? Optional.of(new EditResult(newText, newText.length(), newText.length()))
            : Optional.empty();
    }

    public static Optional<List<String>> replaceAll(SignEntry e, Predicate<String> fits) {
        for (String l : e.lines()) if (!fits.test(l)) return Optional.empty();
        return Optional.of(new ArrayList<>(e.lines()));
    }
}
