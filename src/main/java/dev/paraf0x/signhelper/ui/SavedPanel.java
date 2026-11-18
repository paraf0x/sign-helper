package dev.paraf0x.signhelper.ui;

import dev.paraf0x.signhelper.SignHelperClient;
import java.util.function.Consumer;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.network.chat.Component;

/** Underlined search field above the stack of saved signs. */
public final class SavedPanel {
    private static final int SEARCH_H = 16;

    private final EditBox search;
    private final SignCardStack stack;

    public SavedPanel(Rect r, Font font, SignActions actions, TemplateDialog.Host templates, String initialQuery) {
        // Reached by mouse only: Tab would trap the keys in the box.
        search = new EditBox(font, r.x() + 2, r.y() + 3, Math.max(0, r.w() - 4), SEARCH_H - 5, Component.literal("Search saved")) {
            @Override
            public ComponentPath nextFocusPath(FocusNavigationEvent event) {
                return null;
            }

            @Override
            public void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
                super.extractWidgetRenderState(g, mx, my, partial);
                int uy = r.y() + SEARCH_H - 1;
                g.fill(r.x(), uy, r.right(), uy + 1, isFocused() ? Theme.ACCENT : Theme.UNDERLINE);
            }
        };
        search.setBordered(false);
        search.setHint(Component.literal("Search saved"));
        search.setMaxLength(64);
        search.setValue(initialQuery);
        int listY = r.y() + SEARCH_H + Layout.GAP;
        stack = new SignCardStack(new Rect(r.x(), listY, r.w(), Math.max(0, r.bottom() - listY)), font, "Saved", false,
            "No saved signs. Star a recent one.",
            () -> SignHelperClient.history().searchSaved(search.getValue()), true, actions, templates);
    }

    public EditBox search() { return search; }

    public SignCardStack stack() { return stack; }

    public void addTo(Consumer<AbstractWidget> add) {
        add.accept(stack);
        add.accept(search);
    }
}
