package mchorse.bbs_mod.ui.framework.background;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;

/**
 * Faithful, focused port of the orb radial gradients from
 * {@code bbs-studio-background-themes.html} — a dark base wash with three
 * soft, slowly drifting accent-coloured orbs and a central floor glow. This
 * replaces the flat editor background colour / wallpaper as the BBS backdrop,
 * so it sits behind every panel and menu.
 *
 * <p>Only the "orb radial gradient" layers are ported here — the floor grid,
 * specks and grain from the full ambience scene are intentionally left out.
 * Colour follows the {@link BBSSettings#ambienceHue} / {@code ambienceSaturation}
 * theme, and overall intensity follows {@code ambienceStrength}, so a colour
 * picker can drive the whole look live.</p>
 */
public class UIOrbBackground
{
    public static int getHue()
    {
        return BBSSettings.ambienceHue == null ? 262 : BBSSettings.ambienceHue.get();
    }

    public static int getSaturation()
    {
        return BBSSettings.ambienceSaturation == null ? 88 : BBSSettings.ambienceSaturation.get();
    }

    /**
     * Base lightness (0..100) of the orb / glow accent colours. The reference
     * default is 63 (the value the orbs were originally authored at); dropping
     * it scales every accent darker, and 0 makes the orbs pure black — handy
     * for black gradient orbs over the bright Daylight theme. Only the ambient
     * backdrop honours this; {@link #getAccent()} (the UI accent) stays fixed so
     * buttons / sliders keep a readable colour even with black orbs.
     */
    public static int getLightness()
    {
        return BBSSettings.ambienceLightness == null ? 63 : BBSSettings.ambienceLightness.get();
    }

    public static float getAmbience()
    {
        return (BBSSettings.ambienceStrength == null ? 85 : BBSSettings.ambienceStrength.get()) / 100F;
    }

    public static final int THEME_MIDNIGHT = 0;
    public static final int THEME_ABYSS = 1;
    public static final int THEME_DAYLIGHT = 2;
    /**
     * Onyx: a clean, fully neutral OLED-style dark theme (no hue cast, no blue
     * floor glow like Abyss). bg0/bg1/bg2 = hsl(0 0% 3/6/11). Unlike a flat
     * theme it still supports the orbs — they just drift in a neutral palette
     * over the near-black base — and the orbs can be switched off entirely via
     * {@link #areOrbsEnabled()} for a pure flat Onyx look.
     */
    public static final int THEME_ONYX = 3;
    public static final int THEME_FS = 4;
    /** Legacy alias for callers that still refer to the old fourth theme slot. */
    public static final int THEME_FLAT = THEME_FS;

    public static int getTheme()
    {
        return BBSSettings.ambienceTheme == null ? THEME_MIDNIGHT : BBSSettings.ambienceTheme.get();
    }

    public static final int STYLE_ORBS = 0;
    public static final int STYLE_WASH = 1;

    public static int getOrbStyle()
    {
        return BBSSettings.ambienceOrbStyle == null ? STYLE_ORBS : BBSSettings.ambienceOrbStyle.get();
    }

    /**
     * Whether the drifting orbs / accent glows are drawn at all. When off, the
     * backdrop is just the theme's neutral base gradient — handy for a pure,
     * orb-free Onyx (or any theme) look.
     */
    public static boolean areOrbsEnabled()
    {
        return BBSSettings.ambienceOrbsEnabled == null || BBSSettings.ambienceOrbsEnabled.get();
    }

    public static int getOrbBlur()
    {
        return BBSSettings.ambienceOrbBlur == null ? 55 : BBSSettings.ambienceOrbBlur.get();
    }

    public static int getOrbBrightness()
    {
        return BBSSettings.ambienceOrbBrightness == null ? 75 : BBSSettings.ambienceOrbBrightness.get();
    }

    public static int getOrbSpread()
    {
        return BBSSettings.ambienceOrbSpread == null ? 100 : BBSSettings.ambienceOrbSpread.get();
    }

    /**
     * Opaque deepest base background for the current theme — what sits behind
     * the orbs. Menus / inputs use this as a "mask" so they read as the flat
     * base background (the same as under the bottom taskbar) rather than the
     * gradient itself.
     */
    public static int getBaseColor()
    {
        int theme = getTheme();

        if (theme == THEME_ABYSS)
        {
            return withAlpha(hsl(0, 0, 2), 0xff);
        }

        if (theme == THEME_DAYLIGHT)
        {
            return withAlpha(hsl(228, 26, 90), 0xff);
        }

        if (theme == THEME_ONYX)
        {
            return withAlpha(hsl(0, 0, 3), 0xff);
        }

        if (theme == THEME_FS)
        {
            return BBSSettings.fsBackdropSurface();
        }

        return withAlpha(hsl(232, 32, 7), 0xff);
    }

