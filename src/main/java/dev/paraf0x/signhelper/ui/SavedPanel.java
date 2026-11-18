package dev.paraf0x.signhelper.ui;

import dev.paraf0x.signhelper.SignHelperClient;
import java.util.function.Consumer;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.network.chat.Component;

/** Search field above a scrolling list of saved entries. */
public final class SavedPanel {
    private static final int SEARCH_H = 16;

    private final EditBox search;
    private final EntryListWidget list;

    public SavedPanel(Rect r, Font font, SignActions actions, String initialQuery) {
        // Reached by mouse only: Tab would trap the keys in the box.
        search = new EditBox(font, r.x(), r.y(), r.w(), SEARCH_H, Component.literal("Search saved")) {
            @Override
            public ComponentPath nextFocusPath(FocusNavigationEvent event) {
                return null;
            }
        };
        search.setHint(Component.literal("Search saved"));
        search.setMaxLength(64);
        search.setValue(initialQuery);
        int listY = r.y() + SEARCH_H + Layout.GAP;
        list = new EntryListWidget(new Rect(r.x(), listY, r.w(), Math.max(0, r.bottom() - listY)), font,
            "Saved", "No saved signs. Star a recent one.",
            () -> SignHelperClient.history().searchSaved(search.getValue()), actions);
    }

    public EditBox search() { return search; }

    public void addTo(Consumer<AbstractWidget> add) {
        add.accept(list);
        add.accept(search);
    }
}
