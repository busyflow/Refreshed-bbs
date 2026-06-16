package mchorse.bbs_mod.ui.framework.elements.buttons;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.background.UIOrbBackground;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.ITextColoring;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.function.Consumer;

public class UIButton extends UIClickable<UIButton> implements ITextColoring
{
    public IKey label;

    public int textColor = Colors.WHITE;
    public boolean textShadow = true;

    public boolean custom;
    public int customColor;
    public int customHighlightColor;
    public boolean background = true;

    /** Eased 0..1 hover factor so the lift / glow animate in and out
     *  instead of snapping. Advanced once per frame in {@link #renderSkin}. */
    private float hoverAnim;

    public UIButton(IKey label, Consumer<UIButton> callback)
    {
        super(callback);

        this.label = label;
        this.h(UIConstants.CONTROL_HEIGHT);
    }

    public UIButton color(int color)
    {
        this.custom = true;
        this.customColor = color & Colors.RGB;
        this.customHighlightColor = this.customColor;

        return this;
    }

    public UIButton color(int color, int highlightColor)
    {
        this.custom = true;
        this.customColor = color;
        this.customHighlightColor = highlightColor;

        return this;
    }

    public UIButton textColor(int color, boolean shadow)
    {
        this.textColor = color;
        this.textShadow = shadow;

        return this;
    }

    public UIButton background(boolean background)
    {
        this.background = background;

        return this;
    }

    @Override
    public void setColor(int color, boolean shadow)
    {
        this.textColor = color;
        this.textShadow = shadow;
    }

    @Override
    protected UIButton get()
    {
        return this;
    }

    @Override
    protected void renderSkin(UIContext context)
    {
        /* Buttons opt out of the light-theme inversion: the user asked
         * for the dark button look to be preserved even when the rest of
         * the UI flips to white, so push the theming-suppress flag while
         * we draw both the background and the label. try/finally so a
         * mid-render exception can't leak the suppression to the next
         * widget's draws. */
        BBSSettings.pushSuppressTheming();

        try
        {
            if (UIOrbBackground.isFS())
            {
                this.renderFSSkin(context);

                return;
            }

            /* Ease the hover factor toward its target every frame. render()
             * runs per-frame, so a fixed lerp step is a good-enough spring
             * for UI without needing a real delta. */
            float target = this.hover ? 1F : 0F;
            this.hoverAnim += (target - this.hoverAnim) * 0.35F;

            if (Math.abs(target - this.hoverAnim) < 0.01F)
            {
                this.hoverAnim = target;
            }

            float ha = this.hoverAnim;

            /* Neutral "card" buttons (HTML neutral .btn): the same recessed
             * fill + subtle themed outline as the slider cards, in every theme,
             * instead of a saturated accent slab. The outline is the affordance
             * now — no pink highlight. Custom-coloured buttons keep their hue. */
            int rest = this.custom ? this.customColor : UIOrbBackground.getInputFill();
            int hovered = this.custom ? this.customHighlightColor : Colors.mulRGB(rest, 1.16F);
            int color = lerpColor(rest, hovered, ha);

            if (this.background)
            {
                int x1 = this.area.x;
                int y1 = this.area.y;
                int x2 = this.area.ex();
                int y2 = this.area.ey();

                int radius = Batcher2D.getInterfaceRoundness();
                boolean round = this.area.w >= radius * 2 + 2 && this.area.h >= radius * 2 + 2;
                boolean opaque = ((color >>> 24) & 0xff) > 0;

                /* The card fill is a near-neutral grey, which the backdrop
                 * discard guard would drop on larger buttons — bypass it so the
                 * fill always paints. */
                Batcher2D.pushBackdropBypass();

                try
                {
                    if (UIOrbBackground.isFlat())
                    {
                        /* Flat: original BBS button — a solid primary-coloured
                         * box (custom buttons keep their hue), darkened on
                         * hover, with only a tiny corner rounding. No drop
                         * shadow / gradient. */
                        int flatFill = this.custom
                            ? (this.hover ? this.customHighlightColor : this.customColor)
                            : (BBSSettings.primaryColor.get() | Colors.A100);

                        if (!this.custom && this.hover)
                        {
                            flatFill = Colors.mulRGB(flatFill, 0.85F);
                        }

                        context.batcher.roundBox(x1, y1, x2 - x1, y2 - y1, flatFill, UIOrbBackground.flatRadius());
                    }
                    else if (round && opaque)
                    {
                        /* Soft layered drop shadow that lifts a touch on hover,
                         * selling the button as a raised, pressable surface. */
                        int lift = (int) (ha * 1.5F);

                        context.batcher.box(x1, y1 + 3 + lift, x2, y2 + 4 + lift, 0x22000000);
                        context.batcher.box(x1, y1 + 2 + lift, x2, y2 + 3 + lift, 0x33000000);

                        /* Subtle vertical sheen on the card fill. */
                        context.batcher.gradientRoundBox(x1, y1, x2 - x1, y2 - y1, Colors.mulRGB(color, 1.08F), Colors.mulRGB(color, 0.94F), radius);

                        /* Themed definition ring: faint at rest, a touch stronger
                         * on hover — matches the slider-card outline in all themes. */
                        int ring = lerpColor(BBSSettings.themedColor(Colors.setA(Colors.WHITE, 0.10F)), BBSSettings.themedColor(Colors.setA(Colors.WHITE, 0.30F)), ha);

                        context.batcher.roundOutline(x1, y1, x2, y2, ring, 1, radius);
                    }
                    else
                    {
                        context.batcher.box(x1, y1 + 2, x2, y2 + 2, 0x40000000);
                        this.area.render(context.batcher, color);
                    }
                }
                finally
                {
                    Batcher2D.popBackdropBypass();
                }
            }

            FontRenderer font = context.batcher.getFont();
            String label = font.limitToWidth(this.label.get(), this.area.w - 4);
            int x = this.area.mx(font.getWidth(label));
            int y = this.area.my(font.getHeight());

            context.batcher.text(label, x, y, Colors.mulRGB(this.textColor, this.hover ? 0.9F : 1F), this.textShadow);

            this.renderLockedArea(context);
        }
        finally
        {
            BBSSettings.popSuppressTheming();
        }
    }