    /** True when the Daylight (light) theme is active. */
    public static boolean isDaylight()
    {
        return getTheme() == THEME_DAYLIGHT;
    }

    public static boolean isFlat()
    {
        return isFS();
    }

    public static boolean isFS()
    {
        return getTheme() == THEME_FS;
    }

    /**
     * Corner radius used by the Flat theme — boxy, but with a tiny bit of
     * rounding (not perfectly square). All rounded draws clamp to this when
     * Flat is active (see {@code Batcher2D}).
     */
    public static int flatRadius()
    {
        return 0;
    }

    public static int getFlatColor(int alpha)
    {
        return BBSSettings.fsBaseSurface();
    }

    public static int getFlatMenuColor()
    {
        return BBSSettings.fsRaisedSurface();
    }

    /**
     * Background fill for recessed inputs (text boxes, sliders). In Daylight
     * this is the HTML's grey "frosted" {@code --inset} — a translucent cool
     * grey that lets a hint of the backdrop through rather than the old opaque
     * pale-blue. Dark themes keep the opaque {@link #getBaseColor()} mask.
     */
    public static int getInputFill()
    {
        if (isFlat())
        {
            return BBSSettings.fsDeepSurface();
        }

        if (isDaylight())
        {
            return withAlpha(hsl(228, 12, 84), 0xE6);
        }

        return getBaseColor();
    }

    /**
     * Raised-surface fill for buttons / dropdowns in Daylight — a near-white
     * frosted grey so neutral buttons read as light panels (HTML neutral
     * {@code .btn}) instead of a saturated accent slab. Only meaningful in
     * Daylight; dark themes keep their accent fill on the call side.
     */
    public static int getButtonFill()
    {
        return withAlpha(hsl(228, 12, 87), 0xff);
    }

    public static int getAccent()
    {
        if (isFS())
        {
            return BBSSettings.primaryColor.get() & Colors.RGB;
        }

        return hsl(getHue(), getSaturation(), 63);
    }

    /** Brighter accent used for the timeline playhead / highlights (HTML --accent-bright). */
    public static int getAccentBright()
    {
        if (isFS())
        {
            return Colors.mulRGB(BBSSettings.primaryColor.get() & Colors.RGB, 1.25F) & Colors.RGB;
        }

        return hsl(getHue(), getSaturation(), 72);
    }

    /** Deeper accent used for the playhead bead / chips (HTML --accent-deep). */
    public static int getAccentDeep()
    {
        if (isFS())
        {
            return Colors.mulRGB(BBSSettings.primaryColor.get() & Colors.RGB, 0.75F) & Colors.RGB;
        }

        return hsl(getHue() - 8, getSaturation(), 42);
    }

    /**
     * Translucent, accent-tinted dark for the frosted menu panels. Being
     * colour-tinted it isn't dropped by the backdrop-discard guard, and being
     * translucent it lets the orb backdrop glow through. {@code alpha} is the
     * 0..255 opacity byte.
     */
    public static int getPanelTint(int alpha)
    {
        if (isFlat())
        {
            return getFlatMenuColor();
        }

        if (getTheme() == THEME_DAYLIGHT)
        {
            return withAlpha(hsl(getHue(), Math.min(30, getSaturation()), 96), alpha);
        }

        /* Onyx keeps its panels neutral grey — no accent tint — so the theme
         * stays genuinely neutral even with the orbs on. */
        if (getTheme() == THEME_ONYX)
        {
            return withAlpha(hsl(0, 0, 11), alpha);
        }

        return withAlpha(hsl(getHue(), Math.min(60, getSaturation()), 18), alpha);
    }

