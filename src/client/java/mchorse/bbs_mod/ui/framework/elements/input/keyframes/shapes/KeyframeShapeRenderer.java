package mchorse.bbs_mod.ui.framework.elements.input.keyframes.shapes;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.utils.keyframes.KeyframeShape;
import net.minecraft.client.render.BufferBuilder;
import org.joml.Matrix4f;

/**
 * Data-driven renderer for every {@link KeyframeShape}. One instance per shape
 * (built in {@link KeyframeShapeRenderers}); {@link #fill} switches on the
 * shape to emit its filled outline as QUADS. Ported 1:1 from the
 * {@code bbs-keyframe-shapes.html} {@code SHAPES} path table.
 *
 * <p>Curved shapes are sampled into short vertex fans — at the ~4-7&nbsp;px
 * sizes keyframes actually draw, the sampling is indistinguishable from a true
 * curve while staying inside the {@code DrawMode.QUADS} pipeline.</p>
 */
public class KeyframeShapeRenderer implements IKeyframeShapeRenderer
{
    private static final double TAU = Math.PI * 2D;

    private final KeyframeShape shape;
    private final Icon icon;
    private final IKey label;
    private final boolean hollow;

    public KeyframeShapeRenderer(KeyframeShape shape, Icon icon, IKey label, boolean hollow)
    {
        this.shape = shape;
        this.icon = icon;
        this.label = label;
        this.hollow = hollow;
    }

    @Override
    public IKey getLabel()
    {
        return this.label;
    }

    @Override
    public Icon getIcon()
    {
        return this.icon;
    }

    @Override
    public boolean hollowWhenIdle()
    {
        return this.hollow;
    }

    @Override
    public void overlay(BufferBuilder b, Matrix4f m, float cx, float cy, float r, int color)
    {
        /* The target's centre dot (renderKeyframeBackground pass in the HTML). */
        if (this.shape == KeyframeShape.TARGET)
        {
            fan(b, m, cx, cy, color, ngon(cx, cy, r * 0.34F, 12, 0F));
        }
    }

    @Override
    public void fill(BufferBuilder b, Matrix4f m, float cx, float cy, float r, int color)
    {
        switch (this.shape)
        {
            case SQUIRCLE:
            {
                float[] v = new float[24 * 2];

                for (int i = 0; i < 24; i++)
                {
                    double a = TAU * i / 24D;
                    double ca = Math.cos(a);
                    double sa = Math.sin(a);

                    v[i * 2] = cx + (float) (r * Math.signum(ca) * Math.sqrt(Math.abs(ca)));
                    v[i * 2 + 1] = cy + (float) (r * Math.signum(sa) * Math.sqrt(Math.abs(sa)));
                }

                fan(b, m, cx, cy, color, v);
                break;
            }
            case HEXAGON:
                fan(b, m, cx, cy, color, ngon(cx, cy, r, 6, (float) (-Math.PI / 2D)));
                break;
            case OCTAGON:
                fan(b, m, cx, cy, color, ngon(cx, cy, r, 8, (float) (Math.PI / 8D)));
                break;
            case CAPSULE:
            {
                float hh = r * 0.62F;
                float cxr = cx + r * 0.83F;
                float cxl = cx - r * 0.83F;
                int n = 14;
                float[] v = new float[(2 * (n + 1)) * 2];
                int k = 0;

                for (int i = 0; i <= n; i++)
                {
                    double a = -Math.PI / 2D + Math.PI * i / n;
                    v[k++] = cxr + (float) (hh * Math.cos(a));
                    v[k++] = cy + (float) (hh * Math.sin(a));
                }

                for (int i = 0; i <= n; i++)
                {
                    double a = Math.PI / 2D + Math.PI * i / n;
                    v[k++] = cxl + (float) (hh * Math.cos(a));
                    v[k++] = cy + (float) (hh * Math.sin(a));
                }

                fan(b, m, cx, cy, color, v);
                break;
            }
            case RING:
            case TARGET:
                fan(b, m, cx, cy, color, ngon(cx, cy, r, 48, 0F));
                break;
            case DIAMOND:
                fan(b, m, cx, cy, color, ngon(cx, cy, r * 0.93F, 4, (float) (-Math.PI / 2D)));
                break;
            case HDIAMOND:
            case SPLITDIA:
                fan(b, m, cx, cy, color, ngon(cx, cy, r * 1.18F, 4, (float) (-Math.PI / 2D)));
                break;
            case FRAME:
                quad(b, m, cx - r, cy - r, cx + r, cy - r, cx + r, cy + r, cx - r, cy + r, color);
                break;
            case DSHAPE:
            {
                int n = 20;
                float[] v = new float[(n + 1) * 2];
                int k = 0;

                for (int i = 0; i <= n; i++)
                {
                    double a = -Math.PI / 2D + Math.PI * i / n;
                    v[k++] = cx + (float) (r * Math.cos(a));
                    v[k++] = cy + (float) (r * Math.sin(a));
                }

                fan(b, m, cx, cy, color, v);
                break;
            }
            case CHEVRON:
            {
                float ax = cx - r * 0.55F, ay = cy - r;
                float bx = cx + r * 0.75F, by = cy;
                float ccx = cx - r * 0.55F, ccy = cy + r;
                float dx = cx - r * 0.05F, dy = cy;

                tri(b, m, ax, ay, bx, by, dx, dy, color);
                tri(b, m, bx, by, ccx, ccy, dx, dy, color);
                break;
            }
            case BOWTIE:
                tri(b, m, cx - r, cy - r, cx + r, cy - r, cx, cy, color);
                tri(b, m, cx - r, cy + r, cx + r, cy + r, cx, cy, color);
                break;
            case LEAF:
            {
                int n = 14;
                float[] v = new float[(2 * n) * 2];
                int k = 0;

                for (int i = 0; i < n; i++)
                {
                    float t = i / (float) n;
                    v[k++] = qbez(cx, cx + r, cx, t);
                    v[k++] = qbez(cy - r, cy, cy + r, t);
                }

                for (int i = 0; i < n; i++)
                {
                    float t = i / (float) n;
                    v[k++] = qbez(cx, cx - r, cx, t);
                    v[k++] = qbez(cy + r, cy, cy - r, t);
                }

                fan(b, m, cx, cy, color, v);
                break;
            }
            case PLUS:
            {
                float t = r * 0.42F;

                quad(b, m, cx - t, cy - r, cx + t, cy - r, cx + t, cy + r, cx - t, cy + r, color);
                quad(b, m, cx - r, cy - t, cx + r, cy - t, cx + r, cy + t, cx - r, cy + t, color);
                break;
            }
            case TICK:
            {
                float hw = r * 0.34F;
                float hh = r * 1.15F;

                quad(b, m, cx - hw, cy - hh, cx + hw, cy - hh, cx + hw, cy + hh, cx - hw, cy + hh, color);
                break;
            }
            case PIN:
            {
                float hcy = cy - r * 0.45F;
                float hr = r * 0.62F;

                fan(b, m, cx, hcy, color, ngon(cx, hcy, hr, 28, 0F));
                tri(b, m, cx - r * 0.5F, cy + r * 0.05F, cx + r * 0.5F, cy + r * 0.05F, cx, cy + r * 1.25F, color);
                break;
            }
        }
    }

