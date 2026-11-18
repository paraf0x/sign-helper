package dev.paraf0x.signhelper.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AnimTest {
    private long now;

    private Anim anim() { return new Anim(() -> now); }

    @Test
    void easeOutIsFastFirstAndSlowAtTheEnd() {
        assertEquals(0.0, Anim.easeOut(0), 1e-9);
        assertEquals(1.0, Anim.easeOut(1), 1e-9);
        assertEquals(0.875, Anim.easeOut(0.5), 1e-9);
        assertTrue(Anim.easeOut(0.25) > 0.25);
    }

    @Test
    void movesToTheTargetOver220Milliseconds() {
        Anim a = anim();
        a.setTarget(1);
        assertEquals(0f, a.value());
        now = 110;
        assertEquals(0.875f, a.value(), 1e-6);
        assertTrue(a.isRunning());
        now = 220;
        assertEquals(1f, a.value());
        assertFalse(a.isRunning());
    }

    @Test
    void timeNotFramesDecideTheValue() {
        Anim a = anim();
        a.setTarget(1);
        now = 50;
        float first = a.value();
        assertEquals(first, a.value(), "asking twice at the same time gives the same value");
    }

    @Test
    void retargetingStartsFromTheCurrentValue() {
        Anim a = anim();
        a.setTarget(1);
        now = 110;
        float mid = a.value();
        a.setTarget(0);
        assertEquals(mid, a.value(), 1e-6);
        now = 330;
        assertEquals(0f, a.value());
    }

    @Test
    void sameTargetDoesNotRestart() {
        Anim a = anim();
        a.setTarget(1);
        now = 100;
        a.setTarget(1);
        now = 220;
        assertEquals(1f, a.value());
    }
}
