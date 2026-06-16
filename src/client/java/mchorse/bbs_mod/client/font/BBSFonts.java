package mchorse.bbs_mod.client.font;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.mixin.client.FontManagerAccessor;
import mchorse.bbs_mod.mixin.client.FontStorageAccessor;
import mchorse.bbs_mod.mixin.client.MinecraftClientFontAccessor;
import mchorse.bbs_mod.mixin.client.TextRendererFontAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.FontManager;
import net.minecraft.client.font.FontStorage;
import net.minecraft.client.font.GlyphAtlasTexture;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Function;

/**
 * BBS UI font system.
 *
 * <p>Scope: this only affects text that goes through {@code Batcher2D}
 * (i.e. the BBS UI). Vanilla {@code MinecraftClient.textRenderer} is left
 * exactly as-is, so nametags, item tooltips, the in-world {@code bbs:label}
 * form and every other vanilla text path keep whatever font ModernUI (or
 * the bare vanilla pipeline) chose for them.
 *
 * <p><b>Two routes</b>:
 *
 * <ol>
 *  <li><b>Locked-accessor custom font</b> — when the user picks a custom
 *      font Identifier (e.g. {@code bbs:inter_frozen}) in BBS settings, we
 *      wrap vanilla's font-storage accessor so every glyph lookup is
 *      forced to that Identifier. Measurement, shadows, kerning all come
 *      from vanilla MC's pipeline — just pinned to a different font.</li>
 *  <li><b>Vanilla</b> — when no custom font is picked, returns
 *      {@code MinecraftClient.textRenderer} as-is, which ModernUI then
 *      decorates globally (via its own mixins) if it's installed and not
 *      flipped to KEEP_ALL by {@link ModernUIFontToggle}.</li>
 * </ol>
 *
 * <p>The earlier AWT-rasterised smooth-font path was removed when we
 * pivoted to ModernUI-MC as the smooth-font provider. ModernUI installs
 * its own text engine globally, so BBS doesn't need a renderer-replacement
 * here — the F8 keybind drives it through ModernUIFontToggle instead.
 *
 * <p>Setting changes apply live because the renderer is re-resolved on
 * every call.
 */
public final class BBSFonts
{
    public static final Identifier DEFAULT_FONT = new Identifier("minecraft", "default");

    private static TextRenderer cachedCustomRenderer;

    /** Atlas pages we've already flipped to LINEAR filter — keyed by identity
     *  so a hot-swapped FontStorage (resourcepack reload) gets re-tweaked
     *  automatically when its new atlas instances first appear. Weak so we
     *  don't pin dead atlases after a pack swap. */
    private static final Set<GlyphAtlasTexture> linearizedAtlases =
        Collections.newSetFromMap(new WeakHashMap<>());

    private BBSFonts() {}

    /**
     * Returns the {@link TextRenderer} the BBS UI should draw text with.
     * Falls back to the vanilla renderer when the setting is unset, points
     * at the default font, or the accessor mixins haven't initialised yet
     * (very early calls before {@code MinecraftClient.textRenderer} exists).
     */
    public static TextRenderer getTextRenderer()
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        TextRenderer vanilla = mc == null ? null : mc.textRenderer;

        if (vanilla == null)
        {
            return vanilla;
        }

        Identifier id = currentFontIdentifier();
        boolean customFont = id != null && !DEFAULT_FONT.equals(id);

        if (!customFont)
        {
            return vanilla;
        }

        Function<Identifier, FontStorage> vanillaAccessor =
            ((TextRendererFontAccessor) (Object) vanilla).bbs$getFontStorageAccessor();

        if (cachedCustomRenderer == null)
        {
            if (vanillaAccessor == null)
            {
                return vanilla;
            }

            /* Lock every Identifier lookup to whatever the BBS UI font
             * setting currently points at. We don't capture the Identifier
             * here — we re-read the setting on each call so flipping the
             * picker in the settings panel takes effect immediately. */
            cachedCustomRenderer = new TextRenderer(
                ignored -> vanillaAccessor.apply(currentFontIdentifier()),
                false
            );
        }

