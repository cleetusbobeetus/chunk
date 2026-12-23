#version 330
uniform sampler2D Src;
in vec2 texCoord;
out vec4 fragColor;
void main() {
    vec2 px = 1.0 / vec2(textureSize(Src, 0));
#ifdef ACROSS
    vec2 d = vec2(px.x, 0.0);
#else
    vec2 d = vec2(0.0, px.y);
#endif
    vec3 s = texture(Src, texCoord).rgb * 0.18; float W[4] = float[](0.16, 0.12, 0.08, 0.05); for (int i = 0; i < 4; i++) { float o = float(i + 1) * 1.6; s += (texture(Src, texCoord + d * o).rgb + texture(Src, texCoord - d * o).rgb) * W[i]; }
    fragColor = vec4(s, 1.0);
}
