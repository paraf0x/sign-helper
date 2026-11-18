package dev.paraf0x.signhelper.mixin;

import net.minecraft.client.gui.screens.inventory.SignEditScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SignEditScreen.class)
public interface SignEditScreenAccessor {
    /** Height in texture pixels of the sign board that the screen draws (wall sign vs standing sign). */
    @Accessor("displayedHeight")
    int signhelper$displayedHeight();
}
