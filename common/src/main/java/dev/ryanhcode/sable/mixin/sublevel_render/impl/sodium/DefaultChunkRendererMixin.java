package dev.ryanhcode.sable.mixin.sublevel_render.impl.sodium;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.ryanhcode.sable.SableClient;
import dev.ryanhcode.sable.render.sky_light_shadow.SableSkyLightShadows;
import net.caffeinemc.mods.sodium.client.gpu.device.context.DrawContext;
import net.caffeinemc.mods.sodium.client.render.chunk.DefaultChunkRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Applies sub-level sky light shadows and water occlusion to the world terrain drawn by Sodium.
 * The shader side of these effects is added by {@link dev.ryanhcode.sable.render.compat.sodium.SodiumShaderPatcher}.
 */
@Mixin(value = DefaultChunkRenderer.class, remap = false)
public abstract class DefaultChunkRendererMixin {

    @Unique
    private RenderPipeline sable$sourcePipeline;
    @Unique
    private RenderPipeline sable$activePipeline;

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/RenderSystem;getCompiledPipeline(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;)Lcom/mojang/renderpearl/api/pipeline/CompiledRenderPipeline;"))
    private CompiledRenderPipeline sable$applyTerrainEffects(final RenderPipeline pipeline, final Operation<CompiledRenderPipeline> original,
                                                            @Local(argsOnly = true) final TerrainRenderPass renderPass,
                                                            @Local(argsOnly = true) final RenderPass pass) {
        RenderPipeline effective = SableSkyLightShadows.INSTANCE.sodiumLitPipeline(pipeline, pass);
        if (renderPass.isTranslucent()) {
            effective = SableClient.WATER_OCCLUSION_RENDERER.sodiumMaskedPipeline(effective, pass);
        }
        this.sable$sourcePipeline = pipeline;
        this.sable$activePipeline = effective;
        return original.call(effective);
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/gpu/device/context/DrawContext;setContext(Lcom/mojang/renderpearl/api/commands/RenderPass;Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;)V"))
    private void sable$useEffectPipeline(final DrawContext context, final RenderPass pass, final RenderPipeline pipeline, final Operation<Void> original) {
        // The draw context resolves uniform locations from the pipeline, so it has to see the one actually bound
        original.call(context, pass, pipeline == this.sable$sourcePipeline && this.sable$activePipeline != null ? this.sable$activePipeline : pipeline);
    }
}
