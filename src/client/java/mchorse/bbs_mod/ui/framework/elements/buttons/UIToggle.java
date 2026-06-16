package mchorse.bbs_mod.ui.framework.elements.buttons;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.background.UIOrbBackground;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.ITextColoring;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.function.Consumer;

/**
 * Pill-shaped toggle, ported from ModernUI's {@code SwitchButton}.
 *
 * <p>Renders as a capsule track (rounded rect with radius = height / 2)
 * plus a circular thumb that slides between the two ends. The thumb
 * position is interpolated over {@link #ANIM_DURATION_MS} so flipping the
 * switch feels physical rather than instant. Track colour cross-fades
 * between the unchecked background and {@link BBSSettings#primaryColor} as
 * the animation progresses, same shape of effect ModernUI uses.</p>
 *
 * <p>The visible affordance changed (square → pill), but the public API —
 * {@code label}, {@code value}, {@code color}, {@link #getValue},
 * {@link #setValue}, {@code Consumer<UIToggle>} callback — is unchanged
 * so every existing caller across the BBS UI picks up the new look with
 * zero migration.</p>
 */
public class UIToggle extends UIClickable<UIToggle> implements ITextColoring
{
    /** Pill track width in px — wide enough that the thumb's full travel
     *  reads as a "switch" instead of a tiny tap target. */
    private static final int TRACK_W = 24;
    /** Pill track height in px. Thumb diameter == TRACK_H so the thumb
     *  sits flush in the capsule. */
    private static final int TRACK_H = 12;
    /** Right-edge padding from the toggle's bounding box. Keeps the pill
     *  off the very edge of the row so it doesn't kiss neighbouring UI. */
    private static final int TRACK_RIGHT_PAD = 2;
    /** Inner padding between pill edge and thumb circle — small enough
     *  that the thumb still dominates, big enough that the track colour
     *  reads as a frame. */
    private static final float THUMB_INSET = 1.5F;
    /** How long the thumb takes to cross the pill, in ms. ModernUI's
     *  SwitchButton uses the default ValueAnimator duration (300 ms); 160 ms
     *  feels snappier inside dense settings panels. */
    private static final long ANIM_DURATION_MS = 160L;

    public IKey label;
    public int color = Colors.WHITE;
    public boolean textShadow = true;
    private boolean value;

    /** When the current animation started. {@code 0} means no animation in
     *  flight — the displayed position equals {@link #value} fully. */
    private long animStartMs;
    /** The {@link #value} we were transitioning *from*. Stays valid until
     *  the animation finishes so we can interpolate from old → new without
     *  reading per-frame state from elsewhere. */
    private boolean animFromValue;

    public UIToggle(IKey label, Consumer<UIToggle> callback)
    {
        this(label, false, callback);
    }

    public UIToggle(IKey label, boolean value, Consumer<UIToggle> callback)
    {
        super(callback);

        this.label = label;
        this.value = value;
        this.animFromValue = value;
        this.h(14);
    }

    @Override
    public void setColor(int color, boolean shadow)
    {
        this.color(color, shadow);
    }

    public UIToggle label(IKey label)
    {
        this.label = label;

        return this;
    }

    public UIToggle setValue(boolean value)
    {
        if (value != this.value)
        {
            this.animFromValue = this.value;
            this.animStartMs = System.currentTimeMillis();
        }

        this.value = value;

        return this;
    }

    public UIToggle color(int color)
    {
        return this.color(color, true);
    }

    public UIToggle color(int color, boolean textShadow)
    {
        this.color = color;
        this.textShadow = textShadow;

        return this;
    }

    public boolean getValue()
    {
        return this.value;
    }

    @Override
    protected void click(int mouseWheel)
    {
        this.animFromValue = this.value;
        this.animStartMs = System.currentTimeMillis();
        this.value = !this.value;

        super.click(mouseWheel);
    }

    @Override
    protected UIToggle get()
    {
        return this;
    }

