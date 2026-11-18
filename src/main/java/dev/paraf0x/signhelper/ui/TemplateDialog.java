package dev.paraf0x.signhelper.ui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.paraf0x.signhelper.history.SignEntry;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Small dark panel, placed from {@code minX} on so it stays off the editor when there is room, with one text field per placeholder name. It is not a screen child: it owns the keyboard
 * while it is open, the same rule as the search box, and the sign screen routes its keys and clicks here.
 * Enter or the Insert button hands the values to {@code submit}; when that returns false (a line too wide) the
 * dialog stays open. Esc closes it. When there are more fields than fit the screen height, the field list scrolls
 * (mouse wheel, Tab) and the header and the Insert button stay in place.
 */
public final class TemplateDialog implements Renderable {
    /** Opens the dialog for a template entry; {@code submit} gets the values and says whether the insert worked. */
    public interface Host {
        void open(SignEntry template, Predicate<Map<String, String>> submit);
    }

    private static final int W = 160;
    private static final int PAD = 6;
    private static final int HEADER_H = 14;
    private static final int ROW_H = 20;
    private static final int FIELD_H = 14;
    private static final int BUTTON_W = 56;
    private static final int BUTTON_H = 16;

    private final Font font;
    private final List<String> names;
    private final List<EditBox> boxes = new ArrayList<>();
    private final Predicate<Map<String, String>> submit;
    private final Runnable close;
    private final Rect rect;
    private final Rect insert;
    private final int labelW;
    private final int visibleRows;
    private final int fieldsTop;
    private int firstRow;

    public TemplateDialog(Font font, List<String> names, Rect area, int minX, int screenW, int screenH,
                          Predicate<Map<String, String>> submit, Runnable close) {
        this.font = font;
        this.names = names;
        this.submit = submit;
        this.close = close;
        int maxLabel = 0;
        for (String n : names) maxLabel = Math.max(maxLabel, font.width(n));
        labelW = Math.min(60, maxLabel + 6);
        int chrome = PAD + HEADER_H + BUTTON_H + PAD;
        visibleRows = visibleRows(names.size(), screenH, chrome);
        int h = chrome + visibleRows * ROW_H;
        int x = Math.clamp(area.x() + area.w() / 2 - W / 2, 2, Math.max(2, screenW - W - 2));
        // Keep clear of the editor when the screen is wide enough for that.
        if (minX + W <= screenW - 2) x = Math.max(x, minX);
        int y = Math.clamp(area.y() + area.h() / 2 - h / 2, 2, Math.max(2, screenH - h - 2));
        rect = new Rect(x, y, W, h);
        insert = new Rect(rect.right() - PAD - BUTTON_W, rect.bottom() - PAD - BUTTON_H, BUTTON_W, BUTTON_H);
        fieldsTop = y + PAD + HEADER_H;
        for (String n : names) {
            EditBox box = new EditBox(font, x + PAD + labelW, fieldsTop + 1, W - 2 * PAD - labelW, FIELD_H, Component.literal(n));
            box.setBordered(false);
            box.setMaxLength(64);
            boxes.add(box);
        }
        if (!boxes.isEmpty()) boxes.get(0).setFocused(true);
        layoutRows();
    }

    /** Rows that fit between a 2 px screen margin and the header/button chrome, at least 1, at most {@code count}. */
    static int visibleRows(int count, int screenH, int chrome) {
        return Math.clamp((screenH - 4 - chrome) / ROW_H, 1, Math.max(1, count));
    }

    private boolean rowVisible(int i) { return i >= firstRow && i < firstRow + visibleRows; }

    private void layoutRows() {
        for (int i = 0; i < boxes.size(); i++) boxes.get(i).setY(fieldsTop + (i - firstRow) * ROW_H + 1);
    }

    private void scrollTo(int row) {
        firstRow = Math.clamp(row, 0, Math.max(0, boxes.size() - visibleRows));
        layoutRows();
    }

    /** Keeps the focused field in view. */
    private void reveal(int idx) {
        if (idx < firstRow) scrollTo(idx);
        else if (idx >= firstRow + visibleRows) scrollTo(idx - visibleRows + 1);
    }

