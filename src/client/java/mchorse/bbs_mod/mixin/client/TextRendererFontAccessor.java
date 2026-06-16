package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.font.FontStorage;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.function.Function;

/**
 * Exposes the private {@code fontStorageAccessor} on {@link TextRenderer} so
 * the BBS UI can construct a sibling {@code TextRenderer} that reuses
 * vanilla's resourcepack-driven font pipeline but locks every glyph lookup
 * to a single Identifier — see {@link mchorse.bbs_mod.client.font.BBSFonts}.
 */
@Mixin(TextRenderer.class)
public interface TextRendererFontAccessor
{
    @Accessor("fontStorageAccessor")
    Function<Identifier, FontStorage> bbs$getFontStorageAccessor();
}