    /**
     * Current 0..1 thumb position. 0 = full left (unchecked), 1 = full
     * right (checked). During an animation the value is the eased
     * interpolation between the "from" and "to" states; once the animation
     * window closes it pins to {@code value ? 1 : 0}.
     */
    private float thumbPosition()
    {
        if (this.animStartMs == 0L)
        {
            return this.value ? 1F : 0F;
        }

        long elapsed = System.currentTimeMillis() - this.animStartMs;

        if (elapsed >= ANIM_DURATION_MS)
        {
            return this.value ? 1F : 0F;
        }

        float t = elapsed / (float) ANIM_DURATION_MS;
        /* smoothstep ease — same s-curve ModernUI's DECELERATE / ACCELERATE
         * interpolators produce at this scale, and cheap to compute every
         * frame without pulling in the keyframe-interp machinery. */
        float eased = t * t * (3F - 2F * t);
        float from = this.animFromValue ? 1F : 0F;
        float to = this.value ? 1F : 0F;

        return from + (to - from) * eased;
    }

    @Override
    protected void renderSkin(UIContext context)
    {
        if (UIOrbBackground.isFS())
        {
            this.renderFS(context);

            return;
        }

        if (UIOrbBackground.isFlat())
        {
            this.renderFlat(context);

            return;
        }

        FontRenderer font = context.batcher.getFont();
        String label = font.limitToWidth(this.label.get(), this.area.w - TRACK_W - 6);

        context.batcher.text(label, this.area.x, this.area.my(font.getHeight()), this.color, this.textShadow);

        /* Pill geometry — anchored to the right edge of the toggle's row,
         * centred vertically. We work in float space throughout so the SDF
         * shader's AA band doesn't get snapped onto pixel boundaries. */
        float trackX = this.area.ex() - TRACK_W - TRACK_RIGHT_PAD;
        float trackY = this.area.my() - TRACK_H * 0.5F;
        float trackRadius = TRACK_H * 0.5F;

        float pos = this.thumbPosition();

        /* Track colour: lerp unchecked-grey → primary-colour over the
         * animation window so the pill "fills in" rather than snap-flipping
         * — same effect ModernUI achieves via ColorEvaluator. */
        int uncheckedColor = Colors.A100 | (this.hover ? 0x3a3a3a : 0x444444);
        int checkedColor = Colors.A100 | (this.hover
            ? Colors.mulRGB(BBSSettings.primaryColor.get(), 0.85F)
            : BBSSettings.primaryColor.get());
        int trackColor = lerpColor(uncheckedColor, checkedColor, pos);

        context.batcher.roundBox(trackX, trackY, TRACK_W, TRACK_H, trackColor, (int) Math.ceil(trackRadius));

        /* Thumb — a white circle that slides between the two pill ends.
         * Travel range = pill width minus pill height (the room left after
         * the two semicircular caps). */
        float travel = TRACK_W - TRACK_H;
        float thumbCx = trackX + trackRadius + travel * pos;
        float thumbCy = trackY + trackRadius;
        float thumbR = trackRadius - THUMB_INSET;

        context.batcher.circle(thumbCx, thumbCy, thumbR, Colors.A100 | 0xFFFFFF);

        if (!this.isEnabled())
        {
            /* Half-alpha veil over the pill matches the existing disabled
             * pattern (square overlay over the old toggle) — kept so locked
             * settings still read as locked at a glance. */
            context.batcher.roundBox(trackX, trackY, TRACK_W, TRACK_H, Colors.A50, (int) Math.ceil(trackRadius));
            context.batcher.outlinedIcon(Icons.LOCKED, trackX + TRACK_W * 0.5F, this.area.my(), 0.5F, 0.5F);
        }
    }

