package dev.paraf0x.signhelper.ui;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CardStackLayoutTest {
    private static final int S = CardStackLayout.STEP, G = CardStackLayout.OPEN_GAP, H = CardStackLayout.CARD_H;

    @Test
    void noOpenCardUsesPlainSteps() {
        assertArrayEquals(new int[] {0, S, 2 * S, 3 * S}, CardStackLayout.tops(4, -1));
    }

    @Test
    void openCardPushesTheCardsBelowByTheOpenGap() {
        int[] t = CardStackLayout.tops(7, 2);
        for (int i = 0; i <= 2; i++) assertEquals(i * S, t[i], "card " + i);
        for (int i = 3; i < 7; i++) assertEquals(i * S + G, t[i], "card " + i);
    }

    @Test
    void openCardIsFullyVisibleAboveTheNextCard() {
        int[] t = CardStackLayout.tops(7, 2);
        assertEquals(true, t[2] + H <= t[3], "open card ends before the next card starts");
    }

    @Test
    void partialOpennessScalesThePush() {
        float[] t = CardStackLayout.tops(new float[] {0, 0.5f, 0, 0});
        assertEquals(0f, t[0]);
        assertEquals(S, t[1]);
        assertEquals(2 * S + G / 2f, t[2]);
        assertEquals(3 * S + G / 2f, t[3]);
    }

    @Test
    void twoCardsMidSwapPushBothWays() {
        float[] t = CardStackLayout.tops(new float[] {0.25f, 0.75f, 0});
        assertEquals(S + 0.25f * G, t[1], 1e-4);
        assertEquals(2 * S + G, t[2], 1e-4);
    }

    @Test
    void contentHeightCountsTheGapOnlyWhenACardBelowIsPushed() {
        assertEquals(3 * S + H, CardStackLayout.contentHeight(new float[] {0, 0, 0, 0}));
        assertEquals(3 * S + H + G, CardStackLayout.contentHeight(new float[] {1, 0, 0, 0}));
        assertEquals(3 * S + H, CardStackLayout.contentHeight(new float[] {0, 0, 0, 1}), "open last card pushes nothing");
        assertEquals(0f, CardStackLayout.contentHeight(new float[0]));
    }

    @Test
    void scrollClampsToContent() {
        assertEquals(0f, CardStackLayout.clampScroll(-10, 300, 100));
        assertEquals(200f, CardStackLayout.clampScroll(500, 300, 100));
        assertEquals(40f, CardStackLayout.clampScroll(40, 300, 100));
        assertEquals(0f, CardStackLayout.clampScroll(30, 80, 100), "content shorter than the view");
    }

    @Test
    void cardAtPicksTheTopmostCard() {
        float[] open = new float[7];
        open[2] = 1;
        // Card 1 shows from 17 to 34, card 2 (open) from 34 to 34 + CARD_H, card 3 starts at 3 * 17 + gap.
        assertEquals(-1, CardStackLayout.cardAt(open, -1));
        assertEquals(0, CardStackLayout.cardAt(open, 5));
        assertEquals(1, CardStackLayout.cardAt(open, S + 3));
        assertEquals(2, CardStackLayout.cardAt(open, 2 * S + 3));
        assertEquals(2, CardStackLayout.cardAt(open, 2 * S + H - 1));
        assertEquals(3, CardStackLayout.cardAt(open, 3 * S + G + 2));
        assertEquals(6, CardStackLayout.cardAt(open, 6 * S + G + H - 1));
        assertEquals(-1, CardStackLayout.cardAt(open, 6 * S + G + H));
    }

    @Test
    void restingCardsOverlapSoAnEarlierCardOnlyShowsItsStep() {
        float[] closed = new float[4];
        assertEquals(0, CardStackLayout.cardAt(closed, S - 1));
        assertEquals(1, CardStackLayout.cardAt(closed, S));
    }

    @Test
    void cardLineHitRowsAreAtLeastTwelvePixelsAndFitTheCard() {
        assertTrue(CardRenderer.PITCH >= 12, "pitch " + CardRenderer.PITCH);
        assertTrue(CardRenderer.PAD_TOP + 4 * CardRenderer.PITCH <= CardStackLayout.CARD_H);
        // A closed card (STEP visible) still shows its first line and hides the second.
        assertTrue(CardRenderer.PAD_TOP + CardRenderer.PITCH / 2f <= CardStackLayout.STEP);
        assertTrue(CardRenderer.PAD_TOP + CardRenderer.PITCH + CardRenderer.PITCH / 2f > CardStackLayout.STEP);
    }

    @Test
    void buttonsStayInsideTheWidgetAtEveryWidth() {
        for (int w = 40; w <= 300; w++) {
            int cw = CardStackLayout.cardW(w);
            int buttonsRight = CardStackLayout.SHIFT + cw + CardStackLayout.BTN_GAP + CardStackLayout.BTN;
            assertTrue(cw >= 1 && cw <= CardStackLayout.CARD_W, "width " + w);
            assertTrue(buttonsRight <= w, "width " + w);
        }
    }
}
