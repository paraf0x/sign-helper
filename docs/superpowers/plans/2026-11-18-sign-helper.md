# Sign Helper Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Client-only Fabric mod for Minecraft 26.3 that adds saved signs, recent signs, a color and style toolbar and a formatted preview to the vanilla sign editor.

**Architecture:** Pure logic (format codes, history, storage, text edits, layout) lives in plain Java classes with JUnit tests and no Minecraft rendering. One mixin into `AbstractSignEditScreen` adds the widgets and calls that logic. Client gametests under Xvfb produce the screenshots Maksym reviews before release.

**Tech Stack:** Java 25 (as in `~/beacoland-minprice`), Fabric Loom `1.18-SNAPSHOT`, Fabric loader 0.19.5, Fabric API `0.160.7+26.3`, Gson (shipped with Minecraft), JUnit 5, `fabric-client-gametest-api-v1`, Docker image `hk-gametest:latest`.

**Spec:** `docs/superpowers/specs/2026-11-18-sign-helper-design.md`

## Global Constraints

- Minecraft 26.3, loader 0.19.5, unobfuscated (no mappings dependency), same Gradle layout as `~/beacoland-minprice`.
- Mod ID `sign-helper`, package `dev.paraf0x.signhelper`, repo directory `~/sign-helper`.
- Client only: `"environment": "client"` in `fabric.mod.json`.
- Nothing runs outside the sign editor: no keybindings, no HUD, no world interaction.
- No keyboard interception: no injection into `keyPressed` or `charTyped` of the sign screen. Only mouse clicks on our own widgets, plus the search field's own input when it has focus.
- Text sent to the server is the raw text with `&` codes. Never convert codes to `§` or components before sending.
- Codes: `&0`–`&9`, `&a`–`&f` colors, `&k` obfuscated, `&l` bold, `&m` strikethrough, `&n` underline, `&o` italic, `&r` reset. Case-insensitive (`&A` = `&a`). No hex.
- Recent list holds at most 10 entries. Saved list is unbounded.
- Storage file: `config/sign-helper.json` (via `FabricLoader.getInstance().getConfigDir()`).
- UI copy and code comments in English.
- UI follows `~/.claude/ux-principles.md`: Fitts, bigger hit areas (rows at least 12 GUI px high), Hick, Miller, Jakob (Esc/Enter vanilla), useful feedback (fill highlight 220 ms), one accent color.
- Must coexist with Big Sign Writer 3.1.1+26.3 in the same screen without overlapping widgets.
- All Gradle runs go through `scripts/build.sh` or `scripts/gametest.sh` (Docker, `flock /tmp/claude-1000/heavy.lock`, `-m 3g`). The Gradle cache `/tmp/claude-1000/gh` no longer exists: the first run must be without `--offline`; both scripts take `SIGNHELPER_ONLINE=1` to drop `--offline`.
- No `git commit` and no `git push` by agents. Each task ends with the changed paths reported; the head session commits after approval.

## Review Focus

1. Insert makes a line wider than the sign allows (vanilla limit: `font.width(line) <= 90` for wall/standing signs, `60` for hanging signs; read the real value from the screen). Expected: nothing is inserted, the target line flashes red for 220 ms. Never truncated silently. Test in Task 3.
2. `config/sign-helper.json` is missing, empty or broken JSON. Expected: start with empty lists, rename the broken file to `sign-helper.json.broken`, no crash. Test in Task 2.
3. Editor closed with Esc, with Done, or by walking away (screen removed). Expected: every close with at least one non-empty line records the sign once. Test in Task 4 via `History.recordFinished` being called from `removed()`, covered by gametest scenario `record`.
4. Editing the back side of a sign or a hanging sign. Expected: inserts and preview use the side and wood type being edited. Covered by gametest scenario `hanging`.
5. Search with codes and case. Expected: query `diamond` finds `&1&lDiamond Shop`; query `&1` finds nothing special (search runs on stripped text). Test in Task 2.

---

### Task 1: Project scaffold and format codes

