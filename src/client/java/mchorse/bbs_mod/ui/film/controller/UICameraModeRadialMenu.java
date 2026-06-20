package mchorse.bbs_mod.ui.film.controller;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.context.UIContextMenu;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

public class UICameraModeRadialMenu extends UIContextMenu
{
    private static final int MODE_COUNT = 7;
    private static final float INNER_RADIUS = 52F;
    private static final float OUTER_RADIUS = 168F;
    private static final float ICON_RADIUS = 103F;
    private static final float LABEL_RADIUS = 134F;
    private static final float SLICE_GAP = 0.022F;
    private static final float ANIMATION_SECONDS = 0.3F;
    private static final float SEPARATOR_WIDTH = 2.5F;

    private static final IKey[] LABELS = new IKey[] {
        UIKeys.FILM_REPLAY_ORBIT_CAMERA,
        UIKeys.FILM_REPLAY_ORBIT_FREE,
        UIKeys.FILM_REPLAY_ORBIT_ORBIT,
        UIKeys.FILM_REPLAY_ORBIT_FIRST_PERSON,
        UIKeys.FILM_REPLAY_ORBIT_THIRD_PERSON_BACK,
        UIKeys.FILM_REPLAY_ORBIT_THIRD_PERSON_FRONT,
        UIKeys.FILM_REPLAY_ORBIT_HANDS_ON_FIRST_PERSON
    };

    private final UIFilmController controller;
    private final float[] animations = new float[MODE_COUNT];

    private int centerX;
    private int centerY;
    private long lastFrame;

    public UICameraModeRadialMenu(UIFilmController controller)
    {
        this.controller = controller;
    }

    @Override
    public boolean isEmpty()
    {
        return false;
    }

    @Override
    public void setMouse(UIContext context)
    {
        this.centerX = context.mouseX;
        this.centerY = context.mouseY;
        this.lastFrame = System.nanoTime();

        int mode = this.controller.getPovMode();

        if (mode >= 0 && mode < this.animations.length)
        {
            this.animations[mode] = 0.75F;
        }

        this.set(0, 0, context.menu.width, context.menu.height);
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        int mode = this.getModeAt(context.mouseX, context.mouseY);
        float distance = this.getDistance(context.mouseX, context.mouseY);

        if (context.mouseButton == GLFW.GLFW_MOUSE_BUTTON_LEFT && mode >= 0)
        {
            this.controller.setPov(mode);
            UIUtils.playClick();
            this.removeFromParent();

            return true;
        }

        if (distance > OUTER_RADIUS + 16F || context.mouseButton != GLFW.GLFW_MOUSE_BUTTON_LEFT)
        {
            this.removeFromParent();

            return true;
        }

        return true;
    }

    @Override
    public void render(UIContext context)
    {
        int hovered = this.getModeAt(context.mouseX, context.mouseY);
        int selected = this.controller.getPovMode();

        this.updateAnimations(hovered, selected);
        this.renderBackdrop(context);
        this.renderPieBase(context);

        for (int i = 0; i < MODE_COUNT; i++)
        {
            this.renderSlice(context, i, hovered == i, selected == i);
        }

        this.renderSeparators(context);
        this.renderCenter(context, hovered, selected);
    }

    private void updateAnimations(int hovered, int selected)
    {
        long now = System.nanoTime();
        float delta = Math.min((now - this.lastFrame) / 1_000_000_000F, 0.05F);
        float amount = Math.min(delta / ANIMATION_SECONDS, 1F);

        this.lastFrame = now;

        for (int i = 0; i < this.animations.length; i++)
        {
            float target = hovered == i ? 1F : selected == i ? 0.75F : 0F;

            this.animations[i] += (target - this.animations[i]) * this.easeOut(amount);
        }
    }

    private void renderBackdrop(UIContext context)
    {
        Batcher2D batcher = context.batcher;
        int accent = BBSSettings.primaryColor(Colors.A100);

        batcher.radialGradient(this.centerX, this.centerY, OUTER_RADIUS + 62F, Colors.setA(Colors.A100, 0.36F), Colors.setA(Colors.A100, 0F), 64);
        batcher.radialGradient(this.centerX, this.centerY, OUTER_RADIUS + 16F, Colors.setA(accent, 0.18F), Colors.setA(accent, 0F), 64);
    }

