package mchorse.bbs_mod.ui.framework.background;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.graphics.Framebuffer;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureFormat;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;

/**
 * Low-cost full-screen backdrop blur for BBS UI panels.
 *
 * <p>The expensive work is done at quarter resolution and captured immediately
 * before each glass panel renders, so stacked panels blur the panels behind
 * them instead of reusing a stale dashboard-only backdrop.</p>
 */
public class UIBackdropBlur
{
    private static final int DOWNSCALE = 4;
    private static final int BLUR_PASSES = 2;
    private static Framebuffer blur;
    private static Framebuffer scratch;

    private static int sourceWidth;
    private static int sourceHeight;
    private static int blurWidth;
    private static int blurHeight;

    public static boolean renderPanel(UIContext context, float x, float y, float w, float h, float radius)
    {
        if (context == null || w <= 0F || h <= 0F)
        {
            return false;
        }

        if (UIOrbBackground.isFlat())
        {
            context.batcher.flatBox(x, y, x + w, y + h, UIOrbBackground.getFlatMenuColor());

            return true;
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        net.minecraft.client.gl.Framebuffer source = mc.getFramebuffer();

        if (source == null || source.textureWidth <= 0 || source.textureHeight <= 0)
        {
            return false;
        }

        if (!ensureFramebuffers(source.textureWidth, source.textureHeight))
        {
            return false;
        }

        refresh(context, source);
        drawPanel(context, x, y, w, h, radius);

        return true;
    }

    private static boolean ensureFramebuffers(int width, int height)
    {
        ShaderProgram blurProgram = BBSShaders.getBackdropBlurProgram();
        ShaderProgram panelProgram = BBSShaders.getBackdropPanelProgram();

        if (blurProgram == null || panelProgram == null)
        {
            return false;
        }

        int nextBlurWidth = Math.max(1, width / DOWNSCALE);
        int nextBlurHeight = Math.max(1, height / DOWNSCALE);

        if (blur == null)
        {
            blur = createFramebuffer(nextBlurWidth, nextBlurHeight);
            scratch = createFramebuffer(nextBlurWidth, nextBlurHeight);
        }
        else if (sourceWidth != width || sourceHeight != height || blurWidth != nextBlurWidth || blurHeight != nextBlurHeight)
        {
            blur.resize(nextBlurWidth, nextBlurHeight);
            scratch.resize(nextBlurWidth, nextBlurHeight);
        }

        sourceWidth = width;
        sourceHeight = height;
        blurWidth = nextBlurWidth;
        blurHeight = nextBlurHeight;

        return blur != null && scratch != null;
    }

    private static Framebuffer createFramebuffer(int width, int height)
    {
        Framebuffer framebuffer = new Framebuffer();
        Texture texture = new Texture();

        texture.setFormat(TextureFormat.RGBA_U8);
        texture.setFilter(GL11.GL_LINEAR);
        texture.setWrap(GL13.GL_CLAMP_TO_EDGE);
        texture.setSize(width, height);

        framebuffer.deleteTextures().attach(texture, GL30.GL_COLOR_ATTACHMENT0);
        framebuffer.attachments(1);
        framebuffer.unbind();

        return framebuffer;
    }

    private static void refresh(UIContext context, net.minecraft.client.gl.Framebuffer source)
    {
        int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int previousDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int[] previousViewport = new int[4];
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);

        GL11.glGetIntegerv(GL11.GL_VIEWPORT, previousViewport);

        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, source.fbo);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, blur.id);
        GL30.glBlitFramebuffer(0, 0, sourceWidth, sourceHeight, 0, 0, blurWidth, blurHeight, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);

        for (int i = 0; i < BLUR_PASSES; i++)
        {
            blurPass(context, blur.getMainTexture(), scratch, 1F, 0F);
            blurPass(context, scratch.getMainTexture(), blur, 0F, 1F);
        }

        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previousDraw);
        GL11.glViewport(previousViewport[0], previousViewport[1], previousViewport[2], previousViewport[3]);

        if (blend)
        {
            RenderSystem.enableBlend();
        }
        else
        {
            RenderSystem.disableBlend();
        }
    }

    private static void blurPass(UIContext context, Texture input, Framebuffer target, float directionX, float directionY)
    {
        ShaderProgram program = BBSShaders.getBackdropBlurProgram();

        if (program == null)
        {
            return;
        }

        target.applyClear();

        GlUniform textureSize = program.getUniform("TextureSize");
        GlUniform direction = program.getUniform("Direction");

        if (textureSize != null) textureSize.set((float) input.width, (float) input.height);
        if (direction != null) direction.set(directionX, directionY);

        RenderSystem.disableBlend();
        RenderSystem.setShaderTexture(0, input.id);
        RenderSystem.setShader(() -> program);

        drawTexturedQuad(context, 0F, 0F, context.menu.width, context.menu.height, 0F, 1F, 1F, 0F, Colors.WHITE);
    }

    private static void drawPanel(UIContext context, float x, float y, float w, float h, float radius)
    {
        ShaderProgram program = BBSShaders.getBackdropPanelProgram();

        if (program == null)
        {
            return;
        }

        float halfW = w * 0.5F;
        float halfH = h * 0.5F;
        GlUniform panelCenter = program.getUniform("PanelCenter");
        GlUniform halfSize = program.getUniform("HalfSize");
        GlUniform radiusUniform = program.getUniform("Radius");

        if (panelCenter != null) panelCenter.set(x + halfW, y + halfH);
        if (halfSize != null) halfSize.set(halfW, halfH);
        if (radiusUniform != null) radiusUniform.set(radius);

        float u1 = x / Math.max(1F, context.menu.width);
        float u2 = (x + w) / Math.max(1F, context.menu.width);
        float v1 = 1F - y / Math.max(1F, context.menu.height);
        float v2 = 1F - (y + h) / Math.max(1F, context.menu.height);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderTexture(0, blur.getMainTexture().id);
        RenderSystem.setShader(() -> program);

        drawTexturedQuad(context, x, y, w, h, u1, v1, u2, v2, Colors.WHITE);
    }

    private static void drawTexturedQuad(UIContext context, float x, float y, float w, float h, float u1, float v1, float u2, float v2, int color)
    {
        MatrixStack matrices = context.batcher.getContext().getMatrices();

        matrices.push();
        matrices.loadIdentity();

        Matrix4f matrix = matrices.peek().getPositionMatrix();
        BufferBuilder builder = Tessellator.getInstance().getBuffer();

        builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_TEXTURE_COLOR);
        builder.vertex(matrix, x, y + h, 0F).texture(u1, v2).color(color).next();
        builder.vertex(matrix, x + w, y + h, 0F).texture(u2, v2).color(color).next();
        builder.vertex(matrix, x + w, y, 0F).texture(u2, v1).color(color).next();
        builder.vertex(matrix, x, y + h, 0F).texture(u1, v2).color(color).next();
        builder.vertex(matrix, x + w, y, 0F).texture(u2, v1).color(color).next();
        builder.vertex(matrix, x, y, 0F).texture(u1, v1).color(color).next();

        BufferRenderer.drawWithGlobalProgram(builder.end());

        matrices.pop();
        context.batcher.getContext().draw();
    }
}
