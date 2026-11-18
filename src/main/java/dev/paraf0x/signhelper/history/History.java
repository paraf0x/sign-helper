package dev.paraf0x.signhelper.history;

import dev.paraf0x.signhelper.format.FormatCodes;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Last 10 finished signs plus an unbounded saved list. Entries compare by line content. */
public final class History {
    public static final int MAX_RECENT = 10;

    private final List<SignEntry> recent = new ArrayList<>();
    private final List<SignEntry> saved = new ArrayList<>();
    private final List<Runnable> listeners = new ArrayList<>();

    public List<SignEntry> recent() { return List.copyOf(recent); }

    public List<SignEntry> saved() { return List.copyOf(saved); }

    public void recordFinished(SignEntry e) {
        if (e.isBlank()) return;
        recent.remove(e);
        recent.add(0, e);
        while (recent.size() > MAX_RECENT) recent.remove(recent.size() - 1);
        changed();
    }

    public void save(SignEntry e) {
        if (saved.contains(e)) return;
        saved.add(e);
        changed();
    }

    public void unsave(SignEntry e) {
        if (saved.remove(e)) changed();
    }

    public boolean isSaved(SignEntry e) { return saved.contains(e); }

    /** Case-insensitive match on the code-free text of all four lines. */
    public List<SignEntry> searchSaved(String query) {
        // The query stays literal ("&1" matches nothing); only the sign text is stripped.
        String needle = (query == null ? "" : query).strip().toLowerCase(Locale.ROOT);
        var out = new ArrayList<SignEntry>();
        for (SignEntry e : saved) {
            String hay = String.join("\n", e.lines().stream().map(FormatCodes::strip).toList())
                .toLowerCase(Locale.ROOT);
            if (needle.isEmpty() || hay.contains(needle)) out.add(e);
        }
        return out;
    }

    public void addChangeListener(Runnable r) { listeners.add(r); }

    private void changed() {
        for (Runnable r : List.copyOf(listeners)) r.run();
    }
}
