package dev.paraf0x.signhelper.ui;

import dev.paraf0x.signhelper.SignHelperClient;
import dev.paraf0x.signhelper.edit.Templates;
import dev.paraf0x.signhelper.history.SignEntry;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * A scrolling stack of overlapping sign cards, each in the wood of the sign it came from. Hovering a card pulls
 * it out sideways and pushes the cards below it down over 220 ms; leaving the stack slides it back. Only the open card
 * has buttons: star (all cards), brush (saved cards) and insert-all (all cards). A click on a line of the open card
 * inserts that line, a click on the insert-all button or on the card padding inserts the whole sign. Cards with {@code {name}} placeholders ask for the values first.
 */
public final class SignCardStack extends AbstractWidget {
    private static final int TITLE_H = 12;
    private static final int BTN = CardStackLayout.BTN;
    private static final int BTN_GAP = CardStackLayout.BTN_GAP;

    private final Font font;
    private final String title;
    private final boolean showTitle;
    private final String emptyText;
    private final Supplier<List<SignEntry>> source;
    private final boolean savedStack;
    private final SignActions actions;
    private final TemplateDialog.Host templates;
    private final List<Anim> anims = new ArrayList<>();
    private float scroll;
    private int openTarget = -1;
    private int knownCount = -1;
    /** True when a popup covers the given point; the stack ignores the mouse there. */
    private BiPredicate<Integer, Integer> blocked = (x, y) -> false;

    public SignCardStack(Rect r, Font font, String title, boolean showTitle, String emptyText,
                         Supplier<List<SignEntry>> source, boolean savedStack, SignActions actions,
                         TemplateDialog.Host templates) {
        super(r.x(), r.y(), r.w(), r.h(), Component.literal(title));
        this.font = font;
        this.title = title;
        this.showTitle = showTitle;
        this.emptyText = emptyText;
        this.source = source;
        this.savedStack = savedStack;
        this.actions = actions;
        this.templates = templates;
    }

    public void setBlocked(BiPredicate<Integer, Integer> blocked) { this.blocked = blocked; }

    private int viewTop() { return getY() + (showTitle ? TITLE_H : 0); }

    private int viewHeight() { return Math.max(0, getHeight() - (showTitle ? TITLE_H : 0)); }

    private int cardW() {
        return CardStackLayout.cardW(getWidth());
    }

    /** Anims follow the list; a list that changed size closes everything. */
    private void sync(int count) {
        if (count == knownCount) return;
        knownCount = count;
        anims.clear();
        for (int i = 0; i < count; i++) anims.add(new Anim());
        openTarget = -1;
    }

    private float[] open() {
        float[] o = new float[anims.size()];
        for (int i = 0; i < o.length; i++) o[i] = anims.get(i).value();
        return o;
    }

    private void retarget(int idx) {
        if (idx == openTarget) return;
        openTarget = idx;
        for (int i = 0; i < anims.size(); i++) anims.get(i).setTarget(i == idx ? 1f : 0f);
    }

    private boolean inside(int mx, int my) {
        return mx >= getX() && mx < getX() + getWidth() && my >= getY() && my < getY() + getHeight()
            && !blocked.test(mx, my);
    }

    private Rect starRect(int cardX, int cardTop) {
        return new Rect(cardX + cardW() + BTN_GAP, cardTop + 3, BTN, BTN);
    }

    private Rect brushRect(int cardX, int cardTop) {
        return new Rect(cardX + cardW() + BTN_GAP, cardTop + 3 + BTN + BTN_GAP, BTN, BTN);
    }

