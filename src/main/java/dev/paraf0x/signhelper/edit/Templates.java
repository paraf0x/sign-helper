package dev.paraf0x.signhelper.edit;

import dev.paraf0x.signhelper.history.SignEntry;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Saved entries with {@code {name}} placeholders. */
public final class Templates {
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([\\p{L}\\p{N}_-]+)}");

    private Templates() {}

    public static List<String> names(SignEntry e) {
        var names = new LinkedHashSet<String>();
        for (String line : e.lines()) {
            Matcher m = PLACEHOLDER.matcher(line);
            while (m.find()) names.add(m.group(1));
        }
        return new ArrayList<>(names);
    }

    public static boolean isTemplate(SignEntry e) {
        return !names(e).isEmpty();
    }

    /** A missing value becomes the empty string. Wood and hanging flag carry over. */
    public static SignEntry fill(SignEntry e, Map<String, String> values) {
        List<String> out = new ArrayList<>();
        for (String line : e.lines()) {
            out.add(PLACEHOLDER.matcher(line).replaceAll(m -> Matcher.quoteReplacement(values.getOrDefault(m.group(1), ""))));
        }
        return new SignEntry(out, e.wood(), e.hanging());
    }
}
