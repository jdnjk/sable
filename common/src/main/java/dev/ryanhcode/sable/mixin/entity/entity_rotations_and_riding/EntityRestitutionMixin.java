package dev.ryanhcode.sable.mixin.entity.entity_rotations_and_riding;

import dev.ryanhcode.sable.api.entity.EntitySubLevelUtil;
import dev.ryanhcode.sable.api.math.OrientedBoundingBox3d;
import net.minecraft.world.entity.Entity;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Entity.class)
public class EntityRestitutionMixin {
    @Redirect(method = {
            "restituteMovementAfterCollisions(Lnet/minecraft/world/level/block/state/BlockState;ZZLnet/minecraft/world/phys/Vec3;)V",
            "restituteMovementAfterCollisions(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;ZZLnet/minecraft/world/phys/Vec3;)V"
    }, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;with(Lnet/minecraft/core/Direction$Axis;D)Lnet/minecraft/world/phys/Vec3;", ordinal = 2))
    private Vec3 sable$rotateWithEntity(final Vec3 instance, final Direction.Axis axis, final double adjustedVelocity) {
        final Quaterniondc orientation = EntitySubLevelUtil.getCustomEntityOrientation((Entity) (Object) this, 1.0f);

        if (orientation == null) {
            return instance.with(axis, adjustedVelocity);
        }

        final Vector3d up = orientation.transform(OrientedBoundingBox3d.UNIT_Y, new Vector3d());
        final double dot = up.dot(instance.x, instance.y, instance.z);
        final double normalChange = adjustedVelocity - dot;
        return instance.add(up.x * normalChange, up.y * normalChange, up.z * normalChange);
    }

}
