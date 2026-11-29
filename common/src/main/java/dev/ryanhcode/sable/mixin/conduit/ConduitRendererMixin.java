package dev.ryanhcode.sable.mixin.conduit;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.ConduitRenderer;
import net.minecraft.client.renderer.blockentity.state.ConduitRenderState;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(ConduitRenderer.class)
public abstract class ConduitRendererMixin {
    @WrapOperation(method = "submit(Lnet/minecraft/client/renderer/blockentity/state/ConduitRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            slice = @Slice(from = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/state/level/CameraRenderState;orientation:Lorg/joml/Quaternionf;")),
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;rotate(Lorg/joml/Quaternionfc;)V", ordinal = 0))
    private void sable$reorientEye(final PoseStack pose, final Quaternionfc cameraOrientation, final Operation<Void> original,
                                   @Local(argsOnly = true) final ConduitRenderState state) {
        final var minecraft = Minecraft.getInstance();
        if (minecraft.level != null && Sable.HELPER.getContaining(minecraft.level, state.blockPos) instanceof final ClientSubLevel subLevel) {
            final var orientation = subLevel.renderPose(minecraft.gameRenderer.gameRenderState().levelRenderState.worldPartialTicks).orientation();
            original.call(pose, orientation.get(new Quaternionf()).conjugate().mul(cameraOrientation));
            return;
        }
        original.call(pose, cameraOrientation);
    }
}