**Files:**
- Create: `settings.gradle`, `build.gradle`, `gradle.properties`, `gradle/wrapper/*`, `gradlew`, `gradlew.bat` (copy from `~/beacoland-minprice`, rename ids)
- Create: `scripts/build.sh`, `scripts/gametest.sh` (copy, rename, add `SIGNHELPER_ONLINE`)
- Create: `.gitignore` (`build/`, `.gradle/`, `run/`, `libs-dev/`)
- Create: `src/main/resources/fabric.mod.json`, `src/main/resources/sign-helper.mixins.json`, `src/main/resources/assets/sign-helper/lang/en_us.json`
- Create: `src/main/java/dev/paraf0x/signhelper/SignHelperClient.java` (ClientModInitializer, loads the store)
- Create: `src/main/java/dev/paraf0x/signhelper/format/FormatCodes.java`
- Create: `LICENSE` (copy MIT from minprice), `README.md` (short, written last in Task 5)
- Test: `src/test/java/dev/paraf0x/signhelper/format/FormatCodesTest.java`
- Run `git init` in `~/sign-helper` (no commit).

**Interfaces:**
- Produces: `FormatCodes.toComponent(String raw) -> net.minecraft.network.chat.Component`, `FormatCodes.strip(String raw) -> String`, `FormatCodes.COLORS: List<Code>` (16), `FormatCodes.STYLES: List<Code>` (k, l, m, n, o, r), `record Code(char key, String label, int rgb /* -1 for styles */)`.

- [ ] **Step 1: Write the failing tests**

```java
@Test void stripRemovesAllCodes() { assertEquals("Diamond Shop", FormatCodes.strip("&1&lDiamond &rShop")); }
@Test void stripKeepsLoneAmpersand() { assertEquals("A & B", FormatCodes.strip("A & B")); assertEquals("x&", FormatCodes.strip("x&")); }
@Test void stripKeepsUnknownCode() { assertEquals("&zHi", FormatCodes.strip("&zHi")); }
@Test void upperCaseCodes() { assertEquals("Hi", FormatCodes.strip("&AHi")); }
@Test void colorResetsStyle() {
  // &l then &c: the c segment is not bold (Java edition rule: a color code clears styles)
  var c = FormatCodes.toComponent("&lA&cB");
  assertTrue(styleOf(c, "A").isBold()); assertFalse(styleOf(c, "B").isBold());
  assertEquals(0xFF5555, styleOf(c, "B").getColor().getValue());
}
@Test void resetClearsAll() { assertFalse(styleOf(FormatCodes.toComponent("&l&nA&rB"), "B").isUnderlined()); }
@Test void sixteenColorsSixStyles() { assertEquals(16, FormatCodes.COLORS.size()); assertEquals(6, FormatCodes.STYLES.size()); }
```

`styleOf(component, text)` is a test helper that walks `Component.visit` with style and returns the style of the segment with that text.

- [ ] **Step 2: Run tests, expect failure**

Run: `SIGNHELPER_ONLINE=1 scripts/build.sh test`
Expected: compile failure, `FormatCodes` not found.

- [ ] **Step 3: Implement `FormatCodes`**

Map codes to `ChatFormatting.getByCode(char)`. A color code starts a fresh style with only that color; a style code adds to the current style; `&r` resets.

- [ ] **Step 4: Run tests, expect pass**

Run: `scripts/build.sh test`
Expected: `BUILD SUCCESSFUL`, 7 tests passed.

- [ ] **Step 5: Report changed paths** (no commit)

---

### Task 2: Entries, history and storage

**Files:**
- Create: `src/main/java/dev/paraf0x/signhelper/history/SignEntry.java`
- Create: `src/main/java/dev/paraf0x/signhelper/history/History.java`
- Create: `src/main/java/dev/paraf0x/signhelper/history/Store.java`
- Test: `src/test/java/dev/paraf0x/signhelper/history/HistoryTest.java`, `StoreTest.java`

**Interfaces:**
- Consumes: `FormatCodes.strip`.
- Produces:
  - `record SignEntry(List<String> lines)` with exactly 4 lines (pads with `""`, rejects more), `boolean isBlank()`, `String name()` = first non-blank stripped line, else `"(empty)"`.
  - `History`: `List<SignEntry> recent()`, `List<SignEntry> saved()`, `void recordFinished(SignEntry e)`, `void save(SignEntry e)`, `void unsave(SignEntry e)`, `boolean isSaved(SignEntry e)`, `List<SignEntry> searchSaved(String query)`, `void addChangeListener(Runnable r)`.
  - `Store`: `static History load(Path file)`, `static void write(Path file, History h)` (write to temp file then atomic move).

- [ ] **Step 1: Write the failing tests**

