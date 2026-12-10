paraf0x Signs adds panels to the sign editor screen. It does nothing outside that screen: no keybindings, no HUD, no changes to the world.

## Features

- Toolbar with the 16 color swatches and buttons for bold, italic, underline, strikethrough, obfuscated and reset. A click inserts the `&` code at the cursor. With a selection, the code wraps the selected text.
- Live preview next to the sign. It draws the lines with the codes applied, in the wood type and on the side (front or back) you are editing. Signs and hanging signs are supported.
- Recent holds the last 10 finished signs. Saved holds the signs you keep, with a search field that ignores color codes and case. Each card is drawn in the wood of the sign it came from.
- Click a card to fill all four lines, or click one line of a card to replace the line you are editing.
- Templates: a saved sign with `{name}` in it opens a dialog with one field per placeholder.
- Style transfer: the brush button on a saved card applies its colors and styles to the open sign.
- Remove style, Paste (fills lines from the clipboard) and an emoji grid limited to characters the font can draw.
- A width bar per line, counting the codes. Text that is wider than the sign allows is not inserted, and the line flashes red.

The text sent to the server is the raw text with `&` codes. The mod never converts them to `§`. Whether a server turns `&` codes into colors depends on the server or its plugins. Hex colors are not supported.

## Big Sign Writer

Tested with Big Sign Writer 3.1.1+26.3. paraf0x Signs reads the position of the widgets that are already on the screen and places its panels around them. Typing and the Big Sign Writer controls keep working.

## Usage

Open any sign editor, by placing a sign or by right-clicking an existing one. The panels appear on their own.

## Requirements

- Minecraft 26.3, Fabric Loader 0.19.5 or newer, Java 25
- Fabric API

The mod runs on the client only. It can join servers that do not have it installed.

## Config

History and saved signs are stored in `config/sign-helper.json`. A file that cannot be parsed is renamed to `sign-helper.json.broken` and the mod starts with empty lists.

Source and issues: https://github.com/paraf0x/sign-helper
