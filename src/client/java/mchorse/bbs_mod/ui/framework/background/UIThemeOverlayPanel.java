package mchorse.bbs_mod.ui.framework.background;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;

/**
 * The custom colour picker popup for the {@link UIOrbBackground orb background}
 * — an HTML-appearance-dock style picker with a rainbow hue slider, a
 * saturation slider, an ambience (intensity) slider and six preset swatches.
 * Changing the colour retints both the background orbs ({@code ambienceHue/Sat})
 * and the UI accent ({@code primaryColor}), so one hue drives the whole theme.
 */
public class UIThemeOverlayPanel extends UIOverlayPanel
{
    public UIThemeOverlayPanel()
    {
        super(IKey.raw("Theme"));

        Picker picker = new Picker();

        picker.full(this.content);
        this.content.add(picker);
    }

    public static class Picker extends UIElement
    {
        /* Six accent presets. (For a flat black/neutral look use the Dark
         * theme below rather than a black accent, which would also tint the
         * whole UI.) The lightness column stays at the authored default. */
        private static final int[] PRESET_HUES = {262, 199, 155, 28, 340, 48};
        private static final int[] PRESET_SATS = {88, 90, 70, 95, 85, 95};
        private static final int[] PRESET_LIGHTS = {63, 63, 63, 63, 63, 63};
        private static final int PRESET_COUNT = 6;
        private static final int PAD = 14;

        private static final int NONE = -1;
        private static final int HUE = 0;
        private static final int SAT = 1;
        private static final int AMB = 2;
        private static final int BLUR = 3;
        private static final int BRIGHT = 4;
        private static final int SPREAD = 5;
        /* Flat theme's bespoke square colour picker handles. */
        private static final int FLAT_SQUARE = 6;
        private static final int FLAT_HUE = 7;

        private int dragging = NONE;

        /* Flat theme square-picker state: the chosen base colour as HSV (so the
         * square reads sat horizontally, value vertically + a hue strip), seeded
         * from BBSSettings.flatBackgroundColor the first time the panel renders. */
        private float flatH;
        private float flatS;
        private float flatV;
        private boolean flatHsvInit;
        private final Color tempColor = new Color();
        private final Color tempHsv = new Color();

        public Picker()
        {
            this.noCulling();
        }

        private void setHue(int v)
        {
            if (BBSSettings.ambienceHue != null) BBSSettings.ambienceHue.set(MathUtils.clamp(v, 0, 360));
            /* In Flat, hue/saturation drive only the accent (buttons/outline);
             * the menu background stays a neutral grey (see syncFlatBackground). */
            this.syncAccent();
        }

        private void setSat(int v)
        {
            if (BBSSettings.ambienceSaturation != null) BBSSettings.ambienceSaturation.set(MathUtils.clamp(v, 20, 100));
            this.syncAccent();
        }

        private void setAmb(int v)
        {
            if (BBSSettings.ambienceStrength != null) BBSSettings.ambienceStrength.set(MathUtils.clamp(v, 0, 100));
        }

        private void setLightness(int v)
        {
            if (BBSSettings.ambienceLightness != null) BBSSettings.ambienceLightness.set(MathUtils.clamp(v, 0, 100));
        }

        /** Apply a swatch preset: hue + saturation + orb lightness together. */
        private void setPreset(int i)
        {
            this.setHue(PRESET_HUES[i]);
            this.setSat(PRESET_SATS[i]);
            this.setLightness(PRESET_LIGHTS[i]);
        }

