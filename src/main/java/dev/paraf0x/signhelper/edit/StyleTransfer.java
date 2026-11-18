package dev.paraf0x.signhelper.edit;

import dev.paraf0x.signhelper.format.FormatCodes;
import dev.paraf0x.signhelper.history.SignEntry;
import java.util.ArrayList;
import java.util.List;

/** Applies the codes of a saved sign to the text of the open sign. */
public final class StyleTransfer {
    private StyleTransfer() {}

    public static List<String> apply(SignEntry source, List<String> target) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < target.size(); i++) {
            String plain = FormatCodes.strip(target.get(i));
            String src = i < source.lines().size() ? source.lines().get(i) : "";
            if (plain.isEmpty()) {
                out.add("");
                continue;
            }
            String[] srcWords = src.split(" ", -1);
            String[] words = plain.split(" ", -1);
            if (srcWords.length == FormatCodes.strip(src).split(" ", -1).length && srcWords.length == words.length) {
                StringBuilder sb = new StringBuilder();
                String prevTrail = "";
                for (int w = 0; w < words.length; w++) {
                    if (w > 0) sb.append(' ');
                    String lead = FormatCodes.leadingCodes(srcWords[w]);
                    // Codes between the previous word's text and this word's text all precede this word.
                    sb.append(prevTrail).append(lead).append(words[w]);
                    prevTrail = FormatCodes.trailingCodes(srcWords[w].substring(lead.length()));
                }
                out.add(sb.toString());
            } else {
                out.add(FormatCodes.leadingCodes(src) + plain);
            }
        }
        return out;
    }
}
