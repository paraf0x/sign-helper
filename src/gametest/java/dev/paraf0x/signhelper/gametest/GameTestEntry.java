package dev.paraf0x.signhelper.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import dev.paraf0x.signhelper.SignHelperClient;
import dev.paraf0x.signhelper.format.FormatCodes;
import dev.paraf0x.signhelper.history.History;
import dev.paraf0x.signhelper.history.SignEntry;
import dev.paraf0x.signhelper.ui.EntryListWidget;
import dev.paraf0x.signhelper.ui.FormatToolbar;
import dev.paraf0x.signhelper.ui.Layout;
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
        if (!List.of("panel", "insert", "hanging", "record").contains(scenario)) {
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
            shot("panel-scale" + scale);
        }
    }

    private void insert() {
        openSign(WALL, "oak_wall_sign[facing=south]", true);
        checkWidgets();
        History h = SignHelperClient.history();
        SignEntry saved0 = h.saved().get(0);
        int savedBefore = h.saved().size();
        int[] saved = list("Saved");
        // Name row of the first saved entry: below the 12 px title and the search field (16 px + gap).
        click(saved[0] + 12, firstRowY(saved) + 8);
        ctx.waitTicks(3);
        check("saved name row fills all four lines", Arrays.asList(messages()).equals(saved0.lines()),
            Arrays.toString(messages()));

        // Line 3 (index 2) takes one line of the newest recent entry.
        ctx.getInput().pressKey(InputConstants.KEY_DOWN);
        ctx.getInput().pressKey(InputConstants.KEY_DOWN);
        SignEntry recent0 = h.recent().get(0);
        int[] recent = list("Recent");
        int firstLine = 0;
        while (recent0.lines().get(firstLine).isBlank()) firstLine++;
        click(recent[0] + 12, recent[1] + 12 + 16 + 6);
        ctx.waitTicks(3);
        check("recent line row replaces line 3", recent0.lines().get(firstLine).equals(message(2)), message(2));
        check("line 1 untouched by the line insert", saved0.lines().get(0).equals(message(0)), message(0));

        // &c swatch with line 2 selected.
        ctx.getInput().pressKey(InputConstants.KEY_UP);
        String before = message(1);
        int[] swatch = swatch('c');
        click(swatch[0], swatch[1]);
        ctx.waitTicks(3);
        check("c swatch appends &c to line 2", (before + "&c").equals(message(1)), before + " -> " + message(1));
        check("only line 2 changed by the swatch", recent0.lines().get(firstLine).equals(message(2)), message(2));
        shot("insert-after");

        // Save sign must not keep focus: later keys go to the sign, Space does not save again.
        click(saveButtonCenter()[0], saveButtonCenter()[1]);
        ctx.waitTicks(3);
        check("Save sign adds one saved entry", h.saved().size() == savedBefore + 1, h.saved().size());
        check("no widget keeps focus after the click", on(mc -> mc.gui.screen().getFocused() == null), on(mc -> mc.gui.screen().getFocused()));
        // Line 2 is at the width limit, so type on the empty line 4.
        ctx.getInput().pressKey(InputConstants.KEY_DOWN);
        ctx.getInput().pressKey(InputConstants.KEY_DOWN);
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

    private void hanging() {
        openSign(HANGING, "cherry_hanging_sign[rotation=0,attached=false]", false);
        check("hanging sign opens the hanging editor", on(mc -> mc.gui.screen() instanceof HangingSignEditScreen), on(mc -> mc.gui.screen()));
        checkWidgets();
        ctx.getInput().typeChars("&dBack side");
        ctx.getInput().pressKey(InputConstants.KEY_RETURN);
        ctx.getInput().typeChars("&e&nUnder");
        ctx.waitTicks(3);
        check("hanging back side takes typing", "&dBack side".equals(message(0)), message(0));
        shot("hanging");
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
        check("recent still holds at most 10", recent.size() <= 10, recent.size());
        long same = recent.stream().filter(e -> "&aRecorded sign".equals(e.lines().get(0))).count();
        check("recorded once", same == 1, same);
        openSign(WALL_2, "oak_wall_sign[facing=south]", true);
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
        String[] colors = {"&1", "&2", "&3", "&4", "&5", "&6", "&9", "&a", "&b", "&c", "&d", "&e", "&3", "&5"};
        for (int i = 0; i < names.length; i++) {
            h.save(new SignEntry(List.of(colors[i] + "&l" + names[i], "&aB " + (i + 1) * 8 + " &7: &cS " + (i + 1) * 4,
                i % 2 == 0 ? "&7Ask the owner" : "", "")));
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
        return on(mc -> (int) mc.gui.screen().children().stream().filter(c -> c instanceof EntryListWidget).count());
    }

    private GuiEventListener toolbar() {
        return on(mc -> mc.gui.screen().children().stream().filter(c -> c instanceof FormatToolbar).findFirst().orElse(null));
    }

    /** {x, y, w, h} of the entry list with this title, in GUI pixels. */
    private int[] list(String title) {
        return on(mc -> mc.gui.screen().children().stream()
            .filter(c -> c instanceof EntryListWidget w && w.getMessage().getString().equals(title))
            .map(c -> (EntryListWidget) c)
            .map(w -> new int[] {w.getX(), w.getY(), w.getWidth(), w.getHeight()})
            .findFirst().orElseThrow());
    }

    /** Top of the first row in the saved list: widget top plus the 12 px title. */
    private static int firstRowY(int[] list) {
        return list[1] + 12;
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
        ctx.runOnClient(mc -> mc.gui.toastManager().clear());
        ctx.getInput().setCursorPos(1, 1); // keep the mouse off every widget so no tooltip shows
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