    public static void render(Batcher2D batcher, int width, int height)
    {
        if (width <= 0 || height <= 0)
        {
            return;
        }

        Batcher2D.pushBackdropBypass();

        try
        {
            float hue = getHue();
            float sat = getSaturation();
            float amb = Math.min(1.1F, getAmbience() * 1.15F);
            int theme = getTheme();

            if (theme == THEME_FS)
            {
                batcher.flatBox(0, 0, width, height, BBSSettings.fsBackdropSurface());
                return;
            }

            /* Lightness factor: 1.0 at the authored default (63), 0 = black.
             * Scales every accent so the orbs can be dimmed all the way to
             * black gradient orbs without touching the UI accent colour. */
            float lf = getLightness() / 63F;

            int accent = hsl(hue, sat, 63 * lf);
            int accentBright = hsl(hue, sat, 72 * lf);
            int accentDeep = hsl(hue - 8, sat, 52 * lf);
            int accent2 = hsl(hue + 52, sat, 64 * lf);
            int accent2Bright = hsl(hue + 52, sat, 72 * lf);

            boolean daylight = theme == THEME_DAYLIGHT;
            int bg0;
            int bg1;
            int bg2;

            if (theme == THEME_ABYSS)
            {
                bg0 = hsl(0, 0, 2);
                bg1 = hsl(0, 0, 4);
                bg2 = hsl(204, 40, 9);
            }
            else if (daylight)
            {
                bg0 = hsl(228, 26, 90);
                bg1 = hsl(228, 24, 94);
                bg2 = hsl(218, 58, 78);
            }
            else if (theme == THEME_ONYX)
            {
                bg0 = hsl(0, 0, 3);
                bg1 = hsl(0, 0, 6);
                bg2 = hsl(0, 0, 11);
            }
            else
            {
                bg0 = hsl(232, 32, 7);
                bg1 = hsl(231, 28, 11);
                bg2 = hsl(230, 40, 16);
            }

            /* On the light theme the orbs read as subtle tints rather than
             * glows, so they don't wash the bright surface out. */
            if (daylight)
            {
                amb *= 0.5F;
            }

            float max = Math.max(width, height);
            float t = (System.currentTimeMillis() % 100000L) / 1000F;
            float vw = width / 100F;
            float vh = height / 100F;

            /* The flat, opaque base is ALWAYS painted first. Everything above it
             * — the vertical wash, the accent glows and every orb — fades out
             * with ambience, so dropping Ambience to 0 collapses the backdrop to
             * this single flat colour: a true dark (or, on Daylight, flat light)
             * mode with no gradient or orbs showing at all. */
            batcher.flatBox(0, 0, width, height, withAlpha(bg0, 0xff));

            /* Ambience 0 collapses every theme to this single flat colour. */
            if (amb <= 0.001F)
            {
                return;
            }

            /* Base structural gradient: vertical wash (bg-1 -> bg-0) + a bottom
             * cool glow, mirroring the html .theme-scene gradients, scaled by
             * ambience. These belong to the theme itself, so they're drawn
             * whether or not the orbs are enabled. */
            batcher.gradientVBox(0, 0, width, height, alpha(bg1, amb), alpha(bg0, 0F));
            batcher.radialGradient(width * 0.5F, height * 1.15F, max * 0.72F, alpha(bg2, 0.72F * amb), alpha(bg2, 0F), 48);

            /* Orbs + accent glow are optional — switching them off leaves just
             * the neutral theme base (e.g. a flat, orb-free Onyx). */
            if (!areOrbsEnabled())
            {
                return;
            }

            /* Top accent glow. */
            batcher.radialGradient(width * 0.5F, height * 0.18F, max * 0.58F, alpha(accent, 0.22F * amb), alpha(accent, 0F), 48);

            /* Three drifting orbs (html .blob a/b/c). */
            int ember = hsl(hue + 126, 95, 62 * lf);

            if (getOrbStyle() == STYLE_WASH)
            {
                /* Big overlapping orbs that bleed into one ambient wash. */
                softOrb(batcher, width * 0.18F + sin(t * 0.10F) * 4F * vw, width * 0.08F + cos(t * 0.09F) * 3F * vw, width * 0.42F, accent, accentBright, 0.95F * amb);
                softOrb(batcher, width * 0.88F + sin(t * 0.08F + 2.0F) * -3.5F * vw, width * 0.16F + cos(t * 0.07F + 0.6F) * 4F * vw, width * 0.36F, accent2, accent2Bright, 0.90F * amb);
                softOrb(batcher, width * 0.47F + sin(t * 0.09F + 1.3F) * 2.5F * vw, height + width * 0.03F - cos(t * 0.08F + 0.4F) * 4F * vh, width * 0.34F, accentDeep, accent, 0.90F * amb);
                batcher.radialGradient(width * 0.5F, height * 0.56F, Math.min(width * 0.28F, height * 0.34F), alpha(accent, 0.22F * amb), alpha(accent, 0F), 32);
            }
            else
            {
                /* Individual, spaced orbs whose opacity fades to nothing in the
                 * gaps between them — each a different hue-shifted accent. */
                float min = Math.min(width, height);

                /* Flat base + large colour circles, each a different hue-shifted
                 * accent, drawn through the SDF circle path. Orb opacity is the
                 * brightness setting scaled by ambience so they fade out with it.
                 * The flat base covers the gradient drawn above, so this style
                 * has no gradient at all. */
                float spread = getOrbSpread() / 100F;
                float blurT = getOrbBlur() / 100F;
                float bright = (getOrbBrightness() / 100F) * amb;

                batcher.flatBox(0, 0, width, height, withAlpha(bg0, 0xff));
                orb(batcher, width * 0.18F + sin(t * 0.4F) * 2F * vw, height * 0.22F, min * 0.20F, accent, bright, blurT, spread);
                orb(batcher, width * 0.84F, height * 0.24F + cos(t * 0.35F) * 2F * vh, min * 0.18F, accent2, bright, blurT, spread);
                orb(batcher, width * 0.50F, height * 0.86F, min * 0.20F, accentDeep, bright, blurT, spread);
                orb(batcher, width * 0.72F, height * 0.60F, min * 0.13F, ember, bright, blurT, spread);
                orb(batcher, width * 0.36F, height * 0.52F, min * 0.13F, accentBright, bright, blurT, spread);
            }
        }
        finally
        {
            Batcher2D.popBackdropBypass();
        }
    }

