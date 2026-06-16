#version 150

/*
 * SDF-based smooth rounded rect — vertex stage.
 *
 * UV0 is repurposed: each vertex's UV0 carries the vertex's pixel offset
 * from the rect centre (so the four corners of a w×h rect have UVs of
 * (±w/2, ±h/2)). The fragment shader uses this offset, together with the
 * HalfSize / Radius uniforms, to evaluate a rounded-rect signed-distance
 * function and antialias the edge with smoothstep — same trick ModernUI's
 * Canvas / Paint uses for drawRoundRect.
 */

in vec3 Position;
in vec2 UV0;
in vec4 Color;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec2 fragOffset;
out vec4 vertexColor;

void main()
{
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    fragOffset = UV0;
    vertexColor = Color;
}