        private void setTheme(int theme)
        {
            if (BBSSettings.ambienceTheme != null) BBSSettings.ambienceTheme.set(MathUtils.clamp(theme, 0, 4));
            /* Daylight is the mod's light theme — toggling this flips text and
             * neutral input backgrounds via BBSSettings.themedColor. Flat decides
             * light-vs-dark from its chosen base colour's luminance instead, so
             * we leave the flag off for it here. */
            if (BBSSettings.lightTheme != null) BBSSettings.lightTheme.set(theme == UIOrbBackground.THEME_DAYLIGHT);

            /* Flat keeps its own saved base colour (driven by the square picker
             * below) — selecting Flat must NOT clobber it, and Flat ignores the
             * orbs entirely, so there's nothing else to toggle. Just re-seed the
             * square-picker markers from whatever base is currently saved. */
            if (theme == UIOrbBackground.THEME_FS)
            {
                if (BBSSettings.primaryColor != null) BBSSettings.primaryColor.set(BBSSettings.FS_PRIMARY_COLOR);
                if (BBSSettings.flatBackgroundColor != null) BBSSettings.flatBackgroundColor.set(BBSSettings.FLAT_BACKDROP_COLOR);
            }
        }

        private void setOrbStyle(int style)
        {
            if (BBSSettings.ambienceOrbStyle != null) BBSSettings.ambienceOrbStyle.set(MathUtils.clamp(style, 0, 1));
        }

        private void setOrbsEnabled(boolean enabled)
        {
            if (BBSSettings.ambienceOrbsEnabled != null) BBSSettings.ambienceOrbsEnabled.set(enabled);
        }

        private void setBlur(int v)
        {
            if (BBSSettings.ambienceOrbBlur != null) BBSSettings.ambienceOrbBlur.set(MathUtils.clamp(v, 0, 100));
        }

        private void setBright(int v)
        {
            if (BBSSettings.ambienceOrbBrightness != null) BBSSettings.ambienceOrbBrightness.set(MathUtils.clamp(v, 0, 100));
        }

        private void setSpread(int v)
        {
            if (BBSSettings.ambienceOrbSpread != null) BBSSettings.ambienceOrbSpread.set(MathUtils.clamp(v, 50, 200));
        }

        /** Retint everything: the UI accent follows the orb accent. */
        private void syncAccent()
        {
            if (BBSSettings.primaryColor != null) BBSSettings.primaryColor.set(UIOrbBackground.getAccent());
        }

        @Override
        public void render(UIContext context)
        {
            if (this.dragging != NONE)
            {
                this.updateDragging(context);
            }

            int x = this.area.x + PAD;
            int w = this.area.w - PAD * 2;
            int y = this.area.y;

            if (UIOrbBackground.isFS())
            {
                this.renderFS(context, x, y, w);

                super.render(context);

                return;
            }

            this.slider(context, x, y + 24, w, 14, "Accent hue", UIOrbBackground.getHue() + "\\u00b0", HUE);
            this.slider(context, x, y + 62, w, 8, "Saturation", UIOrbBackground.getSaturation() + "%", SAT);
            this.slider(context, x, y + 100, w, 8, "Ambience", Math.round(UIOrbBackground.getAmbience() * 100F) + "%", AMB);
            this.presets(context, x, y + 134, w);
            this.themes(context, x, y + 172, w);
            this.orbStyle(context, x, y + 204, w);

            if (UIOrbBackground.areOrbsEnabled() && UIOrbBackground.getOrbStyle() == UIOrbBackground.STYLE_ORBS)
            {
                this.slider(context, x, y + 248, w, 8, "Orb blur", UIOrbBackground.getOrbBlur() + "%", BLUR);
                this.slider(context, x, y + 286, w, 8, "Orb brightness", UIOrbBackground.getOrbBrightness() + "%", BRIGHT);
                this.slider(context, x, y + 324, w, 8, "Orb spread", UIOrbBackground.getOrbSpread() + "%", SPREAD);
            }

            super.render(context);
        }

        private void renderFS(UIContext context, int x, int y, int w)
        {
            this.themes(context, x, y + 24, w);
        }

        /* ------------------------------------------------------------------ *
         * Flat theme — bespoke square colour picker
         *
         * Flat is the only fully solid theme: it paints two near-identical
         * surfaces, one slightly darker than the other (see BBSSettings.flatBase
         * / flatMenu). Rather than the orb sliders, Flat gets a proper square
         * HSV picker so you can dial in ANY base colour (dark or light); the
         * darker companion surface is derived automatically, preserving hue +
         * saturation so e.g. a brown base yields a darker brown, white a soft
         * grey. A Reset button restores the shipped near-black default.
         * ------------------------------------------------------------------ */