        /* Flip atlas filtering to LINEAR for the active custom font. Vanilla
         * binds glyph atlases with GL_NEAREST (the pixel-art default), which
         * is correct for the bitmap minecraft:default font but turns TTF
         * fonts blocky/choppy — every soft AA edge gets sampled as hard
         * pixels. LINEAR samples them as smooth gradients, which is the bulk
         * of the visual difference between a stock MC TTF render and a
         * proper anti-aliased one. The default font is never touched (we
         * returned early above). */
        ensureLinearAtlases(vanilla, id);

        return cachedCustomRenderer;
    }

    /**
     * Set the GL filter on every glyph-atlas page of the given font to LINEAR.
     * Idempotent (skips pages we've already done) and resilient — atlas pages
     * may be added lazily as new glyphs are requested, so we re-scan every
     * call but only do the GL work once per page.
     */
    private static void ensureLinearAtlases(TextRenderer vanilla, Identifier id)
    {
        if (!RenderSystem.isOnRenderThread())
        {
            return;
        }

        Function<Identifier, FontStorage> accessor =
            ((TextRendererFontAccessor) (Object) vanilla).bbs$getFontStorageAccessor();

        if (accessor == null)
        {
            return;
        }

        FontStorage storage;

        try
        {
            storage = accessor.apply(id);
        }
        catch (Throwable t)
        {
            return;
        }

        if (storage == null)
        {
            return;
        }

        List<GlyphAtlasTexture> atlases;

        try
        {
            atlases = ((FontStorageAccessor) (Object) storage).bbs$getGlyphAtlases();
        }
        catch (Throwable t)
        {
            return;
        }

        if (atlases == null || atlases.isEmpty())
        {
            return;
        }

        for (GlyphAtlasTexture atlas : atlases)
        {
            if (linearizedAtlases.add(atlas))
            {
                try
                {
                    ((AbstractTexture) atlas).setFilter(true, false);
                }
                catch (Throwable t)
                {
                    /* setFilter requires an active GL context — if we ever
                     * race it (shouldn't, we just checked the render thread)
                     * silently bail; the next call will retry. */
                    linearizedAtlases.remove(atlas);
                }
            }
        }
    }

    /**
     * Reads the configured BBS UI font Identifier. Tolerant of nulls,
     * empties and invalid Identifier strings (falls back to default).
     */
    public static Identifier currentFontIdentifier()
    {
        if (mchorse.bbs_mod.BBSSettings.uiFont == null)
        {
            return DEFAULT_FONT;
        }

        String raw = mchorse.bbs_mod.BBSSettings.uiFont.get();

        if (raw == null || raw.isEmpty())
        {
            return DEFAULT_FONT;
        }

        Identifier parsed = Identifier.tryParse(raw);

        return parsed != null ? parsed : DEFAULT_FONT;
    }

    /**
     * Returns every font Identifier registered with the vanilla
     * {@link FontManager}, including resourcepack contributions. The
     * default font is always first so the picker opens on a sensible
     * baseline. Sorted alphabetically otherwise.
     */
    public static List<Identifier> availableFonts()
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc == null)
        {
            return Collections.singletonList(DEFAULT_FONT);
        }

        FontManager fm = ((MinecraftClientFontAccessor) (Object) mc).bbs$getFontManager();

        if (fm == null)
        {
            return Collections.singletonList(DEFAULT_FONT);
        }

        Map<Identifier, FontStorage> storages = ((FontManagerAccessor) (Object) fm).bbs$getFontStorages();

        if (storages == null || storages.isEmpty())
        {
            return Collections.singletonList(DEFAULT_FONT);
        }

        List<Identifier> ids = new ArrayList<>(storages.keySet());

        ids.sort(Comparator.comparing(Identifier::toString));

        /* Hoist the default to the top of the list so the picker leads
         * with the safe baseline regardless of alphabetical order. */
        if (ids.remove(DEFAULT_FONT))
        {
            ids.add(0, DEFAULT_FONT);
        }
        else
        {
            ids.add(0, DEFAULT_FONT);
        }

        return ids;
    }
}
