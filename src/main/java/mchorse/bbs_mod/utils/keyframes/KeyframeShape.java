package mchorse.bbs_mod.utils.keyframes;

/**
 * The set of keyframe glyphs available on the dope-sheet / graph editor.
 *
 * <p>Ported 1:1 from the {@code bbs-keyframe-shapes.html} concept — sixteen
 * clean shapes grouped as refined geometry, hollow/ring, semantic/easing and
 * minimal markers. Each renders with three states (idle = channel colour,
 * hover = white, selected = white ring + channel core) driven centrally by
 * {@code UIKeyframeDopeSheet.renderShape}.</p>
 */
public enum KeyframeShape
{
    /* Refined geometry */
    SQUIRCLE, DIAMOND, HEXAGON, OCTAGON, CAPSULE,
    /* Hollow & ring */
    RING, HDIAMOND, FRAME, TARGET,
    /* Semantic / easing */
    SPLITDIA, DSHAPE, CHEVRON, BOWTIE, LEAF,
    /* Minimal markers */
    PLUS, TICK, PIN;

    public static KeyframeShape fromString(String s)
    {
        s = s.toUpperCase();

        for (KeyframeShape value : values())
        {
            if (value.name().equals(s))
            {
                return value;
            }
        }

        return SQUIRCLE;
    }
}
