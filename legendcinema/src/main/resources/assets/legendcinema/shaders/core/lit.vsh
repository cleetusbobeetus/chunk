#version 330
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <legendcinema:cine.glsl>
in vec3 Position;
in vec4 Color;
#ifdef TEXTURED
in vec2 UV0;
out vec2 vUv;
#endif
in vec3 Normal;
out vec4 vColor;
out vec3 vNormal;
out vec3 vWorld;
out vec3 vLocal;
void main() {
    vec3 p = Position;
    if (LineWidth > 0.5) { float h = hash2(floor(p.xz * 0.9)); p.y += abs(sin(CamPos.w * 7.3304 + h * 2.4)) * LineWidth * (0.35 + 0.65 * h); }  // the crowd jumps on the beat (7.33 = pi / one beat)
    vec4 w = ModelViewMat * vec4(p, 1.0);
    vWorld = w.xyz; vLocal = Position; vNormal = mat3(ModelViewMat) * Normal; vColor = Color;
#ifdef TEXTURED
    vUv = UV0;
#endif
#ifdef SHADOW
    gl_Position = ShadowMat * w;
#else
    gl_Position = ViewProj * w;
#endif
}
