package com.anjo.spacetraders.ui

private const val NOISE = """
float hash(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}
float noise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + float2(1, 0)), f.x), mix(hash(i + float2(0, 1)), hash(i + float2(1, 1)), f.x), f.y);
}
float fbm(float2 p) {
    float total = 0.0;
    float weight = 0.5;
    for (int i = 0; i < 5; i++) {
        total += weight * noise(p);
        p = p * 2.03 + 17.1;
        weight *= 0.5;
    }
    return total;
}
"""

val NebulaProgram =
    ShaderProgram(
        """
uniform float2 size;
$NOISE
half4 main(float2 p) {
    float2 q = p / size.y * 2.2;
    float2 warp = float2(fbm(q + 3.1), fbm(q + 8.7));
    float cloud = smoothstep(0.42, 0.95, fbm(q * 1.2 + warp * 1.6));
    float dust = smoothstep(0.35, 0.8, fbm(q * 2.6 + warp * 2.0 + 20.0));
    float hue = fbm(q * 0.7 + 40.0);
    float3 color = mix(float3(0.10, 0.22, 0.55), float3(0.62, 0.12, 0.50), smoothstep(0.35, 0.6, hue));
    color = mix(color, float3(0.80, 0.36, 0.12), smoothstep(0.56, 0.75, hue));
    float3 light = color * cloud * (1.0 - 0.7 * dust) * 0.75 + float3(0.012, 0.010, 0.030);
    return half4(half3(light), 1.0);
}
""",
    )

val PlanetProgram =
    ShaderProgram(
        """
uniform float2 center;
uniform float radius;
uniform float3 base;
uniform float3 second;
uniform float3 light;
uniform float time;
uniform float seed;
uniform float surface;
$NOISE
half4 main(float2 p) {
    float2 q = (p - center) / radius;
    float d = length(q);
    float2 way = q / max(d, 0.001);
    float3 l = normalize(light);
    if (surface > 3.5) d *= 1.0 + 0.55 * (fbm(way * 1.4 + seed) - 0.35);
    float inside = 1.0 - smoothstep(1.0 - 2.0 / radius, 1.0, d);
    float air = (surface > 3.5 || surface < 0.5) ? 0.25 : 0.75;
    float halo = exp(-max(d - 1.0, 0.0) * 14.0) * air * clamp(dot(way, l.xy) + 0.45, 0.0, 1.0) * (1.0 - inside);
    halo *= 1.0 - smoothstep(1.15, 1.3, d);
    float3 glow = mix(base, float3(0.6, 0.8, 1.0), 0.4) * halo;
    if (inside <= 0.0) return half4(half3(glow), halo);

    d = min(d, 1.0);
    float3 n = float3(way * d, sqrt(max(1.0 - d * d, 0.0)));
    float2 map = float2(atan(n.x, n.z) + time * 0.07, asin(clamp(n.y, -1.0, 1.0)) * 1.3) + seed;
    float height = fbm(map * 1.9);
    float3 color;
    float3 own = float3(0.0);
    float gloss = 0.0;
    if (surface < 0.5 || surface > 3.5) {
        float pits = smoothstep(0.55, 0.75, noise(map * 5.0)) * 0.35;
        color = mix(base * 0.35, base * 1.15, smoothstep(0.25, 0.75, height)) * (1.0 - pits);
    } else if (surface < 1.5) {
        float bands = n.y * 7.0 + (fbm(map * float2(1.2, 2.4)) - 0.5) * 3.2;
        color = mix(base, second, 0.5 + 0.5 * sin(bands + seed));
        color *= 0.8 + 0.4 * fbm(map * float2(1.5, 7.0));
    } else if (surface < 2.5) {
        float land = smoothstep(0.47, 0.51, height);
        color = mix(float3(0.04, 0.16, 0.42) + height * 0.25, mix(second, base, fbm(map * 5.0)), land);
        gloss = 1.0 - land;
        color = mix(color, float3(0.95), smoothstep(1.15, 1.4, abs(n.y) + height * 0.6));
        float clouds = smoothstep(0.5, 0.75, fbm(map * float2(2.0, 3.4) + float2(time * 0.03, 9.0)));
        color = mix(color, float3(1.0), clouds * 0.8);
    } else {
        float crack = pow(1.0 - abs(2.0 * height - 0.95), 9.0);
        color = float3(0.16, 0.10, 0.09) + height * 0.12;
        own = mix(base, float3(1.0, 0.75, 0.2), crack) * crack * (0.9 + 0.2 * sin(time * 1.3 + height * 20.0));
    }
    float day = clamp(dot(n, l), 0.0, 1.0);
    float3 shine = float3(1.0) * pow(clamp(dot(reflect(-l, n), float3(0, 0, 1)), 0.0, 1.0), 24.0) * gloss * 0.6;
    float rim = pow(1.0 - n.z, 3.0) * air * (day + 0.08);
    float3 lit = color * (day * 1.15 + 0.13) + shine + own + mix(base, float3(0.6, 0.8, 1.0), 0.5) * rim;
    float alpha = inside + halo;
    return half4(half3(clamp(lit, 0.0, 1.0) * inside + glow), clamp(alpha, 0.0, 1.0));
}
""",
    )

val StarProgram =
    ShaderProgram(
        """
uniform float2 center;
uniform float radius;
uniform float3 base;
uniform float time;
$NOISE
half4 main(float2 p) {
    float2 q = (p - center) / radius;
    float d = length(q);
    float2 way = q / max(d, 0.001);
    float grain = fbm(q * 3.0 + float2(time * 0.12, -time * 0.08));
    float disc = 1.0 - smoothstep(0.94, 1.0, d);
    float3 body = mix(base, float3(1.0), clamp(1.15 - d * 0.75 + (grain - 0.5) * 0.9, 0.0, 1.0));
    float rays = fbm(way * 2.6 + float2(time * 0.10, time * 0.07)) * 0.9 + fbm(way * 7.0 - time * 0.15) * 0.5;
    float corona = pow(clamp(1.0 - (d - 0.9) / 3.0, 0.0, 1.0), 3.2) * (0.35 + rays);
    corona = clamp(corona, 0.0, 1.0) * (1.0 - disc);
    return half4(half3(body * disc + mix(base, float3(1.0), corona * 0.35) * corona), clamp(disc + corona, 0.0, 1.0));
}
""",
    )
