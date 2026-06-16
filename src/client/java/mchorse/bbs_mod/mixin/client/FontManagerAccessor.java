package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.font.FontManager;
import net.minecraft.client.font.FontStorage;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

/**
 * Exposes {@link FontManager}'s private storage map so the BBS UI font
 * picker can enumerate every font Identifier registered by Minecraft and
 * any installed resourcepack — without having to hardcode the list.
 */
@Mixin(FontManager.class)
public interface FontManagerAccessor
{
    @Accessor("fontStorages")
    Map<Identifier, FontStorage> bbs$getFontStorages();
}
