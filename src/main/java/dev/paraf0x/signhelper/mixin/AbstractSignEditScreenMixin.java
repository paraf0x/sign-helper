package dev.paraf0x.signhelper.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import dev.paraf0x.signhelper.SignHelperClient;
import dev.paraf0x.signhelper.history.SignEntry;
import dev.paraf0x.signhelper.ui.EntryListWidget;
import dev.paraf0x.signhelper.ui.FormatToolbar;
import dev.paraf0x.signhelper.ui.Layout;
import dev.paraf0x.signhelper.ui.PreviewWidget;
import dev.paraf0x.signhelper.ui.Rect;
import dev.paraf0x.signhelper.ui.SavedPanel;
import dev.paraf0x.signhelper.ui.SignScreenHost;
import dev.paraf0x.signhelper.ui.SignSession;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.font.TextFieldHelper;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.gui.screens.inventory.HangingSignEditScreen;
import net.minecraft.client.gui.screens.inventory.SignEditScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds the Sign Helper panels. No injection into keyPressed or charTyped: the search field gets its
 * keys through Fabric's screen events and only while it has focus.
 */
@Mixin(AbstractSignEditScreen.class)
public abstract class AbstractSignEditScreenMixin extends Screen implements SignScreenHost {
    @Shadow @Final private String[] messages;
    @Shadow private int line;
    @Shadow @Final private TextFieldHelper signField;
    @Shadow @Final protected SignBlockEntity sign;
    @Shadow @Final private int textColor;

    @Shadow protected abstract float getSignYOffset();

    @Shadow protected abstract Vector3fc getSignTextScale();

    @Shadow protected abstract void extractSignBackground(GuiGraphicsExtractor g);

    @Shadow protected abstract void setMessage(String s);

    @Unique private SignSession signhelper$session;
    @Unique private SavedPanel signhelper$saved;
    @Unique private Button signhelper$copy;
    @Unique private String signhelper$query = "";

    protected AbstractSignEditScreenMixin(Component title) {
        super(title);
    }

    @Override
    public void signhelper$build() {
        signhelper$session = new SignSession(messages, () -> line, v -> line = v, signField,
            m -> setMessage(m), s -> font.width(s) <= sign.getMaxTextLineWidth());

        // Widgets of other mods (Big Sign Writer) are in children() by now. The Done button is ours to avoid too.
        List<Rect> reserved = new ArrayList<>();
        Rect done = null;
        for (GuiEventListener c : children()) {
            ScreenRectangle sr = c.getRectangle();
            if (sr.width() <= 0 || sr.height() <= 0) continue;
            Rect r = new Rect(sr.left(), sr.top(), sr.width(), sr.height());
            if (c instanceof Button b && b.getMessage().equals(CommonComponents.GUI_DONE)) done = r;
            else reserved.add(r);
        }
        List<Rect> obstacles = new ArrayList<>(reserved);
        if (done != null) obstacles.add(done);

        Rect editor = signhelper$editorRect();
        // Vanilla draws the title centered at y40 (centeredText, 9 px tall).
        int titleW = font.width(getTitle()) + 4;
        Rect title = new Rect(width / 2 - titleW / 2, 40, titleW, 9);
        Layout.Result lay = Layout.compute(width, height, editor, obstacles, title);

        signhelper$saved = new SavedPanel(lay.saved(), font, signhelper$session, signhelper$query);
        signhelper$saved.search().setResponder(q -> signhelper$query = q);
        signhelper$saved.addTo(w -> addRenderableWidget(w));

        signhelper$copy = Button.builder(Component.literal("Save sign"), b -> signhelper$session.saveCurrent())
            .bounds(lay.copyButton().x(), lay.copyButton().y(), lay.copyButton().w(), lay.copyButton().h())
            .build();
        addRenderableWidget(signhelper$copy);
        addRenderableWidget(new EntryListWidget(lay.recent(), font, "Recent", "Finish a sign to fill this.",
            () -> SignHelperClient.history().recent(), signhelper$session));

        if (lay.preview().w() > 0) {
            Vector3fc scale = getSignTextScale();
            addRenderableWidget(new PreviewWidget(lay.preview(), font, new PreviewWidget.Source(
                editor, getSignYOffset(), scale.x(), scale.y(), sign.getTextLineHeight(), textColor, width,
                this::extractSignBackground, () -> messages)));
        }
        addRenderableWidget(new FormatToolbar(lay.toolbar(), font, signhelper$session));

        // Fabric recreates the per-screen events on every init (resize, GUI scale), so register each time.
        signhelper$registerSearchInput();
    }

