package dev.paraf0x.signhelper;

import dev.paraf0x.signhelper.history.History;
import dev.paraf0x.signhelper.history.Store;
import java.nio.file.Path;
import dev.paraf0x.signhelper.ui.SignScreenHost;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SignHelperClient implements ClientModInitializer {
    private static final Logger LOG = LoggerFactory.getLogger("sign-helper");
    private static History history = new History();
    private static Path file;

    public static History history() { return history; }

    /** Swaps the history (gametests) and keeps writing the config file on changes. */
    public static void replaceHistory(History h) {
        history = h;
        if (file != null) h.addChangeListener(() -> {
            try {
                Store.write(file, h);
            } catch (RuntimeException ex) {
                LOG.error("Could not write {}", file, ex);
            }
        });
    }

    @Override
    public void onInitializeClient() {
        file = FabricLoader.getInstance().getConfigDir().resolve("sign-helper.json");
        replaceHistory(Store.load(file));
        // After init, so widgets that other mods add in their own init hooks are already in children().
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (screen instanceof SignScreenHost host) host.signhelper$build();
        });
    }
}