    /** Third slot on saved cards, second slot on recent cards, so it never overlaps star or brush. */
    private Rect insertRect(int cardX, int cardTop) {
        int slot = savedStack ? 2 : 1;
        return new Rect(cardX + cardW() + BTN_GAP, cardTop + 3 + slot * (BTN + BTN_GAP), BTN, BTN);
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        List<SignEntry> list = source.get();
        sync(list.size());
        int x = getX();
        if (showTitle) g.text(font, title, x + 2, getY() + 2, Theme.TEXT_DIM);
        if (list.isEmpty()) {
            int ty = viewTop() + 2;
            for (FormattedCharSequence l : font.split(Component.literal(emptyText), getWidth() - 4)) {
                g.text(font, l, x + 2, ty, Theme.TEXT_DIM);
                ty += font.lineHeight + 1;
            }
            return;
        }

        int top = viewTop(), vh = viewHeight(), cw = cardW();
        float[] open = open();
        if (inside(mx, my)) {
            int idx = CardStackLayout.cardAt(open, my - top + scroll);
            if (idx >= 0) retarget(idx);
        } else {
            retarget(-1);
        }
        open = open();
        scroll = CardStackLayout.clampScroll(scroll, CardStackLayout.contentHeight(open), vh);
        float[] tops = CardStackLayout.tops(open);
        int hover = inside(mx, my) ? CardStackLayout.cardAt(open, my - top + scroll) : -1;

        g.enableScissor(x, top, x + getWidth(), top + vh);
        for (int i = 0; i < list.size(); i++) {
            int cy = top + Math.round(tops[i] - scroll);
            if (cy + CardStackLayout.CARD_H < top || cy > top + vh) continue;
            int cx = x + Math.round(CardStackLayout.SHIFT * open[i]);
            // Soft shadow above the edge so overlapping cards read as a pile; bigger on the open card.
            int spread = 1 + Math.round(2 * open[i]);
            g.fill(cx - 1, cy - spread, cx + cw + 1, cy, 0x40000000);
            if (open[i] > 0.01f) g.fill(cx + 2, cy + 2, cx + cw + spread, cy + CardStackLayout.CARD_H + spread, Theme.fade(0x55000000, open[i]));
            SignEntry e = list.get(i);
            float visible = i + 1 < tops.length ? tops[i + 1] - tops[i] : CardStackLayout.CARD_H;
            CardRenderer.draw(g, font, e, cx, cy, cw, CardStackLayout.CARD_H, visible);
            if (i == hover && open[i] > 0.9f) {
                int li = lineAt(my - cy);
                if (li >= 0 && mx >= cx && mx < cx + cw && !e.lines().get(li).isBlank()) {
                    int ly = cy + CardRenderer.PAD_TOP + li * CardRenderer.PITCH;
                    g.fill(cx + 2, ly, cx + cw - 2, ly + CardRenderer.PITCH, 0x33000000);
                }
            }
            if (open[i] > 0.05f) drawButtons(g, e, cx, cy, open[i], mx, my);
        }
        g.disableScissor();
        drawScrollbar(g, open);
    }

    private void drawButtons(GuiGraphicsExtractor g, SignEntry e, int cx, int cy, float o, int mx, int my) {
        Rect star = starRect(cx, cy);
        boolean saved = SignHelperClient.history().isSaved(e);
        boolean overStar = star.contains(mx, my);
        g.fill(star.x(), star.y(), star.right(), star.bottom(), Theme.fade(overStar ? Theme.BUTTON_HOVER : Theme.BUTTON, o));
        int starColor = saved ? Theme.ACCENT : overStar ? Theme.TEXT : Theme.TEXT_DIM;
        String glyph = saved ? "★" : "☆";
        g.text(font, glyph, star.x() + (BTN - font.width(glyph)) / 2, star.y() + (BTN - font.lineHeight) / 2 + 1,
            Theme.fade(starColor, o));
        if (overStar && o > 0.9f) g.setTooltipForNextFrame(font, Component.literal(saved ? "Remove from saved" : "Save sign"), mx, my);
        Rect all = insertRect(cx, cy);
        boolean overAll = all.contains(mx, my);
        g.fill(all.x(), all.y(), all.right(), all.bottom(), Theme.fade(overAll ? Theme.BUTTON_HOVER : Theme.BUTTON, o));
        int allInk = Theme.fade(overAll ? Theme.TEXT : Theme.TEXT_DIM, o);
        // Down arrow onto a bar: stem, three-step head, accent bar.
        g.fill(all.x() + 6, all.y() + 2, all.x() + 8, all.y() + 7, allInk);
        for (int k = 0; k < 4; k++) g.fill(all.x() + 3 + k, all.y() + 6 + k, all.x() + 11 - k, all.y() + 7 + k, allInk);
        g.fill(all.x() + 3, all.y() + 11, all.x() + 11, all.y() + 12, Theme.fade(Theme.ACCENT, o));
        if (overAll && o > 0.9f) g.setTooltipForNextFrame(font, Component.literal("Insert whole sign"), mx, my);
        if (!savedStack) return;
        Rect brush = brushRect(cx, cy);
        boolean overBrush = brush.contains(mx, my);
        g.fill(brush.x(), brush.y(), brush.right(), brush.bottom(), Theme.fade(overBrush ? Theme.BUTTON_HOVER : Theme.BUTTON, o));
        int ink = Theme.fade(overBrush ? Theme.TEXT : Theme.TEXT_DIM, o);
        // Brush: handle running from top right to bottom left, bristles at the end.
        for (int k = 0; k < 6; k++) g.fill(brush.x() + 9 - k, brush.y() + 2 + k, brush.x() + 11 - k, brush.y() + 4 + k, ink);
        g.fill(brush.x() + 2, brush.y() + 8, brush.x() + 6, brush.y() + 12, Theme.fade(Theme.ACCENT, o));
        if (overBrush && o > 0.9f) g.setTooltipForNextFrame(font, Component.literal("Apply this style to the open sign"), mx, my);
    }