    private void renderPieBase(UIContext context)
    {
        Batcher2D batcher = context.batcher;

        batcher.circle(this.centerX, this.centerY, OUTER_RADIUS + 8F, Colors.setA(Colors.A100, 0.5F));
        batcher.circle(this.centerX, this.centerY, OUTER_RADIUS + 1F, Colors.setA(0xff06080d, 0.78F));

        for (int i = 0; i < MODE_COUNT; i++)
        {
            float start = this.getStartAngle(i) + SLICE_GAP;
            float end = this.getStartAngle(i + 1) - SLICE_GAP;
            int baseColor = i % 2 == 0 ? 0xff111620 : 0xff0c1018;

            this.drawRingSlice(context, start, end, INNER_RADIUS + 3F, OUTER_RADIUS, 0F, 0F, Colors.setA(baseColor, 0.9F));
        }

        this.drawFullRing(context, OUTER_RADIUS, OUTER_RADIUS + 2.5F, Colors.setA(Colors.WHITE, 0.16F));
        this.drawFullRing(context, INNER_RADIUS - 2F, INNER_RADIUS + 2F, Colors.setA(Colors.A100, 0.78F));
    }

    private void renderSlice(UIContext context, int mode, boolean hovered, boolean selected)
    {
        float progress = this.easeOut(this.animations[mode]);
        float lift = 8F * progress;
        float start = this.getStartAngle(mode) + SLICE_GAP;
        float end = this.getStartAngle(mode + 1) - SLICE_GAP;
        float middle = (start + end) * 0.5F;
        float dx = (float) Math.cos(middle);
        float dy = (float) Math.sin(middle);
        float inner = INNER_RADIUS + 2F;
        float outer = OUTER_RADIUS + lift;
        int accent = BBSSettings.primaryColor(Colors.A100);
        int color = Colors.setA(0xff171d29, 0.38F);
        int iconColor = Colors.setA(Colors.WHITE, 0.82F);

        if (selected)
        {
            color = Colors.setA(accent, 0.72F + 0.18F * progress);
            iconColor = Colors.WHITE;
        }

        if (hovered)
        {
            color = Colors.setA(Colors.mulRGB(accent, 1.24F), 0.92F);
            iconColor = Colors.WHITE;
        }

        this.drawRingSlice(context, start, end, inner, outer, dx * lift, dy * lift, color);

        if (hovered || selected)
        {
            this.drawRingSlice(context, start, end, outer + 1F, outer + 3F, dx * lift, dy * lift, Colors.setA(Colors.WHITE, hovered ? 0.56F : 0.26F));
        }

        this.renderSliceLabel(context, mode, middle, lift, progress, iconColor);
    }

    private void renderSliceLabel(UIContext context, int mode, float angle, float lift, float progress, int color)
    {
        float dx = (float) Math.cos(angle);
        float dy = (float) Math.sin(angle);
        float iconSize = 18F + 4F * progress;
        float iconX = this.centerX + dx * (ICON_RADIUS + lift) - iconSize / 2F;
        float iconY = this.centerY + dy * (ICON_RADIUS + lift) - iconSize / 2F - 4F;
        Icon icon = this.controller.getOrbitModeIcon(mode);
        FontRenderer font = context.batcher.getFont();
        String label = font.limitToWidth(LABELS[mode].get(), 104);
        int labelWidth = font.getWidth(label);
        float labelX = this.centerX + dx * (LABEL_RADIUS + lift) - labelWidth / 2F;
        float labelY = this.centerY + dy * (LABEL_RADIUS + lift) + 6F;

        context.batcher.textCard(label, labelX, labelY, Colors.WHITE, Colors.setA(Colors.A100, 0.35F), 3F);
        context.batcher.iconScaled(icon, color, iconX, iconY, iconSize, iconSize);
    }

    private void renderCenter(UIContext context, int hovered, int selected)
    {
        int accent = BBSSettings.primaryColor(Colors.A100);
        String label = hovered >= 0 ? LABELS[hovered].get() : LABELS[selected].get();
        FontRenderer font = context.batcher.getFont();
        String shortLabel = font.limitToWidth(label, 88);
        int width = font.getWidth(shortLabel);

        context.batcher.circle(this.centerX, this.centerY, INNER_RADIUS - 5F, Colors.setA(Colors.A100, 0.72F));
        context.batcher.circle(this.centerX, this.centerY, INNER_RADIUS - 16F, Colors.setA(accent, 0.22F));
        context.batcher.circle(this.centerX, this.centerY, 4F, Colors.setA(accent, 0.9F));
        context.batcher.textShadow(shortLabel, this.centerX - width / 2F, this.centerY + 14F, Colors.WHITE);
    }

    private void renderSeparators(UIContext context)
    {
        for (int i = 0; i < MODE_COUNT; i++)
        {
            float angle = this.getStartAngle(i);

            this.drawSeparator(context, angle, INNER_RADIUS + 4F, OUTER_RADIUS + 1F, Colors.setA(Colors.A100, 0.72F));
            this.drawSeparator(context, angle + 0.004F, INNER_RADIUS + 7F, OUTER_RADIUS - 4F, Colors.setA(Colors.WHITE, 0.08F));
        }
    }

