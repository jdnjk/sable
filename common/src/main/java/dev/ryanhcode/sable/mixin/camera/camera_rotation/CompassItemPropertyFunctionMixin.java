package dev.ryanhcode.sable.mixin.camera.camera_rotation;

import dev.ryanhcode.sable.ActiveSableCompanion;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.client.renderer.item.properties.numeric.CompassAngleState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

@Mixin(CompassAngleState.class)
public abstract class CompassItemPropertyFunctionMixin {

    /**
     * @author RyanH
     * @reason Take into account sub-levels
     */
    @Overwrite
    private static double getAngleFromEntityToPos(final ItemOwner owner, final BlockPos pos) {
        Vec3 target = Vec3.atCenterOf(pos);
        Vec3 origin = owner.position();

        final ActiveSableCompanion helper = Sable.HELPER;
        final Entity entity = owner.asLivingEntity();
        final SubLevel originSubLevel = helper.getContaining(owner.level(), origin);
        final SubLevel targetSubLevel = helper.getContaining(owner.level(), pos);
        final SubLevel vehiclePlot = entity != null && entity.getVehicle() != null ? helper.getContaining(entity.getVehicle()) : null;
        if (originSubLevel != null) {
            origin = originSubLevel.lastPose().transformPosition(origin);
        } else if (vehiclePlot != null) {
            // A passenger already in world coordinates still reads its direction in the vehicle's frame.
            target = vehiclePlot.lastPose().transformPositionInverse(
                    targetSubLevel == null ? target : targetSubLevel.lastPose().transformPosition(target));
            origin = vehiclePlot.lastPose().transformPositionInverse(origin);
            return Math.atan2(target.z - origin.z, target.x - origin.x) / (float) (Math.PI * 2);
        }

        if (targetSubLevel != null) {
            target = targetSubLevel.lastPose().transformPosition(target);
        }

        return Math.atan2(target.z - origin.z, target.x - origin.x) / (float) (Math.PI * 2);
    }

}
