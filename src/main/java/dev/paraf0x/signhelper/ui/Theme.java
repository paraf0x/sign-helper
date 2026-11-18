package dev.paraf0x.signhelper.ui;

/** Colors shared by all panels. One accent (amber), one error color. */
final class Theme {
    /** Dark backdrop behind both stacks, about 72 % of #0a0a0e. */
    static final int BACKDROP = 0xB80A0A0E;
    /** Small buttons and popups. */
    static final int BUTTON = 0xE60A0A0E;
    static final int BUTTON_HOVER = 0xF01E1E28;
    static final int POPUP = 0xF20A0A0E;
    static final int UNDERLINE = 0x2EFFFFFF;
    static final int ACCENT = 0xFFF5B83D;
    static final int ACCENT_RGB = 0xF5B83D;
    static final int ERROR_RGB = 0xE04040;
    static final int TEXT = 0xFFECECF1;
    static final int TEXT_DIM = 0xFF9A9AA6;
    /** Base color of sign text, as the vanilla sign draws black text. */
    static final int SIGN_TEXT = 0xFF000000;
    /** Feedback highlight length in milliseconds. */
    static final long FLASH_MS = Anim.DURATION_MS;

    private Theme() {}

    /** {@code argb} with its alpha scaled by {@code f} (0..1). */
    static int fade(int argb, float f) {
        int a = Math.round((argb >>> 24) * Math.clamp(f, 0f, 1f));
        return (a << 24) | (argb & 0xFFFFFF);
    }
}
