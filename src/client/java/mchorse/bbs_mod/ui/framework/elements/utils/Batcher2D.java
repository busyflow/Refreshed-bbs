package mchorse.bbs_mod.ui.framework.elements.utils;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.background.UIOrbBackground;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import mchorse.bbs_mod.utils.resources.Pixels;

import java.nio.ByteBuffer;

import java.util.List;
import java.util.function.Supplier;

public class Batcher2D
{
    private static final int CODEX_ROUND_RADIUS = 7;
    private static int backdropBypassDepth;

    private static FontRenderer fontRenderer = new FontRenderer();

    private DrawContext context;
    private FontRenderer font;

    public static FontRenderer getDefaultTextRenderer()
    {
        fontRenderer.setRenderer(MinecraftClient.getInstance().textRenderer);

        return fontRenderer;
    }

    public static void pushBackdropBypass()
    {
        backdropBypassDepth++;
    }

    public static void popBackdropBypass()
    {
        if (backdropBypassDepth > 0)
        {
            backdropBypassDepth--;
        }
    }

    public Batcher2D(DrawContext context)
    {
        this.context = context;
        this.font = getDefaultTextRenderer();
    }

    public DrawContext getContext()
    {
        return this.context;
    }

    public FontRenderer getFont()
    {
        return this.font;
    }

    /* Screen space clipping */

    public void clip(Area area, UIContext context)
    {
        this.clip(area.x, area.y, area.w, area.h, context);
    }

    public void clip(int x, int y, int w, int h, UIContext context)
    {
        this.clip(context.globalX(x), context.globalY(y), w, h, context.menu.width, context.menu.height);
    }

    /**
     * Scissor (clip) the screen
     */
    public void clip(int x, int y, int w, int h, int sw, int sh)
    {
        this.context.enableScissor(x, y, x + w, y + h);
    }

    public void unclip(UIContext context)
    {
        this.unclip(context.menu.width, context.menu.height);
    }

    public void unclip(int sw, int sh)
    {
        this.context.disableScissor();
    }

    /* Solid rectangles */

    public void normalizedBox(float x1, float y1, float x2, float y2, int color)
    {
        float temp = x1;

        x1 = Math.min(x1, x2);
        x2 = Math.max(temp, x2);

        temp = y1;

        y1 = Math.min(y1, y2);
        y2 = Math.max(temp, y2);

        this.box(x1, y1, x2, y2, color);
    }

    public void box(float x1, float y1, float x2, float y2, int color)
    {
        /* Don't theme here — we delegate to either {@link #roundBox} (which
         * we theme below at its own entry) or the 4-colour {@link #box}
         * overload (which themes each corner). Theming here would double-
         * invert via the 4-colour path and flip black → white → black,
         * leaving panel backgrounds stuck in their original tone. */
        float w = x2 - x1;
        float h = y2 - y1;

        int radius = getInterfaceRoundness();

        /* Only round shapes that are wide & tall enough so dividers,
         * outline strips, scroll handles, etc. stay crisp. Everything
         * above the threshold goes through the same direct SDF path the
         * pill toggle uses — no codex backdrop halo, just one clean
         * antialiased rounded fill. */
        if (radius > 0 && w >= radius * 2 + 2 && h >= radius * 2 + 2)
        {
            this.roundBox(x1, y1, w, h, color, radius);
        }
        else
        {
            this.box(x1, y1, w, h, color, color, color, color);
        }
    }

    /**
     * Corner radius used by every {@link #box(float, float, float, float, int)} /
     * {@link #outline(float, float, float, float, int, int)} call that's
     * big enough to round. Always returns {@link #CODEX_ROUND_RADIUS} —
     * the {@code codex_rounding} setting in {@link BBSSettings} no longer
     * gates this, because the previous opt-in default left existing
     * configs stuck with squared chrome even after the setting was
     * flipped to default-on (the persisted-{@code false} won the read).
     * Hard-pinning the value here ensures buttons, inputs, context menus,
     * and panel backgrounds all pick up the SDF curve on first launch,
     * regardless of how old the user's config file is.
     */
    public static int getInterfaceRoundness()
    {
        if (UIOrbBackground.isFS())
        {
            return 0;
        }

        return CODEX_ROUND_RADIUS;
    }

    /**
     * Explicit unrounded fill — same signature as the 5-arg {@link #box}
     * but skips the rounding decision entirely. Use this for chrome that
     * should always render with sharp 90° corners regardless of the
     * global rounding state: dashboard taskbar, keyframe-editor body,
     * clip block bodies, etc.
     */
    public void flatBox(float x1, float y1, float x2, float y2, int color)
    {
        this.box(x1, y1, x2 - x1, y2 - y1, color, color, color, color);
    }

    /**
     * Draw a rectangle with smoothly antialiased rounded corners.
     *
     * <p>Routes through {@link #sdfRoundedQuad} which uses the custom
     * {@code rounded_rect} SDF shader for ModernUI-style smooth edges. If
     * the shader hasn't loaded yet (pre-init, resource pack reload mid-
     * frame, etc.) we fall back to a plain square fill so callers never see
     * a missing draw.</p>
     */
    public void roundBox(float x, float y, float w, float h, int color, int radius)
    {
        if (shouldDiscardBackdropFill(w, h, color))
        {
            return;
        }

        if (radius <= 0 || w <= 0 || h <= 0)
        {
            this.box(x, y, w, h, color, color, color, color);
            return;
        }

        /* Flat theme: clamp to a tiny radius so corners are barely rounded
         * (boxy) rather than the full themed curve. */
        float request = UIOrbBackground.isFlat() ? UIOrbBackground.flatRadius() : radius;
        float r = Math.min(request, Math.min(w, h) * 0.5F);

        if (!this.sdfRoundedQuad(x, y, w, h, r, 0F, color))
        {
            this.box(x, y, w, h, color, color, color, color);
        }
    }

    /**
     * Draw a stroked rounded rect (ring), {@code border} px thick, sitting
     * inside the (x1,y1)..(x2,y2) rect. Same SDF shader as
     * {@link #roundBox}, just with the stroke branch enabled. Falls back to
     * four 1px strips if the shader is unavailable.
     */
    public void roundOutline(float x1, float y1, float x2, float y2, int color, int border, int radius)
    {
        float w = x2 - x1;
        float h = y2 - y1;

        if (w <= 0F || h <= 0F || border <= 0)
        {
            return;
        }

        float request = UIOrbBackground.isFlat() ? UIOrbBackground.flatRadius() : radius;
        float r = Math.min(request, Math.min(w, h) * 0.5F);

        if (!this.sdfRoundedQuad(x1, y1, w, h, r, border, color))
        {
            /* squareOutline (not outline) to avoid re-entering the rounding
             * decision and looping forever when the shader is missing. */
            this.squareOutline(x1, y1, x2, y2, color, border);
        }
    }