    /** The area vanilla draws the sign board in, from the 26.3 render code. */
    @Unique
    private Rect signhelper$editorRect() {
        Object self = this;
        float y = getSignYOffset();
        if (self instanceof HangingSignEditScreen) {
            float s = HangingSignEditScreen.MAGIC_BACKGROUND_SCALE;
            return new Rect(Math.round(width / 2f - 8 * s), Math.round(y - 13 - 8 * s), Math.round(16 * s), Math.round(16 * s));
        }
        float s = SignEditScreen.MAGIC_BACKGROUND_SCALE;
        int dh = self instanceof SignEditScreen ? ((SignEditScreenAccessor) self).signhelper$displayedHeight() : 26;
        return new Rect(Math.round(width / 2f - 12 * s), Math.round(y + 27 - 13 * s), Math.round(24 * s), Math.round(dh * s));
    }

    /** Keys and clicks for the search field. Vanilla and other mods see them only when it is not focused. */
    @Unique
    private void signhelper$registerSearchInput() {
        ScreenKeyboardEvents.allowKeyPress(this).register((screen, event) -> {
            var box = signhelper$saved == null ? null : signhelper$saved.search();
            if (box == null || !box.isFocused()) return true;
            int key = event.key();
            if (key == InputConstants.KEY_ESCAPE) return true; // Esc closes the editor as usual
            if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER || key == InputConstants.KEY_TAB) { // Enter, keypad Enter, Tab: leave the box, vanilla handles the key
                setFocused(null);
                return true;
            }
            box.keyPressed(event);
            return false;
        });
        ScreenKeyboardEvents.allowCharType(this).register((screen, event) -> {
            var box = signhelper$saved == null ? null : signhelper$saved.search();
            if (box == null || !box.isFocused()) return true;
            box.charTyped(event);
            return false;
        });
        // A click anywhere but the search field hands focus back to the sign. This includes our buttons and
        // rows, which vanilla focuses on click; a focused Button would take Space as a press.
        ScreenMouseEvents.beforeMouseClick(this).register((screen, event) -> {
            var box = signhelper$saved == null ? null : signhelper$saved.search();
            if (box != null && box.isFocused() && !box.isMouseOver(event.x(), event.y())) setFocused(null);
        });
        ScreenMouseEvents.afterMouseClick(this).register((screen, event, consumed) -> {
            var box = signhelper$saved == null ? null : signhelper$saved.search();
            if (box == null || !box.isMouseOver(event.x(), event.y())) setFocused(null);
            return consumed;
        });
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void signhelper$afterRender(GuiGraphicsExtractor g, int mx, int my, float partial, CallbackInfo ci) {
        if (signhelper$session == null) return;
        if (signhelper$copy != null) signhelper$copy.active = signhelper$session.canSaveCurrent();
        Vector3fc scale = getSignTextScale();
        int lh = sign.getTextLineHeight();
        int half = Math.round(sign.getMaxTextLineWidth() * scale.x() / 2f);
        for (int i = 0; i < SignEntry.LINES; i++) {
            int top = Math.round(getSignYOffset() + (i * lh - SignEntry.LINES * lh / 2f) * scale.y());
            int bottom = top + Math.round(lh * scale.y());
            signhelper$flash(g, width / 2 - half, top, width / 2 + half, bottom, 0x4DA3FF, signhelper$session.filledAlpha(i));
            signhelper$flash(g, width / 2 - half, top, width / 2 + half, bottom, 0xE04040, signhelper$session.rejectedAlpha(i));
        }
    }

    @Unique
    private static void signhelper$flash(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int rgb, float alpha) {
        if (alpha <= 0f) return;
        int a = Math.round(0x90 * alpha);
        g.fill(x0, y0, x1, y1, (a << 24) | rgb);
    }

    @Inject(method = "removed", at = @At("HEAD"))
    private void signhelper$onRemoved(CallbackInfo ci) {
        // Blank signs are dropped by History.recordFinished.
        SignHelperClient.history().recordFinished(new SignEntry(List.of(messages)));
    }
}
