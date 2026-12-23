#version 330
#moj_import <legendcinema:cine.glsl>
in vec4 vColor;
in vec2 vUv;
flat in int vKind;
flat in float vSeed;
in float vAge;
out vec4 fragColor;
vec3 fire(float h) { return mix(mix(vec3(0.55, 0.06, 0.01), vec3(1.0, 0.42, 0.05), smoothstep(0.1, 0.5, h)), vec3(1.0, 0.93, 0.62), smoothstep(0.5, 1.0, h)); }
void main() {
    float r = length(vUv); vec4 o = vec4(0.0);
#ifdef ADDITIVE
    if (r > 1.0 && vKind != 6) discard; float a = vColor.a;
    if (vKind == 1) { float f = 1.0 - r; o = vec4(vColor.rgb * f * f * a, f * f * a * 0.5); }
    else if (vKind == 2) { float f = exp(-r * r * 9.0) + 0.55 * exp(-abs(vUv.x) * 22.0) * (1.0 - abs(vUv.y)) + 0.55 * exp(-abs(vUv.y) * 22.0) * (1.0 - abs(vUv.x)); f *= smoothstep(1.0, 0.7, r); o = vec4(mix(vColor.rgb, vec3(1.0), exp(-r * r * 26.0)) * f * a, f * a); }
    else if (vKind == 3) { float f = smoothstep(0.62, 0.90, r) * smoothstep(1.0, 0.93, r); f *= 0.75 + 0.5 * vnoise2(vec2(atan(vUv.y, vUv.x) * 5.0 + vSeed * 20.0, vAge * 6.0)); o = vec4(vColor.rgb * f * a, f * a * 0.7); }
    else if (vKind == 4) { float n = fbm3(vec3(vUv * 1.7 + vSeed * 13.0, vAge * 3.0 + vSeed * 7.0)), f = smoothstep(1.0, 0.1, r + (n - 0.5) * 1.1); o = vec4(fire(f * (1.15 - vAge)) * vColor.rgb * f * a, f * a * 0.8); }
    else if (vKind == 6) { float x = abs(vUv.x), f = exp(-x * x * 7.0) * smoothstep(1.0, 0.7, x), c = exp(-x * x * 90.0); f *= 0.85 + 0.3 * vnoise2(vec2(vUv.y * 9.0 - CamPos.w * 14.0, vSeed * 9.0)); o = vec4((vColor.rgb * f + vec3(1.0) * c * a) * a, (f + c) * a); }
#else
    if (vKind == 7) { o = vec4(vColor.rgb * (0.75 + 0.25 * vSeed), vColor.a); }
    else if (r > 1.0) discard;
    else if (vKind == 5) { o = vec4(vColor.rgb, vColor.a * smoothstep(1.0, 0.35, r)); }
    else {
        vec3 p = vec3(vUv * 1.45 + vSeed * 17.0, vAge * 1.3 + vSeed * 5.0); float n = fbm3(p), n2 = fbm3(p + vec3(0.16, 0.24, 0.0)), d = smoothstep(1.02, 0.42, r + (n - 0.46) * 1.05) * smoothstep(1.0, 0.78, r);
        float lit = clamp(0.84 + (n - n2) * 1.7 + vUv.y * 0.24 + vUv.x * SunDir.x * 0.16, 0.38, 1.3); vec3 c = vColor.rgb * lit;
        if (vKind == 8) { float h = clamp((1.0 - vAge * 1.25) + (n - 0.52) * 1.5 - r * 0.25, 0.0, 1.0); c = mix(c, fire(h) * 1.15, smoothstep(0.08, 0.42, h)); }
        o = vec4(c, d * vColor.a);
    }
    o.rgb *= o.a;
#endif
    fragColor = o;
}