```java
@Test void recentKeepsTen() { /* record 12 distinct entries */ assertEquals(10, h.recent().size()); assertEquals(e12, h.recent().get(0)); }
@Test void duplicateMovesToTop() { h.recordFinished(a); h.recordFinished(b); h.recordFinished(a); assertEquals(List.of(a, b), h.recent()); }
@Test void blankIsNotRecorded() { h.recordFinished(new SignEntry(List.of("", " ", "", ""))); assertTrue(h.recent().isEmpty()); }
@Test void savedSurvivesRecentOverflow() { h.save(a); /* record 11 others */ assertTrue(h.isSaved(a)); assertEquals(List.of(a), h.saved()); }
@Test void saveTwiceStoresOnce() { h.save(a); h.save(a); assertEquals(1, h.saved().size()); }
@Test void searchUsesStrippedTextIgnoringCase() {
  h.save(new SignEntry(List.of("&1&lDiamond Shop", "", "", "")));
  assertEquals(1, h.searchSaved("diamond").size()); assertEquals(0, h.searchSaved("&1").size());
  assertEquals(1, h.searchSaved("").size());
}
@Test void nameStripsCodes() { assertEquals("Diamond Shop", new SignEntry(List.of("", "&1Diamond Shop", "", "")).name()); }
// StoreTest, with @TempDir
@Test void roundTrip() { Store.write(f, h); assertEquals(h.saved(), Store.load(f).saved()); assertEquals(h.recent(), Store.load(f).recent()); }
@Test void missingFileGivesEmpty() { assertTrue(Store.load(dir.resolve("nope.json")).recent().isEmpty()); }
@Test void brokenFileIsMovedAside() { Files.writeString(f, "{not json"); var h = Store.load(f); assertTrue(h.saved().isEmpty()); assertTrue(Files.exists(dir.resolve("sign-helper.json.broken"))); }
@Test void emptyFileGivesEmpty() { Files.writeString(f, ""); assertTrue(Store.load(f).saved().isEmpty()); }
```

JSON shape: `{"version":1,"recent":[["l1","l2","l3","l4"],...],"saved":[[...],...]}`.

- [ ] **Step 2: Run tests, expect failure** — `scripts/build.sh test`, compile failure.
- [ ] **Step 3: Implement `SignEntry`, `History`, `Store`** (Gson; entries compared by line content).
- [ ] **Step 4: Run tests, expect pass** — `scripts/build.sh test`, all green.
- [ ] **Step 5: Report changed paths** (no commit)

`SignHelperClient` loads the store at init and registers a change listener that writes the file.

---

### Task 3: Text edits

**Files:**
- Create: `src/main/java/dev/paraf0x/signhelper/edit/LineEdit.java`
- Test: `src/test/java/dev/paraf0x/signhelper/edit/LineEditTest.java`

**Interfaces:**
- Produces:
  - `record EditResult(String text, int cursor, int selection)`.
  - `static Optional<EditResult> insertCode(String line, int cursor, int selection, char code, Predicate<String> fits)`: no selection (`cursor == selection`) inserts `&<code>` at the cursor; with a selection puts `&<code>` before and `&r` after the selected text, cursor after `&r`. For code `r` with a selection, only insert `&r` at the cursor. Empty optional when `fits` rejects the result.
  - `static Optional<EditResult> replaceLine(String newText, Predicate<String> fits)`: cursor at end. Empty when it does not fit.
  - `static Optional<List<String>> replaceAll(SignEntry e, Predicate<String> fits)`: empty when any line does not fit.

`fits` is supplied by the screen: `s -> font.width(s) <= maxWidth`, the same check vanilla `TextFieldHelper` uses for the sign. Codes count as raw characters for width, matching what the server receives and what vanilla allows.

- [ ] **Step 1: Write the failing tests**

```java
Predicate<String> any = s -> true, max5 = s -> s.length() <= 5;
@Test void insertAtCursor() { assertEquals(new EditResult("ab&lc", 4, 4), LineEdit.insertCode("abc", 2, 2, 'l', any).get()); }
@Test void wrapSelection() { assertEquals(new EditResult("a&cbc&r", 7, 7), LineEdit.insertCode("abc", 1, 3, 'c', any).get()); }
@Test void reversedSelection() { assertEquals("a&cbc&r", LineEdit.insertCode("abc", 3, 1, 'c', any).get().text()); }
@Test void resetWithSelectionDoesNotWrap() { assertEquals("a&rbc", LineEdit.insertCode("abc", 1, 3, 'r', any).get().text()); }
@Test void tooWideInsertRejected() { assertTrue(LineEdit.insertCode("abcd", 4, 4, 'l', max5).isEmpty()); }
@Test void tooWideLineRejected() { assertTrue(LineEdit.replaceLine("abcdef", max5).isEmpty()); }
@Test void replaceAllRejectsIfOneLineTooWide() { assertTrue(LineEdit.replaceAll(new SignEntry(List.of("ok", "toolong", "", "")), max5).isEmpty()); }
```

