#version 330
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <legendcinema:cine.glsl>
uniform sampler2D ShadowMap;
#ifdef TEXTURED
uniform sampler2D Skin;
in vec2 vUv;
#endif
in vec4 vColor;
in vec3 vNormal;
in vec3 vWorld;
in vec3 vLocal;
out vec4 fragColor;
// ColorModulator: tint, a = how white-hot. ModelOffset: extra glow, enchantment glint, gloss added
float shadow(vec3 n) {
    vec4 q = ShadowMat * vec4(vWorld + n * 0.02, 1.0); vec3 s = q.xyz / q.w * 0.5 + 0.5;
    if (s.x < 0.0 || s.x > 1.0 || s.y < 0.0 || s.y > 1.0 || s.z > 1.0) return 1.0;
    vec2 px = 1.0 / vec2(textureSize(ShadowMap, 0)); float lit = 0.0; float turn = hash2(gl_FragCoord.xy) * 6.283;
    for (int i = 0; i < 8; i++) { float a = turn + float(i) * 2.4, r = sqrt((float(i) + 0.5) / 8.0) * 2.2; lit += step(s.z - 0.0012, texture(ShadowMap, s.xy + vec2(cos(a), sin(a)) * r * px).r); }
    vec2 e = abs(s.xy - 0.5) * 2.0; return mix(lit / 8.0, 1.0, smoothstep(0.85, 1.0, max(e.x, e.y)));
}
#ifdef EARTH
float land(vec3 d) {
    float lon = atan(d.x, d.z), lat = asin(clamp(d.y, -1.0, 1.0)), s = 0.0;
    vec3 B[12] = vec3[](vec3(-2.1, 0.7, 0.62), vec3(-1.7, 0.35, 0.4), vec3(-1.15, -0.35, 0.45), vec3(-1.0, -0.8, 0.28), vec3(0.15, 0.8, 0.35), vec3(0.25, 0.05, 0.52), vec3(0.45, -0.45, 0.33), vec3(1.2, 0.75, 0.72), vec3(1.9, 0.5, 0.5), vec3(1.6, 0.15, 0.33), vec3(2.35, -0.5, 0.36), vec3(-0.6, 1.2, 0.25));
    for (int i = 0; i < 12; i++) { vec2 q = vec2((lon - B[i].x) * 0.85, (lat - B[i].y) * 1.2) / B[i].z; s += exp(-dot(q, q)); }
    return s + (fbm3(d * 5.0) - 0.5) * 0.75;
}
#endif
#ifdef FIRM
// THE FIRMAMENT: a dome of old glass with a star map set in gold, and the waters above it. The water is HydroEngine's (its noise with a slope,
// its three waves and its foam lace, from water.fsh), seen from below through the glass; a blow runs through it in rings.
// ColorModulator: how far it is cracked (m), how far it shows (m), glimmer; a: seconds since the blow
vec3 noised(vec2 p) {
    vec2 i = floor(p), f = fract(p), u = f * f * f * (f * (f * 6.0 - 15.0) + 10.0), du = 30.0 * f * f * (f * (f - 2.0) + 1.0);
    float a = hash2(i), b = hash2(i + vec2(1, 0)), c = hash2(i + vec2(0, 1)), d = hash2(i + vec2(1, 1));
    return vec3(a + (b - a) * u.x + (c - a) * u.y + (a - b - c + d) * u.x * u.y, du * (vec2(b - a, c - a) + (a - b - c + d) * u.yx));
}
vec2 waves(vec2 p, float t) { vec2 s = noised(p * 0.75 + vec2(t * 0.16, t * 0.11)).yz * 0.050; s += noised(p * 1.7 + vec2(-t * 0.24, t * 0.19)).yz * 0.042; s += noised(mat2(0.8, 0.6, -0.6, 0.8) * p * 3.9 + vec2(t * 0.42, -t * 0.35)).yz * 0.026; return s; }
float lace(vec2 p, float t) { float a = noised(p * 6.0 + vec2(t * 0.4, -t * 0.3)).x, b = noised(p * 14.0 - vec2(t * 0.5, t * 0.6)).x, c = noised(p * 31.0 + t).x; return (1.0 - abs(a * 2.0 - 1.0)) * 0.42 + (1.0 - abs(b * 2.0 - 1.0)) * 0.36 + c * 0.22; }
vec2 rnd2(vec2 i) { return vec2(hash2(i), hash2(i + 41.7)); }
float seg(vec2 p, vec2 a, vec2 b) { vec2 d = b - a; return length(p - a - d * clamp(dot(p - a, d) / dot(d, d), 0.0, 1.0)); }
void main() {
    float cracked = ColorModulator.r, shows = ColorModulator.g, glim = ColorModulator.b, age = ColorModulator.a, t = CamPos.w; vec2 p = vLocal.xz; float r = length(p), px = max(length(fwidth(p)), 0.002); vec3 V = normalize(CamPos.xyz - vWorld); bool above = dot(normalize(vNormal), V) < 0.0;
    float front = shows, on = smoothstep(front, front - 2.0 - front * 0.18, r), rim = exp(-abs(r - front) / (0.35 + front * 0.03)) * step(0.01, front);
    // the blow, running out through the water in rings
    float w = age * 17.0, ring = age > 0.0 ? sin((r - w) * 1.5) * exp(-pow((r - w * 0.72) / (4.0 + age * 5.0), 2.0)) * exp(-age * 0.55) : 0.0; vec2 dir = p / max(r, 0.01);
    vec2 sl = waves(p * 0.55, t) * 1.7 + dir * ring * 0.42; vec3 N = normalize(vec3(sl.x, above ? 1.0 : -1.0, sl.y)); float nv = clamp(dot(N, V), 0.0, 1.0), fres = 0.04 + 0.96 * pow(1.0 - nv, 4.0);
    // light on three depths of moving water behind the glass
    vec2 ray = -V.xz / max(abs(V.y), 0.12); float fade = 1.0 / (1.0 + px * 7.0), c1 = 0.0; for (int k = 0; k < 3; k++) { float d = 1.2 + float(k) * 3.4; vec2 q = p + ray * d + sl * d * 1.6; float a = noised(q * 0.55 + t * 0.10).x, b = noised(q * 0.62 - t * 0.13 + 7.0).x; c1 += pow(1.0 - abs(a - b), 9.0) * (0.55 - 0.13 * float(k)); }
    float deep = noised((p + ray * 20.0) * 0.045 + t * 0.03).x; vec3 water = mix(vec3(0.005, 0.035, 0.10), vec3(0.015, 0.16, 0.26), deep) + vec3(0.10, 0.52, 0.66) * c1 * (0.35 + 0.65 * fade) * 0.55; water += vec3(0.5, 0.8, 0.9) * max(ring, 0.0) * 0.5;
    // the star map: circles, lines from the middle, stars joined up
    float gold = 0.0, an = atan(p.y, p.x); for (int k = 1; k < 7; k++) { float R = 5.5 * pow(1.9, float(k)) - 4.0; gold = max(gold, smoothstep(0.05 + R * 0.0012 + px, 0.0, abs(r - R) - 0.03)); }
    float sp = abs(fract(an / 6.2831853 * 12.0) - 0.5) * 2.0; gold = max(gold, smoothstep(px * 1.2 + 0.05, 0.0, (1.0 - sp) * 0.2618 * r - 0.02) * step(6.45, r) * 0.7); float tick = abs(fract(an / 6.2831853 * 72.0) - 0.5) * 2.0; gold = max(gold, smoothstep(px + 0.05, 0.0, (1.0 - tick) * 0.0436 * r) * step(abs(r - 15.0), 0.75));
    float cell = r < 60.0 ? 7.0 : 26.0; vec2 g = floor(p / cell); float star = 0.0; for (int y = -1; y < 2; y++) for (int x = -1; x < 2; x++) { vec2 i = g + vec2(x, y), a = (i + 0.15 + 0.7 * rnd2(i)) * cell, j = i + (hash2(i + 9.3) > 0.5 ? vec2(1, 0) : vec2(0, 1)), b = (j + 0.15 + 0.7 * rnd2(j)) * cell; if (hash2(i + 3.1) > 0.34) gold = max(gold, smoothstep(px * 1.2 + 0.04, 0.0, seg(p, a, b) - 0.012) * 0.75); float e = length(p - a), s4 = abs(p.x - a.x) * abs(p.y - a.y); star += smoothstep(0.20 + px, 0.05, e) + exp(-e * 2.2 / cell * 7.0) * 0.30 + smoothstep(0.02, 0.0, s4) * smoothstep(0.9, 0.0, e) * 0.6; }
    // broken: a web of cracks round the blow
    float cr = 0.0; if (cracked > 0.0 && r < cracked * 1.4) { vec2 u = vec2(an / 6.2831853 * 14.0, log(r + 0.35) * 3.6); vec2 ui = floor(u), uf = fract(u); float m1 = 9.0, m2 = 9.0; vec2 n1 = vec2(0); for (int y = -1; y < 2; y++) for (int x = -1; x < 2; x++) { vec2 o = vec2(x, y), id = vec2(mod(ui.x + o.x + 14.0, 14.0), ui.y + o.y); vec2 q = o + 0.1 + 0.8 * rnd2(id) - uf; float dd = dot(q, q); if (dd < m1) { m2 = m1; m1 = dd; n1 = id; } else if (dd < m2) m2 = dd; }
        float edge = (sqrt(m2) - sqrt(m1)) * (r + 0.35) * 0.30, reach = cracked * (0.55 + 0.75 * hash2(vec2(floor(u.x), 5.0))); cr = smoothstep(0.007 + px * 1.1 + 0.006 * r, 0.0, edge) * (above ? 0.6 : 1.0) * smoothstep(reach, reach * 0.7, r); water = mix(water, vec3(0.55, 0.85, 0.95) * (0.3 + 0.7 * hash2(n1)), 0.30 * smoothstep(reach * 0.6, 0.0, r)); }
    vec3 H = normalize(SunDir.xyz * vec3(1, sign(V.y) * sign(SunDir.y), 1) + V); float spec = pow(max(dot(N, H), 0.0), 220.0) * 2.5; vec3 au = vec3(1.0, 0.66, 0.22);
    vec3 col = water + vec3(0.16, 0.30, 0.42) * fres + au * gold * (0.42 + 0.5 * glim) + vec3(1.0, 0.80, 0.45) * star * 0.8 + spec + vec3(0.92, 0.98, 1.0) * cr * 2.4 + vec3(0.5, 0.85, 1.0) * rim * 2.2; col += vec3(0.7, 0.95, 1.0) * exp(-r * 0.5) * exp(-age * 1.4) * step(0.0001, age) * 3.0;
    float body = above ? 0.16 + 0.35 * fres : 0.62 + 0.30 * fres, al = on * clamp(body + gold * 0.8 + star * 0.6 + cr + max(ring, 0.0) * 0.3, 0.0, 0.97); al = max(al, clamp(rim * 0.9, 0.0, 1.0)); al = max(al, glim * 0.10 * (fres * 4.0 + c1) * step(0.001, glim)); al *= smoothstep(560.0, 380.0, r);
    fragColor = vec4(tone(col), al);
}
#else
void main() {
    vec4 c = vColor;
#ifdef TEXTURED
    vec4 t = texture(Skin, vUv); if (t.a < 0.1) discard; c = vec4(t.rgb * c.rgb, c.a);
#endif
    float a = c.a * 255.0, glow = a > 127.5 ? (a - 127.0) / 128.0 : 0.0, gloss = clamp((a > 127.5 ? 0.35 : a / 127.0) + ModelOffset.z, 0.0, 1.0);
    vec3 alb = pow(c.rgb, vec3(2.2)) * ColorModulator.rgb, N = normalize(vNormal), V = normalize(CamPos.xyz - vWorld); if (dot(N, V) < 0.0) N = -N;
#ifdef EARTH
    vec3 d = normalize(vLocal); float la = land(d), is = smoothstep(0.58, 0.64, la), hi = fbm3(d * 14.0); float ice = smoothstep(1.12, 1.22, abs(asin(d.y)) + (hi - 0.5) * 0.4);
    alb = mix(mix(vec3(0.008, 0.045, 0.16), vec3(0.02, 0.14, 0.24), smoothstep(0.35, 0.6, la)), mix(vec3(0.05, 0.16, 0.035), vec3(0.32, 0.23, 0.11), smoothstep(0.35, 0.7, hi)), is); alb = mix(alb, vec3(0.8, 0.87, 0.95), ice);
    float cl = smoothstep(0.57, 0.80, fbm3(d * vec3(4.0, 7.5, 4.0) + vec3(CamPos.w * 0.012, 0.0, 3.0)) + 0.18 * (fbm3(d * 17.0) - 0.5)); gloss = (1.0 - is) * (1.0 - cl) * 0.6; alb = mix(alb, vec3(0.86), cl);
    float day = smoothstep(-0.12, 0.22, dot(N, SunDir.xyz)); vec3 city = vec3(1.0, 0.62, 0.22) * is * (1.0 - cl) * (1.0 - day) * smoothstep(0.62, 0.8, vnoise3(d * 70.0)) * 1.6;
#endif
    float hemi = N.y * 0.5 + 0.5, nl = max(dot(N, SunDir.xyz), 0.0), sh = nl > 0.0 ? mix(1.0, shadow(N), SunDir.w) : 1.0, nv = max(dot(N, V), 0.0);
    vec3 H = normalize(SunDir.xyz + V), R = reflect(-V, N), light = mix(GroundCol.rgb, SkyCol.rgb, hemi) + SunCol.rgb * nl * sh; float pw = mix(6.0, 140.0, gloss * gloss), kf = 0.04 + 0.5 * gloss * gloss;
    vec3 spec = SunCol.rgb * sh * pow(max(dot(N, H), 0.0), pw) * kf * (1.0 + gloss * 4.0) * step(0.001, nl);
    vec4 LP[2] = vec4[](L0Pos, L1Pos); vec4 LC[2] = vec4[](L0Col, L1Col);
    for (int i = 0; i < 2; i++) { vec3 l = LP[i].xyz - vWorld; float dd = dot(l, l), r = LP[i].w; if (r <= 0.0) continue; float at = 1.0 / (1.0 + dd / (r * r) * 6.0); at *= at * 1.4; l /= sqrt(dd); float wrap = max((dot(N, l) + 0.25) / 1.25, 0.0); light += LC[i].rgb * at * wrap; spec += LC[i].rgb * at * pow(max(dot(N, normalize(l + V)), 0.0), pw) * kf * (1.0 + gloss * 3.0); }
    float fr = pow(1.0 - nv, 4.0); vec3 env = mix(GroundCol.rgb, SkyCol.rgb, smoothstep(-0.25, 0.45, R.y)) * (0.6 + 0.8 * smoothstep(0.35, 0.95, sin(R.x * 5.0 + R.y * 7.0) * 0.5 + 0.5));
    vec3 col = alb * light + spec * mix(vec3(1.0), alb * 2.2, gloss * 0.6) + env * gloss * gloss * mix(0.22, 1.0, fr) * mix(vec3(1.0), alb * 2.5, 0.65) + SkyCol.rgb * fr * 0.30;
#ifdef EARTH
    col = col * 0.27 + city; float rim = pow(1.0 - nv, 2.6); col += vec3(0.18, 0.46, 1.0) * rim * (0.08 + 1.7 * day);
#endif
#ifdef TEXTURED
    if (ModelOffset.y > 0.0) { vec2 g = vLocal.xy * 3.0 + vec2(vLocal.z * 2.0, 0.0); float b = pow(sin(g.x * 4.0 + g.y * 5.0 + CamPos.w * 2.6) * 0.5 + 0.5, 5.0) + 0.25 * pow(sin(g.x * -2.0 + g.y * 3.0 + CamPos.w * 1.7) * 0.5 + 0.5, 7.0); col += vec3(0.34, 0.10, 0.80) * b * ModelOffset.y * 0.34; glow += b * ModelOffset.y * 0.16; }
#endif
    col += alb * glow * 2.6 + alb * ModelOffset.x * 2.6; glow = max(glow, ModelOffset.x); col = mix(col, ColorModulator.rgb * (0.55 + 2.6 * dot(c.rgb, vec3(0.3, 0.55, 0.15))) * (0.75 + 0.5 * hemi), ColorModulator.a); glow = max(glow, ColorModulator.a * 0.45);
    float dist = length(CamPos.xyz - vWorld), f = 1.0 - exp(-dist * FogCol.w); col = mix(col, FogCol.rgb, f); glow *= 1.0 - f * 0.7;
#ifdef GLASS
    float ga = clamp(0.03 + 0.70 * pow(1.0 - nv, 3.0) + dot(spec, vec3(0.2)), 0.0, 0.85); fragColor = vec4(tone(mix(vec3(0.15, 0.3, 0.5), env * 1.3, 0.6) + spec), ga);
#else
    fragColor = vec4(tone(col), clamp(glow, 0.0, 1.0));
#endif
}
#endif
