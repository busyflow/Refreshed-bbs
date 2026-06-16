#version 150

in vec3 Position;
in vec2 UV0;
in vec4 Color;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec2 PanelCenter;

out vec2 texCoord0;
out vec2 panelOffset;
out vec4 vertexColor;

void main()
{
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    texCoord0 = UV0;
    panelOffset = Position.xy - PanelCenter;
    vertexColor = Color;
}
