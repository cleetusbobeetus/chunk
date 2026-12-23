#version 330
#moj_import <legendcinema:cine.glsl>
in vec2 texCoord;
out vec4 fragColor;
float stars(vec3 d, float n, float cut) { vec3 g = d * n, i = floor(g); float h = hash1(i); if (h < cut) return 0.0; vec3 c = i + 0.5 + (vec3(hash1(i + 3.1), hash1(i + 9.7), hash1(i + 5.3)) - 0.5) * 0.6; float r = length(g - c); return smoothstep(0.34, 0.0, r) * (0.35 + 0.65 * fract(h * 91.7)) * (0.75 + 0.25 * sin(CamPos.w * 3.0 + h * 400.0)); }
vec3 day(vec3 d) {
    float h = max(d.y, 0.0), s = max(dot(d, SunDir.xyz), 0.0); vec3 c = mix(vec3(0.62, 0.80, 0.98), vec3(0.055, 0.21, 0.62), pow(h, 0.5)); if (d.y < 0.0) c = mix(c, vec3(0.42, 0.50, 0.58), smoothstep(0.0, -0.25, d.y));
    if (d.y > 0.02) { vec2 q = d.xz / (d.y + 0.12); float n = smoothstep(0.50, 0.80, fbm2(q * 1.1 + CamPos.w * 0.02) + 0.18 * (fbm2(q * 4.2) - 0.5)); c = mix(c, vec3(1.0, 0.98, 0.95) * (0.75 + 0.25 * fbm2(q * 2.3)), n * smoothstep(0.02, 0.25, d.y) * 0.9); }
    return c + vec3(1.0, 0.85, 0.6) * (pow(s, 8.0) * 0.22 + pow(s, 90.0) * 0.5 + smoothstep(0.9992, 0.9996, s) * 3.0);
}
vec3 space(vec3 d) {
    float band = exp(-pow(dot(d, normalize(vec3(0.35, 0.8, -0.45))) * 3.0, 2.0)), n = fbm3(d * 4.0 + 2.0), s = max(dot(d, SunDir.xyz), 0.0);
    vec3 c = vec3(0.002, 0.003, 0.010) + band * (vec3(0.05, 0.035, 0.10) * n * n * 2.6 + vec3(0.02, 0.045, 0.09) * fbm3(d * 9.0)) + vec3(0.12, 0.02, 0.10) * pow(fbm3(d * 2.2 + 11.0), 4.0);
    c += vec3(0.8, 0.9, 1.0) * (stars(d, 90.0, 0.985) + stars(d, 160.0, 0.988) * 0.6 + band * stars(d, 220.0, 0.97) * 0.4);
    return c + vec3(1.0, 0.88, 0.7) * (pow(s, 24.0) * 0.16 + pow(s, 300.0) * 1.0 + smoothstep(0.9988, 0.9993, s) * 6.0);
}
vec3 night(vec3 d) {
    float h = max(d.y, 0.0); vec3 c = mix(vec3(0.045, 0.075, 0.17), vec3(0.006, 0.012, 0.045), pow(h, 0.45)); c += vec3(0.8, 0.9, 1.0) * (stars(d, 90.0, 0.982) + 0.6 * stars(d, 150.0, 0.985)) * smoothstep(0.0, 0.2, d.y);
    if (d.y > 0.03) { vec2 q = d.xz / (d.y + 0.25); float w = CamPos.w * 0.16; for (int k = 0; k < 3; k++) { float f = float(k), x = q.x * 0.9 + 0.5 * sin(q.y * 1.3 + w + f * 2.1) + 0.18 * sin(q.y * 4.0 - w * 1.7), e = abs(x - (f - 1.0) * 1.1); float ray = 0.55 + 0.45 * vnoise2(vec2(q.y * 9.0 + f * 7.0, w * 2.0)); c += mix(vec3(0.05, 0.85, 0.42), vec3(0.45, 0.16, 0.85), smoothstep(0.0, 0.5, e) * 0.8) * exp(-e * 5.0) * ray * 0.34 * smoothstep(0.03, 0.3, d.y) * smoothstep(1.0, 0.45, d.y); } }
    vec3 m = normalize(vec3(-0.12, 0.40, -0.91)); float r = acos(clamp(dot(d, m), -1.0, 1.0)), R = Sky.z; if (r < R) { vec3 u = normalize(cross(vec3(0, 1, 0), m)), v = cross(m, u); vec2 p = vec2(dot(d, u), dot(d, v)) / R; float z = sqrt(max(0.0, 1.0 - dot(p, p))), cr = fbm3(vec3(p, z) * 2.6 + 4.0), pit = smoothstep(0.62, 0.72, vnoise3(vec3(p, z) * 6.0)); c = vec3(1.0, 0.95, 0.84) * (0.55 + 0.75 * cr - 0.22 * pit) * (0.75 + 0.25 * z); } else c += vec3(0.75, 0.80, 0.95) * (exp(-(r - R) * 14.0) * 0.42 + exp(-(r - R) * 3.5) * 0.10);
    return c;
}
vec3 theend(vec3 d) {
    float n = fbm3(d * 3.0 + vec3(0.0, CamPos.w * 0.05, 0.0)), s = vnoise3(floor(d * 110.0)); vec3 c = mix(vec3(0.012, 0.007, 0.022), vec3(0.075, 0.035, 0.12), n * n * 1.6); c += vec3(0.24, 0.12, 0.36) * pow(max(0.0, 1.0 - abs(d.y) * 2.2), 2.0) * 0.35;
    float a = atan(d.z, d.x), r = length(d.xz) / (abs(d.y) + 0.25); c += vec3(0.42, 0.16, 0.75) * pow(fbm2(vec2(a * 2.0 + r * 1.2 - CamPos.w * 0.15, r * 2.0)), 3.0) * 0.55 * step(0.0, d.y);
    return c + vec3(0.7, 0.5, 1.0) * stars(d, 80.0, 0.988) * 0.8 + vec3(0.03, 0.02, 0.05) * step(0.8, s);
}
void main() {
    vec4 q = InvViewProj * vec4(texCoord * 2.0 - 1.0, 1.0, 1.0); vec3 d = normalize(q.xyz / q.w - CamPos.xyz), c; int m = int(Sky.x + 0.5);
    if (m == 0) c = FogCol.rgb; else if (m == 1) c = day(d); else if (m == 2) c = space(d); else if (m == 3) c = night(d); else if (m == 4) c = theend(d); else c = mix(day(d), space(d), Sky.y);
    float g = smoothstep(1.0, 2.5, max(c.r, max(c.g, c.b))); fragColor = vec4(tone(c), g);
}
