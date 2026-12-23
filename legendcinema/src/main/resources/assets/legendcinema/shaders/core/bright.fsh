#version 330
#moj_import <legendcinema:cine.glsl>
uniform sampler2D Src;
in vec2 texCoord;
out vec4 fragColor;
void main() {
    vec2 px = 1.0 / vec2(textureSize(Src, 0)); vec3 s = vec3(0.0);
#ifdef PLAIN
    for (int i = 0; i < 4; i++) s += texture(Src, texCoord + (vec2(i & 1, i >> 1) * 2.0 - 1.0) * px).rgb;
#else
    for (int i = 0; i < 4; i++) { vec4 c = texture(Src, texCoord + (vec2(i & 1, i >> 1) * 2.0 - 1.0) * px); float l = dot(c.rgb, vec3(0.3, 0.55, 0.15)); s += c.rgb * max(c.a * (1.0 - Post2.w), smoothstep(0.86, 1.0, l) * 0.6); }
#endif
    fragColor = vec4(s * 0.25, 1.0);
}