        /** {squareX, squareY, squareSize, hueX, hueW, swatchY, themesY, resetX, resetW, w} */
        private int[] flatGeom()
        {
            int x = this.area.x + PAD;
            int w = this.area.w - PAD * 2;
            int y = this.area.y;
            int hueW = 16;
            int gap = 10;
            int squareSize = MathUtils.clamp(w - hueW - gap, 60, 168);
            int squareY = y + 26;
            int hueX = x + squareSize + gap;
            int swatchY = squareY + squareSize + 12;
            int themesY = swatchY + 32;
            int resetW = 66;
            int resetX = x + w - resetW;

            return new int[]{x, squareY, squareSize, hueX, hueW, swatchY, themesY, resetX, resetW, w};
        }

        private void renderFlat(UIContext context, int x, int y, int w)
        {
            if (!this.flatHsvInit)
            {
                this.syncFlatHsv();
                this.flatHsvInit = true;
            }

            Batcher2D b = context.batcher;
            int[] g = this.flatGeom();
            int sx = g[0];
            int sy = g[1];
            int size = g[2];
            int hueX = g[3];
            int hueW = g[4];
            int swatchY = g[5];
            int themesY = g[6];
            int resetX = g[7];
            int resetW = g[8];

            b.text("Theme colour", x, y + 8, 0x99ffffff);

            this.renderFlatSquare(b, sx, sy, size);
            this.renderFlatHue(b, hueX, sy, hueW, size);

            /* The two derived surfaces, side by side, so the darker/lighter pair
             * is visible at a glance. */
            int base = BBSSettings.flatBase() | 0xff000000;
            int menu = BBSSettings.flatMenu() | 0xff000000;

            b.box(sx, swatchY, sx + 22, swatchY + 22, base);
            b.box(sx + 24, swatchY, sx + 24 + 22, swatchY + 22, menu);
            b.outline(sx, swatchY, sx + 24 + 22, swatchY + 22, 0x33ffffff);
            b.text("Surfaces", sx + 24 + 22 + 8, swatchY + 7, 0x99ffffff);

            /* Reset button on the same row, right-aligned. The fill is wrapped
             * in a backdrop bypass so the neutral translucent slab isn't dropped
             * by the backdrop-discard guard. */
            boolean resetHover = context.mouseX >= resetX && context.mouseX <= resetX + resetW
                && context.mouseY >= swatchY && context.mouseY <= swatchY + 22;

            Batcher2D.pushBackdropBypass();

            try
            {
                b.roundBox(resetX, swatchY, resetW, 22, resetHover ? 0x33ffffff : 0x1fffffff, 6);
            }
            finally
            {
                Batcher2D.popBackdropBypass();
            }

            b.roundOutline(resetX, swatchY, resetX + resetW, swatchY + 22, 0x44ffffff, 1, 6);
            b.text("Reset", resetX + (resetW - b.getFont().getWidth("Reset")) / 2F, swatchY + 7, resetHover ? 0xffffffff : 0xccffffff);

            this.themes(context, x, themesY, w);
        }

        private void renderFlatSquare(Batcher2D b, int sx, int sy, int size)
        {
            int hueColor = this.hsv(this.flatH, 1F, 1F);

            b.gradientHBox(sx, sy, sx + size, sy + size, 0xffffffff, hueColor);
            b.gradientVBox(sx, sy, sx + size, sy + size, 0x00000000, 0xff000000);
            b.outline(sx, sy, sx + size, sy + size, 0x33ffffff);

            int mx = sx + (int) ((size - 1) * MathUtils.clamp(this.flatS, 0F, 1F));
            int my = sy + (int) ((size - 1) * (1F - MathUtils.clamp(this.flatV, 0F, 1F)));

            b.outlineCenter(mx, my, 4, 0xff000000);
            b.outlineCenter(mx, my, 3, 0xffffffff);
        }

