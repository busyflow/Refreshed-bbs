package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.font.FontStorage;
import net.minecraft.client.font.GlyphAtlasTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

/**
 * Exposes {@link FontStorage}'s private glyph-atlas page list. The BBS UI
 * font system uses it to flip atlas filtering from {@code GL_NEAREST} (the
 * vanilla pixel-art default) to {@code GL_LINEAR} for custom user-chosen
 * fonts — that's the difference between blocky TTF text and crisp TTF text.
 * The vanilla default font's atlases are never touched.
 */
@Mixin(FontStorage.class)
public interface FontStorageAccessor
{
    @Accessor("glyphAtlases")
    List<GlyphAtlasTexture> bbs$getGlyphAtlases();
}
