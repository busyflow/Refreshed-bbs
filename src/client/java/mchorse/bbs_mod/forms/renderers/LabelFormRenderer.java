package mchorse.bbs_mod.forms.renderers;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.forms.CustomVertexConsumerProvider;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.LabelForm;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.joml.Vectors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

public class LabelFormRenderer extends FormRenderer<LabelForm>
{
    /**
     * Tracked across the render to apply nametag-style fade when the
     * associated entity is sneaking, mirroring the CML/ElGatoPro300 behaviour.
     */
    private float nametagAlpha = 1F;

    /**
     * Translucent label backgrounds captured during world entity rendering
     * and flushed in WorldRenderEvents.AFTER_ENTITIES so they alpha-blend
     * over actors/replays that get drawn later in the frame. Without this
     * deferral, the background quad either lets later actors overlay it
     * (depth write off) or clips them to its bounding box (depth write on)
     * — neither matches the tinted-glass behaviour the user wants.
     */
    private static final List<DeferredBackground> DEFERRED_BACKGROUNDS = new ArrayList<>();

    private record DeferredBackground(
        Matrix4f matrix,
        float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4,
        float r, float g, float b, float a
    ) {}

    /**
     * Drain any backgrounds captured this frame and draw them on top of the
     * world contents. Call from WorldRenderEvents.AFTER_ENTITIES so every
     * actor/replay/model block has already been written to the framebuffer.
     */
    public static void flushDeferredBackgrounds()
    {
        if (DEFERRED_BACKGROUNDS.isEmpty())
        {
            return;
        }

        BufferBuilder builder = Tessellator.getInstance().getBuffer();

        builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR_TEXTURE);

        for (DeferredBackground bg : DEFERRED_BACKGROUNDS)
        {
            Matrix4f m = bg.matrix;

            builder.vertex(m, bg.x1, bg.y1, 0F).color(bg.r, bg.g, bg.b, bg.a).texture(0F, 0F).next();
            builder.vertex(m, bg.x2, bg.y2, 0F).color(bg.r, bg.g, bg.b, bg.a).texture(0F, 0F).next();
            builder.vertex(m, bg.x3, bg.y3, 0F).color(bg.r, bg.g, bg.b, bg.a).texture(0F, 0F).next();
            builder.vertex(m, bg.x1, bg.y1, 0F).color(bg.r, bg.g, bg.b, bg.a).texture(0F, 0F).next();
            builder.vertex(m, bg.x3, bg.y3, 0F).color(bg.r, bg.g, bg.b, bg.a).texture(0F, 0F).next();
            builder.vertex(m, bg.x4, bg.y4, 0F).color(bg.r, bg.g, bg.b, bg.a).texture(0F, 0F).next();
        }

