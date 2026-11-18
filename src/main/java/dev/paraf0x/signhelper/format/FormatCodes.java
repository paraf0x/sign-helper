package dev.paraf0x.signhelper.format;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/** Parses {@code &} color and style codes (0-9, a-f, k-o, r; case-insensitive, no hex). */
public final class FormatCodes {
    /** A palette entry. {@code rgb} is -1 for styles. */
    public record Code(char key, String label, int rgb) {}

    public static final List<Code> COLORS;
    public static final List<Code> STYLES;

    private static final String[] COLOR_NAMES = {
        "black", "dark blue", "dark green", "dark aqua", "dark red", "dark purple", "gold", "gray",
        "dark gray", "blue", "green", "aqua", "red", "light purple", "yellow", "white"};
    private static final String[] STYLE_NAMES = {
        "obfuscated", "bold", "strikethrough", "underline", "italic", "reset"};

    static {
        List<Code> colors = new ArrayList<>();
        String keys = "0123456789abcdef";
        for (int i = 0; i < keys.length(); i++) {
            char k = keys.charAt(i);
            int rgb = Style.EMPTY.applyLegacyFormat(ChatFormatting.getByCode(k)).getColor().getValue();
            colors.add(new Code(k, COLOR_NAMES[i], rgb));
        }
        List<Code> styles = new ArrayList<>();
        String styleKeys = "klmnor";
        for (int i = 0; i < styleKeys.length(); i++) {
            styles.add(new Code(styleKeys.charAt(i), STYLE_NAMES[i], -1));
        }
        COLORS = List.copyOf(colors);
        STYLES = List.copyOf(styles);
    }

    private FormatCodes() {}

    /** Returns the formatting for the char after {@code &}, or null if it is not a known code. */
    private static ChatFormatting lookup(char c) {
        return ChatFormatting.getByCode(Character.toLowerCase(c));
    }

    /** True if {@code c} is a code letter after {@code &}. */
    public static boolean isCode(char c) {
        return lookup(c) != null;
    }

    /** The run of known codes at the start of {@code raw}, as typed. */
    public static String leadingCodes(String raw) {
        int i = 0;
        while (i + 1 < raw.length() && raw.charAt(i) == '&' && isCode(raw.charAt(i + 1))) i += 2;
        return raw.substring(0, i);
    }

    /** The run of known codes at the end of {@code raw}, as typed. */
    public static String trailingCodes(String raw) {
        int i = raw.length();
        while (i >= 2 && raw.charAt(i - 2) == '&' && isCode(raw.charAt(i - 1))) i -= 2;
        return raw.substring(i);
    }

    /** Removes all known codes. A lone {@code &} or an unknown code stays as typed. */
    public static String strip(String raw) {
        StringBuilder out = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '&' && i + 1 < raw.length() && lookup(raw.charAt(i + 1)) != null) {
                i++;
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    /** Builds a component with one styled segment per run of text between codes. */
    public static Component toComponent(String raw) {
        MutableComponent root = Component.empty();
        Style style = Style.EMPTY;
        StringBuilder run = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            ChatFormatting f = (c == '&' && i + 1 < raw.length()) ? lookup(raw.charAt(i + 1)) : null;
            if (f == null) {
                run.append(c);
                continue;
            }
            i++;
            if (!run.isEmpty()) {
                root.append(Component.literal(run.toString()).setStyle(style));
                run.setLength(0);
            }
            // Legacy rules: a color code clears styles, a style code adds, reset clears all.
            style = style.applyLegacyFormat(f);
        }
        if (!run.isEmpty()) {
            root.append(Component.literal(run.toString()).setStyle(style));
        }
        return root;
    }
}
