package mchorse.bbs_mod.graphics;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.data.Angle;
import mchorse.bbs_mod.utils.Axis;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class Draw
{
    public static void renderBox(MatrixStack stack, double x, double y, double z, double w, double h, double d)
    {
        renderBox(stack, x, y, z, w, h, d, 1, 1, 1);
    }

    public static void renderBox(MatrixStack stack, double x, double y, double z, double w, double h, double d, float r, float g, float b)
    {
        renderBox(stack, x, y, z, w, h, d, r, g, b, 1F);
    }

    public static void renderBox(MatrixStack stack, double x, double y, double z, double w, double h, double d, float r, float g, float b, float a)
    {
        stack.push();
        stack.translate(x, y, z);
        float fw = (float) w;
        float fh = (float) h;
        float fd = (float) d;
        float t = 1 / 96F + (float) (Math.sqrt(w * w + h + h + d + d) / 2000);

        BufferBuilder builder = Tessellator.getInstance().getBuffer();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);

        builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);

        /* Pillars: fillBox(builder, -t, -t, -t, t, t, t, r, g, b, a); */
        fillBox(builder, stack, -t, -t, -t, t, t + fh, t, r, g, b, a);
        fillBox(builder, stack, -t + fw, -t, -t, t + fw, t + fh, t, r, g, b, a);
        fillBox(builder, stack, -t, -t, -t + fd, t, t + fh, t + fd, r, g, b, a);
        fillBox(builder, stack, -t + fw, -t, -t + fd, t + fw, t + fh, t + fd, r, g, b, a);

        /* Top */
        fillBox(builder, stack, -t, -t + fh, -t, t + fw, t + fh, t, r, g, b, a);
        fillBox(builder, stack, -t, -t + fh, -t + fd, t + fw, t + fh, t + fd, r, g, b, a);
        fillBox(builder, stack, -t, -t + fh, -t, t, t + fh, t + fd, r, g, b, a);
        fillBox(builder, stack, -t + fw, -t + fh, -t, t + fw, t + fh, t + fd, r, g, b, a);

        /* Bottom */
        fillBox(builder, stack, -t, -t, -t, t + fw, t, t, r, g, b, a);
        fillBox(builder, stack, -t, -t, -t + fd, t + fw, t, t + fd, r, g, b, a);
        fillBox(builder, stack, -t, -t, -t, t, t, t + fd, r, g, b, a);
        fillBox(builder, stack, -t + fw, -t, -t, t + fw, t, t + fd, r, g, b, a);

        BufferRenderer.drawWithGlobalProgram(builder.end());

        stack.pop();
    }

    /**
     * Fill a quad for {@link net.minecraft.client.render.VertexFormats#POSITION_TEXTURE_COLOR_NORMAL}. Points should
     * be supplied in this order:
     *
     *     3 -------> 4
     *     ^
     *     |
     *     |
     *     2 <------- 1
     *
     * I.e. bottom left, bottom right, top left, top right, where left is -X and right is +X,
     * in case of a quad on fixed on Z axis.
     */
    public static void fillTexturedNormalQuad(BufferBuilder builder, MatrixStack stack, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3, float x4, float y4, float z4, float u1, float v1, float u2, float v2, float r, float g, float b, float a, float nx, float ny, float nz)
    {
        Matrix4f matrix4f = stack.peek().getPositionMatrix();

        /* 1 - BL, 2 - BR, 3 - TR, 4 - TL */
        builder.vertex(matrix4f, x2, y2, z2).texture(u1, v2).color(r, g, b, a).normal(nx, ny, nz).next();
        builder.vertex(matrix4f, x1, y1, z1).texture(u2, v2).color(r, g, b, a).normal(nx, ny, nz).next();
        builder.vertex(matrix4f, x4, y4, z4).texture(u2, v1).color(r, g, b, a).normal(nx, ny, nz).next();

        builder.vertex(matrix4f, x2, y2, z2).texture(u1, v2).color(r, g, b, a).normal(nx, ny, nz).next();
        builder.vertex(matrix4f, x4, y4, z4).texture(u2, v1).color(r, g, b, a).normal(nx, ny, nz).next();
        builder.vertex(matrix4f, x3, y3, z3).texture(u1, v1).color(r, g, b, a).normal(nx, ny, nz).next();
    }

    public static void fillQuad(BufferBuilder builder, MatrixStack stack, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3, float x4, float y4, float z4, float r, float g, float b, float a)
    {
        Matrix4f matrix4f = stack.peek().getPositionMatrix();

        /* 1 - BR, 2 - BL, 3 - TL, 4 - TR */
        builder.vertex(matrix4f, x1, y1, z1).color(r, g, b, a).next();
        builder.vertex(matrix4f, x2, y2, z2).color(r, g, b, a).next();
        builder.vertex(matrix4f, x3, y3, z3).color(r, g, b, a).next();
        builder.vertex(matrix4f, x1, y1, z1).color(r, g, b, a).next();
        builder.vertex(matrix4f, x3, y3, z3).color(r, g, b, a).next();
        builder.vertex(matrix4f, x4, y4, z4).color(r, g, b, a).next();
    }

    public static void fillBoxTo(BufferBuilder builder, MatrixStack stack, float x1, float y1, float z1, float x2, float y2, float z2, float thickness, float r, float g, float b, float a)
    {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float dz = z2 - z1;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        Angle angle = Angle.angle(dx, dy, dz);

        stack.push();

        stack.translate(x1, y1, z1);
        stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(angle.yaw));
        stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(angle.pitch));

        fillBox(builder, stack, -thickness / 2, -thickness / 2, 0, thickness / 2, thickness / 2, (float) distance, r, g, b, a);

        stack.pop();
    }

    public static void fillBox(BufferBuilder builder, MatrixStack stack, float x1, float y1, float z1, float x2, float y2, float z2, int color)
    {
        float alpha = Colors.getA(color);

        if (alpha <= 0F)
        {
            alpha = 1F;
        }

        fillBox(builder, stack, x1, y1, z1, x2, y2, z2, Colors.getR(color), Colors.getG(color), Colors.getB(color), alpha);
    }

    public static void fillBox(BufferBuilder builder, MatrixStack stack, float x1, float y1, float z1, float x2, float y2, float z2, float r, float g, float b)
    {
        fillBox(builder, stack, x1, y1, z1, x2, y2, z2, r, g, b, 1F);
    }

    public static void fillBox(BufferBuilder builder, MatrixStack stack, float x1, float y1, float z1, float x2, float y2, float z2, float r, float g, float b, float a)
    {
        /* X */
        fillQuad(builder, stack, x1, y1, z2, x1, y2, z2, x1, y2, z1, x1, y1, z1, r, g, b, a);
        fillQuad(builder, stack, x2, y1, z1, x2, y2, z1, x2, y2, z2, x2, y1, z2, r, g, b, a);

        /* Y */
        fillQuad(builder, stack, x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2, r, g, b, a);
        fillQuad(builder, stack, x2, y2, z1, x1, y2, z1, x1, y2, z2, x2, y2, z2, r, g, b, a);

        /* Z */
        fillQuad(builder, stack, x2, y1, z1, x1, y1, z1, x1, y2, z1, x2, y2, z1, r, g, b, a);
        fillQuad(builder, stack, x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2, r, g, b, a);
    }

    public static void coolerAxes(MatrixStack stack, float axisSize, float axisOffset, float outlineSize, float outlineOffset)
    {
        float scale = BBSSettings.axesScale.get();
        float thickness = BBSSettings.axesThickness.get();

        axisSize *= scale;
        axisOffset *= scale * thickness;
        outlineSize *= scale;
        outlineOffset *= scale * thickness;

        BufferBuilder builder = Tessellator.getInstance().getBuffer();

        builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);

        fillBox(builder, stack, 0, -outlineOffset, -outlineOffset, outlineSize, outlineOffset, outlineOffset, 0, 0, 0);
        fillBox(builder, stack, -outlineOffset, 0, -outlineOffset, outlineOffset, outlineSize, outlineOffset, 0, 0, 0);
        fillBox(builder, stack, -outlineOffset, -outlineOffset, 0, outlineOffset, outlineOffset, outlineSize, 0, 0, 0);
        fillBox(builder, stack, -outlineOffset, -outlineOffset, -outlineOffset, outlineOffset, outlineOffset, outlineOffset, 0, 0, 0);

        fillBox(builder, stack, 0, -axisOffset, -axisOffset, axisSize, axisOffset, axisOffset, 1, 0, 0);
        fillBox(builder, stack, -axisOffset, 0, -axisOffset, axisOffset, axisSize, axisOffset, 0, 1, 0);
        fillBox(builder, stack, -axisOffset, -axisOffset, 0, axisOffset, axisOffset, axisSize, 0, 0, 1);
        fillBox(builder, stack, -axisOffset, -axisOffset, -axisOffset, axisOffset, axisOffset, axisOffset, 1, 1, 1);

        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        RenderSystem.disableDepthTest();

        BufferRenderer.drawWithGlobalProgram(builder.end());
    }

    public static void coolerAxes(MatrixStack stack, float axisSize, float axisOffset)
    {
        coolerAxes(stack, axisSize, axisOffset, axisSize, axisOffset);
    }

    public static void arc3D(BufferBuilder builder, MatrixStack stack, Axis axis, float radius, float thickness, int color)
    {
        arc3D(builder, stack, axis, radius, thickness, Colors.getR(color), Colors.getG(color), Colors.getB(color), 0F, 360F);
    }

    public static void arc3D(BufferBuilder builder, MatrixStack stack, Axis axis, float radius, float thickness, float r, float g, float b)
    {
        arc3D(builder, stack, axis, radius, thickness, r, g, b, 0F, 360F);
    }

    /**
     * Based on ElGatoPro300's code from BBS mod CML edition
     */
    public static void arc3D(BufferBuilder builder, MatrixStack stack, Axis axis, float radius, float thickness, float r, float g, float b, float startDeg, float sweepDeg)
    {
        int segU = 96;
        int segV = 24;
        double u0 = Math.toRadians(startDeg);
        double uStep = Math.toRadians(sweepDeg / (double) segU);
        double vStep = Math.PI * 2D / (double) segV;

        stack.push();

        if (axis == Axis.X) stack.multiply(RotationAxis.POSITIVE_Z.rotation(MathUtils.PI / 2F));
        if (axis == Axis.Z) stack.multiply(RotationAxis.POSITIVE_X.rotation(MathUtils.PI / 2F));

        float tubeR = thickness * 0.5F;
        Matrix4f mat = stack.peek().getPositionMatrix();

        for (int iu = 0; iu < segU; iu++)
        {
            double u1 = u0 + uStep * iu;
            double u2 = u0 + uStep * (iu + 1);

            for (int iv = 0; iv < segV; iv++)
            {
                double v1 = vStep * iv;
                double v2 = vStep * (iv + 1);
                double cos1 = radius + tubeR * Math.cos(v1);
                double cos2 = radius + tubeR * Math.cos(v2);

                float x11 = (float) (cos1 * Math.cos(u1));
                float z11 = (float) (cos1 * Math.sin(u1));
                float y11 = (float) (tubeR * Math.sin(v1));

                float x12 = (float) (cos2 * Math.cos(u1));
                float z12 = (float) (cos2 * Math.sin(u1));
                float y12 = (float) (tubeR * Math.sin(v2));

                float x21 = (float) (cos1 * Math.cos(u2));
                float z21 = (float) (cos1 * Math.sin(u2));
                float y21 = (float) (tubeR * Math.sin(v1));

                float x22 = (float) (cos2 * Math.cos(u2));
                float z22 = (float) (cos2 * Math.sin(u2));
                float y22 = (float) (tubeR * Math.sin(v2));

                builder.vertex(mat, x11, y11, z11).color(r, g, b, 1F).next();
                builder.vertex(mat, x12, y12, z12).color(r, g, b, 1F).next();
                builder.vertex(mat, x22, y22, z22).color(r, g, b, 1F).next();

                builder.vertex(mat, x11, y11, z11).color(r, g, b, 1F).next();
                builder.vertex(mat, x22, y22, z22).color(r, g, b, 1F).next();
                builder.vertex(mat, x21, y21, z21).color(r, g, b, 1F).next();
            }
        }

        stack.pop();
    }

    /**
     * Emit a translucent UV-sphere (outward-facing triangles) into an
     * already-begun {@code TRIANGLES / POSITION_COLOR} buffer — used for the
     * 3D rotate-sphere trackball gizmo. Centred on the current matrix origin.
     * The caller manages {@code begin}/{@code end}, the shader and blending.
     */
    public static void sphere(BufferBuilder builder, MatrixStack stack, float radius, int segU, int segV, float r, float g, float b, float a)
    {
        Matrix4f mat = stack.peek().getPositionMatrix();

        for (int iv = 0; iv < segV; iv++)
        {
            double theta1 = Math.PI * iv / segV;
            double theta2 = Math.PI * (iv + 1) / segV;
            double sinT1 = Math.sin(theta1), cosT1 = Math.cos(theta1);
            double sinT2 = Math.sin(theta2), cosT2 = Math.cos(theta2);

            for (int iu = 0; iu < segU; iu++)
            {
                double phi1 = Math.PI * 2D * iu / segU;
                double phi2 = Math.PI * 2D * (iu + 1) / segU;
                double cosP1 = Math.cos(phi1), sinP1 = Math.sin(phi1);
                double cosP2 = Math.cos(phi2), sinP2 = Math.sin(phi2);

                float x11 = (float) (radius * sinT1 * cosP1), y11 = (float) (radius * cosT1), z11 = (float) (radius * sinT1 * sinP1);
                float x12 = (float) (radius * sinT1 * cosP2), y12 = (float) (radius * cosT1), z12 = (float) (radius * sinT1 * sinP2);
                float x21 = (float) (radius * sinT2 * cosP1), y21 = (float) (radius * cosT2), z21 = (float) (radius * sinT2 * sinP1);
                float x22 = (float) (radius * sinT2 * cosP2), y22 = (float) (radius * cosT2), z22 = (float) (radius * sinT2 * sinP2);

                builder.vertex(mat, x11, y11, z11).color(r, g, b, a).next();
                builder.vertex(mat, x21, y21, z21).color(r, g, b, a).next();
                builder.vertex(mat, x22, y22, z22).color(r, g, b, a).next();

                builder.vertex(mat, x11, y11, z11).color(r, g, b, a).next();
                builder.vertex(mat, x22, y22, z22).color(r, g, b, a).next();
                builder.vertex(mat, x12, y12, z12).color(r, g, b, a).next();
            }
        }
    }

    /**
     * Emit a flat, double-sided ring (annulus) whose plane normal is the given
     * local-space direction {@code dir} — used for the trackball's outer
     * "view-axis" ring, which is oriented to face the camera so dragging it
     * rolls the selection around the view direction (like turning a photo).
     * Both windings are emitted so it's visible regardless of cull state.
     * Writes into an already-begun {@code TRIANGLES / POSITION_COLOR} buffer.
     */
    public static void viewRing(BufferBuilder builder, MatrixStack stack, float dirX, float dirY, float dirZ, float innerR, float outerR, int seg, float r, float g, float b, float a)
    {
        Matrix4f mat = stack.peek().getPositionMatrix();

        Vector3f n = new Vector3f(dirX, dirY, dirZ);

        if (n.lengthSquared() < 1.0E-8F)
        {
            n.set(0F, 0F, 1F);
        }

        n.normalize();

        Vector3f helper = Math.abs(n.y) < 0.99F ? new Vector3f(0F, 1F, 0F) : new Vector3f(1F, 0F, 0F);
        Vector3f u = new Vector3f(helper).cross(n);

        if (u.lengthSquared() < 1.0E-8F)
        {
            u.set(1F, 0F, 0F);
        }

        u.normalize();

        Vector3f v = new Vector3f(n).cross(u).normalize();

        for (int i = 0; i < seg; i++)
        {
            double a0 = Math.PI * 2D * i / seg;
            double a1 = Math.PI * 2D * (i + 1) / seg;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);

            float dx0 = u.x * c0 + v.x * s0, dy0 = u.y * c0 + v.y * s0, dz0 = u.z * c0 + v.z * s0;
            float dx1 = u.x * c1 + v.x * s1, dy1 = u.y * c1 + v.y * s1, dz1 = u.z * c1 + v.z * s1;

            float inX0 = dx0 * innerR, inY0 = dy0 * innerR, inZ0 = dz0 * innerR;
            float outX0 = dx0 * outerR, outY0 = dy0 * outerR, outZ0 = dz0 * outerR;
            float inX1 = dx1 * innerR, inY1 = dy1 * innerR, inZ1 = dz1 * innerR;
            float outX1 = dx1 * outerR, outY1 = dy1 * outerR, outZ1 = dz1 * outerR;

            builder.vertex(mat, inX0, inY0, inZ0).color(r, g, b, a).next();
            builder.vertex(mat, outX0, outY0, outZ0).color(r, g, b, a).next();
            builder.vertex(mat, outX1, outY1, outZ1).color(r, g, b, a).next();

            builder.vertex(mat, inX0, inY0, inZ0).color(r, g, b, a).next();
            builder.vertex(mat, outX1, outY1, outZ1).color(r, g, b, a).next();
            builder.vertex(mat, inX1, inY1, inZ1).color(r, g, b, a).next();

            builder.vertex(mat, inX0, inY0, inZ0).color(r, g, b, a).next();
            builder.vertex(mat, outX1, outY1, outZ1).color(r, g, b, a).next();
            builder.vertex(mat, outX0, outY0, outZ0).color(r, g, b, a).next();

            builder.vertex(mat, inX0, inY0, inZ0).color(r, g, b, a).next();
            builder.vertex(mat, inX1, inY1, inZ1).color(r, g, b, a).next();
            builder.vertex(mat, outX1, outY1, outZ1).color(r, g, b, a).next();
        }
    }
}