        private void renderFlatHue(Batcher2D b, int hx, int hy, int hw, int size)
        {
            int seg = 6;

            for (int i = 0; i < seg; i++)
            {
                float a = i / (float) seg;
                float c = (i + 1) / (float) seg;

                b.gradientVBox(hx, hy + size * a, hx + hw, hy + size * c + 1, this.hsv(a, 1F, 1F), this.hsv(c, 1F, 1F));
            }

            b.outline(hx, hy, hx + hw, hy + size, 0x33ffffff);

            int my = hy + (int) ((size - 1) * MathUtils.clamp(this.flatH, 0F, 1F));

            b.box(hx - 2, my - 1, hx + hw + 2, my + 2, 0xffffffff);
        }

        /** Opaque RGB from HSV using the shared colour helper. */
        private int hsv(float h, float s, float v)
        {
            return (Colors.HSVtoRGB(this.tempColor, h, s, v).getARGBColor() & 0xffffff) | 0xff000000;
        }

        /** Seed the square-picker HSV markers from the saved flat base colour. */
        private void syncFlatHsv()
        {
            this.tempColor.set(BBSSettings.flatBase(), false);
            Colors.RGBtoHSV(this.tempHsv, this.tempColor.r, this.tempColor.g, this.tempColor.b);

            this.flatH = this.tempHsv.r;
            this.flatS = this.tempHsv.g;
            this.flatV = this.tempHsv.b;
        }

        /** Write the current HSV markers back to the flat base setting. */
        private void applyFlatColor()
        {
            if (BBSSettings.flatBackgroundColor != null)
            {
                BBSSettings.flatBackgroundColor.set(this.hsv(this.flatH, this.flatS, this.flatV) & 0xffffff);
            }
        }

        private void resetFlat()
        {
            if (BBSSettings.flatBackgroundColor != null)
            {
                BBSSettings.flatBackgroundColor.set(BBSSettings.FLAT_BACKDROP_COLOR);
            }

            this.syncFlatHsv();
        }

        private void slider(UIContext context, int x, int y, int w, int h, String label, String value, int which)
        {
            Batcher2D b = context.batcher;
            FontRenderer font = b.getFont();
            int accent = UIOrbBackground.getAccent();

            b.text(label, x, y - 12, 0x99ffffff);
            b.text(value, x + w - font.getWidth(value), y - 12, 0xffffffff);

            if (which == HUE)
            {
                int seg = 18;

                for (int i = 0; i < seg; i++)
                {
                    float p1 = i / (float) seg;
                    float p2 = (i + 1) / (float) seg;

                    b.gradientHBox(x + w * p1, y, x + w * p2 + 1, y + h,
                        UIOrbBackground.withAlpha(UIOrbBackground.hsl(p1 * 360F, 88, 60), 0xff),
                        UIOrbBackground.withAlpha(UIOrbBackground.hsl(p2 * 360F, 88, 60), 0xff));
                }
            }
            else if (which == SAT)
            {
                int left = UIOrbBackground.hsl(UIOrbBackground.getHue(), 8, 55);
                int right = UIOrbBackground.hsl(UIOrbBackground.getHue(), 95, 58);

                b.gradientHBox(x, y, x + w, y + h, UIOrbBackground.withAlpha(left, 0xff), UIOrbBackground.withAlpha(right, 0xff));
            }
            else
            {
                b.gradientHBox(x, y, x + w, y + h, UIOrbBackground.withAlpha(accent, 0x26), UIOrbBackground.withAlpha(accent, 0xff));
            }

            b.roundOutline(x, y, x + w, y + h, 0x33ffffff, 1, h / 2);

            float progress = which == HUE ? UIOrbBackground.getHue() / 360F
                : which == SAT ? (UIOrbBackground.getSaturation() - 20) / 80F
                : which == AMB ? (UIOrbBackground.isFlat() ? UIOrbBackground.getLightness() / 100F : UIOrbBackground.getAmbience())
                : which == BLUR ? UIOrbBackground.getOrbBlur() / 100F
                : which == BRIGHT ? UIOrbBackground.getOrbBrightness() / 100F
                : (UIOrbBackground.getOrbSpread() - 50) / 150F;
            float tx = x + w * MathUtils.clamp(progress, 0F, 1F);
            float ty = y + h / 2F;

            b.circle(tx, ty, h >= 12 ? 9F : 7F, 0xffffffff);
            b.circle(tx, ty, h >= 12 ? 6F : 4.5F, UIOrbBackground.withAlpha(accent, 0xff));
        }