    private static void softOrb(Batcher2D b, float x, float y, float radius, int color, int highlight, float opacity)
    {
        b.radialGradient(x, y, radius, alpha(color, opacity * 0.85F), alpha(color, 0F), 72);
        b.radialGradient(x - radius * 0.10F, y - radius * 0.12F, radius * 0.52F, alpha(highlight, opacity * 0.62F), alpha(highlight, 0F), 56);
        b.radialGradient(x + radius * 0.10F, y + radius * 0.08F, radius * 0.82F, alpha(color, opacity * 0.42F), alpha(color, 0F), 64);
    }

    /**
     * A single soft orb that fades cleanly to transparent at its radius, so
     * neighbouring orbs stay visually separate (dark gaps between them).
     */
    private static void distinctOrb(Batcher2D b, float x, float y, float radius, int color, float opacity)
    {
        b.radialGradient(x, y, radius, alpha(color, opacity), alpha(color, 0F), 64);
    }

    /**
     * A soft orb built by stacking concentric SDF circles with cumulative
     * opacity — a linear radial falloff that renders reliably (the radial
     * gradient path doesn't show in this context). {@code blur} 0..1 goes from
     * a single hard circle to a smooth gradient, {@code brightness} 0..1 is the
     * centre opacity, {@code spread} scales the radius.
     */
    private static void orb(Batcher2D b, float cx, float cy, float baseR, int color, float brightness, float blur, float spread)
    {
        float totalR = baseR * spread;
        int layers = Math.max(1, Math.round(1 + blur * 24));

        if (layers == 1)
        {
            b.circle(cx, cy, totalR, alpha(color, brightness));

            return;
        }

        for (int i = layers; i >= 1; i--)
        {
            b.circle(cx, cy, totalR * (i / (float) layers), alpha(color, brightness / layers));
        }
    }

    /* ---- colour helpers ---- */

    public static int hsl(float h, float s, float l)
    {
        h = positiveModulo(h, 360F) / 360F;
        s = MathUtils.clamp(s / 100F, 0F, 1F);
        l = MathUtils.clamp(l / 100F, 0F, 1F);

        float r;
        float g;
        float b;

        if (s == 0F)
        {
            r = g = b = l;
        }
        else
        {
            float q = l < 0.5F ? l * (1F + s) : l + s - l * s;
            float p = 2F * l - q;

            r = hueToRgb(p, q, h + 1F / 3F);
            g = hueToRgb(p, q, h);
            b = hueToRgb(p, q, h - 1F / 3F);
        }

        return ((int) (r * 255F + 0.5F) << 16) | ((int) (g * 255F + 0.5F) << 8) | (int) (b * 255F + 0.5F);
    }

    private static float hueToRgb(float p, float q, float t)
    {
        if (t < 0F) t += 1F;
        if (t > 1F) t -= 1F;
        if (t < 1F / 6F) return p + (q - p) * 6F * t;
        if (t < 1F / 2F) return q;
        if (t < 2F / 3F) return p + (q - p) * (2F / 3F - t) * 6F;

        return p;
    }

    private static float positiveModulo(float value, float modulo)
    {
        value %= modulo;

        return value < 0F ? value + modulo : value;
    }

    public static int withAlpha(int rgb, int alpha)
    {
        return ((alpha & 0xff) << 24) | (rgb & Colors.RGB);
    }

    public static int alpha(int rgb, float a)
    {
        return withAlpha(rgb, (int) (MathUtils.clamp(a, 0F, 1F) * 255F + 0.5F));
    }

    private static float sin(float v)
    {
        return (float) Math.sin(v);
    }

    private static float cos(float v)
    {
        return (float) Math.cos(v);
    }
}
