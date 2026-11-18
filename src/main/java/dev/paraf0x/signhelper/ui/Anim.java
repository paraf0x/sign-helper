package dev.paraf0x.signhelper.ui;

import java.util.function.LongSupplier;

/**
 * One value that moves to a target over 220 ms with an ease-out curve. The value comes from elapsed
 * milliseconds on the clock, so a slow frame rate changes how many frames show the motion, not how long it takes.
 */
public final class Anim {
    public static final long DURATION_MS = 220;

    private final LongSupplier clockMs;
    private float from, to;
    private long start;

    public Anim(LongSupplier clockMs) {
        this.clockMs = clockMs;
    }

    public Anim() {
        this(() -> System.nanoTime() / 1_000_000L);
    }

    /** 1 - (1 - t)^3 for t in 0..1. */
    public static double easeOut(double t) {
        double u = 1 - Math.clamp(t, 0, 1);
        return 1 - u * u * u;
    }

    private double progress() {
        return Math.clamp((clockMs.getAsLong() - start) / (double) DURATION_MS, 0, 1);
    }

    public float value() {
        if (from == to) return to;
        return (float) (from + (to - from) * easeOut(progress()));
    }

    public float target() { return to; }

    public boolean isRunning() { return from != to && progress() < 1; }

    /** Moves from the current value to {@code t}. Setting the target it already has changes nothing. */
    public void setTarget(float t) {
        if (t == to) return;
        from = value();
        to = t;
        start = clockMs.getAsLong();
    }

    /** Jumps to {@code v} without motion. */
    public void snap(float v) {
        from = to = v;
    }
}