    private void drawFullRing(UIContext context, float inner, float outer, int color)
    {
        for (int i = 0; i < MODE_COUNT; i++)
        {
            this.drawRingSlice(context, this.getStartAngle(i), this.getStartAngle(i + 1), inner, outer, 0F, 0F, color);
        }
    }

    private void drawRingSlice(UIContext context, float start, float end, float inner, float outer, float offsetX, float offsetY, int color)
    {
        Matrix4f matrix = context.batcher.getContext().getMatrices().peek().getPositionMatrix();
        BufferBuilder builder = Tessellator.getInstance().getBuffer();
        int segments = 14;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);

        builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);

        for (int i = 0; i < segments; i++)
        {
            float a1 = start + (end - start) * (i / (float) segments);
            float a2 = start + (end - start) * ((i + 1) / (float) segments);
            float ix1 = this.centerX + offsetX + (float) Math.cos(a1) * inner;
            float iy1 = this.centerY + offsetY + (float) Math.sin(a1) * inner;
            float ox1 = this.centerX + offsetX + (float) Math.cos(a1) * outer;
            float oy1 = this.centerY + offsetY + (float) Math.sin(a1) * outer;
            float ix2 = this.centerX + offsetX + (float) Math.cos(a2) * inner;
            float iy2 = this.centerY + offsetY + (float) Math.sin(a2) * inner;
            float ox2 = this.centerX + offsetX + (float) Math.cos(a2) * outer;
            float oy2 = this.centerY + offsetY + (float) Math.sin(a2) * outer;

            this.vertex(builder, matrix, ix1, iy1, color);
            this.vertex(builder, matrix, ox1, oy1, color);
            this.vertex(builder, matrix, ox2, oy2, color);
            this.vertex(builder, matrix, ix1, iy1, color);
            this.vertex(builder, matrix, ox2, oy2, color);
            this.vertex(builder, matrix, ix2, iy2, color);
        }

        BufferRenderer.drawWithGlobalProgram(builder.end());
        context.batcher.flush();
    }

    private void drawSeparator(UIContext context, float angle, float inner, float outer, int color)
    {
        Matrix4f matrix = context.batcher.getContext().getMatrices().peek().getPositionMatrix();
        BufferBuilder builder = Tessellator.getInstance().getBuffer();
        float dx = (float) Math.cos(angle);
        float dy = (float) Math.sin(angle);
        float px = -dy * SEPARATOR_WIDTH * 0.5F;
        float py = dx * SEPARATOR_WIDTH * 0.5F;
        float ix = this.centerX + dx * inner;
        float iy = this.centerY + dy * inner;
        float ox = this.centerX + dx * outer;
        float oy = this.centerY + dy * outer;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);

        builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
        this.vertex(builder, matrix, ix - px, iy - py, color);
        this.vertex(builder, matrix, ox - px, oy - py, color);
        this.vertex(builder, matrix, ox + px, oy + py, color);
        this.vertex(builder, matrix, ix - px, iy - py, color);
        this.vertex(builder, matrix, ox + px, oy + py, color);
        this.vertex(builder, matrix, ix + px, iy + py, color);
        BufferRenderer.drawWithGlobalProgram(builder.end());

        context.batcher.flush();
    }

    private void vertex(BufferBuilder builder, Matrix4f matrix, float x, float y, int color)
    {
        builder.vertex(matrix, x, y, 0F).color(color).next();
    }

    private int getModeAt(int mouseX, int mouseY)
    {
        float distance = this.getDistance(mouseX, mouseY);

        if (distance < INNER_RADIUS || distance > OUTER_RADIUS + 12F)
        {
            return -1;
        }

        double angle = Math.atan2(mouseY - this.centerY, mouseX - this.centerX) + Math.PI / 2D;

        while (angle < 0D)
        {
            angle += Math.PI * 2D;
        }

        angle %= Math.PI * 2D;

        return Math.min((int) (angle / (Math.PI * 2D / MODE_COUNT)), MODE_COUNT - 1);
    }

    private float getStartAngle(int mode)
    {
        return (float) (-Math.PI / 2D + mode * (Math.PI * 2D / MODE_COUNT));
    }

    private float getDistance(int mouseX, int mouseY)
    {
        float dx = mouseX - this.centerX;
        float dy = mouseY - this.centerY;

        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    private float easeOut(float value)
    {
        value = Math.max(0F, Math.min(value, 1F));

        return 1F - (1F - value) * (1F - value);
    }
}
