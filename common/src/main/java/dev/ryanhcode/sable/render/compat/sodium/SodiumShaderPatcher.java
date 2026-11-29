package dev.ryanhcode.sable.render.compat.sodium;

import com.mojang.renderpearl.api.pipeline.ShaderType;
import dev.ryanhcode.sable.Sable;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

/**
 * Adds Sable's world terrain effects to Sodium's terrain shaders.
 * <p>
 * Each effect is guarded by a define, so the patched source behaves exactly like Sodium's own until
 * {@code SableSkyLightShadows#sodiumLitPipeline} or {@code WaterOcclusionRenderer#sodiumMaskedPipeline} enable it.
 */
public final class SodiumShaderPatcher {
    private static final Identifier TERRAIN = Identifier.fromNamespaceAndPath("sodium", "blocks/block_layer_opaque");

    private static final String VERTEX_UNIFORMS = """

            #ifdef SABLE_SKY_SHADOW
            uniform sampler2D SableShadowSampler;
            layout(std140) uniform SableShadowProjection {
                mat4 ShadowClipFromView;
            };

            float sable_skyVisibility(vec4 viewPos) {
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
            """;

    private static final String VERTEX_LIGHT = """
            #ifdef SABLE_SKY_SHADOW
                _vert_tex_light_coord.y *= sable_skyVisibility(u_ModelViewMatrix * vec4(position, 1.0));
            #endif
            """;

    private static final String FRAGMENT_UNIFORMS = """

            #ifdef SABLE_WATER_MASK
            uniform sampler2D SableCloseSampler;
            uniform sampler2D SableFarSampler;
            #endif
            """;

    private static final String FRAGMENT_DISCARD = """
            #ifdef SABLE_WATER_MASK
                {
                    ivec2 sable_pixel = ivec2(gl_FragCoord.xy);
                    float sable_entryDepth = texelFetch(SableCloseSampler, sable_pixel, 0).r;
                    float sable_exitDepth = texelFetch(SableFarSampler, sable_pixel, 0).r;
                    // Terrain uses reverse Z. A depth of zero in the exit mask means no intersection.
                    if (gl_FragCoord.z < sable_entryDepth && gl_FragCoord.z > sable_exitDepth && sable_exitDepth > 0.0) discard;
                }
            #endif
            """;

    private SodiumShaderPatcher() {
    }

    public static @Nullable String patch(final Identifier id, final ShaderType type, @Nullable final String source) {
        if (source == null || !TERRAIN.equals(id)) {
            return source;
        }
        final String patched = type == ShaderType.VERTEX ? patchVertex(source) : type == ShaderType.FRAGMENT ? patchFragment(source) : source;
        if (patched == null) {
            Sable.LOGGER.warn("Failed to patch Sodium {} shader {}, sub-level terrain effects will not apply to world terrain", type, id);
            return source;
        }
        return patched;
    }

    private static @Nullable String patchVertex(final String source) {
        final String afterUniforms = insertBefore(source, "void main()", VERTEX_UNIFORMS + "\n");
        // Sky light is sampled through the light map coordinate, scale it before the light map lookup
        return afterUniforms == null ? null : insertBefore(afterUniforms, "#ifndef OIT_ALPHA_ONLY\n    v_Color", VERTEX_LIGHT);
    }

    private static @Nullable String patchFragment(final String source) {
        final String afterUniforms = insertBefore(source, "vec4 calculateFinalColor", FRAGMENT_UNIFORMS + "\n");
        if (afterUniforms == null) {
            return null;
        }
        final int main = afterUniforms.indexOf("void main()");
        final int body = main < 0 ? -1 : afterUniforms.indexOf('{', main);
        if (body < 0) {
            return null;
        }
        return afterUniforms.substring(0, body + 1) + "\n" + FRAGMENT_DISCARD + afterUniforms.substring(body + 1);
    }

    private static @Nullable String insertBefore(final String source, final String anchor, final String insertion) {
        final int index = source.indexOf(anchor);
        if (index < 0) {
            return null;
        }
        return source.substring(0, index) + insertion + source.substring(index);
    }
}