    /** True when the wheel event is over the dialog and used up. */
    public boolean mouseScrolled(double mx, double my, double sy) {
        if (!rect.contains(mx, my)) return false;
        if (sy != 0) scrollTo(firstRow - (int) Math.signum(sy));
        return true;
    }

    public Rect rect() { return rect; }

    private int focusedIndex() {
        for (int i = 0; i < boxes.size(); i++) if (boxes.get(i).isFocused()) return i;
        return -1;
    }

    private void focus(int idx) {
        for (int i = 0; i < boxes.size(); i++) boxes.get(i).setFocused(i == idx);
        if (idx >= 0) reveal(idx);
    }

    private void trySubmit() {
        Map<String, String> values = new LinkedHashMap<>();
        for (int i = 0; i < names.size(); i++) values.put(names.get(i), boxes.get(i).getValue());
        if (submit.test(values)) close.run();
    }

    /** Handles one key press. The caller cancels the key for the sign either way. */
    public void keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == InputConstants.KEY_ESCAPE) {
            close.run();
        } else if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
            trySubmit();
        } else if (key == InputConstants.KEY_TAB && !boxes.isEmpty()) {
            int n = boxes.size();
            focus(Math.floorMod(focusedIndex() + (event.hasShiftDown() ? -1 : 1), n));
        } else {
            int f = focusedIndex();
            if (f >= 0) boxes.get(f).keyPressed(event);
        }
    }

    public void charTyped(CharacterEvent event) {
        int f = focusedIndex();
        if (f >= 0) boxes.get(f).charTyped(event);
    }

    /** True when the click landed on the dialog and is used up. */
    public boolean mouseClicked(MouseButtonEvent event) {
        if (!rect.contains(event.x(), event.y())) return false;
        if (insert.contains(event.x(), event.y())) {
            trySubmit();
            AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
            return true;
        }
        for (int i = firstRow; i < Math.min(boxes.size(), firstRow + visibleRows); i++) {
            EditBox b = boxes.get(i);
            if (event.x() >= b.getX() && event.x() < b.getX() + b.getWidth() && event.y() >= b.getY() - 2
                && event.y() < b.getY() + b.getHeight() + 3) {
                focus(i);
                b.mouseClicked(event, false);
                break;
            }
        }
        return true;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        g.fill(rect.x(), rect.y(), rect.right(), rect.bottom(), Theme.POPUP);
        g.text(font, "Fill in the template", rect.x() + PAD, rect.y() + PAD, Theme.TEXT_DIM);
        for (int i = firstRow; i < Math.min(boxes.size(), firstRow + visibleRows); i++) {
            EditBox b = boxes.get(i);
            g.text(font, font.plainSubstrByWidth(names.get(i), labelW - 4), rect.x() + PAD,
                b.getY() + (FIELD_H - font.lineHeight) / 2, Theme.TEXT_DIM);
            b.extractWidgetRenderState(g, mx, my, partial);
            int uy = b.getY() + b.getHeight() + 1;
            g.fill(b.getX() - 2, uy, b.getX() + b.getWidth(), uy + 1, b.isFocused() ? Theme.ACCENT : Theme.UNDERLINE);
        }
        if (boxes.size() > visibleRows) {
            int trackH = visibleRows * ROW_H;
            int barH = Math.max(12, trackH * visibleRows / boxes.size());
            int barY = fieldsTop + Math.round((trackH - barH) * (firstRow / (float) (boxes.size() - visibleRows)));
            g.fill(rect.right() - 3, barY, rect.right() - 1, barY + barH, 0x60FFFFFF);
        }
        boolean over = insert.contains(mx, my);
        g.fill(insert.x(), insert.y(), insert.right(), insert.bottom(), over ? Theme.BUTTON_HOVER : Theme.BUTTON);
        g.outline(insert.x(), insert.y(), insert.w(), insert.h(), Theme.ACCENT);
        g.text(font, "Insert", insert.x() + (insert.w() - font.width("Insert")) / 2,
            insert.y() + (insert.h() - font.lineHeight) / 2 + 1, Theme.ACCENT);
    }
}
