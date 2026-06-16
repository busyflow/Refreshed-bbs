package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.FontManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes the private {@link FontManager} field on {@link MinecraftClient}
 * so the BBS UI font picker can read the registered font Identifiers
 * (vanilla {@code default}, {@code alt}, {@code uniform}, {@code illageralt}
 * plus anything else added through resourcepacks).
 */
@Mixin(MinecraftClient.class)
public interface MinecraftClientFontAccessor
{
    @Accessor("fontManager")
    FontManager bbs$getFontManager();
}
