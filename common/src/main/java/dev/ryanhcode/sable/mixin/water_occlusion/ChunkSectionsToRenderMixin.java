package dev.ryanhcode.sable.mixin.water_occlusion;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.ryanhcode.sable.SableClient;
import dev.ryanhcode.sable.render.sky_light_shadow.SableSkyLightShadows;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = {
        "net.minecraft.client.renderer.chunk.ChunkSectionsToRender$DrawIndirect",
        "net.minecraft.client.renderer.chunk.ChunkSectionsToRender$DrawSeparate"
})
public abstract class ChunkSectionsToRenderMixin {
    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/RenderSystem;getCompiledPipeline(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;)Lcom/mojang/renderpearl/api/pipeline/CompiledRenderPipeline;"))
    private CompiledRenderPipeline sable$bindWaterMask(final RenderPipeline pipeline, final Operation<CompiledRenderPipeline> original,
                                                       @Local(argsOnly = true) final ChunkSectionLayer layer,
                                                       @Local(argsOnly = true) final RenderPass pass) {
        final var water = SableClient.WATER_OCCLUSION_RENDERER;
        final RenderPipeline lit = SableSkyLightShadows.INSTANCE.litPipeline(pipeline, pass);
        return original.call(layer.translucent() ? water.maskedPipeline(lit, pass) : lit);
    }
}
