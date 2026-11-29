package dev.ryanhcode.sable.mixin.entity.entity_rotations_and_riding;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.mixinterface.EntityRenderStateExtension;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
    @WrapOperation(method = "submit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;submit(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"))
    private void sable$submitOnPlot(final EntityRenderer<?, ?> renderer, final EntityRenderState state, final PoseStack pose,
                                    final SubmitNodeCollector collector, final CameraRenderState camera, final Operation<Void> original) {
        final EntityRenderStateExtension transform = (EntityRenderStateExtension) state;
        final Quaternionf rotation = transform.sable$getOrientation();
        if (rotation == null) {
            original.call(renderer, state, pose, collector, camera);
            return;
        }
        pose.pushPose();
        try {
            pose.rotateAround(rotation, 0, (float) transform.sable$getRotationPivotY(), 0);
            original.call(renderer, state, pose, collector, camera);
        } finally {
            pose.popPose();
        }
    }
}
