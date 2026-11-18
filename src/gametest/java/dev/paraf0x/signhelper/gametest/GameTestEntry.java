package dev.paraf0x.signhelper.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import dev.paraf0x.signhelper.SignHelperClient;
import dev.paraf0x.signhelper.format.FormatCodes;
import dev.paraf0x.signhelper.history.History;
import dev.paraf0x.signhelper.history.SignEntry;
import dev.paraf0x.signhelper.ui.SignCardStack;
import dev.paraf0x.signhelper.ui.FormatToolbar;
import dev.paraf0x.signhelper.ui.Layout;
import dev.paraf0x.signhelper.ui.Rect;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.gui.screens.inventory.HangingSignEditScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.sounds.SoundSource;

/**
 * Client gametest for the sign editor panels in a singleplayer superflat world. The editor is opened
 * with LocalPlayer.openTextEdit on a placed sign; clicks go through the test input at widget positions.
 */
public final class GameTestEntry implements FabricClientGameTest {
    private static final int SECOND = 20;
    private static final BlockPos WALL = new BlockPos(3, -60, 3);
    private static final BlockPos WALL_2 = new BlockPos(6, -60, 3);
    private static final BlockPos HANGING = new BlockPos(9, -60, 3);
    private static final BlockPos WALL_3 = new BlockPos(12, -60, 3);

    private final List<String> failed = new ArrayList<>();
    private int checks;
    private String scenario = "?";
    private String suffix = "";
    private ClientGameTestContext ctx;
    private TestServerContext server;
    private TestServerConnection connection;

