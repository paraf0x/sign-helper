package dev.paraf0x.signhelper.edit;

import static org.junit.jupiter.api.Assertions.*;

import dev.paraf0x.signhelper.history.SignEntry;
import java.util.List;
import org.junit.jupiter.api.Test;

class StyleTransferTest {
    SignEntry src = new SignEntry(List.of("&1&lDiamond Shop", "&aB 64 &7: &cS 32", "", ""));

    @Test void sameWordCountCopiesCodesPerWord() {
        assertEquals(List.of("&1&lIron Shop", "&aB 16 &7: &cS 8", "", ""), StyleTransfer.apply(src, List.of("Iron Shop", "B 16 : S 8", "", "")));
    }
    @Test void differentWordCountUsesLeadingCodesAndStripsTarget() {
        assertEquals(List.of("&1&lIron", "&aB 16 : 8", "", ""), StyleTransfer.apply(src, List.of("&4Iron", "B 16 : 8", "", "")));
    }
    @Test void trailingCodeOfPreviousWordPrecedesNextWord() {
        assertEquals(List.of("&cA &rB", "", "", ""), StyleTransfer.apply(new SignEntry(List.of("&cRed&r plain")), List.of("A B", "", "", "")));
    }
    @Test void uppercaseCodesAreCopied() {
        assertEquals(List.of("&AIron", "", "", ""), StyleTransfer.apply(new SignEntry(List.of("&ADiamond")), List.of("Iron", "", "", "")));
    }
    @Test void targetWithMoreNonEmptyLinesThanSource() {
        assertEquals(List.of("&1A", "B", "C", "D"), StyleTransfer.apply(new SignEntry(List.of("&1x")), List.of("A", "&cB", "C", "D")));
    }
    @Test void emptyTargetLineStaysEmpty() {
        assertEquals(List.of("", "", "", ""), StyleTransfer.apply(src, List.of("", "", "", "")));
    }
    @Test void sourceWithoutCodesStripsTarget() {
        assertEquals(List.of("Iron", "", "", ""), StyleTransfer.apply(new SignEntry(List.of("plain", "", "", "")), List.of("&cIron", "", "", "")));
    }
}
