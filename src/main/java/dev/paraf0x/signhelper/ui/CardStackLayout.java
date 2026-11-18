package dev.paraf0x.signhelper.ui;

/**
 * Vertical geometry of an overlapping stack of sign cards. Pure numbers, no Minecraft types.
 * Card i rests at {@code i * STEP}. Each card j above it adds {@code OPEN_GAP * open[j]} so an open card
 * is fully visible before the next card begins. {@code open[j]} is 0 (closed) to 1 (open) and moves with the animation.
 */
public final class CardStackLayout {
    /** One card step: the first line of a card shows fully. */
    public static final int STEP = 17;
    public static final int CARD_W = 104;
    public static final int CARD_H = 52;
    /** Extra push below an open card; STEP + OPEN_GAP is just above CARD_H so the open card is whole. */
    public static final int OPEN_GAP = 36;
    /** Sideways shift of an open card. */
    public static final int SHIFT = 9;

    /** Star and brush button size and their gap to the card. */
    public static final int BTN = 14;
    public static final int BTN_GAP = 2;

    private CardStackLayout() {}

    /** Card width that leaves room for the shift and the buttons inside a widget of {@code widgetW}. */
    public static int cardW(int widgetW) {
        return Math.clamp(widgetW - SHIFT - BTN - BTN_GAP, 1, CARD_W);
    }

    /** Top of every card in content coordinates. */
    public static float[] tops(float[] open) {
        float[] t = new float[open.length];
        float push = 0;
        for (int i = 0; i < open.length; i++) {
            t[i] = i * STEP + push;
            push += OPEN_GAP * open[i];
        }
        return t;
    }

    /** Resting tops for {@code count} cards with card {@code openIndex} fully open (-1 for none). */
    public static int[] tops(int count, int openIndex) {
        float[] open = new float[count];
        if (openIndex >= 0 && openIndex < count) open[openIndex] = 1;
        float[] f = tops(open);
        int[] out = new int[count];
        for (int i = 0; i < count; i++) out[i] = Math.round(f[i]);
        return out;
    }

    public static float contentHeight(float[] open) {
        if (open.length == 0) return 0;
        float[] t = tops(open);
        return t[t.length - 1] + CARD_H;
    }

    public static float clampScroll(float scroll, float contentHeight, float viewHeight) {
        return Math.clamp(scroll, 0, Math.max(0, contentHeight - viewHeight));
    }

    /** The topmost card (later cards cover earlier ones) that contains content row {@code y}, or -1. */
    public static int cardAt(float[] open, float y) {
        float[] t = tops(open);
        for (int i = t.length - 1; i >= 0; i--) {
            if (y >= t[i] && y < t[i] + CARD_H) return i;
        }
        return -1;
    }
}
