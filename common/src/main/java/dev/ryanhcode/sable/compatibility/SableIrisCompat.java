package dev.ryanhcode.sable.compatibility;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import foundry.veil.Veil;
import net.irisshaders.iris.api.v0.IrisApi;
import net.irisshaders.iris.pipeline.IrisPipelines;

/**
 * Iris compatibility for Sable's derived terrain pipelines.
 * <p>
 * Iris resolves shader pack programs by {@link RenderPipeline} identity. Pipelines Sable derives from vanilla terrain
 * pipelines inherit the program of their source, so plots render with the shader pack's terrain programs. Those
 * programs read the bound terrain transform and chunk section, which carry the sub-level pose.
 */
public final class SableIrisCompat {
    private static final boolean LOADED = Veil.platform().isModLoaded("iris");

    private SableIrisCompat() {
    }

    public static boolean isLoaded() {
        return LOADED;
    }

    /**
     * @return whether a shader pack replaces the terrain programs, in which case Sable's own terrain effects are skipped
     */
    public static boolean isShaderPackInUse() {
        return LOADED && Impl.isShaderPackInUse();
    }

    /**
     * Makes Iris use the shader pack program of {@code source} for {@code derived}.
     *
     * @return {@code derived}
     */
    public static RenderPipeline inherit(final RenderPipeline source, final RenderPipeline derived) {
        if (LOADED) {
            Impl.copyPipeline(source, derived);
        }
        return derived;
    }

    // Keeps Iris classes from loading when Iris is absent
    private static final class Impl {
        private static boolean isShaderPackInUse() {
            return IrisApi.getInstance().isShaderPackInUse();
        }

        private static void copyPipeline(final RenderPipeline source, final RenderPipeline derived) {
            IrisPipelines.copyPipeline(source, derived);
        }
    }
}
