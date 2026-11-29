package dev.ryanhcode.sable.mixin.entity.entities_stick_sublevels;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.entity.EntitySubLevelUtil;
import dev.ryanhcode.sable.debug.SableDebugGeometry;
import dev.ryanhcode.sable.mixinterface.entity.entities_stick_sublevels.EntityStickExtension;
import dev.ryanhcode.sable.mixinterface.entity.entities_stick_sublevels.LivingEntityStickExtension;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.entity_collision.SubLevelEntityCollision;
import net.minecraft.client.renderer.debug.EntityHitboxDebugRenderer;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityHitboxDebugRenderer.class)
public abstract class EntityHitboxDebugRendererMixin {
    @Inject(method = "showHitboxes", at = @At("TAIL"))
    private void sable$entityPlotBoxes(final Entity entity, final float partialTicks, final boolean serverEntity, final CallbackInfo ci) {
        if (serverEntity) {
            return;
        }
        if (Sable.HELPER.getTrackingSubLevel(entity) instanceof final ClientSubLevel tracking) {
            final var orientation = EntitySubLevelUtil.getCustomEntityOrientation(entity, partialTicks);
            final Quaterniond rotation = orientation == null ? new Quaterniond() : new Quaterniond(orientation);
            rotation.rotateY(SubLevelEntityCollision.getHitBoxYaw(tracking.renderPose(partialTicks)));
            final Vec3 eye = entity.getEyePosition(partialTicks);
            final var bounds = entity.getBoundingBox().move(entity.getPosition(partialTicks).subtract(entity.position()));
            SableDebugGeometry.cuboid(bounds, GizmoStyle.stroke(0x66ffff00), corner -> {
                final Vector3d offset = rotation.transform(new Vector3d(corner.x - eye.x, corner.y - eye.y, corner.z - eye.z));
                return eye.add(offset.x, offset.y, offset.z);
            });
        }
        final Vec3 plotPosition = ((EntityStickExtension) entity).sable$getPlotPosition();
        if (plotPosition != null && Sable.HELPER.getContaining(entity.level(), plotPosition) instanceof final ClientSubLevel subLevel) {
            final var pose = subLevel.renderPose(partialTicks);
            final Vec3 world = pose.transformPosition(plotPosition);
            Gizmos.cuboid(entity.getType().getSpawnAABB(world.x, world.y, world.z), GizmoStyle.stroke(0x3300ff00));
            if (entity instanceof final LivingEntityStickExtension living) {
                final Vec3 server = pose.transformPosition(living.sable$getLerpTarget());
                Gizmos.cuboid(entity.getType().getSpawnAABB(server.x, server.y, server.z), GizmoStyle.stroke(0x33ff00ff));
            }
        }
    }
}
