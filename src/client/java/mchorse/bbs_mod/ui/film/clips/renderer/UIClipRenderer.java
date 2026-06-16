package mchorse.bbs_mod.ui.film.clips.renderer;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.clips.ClipFactoryData;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.UIClips;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Envelope;
import mchorse.bbs_mod.utils.colors.Colors;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;

public class UIClipRenderer <T extends Clip> implements IUIClipRenderer<T>
{
    /**
     * Corner radius used for clip blocks. Deliberately small (the global
     * interface rounding is much larger) so adjacent clips read as distinct
     * blocks and it stays obvious where a track ends.
     */
    public static final int CLIP_ROUNDING = 3;

    /** The envelope fill never climbs past this fraction of the clip height. */
    private static final float ENVELOPE_MAX = 0.7F;

    @Override
    public void renderClip(UIContext context, UIClips clips, T clip, Area area, boolean selected, boolean current)
    {
        int y = area.y;
        int h = area.h;

        int left = area.x;
        int right = area.ex();

        if (current)
        {
            int color = BBSSettings.primaryColor.get();

            context.batcher.dropShadow(left + 2, y + 2, right - 2, y + h - 2, 8, Colors.A75 + color, color);
        }

        ClipFactoryData data = clips.getFactory().getData(clip);
        int color = Colors.A100 | data.color;

        if (clip.enabled.get())
        {
            this.renderBackground(context, color, clip, area, selected, current);
        }
        else
        {
            context.batcher.iconArea(Icons.DISABLED, color, left, y, (right - left), h);
        }

        if (right - left > 10 && clip.envelope.enabled.get())
        {
            this.renderEnvelope(context, clip.envelope, clip.duration.get(), data.color, left + 1, y + 1, right - 1, y + h - 1);
        }

        context.batcher.roundOutline(left, y, right, y + h, selected ? Colors.WHITE : Colors.A50, 1, CLIP_ROUNDING);

        FontRenderer font = context.batcher.getFont();
        String label = font.limitToWidth(clips.getClipDisplayName(clip), right - 6 - left);

        boolean alignTop = h >= 28;
        int labelY = alignTop ? y + 3 : y + (h - font.getHeight()) / 2;
        float iconAnchorY = alignTop ? 0F : 0.5F;
        int iconY = alignTop ? y + 3 : y + h / 2;

        if (right - left >= 20 && data.icon != null)
        {
            /* Half-size glyph so it reads as a subtle badge, not a billboard. */
            float iconW = data.icon.w * 0.5F;
            float iconH = data.icon.h * 0.5F;

            context.batcher.iconScaled(data.icon, Colors.mulA(Colors.mulRGB(Colors.WHITE, 0.75F), 0.5F), right - 2 - iconW, iconY - iconH * iconAnchorY, iconW, iconH);
        }

        if (!label.isEmpty())
        {
            context.batcher.textShadow(label, left + 5, labelY);
        }
    }

    protected void renderBackground(UIContext context, int color, T clip, Area area, boolean selected, boolean current)
    {
        context.batcher.roundBox(area.x, area.y, area.w, area.h, color, CLIP_ROUNDING);
    }

    /**
     * Render the envelope's preview directly on the clip block.
     *
     * <p>Instead of approximating the fade with straight ramps, this samples
     * {@link Envelope#factor(int, float)} per pixel across the clip so the
     * actual interpolation curve the user picked is drawn in HD: the {@code pre}
     * shape eases the fill up over the fade-in, it sits flat at the top while
     * the effect holds, and the {@code post} shape eases it back down over the
     * fade-out — a "mountain" (or half-mountain when one side never fades). The
     * fill is a 15%-opacity black overlay (so it just slightly darkens the
     * clip's own colour), capped at {@link #ENVELOPE_MAX} of the clip height.
     * Keyframe-driven envelopes are sampled the same way, so their custom curve
     * shows up too.</p>
     */
    private void renderEnvelope(UIContext context, Envelope envelope, int duration, int baseColor, int x1, int y1, int x2, int y2)
    {
        int width = x2 - x1;

        if (width <= 1 || duration <= 0)
        {
            return;
        }

        /* Just a 35%-opacity black overlay: it darkens whatever colour the clip
         * already is (slightly darker pink on a pink clip, slightly darker green
         * on a green clip) instead of painting an opaque blob over it. */
        int c = Colors.a(0.35F);
        int height = y2 - y1;

        BufferBuilder builder = Tessellator.getInstance().getBuffer();
        Matrix4f matrix = context.batcher.getContext().getMatrices().peek().getPositionMatrix();

        /* Enable alpha blending and bind the position-color shader, otherwise the
         * 15%-alpha black fill renders as opaque pitch black (the alpha channel is
         * ignored without blend). Mirrors what Batcher2D does for its own draws. */
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);

        builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);

        float prevX = x1;
        float prevTop = this.envelopeTop(envelope, duration, 0F, height, y2);

        for (int px = 1; px <= width; px++)
        {
            float tick = (px / (float) width) * duration;
            float x = x1 + px;
            float top = this.envelopeTop(envelope, duration, tick, height, y2);

            /* Quad between the previous and current sample, filled to the
             * bottom of the clip — two triangles. */
            builder.vertex(matrix, prevX, y2, 0F).color(c).next();
            builder.vertex(matrix, x, top, 0F).color(c).next();
            builder.vertex(matrix, prevX, prevTop, 0F).color(c).next();

            builder.vertex(matrix, prevX, y2, 0F).color(c).next();
            builder.vertex(matrix, x, y2, 0F).color(c).next();
            builder.vertex(matrix, x, top, 0F).color(c).next();

            prevX = x;
            prevTop = top;
        }

        BufferRenderer.drawWithGlobalProgram(builder.end());
    }

    /** Screen Y of the envelope fill at {@code tick}, capped at {@link #ENVELOPE_MAX}. */
    private float envelopeTop(Envelope envelope, int duration, float tick, int height, int y2)
    {
        float factor = MathUtils.clamp(envelope.factor(duration, tick), 0F, 1F);

        /* y grows downward, so a higher factor sits closer to the top (y2 is the bottom). */
        return y2 - factor * ENVELOPE_MAX * height;
    }

    @Override
    public String getDefaultLabel(UIClips clips, T clip)
    {
        Link type = clips.getFactory().getType(clip);
        return UIKeys.C_CLIP.get(type).get();
    }
}