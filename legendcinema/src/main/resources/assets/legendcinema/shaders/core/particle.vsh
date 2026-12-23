#version 330
#moj_import <legendcinema:cine.glsl>
in vec3 Position;
in vec4 Color;
in vec2 UV0;
in vec3 Normal;
out vec4 vColor;
out vec2 vUv;
flat out int vKind;
flat out float vSeed;
out float vAge;
void main() { gl_Position = ViewProj * vec4(Position, 1.0); vColor = Color; vUv = UV0 * 2.0 - 1.0; vKind = int(Normal.x * 127.0 + 0.5); vSeed = Normal.y; vAge = Normal.z; }
