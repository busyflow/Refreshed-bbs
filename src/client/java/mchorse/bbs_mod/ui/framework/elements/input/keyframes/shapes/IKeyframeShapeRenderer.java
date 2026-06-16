package mchorse.bbs_mod.ui.framework.elements.input.keyframes.shapes;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import net.minecraft.client.render.BufferBuilder;
import org.joml.Matrix4f;

/**
 * A keyframe glyph. Implementations only provide their <em>filled</em>
 * geometry (emitted as {@code DrawMode.QUADS}, groups of 4 verts) plus a
 * couple of flags; the idle / hover / selected state composition (fill, ring,
 * hole, overlay) lives centrally in {@code UIKeyframeDopeSheet.renderShape}
 * so every shape gets the exact same three-state behaviour as the HTML
 * concept.
 */
public interface IKeyframeShapeRenderer
{
    IKey getLabel();

    Icon getIcon();

    /**
     * Emit the solid shape, centred at ({@code cx}, {@code cy}) with half-size
     * {@code r} pixels, every vertex coloured {@code color}. Must emit a whole
     * number of quads (4 verts each) since the shared buffer is in QUADS mode.
     */
    void fill(BufferBuilder builder, Matrix4f matrix, float cx, float cy, float r, int color);

    /** Outline-only when idle (ring / hollow-diamond / frame / target / D / leaf). */
    default boolean hollowWhenIdle()
    {
        return false;
    }

    /** Extra accent drawn on top of the body (e.g. the target's centre dot). */
    default void overlay(BufferBuilder builder, Matrix4f matrix, float cx, float cy, float r, int color)
    {}
}
