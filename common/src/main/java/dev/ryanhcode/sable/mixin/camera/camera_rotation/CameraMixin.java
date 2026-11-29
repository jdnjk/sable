package dev.ryanhcode.sable.mixin.camera.camera_rotation;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.mixinhelpers.camera.camera_rotation.EntitySubLevelRotationHelper;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow private Entity entity;

    @WrapOperation(method = {"setRotation(FF)V", "setRotation(FFF)V"}, require = 1,
            at = @At(value = "INVOKE", target = "Lorg/joml/Quaternionf;rotationYXZ(FFF)Lorg/joml/Quaternionf;"))
    private Quaternionf sable$rotateCamera(final Quaternionf rotation, final float y, final float x, final float z,
                                           final Operation<Quaternionf> original) {
        final Quaternionf result = original.call(rotation, y, x, z);
        if (this.entity != null) {
            final float partialTick = ((Camera) (Object) this).getCameraEntityPartialTicks(Minecraft.getInstance().getDeltaTracker());
            final var orientation = EntitySubLevelRotationHelper.getEntityOrientation(this.entity,
                    subLevel -> ((ClientSubLevel) subLevel).renderPose(partialTick), partialTick, EntitySubLevelRotationHelper.Type.CAMERA);
            if (orientation != null) {
                result.premul(orientation.get(new Quaternionf()));
            }
        }
        return result;
    }

    @WrapOperation(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setPosition(Lnet/minecraft/world/phys/Vec3;)V"))
    private void sable$projectVehicleCamera(final Camera camera, final Vec3 local, final Operation<Void> original, final float partialTick) {
        final var plot = this.entity == null ? null : Sable.HELPER.getContaining(this.entity.level(), local);
        original.call(camera, plot instanceof final ClientSubLevel client ? client.renderPose(partialTick).transformPosition(local) : local);
    }
}