        private void presets(UIContext context, int x, int y, int w)
        {
            int selHue = UIOrbBackground.getHue();
            int selSat = UIOrbBackground.getSaturation();
            int selLight = UIOrbBackground.getLightness();
            int size = 28;
            int gap = (w - size * PRESET_COUNT) / (PRESET_COUNT - 1);

            for (int i = 0; i < PRESET_COUNT; i++)
            {
                int px = x + i * (size + gap);
                int color = UIOrbBackground.hsl(PRESET_HUES[i], PRESET_SATS[i], PRESET_LIGHTS[i]);

                context.batcher.roundBox(px, y, size, size, UIOrbBackground.withAlpha(color, 0xff), 8);

                if (PRESET_HUES[i] == selHue && PRESET_SATS[i] == selSat && selLight != 0)
                {
                    context.batcher.roundOutline(px, y, px + size, y + size, 0xffffffff, 2, 8);
                }
            }
        }

        private static final String[] THEME_LABELS = {"Midnight", "Abyss", "Daylight", "Onyx", "FS"};

        private void themes(UIContext context, int x, int y, int w)
        {
            String[] labels = THEME_LABELS;
            int theme = UIOrbBackground.getTheme();
            int gap = 6;
            int bw = (w - gap * (labels.length - 1)) / labels.length;

            for (int i = 0; i < labels.length; i++)
            {
                int bx = x + i * (bw + gap);
                boolean on = i == theme;

                if (UIOrbBackground.isFS())
                {
                    int fill = on ? (Colors.A100 | BBSSettings.fsPrimaryColor()) : BBSSettings.fsBaseSurface();
                    int textC = on ? Colors.WHITE : Colors.setA(Colors.WHITE, 0.72F);

                    context.batcher.bevelBox(bx, y, bx + bw, y + 24, fill, true, true);
                    context.batcher.text(labels[i], bx + (bw - context.batcher.getFont().getWidth(labels[i])) / 2F, y + 8, textC);

                    continue;
                }

                int fill = on ? UIOrbBackground.withAlpha(UIOrbBackground.getAccent(), 0x3a) : 0x14ffffff;
                int border = on ? UIOrbBackground.withAlpha(UIOrbBackground.getAccent(), 0xb0) : 0x26ffffff;
                int textC = on ? 0xffffffff : 0x99ffffff;

                context.batcher.roundBox(bx, y, bw, 24, fill, 7);
                context.batcher.roundOutline(bx, y, bx + bw, y + 24, border, 1, 7);
                context.batcher.text(labels[i], bx + (bw - context.batcher.getFont().getWidth(labels[i])) / 2F, y + 8, textC);
            }
        }

        private static final String[] ORB_LABELS = {"Orbs", "Wash", "Off"};