        DEFERRED_BACKGROUNDS.clear();

        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        BufferRenderer.drawWithGlobalProgram(builder.end());
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
    }

    public static void fillQuad(BufferBuilder builder, MatrixStack stack, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3, float x4, float y4, float z4, float r, float g, float b, float a)
    {
        Matrix4f matrix4f = stack.peek().getPositionMatrix();

        /* 1 - BR, 2 - BL, 3 - TL, 4 - TR */
        builder.vertex(matrix4f, x1, y1, z1).color(r, g, b, a).texture(0F, 0F).next();
        builder.vertex(matrix4f, x2, y2, z2).color(r, g, b, a).texture(0F, 0F).next();
        builder.vertex(matrix4f, x3, y3, z3).color(r, g, b, a).texture(0F, 0F).next();
        builder.vertex(matrix4f, x1, y1, z1).color(r, g, b, a).texture(0F, 0F).next();
        builder.vertex(matrix4f, x3, y3, z3).color(r, g, b, a).texture(0F, 0F).next();
        builder.vertex(matrix4f, x4, y4, z4).color(r, g, b, a).texture(0F, 0F).next();
    }

    public LabelFormRenderer(LabelForm form)
    {
        super(form);
    }

    @Override
    public void renderInUI(UIContext context, int x1, int y1, int x2, int y2)
    {
        int color = this.form.color.get().getARGBColor();
        String text = StringUtils.processColoredText(this.form.text.get());
        List<String> wrap = context.batcher.getFont().wrap(text, x2 - x1 - 4);

        int th = context.batcher.getFont().getHeight();
        int lineHeight = th + 4;
        int h = th + (wrap.size() - 1) * lineHeight;
        int y = (y2 + y1) / 2 - h / 2;

        for (String s : wrap)
        {
            context.batcher.textShadow(s, x1 + 2, y, color);

            y += lineHeight;
        }
    }

    @Override
    public void render3D(FormRenderingContext context)
    {
        context.stack.push();

        if (this.form.billboard.get())
        {
            Matrix4f modelMatrix = context.stack.peek().getPositionMatrix();
            Vector3f scale = Vectors.TEMP_3F;

            modelMatrix.getScale(scale);

            modelMatrix.m00(1).m01(0).m02(0);
            modelMatrix.m10(0).m11(1).m12(0);
            modelMatrix.m20(0).m21(0).m22(1);

            modelMatrix.scale(scale);

            context.stack.peek().getNormalMatrix().identity();
        }

        TextRenderer renderer = MinecraftClient.getInstance().textRenderer;
        CustomVertexConsumerProvider consumers = FormUtilsClient.getProvider();
        float fontSize = this.form.fontSize.get();
        float scale = (1F / 16F) * (fontSize <= 0 ? 1F : fontSize);
        int light = context.light;

        this.nametagAlpha = 1F;

        if (this.form.nametag.get() && context.entity != null && context.entity.isSneaking())
        {
            context.stack.translate(0F, -0.5F, 0F);
            this.nametagAlpha = 0.125F;
        }

        MatrixStackUtils.scaleStack(context.stack, scale, -scale, scale);

        RenderSystem.disableCull();

        /* Glass-like layering: render with the normal GL_LEQUAL depth test and
         * with depth WRITE on (see renderShadow / renderString /
         * renderLimitedString). That way the label is correctly occluded by
         * forms in front of it AND, once drawn, writes its own depth so any
         * actor/replay drawn afterwards that sits behind the label fails the
         * depth test at the label's pixels — exactly like a Minecraft glass
         * block. The translucent background still alpha-blends with whatever
         * was already in the framebuffer, so things behind that were drawn
         * before remain visible through it, like tinted glass. */
        if (context.isPicking())
        {
            CustomVertexConsumerProvider.hijackVertexFormat((layer) ->
            {
                this.setupTarget(context, BBSShaders.getPickerModelsProgram());
                RenderSystem.setShader(BBSShaders::getPickerModelsProgram);
            });

            light = 0;
        }

        if (this.form.max.get() <= 10)
        {
            this.renderString(context, consumers, renderer, light);
        }
        else
        {
            this.renderLimitedString(context, consumers, renderer, light);
        }

        CustomVertexConsumerProvider.clearRunnables();

        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();

        context.stack.pop();
    }

    /**
     * Apply Minecraft text format codes for bold/italic/underline/strikethrough
     * so a custom-font-free build still respects the new style toggles.
     */
    private String applyStyles(String content)
    {
        StringBuilder prefix = new StringBuilder();

        if (this.form.fontWeight.get() >= 700) prefix.append("§l");
        if (this.form.fontStyle.get() >= 1) prefix.append("§o");
        if (this.form.underline.get()) prefix.append("§n");
        if (this.form.strikethrough.get()) prefix.append("§m");

        return prefix.toString() + content;
    }

    private void drawSimpleText(FormRenderingContext context, CustomVertexConsumerProvider consumers, TextRenderer renderer, String content, float x, float y, int light, int color)
    {
        renderer.draw(
            content,
            x,
            y,
            color, false,
            context.stack.peek().getPositionMatrix(),
            consumers,
            TextRenderer.TextLayerType.NORMAL,
            0,
            light
        );
    }

    private void renderTextShadow(FormRenderingContext context, CustomVertexConsumerProvider consumers, TextRenderer renderer, String content, float x, float y, int light, Color shadowColor)
    {
        if (shadowColor.a <= 0)
        {
            return;
        }

        context.stack.push();
        context.stack.translate(0F, 0F, -0.05F);

        float sx = this.form.shadowX.get();
        float sy = this.form.shadowY.get();
        float blur = this.form.shadowBlur.get();

        if (blur > 0)
        {
            int originalColor = shadowColor.getARGBColor();
            int alpha = (originalColor >> 24) & 0xFF;
            int rgb = originalColor & 0x00FFFFFF;
            int blurAlpha = Math.max(1, alpha / 4);
            int blurColor = (blurAlpha << 24) | rgb;

            this.drawSimpleText(context, consumers, renderer, content, x + sx - blur, y + sy, light, blurColor);
            this.drawSimpleText(context, consumers, renderer, content, x + sx + blur, y + sy, light, blurColor);
            this.drawSimpleText(context, consumers, renderer, content, x + sx, y + sy - blur, light, blurColor);
            this.drawSimpleText(context, consumers, renderer, content, x + sx, y + sy + blur, light, blurColor);
        }
        else
        {
            this.drawSimpleText(context, consumers, renderer, content, x + sx, y + sy, light, shadowColor.getARGBColor());
        }

        context.stack.pop();
    }

    private void renderOutline(FormRenderingContext context, CustomVertexConsumerProvider consumers, TextRenderer renderer, String content, float x, float y, int light, Color color, float opacity)
    {
        if (!this.form.outline.get())
        {
            return;
        }

        Color outlineColor = this.form.outlineColor.get().copy();
        outlineColor.a *= opacity;

        if (outlineColor.a <= 0)
        {
            return;
        }

        int oc = outlineColor.getARGBColor();
        float ow = this.form.outlineWidth.get();

        context.stack.push();
        context.stack.translate(0F, 0F, -0.025F);

        this.drawSimpleText(context, consumers, renderer, content, x - ow, y, light, oc);
        this.drawSimpleText(context, consumers, renderer, content, x + ow, y, light, oc);
        this.drawSimpleText(context, consumers, renderer, content, x, y - ow, light, oc);
        this.drawSimpleText(context, consumers, renderer, content, x, y + ow, light, oc);

        context.stack.pop();
    }

    private void renderString(FormRenderingContext context, CustomVertexConsumerProvider consumers, TextRenderer renderer, int light)
    {
        String content = this.applyStyles(StringUtils.processColoredText(this.form.text.get()));
        int w = renderer.getWidth(content) - 1;
        int h = renderer.fontHeight - 2;
        int x = (int) (-w * this.form.anchorX.get());
        int y = (int) (-h * this.form.anchorY.get());

        Color shadowColor = this.form.shadowColor.get().copy();
        Color color = this.form.color.get().copy();

        shadowColor.a *= this.nametagAlpha;
        color.a *= this.nametagAlpha;

        float opacity = this.form.opacity.get();
        color.a *= opacity;
        shadowColor.a *= opacity;

        color.mul(context.color);
        shadowColor.mul(context.color);

        /* Tint fix: render the background quad FIRST so the glyphs are drawn
         * on top of it. If the background were drawn after the text, alpha
         * blending would paint the background colour over the glyph pixels
         * and tint the text (red bg + white text would read pink). */
        this.renderShadow(context, x, y, w, h);

        this.renderTextShadow(context, consumers, renderer, content, x, y, light, shadowColor);
        this.renderOutline(context, consumers, renderer, content, x, y, light, color, opacity);
        this.drawSimpleText(context, consumers, renderer, content, x, y, light, color.getARGBColor());

        RenderSystem.enableDepthTest();
        consumers.draw();
    }

    private void renderLimitedString(FormRenderingContext context, CustomVertexConsumerProvider consumers, TextRenderer renderer, int light)
    {
        String content = this.applyStyles(StringUtils.processColoredText(this.form.text.get()));
        List<String> lines = FontRenderer.wrap(renderer, content, this.form.max.get());

        if (lines.size() <= 1)
        {
            this.renderString(context, consumers, renderer, light);
            return;
        }

        for (int i = 0; i < lines.size(); i++)
        {
            lines.set(i, lines.get(i).trim());
        }

        int w = 0;
        int fh = renderer.fontHeight;
        int lineHeight = (int) (fh + this.form.lineHeight.get());

        for (String line : lines)
        {
            w = Math.max(renderer.getWidth(line) - 1, w);
        }

        int totalHeight = (lines.size() - 1) * lineHeight + fh - 2;
        float anchorX = this.form.anchorX.get();
        int x = (int) (-w * anchorX);
        int y = (int) (-totalHeight * this.form.anchorY.get());
        int shadowY = y;

        Color shadowColor = this.form.shadowColor.get().copy();
        Color color = this.form.color.get().copy();

        float opacity = this.form.opacity.get();
        color.a *= opacity;
        shadowColor.a *= opacity;

        color.mul(context.color);
        shadowColor.mul(context.color);
        shadowColor.a *= this.nametagAlpha;
        color.a *= this.nametagAlpha;

        int align = this.form.textAlign.get(); /* 0: Left, 1: Center, 2: Right */
        boolean anchorLines = this.form.anchorLines.get();

        /* See renderString — background must be drawn first so the text is
         * painted on top of it instead of being tinted by it. */
        this.renderShadow(context, x, shadowY, w, totalHeight);

        for (String line : lines)
        {
            int lw = renderer.getWidth(line) - 1;
            int lx = x;

            if (anchorLines)
            {
                lx = (int) (-lw * anchorX);
            }
            else if (align == 1)
            {
                lx = x + (w - lw) / 2;
            }
            else if (align == 2)
            {
                lx = x + (w - lw);
            }

            this.renderTextShadow(context, consumers, renderer, line, lx, y, light, shadowColor);
            this.renderOutline(context, consumers, renderer, line, lx, y, light, color, opacity);
            this.drawSimpleText(context, consumers, renderer, line, lx, y, light, color.getARGBColor());

            y += lineHeight;
        }

        RenderSystem.enableDepthTest();
        consumers.draw();
    }

    private void renderShadow(FormRenderingContext context, int x, int y, int w, int h)
    {
        float offset = this.form.offset.get();
        Color color = this.form.background.get().copy();

        if (this.form.nametag.get())
        {
            /* Name-tag mode: auto-match a vanilla entity name tag instead of
             * using the form's own background/offset. That's a black plate at
             * the client's "Text Background Opacity" (default 0.25) with the
             * tight ~1px padding vanilla draws around the text, and it fades
             * with the label when the actor sneaks (nametagAlpha) — exactly
             * like a real name tag. */
            float bgOpacity = MinecraftClient.getInstance().options.getTextBackgroundOpacity(0.25F);

            color.set(0F, 0F, 0F, bgOpacity * this.nametagAlpha);
            offset = 1F;
        }

        color.mul(context.color);

        if (color.a <= 0)
        {
            return;
        }

        context.stack.push();
        context.stack.translate(0, 0, -0.2F);

        float x1 = x + w + offset, y1 = y - offset;
        float x2 = x - offset,     y2 = y - offset;
        float x3 = x - offset,     y3 = y + h + offset;
        float x4 = x + w + offset, y4 = y + h + offset;

        boolean worldRender = !context.isPicking() && !context.ui && !context.modelRenderer;

        if (worldRender)
        {
            /* Defer the translucent backing until AFTER_ENTITIES so it
             * blends OVER every actor/replay/model block drawn this frame
             * — that's what makes it tint the things behind it instead of
             * being overlapped by them. The opaque glyphs are still drawn
             * inline (with depth write on) so the text itself reads as
             * solid lettering on top of the tinted pane. */
            Matrix4f captured = new Matrix4f(context.stack.peek().getPositionMatrix());

            DEFERRED_BACKGROUNDS.add(new DeferredBackground(
                captured,
                x1, y1, x2, y2, x3, y3, x4, y4,
                color.r, color.g, color.b, color.a
            ));
        }
        else
        {
            /* Picking / UI / model-preview paths: AFTER_ENTITIES never fires
             * here, so draw immediately. Depth write stays off so the
             * translucent backing does not clip what would otherwise be
             * drawn through it. */
            BufferBuilder builder = Tessellator.getInstance().getBuffer();

            builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR_TEXTURE);

            fillQuad(
                builder, context.stack,
                x1, y1, 0,
                x2, y2, 0,
                x3, y3, 0,
                x4, y4, 0,
                color.r, color.g, color.b, color.a
            );

            boolean restoreDepthMask = !context.isPicking();

            if (restoreDepthMask)
            {
                RenderSystem.depthMask(false);
            }

            RenderSystem.enableBlend();
            RenderSystem.enableDepthTest();
            RenderSystem.setShader(GameRenderer::getPositionColorProgram);
            BufferRenderer.drawWithGlobalProgram(builder.end());

            if (restoreDepthMask)
            {
                RenderSystem.depthMask(true);
            }
        }

        context.stack.pop();
    }
}