    /** Line index under the card-relative y, or -1. */
    private static int lineAt(int relY) {
        int li = Math.floorDiv(relY - CardRenderer.PAD_TOP, CardRenderer.PITCH);
        return li >= 0 && li < SignEntry.LINES ? li : -1;
    }

    private void drawScrollbar(GuiGraphicsExtractor g, float[] open) {
        float content = CardStackLayout.contentHeight(open);
        int vh = viewHeight();
        if (content <= vh) return;
        int barH = Math.max(12, Math.round(vh * vh / content));
        float maxScroll = content - vh;
        int barY = viewTop() + Math.round((vh - barH) * (scroll / maxScroll));
        int bx = getX() + getWidth() - 2;
        g.fill(bx, barY, bx + 2, barY + barH, 0x60FFFFFF);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (!isMouseOver(mx, my) || blocked.test((int) mx, (int) my)) return false;
        scroll = CardStackLayout.clampScroll((float) (scroll - sy * 14), CardStackLayout.contentHeight(open()), viewHeight());
        return true;
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        if (blocked.test(mx, my) || my < viewTop() || my >= viewTop() + viewHeight()) return;
        List<SignEntry> list = source.get();
        sync(list.size());
        float[] open = open();
        float[] tops = CardStackLayout.tops(open);
        int idx = CardStackLayout.cardAt(open, my - viewTop() + scroll);
        if (idx < 0) return;
        SignEntry e = list.get(idx);
        int cx = getX() + Math.round(CardStackLayout.SHIFT * open[idx]);
        int cy = viewTop() + Math.round(tops[idx] - scroll);
        if (open[idx] > 0.5f) {
            if (starRect(cx, cy).contains(mx, my)) {
                var h = SignHelperClient.history();
                if (h.isSaved(e)) h.unsave(e);
                else h.save(e);
                click();
                return;
            }
            if (insertRect(cx, cy).contains(mx, my)) {
                insertAll(e);
                click();
                return;
            }
            if (savedStack && brushRect(cx, cy).contains(mx, my)) {
                actions.applyStyle(e);
                click();
                return;
            }
        }
        if (mx < cx || mx >= cx + cardW()) return;
        int li = lineAt(my - cy);
        if (li >= 0 && !e.lines().get(li).isBlank()) insertLine(e, li);
        else insertAll(e);
        click();
    }

    private void insertAll(SignEntry e) {
        if (Templates.isTemplate(e)) templates.open(e, values -> actions.insertEntry(Templates.fill(e, values)));
        else actions.insertEntry(e);
    }

    private void insertLine(SignEntry e, int li) {
        String raw = e.lines().get(li);
        SignEntry one = new SignEntry(List.of(raw), e.wood(), e.hanging());
        if (Templates.isTemplate(one)) {
            templates.open(one, values -> actions.insertLine(Templates.fill(one, values).lines().get(0)));
        } else {
            actions.insertLine(raw);
        }
    }

    private static void click() {
        playButtonClickSound(Minecraft.getInstance().getSoundManager());
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out) {
        defaultButtonNarrationText(out);
    }
}
