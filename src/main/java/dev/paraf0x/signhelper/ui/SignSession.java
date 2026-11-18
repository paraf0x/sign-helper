package dev.paraf0x.signhelper.ui;

import dev.paraf0x.signhelper.SignHelperClient;
import dev.paraf0x.signhelper.edit.LineEdit;
import dev.paraf0x.signhelper.history.SignEntry;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import net.minecraft.client.gui.font.TextFieldHelper;

/**
 * Edits go through the screen's own message setter and TextFieldHelper, so the sign
 * (and any other mod watching it) sees them as normal typing.
 */
public final class SignSession implements SignActions {
    private final String[] messages;
    private final IntSupplier line;
    private final IntConsumer setLine;
    private final TextFieldHelper field;
    private final Consumer<String> setMessage;
    private final Predicate<String> fits;
    private final long[] filledUntil = new long[SignEntry.LINES];
    private final long[] rejectedUntil = new long[SignEntry.LINES];

    public SignSession(String[] messages, IntSupplier line, IntConsumer setLine, TextFieldHelper field,
                       Consumer<String> setMessage, Predicate<String> fits) {
        this.messages = messages;
        this.line = line;
        this.setLine = setLine;
        this.field = field;
        this.setMessage = setMessage;
        this.fits = fits;
    }

    public List<String> currentLines() { return List.of(messages); }

    /** 0..1 strength of the accent highlight on a line, 0 when it is over. */
    public float filledAlpha(int i) { return alpha(filledUntil[i]); }

    public float rejectedAlpha(int i) { return alpha(rejectedUntil[i]); }

    private static float alpha(long until) {
        long left = until - System.currentTimeMillis();
        return left <= 0 ? 0f : Math.min(1f, left / (float) Theme.FLASH_MS);
    }

    private static long deadline() { return System.currentTimeMillis() + Theme.FLASH_MS; }

    @Override
    public void insertCode(char code) {
        int l = line.getAsInt();
        Optional<LineEdit.EditResult> r = LineEdit.insertCode(
            messages[l], field.getCursorPos(), field.getSelectionPos(), code, fits);
        apply(l, r);
    }

    @Override
    public void insertLine(String raw) {
        int l = line.getAsInt();
        apply(l, LineEdit.replaceLine(raw, fits));
    }

    @Override
    public void insertEntry(SignEntry entry) {
        int current = line.getAsInt();
        Optional<List<String>> all = LineEdit.replaceAll(entry, fits);
        if (all.isEmpty()) {
            // Mark every line that is too wide, the others stay untouched.
            for (int i = 0; i < SignEntry.LINES; i++) {
                if (!fits.test(entry.lines().get(i))) rejectedUntil[i] = deadline();
            }
            return;
        }
        for (int i = 0; i < SignEntry.LINES; i++) {
            setLine.accept(i);
            setMessage.accept(all.get().get(i));
            filledUntil[i] = deadline();
        }
        setLine.accept(current);
        field.setCursorToEnd();
    }

    private void apply(int l, Optional<LineEdit.EditResult> r) {
        if (r.isEmpty()) {
            rejectedUntil[l] = deadline();
            return;
        }
        LineEdit.EditResult e = r.get();
        setMessage.accept(e.text());
        field.setSelectionRange(e.cursor(), e.selection());
        filledUntil[l] = deadline();
    }

    @Override
    public void saveCurrent() {
        SignEntry e = new SignEntry(List.of(messages));
        if (!e.isBlank()) SignHelperClient.history().save(e);
    }

    @Override
    public boolean canSaveCurrent() { return !new SignEntry(List.of(messages)).isBlank(); }
}
