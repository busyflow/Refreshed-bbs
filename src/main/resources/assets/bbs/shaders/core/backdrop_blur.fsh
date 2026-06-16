#version 150

uniform sampler2D Sampler0;
uniform vec2 TextureSize;
uniform vec2 Direction;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

void main()
{
    vec2 stepSize = Direction / max(TextureSize, vec2(1.0));
    vec4 color = texture(Sampler0, texCoord0) * 0.2270270270;

    color += texture(Sampler0, texCoord0 + stepSize * 1.3846153846) * 0.3162162162;
    color += texture(Sampler0, texCoord0 - stepSize * 1.3846153846) * 0.3162162162;
    color += texture(Sampler0, texCoord0 + stepSize * 3.2307692308) * 0.0702702703;
    color += texture(Sampler0, texCoord0 - stepSize * 3.2307692308) * 0.0702702703;

    fragColor = color * vertexColor;
}