    /**
     * Like {@link #roundBox} but takes one radius per corner. Lets callers
     * round only specific corners (e.g. a sidebar inside a panel that
     * should only round on the side touching the panel's outer edge).
     * Same SDF shader, so antialiasing quality matches {@link #roundBox}.
     */
    public void roundBoxPerCorner(float x, float y, float w, float h, int color,
                                  int rTL, int rTR, int rBR, int rBL)
    {
        if (shouldDiscardBackdropFill(w, h, color))
        {
            return;
        }

        if (w <= 0F || h <= 0F)
        {
            return;
        }

        float maxR = Math.min(w, h) * 0.5F;
        /* Flat theme: cap every (non-square) corner to the tiny flat radius;
         * corners passed as 0 stay square. */
        float cap = UIOrbBackground.isFlat() ? UIOrbBackground.flatRadius() : Float.MAX_VALUE;
        float ftl = Math.min(Math.min(rTL, cap), maxR);
        float ftr = Math.min(Math.min(rTR, cap), maxR);
        float fbr = Math.min(Math.min(rBR, cap), maxR);
        float fbl = Math.min(Math.min(rBL, cap), maxR);

        if (!this.sdfRoundedQuad(x, y, w, h, ftl, ftr, fbr, fbl, 0F, color))
        {
            this.box(x, y, w, h, color, color, color, color);
        }
    }

    /**
     * Vertical-gradient sibling of {@link #roundBox}: same SDF silhouette and
     * antialiasing, but the fill ramps from {@code topColor} at the top edge
     * to {@code bottomColor} at the bottom. The rasteriser already
     * interpolates the per-vertex colour across the quad, so we just hand the
     * top verts one colour and the bottom verts another — no extra uniforms,
     * no banding. Buttons / cards use it for a subtle light-from-above sheen
     * instead of a flat fill.
     */
    public void gradientRoundBox(float x, float y, float w, float h, int topColor, int bottomColor, int radius)
    {
        if (shouldDiscardBackdropFill(w, h, topColor, bottomColor))
        {
            return;
        }

        /* Flat theme has no gradients — fall back to a solid (top colour),
         * tiny-rounded fill via roundBox. */
        if (UIOrbBackground.isFlat())
        {
            this.roundBox(x, y, w, h, topColor, radius);
            return;
        }

        if (radius <= 0 || w <= 0 || h <= 0)
        {
            this.box(x, y, w, h, topColor, topColor, bottomColor, bottomColor);
            return;
        }

        float r = Math.min(radius, Math.min(w, h) * 0.5F);

        if (!this.sdfRoundedQuadVertical(x, y, w, h, r, r, r, r, 0F, topColor, bottomColor))
        {
            this.box(x, y, w, h, topColor, topColor, bottomColor, bottomColor);
        }
    }

    /**
     * Frosted-glass fill for menu / overlay backgrounds: the translucent
     * rounded {@code base} with a soft top-down white sheen clipped to the
     * rounded silhouette. This does not run the backdrop blur itself; callers
     * that want true blur can draw {@code UIBackdropBlur} first, then layer
     * this themed tint and sheen on top. Call this from a panel's background
     * pass so it sits <em>behind</em> the panel's text and buttons. Wrapped in
     * a backdrop bypass so the neutral fill isn't dropped by the backdrop-
     * discard guard.
     */
    public void glassPanel(float x, float y, float w, float h, int radius, int base)
    {
        if (w <= 0F || h <= 0F)
        {
            return;
        }

        pushBackdropBypass();

        try
        {
            this.roundBox(x, y, w, h, UIOrbBackground.isFlat() ? UIOrbBackground.getFlatMenuColor() : base, radius);

            if (!UIOrbBackground.isFlat())
            {
                this.gradientRoundBox(x, y, w, h, Colors.setA(Colors.WHITE, 0.07F), Colors.setA(Colors.WHITE, 0F), radius);
            }
        }
        finally
        {
            popBackdropBypass();
        }
    }

    /**
     * Soft radial glow: a filled disc whose colour fades from {@code inner}
     * at the centre to {@code outer} at {@code radius}. Pass a transparent
     * {@code outer} (alpha 0) for an ambient halo that melts into the
     * background. Drawn as a triangle fan with vanilla's position-colour
     * shader, so it composites correctly over panels / images alike.
     */
    public void radialGradient(float cx, float cy, float radius, int inner, int outer)
    {
        this.radialGradient(cx, cy, radius, inner, outer, 32);
    }

    public void radialGradient(float cx, float cy, float radius, int inner, int outer, int segments)
    {
        if (radius <= 0F || segments < 3)
        {
            return;
        }

        Matrix4f matrix = this.context.getMatrices().peek().getPositionMatrix();
        BufferBuilder builder = Tessellator.getInstance().getBuffer();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);

        builder.begin(VertexFormat.DrawMode.TRIANGLE_FAN, VertexFormats.POSITION_COLOR);
        builder.vertex(matrix, cx, cy, 0F).color(inner).next();

        for (int i = 0; i <= segments; i++)
        {
            double a = (i / (double) segments) * Math.PI * 2D;

            builder.vertex(matrix, cx + (float) Math.cos(a) * radius, cy + (float) Math.sin(a) * radius, 0F).color(outer).next();
        }

        BufferRenderer.drawWithGlobalProgram(builder.end());

