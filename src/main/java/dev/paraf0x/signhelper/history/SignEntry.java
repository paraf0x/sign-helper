package dev.paraf0x.signhelper.history;

import dev.paraf0x.signhelper.format.FormatCodes;
import java.util.ArrayList;
import java.util.List;

/**
 * Four raw sign lines, with "&" codes kept as typed, plus the wood type name and hanging flag of the
 * sign they were written on. Equality and hashCode use the lines only, so the same text on another
 * wood counts as the same entry.
 */
public record SignEntry(List<String> lines, String wood, boolean hanging) {
    public static final int LINES = 4;
    public static final String DEFAULT_WOOD = "oak";

    public SignEntry(List<String> lines) {
        this(lines, DEFAULT_WOOD, false);
    }

    public SignEntry {
        if (lines.size() > LINES) throw new IllegalArgumentException("sign has at most 4 lines");
        var padded = new ArrayList<String>(lines);
        while (padded.size() < LINES) padded.add("");
        lines = List.copyOf(padded);
        if (wood == null || wood.isBlank()) wood = DEFAULT_WOOD;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof SignEntry other && lines.equals(other.lines);
    }

    @Override
    public int hashCode() {
        return lines.hashCode();
    }

    public boolean isBlank() {
        return lines.stream().allMatch(String::isBlank);
    }

    /** First non-blank line without codes, or "(empty)". */
    public String name() {
        for (String l : lines) {
            String s = FormatCodes.strip(l);
            if (!s.isBlank()) return s;
        }
        return "(empty)";
    }
}
