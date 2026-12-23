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
