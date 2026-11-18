package dev.paraf0x.signhelper.ui;

import dev.paraf0x.signhelper.history.SignEntry;

/** What the panels can do to the sign being edited. */
public interface SignActions {
    void insertCode(char code);

    void insertEntry(SignEntry entry);

    void insertLine(String raw);

    void saveCurrent();

    boolean canSaveCurrent();
}
