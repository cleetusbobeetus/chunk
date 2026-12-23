#version 330
#moj_import <legendcinema:cine.glsl>
uniform sampler2D Src;
uniform sampler2D BloomA;
uniform sampler2D BloomB;
in vec2 texCoord;
out vec4 fragColor;
void main() {
    vec2 uv = texCoord, c = uv - 0.5; float t = CamPos.w;
    if (Post1.x > 0.0) { float line = floor(uv.y * 46.0), k = floor(t * 24.0), h = hash2(vec2(line, k)); if (h > 1.0 - 0.32 * Post1.x) uv.x += (hash2(vec2(line, k + 7.0)) - 0.5) * 0.14 * Post1.x; uv.y += (hash2(vec2(k, 3.0)) - 0.5) * 0.02 * Post1.x; }
    vec2 s = c * Post2.x * dot(c, c) * 4.0; vec3 q = vec3(texture(Src, uv + s).r, texture(Src, uv).g, texture(Src, uv - s).b);
    q += (texture(BloomA, uv).rgb * 0.75 + texture(BloomB, uv).rgb * 1.0) * Post0.x;
    float l = dot(q, vec3(0.3, 0.59, 0.11)); q = mix(vec3(l), q, Post2.y);
    if (Post1.w > 0.0) { float n = hash2(gl_FragCoord.xy + fract(t) * 317.0), v = pow(l, 0.75) * 1.35 + (n - 0.5) * 0.16; vec3 g = vec3(0.10, 1.0, 0.42) * v; float rr = length(c * vec2(Post2.z, 1.0)); g *= smoothstep(0.86, 0.42, rr); q = mix(q, g, Post1.w); }
    if (Post0.w > 0.0) q *= 1.0 - Post0.w * (0.5 + 0.5 * sin(texCoord.y * Res.y * 2.1)) - Post0.w * 0.5 * smoothstep(0.985, 1.0, sin(texCoord.y * 3.0 - t * 2.0));
    vec2 vv = c * vec2(min(Post2.z * 0.75, 1.3), 1.0); q *= 1.0 - Post0.y * smoothstep(0.10, 0.62, dot(vv, vv) * 1.9);
    q += (hash2(gl_FragCoord.xy + fract(t * 1.7) * 611.0) - 0.5) * Post0.z;
    q = mix(q, FlashCol.rgb, Post1.y); q *= 1.0 - Post1.z; fragColor = vec4(q, 1.0);
}
