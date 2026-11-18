package dev.paraf0x.signhelper.history;

import dev.paraf0x.signhelper.format.FormatCodes;
import java.util.ArrayList;
import java.util.List;

/** Four raw sign lines, with "&" codes kept as typed. */
public record SignEntry(List<String> lines) {
    public static final int LINES = 4;

    public SignEntry {
        if (lines.size() > LINES) throw new IllegalArgumentException("sign has at most 4 lines");
        var padded = new ArrayList<String>(lines);
        while (padded.size() < LINES) padded.add("");
        lines = List.copyOf(padded);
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
