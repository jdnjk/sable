package dev.ryanhcode.sable.mixin.entity.entity_rotations_and_riding;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.mixinterface.EntityRenderStateExtension;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderer.class)
public class EntityRendererMixin {

    @WrapOperation(method = "submitNameDisplay(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitNameTag(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/phys/Vec3;ILnet/minecraft/network/chat/Component;ZILnet/minecraft/client/renderer/state/level/CameraRenderState;)V"))
    private void sable$faceCamera(final SubmitNodeCollector collector, final PoseStack pose, final Vec3 attachment, final int offset,
                                 final Component text, final boolean seeThrough, final int light, final CameraRenderState camera,
                                 final Operation<Void> original, @Local(argsOnly = true) final EntityRenderState state) {
        final Quaternionf rotation = ((EntityRenderStateExtension) state).sable$getOrientation();
        if (rotation == null || attachment == null) {
            original.call(collector, pose, attachment, offset, text, seeThrough, light, camera);
            return;
        }
        pose.pushPose();
        pose.rotateAround(new Quaternionf(rotation).conjugate(), (float) attachment.x, (float) attachment.y + 0.5f, (float) attachment.z);
        original.call(collector, pose, attachment, offset, text, seeThrough, light, camera);
        pose.popPose();
    }

}