        this.context.draw();
    }

    /**
     * Filled flat triangle through the three given points, drawn with
     * vanilla's position-colour shader so it composites over panels and the
     * orb backdrop alike. Used for the timeline playhead bead.
     */
    public void triangle(float x1, float y1, float x2, float y2, float x3, float y3, int color)
    {
        Matrix4f matrix = this.context.getMatrices().peek().getPositionMatrix();
        BufferBuilder builder = Tessellator.getInstance().getBuffer();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);

        builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
        builder.vertex(matrix, x1, y1, 0F).color(color).next();
        builder.vertex(matrix, x2, y2, 0F).color(color).next();
        builder.vertex(matrix, x3, y3, 0F).color(color).next();

        BufferRenderer.drawWithGlobalProgram(builder.end());

        this.context.draw();
    }

    /**
     * Filled circle (antialiased) — drawn as a square rounded rect with
     * radius = side/2 so the same SDF shader does double duty. Centre is
     * (cx, cy), radius is r.
     */
    public void circle(float cx, float cy, float r, int color)
    {
        if (r <= 0F)
        {
            return;
        }

        float size = r * 2F;

        if (!this.sdfRoundedQuad(cx - r, cy - r, size, size, r, 0F, color))
        {
            /* Fallback: small AA-less square. Better than nothing. */
            this.box(cx - r, cy - r, cx + r, cy + r, color);
        }
    }

    /**
     * Workhorse for every smooth-corner primitive on this batcher. Submits
     * a single quad with UV0 encoding each vertex's pixel offset from the
     * rect's centre, then the {@code rounded_rect} shader does the SDF +
     * smoothstep AA. Returns {@code false} when the shader hasn't loaded
     * yet so the caller can pick a fallback.
     *
     * @param thickness 0 → filled, &gt;0 → stroked ring this many px wide.
     */
    private boolean sdfRoundedQuad(float x, float y, float w, float h, float r, float thickness, int color)
    {
        return this.sdfRoundedQuad(x, y, w, h, r, r, r, r, thickness, color);
    }

    /**
     * Per-corner variant of {@link #sdfRoundedQuad(float, float, float, float, float, float, int)}.
     * Each {@code r*} is the corner radius for that corner in pixels;
     * mixing values yields shapes like "panel sidebar — only round the
     * side that meets the outer edge" without giving up SDF antialiasing
     * on the rounded corners.
     */
    private boolean sdfRoundedQuad(float x, float y, float w, float h,
                                    float rTL, float rTR, float rBR, float rBL,
                                    float thickness, int color)
    {
        ShaderProgram program = BBSShaders.getRoundedRectProgram();

        if (program == null)
        {
            return false;
        }

        /* Inflate the geometry by 1 px so the AA band (smoothstep range
         * ±SmoothEdge) doesn't get clipped by the quad edge. Compensate by
         * widening HalfSize / fragOffset so the SDF sees the original
         * dimensions — only the geometry grows. */
        float pad = 1F;
        float hw = w * 0.5F;
        float hh = h * 0.5F;
        float cx = x + hw;
        float cy = y + hh;
        float ohw = hw + pad;
        float ohh = hh + pad;

        GlUniform halfSize = program.getUniform("HalfSize");
        GlUniform cornerRadii = program.getUniform("CornerRadii");
        GlUniform thicknessU = program.getUniform("Thickness");
        GlUniform smoothEdge = program.getUniform("SmoothEdge");

        if (halfSize != null) halfSize.set(hw, hh);
        /* Shader expects (TL, TR, BR, BL). */
        if (cornerRadii != null) cornerRadii.set(rTL, rTR, rBR, rBL);
        if (thicknessU != null) thicknessU.set(thickness);
        /* 0 → fragment shader picks its own derivative-driven AA width
         * (one-pixel band, crisp regardless of UI scale). Set this to a
         * positive number only when you want a soft / glow edge. */
        if (smoothEdge != null) smoothEdge.set(0F);

        Matrix4f matrix = this.context.getMatrices().peek().getPositionMatrix();
        BufferBuilder builder = Tessellator.getInstance().getBuffer();

        RenderSystem.enableBlend();
        RenderSystem.setShader(() -> program);

        builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_TEXTURE_COLOR);

        /* UV0 = pixel offset of this vertex from rect centre. The fragment
         * shader uses it directly as the SDF input — no normalisation, the
         * shader works in pixel units so SmoothEdge stays a 1 px band
         * regardless of rect size. */
        this.sdfVertex(builder, matrix, cx - ohw, cy - ohh, -ohw, -ohh, color);
        this.sdfVertex(builder, matrix, cx - ohw, cy + ohh, -ohw,  ohh, color);
        this.sdfVertex(builder, matrix, cx + ohw, cy + ohh,  ohw,  ohh, color);
        this.sdfVertex(builder, matrix, cx - ohw, cy - ohh, -ohw, -ohh, color);
        this.sdfVertex(builder, matrix, cx + ohw, cy + ohh,  ohw,  ohh, color);
        this.sdfVertex(builder, matrix, cx + ohw, cy - ohh,  ohw, -ohh, color);

        BufferRenderer.drawWithGlobalProgram(builder.end());

        this.context.draw();
        return true;
    }

    /**
     * Two-colour vertical variant of {@link #sdfRoundedQuad(float, float, float, float, float, float, float, float, float, int)}.
     * Identical SDF / AA setup; the only difference is the top verts carry
     * {@code colorTop} and the bottom verts {@code colorBottom}, so the
     * rasteriser interpolates a smooth vertical ramp clipped to the rounded
     * silhouette. Backs {@link #gradientRoundBox}.
     */
    private boolean sdfRoundedQuadVertical(float x, float y, float w, float h,
                                            float rTL, float rTR, float rBR, float rBL,
                                            float thickness, int colorTop, int colorBottom)
    {
        ShaderProgram program = BBSShaders.getRoundedRectProgram();

        if (program == null)
        {
            return false;
        }

        float pad = 1F;
        float hw = w * 0.5F;
        float hh = h * 0.5F;
        float cx = x + hw;
        float cy = y + hh;
        float ohw = hw + pad;
        float ohh = hh + pad;

        GlUniform halfSize = program.getUniform("HalfSize");
        GlUniform cornerRadii = program.getUniform("CornerRadii");
        GlUniform thicknessU = program.getUniform("Thickness");
        GlUniform smoothEdge = program.getUniform("SmoothEdge");

        if (halfSize != null) halfSize.set(hw, hh);
        if (cornerRadii != null) cornerRadii.set(rTL, rTR, rBR, rBL);
        if (thicknessU != null) thicknessU.set(thickness);
        if (smoothEdge != null) smoothEdge.set(0F);

        Matrix4f matrix = this.context.getMatrices().peek().getPositionMatrix();
        BufferBuilder builder = Tessellator.getInstance().getBuffer();

        RenderSystem.enableBlend();
        RenderSystem.setShader(() -> program);

        builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_TEXTURE_COLOR);

        this.sdfVertex(builder, matrix, cx - ohw, cy - ohh, -ohw, -ohh, colorTop);
        this.sdfVertex(builder, matrix, cx - ohw, cy + ohh, -ohw,  ohh, colorBottom);
        this.sdfVertex(builder, matrix, cx + ohw, cy + ohh,  ohw,  ohh, colorBottom);
        this.sdfVertex(builder, matrix, cx - ohw, cy - ohh, -ohw, -ohh, colorTop);
        this.sdfVertex(builder, matrix, cx + ohw, cy + ohh,  ohw,  ohh, colorBottom);
        this.sdfVertex(builder, matrix, cx + ohw, cy - ohh,  ohw, -ohh, colorTop);

        BufferRenderer.drawWithGlobalProgram(builder.end());

        this.context.draw();
        return true;
    }

    private void sdfVertex(BufferBuilder builder, Matrix4f matrix, float x, float y, float u, float v, int color)
    {
        builder.vertex(matrix, x, y, 0F).texture(u, v).color(color).next();
    }

    public void box(float x, float y, float w, float h, int color1, int color2, int color3, int color4)
    {
        if (shouldDiscardBackdropFill(w, h, color1, color2, color3, color4))
        {
            return;
        }

        Matrix4f matrix4f = this.context.getMatrices().peek().getPositionMatrix();
        BufferBuilder builder = Tessellator.getInstance().getBuffer();

        builder.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);

        this.fillRect(builder, matrix4f, x, y, w, h, color1, color2, color3, color4);

        RenderSystem.enableBlend();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        BufferRenderer.drawWithGlobalProgram(builder.end());

        this.context.draw();
    }

    public void fillRect(BufferBuilder builder, Matrix4f matrix4f, float x, float y, float w, float h, int color1, int color2, int color3, int color4)
    {
        /* c1 ---- c2
         * |        |
         * c3 ---- c4 */
        builder.vertex(matrix4f, x, y, 0).color(color1).next();
        builder.vertex(matrix4f, x, y + h, 0).color(color3).next();
        builder.vertex(matrix4f, x + w, y + h, 0).color(color4).next();
        builder.vertex(matrix4f, x + w, y, 0).color(color2).next();
    }

    public void bevelBox(int x1, int y1, int x2, int y2, int fill, boolean shadow, boolean border)
    {
        if (border)
        {
            this.flatBox(x1, y1, x2, y2, Colors.A100);

            x1++;
            y1++;
            x2--;
            y2--;
        }

        this.flatBox(x1, y1, x2, y2, fill);

        if (BBSSettings.interfaceShadows != null && !BBSSettings.interfaceShadows.get())
        {
            return;
        }

        int light = lerpColor(fill, Colors.WHITE, 0.35F);

        this.flatBox(x1, y1, x2, y1 + 1, light);
        this.flatBox(x1, y1, x1 + 1, y2, light);

        if (shadow)
        {
            this.flatBox(x1, y2 - 2, x2, y2, lerpColor(fill, Colors.A100, 0.4F));
        }
    }

    private static int lerpColor(int from, int to, float t)
    {
        int fa = (from >>> 24) & 0xff;
        int fr = (from >>> 16) & 0xff;
        int fg = (from >>> 8) & 0xff;
        int fb = from & 0xff;
        int ta = (to >>> 24) & 0xff;
        int tr = (to >>> 16) & 0xff;
        int tg = (to >>> 8) & 0xff;
        int tb = to & 0xff;

        int a = fa + Math.round((ta - fa) * t);
        int r = fr + Math.round((tr - fr) * t);
        int g = fg + Math.round((tg - fg) * t);
        int b = fb + Math.round((tb - fb) * t);

        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public void dropShadow(int left, int top, int right, int bottom, int offset, int opaque, int shadow)
    {
        if (shouldDiscardBackdropFill(right - left, bottom - top, opaque, shadow))
        {
            return;
        }

        left -= offset;
        top -= offset;
        right += offset;
        bottom += offset;

        Matrix4f matrix4f = this.context.getMatrices().peek().getPositionMatrix();
        BufferBuilder builder = Tessellator.getInstance().getBuffer();

        builder.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);

        /* Draw opaque part */
        builder.vertex(matrix4f, left + offset, top + offset, 0).color(opaque).next();
        builder.vertex(matrix4f,left + offset, bottom - offset, 0).color(opaque).next();
        builder.vertex(matrix4f, right - offset, bottom - offset, 0).color(opaque).next();
        builder.vertex(matrix4f, right - offset, top + offset, 0).color(opaque).next();

        /* Draw top shadow */
        builder.vertex(matrix4f, left, top, 0).color(shadow).next();
        builder.vertex(matrix4f,left + offset, top + offset, 0).color(opaque).next();
        builder.vertex(matrix4f, right - offset, top + offset, 0).color(opaque).next();
        builder.vertex(matrix4f, right, top, 0).color(shadow).next();

        /* Draw bottom shadow */
        builder.vertex(matrix4f, left + offset, bottom - offset, 0).color(opaque).next();
        builder.vertex(matrix4f,left, bottom, 0).color(shadow).next();
        builder.vertex(matrix4f, right, bottom, 0).color(shadow).next();
        builder.vertex(matrix4f, right - offset, bottom - offset, 0).color(opaque).next();

        /* Draw left shadow */
        builder.vertex(matrix4f, left, top, 0).color(shadow).next();
        builder.vertex(matrix4f, left, bottom, 0).color(shadow).next();
        builder.vertex(matrix4f, left + offset, bottom - offset, 0).color(opaque).next();
        builder.vertex(matrix4f,left + offset, top + offset, 0).color(opaque).next();

        /* Draw right shadow */
        builder.vertex(matrix4f, right - offset, top + offset, 0).color(opaque).next();
        builder.vertex(matrix4f, right - offset, bottom - offset, 0).color(opaque).next();
        builder.vertex(matrix4f, right, bottom, 0).color(shadow).next();
        builder.vertex(matrix4f,right, top, 0).color(shadow).next();

        RenderSystem.enableBlend();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        BufferRenderer.drawWithGlobalProgram(builder.end());
    }

    /* Gradients */

    public void gradientHBox(float x1, float y1, float x2, float y2, int leftColor, int rightColor)
    {
        this.box(x1, y1, x2 - x1, y2 - y1, leftColor, rightColor, leftColor, rightColor);
    }

    public void gradientVBox(float x1, float y1, float x2, float y2, int topColor, int bottomColor)
    {
        this.box(x1, y1, x2 - x1, y2 - y1, topColor, topColor, bottomColor, bottomColor);
    }

    private static boolean shouldDiscardBackdropFill(float w, float h, int... colors)
    {
        if (backdropBypassDepth > 0 || w <= 0F || h <= 0F)
        {
            return false;
        }

        if (UIOrbBackground.isFlat())
        {
            return false;
        }

        if (w <= 3F || h <= 3F)
        {
            return false;
        }

        if (w * h < 1400F && w < 96F && h < 48F)
        {
            return false;
        }

        boolean visible = false;

        for (int color : colors)
        {
            int alpha = (color >>> 24) & 0xff;

            if (alpha <= 8)
            {
                continue;
            }

            visible = true;

            if (!isNeutralBackdropColor(color))
            {
                return false;
            }
        }

        return visible;
    }

    private void drawGlassBorder(float x, float y, float w, float h, int radius)
    {
        if (w < 80F || h < 54F)
        {
            return;
        }

        float inset = w > 170F && h > 90F ? 3F : 1F;
        float ix = x + inset;
        float iy = y + inset;
        float iw = w - inset * 2F;
        float ih = h - inset * 2F;
        int r = Math.max(0, Math.min(radius <= 0 ? CODEX_ROUND_RADIUS : radius, (int) (Math.min(iw, ih) * 0.5F)));
        int accent = BBSSettings.primaryColor == null ? 0x8f54f7 : BBSSettings.primaryColor.get() & Colors.RGB;
        int frostTop = Colors.setA(Colors.WHITE, 0.082F);
        int frostBottom = Colors.setA(Colors.WHITE, 0.026F);
        int hair = Colors.setA(Colors.WHITE, 0.16F);
        int inner = Colors.setA(Colors.WHITE, 0.075F);
        int sheen = Colors.setA(Colors.WHITE, 0.12F);
        int accentLine = Colors.setA(accent, 0.38F);
        int accentFade = Colors.setA(accent, 0F);

        pushBackdropBypass();

        try
        {
            this.gradientRoundBox(ix, iy, iw, ih, frostTop, frostBottom, r);
            this.roundOutline(ix, iy, ix + iw, iy + ih, hair, 1, r);

            if (iw > 120F && ih > 72F)
            {
                this.roundOutline(ix + 1, iy + 1, ix + iw - 1, iy + ih - 1, inner, 1, Math.max(0, r - 1));
                this.gradientVBox(ix + 2, iy + 1, ix + iw - 2, iy + Math.min(ih * 0.18F, 18F), sheen, 0);
                this.gradientHBox(ix, iy + 1, ix + Math.min(iw * 0.34F, 160F), iy + 2, accentLine, accentFade);
                this.gradientVBox(ix + 1, iy, ix + 2, iy + Math.min(ih * 0.42F, 220F), accentLine, accentFade);
            }
        }
        finally
        {
            popBackdropBypass();
        }
    }

    private static boolean isNeutralBackdropColor(int color)
    {
        int r = (color >> 16) & 0xff;
        int g = (color >> 8) & 0xff;
        int b = color & 0xff;
        int max = Math.max(r, Math.max(g, b));
        int min = Math.min(r, Math.min(g, b));

        return max - min <= 38;
    }

    public void dropCircleShadow(int x, int y, int radius, int segments, int opaque, int shadow)
    {
        Matrix4f matrix4f = this.context.getMatrices().peek().getPositionMatrix();
        BufferBuilder builder = Tessellator.getInstance().getBuffer();

        builder.begin(VertexFormat.DrawMode.TRIANGLE_FAN, VertexFormats.POSITION_COLOR);
        builder.vertex(matrix4f, x, y, 0F).color(opaque).next();

        for (int i = 0; i <= segments; i ++)
        {
            double a = i / (double) segments * Math.PI * 2 - Math.PI / 2;

            builder.vertex(matrix4f, (float) (x - Math.cos(a) * radius), (float) (y + Math.sin(a) * radius), 0F).color(shadow).next();
        }
    }

    public void dropCircleShadow(int x, int y, int radius, int offset, int segments, int opaque, int shadow)
    {
        if (offset >= radius)
        {
            this.dropCircleShadow(x, y, radius, segments, opaque, shadow);

            return;
        }

        Matrix4f matrix4f = this.context.getMatrices().peek().getPositionMatrix();

        BufferBuilder builder = Tessellator.getInstance().getBuffer();

        RenderSystem.enableBlend();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);

        /* Draw opaque base */
        builder.begin(VertexFormat.DrawMode.TRIANGLE_FAN, VertexFormats.POSITION_COLOR);
        builder.vertex(matrix4f, x, y, 0F).color(opaque).next();

        for (int i = 0; i <= segments; i ++)
        {
            double a = i / (double) segments * Math.PI * 2 - Math.PI / 2;

            builder.vertex(matrix4f, (int) (x - Math.cos(a) * offset), (int) (y + Math.sin(a) * offset), 0F).color(opaque).next();
        }

        BufferRenderer.drawWithGlobalProgram(builder.end());

        /* Draw outer shadow */
        builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);

        for (int i = 0; i < segments; i ++)
        {
            double alpha1 = i / (double) segments * Math.PI * 2 - Math.PI / 2;
            double alpha2 = (i + 1) / (double) segments * Math.PI * 2 - Math.PI / 2;

            builder.vertex(matrix4f, (float) (x - Math.cos(alpha2) * offset), (float) (y + Math.sin(alpha2) * offset), 0F).color(opaque).next();
            builder.vertex(matrix4f, (float) (x - Math.cos(alpha1) * offset), (float) (y + Math.sin(alpha1) * offset), 0F).color(opaque).next();
            builder.vertex(matrix4f, (float) (x - Math.cos(alpha1) * radius), (float) (y + Math.sin(alpha1) * radius), 0F).color(shadow).next();
            builder.vertex(matrix4f, (float) (x - Math.cos(alpha2) * offset), (float) (y + Math.sin(alpha2) * offset), 0F).color(opaque).next();
            builder.vertex(matrix4f, (float) (x - Math.cos(alpha1) * radius), (float) (y + Math.sin(alpha1) * radius), 0F).color(shadow).next();
            builder.vertex(matrix4f, (float) (x - Math.cos(alpha2) * radius), (float) (y + Math.sin(alpha2) * radius), 0F).color(shadow).next();
        }

        BufferRenderer.drawWithGlobalProgram(builder.end());
    }

    /* Outline methods */

    public void outlineCenter(float x, float y, float offset, int color)
    {
        this.outlineCenter(x, y, offset, color, 1);
    }

    public void outlineCenter(float x, float y, float offset, int color, int border)
    {
        this.outline(x - offset, y - offset, x + offset, y + offset, color, border);
    }

    public void outline(float x1, float y1, float x2, float y2, int color)
    {
        this.outline(x1, y1, x2, y2, color, 1);
    }

    /**
     * Draw rectangle outline with given border.
     *
     * <p>When the codex (ModernUI-style) rounding is enabled and the rect
     * is large enough to round visually, routes through the SDF stroke
     * shader so the outline matches the rounded fill underneath. Falls back
     * to four 1-px strips for tiny rects (dividers, scroll handles) where
     * rounding would look broken.</p>
     */
    public void outline(float x1, float y1, float x2, float y2, int color, int border)
    {
        float w = x2 - x1;
        float h = y2 - y1;
        int radius = getInterfaceRoundness();

        if (radius > 0 && w >= radius * 2 + 2 && h >= radius * 2 + 2)
        {
            this.roundOutline(x1, y1, x2, y2, color, border, radius);
            return;
        }

        this.squareOutline(x1, y1, x2, y2, color, border);
    }

    /** Plain four-strip outline — kept separate so primitives that must
     *  never round (e.g. the codex backdrop test inside {@code roundOutline}
     *  fallback) can call into it without re-entering {@link #outline}. */
    private void squareOutline(float x1, float y1, float x2, float y2, int color, int border)
    {
        this.box(x1, y1, x1 + border, y2, color);
        this.box(x2 - border, y1, x2, y2, color);
        this.box(x1 + border, y1, x2 - border, y1 + border, color);
        this.box(x1 + border, y2 - border, x2 - border, y2, color);
    }

    /* Icon */

    public void icon(Icon icon, float x, float y)
    {
        this.icon(icon, Colors.WHITE, x, y);
    }

    public void icon(Icon icon, int color, float x, float y)
    {
        this.icon(icon, color, x, y, 0F, 0F);
    }

    public void icon(Icon icon, float x, float y, float ax, float ay)
    {
        this.icon(icon, Colors.WHITE, x, y, ax, ay);
    }

    public void icon(Icon icon, int color, float x, float y, float ax, float ay)
    {
        if (icon.texture == null)
        {
            return;
        }

        color = BBSSettings.themedIcon(color);

        x -= icon.w * ax;
        y -= icon.h * ay;

        var tex = BBSModClient.getTextures().getTexture(icon.texture, GL11.GL_LINEAR);
        float sourceX = icon.sourceX();
        float sourceY = icon.sourceY();

        /* Subtle drop shadow so natural-coloured icons stay legible on the
         * bright daylight surfaces (harmless on dark themes — it melts in). */
        this.texturedBox(tex, color, x, y, icon.w, icon.h, sourceX, sourceY, sourceX + icon.sourceW(), sourceY + icon.sourceH(), icon.textureW, icon.textureH);
    }

    public void iconArea(Icon icon, float x, float y, float w, float h)
    {
        this.iconArea(icon, Colors.WHITE, x, y, w, h);
    }

    public void iconArea(Icon icon, int color, float x, float y, float w, float h)
    {
        color = BBSSettings.themedIcon(color);

        var tex = BBSModClient.getTextures().getTexture(icon.texture, GL11.GL_LINEAR);
        this.texturedArea(tex, color, x, y, w, h, icon.sourceX(), icon.sourceY(), icon.sourceW(), icon.sourceH(), icon.textureW, icon.textureH);
    }

    /**
     * Draw an icon scaled into a {@code w}x{@code h} box. Unlike
     * {@link #iconArea} (which <em>tiles</em> the source region and clips it
     * when the destination is smaller), this stretches the whole glyph onto
     * the destination quad, so it can be shrunk or grown cleanly.
     */
    public void iconScaled(Icon icon, int color, float x, float y, float w, float h)
    {
        if (icon.texture == null)
        {
            return;
        }

        color = BBSSettings.themedIcon(color);

        var tex = BBSModClient.getTextures().getTexture(icon.texture, GL11.GL_LINEAR);
        float sourceX = icon.sourceX();
        float sourceY = icon.sourceY();
        this.texturedBox(tex, color, x, y, w, h, sourceX, sourceY, sourceX + icon.sourceW(), sourceY + icon.sourceH(), icon.textureW, icon.textureH);
    }

    public void outlinedIcon(Icon icon, float x, float y, float ax, float ay)
    {
        this.outlinedIcon(icon, x, y, Colors.WHITE, ax, ay);
    }

    /**
     * Draw an icon with a black outline.
     */
    public void outlinedIcon(Icon icon, float x, float y, int color, float ax, float ay)
    {
        this.icon(icon, Colors.A100, x - 1, y, ax, ay);
        this.icon(icon, Colors.A100, x + 1, y, ax, ay);
        this.icon(icon, Colors.A100, x, y - 1, ax, ay);
        this.icon(icon, Colors.A100, x, y + 1, ax, ay);
        this.icon(icon, color, x, y, ax, ay);
    }

    /* Textured box */

    public void fullTexturedBox(Texture texture, float x, float y, float w, float h)
    {
        this.fullTexturedBox(texture, Colors.WHITE, x, y, w, h);
    }

    public void fullTexturedBox(Texture texture, int color, float x, float y, float w, float h)
    {
        this.texturedBox(texture, color, x, y, w, h, 0, 0, w, h, (int) w, (int) h);
    }

    public void texturedBox(Texture texture, int color, float x, float y, float w, float h, float u1, float v1, float u2, float v2)
    {
        this.texturedBox(texture, color, x, y, w, h, u1, v1, u2, v2, texture.width, texture.height);
    }

    public void texturedBox(Texture texture, int color, float x, float y, float w, float h, float u, float v)
    {
        this.texturedBox(texture, color, x, y, w, h, u, v, u + w, v + h, texture.width, texture.height);
    }

    public void texturedBox(Texture texture, int color, float x, float y, float w, float h, float u1, float v1, float u2, float v2, int textureW, int textureH)
    {
        RenderSystem.setShaderTexture(0, texture.id);

        Matrix4f matrix = this.context.getMatrices().peek().getPositionMatrix();
        BufferBuilder builder = Tessellator.getInstance().getBuffer();

        RenderSystem.setShader(GameRenderer::getPositionTexColorProgram);

        builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_TEXTURE_COLOR);
        this.fillTexturedBox(builder, matrix, color, x, y, w, h, u1, v1, u2, v2, textureW, textureH);

        BufferRenderer.drawWithGlobalProgram(builder.end());
    }

    public void texturedBox(int texture, int color, float x, float y, float w, float h, float u1, float v1, float u2, float v2, int textureW, int textureH)
    {
        this.texturedBox(GameRenderer::getPositionTexColorProgram, texture, color, x, y, w, h, u1, v1, u2, v2, textureW, textureH);
    }

    public void texturedBox(Supplier<ShaderProgram> shader, int texture, int color, float x, float y, float w, float h, float u1, float v1, float u2, float v2, int textureW, int textureH)
    {
        RenderSystem.setShaderTexture(0, texture);

        Matrix4f matrix = this.context.getMatrices().peek().getPositionMatrix();
        BufferBuilder builder = Tessellator.getInstance().getBuffer();

        RenderSystem.setShader(shader);

        builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_TEXTURE_COLOR);
        this.fillTexturedBox(builder, matrix, color, x, y, w, h, u1, v1, u2, v2, textureW, textureH);

        BufferRenderer.drawWithGlobalProgram(builder.end());
    }

    private void fillTexturedBox(BufferBuilder builder, Matrix4f matrix, int color, float x, float y, float w, float h, float u1, float v1, float u2, float v2, int textureW, int textureH)
    {
        builder.vertex(matrix, x, y + h, 0F).texture(u1 / (float) textureW, v2 / (float) textureH).color(color).next();
        builder.vertex(matrix, x + w, y + h, 0F).texture(u2 / (float) textureW, v2 / (float) textureH).color(color).next();
        builder.vertex(matrix, x + w, y, 0F).texture(u2 / (float) textureW, v1 / (float) textureH).color(color).next();
        builder.vertex(matrix, x, y + h, 0F).texture(u1 / (float) textureW, v2 / (float) textureH).color(color).next();
        builder.vertex(matrix, x + w, y, 0F).texture(u2 / (float) textureW, v1 / (float) textureH).color(color).next();
        builder.vertex(matrix, x, y, 0F).texture(u1 / (float) textureW, v1 / (float) textureH).color(color).next();
    }

    /* Repeatable textured box */

    public void texturedArea(Texture texture, int color, float x, float y, float w, float h, float u, float v, float tileW, float tileH, int tw, int th)
    {
        int countX = (int) (((w - 1) / tileW) + 1);
        int countY = (int) (((h - 1) / tileH) + 1);
        float fillerX = w - (countX - 1) * tileW;
        float fillerY = h - (countY - 1) * tileH;

        Matrix4f matrix = this.context.getMatrices().peek().getPositionMatrix();
        BufferBuilder builder = Tessellator.getInstance().getBuffer();

        RenderSystem.setShader(GameRenderer::getPositionTexColorProgram);
        RenderSystem.setShaderTexture(0, texture.id);

        builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_TEXTURE_COLOR);

        for (int i = 0, c = countX * countY; i < c; i ++)
        {
            float ix = i % countX;
            float iy = i / countX;
            float xx = x + ix * tileW;
            float yy = y + iy * tileH;
            float xw = ix == countX - 1 ? fillerX : tileW;
            float yh = iy == countY - 1 ? fillerY : tileH;

            this.fillTexturedBox(builder, matrix, color, xx, yy, xw, yh, u, v, u + xw, v + yh, tw, th);
        }

        BufferRenderer.drawWithGlobalProgram(builder.end());
    }

    /* Text with default font */

    public void text(String label, float x, float y, int color)
    {
        this.text(label, x, y, color, true);
    }

    public void text(String label, float x, float y)
    {
        this.text(label, x, y, Colors.WHITE, true);
    }

    public void textShadow(String label, float x, float y)
    {
        this.text(label, x, y, Colors.WHITE, true);
    }

    public void textShadow(String label, float x, float y, int color)
    {
        this.text(label, x, y, color, true);
    }

    public void text(String label, float x, float y, int color, boolean shadow)
    {
        color = BBSSettings.themedColor(color);

        if (BBSSettings.isLightTheme())
        {
            shadow = false;
        }

        float scale = this.font.getScale();

        if (Math.abs(scale - 1F) <= 1.0E-4F)
        {
            this.context.drawText(this.font.getRenderer(), label, (int) x, (int) y, color, shadow);
        }
        else
        {
            MatrixStack matrices = this.context.getMatrices();

            matrices.push();
            matrices.translate(x, y, 0F);
            matrices.scale(scale, scale, 1F);
            this.context.drawText(this.font.getRenderer(), label, 0, 0, color, shadow);
            matrices.pop();
        }

        this.context.draw();

        RenderSystem.depthFunc(GL11.GL_ALWAYS);
    }

    /* Text helpers */

    public int wallText(String text, int x, int y, int color, int width)
    {
        return this.wallText(text, x, y, color, width, 12);
    }

    public int wallText(String text, int x, int y, int color, int width, int lineHeight)
    {
        return this.wallText(text, x, y, color, width, lineHeight, 0F, 0F);
    }

    public int wallText(String text, int x, int y, int color, int width, int lineHeight, float ax, float ay)
    {
        List<String> list = this.font.wrap(text, width);
        int h = (lineHeight * (list.size() - 1)) + this.font.getHeight();

        y -= h * ay;

        for (String string : list)
        {
            this.text(string.toString(), (int) (x + (width - this.font.getWidth(string)) * ax), y, color, true);

            y += lineHeight;
        }

        return h;
    }

    public void textCard(String text, float x, float y)
    {
        this.textCard(text, x, y, Colors.WHITE, Colors.A50);
    }

    /**
     * In this context, text card is a text with some background behind it
     */
    public void textCard(String text, float x, float y, int color, int background)
    {
        this.textCard(text, x, y, color, background, 3);
    }

    public void textCard(String text, float x, float y, int color, int background, float offset)
    {
        this.textCard(text, x, y, color, background, offset, true);
    }

    public void textCard(String text, float x, float y, int color, int background, float offset, boolean shadow)
    {
        int a = background >> 24 & 0xff;

        if (a != 0)
        {
            this.box(x - offset, y - offset, x + this.font.getWidth(text) + offset - 1, y + this.font.getHeight() + offset, background);
        }

        this.text(text, x, y, color, shadow);
    }

    public void flush()
    {
        this.context.draw();
    }

    /* ====================================================================
     * Rounded-rectangle primitives (ported from bbs-refreshed-addon).
     *
     * Anti-aliased rounded corners without a custom shader: a 64x64 RGBA
     * alpha mask holds one quarter-circle (white RGB, alpha = sub-pixel
     * coverage). A rounded rect is drawn as a 9-slice in a single
     * POSITION_TEXTURE_COLOR batch; the four corner cells sample the mask
     * quadrant (UV mirrored per corner) and the five edge/center cells
     * sample UV(1,1) so the body is solid.
     *
     * Self-contained and additive: when the radius is below a usable
     * minimum these fall back to the plain {@link #box}, so radius 0
     * reproduces the original square render exactly.
     * ==================================================================== */

    private static final float ROUNDED_RECT_MIN_RADIUS = 0.5F;
    private static final int ROUNDED_RECT_MASK_SIZE = 64;
    private static volatile Texture roundedRectMask;

    private static float clampRoundedRectRadius(float w, float h, float radius)
    {
        return Math.min(radius, Math.min(w * 0.5F, h * 0.5F));
    }

    private Texture getRoundedRectMask()
    {
        Texture cached = roundedRectMask;

        if (cached != null && cached.isValid())
        {
            return cached;
        }

        synchronized (Batcher2D.class)
        {
            cached = roundedRectMask;

            if (cached != null && cached.isValid())
            {
                return cached;
            }

            cached = buildRoundedRectMask(ROUNDED_RECT_MASK_SIZE);
            roundedRectMask = cached;

            return cached;
        }
    }

    private static Texture buildRoundedRectMask(int size)
    {
        Pixels pixels = Pixels.fromSize(size, size);
        ByteBuffer buf = pixels.getBuffer();
        float maxR = size - 1;

        buf.position(0);

        for (int y = 0; y < size; y++)
        {
            for (int x = 0; x < size; x++)
            {
                float dx = maxR - x;
                float dy = maxR - y;
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                float a = Math.max(0F, Math.min(1F, maxR - d + 0.5F));
                int alpha = Math.round(a * 255F);

                buf.put((byte) 255);
                buf.put((byte) 255);
                buf.put((byte) 255);
                buf.put((byte) alpha);
            }
        }

        buf.position(0);

        Texture texture = Texture.textureFromPixels(pixels, GL11.GL_LINEAR);

        texture.bind();
        texture.setWrap(GL12.GL_CLAMP_TO_EDGE);
        texture.unbind();
        texture.setClearable(false);

        return texture;
    }

    private static void emitMaskQuad(BufferBuilder b, Matrix4f m,
        float x0, float y0, float x1, float y1,
        float u00, float v00, float u10, float v10, float u11, float v11, float u01, float v01,
        int color)
    {
        b.vertex(m, x0, y1, 0F).texture(u01, v01).color(color).next();
        b.vertex(m, x1, y1, 0F).texture(u11, v11).color(color).next();
        b.vertex(m, x1, y0, 0F).texture(u10, v10).color(color).next();
        b.vertex(m, x0, y1, 0F).texture(u01, v01).color(color).next();
        b.vertex(m, x1, y0, 0F).texture(u10, v10).color(color).next();
        b.vertex(m, x0, y0, 0F).texture(u00, v00).color(color).next();
    }

    private static void emitRoundedSliceMask(BufferBuilder b, Matrix4f m,
        float x, float y, float w, float h, float r, int color)
    {
        float x0 = x;
        float y0 = y;
        float x1 = x + w;
        float y1 = y + h;
        float xa = x0 + r;
        float xb = x1 - r;
        float ya = y0 + r;
        float yb = y1 - r;
        boolean hasMidW = xb > xa;
        boolean hasMidH = yb > ya;

        emitMaskQuad(b, m, x0, y0, xa, ya, 0F, 0F, 1F, 0F, 1F, 1F, 0F, 1F, color); /* TL */
        emitMaskQuad(b, m, xb, y0, x1, ya, 1F, 0F, 0F, 0F, 0F, 1F, 1F, 1F, color); /* TR */
        emitMaskQuad(b, m, xb, yb, x1, y1, 1F, 1F, 0F, 1F, 0F, 0F, 1F, 0F, color); /* BR */
        emitMaskQuad(b, m, x0, yb, xa, y1, 0F, 1F, 1F, 1F, 1F, 0F, 0F, 0F, color); /* BL */

        if (hasMidW)
        {
            emitMaskQuad(b, m, xa, y0, xb, ya, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, color);
            emitMaskQuad(b, m, xa, yb, xb, y1, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, color);
        }
        if (hasMidH)
        {
            emitMaskQuad(b, m, x0, ya, xa, yb, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, color);
            emitMaskQuad(b, m, xb, ya, x1, yb, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, color);
        }
        if (hasMidW && hasMidH)
        {
            emitMaskQuad(b, m, xa, ya, xb, yb, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, color);
        }
    }

    private static void emitRoundedSliceMaskSides(BufferBuilder b, Matrix4f m,
        float x, float y, float w, float h, float r, int color,
        boolean roundLeft, boolean roundRight)
    {
        float x0 = x;
        float y0 = y;
        float x1 = x + w;
        float y1 = y + h;
        float xa = roundLeft  ? x0 + r : x0;
        float xb = roundRight ? x1 - r : x1;
        float ya = y0 + r;
        float yb = y1 - r;
        boolean hasMidW = xb > xa;
        boolean hasMidH = yb > ya;

        if (roundLeft)
        {
            emitMaskQuad(b, m, x0, y0, xa, ya, 0F, 0F, 1F, 0F, 1F, 1F, 0F, 1F, color);
            emitMaskQuad(b, m, x0, yb, xa, y1, 0F, 1F, 1F, 1F, 1F, 0F, 0F, 0F, color);
        }
        if (roundRight)
        {
            emitMaskQuad(b, m, xb, y0, x1, ya, 1F, 0F, 0F, 0F, 0F, 1F, 1F, 1F, color);
            emitMaskQuad(b, m, xb, yb, x1, y1, 1F, 1F, 0F, 1F, 0F, 0F, 1F, 0F, color);
        }

        if (hasMidW)
        {
            emitMaskQuad(b, m, xa, y0, xb, ya, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, color);
            emitMaskQuad(b, m, xa, yb, xb, y1, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, color);
        }
        if (hasMidH)
        {
            if (roundLeft)
            {
                emitMaskQuad(b, m, x0, ya, xa, yb, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, color);
            }
            if (roundRight)
            {
                emitMaskQuad(b, m, xb, ya, x1, yb, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, color);
            }
        }
        if (hasMidW && hasMidH)
        {
            emitMaskQuad(b, m, xa, ya, xb, yb, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, color);
        }
    }

    /** Filled rounded rectangle (single flat color). Falls back to a plain box below a usable radius. */
    public void roundedBox(float x, float y, float w, float h, float radius, int color)
    {
        if (w <= 0F || h <= 0F)
        {
            return;
        }

        float r = clampRoundedRectRadius(w, h, radius);

        if (r < ROUNDED_RECT_MIN_RADIUS)
        {
            this.box(x, y, x + w, y + h, color);

            return;
        }

        Texture mask = this.getRoundedRectMask();
        Matrix4f matrix4f = this.context.getMatrices().peek().getPositionMatrix();
        BufferBuilder builder = Tessellator.getInstance().getBuffer();

        RenderSystem.enableBlend();
        RenderSystem.setShaderTexture(0, mask.id);
        RenderSystem.setShader(GameRenderer::getPositionTexColorProgram);
        builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_TEXTURE_COLOR);

        emitRoundedSliceMask(builder, matrix4f, x, y, w, h, r, color);

        BufferRenderer.drawWithGlobalProgram(builder.end());

        this.context.draw();
    }

    /** Like {@link #roundedBox} but only the left and/or right side is rounded - a half-pill cap. */
    public void roundedBoxSides(float x, float y, float w, float h, float radius, int color, boolean roundLeft, boolean roundRight)
    {
        if (w <= 0F || h <= 0F)
        {
            return;
        }

        if (!roundLeft && !roundRight)
        {
            this.box(x, y, x + w, y + h, color);

            return;
        }

        float r = clampRoundedRectRadius(w, h, radius);

        if (r < ROUNDED_RECT_MIN_RADIUS)
        {
            this.box(x, y, x + w, y + h, color);

            return;
        }

        Texture mask = this.getRoundedRectMask();
        Matrix4f matrix4f = this.context.getMatrices().peek().getPositionMatrix();
        BufferBuilder builder = Tessellator.getInstance().getBuffer();

        RenderSystem.enableBlend();
        RenderSystem.setShaderTexture(0, mask.id);
        RenderSystem.setShader(GameRenderer::getPositionTexColorProgram);
        builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_TEXTURE_COLOR);

        emitRoundedSliceMaskSides(builder, matrix4f, x, y, w, h, r, color, roundLeft, roundRight);

        BufferRenderer.drawWithGlobalProgram(builder.end());

        this.context.draw();
    }
}
