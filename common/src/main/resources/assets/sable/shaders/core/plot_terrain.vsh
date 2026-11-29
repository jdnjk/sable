#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:sample_lightmap.glsl>
#include <minecraft:terrainglobals.glsl>
#ifndef MULTIDRAW_TERRAIN
    #include <minecraft:chunksection.glsl>
#endif

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV2;
#ifdef MULTIDRAW_TERRAIN
layout(location = 4) in ivec3 ChunkPosition;
layout(location = 5) in float ChunkVisibility;
#endif

#if !defined(OIT_ALPHA_ONLY) && !defined(SABLE_SHADOW_MAP)
uniform sampler2D Sampler2;
#ifdef SABLE_PLOT
layout(std140) uniform SablePlotFaceLighting {
    vec4 FaceBrightness[2];
};
#endif
#endif

#ifdef SABLE_SKY_SHADOW
uniform sampler2D SableShadowSampler;
layout(std140) uniform SableShadowProjection {
    mat4 ShadowClipFromView;
};

float skyVisibility(vec4 viewPos) {
    vec3 clip = (ShadowClipFromView * viewPos).xyz;
    vec2 uv = clip.xy * 0.5 + 0.5;
    if (any(lessThan(uv, vec2(0))) || any(greaterThan(uv, vec2(1))) || clip.z <= 0.0 || clip.z >= 1.0) {
        return 1.0;
    }
    vec2 texel = 1.0 / vec2(textureSize(SableShadowSampler, 0));
    float obscured = 0.0;
    for (int x = -1; x <= 1; ++x) {
        for (int y = -1; y <= 1; ++y) {
            float blocker = texture(SableShadowSampler, uv + vec2(x, y) * texel).r;
            obscured += smoothstep(0.008, 0.07, blocker - clip.z);
        }
    }
    return 1.0 - (obscured / 9.0) * 0.65;
}
#endif

layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
layout(location = 2) out vec4 vertexColor;
layout(location = 3) out vec2 texCoord0;
layout(location = 4) out float chunkVisibility;

void main() {
    vec3 pos = Position + (ChunkPosition - CameraBlockPos) + CameraOffset;
    vec4 viewPos = ModelViewMat * vec4(pos, 1.0);
    gl_Position = ProjMat * viewPos;
    sphericalVertexDistance = fog_spherical_distance(viewPos.xyz);
    cylindricalVertexDistance = fog_cylindrical_distance(pos);
    vertexColor = Color;
    #if !defined(OIT_ALPHA_ONLY) && !defined(SABLE_SHADOW_MAP)
    ivec2 light = UV2;
    #ifdef SABLE_PLOT
    int face = (light.x >> 8) & 7;
    light.x &= 255;
    vertexColor.rgb *= FaceBrightness[face >> 2][face & 3];
    #endif
    #ifdef SABLE_SKY_SHADOW
    light.y = int(float(light.y) * skyVisibility(viewPos));
    #endif
    vertexColor *= sample_lightmap(Sampler2, light);
    #endif
    texCoord0 = UV0;
    chunkVisibility = ChunkVisibility;
}
