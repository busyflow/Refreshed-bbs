#version 150

/*
 * SDF-based smooth rounded rect — fragment stage.
 *
 * Each fragment evaluates the standard rounded-rect signed-distance
 * function (Inigo Quilez):
 *
 *     q = abs(p) - HalfSize + Radius
 *     d = length(max(q, 0)) + min(max(q.x, q.y), 0) - Radius
 *
 * d < 0 → inside the shape, d > 0 → outside.
 *
 * Thickness:
 *   <= 0  → filled rounded rect.
 *   >  0  → stroked ring of width Thickness, sitting inside the outer edge
 *           (same as ModernUI's drawRoundRect with Paint.STROKE).
 *
 * AA: we use the screen-space derivative of d (fwidth) as the
 * smoothstep width. That gives a 1-pixel-wide antialiased band no
 * matter the on-screen scale — crisp at 1:1, and still crisp when the
 * GUI scale is bumped. The previous fixed 2-pixel band was visibly
 * blurry on small shapes (pill thumb, narrow chrome).
 *
 * SmoothEdge survives as a manual override knob: pass a positive value
 * to force a wider band (debug / soft-glow effects), or 0 to keep the
 * derivative-driven default.
 */

uniform vec2 HalfSize;
/* Per-corner radii, packed (TL, TR, BR, BL). For uniform rounding the
 * caller sets all four to the same value; for asymmetric chrome (e.g. a
 * sidebar that should round only on the side that meets the panel edge)
 * the caller can mix radii — same SDF, same AA quality on every corner. */
uniform vec4 CornerRadii;
uniform float Thickness;
uniform float SmoothEdge;

in vec2 fragOffset;
in vec4 vertexColor;

out vec4 fragColor;

void main()
{
    /* Pick the corner radius for this fragment's quadrant. fragOffset is
     * the pixel offset from the rect centre, so its sign tells us which
     * corner we belong to. CornerRadii = (TL, TR, BR, BL). */
    float r;
    if (fragOffset.x >= 0.0)
    {
        r = (fragOffset.y >= 0.0) ? CornerRadii.z : CornerRadii.y;
    }
    else
    {
        r = (fragOffset.y >= 0.0) ? CornerRadii.w : CornerRadii.x;
    }

    vec2 q = abs(fragOffset) - HalfSize + vec2(r);
    float d = length(max(q, vec2(0.0))) + min(max(q.x, q.y), 0.0) - r;

    /* Half-pixel each side of the edge → 1 px AA band. fwidth returns the
     * sum of |dFdx| + |dFdy|, which is ~1 in pixel space; halving it gives
     * the canonical one-pixel-feathered SDF edge. */
    float aa = (SmoothEdge > 0.0) ? SmoothEdge : max(fwidth(d) * 0.5, 0.5);
    float alpha;

    if (Thickness > 0.0)
    {
        /* Stroke band: alpha = inside_outer - inside_inner. The inner edge
         * sits Thickness px inside the outer edge — so the visible ring is
         * exactly Thickness px thick, antialiased on both sides. */
        float outer = 1.0 - smoothstep(-aa, aa, d);
        float inner = 1.0 - smoothstep(-aa, aa, d + Thickness);
        alpha = outer - inner;
    }
    else
    {
        alpha = 1.0 - smoothstep(-aa, aa, d);
    }

    if (alpha <= 0.0)
    {
        discard;
    }

    fragColor = vec4(vertexColor.rgb, vertexColor.a * alpha);
}
