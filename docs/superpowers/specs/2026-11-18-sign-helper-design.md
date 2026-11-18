# Sign Helper design

Client-only Fabric mod for Minecraft 26.3. It adds panels to the vanilla sign editor: recent signs, saved signs, a color and style toolbar, and a live preview of `&` color codes.

Approved by Maksym on 2026-11-18.

## Intent

Maksym writes many signs on a server that turns `&1`, `&l` and similar codes into formatting. Retyping the same signs is slow, and the editor shows only raw codes, so mistakes show up after the sign is placed. The mod speeds up repeated signs, makes codes quick to insert, and shows the finished result while typing.

## Goals

- Recent list (right of the preview): the last 10 signs finished in the editor, all 4 lines each. A sign that is already in the list moves to the top and is not added twice.
- Saved list (own column left of the editor): any recent entry can be saved permanently with a star. Saved entries survive restarts and never drop out. The list scrolls and has a search field at the top, because it can grow long. A saved entry can be removed.
- Insert a whole entry: replaces all 4 lines of the side being edited.
- Insert a single line: replaces only the line the cursor is on.
- Copy: when an existing sign is open in the editor, a button saves its current text to the saved list.
- Preview: a second sign next to the editor shows the text with `&0`–`&f`, `&k`–`&o` and `&r` applied, in the wood type of the edited sign.
- Color and style toolbar below the editor: 16 color swatches (`&0`–`&f`) and buttons for bold `&l`, italic `&o`, underline `&n`, strikethrough `&m`, obfuscated `&k` and reset `&r`. A click inserts the code at the cursor. With a selection, the code goes before it and `&r` after it.

## Non-goals

- Nothing outside the sign editor: no hotkeys in the world, no HUD overlay.
- Hex colors (`&#rrggbb`).
- Server-side parts or plugins. The text sent to the server stays the raw text typed, codes included.

## Constraints

- Fabric, Minecraft 26.3, loader 0.19.5, same Gradle setup, `scripts/build.sh`, `scripts/gametest.sh` and release flow as `~/beacoland-minprice`.
- Hanging signs and both sides of a sign work, because the mod hooks the shared `AbstractSignEditScreen`.
- Compatible with Big Sign Writer 3.1.1+26.3 (Modrinth `bigsignwriter`). That mod also mixes into `AbstractSignEditScreen`: it adds a font selection widget, a symbol picker and buttons, and intercepts key and character input. Therefore:
  - Our panels must not overlap its widgets.
  - Our mod does not intercept keyboard input. It only handles clicks on its own widgets.
  - Inserting text writes through the editor's own line messages and cursor (`TextFieldHelper`), so Big Sign Writer sees normal edits.
- UI follows `~/.claude/ux-principles.md`. The rules that apply: Fitts (big rows near the editor), bigger hit areas, Hick (one primary action per row: insert), Miller (10 recent entries, saved entries scroll), Jakob (Esc and Enter keep vanilla behavior, the search field behaves like a normal text field), useful feedback (a short highlight on the line that was filled), one accent color.
- Storage: one JSON file at `config/sign-helper.json` holding the recent and saved lists.

## Approaches

- **A, chosen: preview sign next to the editor.** The editor keeps raw text with codes. A separate preview sign renders the formatted result. Cursor and typing behave exactly as in vanilla.
- B: color the editor lines directly and hide or grey out the codes. Rejected because hidden characters break cursor movement and make it easy to delete half a code.

## Decided

Layout change after the first screenshots (2026-11-18): both lists move to the left side, Recent in the outermost column at the left screen edge, Saved with search next to it. The preview takes the right side of the editor and is drawn larger. The sketch below shows the original arrangement.

```
┌ Saved ───────┐ ┌ Editor ──────────┐ ┌ Preview ───┐ ┌ Recent ───┐
│ search       │ │ &1&lDiamond Shop │ │Diamond Shop│ │ ☆ ...     │
│ ★ Storage N  │ │ &aB 64 : &cS 32  │ │B 64 : S 32 │ │ ☆ ...     │
│ ★ ...        │ └──────────────────┘ └────────────┘ └───────────┘
│   (scroll)   │ [16 color swatches] [B][I][U][S][K][R]
└──────────────┘
```

- A click on an entry name inserts the whole entry. A click on a single line of an entry inserts only that line.
- A sign counts as "finished" when the editor closes with non-empty text.
- Before release, Maksym sees in-game screenshots from the gametest client: 1280×720 and a smaller GUI scale, with and without Big Sign Writer loaded. Nothing ships before he has seen them.

## Calls made by Claude

- Saved entry names default to the first non-empty line, stripped of codes.
- Mod ID `sign-helper`, package `dev.paraf0x.signhelper`, repo `paraf0x/sign-helper`.

## Left to the builder

- Exact panel sizes and how the layout shrinks on small GUI scales and narrow windows, as long as nothing overlaps the editor or Big Sign Writer widgets.
