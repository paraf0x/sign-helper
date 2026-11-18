package dev.paraf0x.signhelper.edit;

import dev.paraf0x.signhelper.format.FormatCodes;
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

    /** Inserts plain text at the cursor, replacing the selection. */
    public static Optional<EditResult> insertText(String line, int cursor, int selection, String insert, Predicate<String> fits) {
        int c = Math.clamp(cursor, 0, line.length());
        int s = Math.clamp(selection, 0, line.length());
        int from = Math.min(c, s), to = Math.max(c, s);
        String text = line.substring(0, from) + insert + line.substring(to);
        int end = from + insert.length();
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

    /**
     * Removes codes from the whole line when nothing is selected, otherwise from the selection. A boundary
     * that cuts a code in half widens to cover the full code.
     */
    public static EditResult stripCodes(String line, int cursor, int selection) {
        int c = Math.clamp(cursor, 0, line.length());
        int s = Math.clamp(selection, 0, line.length());
        if (c == s) {
            String text = FormatCodes.strip(line);
            // A cursor between "&" and its code letter maps to the start of the code.
            int cut = c > 0 && c < line.length() && line.charAt(c - 1) == '&' && FormatCodes.isCode(line.charAt(c)) ? c - 1 : c;
            int cur = FormatCodes.strip(line.substring(0, cut)).length();
            return new EditResult(text, cur, cur);
        }
        int from = Math.min(c, s), to = Math.max(c, s);
        if (from > 0 && line.charAt(from - 1) == '&' && FormatCodes.isCode(line.charAt(from))) from--;
        if (to < line.length() && line.charAt(to - 1) == '&' && FormatCodes.isCode(line.charAt(to))) to++;
        String mid = FormatCodes.strip(line.substring(from, to));
        return new EditResult(line.substring(0, from) + mid + line.substring(to), from + mid.length(), from);
    }

    public static double widthRatio(int usedPx, int maxPx) {
        return maxPx <= 0 ? 0 : (double) usedPx / maxPx;
    }

    /** Green below 0.80, amber from 0.80, red from 0.95. */
    public static int barColor(double ratio) {
        if (ratio >= 0.95) return 0xFFFF6B6B;
        if (ratio >= 0.80) return 0xFFF5B83D;
        return 0xFF6BD68A;
    }
}
