#version 330
layout(std140) uniform Cine {
    mat4 ViewProj;
    mat4 ShadowMat;
    mat4 InvViewProj;
    vec4 CamPos;      // w: seconds
    vec4 SunDir;      // w: how dark a shadow is
    vec4 SunCol;
    vec4 SkyCol;
    vec4 GroundCol;
    vec4 FogCol;      // w: density
    vec4 L0Pos; vec4 L0Col;
    vec4 L1Pos; vec4 L1Col;
    vec4 Sky;         // mode, mix, sun disc / extra, exposure
    vec4 Post0;       // bloom, vignette, grain, scan lines
    vec4 Post1;       // glitch, flash, fade, night vision
    vec4 Post2;       // colour split, saturation, aspect, 1 = the picture is the real world
    vec4 FlashCol;
    vec4 Res;
};
float hash1(vec3 p) { p = fract(p * 0.3183099 + vec3(0.71, 0.113, 0.419)); p *= 17.0; return fract(p.x * p.y * p.z * (p.x + p.y + p.z)); }
float hash2(vec2 p) { vec3 q = fract(vec3(p.xyx) * 0.1031); q += dot(q, q.yzx + 33.33); return fract((q.x + q.y) * q.z); }
float vnoise3(vec3 x) {
    vec3 i = floor(x), f = fract(x); f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash1(i), hash1(i + vec3(1, 0, 0)), f.x), mix(hash1(i + vec3(0, 1, 0)), hash1(i + vec3(1, 1, 0)), f.x), f.y),
               mix(mix(hash1(i + vec3(0, 0, 1)), hash1(i + vec3(1, 0, 1)), f.x), mix(hash1(i + vec3(0, 1, 1)), hash1(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}
float vnoise2(vec2 x) { vec2 i = floor(x), f = fract(x); f = f * f * (3.0 - 2.0 * f); return mix(mix(hash2(i), hash2(i + vec2(1, 0)), f.x), mix(hash2(i + vec2(0, 1)), hash2(i + vec2(1, 1)), f.x), f.y); }
float fbm3(vec3 p) { return vnoise3(p) * 0.5 + vnoise3(p * 2.03 + 7.1) * 0.28 + vnoise3(p * 4.1 + 3.7) * 0.15 + vnoise3(p * 8.2) * 0.07; }
float fbm2(vec2 p) { return vnoise2(p) * 0.52 + vnoise2(p * 2.1 + 5.2) * 0.28 + vnoise2(p * 4.3 + 1.3) * 0.2; }
vec3 tone(vec3 c) { c *= Sky.w; c = (c * (2.51 * c + 0.03)) / (c * (2.43 * c + 0.59) + 0.14); return pow(clamp(c, 0.0, 1.0), vec3(1.0 / 2.2)); }