    private void renderFSSkin(UIContext context)
    {
        int color = this.custom ? this.customColor : BBSSettings.fsPrimaryColor() | Colors.A100;

        if (this.hover)
        {
            color = this.custom ? this.customHighlightColor : Colors.mulRGB(color, 0.85F);
        }

        if (this.background)
        {
            context.batcher.bevelBox(this.area.x, this.area.y, this.area.ex(), this.area.ey(), color | Colors.A100, true, false);
        }

        FontRenderer font = context.batcher.getFont();
        String label = font.limitToWidth(this.label.get(), this.area.w - 4);
        int x = this.area.mx(font.getWidth(label));
        int y = this.area.my(font.getHeight());

        context.batcher.text(label, x, y, Colors.mulRGB(this.textColor, this.hover ? 0.9F : 1F), this.textShadow);
        this.renderLockedArea(context);
    }

    /** Per-channel ARGB interpolation, {@code x} in 0..1. */
    private static int lerpColor(int a, int b, float x)
    {
        int aa = (a >>> 24) & 0xff, ar = (a >> 16) & 0xff, ag = (a >> 8) & 0xff, ab = a & 0xff;
        int ba = (b >>> 24) & 0xff, br = (b >> 16) & 0xff, bg = (b >> 8) & 0xff, bb = b & 0xff;

        int ra = aa + (int) ((ba - aa) * x);
        int rr = ar + (int) ((br - ar) * x);
        int rg = ag + (int) ((bg - ag) * x);
        int rb = ab + (int) ((bb - ab) * x);

        return (ra << 24) | (rr << 16) | (rg << 8) | rb;
    }

    private static int withAlpha(int rgb, int alpha)
    {
        return ((alpha & 0xff) << 24) | (rgb & Colors.RGB);
    }
}
