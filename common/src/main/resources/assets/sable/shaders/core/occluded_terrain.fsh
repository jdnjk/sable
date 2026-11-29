#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>
#include <minecraft:texture_sampling.glsl>
#include <minecraft:oit.glsl>
#include <minecraft:terrainglobals.glsl>

uniform sampler2D Sampler0;
uniform sampler2D SableCloseSampler;
uniform sampler2D SableFarSampler;

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec4 vertexColor;
layout(location = 3) in vec2 texCoord0;
layout(location = 4) in float chunkVisibility;

#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 fragColor;
#endif

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    float entryDepth = texelFetch(SableCloseSampler, pixel, 0).r;
    float exitDepth = texelFetch(SableFarSampler, pixel, 0).r;
    // Terrain uses reverse Z. A depth of zero in the exit mask means no intersection.
    if (gl_FragCoord.z < entryDepth && gl_FragCoord.z > exitDepth && exitDepth > 0.0) discard;

    vec2 texel = 1.0 / TextureSize;
    vec4 color = (UseRgss == 1 ? sampleRGSS(Sampler0, texCoord0, texel) : sampleNearest(Sampler0, texCoord0, texel)) * vertexColor;
    #ifndef OIT_ALPHA_ONLY
    color = mix(FogColor * vec4(1, 1, 1, color.a), color, chunkVisibility);
    #endif
    #ifdef ALPHA_CUTOUT
    if (color.a < ALPHA_CUTOUT) discard;
    #endif

    #ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
    #else
    #ifdef OIT_ACCUMULATE
    color = sampleColorForAccumulation(color);
    vec4 fogColor = vec4(FogColor.rgb * color.a, FogColor.a);
    #else
    vec4 fogColor = FogColor;
    #endif
    fragColor = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart,
                         FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, fogColor);
    #endif
}