- [ ] **Step 2: Run, expect failure** — `scripts/build.sh test`.
- [ ] **Step 3: Implement `LineEdit`.**
- [ ] **Step 4: Run, expect pass** — `scripts/build.sh test`.
- [ ] **Step 5: Report changed paths** (no commit)

---

### Task 4: Layout, widgets and the screen mixin

**Files:**
- Create: `src/main/java/dev/paraf0x/signhelper/ui/Layout.java` (pure, rectangles only)
- Create: `src/main/java/dev/paraf0x/signhelper/ui/EntryListWidget.java` (used for both recent and saved; rows: name row inserts all, then the 4 lines as small rows that insert one line; star toggles saved)
- Create: `src/main/java/dev/paraf0x/signhelper/ui/SavedPanel.java` (search `EditBox` + scrolling `EntryListWidget`)
- Create: `src/main/java/dev/paraf0x/signhelper/ui/PreviewWidget.java`
- Create: `src/main/java/dev/paraf0x/signhelper/ui/FormatToolbar.java`
- Create: `src/main/java/dev/paraf0x/signhelper/mixin/AbstractSignEditScreenMixin.java`
- Create: `src/main/resources/sign-helper.accesswidener` only if a field cannot be reached with `@Shadow`/`@Accessor`
- Test: `src/test/java/dev/paraf0x/signhelper/ui/LayoutTest.java`

**Interfaces:**
- Consumes: `History`, `LineEdit`, `FormatCodes`, `SignEntry`.
- Produces: `record Rect(int x, int y, int w, int h)`, `record Layout.Result(Rect saved, Rect preview, Rect recent, Rect toolbar, Rect copyButton)`, `static Layout.Result compute(int screenW, int screenH, Rect editor, List<Rect> reserved)`.

Before writing the mixin, run `scripts/build.sh genSources` and read `net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen` in 26.3. In 1.21 the relevant members were `messages` (`String[]`), `line` (`int`), `signField` (`TextFieldHelper`), `text` (`SignText`), `isFrontText`, `woodType`, `setMessage(String)`, `init()`, `removed()`. Use the 26.3 names you find; the render method takes `GuiGraphicsExtractor` in 26.x.

Mixin rules:
- Inject at `init` TAIL: compute the layout, add widgets with `addRenderableWidget`.
- Inject at `removed` HEAD: `history.recordFinished(new SignEntry(List.of(messages)))`.
- Inserts write through `messages[i]`, then the same path vanilla uses to push the line into the `SignText` (call `setMessage` for the current line, or set `line` and call it per line for whole-entry inserts) and move the `TextFieldHelper` cursor with `setCursorPos`/`setSelectionRange`.
- `editor` rect = the area vanilla draws the sign in (centered, from the 26.3 render code). `reserved` = bounds of any other mod's widgets already in `children()` at `init` TAIL that are not vanilla's Done button. This keeps us off Big Sign Writer's widgets without depending on its classes.
- Copy button (above the recent list, label `Save sign`): saves the current `messages` as a saved entry. Disabled when all lines are blank.
- Feedback: filled line gets an accent highlight for 220 ms; rejected insert flashes red for 220 ms on the target line.
- Preview draws the sign background of the edited block's wood type (same texture source as the screen's own background; for hanging signs the hanging background) and the 4 lines from `FormatCodes.toComponent`, scaled like vanilla.

- [ ] **Step 1: Write the failing layout tests**

