package dev.ryanhcode.sable.mixin.dynamic_directional_shading;

import dev.ryanhcode.sable.render.dynamic_shade.SableDynamicDirectionalShading;
import net.minecraft.client.renderer.block.BlockModelLighter;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.world.level.CardinalLighting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockModelLighter.class)
public abstract class BlockModelLighterMixin {
    @Inject(method = "getDirectionalBrightness", at = @At("HEAD"), cancellable = true)
    private static void sable$deferDirectionalBrightness(final CardinalLighting lighting, final BakedQuad quad,
                                                          final Direction direction, final CallbackInfoReturnable<Float> cir) {
        if (SableDynamicDirectionalShading.isCompilingPlot()) {
            cir.setReturnValue(1.0f);
        }
    }
}
