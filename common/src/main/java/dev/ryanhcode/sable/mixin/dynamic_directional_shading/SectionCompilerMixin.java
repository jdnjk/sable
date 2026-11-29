package dev.ryanhcode.sable.mixin.dynamic_directional_shading;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.QuadInstance;
import dev.ryanhcode.sable.render.dynamic_shade.SableDynamicDirectionalShading;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SectionCompiler.class)
public abstract class SectionCompilerMixin {
    @WrapOperation(method = {"lambda$compile$0", "lambda$compile$1"}, at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/BufferBuilder;putBlockBakedQuad(FFFLnet/minecraft/client/resources/model/geometry/BakedQuad;Lcom/mojang/blaze3d/vertex/QuadInstance;)V"))
    private void sable$writePlotQuad(final BufferBuilder builder, final float x, final float y, final float z,
                                     final BakedQuad quad, final QuadInstance instance, final Operation<Void> original) {
        if (!SableDynamicDirectionalShading.isCompilingPlot()) {
            original.call(builder, x, y, z, quad, instance);
            return;
        }
        final var material = quad.materialInfo();
        final Direction override = material.shadeDirectionOverride();
        final int face = (1 + (override == null ? quad.direction() : override).get3DDataValue()) << 8;
        // The vanilla lightmap uses 0..240; bits 8–10 of the block-light short carry the face.
        for (int vertex = 0; vertex < BakedQuad.VERTEX_COUNT; vertex++) {
            final var pos = quad.position(vertex);
            final long uv = quad.packedUV(vertex);
            builder.addVertex(x + pos.x(), y + pos.y(), z + pos.z(), instance.getColor(vertex),
                    UVPair.unpackU(uv), UVPair.unpackV(uv), instance.overlayCoords(),
                    instance.getLightCoordsWithEmission(vertex, material.lightEmission()) | face, 0, 1, 0);
        }
    }
}
