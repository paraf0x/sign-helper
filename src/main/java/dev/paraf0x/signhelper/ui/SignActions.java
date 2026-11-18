package dev.paraf0x.signhelper.ui;

import dev.paraf0x.signhelper.history.SignEntry;

/** What the panels can do to the sign being edited. Inserts return false when a line was too wide. */
public interface SignActions {
    void insertCode(char code);

    boolean insertEntry(SignEntry entry);

    boolean insertLine(String raw);

    /** Inserts plain text (an emoji) at the cursor, replacing the selection. */
    void insertText(String text);

    /** Records the sign in Recent, then strips codes from the selection, or from every line without one. */
    void removeStyle();

    /** Fills the sign from the clipboard, starting at the cursor line. */
    void paste();

    /** Applies the codes of a saved sign to the text of the open sign. */
    void applyStyle(SignEntry source);

    void saveCurrent();

    boolean canSaveCurrent();
}
