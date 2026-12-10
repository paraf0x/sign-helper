# paraf0x Signs

Client-only Fabric mod for Minecraft 26.3. It adds panels to the sign editor screen and does nothing
outside it: no keybindings, no HUD, no changes to the world.

## What it does

- A toolbar with the 16 color swatches and the style buttons (bold, italic, underline, strikethrough,
  obfuscated, reset). A click inserts the `&` code at the cursor. With a selection it wraps the selected text in the code and `&r`.
- A preview next to the sign that draws the lines with the codes applied. It uses the wood type and
  the front or back side you are editing, for signs and hanging signs.
- Two stacks of sign cards on the left. Recent holds the last 10 finished signs, Saved holds the signs you
  keep, with a search field. Each card is drawn in the wood of the sign it came from, and hanging signs
  show as hanging-sign cards. Closing the editor with Esc, Done or by walking away records the sign once.
  Empty signs are skipped. Search ignores color codes and case: `diamond` finds `&1&lDiamond Shop`.
- Move the mouse over a card and it slides out over 220 ms. The pulled-out card shows a star (save or
  remove) and, on saved cards, a brush (style transfer). A click on the card fills all four lines. A click
  on one line of the card replaces the line you are editing. "Save sign" stores the sign you are editing.
- Templates. A saved sign with `{name}` in it is a template. A click opens a small dialog with one field
  per name. The same name gets the same value, an empty field removes the placeholder. Enter or Insert
  fills the sign, Esc or a click outside closes the dialog without changes.
- Style transfer. The brush on a saved card applies its colors and styles to the text of the open sign.
  All codes in the open sign are removed first. If a source line and the open line have the same number of
  words, word n gets the codes that stood before word n in the source line. Otherwise the leading codes of
  the source line go to the start of the open line.
- Remove style. The toolbar button removes all `&` codes from the whole sign, or from the selection when
  there is one. The sign is put into Recent first, so a misclick can be undone from there.
- Paste. The toolbar button splits the clipboard on line breaks and fills the sign from the line you are
  on downward. Lines beyond the fourth are dropped, tabs become spaces.
- Emoji. The toolbar button opens a grid of single characters. Only characters the current font can draw
  are shown. A click inserts the character at the cursor.
- A width bar right of each line shows how much of the line is used, counting the codes: green below 80 %,
  amber from 80 %, red from 95 %.
- A text that is wider than the sign allows (90 GUI pixels on signs, 60 on hanging signs) is not
  inserted. The target line flashes red for 220 ms. Nothing is cut off.

The text sent to the server is the raw text with `&` codes. The mod never converts them to `§`.
Whether a server turns `&` codes into colors is up to the server or its plugins.

## Install

1. Install Fabric Loader 0.19.5 or newer and Java 25.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) and `sign-helper-<version>.jar` into `mods/`.

Fabric API is required. The mod runs on the client only, so it can join servers that do not have it.

## Codes

Codes are case-insensitive: `&A` equals `&a`. Hex colors are not supported.

| Code | Effect | Code | Effect |
|---|---|---|---|
| `&0` | black | `&8` | dark gray |
| `&1` | dark blue | `&9` | blue |
| `&2` | dark green | `&a` | green |
| `&3` | dark aqua | `&b` | aqua |
| `&4` | dark red | `&c` | red |
| `&5` | dark purple | `&d` | light purple |
| `&6` | gold | `&e` | yellow |
| `&7` | gray | `&f` | white |
| `&k` | obfuscated | `&l` | bold |
| `&m` | strikethrough | `&n` | underline |
| `&o` | italic | `&r` | reset |

## Big Sign Writer

Tested with Big Sign Writer 3.1.1+26.3. Both mods add widgets to the same editor. paraf0x Signs reads the
rectangles of the widgets that are already on the screen and places its panels around them, so they
do not overlap. Typing and the Big Sign Writer controls keep working.

## Storage

History and saved signs live in `config/sign-helper.json`, with the wood type and the hanging flag of each sign. Files from version 0.1.0 load with wood `oak`. A file that cannot be parsed is renamed to
`sign-helper.json.broken` and the mod starts with empty lists.

## Build

```
scripts/build.sh test        # unit tests
scripts/build.sh build       # build/libs/sign-helper-<version>.jar
scripts/gametest.sh panel    # client gametest, also: insert, paste, emoji, hanging, record
scripts/fetch-bsw.sh         # Big Sign Writer into libs-dev/
scripts/gametest.sh panel bsw
```

The scripts run Gradle in the `hk-gametest` Docker image. Set `SIGNHELPER_ONLINE=1` when the Gradle
cache is empty. Gametest screenshots land in `build/gametest/`.

## License

MIT