```java
// GUI-scaled sizes: 1280x720 at scale 2 = 640x360, scale 3 = 427x240, scale 4 = 320x180
@ParameterizedTest @CsvSource({"640,360", "427,240", "320,180"})
void panelsStayOnScreenAndOffEditor(int w, int h) {
  Rect editor = new Rect(w / 2 - 60, 40, 120, 70);
  var r = Layout.compute(w, h, editor, List.of());
  for (Rect p : List.of(r.saved(), r.preview(), r.recent(), r.toolbar())) {
    assertTrue(inside(p, w, h)); assertFalse(overlaps(p, editor));
  }
  assertNoMutualOverlap(r);
}
@Test void avoidsReservedRects() {
  Rect bsw = new Rect(500, 40, 120, 200);
  var r = Layout.compute(640, 360, new Rect(260, 40, 120, 70), List.of(bsw));
  for (Rect p : List.of(r.saved(), r.preview(), r.recent(), r.toolbar())) assertFalse(overlaps(p, bsw));
}
@Test void narrowScreenDropsPreviewBeforeLists() {
  var r = Layout.compute(320, 180, new Rect(100, 30, 120, 70), List.of());
  assertTrue(r.saved().w() > 0 && r.recent().w() > 0);
}
```

When space runs out: shrink list widths to a minimum of 90 px, then move the preview below the editor, then hide the preview (width 0). Lists never hide.

- [ ] **Step 2: Run, expect failure** — `scripts/build.sh test`.
- [ ] **Step 3: Implement `Layout.compute`.**
- [ ] **Step 4: Run, expect pass** — `scripts/build.sh test`.
- [ ] **Step 5: Implement widgets and mixin, then build**

Run: `scripts/build.sh build`
Expected: `BUILD SUCCESSFUL`, jar in `build/libs/sign-helper-0.1.0.jar`.

- [ ] **Step 6: Report changed paths** (no commit)

---

### Task 5: Gametests, screenshots and README

**Files:**
- Create: `src/gametest/resources/fabric.mod.json`, `src/gametest/java/dev/paraf0x/signhelper/gametest/GameTestEntry.java` (plus `WindowFocusMixin` copied from minprice if focus loss breaks input under Xvfb)
- Create: `scripts/fetch-bsw.sh`: downloads Big Sign Writer `3.1.1+26.3` from the Modrinth API into `libs-dev/` and checks its SHA-512 against the value in the API response
- Modify: `build.gradle`: when `-Pbsw` is set, add `gametestRuntimeOnly files("libs-dev/bigsignwriter-3.1.1+26.3.jar")`; pass `-Dsignhelper.gametest.scenario`, `-Dsignhelper.gametest.out=${projectDir}/build/gametest`, `-Dsignhelper.gametest.guiScale`
- Modify: `scripts/gametest.sh`: arguments `scenario` and optional `bsw`
- Create: `README.md`

Scenarios (each opens a singleplayer superflat world, places the sign, opens the editor, seeds `History` with 3 recent and 14 saved entries using `&` codes):

| Scenario | What it does | Screenshots |
|---|---|---|
| `panel` | oak wall sign, front side, types `&1&lDiamond Shop` / `&aB 64 &7: &cS 32` | `panel-scale2.png`, `panel-scale3.png`, `panel-scale4.png` |
| `insert` | clicks a saved entry name, then a single line of a recent entry into line 3, then the `&c` swatch with line 2 selected | `insert-after.png` and asserts `messages` content |
| `hanging` | cherry hanging sign, back side | `hanging.png` |
| `record` | closes with Esc, reopens a new sign, asserts the closed sign is first in recent | `record.png` |

Each scenario runs twice in the final pass: without and with `-Pbsw`. Screenshot names get a `-bsw` suffix in the second run.

- [ ] **Step 1: Write scenarios `panel` and `record`**, run `scripts/gametest.sh panel` and `scripts/gametest.sh record`. Expected: exit 0, PNGs in `build/gametest/`.
- [ ] **Step 2: Write `insert` and `hanging`**, run both. Expected: exit 0, assertions pass.
- [ ] **Step 3: Run `scripts/fetch-bsw.sh`, then all four scenarios with `bsw`.** Expected: exit 0, no overlap visible, typing still works (the `panel` scenario types text after our widgets are added).
- [ ] **Step 4: Head session looks at every PNG at full size** and checks: no overlap with the editor or Big Sign Writer widgets, preview colors match the codes, text readable at scale 4.
- [ ] **Step 5: Write `README.md`** (what it does, install, codes table, Big Sign Writer note). Follow the `no-ai-slop` rules.
- [ ] **Step 6: Report changed paths and screenshot list** (no commit)

**Stop here.** Screenshots go to Maksym via SendUserFile. Commit, GitHub repo, release and version tag only after he approves them.