        private void orbStyle(UIContext context, int x, int y, int w)
        {
            String[] labels = ORB_LABELS;
            boolean enabled = UIOrbBackground.areOrbsEnabled();
            int style = UIOrbBackground.getOrbStyle();
            int gap = 6;
            int bw = (w - gap * (labels.length - 1)) / labels.length;

            for (int i = 0; i < labels.length; i++)
            {
                int bx = x + i * (bw + gap);
                /* "Off" (last) is selected when orbs are disabled; otherwise the
                 * active orb style is highlighted. */
                boolean on = i == labels.length - 1 ? !enabled : (enabled && i == style);
                int fill = on ? UIOrbBackground.withAlpha(UIOrbBackground.getAccent(), 0x3a) : 0x14ffffff;
                int border = on ? UIOrbBackground.withAlpha(UIOrbBackground.getAccent(), 0xb0) : 0x26ffffff;
                int textC = on ? 0xffffffff : 0x99ffffff;

                context.batcher.roundBox(bx, y, bw, 22, fill, 7);
                context.batcher.roundOutline(bx, y, bx + bw, y + 22, border, 1, 7);
                context.batcher.text(labels[i], bx + (bw - context.batcher.getFont().getWidth(labels[i])) / 2F, y + 7, textC);
            }
        }

        @Override
        protected boolean subMouseClicked(UIContext context)
        {
            if (!this.area.isInside(context) || context.mouseButton != 0)
            {
                return false;
            }

            int x = this.area.x + PAD;
            int w = this.area.w - PAD * 2;
            int mx = context.mouseX;
            int my = context.mouseY;
            int y = this.area.y;

            if (UIOrbBackground.isFS())
            {
                return this.fsMouseClicked(mx, my);
            }

            if (mx >= x && mx <= x + w)
            {
                if (my >= y + 16 && my <= y + 42) { this.dragging = HUE; this.updateDragging(context); return true; }
                if (my >= y + 56 && my <= y + 74) { this.dragging = SAT; this.updateDragging(context); return true; }
                if (my >= y + 94 && my <= y + 112) { this.dragging = AMB; this.updateDragging(context); return true; }

                if (!UIOrbBackground.isFlat() && UIOrbBackground.areOrbsEnabled() && UIOrbBackground.getOrbStyle() == UIOrbBackground.STYLE_ORBS)
                {
                    if (my >= y + 240 && my <= y + 258) { this.dragging = BLUR; this.updateDragging(context); return true; }
                    if (my >= y + 278 && my <= y + 296) { this.dragging = BRIGHT; this.updateDragging(context); return true; }
                    if (my >= y + 316 && my <= y + 334) { this.dragging = SPREAD; this.updateDragging(context); return true; }
                }
            }

            int py = y + 134;
            int size = 28;
            int gap = (w - size * PRESET_COUNT) / (PRESET_COUNT - 1);

            if (my >= py && my <= py + size)
            {
                for (int i = 0; i < PRESET_COUNT; i++)
                {
                    int px = x + i * (size + gap);

                    if (mx >= px && mx <= px + size)
                    {
                        this.setPreset(i);

                        return true;
                    }
                }
            }

            int themeY = y + 172;

            if (my >= themeY && my <= themeY + 24)
            {
                int tgap = 6;
                int count = THEME_LABELS.length;
                int bw = (w - tgap * (count - 1)) / count;

                for (int i = 0; i < count; i++)
                {
                    int bx = x + i * (bw + tgap);

                    if (mx >= bx && mx <= bx + bw)
                    {
                        this.setTheme(i);

                        return true;
                    }
                }
            }

            if (UIOrbBackground.isFlat())
            {
                return true;
            }

            int orbY = y + 204;

            if (my >= orbY && my <= orbY + 22)
            {
                int ogap = 6;
                int count = ORB_LABELS.length;
                int obw = (w - ogap * (count - 1)) / count;

                for (int i = 0; i < count; i++)
                {
                    int bx = x + i * (obw + ogap);

                    if (mx >= bx && mx <= bx + obw)
                    {
                        if (i == count - 1)
                        {
                            /* "Off" — disable the orbs entirely. */
                            this.setOrbsEnabled(false);
                        }
                        else
                        {
                            /* "Orbs" / "Wash" — re-enable and pick the style. */
                            this.setOrbsEnabled(true);
                            this.setOrbStyle(i);
                        }

                        return true;
                    }
                }
            }

            return true;
        }