    @Override
    public void runTest(ClientGameTestContext context) {
        ctx = context;
        scenario = System.getProperty("signhelper.gametest.scenario", "");
        suffix = System.getProperty("signhelper.gametest.suffix", "");
        int scale = Integer.parseInt(System.getProperty("signhelper.gametest.guiScale", "2"));
        if (!List.of("panel", "insert", "paste", "emoji", "hanging", "record").contains(scenario)) {
            throw new IllegalArgumentException("unknown scenario '" + scenario + "'");
        }
        ctx.runOnClient(mc -> {
            mc.options.pauseOnLostFocus = false;
            mc.options.guiScale().set(scale);
            mc.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
        });
        try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
            server = sp.getServer();
            connection = sp.getConnection();
            server.runCommand("gamemode creative Tester");
            server.runCommand("tp Tester 6.5 -60 8.5");
            connection.waitForChunksDownload();
            ctx.waitTicks(10);
            seedHistory();
            switch (scenario) {
                case "panel" -> panel();
                case "insert" -> insert();
                case "paste" -> paste();
                case "emoji" -> emoji();
                case "hanging" -> hanging();
                case "record" -> record();
                default -> throw new IllegalStateException();
            }
        } catch (Throwable t) {
            failed.add("threw " + t);
            throw t;
        } finally {
            report();
        }
    }

    // ------------------------------------------------------------------ scenarios

    private void panel() {
        openSign(WALL, "oak_wall_sign[facing=south]", true);
        checkWidgets();
        int glyphs = on(mc -> dev.paraf0x.signhelper.ui.FontGlyphs.emojis(mc.font).size());
        check("emoji glyph filter keeps characters", glyphs > 0,
            glyphs + " of " + dev.paraf0x.signhelper.format.Emojis.CANDIDATES.size());
        ctx.getInput().typeChars("&1&lDiamond Shop");
        ctx.getInput().pressKey(InputConstants.KEY_RETURN);
        ctx.getInput().typeChars("&aB 64 &7: &cS 32");
        ctx.waitTicks(3);
        check("typing reaches line 1", "&1&lDiamond Shop".equals(message(0)), message(0));
        check("typing reaches line 2", "&aB 64 &7: &cS 32".equals(message(1)), message(1));
        for (int scale : new int[] {2, 3, 4}) {
            // Vanilla caps the GUI scale so the GUI stays at least 320x240: scale 4 needs a 960 px high window.
            if (scale == 4) {
                ctx.getInput().resizeWindow(1280, 960);
                ctx.waitTicks(5);
            }
            setScale(scale);
            int applied = on(mc -> mc.getWindow().getGuiScale()).intValue();
            check("GUI scale " + scale + " applied", applied == scale, applied);
            check("widgets survive GUI scale " + scale, panelCount() == 2 && toolbar() != null, panelCount());
            check("text survives GUI scale " + scale, "&1&lDiamond Shop".equals(message(0)), message(0));
            int[] bd = backdrop();
            int gh = on(mc -> mc.getWindow().getGuiScaledHeight());
            check("backdrop runs full height at scale " + scale, bd[1] == 0 && bd[1] + bd[3] == gh && bd[2] > 0,
                Arrays.toString(bd) + " of " + gh);
            pull("Saved", 1);
            shotKeepMouse("panel-scale" + scale);
            if (scale == 2) emojiGridClosesWithEsc();
        }
    }

    /** The emoji grid opens from the toolbar; Esc closes the grid but not the editor. */
    private void emojiGridClosesWithEsc() {
        var emoji = on(mc -> ((FormatToolbar) toolbar()).emojiRect());
        click(emoji.x() + emoji.w() / 2, emoji.y() + emoji.h() / 2);
        ctx.waitTicks(3);
        check("emoji button opens the grid", gridRect() != null, "no grid");
        ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
        ctx.waitTicks(3);
        check("Esc closes the emoji grid and keeps the editor open",
            on(mc -> mc.gui.screen() instanceof AbstractSignEditScreen) && gridRect() == null, "screen");
    }

    private void insert() {
        openSign(WALL, "oak_wall_sign[facing=south]", true);
        checkWidgets();
        History h = SignHelperClient.history();
        SignEntry saved0 = h.saved().get(0);
        int savedBefore = h.saved().size();

        // Saved card 0: pull it out, click its empty fourth line, which inserts the whole sign.
        pull("Saved", 0);
        click(cardX("Saved"), lineY("Saved", 0, 3));
        ctx.waitTicks(3);
        check("click on a card inserts all four lines", Arrays.asList(messages()).equals(saved0.lines()),
            Arrays.toString(messages()));

        // Insert-all button on a saved card with four non-empty lines: fills every editor line.
        List<SignEntry> savedList = h.saved();
        int full = -1;
        for (int i = 0; i < Math.min(savedList.size(), 8) && full < 0; i++) {
            SignEntry c = savedList.get(i);
            if (c.lines().stream().noneMatch(String::isBlank) && !dev.paraf0x.signhelper.edit.Templates.isTemplate(c)) full = i;
        }
        check("seed has a full non-template saved card", full >= 0, "none in the first 8");
        if (full >= 0) {
            SignEntry fullCard = savedList.get(full);
            pull("Saved", full);
            int[] all = insertAllButton("Saved", full);
            hover(all[0], all[1]);
            shotKeepMouse("insert-all");
            click(all[0], all[1]);
            ctx.waitTicks(3);
            check("insert-all button fills all four lines", Arrays.asList(messages()).equals(fullCard.lines()),
                Arrays.toString(messages()) + " vs " + fullCard.lines());
        }

        // Template card (Potion Bar, line 3 is {owner}): the dialog opens, an outside click closes it without passing through.
        String[] beforeOutside = messages();
        pull("Saved", 3);
        click(cardX("Saved"), lineY("Saved", 3, 3));
        ctx.waitTicks(3);
        check("template card opens the dialog", dialogRect() != null, "no dialog");
        int[] sw = swatch('c');
        click(sw[0], sw[1]);
        ctx.waitTicks(3);
        check("outside click closes the dialog", dialogRect() == null, "dialog still open");
        check("outside click does not reach the swatch under it", Arrays.equals(beforeOutside, messages()),
            Arrays.toString(messages()));

        pull("Saved", 3);
        click(cardX("Saved"), lineY("Saved", 3, 3));
        ctx.waitTicks(3);
        check("dialog opens again", dialogRect() != null, "no dialog");
        shot("template-dialog");
        ctx.getInput().typeChars("Steve");
        ctx.waitTicks(2);
        check("typing in the dialog leaves the sign alone", Arrays.equals(beforeOutside, messages()), Arrays.toString(messages()));
        var dlg = dialogRect();
        click(dlg[0] + dlg[2] - 6 - 28, dlg[1] + dlg[3] - 6 - 8); // Insert button
        ctx.waitTicks(3);
        check("Insert fills the template", Arrays.asList("&4&lPotion Bar", "&aB 32 &7: &cS 16", "&8Steve", "").equals(Arrays.asList(messages())),
            Arrays.toString(messages()));
        check("dialog closes after Insert", dialogRect() == null, "dialog still open");

        // Remove style, no selection: the whole sign loses its codes and the old sign lands in Recent.
        List<String> signBefore = Arrays.asList(messages());
        var rm = on(mc -> ((FormatToolbar) toolbar()).removeStyleRect());
        click(rm.x() + rm.w() / 2, rm.y() + rm.h() / 2);
        ctx.waitTicks(3);
        check("remove style strips every line", Arrays.asList("Potion Bar", "B 32 : S 16", "Steve", "").equals(Arrays.asList(messages())),
            Arrays.toString(messages()));
        check("remove style records the old sign in Recent", h.recent().get(0).lines().equals(signBefore), h.recent().get(0).lines());

        // Style transfer from saved card 1 (Iron Shop): same word counts, so word n gets the codes before word n.
        pull("Saved", 1);
        int[] brush = brush("Saved", 1);
        click(brush[0], brush[1]);
        ctx.waitTicks(3);
        check("style transfer applies the card style", Arrays.asList("&2&lPotion Bar", "&aB 32 &7: &cS 16", "Steve", "").equals(Arrays.asList(messages())),
            Arrays.toString(messages()));

        // Remove style on a selection that cuts "&l" in half: "&2&" selected on line 1.
        ctx.runOnClient(mc -> signField().setSelectionRange(3, 0));
        click(rm.x() + rm.w() / 2, rm.y() + rm.h() / 2);
        ctx.waitTicks(3);
        check("remove style on a selection takes the half code too", "Potion Bar".equals(message(0)), message(0));
        check("remove style on a selection leaves other lines", "&aB 32 &7: &cS 16".equals(message(1)), message(1));

        // Line 3 (index 2) takes the first line of the newest recent entry.
        ctx.getInput().pressKey(InputConstants.KEY_DOWN);
        ctx.getInput().pressKey(InputConstants.KEY_DOWN);
        String recentLine = h.recent().get(0).lines().get(0);
        pull("Recent", 0);
        click(cardX("Recent"), lineY("Recent", 0, 0));
        ctx.waitTicks(3);
        check("recent line click replaces line 3", recentLine.equals(message(2)), message(2) + " vs " + recentLine);
        check("line 2 untouched by the line insert", "&aB 32 &7: &cS 16".equals(message(1)), message(1));

        // &c swatch on line 3.
        String before = message(2);
        int[] swatch = swatch('c');
        click(swatch[0], swatch[1]);
        ctx.waitTicks(3);
        check("c swatch appends &c to line 3", (before + "&c").equals(message(2)), before + " -> " + message(2));
        shot("insert-after");

        // Save sign must not keep focus: later keys go to the sign, Space does not save again.
        click(saveButtonCenter()[0], saveButtonCenter()[1]);
        ctx.waitTicks(3);
        check("Save sign adds one saved entry", h.saved().size() == savedBefore + 1, h.saved().size());
        check("no widget keeps focus after the click", on(mc -> mc.gui.screen().getFocused() == null), on(mc -> mc.gui.screen().getFocused()));
        ctx.getInput().pressKey(InputConstants.KEY_DOWN); // line 4 is empty
        ctx.getInput().typeChars("y x"); // the 'y' makes a stale Space-save a new entry instead of a duplicate
        ctx.waitTicks(3);
        check("typing after Save sign lands in the sign", "y x".equals(message(3)), message(3));
        check("Space after Save sign saves nothing", h.saved().size() == savedBefore + 1, h.saved().size());

        // Search box: Enter hands the keys back to the sign (and vanilla moves from line 3 to the next).
        ctx.getInput().pressKey(InputConstants.KEY_UP);
        click(searchCenter()[0], searchCenter()[1]);
        ctx.waitTicks(2);
        check("click focuses the search box", on(mc -> searchBox(mc).isFocused()), "unfocused");
        ctx.getInput().pressKey(InputConstants.KEY_RETURN);
        ctx.getInput().typeChars("Q");
        ctx.waitTicks(3);
        check("Enter in search unfocuses it", on(mc -> !searchBox(mc).isFocused()), "still focused");
        check("search stays empty after Enter", on(mc -> searchBox(mc).getValue().isEmpty()), on(mc -> searchBox(mc).getValue()));
        check("char after Enter lands in the sign", message(3).contains("Q"), Arrays.toString(messages()));
    }

    private void paste() {
        openSign(WALL, "oak_wall_sign[facing=south]", true);
        checkWidgets();
        ctx.runOnClient(mc -> mc.keyboardHandler.setClipboard("A\r\nB\r\nC\r\n"));
        ctx.getInput().typeChars("first");
        ctx.getInput().pressKey(InputConstants.KEY_RETURN); // cursor on line 2
        ctx.waitTicks(2);
        var paste = on(mc -> ((FormatToolbar) toolbar()).pasteRect());
        click(paste.x() + paste.w() / 2, paste.y() + paste.h() / 2);
        ctx.waitTicks(3);
        check("paste fills lines 2 to 4", Arrays.asList("first", "A", "B", "C").equals(Arrays.asList(messages())),
            Arrays.toString(messages()));
        shot("paste");
    }

    private void emoji() {
        openSign(WALL, "oak_wall_sign[facing=south]", true);
        checkWidgets();
        var emoji = on(mc -> ((FormatToolbar) toolbar()).emojiRect());
        click(emoji.x() + emoji.w() / 2, emoji.y() + emoji.h() / 2);
        ctx.waitTicks(3);
        int[] grid = gridRect();
        check("emoji grid opens", grid != null, "no grid");
        List<String> shown = on(mc -> gridEmojis());
        long missing = on(mc -> shown.stream().filter(e -> !dev.paraf0x.signhelper.ui.FontGlyphs.has(mc.font, e.codePointAt(0))).count());
        check("emoji grid shows characters", !shown.isEmpty(), shown.size());
        check("every shown character has a glyph", missing == 0, missing + " without glyph of " + shown.size());
        shot("emoji");
        click(grid[0] + 3 + 7, grid[1] + 3 + 7); // first cell
        ctx.waitTicks(3);
        check("click inserts the character", shown.get(0).equals(message(0)), message(0) + " vs " + shown.get(0));
        check("grid closes after the pick", gridRect() == null, "grid still open");
    }

    private void hanging() {
        openSign(HANGING, "cherry_hanging_sign[rotation=0,attached=false]", false);
        check("hanging sign opens the hanging editor", on(mc -> mc.gui.screen() instanceof HangingSignEditScreen), on(mc -> mc.gui.screen()));
        checkWidgets();
        List<SignEntry> saved = SignHelperClient.history().saved();
        check("seed holds hanging cards", saved.get(4).hanging() && saved.get(9).hanging(), "no hanging seed");
        ctx.getInput().typeChars("&dBack side");
        ctx.getInput().pressKey(InputConstants.KEY_RETURN);
        ctx.getInput().typeChars("&e&nUnder");
        ctx.waitTicks(3);
        check("hanging back side takes typing", "&dBack side".equals(message(0)), message(0));
        pull("Saved", 4); // Spawn, a hanging card
        shotKeepMouse("hanging");
        ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
        ctx.waitFor(mc -> mc.gui.screen() == null, 2 * SECOND);
        SignEntry rec = SignHelperClient.history().recent().get(0);
        check("recorded back side keeps hanging and wood", rec.hanging() && "cherry".equals(rec.wood())
            && "&dBack side".equals(rec.lines().get(0)), rec);
    }

    private void record() {
        openSign(WALL, "oak_wall_sign[facing=south]", true);
        checkWidgets();
        ctx.getInput().typeChars("&aRecorded sign");
        ctx.waitTicks(2);
        ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
        ctx.waitFor(mc -> mc.gui.screen() == null, 2 * SECOND);
        List<SignEntry> recent = SignHelperClient.history().recent();
        check("closed sign is first in recent", !recent.isEmpty() && "&aRecorded sign".equals(recent.get(0).lines().get(0)),
            recent.isEmpty() ? "empty" : recent.get(0).lines());
        check("oak sign records wood oak", "oak".equals(recent.get(0).wood()) && !recent.get(0).hanging(), recent.get(0));
        check("recent still holds at most 10", recent.size() <= 10, recent.size());
        long same = recent.stream().filter(e -> "&aRecorded sign".equals(e.lines().get(0))).count();
        check("recorded once", same == 1, same);

        openSign(WALL_2, "cherry_wall_sign[facing=south]", true);
        ctx.getInput().typeChars("&dCherry sign");
        ctx.waitTicks(2);
        ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
        ctx.waitFor(mc -> mc.gui.screen() == null, 2 * SECOND);
        SignEntry cherry = SignHelperClient.history().recent().get(0);
        check("cherry sign keeps wood cherry", "cherry".equals(cherry.wood()) && !cherry.hanging()
            && "&dCherry sign".equals(cherry.lines().get(0)), cherry);

        openSign(HANGING, "bamboo_hanging_sign[rotation=0,attached=false]", true);
        ctx.getInput().typeChars("&bBamboo");
        ctx.waitTicks(2);
        ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
        ctx.waitFor(mc -> mc.gui.screen() == null, 2 * SECOND);
        SignEntry bamboo = SignHelperClient.history().recent().get(0);
        check("hanging sign keeps wood bamboo and the hanging flag", "bamboo".equals(bamboo.wood()) && bamboo.hanging()
            && "&bBamboo".equals(bamboo.lines().get(0)), bamboo);

        openSign(WALL_3, "oak_wall_sign[facing=south]", true);
        checkWidgets();
        shot("record");
    }

    // ------------------------------------------------------------------ driving

    private void seedHistory() {
        History h = new History();
        // Oldest first: the last recorded entry ends up on top of the recent list.
        h.recordFinished(new SignEntry(List.of("&6&lSale", "&fAll items", "&c-50%", "")));
        h.recordFinished(new SignEntry(List.of("&2Farm", "&7Do not enter")));
        h.recordFinished(new SignEntry(List.of("&bFree", "&bWater", "", "&9&oRefill")));
        String[] names = {"Diamond Shop", "Iron Shop", "Wool Shop", "Potion Bar", "Spawn", "Nether Hub", "Mine Entry",
            "Farm 1", "Farm 2", "Library", "Bank", "Post Office", "Docks", "Arena"};
        String[] woods = {"oak", "spruce", "birch", "cherry", "dark_oak", "jungle", "crimson", "warped"};
        String[] colors = {"&1", "&2", "&3", "&4", "&5", "&6", "&9", "&a", "&b", "&c", "&d", "&e", "&3", "&5"};
        for (int i = 0; i < names.length; i++) {
            h.save(new SignEntry(List.of(colors[i] + "&l" + names[i], "&aB " + (i + 1) * 8 + " &7: &cS " + (i + 1) * 4,
                i == 3 ? "&8{owner}" : i % 2 == 0 ? "&7Ask the owner" : "", i == 2 ? "&8Open daily" : ""), woods[i % woods.length], i % 5 == 4));
        }
        check("seed has 3 recent and 14 saved", h.recent().size() == 3 && h.saved().size() == 14,
            h.recent().size() + "/" + h.saved().size());
        SignHelperClient.replaceHistory(h);
    }

    private void openSign(BlockPos pos, String block, boolean front) {
        server.runCommand("setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " minecraft:" + block);
        connection.waitForClientboundPackets();
        ctx.waitFor(mc -> mc.level != null && mc.level.getBlockEntity(pos) instanceof SignBlockEntity, 10 * SECOND);
        ctx.runOnClient(mc -> mc.player.openTextEdit((SignBlockEntity) mc.level.getBlockEntity(pos), front ? SignTextSlot.FRONT : SignTextSlot.BACK));
        ctx.waitForScreen(AbstractSignEditScreen.class);
        ctx.waitTicks(5);
    }

    private void setScale(int scale) {
        ctx.runOnClient(mc -> mc.options.guiScale().set(scale));
        ctx.runOnClient(Minecraft::resizeGui);
        ctx.waitTicks(5);
    }

    private void checkWidgets() {
        check("two entry lists present", panelCount() == 2, panelCount());
        check("toolbar present", toolbar() != null, "toolbar");
    }

    private int panelCount() {
        return on(mc -> (int) mc.gui.screen().children().stream().filter(c -> c instanceof SignCardStack).count());
    }

    private GuiEventListener toolbar() {
        return on(mc -> mc.gui.screen().children().stream().filter(c -> c instanceof FormatToolbar).findFirst().orElse(null));
    }

    /** {x, y, w, h} of the entry list with this title, in GUI pixels. */
    private int[] list(String title) {
        return on(mc -> mc.gui.screen().children().stream()
            .filter(c -> c instanceof SignCardStack w && w.getMessage().getString().equals(title))
            .map(c -> (SignCardStack) c)
            .map(w -> new int[] {w.getX(), w.getY(), w.getWidth(), w.getHeight()})
            .findFirst().orElseThrow());
    }

    /** Top of card idx at rest (Recent has a 12 px title; the stack's cards sit 17 px apart). */
    private int cardTop(String title, int idx) {
        return list(title)[1] + (title.equals("Recent") ? 12 : 0) + idx * dev.paraf0x.signhelper.ui.CardStackLayout.STEP;
    }

    /** A point inside every card of the stack, open or closed. */
    private int cardX(String title) {
        return list(title)[0] + 30;
    }

    private int lineY(String title, int idx, int line) {
        return cardTop(title, idx) + 2 + line * 12 + 6;
    }

    private void hover(int guiX, int guiY) {
        double[] px = on(mc -> {
            var win = mc.getWindow();
            double f = win.getScreenWidth() / (double) win.getGuiScaledWidth();
            return new double[] {guiX * f, guiY * f};
        });
        ctx.getInput().setCursorPos(px[0], px[1]);
    }

    /** Moves the mouse onto card idx and waits for the 220 ms pull-out. */
    private void pull(String title, int idx) {
        hover(1, 1); // close any open card first, so the target sits at its resting position
        ctx.waitTicks(15);
        hover(cardX(title), lineY(title, idx, 0));
        ctx.waitTicks(20);
    }

    /** Center of the brush button of an open card. */
    private int[] brush(String title, int idx) {
        int cw = Math.clamp(list(title)[2] - 9 - 14 - 2, 40, 104);
        return new int[] {list(title)[0] + 9 + cw + 2 + 7, cardTop(title, idx) + 3 + 14 + 2 + 7};
    }

    private int[] insertAllButton(String title, int idx) {
        int cw = Math.clamp(list(title)[2] - 9 - 14 - 2, 40, 104);
        int slot = title.equals("Saved") ? 2 : 1;
        return new int[] {list(title)[0] + 9 + cw + 2 + 7, cardTop(title, idx) + 3 + slot * 16 + 7};
    }

    private Object screenField(Minecraft mc, String name) {
        try {
            Field f = AbstractSignEditScreen.class.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(mc.gui.screen());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private net.minecraft.client.gui.font.TextFieldHelper signField() {
        return (net.minecraft.client.gui.font.TextFieldHelper) screenField(Minecraft.getInstance(), "signField");
    }

    /** {x, y, w, h} of the template dialog, or null when it is closed. */
    private int[] dialogRect() {
        return on(mc -> screenField(mc, "signhelper$dialog") instanceof dev.paraf0x.signhelper.ui.TemplateDialog d
            ? new int[] {d.rect().x(), d.rect().y(), d.rect().w(), d.rect().h()} : null);
    }

    private int[] gridRect() {
        return on(mc -> screenField(mc, "signhelper$grid") instanceof dev.paraf0x.signhelper.ui.EmojiGrid g
            ? new int[] {g.rect().x(), g.rect().y(), g.rect().w(), g.rect().h()} : null);
    }

    private List<String> gridEmojis() {
        return ((dev.paraf0x.signhelper.ui.EmojiGrid) screenField(Minecraft.getInstance(), "signhelper$grid")).emojis();
    }

    /** {x, y, w, h} of the dark backdrop in GUI pixels. */
    private int[] backdrop() {
        Rect r = (Rect) on(mc -> screenField(mc, "signhelper$backdrop"));
        return new int[] {r.x(), r.y(), r.w(), r.h()};
    }

    /** Center of the color swatch with this key, from the toolbar's own column count. */
    private int[] swatch(char key) {
        GuiEventListener tb = toolbar();
        var w = (FormatToolbar) tb;
        int perRow = Layout.toolbarCols(w.getWidth());
        int index = -1;
        for (int i = 0; i < FormatCodes.COLORS.size(); i++) if (FormatCodes.COLORS.get(i).key() == key) index = i;
        int row = index / perRow, col = index % perRow;
        int x0 = w.getX() + col * w.getWidth() / perRow, x1 = w.getX() + (col + 1) * w.getWidth() / perRow;
        return new int[] {(x0 + x1) / 2, w.getY() + row * (Layout.TOOLBAR_CELL_H + Layout.TOOLBAR_ROW_GAP)
            + Layout.TOOLBAR_CELL_H / 2};
    }

    private static EditBox searchBox(Minecraft mc) {
        return (EditBox) mc.gui.screen().children().stream().filter(c -> c instanceof EditBox).findFirst().orElseThrow();
    }

    private int[] searchCenter() {
        return on(mc -> {
            var b = searchBox(mc);
            return new int[] {b.getX() + b.getWidth() / 2, b.getY() + b.getHeight() / 2};
        });
    }

    private int[] saveButtonCenter() {
        return on(mc -> mc.gui.screen().children().stream()
            .filter(c -> c instanceof Button b && b.getMessage().getString().equals("Save sign"))
            .map(c -> (Button) c).map(b -> new int[] {b.getX() + b.getWidth() / 2, b.getY() + b.getHeight() / 2})
            .findFirst().orElseThrow());
    }

    private void click(int guiX, int guiY) {
        double[] px = on(mc -> {
            var win = mc.getWindow();
            double f = win.getScreenWidth() / (double) win.getGuiScaledWidth();
            return new double[] {guiX * f, guiY * f};
        });
        ctx.getInput().setCursorPos(px[0], px[1]);
        ctx.waitTicks(1);
        ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        ctx.waitTicks(1);
    }

    private String[] messages() {
        return on(mc -> {
            try {
                Field f = AbstractSignEditScreen.class.getDeclaredField("messages");
                f.setAccessible(true);
                return ((String[]) f.get(mc.gui.screen())).clone();
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private String message(int i) {
        return messages()[i];
    }

    private <T> T on(Function<Minecraft, T> f) {
        return ctx.computeOnClient(f::apply);
    }

    private void shot(String name) {
        ctx.getInput().setCursorPos(1, 1); // keep the mouse off every widget so no tooltip shows
        shotKeepMouse(name);
    }

    private void shotKeepMouse(String name) {
        ctx.runOnClient(mc -> mc.gui.toastManager().clear());
        ctx.waitTicks(15); // let the 220 ms fill highlight fade
        Path png = ctx.takeScreenshot(name + suffix);
        String out = System.getProperty("signhelper.gametest.out");
        if (out != null) {
            try {
                Files.createDirectories(Path.of(out));
                Files.copy(png, Path.of(out, name + suffix + ".png"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    // ------------------------------------------------------------------ evidence

    private void check(String name, boolean pass, Object detail) {
        checks++;
        if (!pass) failed.add(name + " -- " + detail);
        System.out.println("GAMETEST " + scenario + suffix + " " + (pass ? "PASS" : "FAIL") + " " + name + " -- " + detail);
    }

    private void report() {
        System.out.println("GAMETEST " + scenario + suffix + " " + (failed.isEmpty() ? "PASS" : "FAIL") + " "
            + (checks - failed.size()) + "/" + checks + " checks");
        if (!failed.isEmpty()) throw new AssertionError("gametest failed: " + failed);
    }
}
