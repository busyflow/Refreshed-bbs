package mchorse.bbs_mod.ui.framework.elements.input.keyframes.shapes;

import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.keyframes.KeyframeShape;

import java.util.HashMap;
import java.util.Map;

public class KeyframeShapeRenderers
{
    public static final Map<KeyframeShape, IKeyframeShapeRenderer> SHAPES = new HashMap<>();

    static
    {
        /* Refined geometry */
        reg(KeyframeShape.SQUIRCLE, Icons.SQUARE, UIKeys.KEYFRAMES_SHAPES_SQUIRCLE, false);
        reg(KeyframeShape.DIAMOND, Icons.DIAMOND, UIKeys.KEYFRAMES_SHAPES_DIAMOND, false);
        reg(KeyframeShape.HEXAGON, Icons.SHAPES, UIKeys.KEYFRAMES_SHAPES_HEXAGON, false);
        reg(KeyframeShape.OCTAGON, Icons.CIRCLE, UIKeys.KEYFRAMES_SHAPES_OCTAGON, false);
        reg(KeyframeShape.CAPSULE, Icons.SHAPES, UIKeys.KEYFRAMES_SHAPES_CAPSULE, false);

        /* Hollow & ring */
        reg(KeyframeShape.RING, Icons.CIRCLE, UIKeys.KEYFRAMES_SHAPES_RING, true);
        reg(KeyframeShape.HDIAMOND, Icons.DIAMOND, UIKeys.KEYFRAMES_SHAPES_HDIAMOND, true);
        reg(KeyframeShape.FRAME, Icons.SQUARE, UIKeys.KEYFRAMES_SHAPES_FRAME, true);
        reg(KeyframeShape.TARGET, Icons.CIRCLE, UIKeys.KEYFRAMES_SHAPES_TARGET, true);

        /* Semantic / easing */
        reg(KeyframeShape.SPLITDIA, Icons.DIAMOND, UIKeys.KEYFRAMES_SHAPES_SPLITDIA, false);
        reg(KeyframeShape.DSHAPE, Icons.SHAPES, UIKeys.KEYFRAMES_SHAPES_DSHAPE, true);
        reg(KeyframeShape.CHEVRON, Icons.ARROW_RIGHT, UIKeys.KEYFRAMES_SHAPES_CHEVRON, false);
        reg(KeyframeShape.BOWTIE, Icons.SHAPES, UIKeys.KEYFRAMES_SHAPES_BOWTIE, false);
        reg(KeyframeShape.LEAF, Icons.SHAPES, UIKeys.KEYFRAMES_SHAPES_LEAF, true);

        /* Minimal markers */
        reg(KeyframeShape.PLUS, Icons.ADD, UIKeys.KEYFRAMES_SHAPES_PLUS, false);
        reg(KeyframeShape.TICK, Icons.LINE, UIKeys.KEYFRAMES_SHAPES_TICK, false);
        reg(KeyframeShape.PIN, Icons.BOOKMARK, UIKeys.KEYFRAMES_SHAPES_PIN, false);
    }

    private static void reg(KeyframeShape shape, mchorse.bbs_mod.ui.utils.icons.Icon icon, mchorse.bbs_mod.l10n.keys.IKey label, boolean hollow)
    {
        SHAPES.put(shape, new KeyframeShapeRenderer(shape, icon, label, hollow));
    }
}
