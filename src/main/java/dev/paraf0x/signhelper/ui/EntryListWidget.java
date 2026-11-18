package dev.paraf0x.signhelper.ui;

import dev.paraf0x.signhelper.SignHelperClient;
import dev.paraf0x.signhelper.format.FormatCodes;
import dev.paraf0x.signhelper.history.SignEntry;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Scrolling list of sign entries. The name row inserts all four lines, each small row below it
 * inserts that one line, the star on the name row saves or unsaves the entry.
 */
public final class EntryListWidget extends AbstractWidget {
    private static final int TITLE_H = 12;
    private static final int NAME_H = 16;
    private static final int LINE_H = 12;
    private static final int ENTRY_GAP = 3;
    private static final int STAR_W = 18;

    private final Font font;
    private final String title;
    private final String emptyText;
    private final Supplier<List<SignEntry>> source;
    private final SignActions actions;
    private double scroll;

    public EntryListWidget(Rect r, Font font, String title, String emptyText,
                           Supplier<List<SignEntry>> source, SignActions actions) {
        super(r.x(), r.y(), r.w(), r.h(), Component.literal(title));
        this.font = font;
        this.title = title;
        this.emptyText = emptyText;
        this.source = source;
        this.actions = actions;
    }

    private enum Kind { NAME, LINE }

    /** One clickable row in content coordinates (0 = top of the scrolled area). */
    private record Row(Kind kind, SignEntry entry, int lineIndex, int y, int h) {}

    private List<Row> rows() {
        List<Row> out = new ArrayList<>();
        int y = 0;
        for (SignEntry e : source.get()) {
            out.add(new Row(Kind.NAME, e, -1, y, NAME_H));
            y += NAME_H;
            for (int i = 0; i < SignEntry.LINES; i++) {
                if (e.lines().get(i).isBlank()) continue;
                out.add(new Row(Kind.LINE, e, i, y, LINE_H));
                y += LINE_H;
            }
            y += ENTRY_GAP;
        }
        return out;
    }

    private int viewTop() { return getY() + TITLE_H; }

    private int viewHeight() { return Math.max(0, getHeight() - TITLE_H); }

    private double maxScroll(List<Row> rows) {
        if (rows.isEmpty()) return 0;
        Row last = rows.get(rows.size() - 1);
        return Math.max(0, last.y() + last.h() - viewHeight());
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        g.fill(x, y, x + w, y + h, Theme.PANEL);
        g.text(font, title, x + 4, y + 2, Theme.TEXT_DIM);
        List<Row> rows = rows();
        scroll = Math.clamp(scroll, 0, maxScroll(rows));
        if (rows.isEmpty()) {
            g.text(font, emptyText, x + 4, viewTop() + 4, Theme.TEXT_DIM);
            return;
        }
        g.enableScissor(x, viewTop(), x + w, viewTop() + viewHeight());
        for (Row r : rows) {
            int ry = viewTop() + r.y() - (int) scroll;
            if (ry + r.h() < viewTop() || ry > viewTop() + viewHeight()) continue;
            boolean hover = mx >= x && mx < x + w && my >= Math.max(ry, viewTop())
                && my < Math.min(ry + r.h(), viewTop() + viewHeight());
            if (r.kind() == Kind.NAME) drawName(g, r.entry(), x, ry, w, mx, hover);
            else drawLine(g, r.entry().lines().get(r.lineIndex()), x, ry, w, hover);
        }
        g.disableScissor();
        drawScrollbar(g, rows);
    }

    private void drawName(GuiGraphicsExtractor g, SignEntry e, int x, int y, int w, int mx, boolean hover) {
        g.fill(x + 1, y, x + w - 1, y + NAME_H - 1, hover ? Theme.ROW_HOVER : Theme.ROW);
        boolean saved = SignHelperClient.history().isSaved(e);
        int room = w - STAR_W - 8;
        String name = e.name();
        if (font.width(name) > room) name = font.plainSubstrByWidth(name, room - font.width("...")) + "...";
        g.text(font, name, x + 5, y + (NAME_H - font.lineHeight) / 2, Theme.TEXT);
        boolean overStar = hover && mx >= x + w - STAR_W;
        int starColor = saved ? Theme.ACCENT : overStar ? Theme.TEXT : Theme.TEXT_DIM;
        g.text(font, saved ? "★" : "☆", x + w - STAR_W + 4, y + (NAME_H - font.lineHeight) / 2, starColor);
    }

    private void drawLine(GuiGraphicsExtractor g, String raw, int x, int y, int w, boolean hover) {
        boolean light = isDark(firstVisibleColor(raw));
        int bg = light ? (hover ? Theme.LINE_BG_LIGHT_HOVER : Theme.LINE_BG_LIGHT) : (hover ? Theme.LINE_BG_HOVER : Theme.LINE_BG);
        g.fill(x + 1, y, x + w - 1, y + LINE_H - 1, bg);
        g.text(font, FormatCodes.toComponent(raw), x + 5, y + (LINE_H - font.lineHeight) / 2, 0xFFFFFFFF);
    }

    /** Color (rgb) of the first visible character of a raw line, or -1 for the default text color. */
    static int firstVisibleColor(String raw) {
        int rgb = -1;
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '&' && i + 1 < raw.length()) {
                char k = Character.toLowerCase(raw.charAt(i + 1));
                if (k == 'r') rgb = -1;
                for (FormatCodes.Code code : FormatCodes.COLORS) if (code.key() == k) rgb = code.rgb();
                if ("0123456789abcdefklmnor".indexOf(k) >= 0) { i++; continue; }
            }
            if (!Character.isWhitespace(c)) return rgb;
        }
        return -1;
    }

    /** True when the color has too little contrast against the dark row (relative luminance below 0.15). */
    static boolean isDark(int rgb) {
        if (rgb < 0) return false;
        double l = 0.2126 * lin(rgb >> 16 & 0xFF) + 0.7152 * lin(rgb >> 8 & 0xFF) + 0.0722 * lin(rgb & 0xFF);
        return l < 0.15;
    }

    private static double lin(int v) {
        double c = v / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private void drawScrollbar(GuiGraphicsExtractor g, List<Row> rows) {
        double max = maxScroll(rows);
        if (max <= 0) return;
        int total = (int) (max + viewHeight());
        int barH = Math.max(12, viewHeight() * viewHeight() / total);
        int barY = viewTop() + (int) ((viewHeight() - barH) * (scroll / max));
        int bx = getX() + getWidth() - 2;
        g.fill(bx, barY, bx + 2, barY + barH, 0xA0FFFFFF);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (!isMouseOver(mx, my)) return false;
        scroll = Math.clamp(scroll - sy * 14, 0, maxScroll(rows()));
        return true;
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        if (event.y() < viewTop() || event.y() >= viewTop() + viewHeight()) return;
        double cy = event.y() - viewTop() + scroll;
        for (Row r : rows()) {
            if (cy < r.y() || cy >= r.y() + r.h()) continue;
            if (r.kind() == Kind.LINE) {
                actions.insertLine(r.entry().lines().get(r.lineIndex()));
            } else if (event.x() >= getX() + getWidth() - STAR_W) {
                var h = SignHelperClient.history();
                if (h.isSaved(r.entry())) h.unsave(r.entry());
                else h.save(r.entry());
            } else {
                actions.insertEntry(r.entry());
            }
            playButtonClickSound(Minecraft.getInstance().getSoundManager());
            return;
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out) {
        defaultButtonNarrationText(out);
    }
}
