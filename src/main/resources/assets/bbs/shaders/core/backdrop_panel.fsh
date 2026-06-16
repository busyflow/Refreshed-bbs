#version 150

uniform sampler2D Sampler0;
uniform vec2 HalfSize;
uniform float Radius;

in vec2 texCoord0;
in vec2 panelOffset;
in vec4 vertexColor;

out vec4 fragColor;

void main()
{
    float r = min(Radius, min(HalfSize.x, HalfSize.y));
    vec2 q = abs(panelOffset) - HalfSize + vec2(r);
    float d = length(max(q, vec2(0.0))) + min(max(q.x, q.y), 0.0) - r;
    float aa = max(fwidth(d) * 0.5, 0.5);
    float alpha = 1.0 - smoothstep(-aa, aa, d);

    if (alpha <= 0.0)
    {
        discard;
    }

    vec4 color = texture(Sampler0, texCoord0) * vertexColor;

    fragColor = vec4(color.rgb, color.a * alpha);
}
