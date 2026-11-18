package dev.paraf0x.signhelper.ui;

import dev.paraf0x.signhelper.SignHelperClient;
import dev.paraf0x.signhelper.edit.LineEdit;
import dev.paraf0x.signhelper.edit.Paste;
import dev.paraf0x.signhelper.edit.StyleTransfer;
import dev.paraf0x.signhelper.history.SignEntry;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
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
    private final String wood;
    private final boolean hanging;
    private final long[] filledUntil = new long[SignEntry.LINES];
    private final long[] rejectedUntil = new long[SignEntry.LINES];

    public SignSession(String[] messages, IntSupplier line, IntConsumer setLine, TextFieldHelper field,
                       Consumer<String> setMessage, Predicate<String> fits,
                       String wood, boolean hanging) {
        this.messages = messages;
        this.line = line;
        this.setLine = setLine;
        this.field = field;
        // Every text that reaches the sign passes the paste filter, whatever its source (emoji, template, saved entry).
        this.setMessage = text -> setMessage.accept(Paste.filter(text));
        this.fits = fits;
        this.wood = wood;
        this.hanging = hanging;
    }

    private SignEntry newEntry() { return new SignEntry(List.of(messages), wood, hanging); }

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
    public boolean insertLine(String raw) {
        int l = line.getAsInt();
        Optional<LineEdit.EditResult> r = LineEdit.replaceLine(raw, fits);
        apply(l, r);
        return r.isPresent();
    }

    @Override
    public boolean insertEntry(SignEntry entry) {
        Optional<List<String>> all = LineEdit.replaceAll(entry, fits);
        if (all.isEmpty()) {
            // Mark every line that is too wide, the others stay untouched.
            for (int i = 0; i < SignEntry.LINES; i++) {
                if (!fits.test(entry.lines().get(i))) rejectedUntil[i] = deadline();
            }
            return false;
        }
        writeLines(all.get(), true);
        return true;
    }

    @Override
    public void insertText(String text) {
        int l = line.getAsInt();
        apply(l, LineEdit.insertText(messages[l], field.getCursorPos(), field.getSelectionPos(), text, fits));
    }

    @Override
    public void removeStyle() {
        SignEntry before = newEntry();
        int cur = line.getAsInt();
        int c = field.getCursorPos(), s = field.getSelectionPos();
        boolean selection = c != s;
        List<String> out = new ArrayList<>(List.of(messages));
        LineEdit.EditResult onCurrent = LineEdit.stripCodes(messages[cur], c, s);
        out.set(cur, onCurrent.text());
        if (!selection) {
            for (int i = 0; i < SignEntry.LINES; i++) {
                if (i != cur) out.set(i, LineEdit.stripCodes(messages[i], 0, 0).text());
            }
        }
        if (out.equals(List.of(messages))) return;
        if (!before.isBlank()) SignHelperClient.history().recordFinished(before);
        writeLines(out, false);
        field.setSelectionRange(onCurrent.cursor(), onCurrent.selection());
    }

    @Override
    public void paste() {
        List<String> pasted = Paste.split(Minecraft.getInstance().keyboardHandler.getClipboard());
        if (pasted.isEmpty()) return;
        int cur = line.getAsInt();
        Optional<List<String>> result = Paste.apply(currentLines(), cur, pasted, fits);
        if (result.isEmpty()) {
            for (int i = 0; i < pasted.size() && cur + i < SignEntry.LINES; i++) {
                if (!fits.test(pasted.get(i))) rejectedUntil[cur + i] = deadline();
            }
            return;
        }
        writeLines(result.get(), true);
    }

    @Override
    public void applyStyle(SignEntry source) {
        List<String> out = StyleTransfer.apply(source, currentLines());
        boolean ok = true;
        for (int i = 0; i < out.size(); i++) {
            if (!fits.test(out.get(i))) {
                rejectedUntil[i] = deadline();
                ok = false;
            }
        }
        if (ok) writeLines(out, false);
    }

    /**
     * Sets every line that differs through the screen's setter. {@code all} also flashes lines that stay the
     * same and moves the cursor to the end of the current line, as a whole-sign insert does.
     */
    private void writeLines(List<String> lines, boolean all) {
        int current = line.getAsInt();
        for (int i = 0; i < SignEntry.LINES; i++) {
            if (!all && messages[i].equals(lines.get(i))) continue;
            setLine.accept(i);
            setMessage.accept(lines.get(i));
            filledUntil[i] = deadline();
        }
        setLine.accept(current);
        if (all) field.setCursorToEnd();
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
        SignEntry e = newEntry();
        if (!e.isBlank()) SignHelperClient.history().save(e);
    }

    @Override
    public boolean canSaveCurrent() { return !newEntry().isBlank(); }
}
