# Sign Helper 0.2.0 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add paste, width bars, templates, style transfer, remove style and emojis, and restyle the lists as a "Kartei" of overlapping wood signs.

**Architecture:** Same split as 0.1.0: pure logic in `format/`, `history/`, `edit/` with JUnit tests; Minecraft UI in `ui/` and the `AbstractSignEditScreen` mixin; client gametests produce screenshots.

**Tech Stack:** unchanged from 0.1.0 (Fabric 26.3, loader 0.19.5, Java 25, JUnit 5, fabric-client-gametest-api-v1, Docker `hk-gametest`).

**Spec:** `docs/superpowers/specs/2026-11-18-sign-helper-design.md`, section "Version 0.2.0" (and the 0.1.0 constraints above it).

## Global Constraints

- Everything from the 0.1.0 plan's Global Constraints still holds (client only, no key interception for the sign, raw `&` text to the server, Big Sign Writer coexistence, scripts only, no commit by agents).
- Version: `mod_version=0.2.0`.
- Animations: 220 ms, ease-out (`1 - (1-t)^3`), driven by elapsed time, not frame count.
- Width bar thresholds: green below 0.80, amber from 0.80, red from 0.95 (ratio = `font.width(raw) / maxLineWidth`).
- Storage format version 2: row `{"lines":[4 strings],"wood":"<name>","hanging":bool}`; version 1 rows load as wood `oak`, hanging `false`. Always write version 2.
- Wood names are the `WoodType.name()` values of 26.3 (oak, spruce, birch, jungle, acacia, dark_oak, mangrove, cherry, pale_oak, bamboo, crimson, warped).
- UI follows `~/.claude/ux-principles.md`: hit areas ≥ 12 GUI px, one accent color, motion only for feedback (pull-out, fill, reject flash).

## Review Focus

1. Clipboard with Windows line endings (`\r\n`), trailing newline, more than 4 lines, or tabs. Expected: split on `\r?\n`, drop one trailing empty line, fill at most the lines from the cursor line to line 4, tabs become a space. Test in Task 2.
2. Template with a placeholder repeated or none filled. Expected: same name gets the same value; an empty field leaves `{name}` removed (empty string); a result line that is too wide is rejected with the red flash and the dialog stays open. Test in Task 2 (pure) and Task 4 (dialog).
3. Style transfer on a target with codes already in it, or an empty target line. Expected: target codes stripped first; an empty target line stays empty. Test in Task 2.
4. Remove style with a selection that cuts a code in half (`&` selected, `c` not). Expected: the half code is removed too, no stray `&` or letter left. Test in Task 2.
5. Version-1 config from 0.1.0 users. Expected: loads with all entries, wood `oak`, then saved as version 2 on the next write. Test in Task 1.

---

### Task 1: Wood type in entries, storage v2