    /* ------------------------------------------------------------------ *
     * Quad-pipeline primitives (every helper emits a whole number of quads)
     * ------------------------------------------------------------------ */

    /** One axis/diagonal quad through the four given corners. */
    private static void quad(BufferBuilder b, Matrix4f m, float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4, int color)
    {
        b.vertex(m, x1, y1, 0F).color(color).next();
        b.vertex(m, x2, y2, 0F).color(color).next();
        b.vertex(m, x3, y3, 0F).color(color).next();
        b.vertex(m, x4, y4, 0F).color(color).next();
    }

    /** Arbitrary triangle (a, b, c) emitted as a degenerate quad. */
    private static void tri(BufferBuilder b, Matrix4f m, float ax, float ay, float bx, float by, float ccx, float ccy, int color)
    {
        b.vertex(m, ax, ay, 0F).color(color).next();
        b.vertex(m, bx, by, 0F).color(color).next();
        b.vertex(m, ccx, ccy, 0F).color(color).next();
        b.vertex(m, ax, ay, 0F).color(color).next();
    }

    /** Triangle-fan a closed polygon {@code v} (x,y pairs) around ({@code cx},{@code cy}). */
    private static void fan(BufferBuilder b, Matrix4f m, float cx, float cy, int color, float[] v)
    {
        int n = v.length / 2;

        for (int i = 0; i < n; i++)
        {
            int j = (i + 1) % n;

            /* Each slice as a degenerate quad: p_i, centre, centre, p_j. */
            b.vertex(m, v[i * 2], v[i * 2 + 1], 0F).color(color).next();
            b.vertex(m, cx, cy, 0F).color(color).next();
            b.vertex(m, cx, cy, 0F).color(color).next();
            b.vertex(m, v[j * 2], v[j * 2 + 1], 0F).color(color).next();
        }
    }

    private static float[] ngon(float cx, float cy, float r, int n, float rot)
    {
        float[] v = new float[n * 2];

        for (int i = 0; i < n; i++)
        {
            double a = rot + TAU * i / n;

            v[i * 2] = cx + (float) (r * Math.cos(a));
            v[i * 2 + 1] = cy + (float) (r * Math.sin(a));
        }

        return v;
    }

    private static float qbez(float p0, float c, float p1, float t)
    {
        float u = 1F - t;

        return u * u * p0 + 2F * u * t * c + t * t * p1;
    }
}