    /**
     * Flat theme: the original BBS square two-cell toggle — a black-bordered
     * track that fills with the primary colour when on (grey when off) plus a
     * bevelled sliding knob. Instant (no pill animation), matching classic BBS.
     */
    private void renderFS(UIContext context)
    {
        FontRenderer font = context.batcher.getFont();
        int trackW = 22;
        int trackH = 10;
        int knob = 12;
        String label = font.limitToWidth(this.label.get(), this.area.w - trackW - 6);

        context.batcher.text(label, this.area.x, this.area.my(font.getHeight()), this.color, this.textShadow);

        int my = this.area.my();
        int trackRight = this.area.ex() - 2;
        int trackLeft = trackRight - trackW;
        int trackTop = my + knob / 2 - trackH;
        int trackBottom = my + knob / 2;
        int trackFill = this.value ? Colors.A100 | BBSSettings.fsPrimaryColor() : 0xff3a3d41;

        context.batcher.bevelBox(trackLeft, trackTop, trackRight, trackBottom, trackFill, false, true);

        int knobLeft = trackLeft + (this.value ? trackW - knob : 0);
        int knobTop = my - knob / 2;
        int knobColor = this.hover ? lerpColor(0xffc9cdd2, Colors.WHITE, 0.2F) : 0xffc9cdd2;

        context.batcher.bevelBox(knobLeft, knobTop, knobLeft + knob, knobTop + knob, knobColor, true, true);

        if (!this.isEnabled())
        {
            context.batcher.box(knobLeft, knobTop, knobLeft + knob, knobTop + knob, Colors.A50);
            context.batcher.outlinedIcon(Icons.LOCKED, trackLeft + trackW / 2, my, 0.5F, 0.5F);
        }
    }

    private void renderFlat(UIContext context)
    {
        FontRenderer font = context.batcher.getFont();
        String label = font.limitToWidth(this.label.get(), this.area.w - 18);

        context.batcher.text(label, this.area.x, this.area.my(font.getHeight()), this.color, this.textShadow);

        int w = 16;
        int h = 10;
        int x = this.area.ex() - w - 2;
        int y = this.area.my();
        int color = BBSSettings.primaryColor.get();

        if (this.hover)
        {
            color = Colors.mulRGB(color, 0.85F);
        }

        int offColor = UIOrbBackground.getInputFill();

        if (this.hover)
        {
            offColor = Colors.mulRGB(offColor, 1.25F);
        }

        context.batcher.box(x, y - h / 2, x + w, y - h / 2 + h, Colors.A100);
        context.batcher.box(x + 1, y - h / 2 + 1, x + w - 1, y - h / 2 + h - 1, this.value ? (Colors.A100 | color) : offColor);

        if (this.value)
        {
            context.batcher.gradientHBox(x + 1, y - h / 2 + 1, x + w / 2, y - h / 2 + h - 1, Colors.setA(Colors.WHITE, 0.33F), Colors.setA(Colors.WHITE, 0F));
        }
        else
        {
            context.batcher.gradientHBox(x + w / 2, y - h / 2 + 1, x + w - 1, y - h / 2 + h - 1, 0, Colors.A50);
        }

        if (!this.isEnabled())
        {
            context.batcher.box(x, y - h / 2, x + w, y - h / 2 + h, Colors.A50);
        }

        x += this.value ? w - 2 : 2;

        context.batcher.box(x - 4, y - 8, x + 4, y + 8, Colors.A100);
        context.batcher.box(x - 3, y - 7, x + 3, y + 7, Colors.WHITE);
        context.batcher.box(x - 2, y - 6, x + 3, y + 7, Colors.GRAY);
        context.batcher.box(x - 2, y - 6, x + 2, y + 6, Colors.LIGHTER_GRAY);

        if (!this.isEnabled())
        {
            context.batcher.box(x - 4, y - 8, x + 4, y + 8, Colors.A50);
            context.batcher.outlinedIcon(Icons.LOCKED, this.area.ex() - w / 2 - 2, y, 0.5F, 0.5F);
        }
    }

    /** Per-channel lerp on packed ARGB ints. {@code t} is clamped to
     *  [0,1] so callers don't have to. */
    private static int lerpColor(int from, int to, float t)
    {
        if (t <= 0F) return from;
        if (t >= 1F) return to;

        int fa = (from >>> 24) & 0xFF;
        int fr = (from >>> 16) & 0xFF;
        int fg = (from >>>  8) & 0xFF;
        int fb =  from         & 0xFF;
        int ta = (to   >>> 24) & 0xFF;
        int tr = (to   >>> 16) & 0xFF;
        int tg = (to   >>>  8) & 0xFF;
        int tb =  to           & 0xFF;

        int a = (int) (fa + (ta - fa) * t);
        int r = (int) (fr + (tr - fr) * t);
        int g = (int) (fg + (tg - fg) * t);
        int b = (int) (fb + (tb - fb) * t);

        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
