package dev.paraf0x.signhelper.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import dev.paraf0x.signhelper.SignHelperClient;
import dev.paraf0x.signhelper.history.SignEntry;
import dev.paraf0x.signhelper.edit.LineEdit;
import dev.paraf0x.signhelper.edit.Templates;
import dev.paraf0x.signhelper.ui.EmojiGrid;
import dev.paraf0x.signhelper.ui.FontGlyphs;
import dev.paraf0x.signhelper.ui.FormatToolbar;
import dev.paraf0x.signhelper.ui.Layout;
import dev.paraf0x.signhelper.ui.PreviewWidget;
import dev.paraf0x.signhelper.ui.Rect;
import dev.paraf0x.signhelper.ui.SavedPanel;
import dev.paraf0x.signhelper.ui.SignCardStack;
import dev.paraf0x.signhelper.ui.SignScreenHost;
import dev.paraf0x.signhelper.ui.SignSession;
import dev.paraf0x.signhelper.ui.TemplateDialog;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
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
import net.minecraft.world.level.block.state.properties.WoodType;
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
    @Shadow @Final protected WoodType woodType;

    @Shadow protected abstract float getSignYOffset();

    @Shadow protected abstract Vector3fc getSignTextScale();

    @Shadow protected abstract void extractSignBackground(GuiGraphicsExtractor g);

    @Shadow protected abstract void setMessage(String s);

    @Unique private SignSession signhelper$session;
    @Unique private SavedPanel signhelper$saved;
    @Unique private Button signhelper$copy;
    @Unique private String signhelper$query = "";
    @Unique private Rect signhelper$editor = new Rect(0, 0, 0, 0);
    @Unique private Rect signhelper$backdrop = new Rect(0, 0, 0, 0);
    @Unique private int signhelper$doneTop;
    @Unique private Rect signhelper$preview = new Rect(0, 0, 0, 0);
    @Unique private FormatToolbar signhelper$toolbar;
    @Unique private SignCardStack signhelper$recentStack;
    @Unique private TemplateDialog signhelper$dialog;
    @Unique private EmojiGrid signhelper$grid;
    @Unique private List<String> signhelper$emojis;

    protected AbstractSignEditScreenMixin(Component title) {
        super(title);
    }

    @Override
    public void signhelper$build() {
        signhelper$session = new SignSession(messages, () -> line, v -> line = v, signField,
            m -> setMessage(m), s -> font.width(s) <= sign.getMaxTextLineWidth(),
            woodType.name(), signhelper$isHanging());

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
        // The emoji grid stops above Done and above any other widget (Big Sign Writer's bar) below the sign.
        int lowest = done != null ? done.y() : height;
        for (Rect r : reserved) if (r.y() >= signhelper$editorRect().bottom()) lowest = Math.min(lowest, r.y());
        signhelper$doneTop = lowest;
        List<Rect> obstacles = new ArrayList<>(reserved);
        if (done != null) obstacles.add(done);

        Rect editor = signhelper$editorRect();
        // Vanilla draws the title centered at y40 (centeredText, 9 px tall).
        int titleW = font.width(getTitle()) + 4;
        Rect title = new Rect(width / 2 - titleW / 2, 40, titleW, 9);
        Layout.Result lay = Layout.compute(width, height, editor, obstacles, title);

        signhelper$editor = editor;
        // Popups from before a resize point at stale rects.
        signhelper$dialog = null;
        signhelper$grid = null;

        // Drawn from a HEAD hook, so it sits under every widget including Done and other mods' widgets.
        signhelper$backdrop = lay.backdrop();

        TemplateDialog.Host templates = this::signhelper$openTemplate;
        signhelper$saved = new SavedPanel(lay.saved(), font, signhelper$session, templates, signhelper$query);
        signhelper$saved.search().setResponder(q -> signhelper$query = q);
        signhelper$saved.addTo(w -> addRenderableWidget(w));

        signhelper$copy = Button.builder(Component.literal("Save sign"), b -> signhelper$session.saveCurrent())
            .bounds(lay.copyButton().x(), lay.copyButton().y(), lay.copyButton().w(), lay.copyButton().h())
            .build();
        addRenderableWidget(signhelper$copy);
        signhelper$recentStack = new SignCardStack(lay.recent(), font, "Recent", true, "Finish a sign to fill this.",
            () -> SignHelperClient.history().recent(), false, signhelper$session, templates);
        addRenderableWidget(signhelper$recentStack);
        signhelper$saved.stack().setBlocked(signhelper$blocked());
        signhelper$recentStack.setBlocked(signhelper$blocked());

        if (lay.preview().w() > 0) {
            Vector3fc scale = getSignTextScale();
            addRenderableWidget(new PreviewWidget(lay.preview(), font, new PreviewWidget.Source(
                editor, getSignYOffset(), scale.x(), scale.y(), sign.getTextLineHeight(), textColor, width,
                this::extractSignBackground, () -> messages)));
        }
        signhelper$toolbar = new FormatToolbar(lay.toolbar(), font, signhelper$session, this::signhelper$toggleEmoji);
        addRenderableWidget(signhelper$toolbar);

        // Popups are not children: their keys and clicks come from the Fabric screen events below, so nothing
        // else in the screen can take them. They draw from the TAIL hook, above the sign board vanilla draws last.
        signhelper$preview = lay.preview();

        // Fabric recreates the per-screen events on every init (resize, GUI scale), so register each time.
        signhelper$registerSearchInput();
    }

    @Unique
    private java.util.function.BiPredicate<Integer, Integer> signhelper$blocked() {
        return (x, y) -> (signhelper$dialog != null && signhelper$dialog.rect().contains(x, y))
            || (signhelper$grid != null && signhelper$grid.rect().contains(x, y));
    }

    @Unique
    private void signhelper$openTemplate(SignEntry template, Predicate<Map<String, String>> submit) {
        signhelper$grid = null;
        // Opens over the preview, right of the editor, so the sign being edited stays visible.
        Rect anchor = signhelper$preview.w() > 0 ? signhelper$preview : signhelper$editor;
        int minX = signhelper$editor.right() + Layout.BAR_GAP + Layout.BAR_W + Layout.GAP;
        signhelper$dialog = new TemplateDialog(font, Templates.names(template), anchor, minX, width, height, submit,
            () -> signhelper$dialog = null);
    }

    @Unique
    private void signhelper$toggleEmoji() {
        if (signhelper$grid != null) {
            signhelper$grid = null;
            return;
        }
        signhelper$dialog = null;
        if (signhelper$emojis == null) signhelper$emojis = FontGlyphs.emojis(font);
        signhelper$grid = new EmojiGrid(font, signhelper$emojis, signhelper$toolbar.emojiRect(),
            signhelper$editor.right() + Layout.BAR_GAP + Layout.BAR_W + Layout.GAP, signhelper$doneTop - 2, width, height, e -> {
            signhelper$session.insertText(e);
            signhelper$grid = null;
        });
    }

    @Unique
    private boolean signhelper$isHanging() {
        Object self = this;
        return self instanceof HangingSignEditScreen;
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
            // An open template dialog owns the keyboard (Esc closes it, Enter inserts). The emoji grid takes Esc only.
            if (signhelper$dialog != null) {
                signhelper$dialog.keyPressed(event);
                return false;
            }
            if (signhelper$grid != null && event.key() == InputConstants.KEY_ESCAPE) {
                signhelper$grid = null;
                return false;
            }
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
            if (signhelper$dialog != null) {
                signhelper$dialog.charTyped(event);
                return false;
            }
            var box = signhelper$saved == null ? null : signhelper$saved.search();
            if (box == null || !box.isFocused()) return true;
            box.charTyped(event);
            return false;
        });
        // Popups take their own clicks. A click outside the dialog closes it and is swallowed; outside the emoji grid it closes the grid and goes on.
        ScreenMouseEvents.allowMouseClick(this).register((screen, event) -> {
            if (signhelper$dialog != null) {
                // Inside or outside, the click ends here; an outside click only closes the dialog.
                if (!signhelper$dialog.mouseClicked(event)) signhelper$dialog = null;
                return false;
            }
            if (signhelper$grid != null) {
                if (signhelper$grid.mouseClicked(event.x(), event.y())) return false;
                // A click on the emoji button itself toggles in the toolbar, so leave the grid for it.
                if (!signhelper$toolbar.emojiRect().contains(event.x(), event.y())) signhelper$grid = null;
            }
            return true;
        });
        // The wheel over an open template dialog scrolls its field list and goes no further.
        ScreenMouseEvents.allowMouseScroll(this).register((screen, mx, my, sx, sy) ->
            signhelper$dialog == null || !signhelper$dialog.mouseScrolled(mx, my, sy));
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

    /** After the screen background, before the vanilla widgets. */
    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void signhelper$beforeRender(GuiGraphicsExtractor g, int mx, int my, float partial, CallbackInfo ci) {
        Rect b = signhelper$backdrop;
        if (b.w() > 0) g.fill(b.x(), b.y(), b.right(), b.bottom(), 0xB80A0A0E);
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
            signhelper$flash(g, width / 2 - half, top, width / 2 + half, bottom, 0xF5B83D, signhelper$session.filledAlpha(i));
            signhelper$flash(g, width / 2 - half, top, width / 2 + half, bottom, 0xE04040, signhelper$session.rejectedAlpha(i));
            signhelper$bar(g, i, (top + bottom) / 2);
        }
        if (signhelper$grid != null) signhelper$grid.extractRenderState(g, mx, my, partial);
        if (signhelper$dialog != null) signhelper$dialog.extractRenderState(g, mx, my, partial);
    }

    /** Width bar right of the editor line: used width against the sign's max line width, raw text with codes. */
    @Unique
    private void signhelper$bar(GuiGraphicsExtractor g, int i, int centerY) {
        double ratio = LineEdit.widthRatio(font.width(messages[i]), sign.getMaxTextLineWidth());
        int x = signhelper$editor.right() + Layout.BAR_GAP;
        int y = centerY - Layout.BAR_H / 2;
        g.fill(x, y, x + Layout.BAR_W, y + Layout.BAR_H, 0x1FFFFFFF);
        if (messages[i].isEmpty()) return;
        int fill = Math.clamp((int) Math.round(Layout.BAR_W * ratio), 1, Layout.BAR_W);
        g.fill(x, y, x + fill, y + Layout.BAR_H, LineEdit.barColor(ratio));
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
        SignHelperClient.history().recordFinished(new SignEntry(List.of(messages), woodType.name(), signhelper$isHanging()));
    }
}