**Files:**
- Modify: `src/main/java/dev/paraf0x/signhelper/history/SignEntry.java`, `History.java`, `Store.java`
- Modify: callers in `src/main/java/dev/paraf0x/signhelper/mixin/AbstractSignEditScreenMixin.java` and `ui/` (record the edited sign's wood type and hanging flag)
- Test: `src/test/java/dev/paraf0x/signhelper/history/SignEntryTest.java` (new), `HistoryTest.java`, `StoreTest.java`

**Interfaces:**
- Produces: `record SignEntry(List<String> lines, String wood, boolean hanging)`; convenience constructor `SignEntry(List<String> lines)` = wood `"oak"`, hanging `false`. Equality for dedupe and `isSaved` compares `lines` only (override `equals`/`hashCode` on lines, or compare via `sameText(SignEntry)` everywhere; pick one and use it consistently). `History.recordFinished` replaces an equal entry with the new one (newer wood) and moves it to the top.

- [ ] Write failing tests: `v1FileLoadsAsOak`, `writesVersion2`, `roundTripKeepsWoodAndHanging`, `reRecordTakesNewerWood`, `saveTwiceDifferentWoodStoresOnce`.
- [ ] Run `scripts/build.sh test`, expect failures.
- [ ] Implement; the mixin reads the wood from the screen's `woodType` field and hanging from `this instanceof HangingSignEditScreen`.
- [ ] Run `scripts/build.sh test`, expect pass. Report changed paths (no commit).

---

### Task 2: Pure edit logic for the new features

**Files:**
- Create: `src/main/java/dev/paraf0x/signhelper/edit/Paste.java`, `Templates.java`, `StyleTransfer.java`
- Modify: `src/main/java/dev/paraf0x/signhelper/edit/LineEdit.java` (add `stripCodes`)
- Modify: `src/main/java/dev/paraf0x/signhelper/format/FormatCodes.java` (add `leadingCodes(String)` and `wordCodes(String)` helpers if StyleTransfer needs them)
- Test: `src/test/java/dev/paraf0x/signhelper/edit/PasteTest.java`, `TemplatesTest.java`, `StyleTransferTest.java`, `LineEditTest.java`

**Interfaces:**
- `Paste.split(String clipboard) -> List<String>`; `Paste.apply(List<String> lines, int cursorLine, List<String> pasted, Predicate<String> fits) -> Optional<List<String>>` (empty if any filled line does not fit).
- `Templates.names(SignEntry e) -> List<String>` (distinct, in order of first appearance); `Templates.isTemplate(SignEntry e) -> boolean`; `Templates.fill(SignEntry e, Map<String,String> values) -> SignEntry` (missing value = empty string, wood/hanging kept).
- `StyleTransfer.apply(SignEntry source, List<String> target) -> List<String>` implementing logic C from the spec.
- `LineEdit.stripCodes(String line, int cursor, int selection) -> EditResult` (whole line when `cursor == selection`); a selection boundary inside a code (`&` in, letter out, or the reverse) widens to cover the full code.
- Width ratio: `LineEdit.widthRatio(int usedPx, int maxPx) -> double` and `LineEdit.barColor(double ratio) -> int` (0xFF6BD68A green, 0xFFF5B83D amber, 0xFFFF6B6B red; thresholds from Global Constraints).

- [ ] Write failing tests, at least:

```java
// Paste
assertEquals(List.of("a", "b"), Paste.split("a\r\nb\r\n"));
assertEquals(List.of("a b"), Paste.split("a\tb"));
assertEquals(List.of("x", "1", "2", "3"), Paste.apply(List.of("x", "", "", ""), 1, List.of("1", "2", "3", "4", "5"), any).get());
assertTrue(Paste.apply(List.of("", "", "", ""), 0, List.of("waytoolong"), max5).isEmpty());
// Templates
var t = new SignEntry(List.of("&1{item} Shop", "&aB {kauf} : S {verkauf}", "{item}", ""));
assertEquals(List.of("item", "kauf", "verkauf"), Templates.names(t));
assertEquals("&1Iron Shop", Templates.fill(t, Map.of("item", "Iron", "kauf", "16")).lines().get(0));
assertEquals("&aB 16 : S ", Templates.fill(t, Map.of("item", "Iron", "kauf", "16")).lines().get(1));
// StyleTransfer, logic C
var src = new SignEntry(List.of("&1&lDiamond Shop", "&aB 64 &7: &cS 32", "", ""));
assertEquals(List.of("&1&lIron Shop", "&aB 16 &7: &cS 8", "", ""), StyleTransfer.apply(src, List.of("Iron Shop", "B 16 : S 8", "", "")));
assertEquals(List.of("&1&lIron", "&aB 16 : 8", "", ""), StyleTransfer.apply(src, List.of("&4Iron", "B 16 : 8", "", "")));
// stripCodes
assertEquals("Diamond Shop", LineEdit.stripCodes("&1&lDiamond Shop", 0, 0).text());
assertEquals("&1Dia mond", LineEdit.stripCodes("&1Dia&c mond", 5, 6).text()); // only "&" selected, widened to "&c"
// width
assertEquals(0xFFF5B83D, LineEdit.barColor(0.80)); assertEquals(0xFFFF6B6B, LineEdit.barColor(0.95)); assertEquals(0xFF6BD68A, LineEdit.barColor(0.79));
```

- [ ] Run `scripts/build.sh test`, expect failures. Implement. Run again, expect pass. Report changed paths (no commit).

---

### Task 3: Emoji candidates

**Files:**
- Create: `src/main/java/dev/paraf0x/signhelper/format/Emojis.java`
- Test: `src/test/java/dev/paraf0x/signhelper/format/EmojisTest.java`

**Interfaces:**
- `Emojis.CANDIDATES: List<String>`: about 60 single code points from the BMP that Minecraft's default font (including its unifont fallback) is known to cover, grouped: arrows (← ↑ → ↓ ↔ ➜ ⇒), stars and shapes (★ ☆ ✦ ✧ ◆ ◇ ● ○ ■ □ ▲ ▼ ♦), weather and nature (☀ ☁ ☂ ☃ ❄ ⚡ ☘ ✿ ❀), faces and hands (☺ ☹ ☻ ✌ ☝), symbols (♥ ♡ ♠ ♣ ♪ ♫ ⚑ ⚐ ✔ ✘ ✚ ⚠ ☠ ⚔ ⛏ ⚒ ⌛ ⌚ ☕ ⚓ ☯ ☮ ♻ ∞ € $ £ ¥ © ® ™ ° § ¶).
- `Emojis.available(IntPredicate hasGlyph) -> List<String>` filters by a predicate the client supplies.

- [ ] Test: `available` keeps order and drops what the predicate rejects; no candidate is more than one code point; no duplicates.
- [ ] Implement, run tests. Report.

---

### Task 4: Kartei UI and the new controls

**Files:**
- Create: `src/main/java/dev/paraf0x/signhelper/ui/SignCardStack.java` (replaces `EntryListWidget` for both lists), `ui/CardRenderer.java` (draws one sign card in its wood type, standing or hanging, with formatted lines), `ui/TemplateDialog.java`, `ui/EmojiGrid.java`, `ui/Anim.java` (220 ms ease-out timer)
- Modify: `ui/SavedPanel.java` (underlined search field above the Saved stack), `ui/FormatToolbar.java` (one swatch row, one button row incl. remove style, paste, emoji), `ui/PreviewWidget.java` (no frame), `ui/Layout.java` (dark backdrop behind both stacks, width bars right of editor lines), `ui/Theme.java`, the mixin
- Delete: `ui/EntryListWidget.java` once nothing uses it
- Test: `src/test/java/dev/paraf0x/signhelper/ui/CardStackLayoutTest.java` (pure: card y positions for a given open index, step, open gap, and scroll), `LayoutTest.java` updates

**Behavior (from the spec, binding):**
- Cards overlap; card step shows the first line fully. Open card: shifted sideways by 9 GUI px, cards below pushed down so it is fully visible; motion 220 ms ease-out both ways. Only one card open per stack; hover opens, leaving the stack closes.
- Card texture: the sign's wood. Use the same texture source the vanilla sign screen uses for that wood (standing: sign texture; hanging: hanging-sign GUI texture). Text drawn with `FormatCodes.toComponent` on the vanilla base color, like the real sign.
- Open card controls: star (all cards), brush (saved cards only), each ≥ 12 GUI px hit area, drawn on the card's outer side.
- Clicks: card body inserts all (template: opens `TemplateDialog` first); a line inserts that line (template line: dialog too, fill then insert that line).
- Template dialog: small dark panel over the editor area, one `EditBox` per placeholder, Insert button, Esc closes. While open it owns keyboard input (it is our own widget, same rule as the search box); Enter inserts.
- Emoji grid: popup under the emoji button, 8 columns, filled from `Emojis.available(cp -> font has a real glyph for cp)`; click inserts at cursor and closes; Esc or outside click closes.
- Width bars: 12 GUI px wide, 2 px high, one per editor line, right of the editor; colors from `LineEdit.barColor`.
- Remove style: records current sign in Recent first, then `LineEdit.stripCodes` on selection or all lines.
- Paste: `Minecraft.getInstance().keyboardHandler.getClipboard()`, then `Paste`.
- All inserts keep using the 0.1.0 path (setMessage, fits predicate, red flash on reject, accent flash on fill).

- [ ] Write failing `CardStackLayoutTest` (positions for 7 cards with open index 2: cards 3-6 pushed by the open gap; no open card: plain steps; scroll offset clamps).
- [ ] Implement; `scripts/build.sh test` and `scripts/build.sh build` green. Report changed paths and the 26.3 texture identifiers used (no commit).

---

### Task 5: Gametests, screenshots, release prep

**Files:**
- Modify: `src/gametest/java/dev/paraf0x/signhelper/gametest/GameTestEntry.java`, `README.md`, `gradle.properties` (0.2.0)

Scenarios (all existing ones keep passing; seed entries now have mixed wood types incl. one hanging and one template):

| Scenario | New checks | Screenshots |
|---|---|---|
| `panel` | stacks render, one card pulled out (mouse moved over it, wait 300 ms) | `panel-scale2/3/4.png` |
| `insert` | template dialog fill + insert; style transfer from a saved card; remove style on a selection | `template-dialog.png`, `insert-after.png` |
| `paste` (new) | clipboard `"A\r\nB\r\nC\r\n"` with cursor on line 2 fills lines 2-4 | `paste.png` |
| `emoji` (new) | grid opens, every shown char has a glyph, click inserts | `emoji.png` |
| `hanging` | hanging card shape and back side | `hanging.png` |
| `record` | recorded entry keeps the wood type | `record.png` |

- [ ] Run every scenario without and with `bsw`, sequentially. All exit 0.
- [ ] Look at every PNG; check no overlap with editor, title, Done, BSW bar; pulled card fully visible; text readable at scale 4.
- [ ] README: new features, codes table unchanged, template syntax `{name}`.
- [ ] Report paths and PNG list (no commit). Head shows screenshots to Maksym, then commit, push, tag `v0.2.0`, GitHub release with jar.