        private boolean fsMouseClicked(int mx, int my)
        {
            int x = this.area.x + PAD;
            int w = this.area.w - PAD * 2;
            int y = this.area.y + 24;

            if (my >= y && my <= y + 24)
            {
                int tgap = 6;
                int count = THEME_LABELS.length;
                int bw = (w - tgap * (count - 1)) / count;

                for (int i = 0; i < count; i++)
                {
                    int bx = x + i * (bw + tgap);

                    if (mx >= bx && mx <= bx + bw)
                    {
                        this.setTheme(i);

                        return true;
                    }
                }
            }

            return true;
        }

        private boolean flatMouseClicked(UIContext context, int mx, int my)
        {
            int[] g = this.flatGeom();
            int sx = g[0];
            int sy = g[1];
            int size = g[2];
            int hueX = g[3];
            int hueW = g[4];
            int swatchY = g[5];
            int themesY = g[6];
            int resetX = g[7];
            int resetW = g[8];
            int w = g[9];
            int x = this.area.x + PAD;

            /* Square saturation/value picker */
            if (mx >= sx && mx <= sx + size && my >= sy && my <= sy + size)
            {
                this.dragging = FLAT_SQUARE;
                this.updateDragging(context);

                return true;
            }

            /* Vertical hue strip */
            if (mx >= hueX && mx <= hueX + hueW && my >= sy && my <= sy + size)
            {
                this.dragging = FLAT_HUE;
                this.updateDragging(context);

                return true;
            }

            /* Reset to the shipped near-black default */
            if (mx >= resetX && mx <= resetX + resetW && my >= swatchY && my <= swatchY + 22)
            {
                this.resetFlat();

                return true;
            }

            /* Theme segment (so you can still switch away from Flat) */
            if (my >= themesY && my <= themesY + 24)
            {
                int tgap = 6;
                int count = THEME_LABELS.length;
                int bw = (w - tgap * (count - 1)) / count;

                for (int i = 0; i < count; i++)
                {
                    int bx = x + i * (bw + tgap);

                    if (mx >= bx && mx <= bx + bw)
                    {
                        this.setTheme(i);

                        return true;
                    }
                }
            }

            return true;
        }

        @Override
        protected boolean subMouseReleased(UIContext context)
        {
            if (this.dragging != NONE)
            {
                this.dragging = NONE;

                return true;
            }

            return super.subMouseReleased(context);
        }

        private void updateDragging(UIContext context)
        {
            if (this.dragging == FLAT_SQUARE || this.dragging == FLAT_HUE)
            {
                this.updateFlatDragging(context);

                return;
            }

            int x = this.area.x + PAD;
            int w = this.area.w - PAD * 2;
            float p = MathUtils.clamp((context.mouseX - x) / (float) Math.max(1, w), 0F, 1F);

            if (this.dragging == HUE) this.setHue(Math.round(p * 360F));
            else if (this.dragging == SAT) this.setSat(20 + Math.round(p * 80F));
            else if (this.dragging == AMB) this.setAmb(Math.round(p * 100F));
            else if (this.dragging == BLUR) this.setBlur(Math.round(p * 100F));
            else if (this.dragging == BRIGHT) this.setBright(Math.round(p * 100F));
            else if (this.dragging == SPREAD) this.setSpread(50 + Math.round(p * 150F));
        }

        private void updateFlatDragging(UIContext context)
        {
            int[] g = this.flatGeom();
            int sx = g[0];
            int sy = g[1];
            int size = g[2];

            if (this.dragging == FLAT_SQUARE)
            {
                this.flatS = MathUtils.clamp((context.mouseX - sx) / (float) size, 0F, 1F);
                this.flatV = 1F - MathUtils.clamp((context.mouseY - sy) / (float) size, 0F, 1F);
            }
            else
            {
                this.flatH = MathUtils.clamp((context.mouseY - sy) / (float) size, 0F, 1F);
            }

            this.applyFlatColor();
        }
    }
}
