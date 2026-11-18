package dev.paraf0x.signhelper.ui;

/** Colors shared by all panels. One accent, one error color. */
final class Theme {
    static final int PANEL = 0xB0101010;
    static final int ROW = 0xFF2B2B2B;
    static final int ROW_HOVER = 0xFF3C3C3C;
    static final int LINE_BG = 0xFF121212;
    static final int LINE_BG_HOVER = 0xFF262626;
    /** Row background for lines whose first visible text is a dark color (&0, &1, &8 ...). */
    static final int LINE_BG_LIGHT = 0xFFB8B8B8;
    static final int LINE_BG_LIGHT_HOVER = 0xFFD0D0D0;
    static final int ACCENT = 0xFF4DA3FF;
    static final int ACCENT_FILL = 0x804DA3FF;
    static final int ERROR_FILL = 0x80E04040;
    static final int TEXT = 0xFFFFFFFF;
    static final int TEXT_DIM = 0xFF9A9A9A;
    /** Feedback highlight length in milliseconds. */
    static final long FLASH_MS = 220;

    private Theme() {}
}
