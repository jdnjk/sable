package dev.ryanhcode.sable.mixin.entity.entity_rendering;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.entity.EntitySubLevelUtil;
import dev.ryanhcode.sable.mixin.entity.entity_rendering.shadows.EntityRendererAccessor;
import dev.ryanhcode.sable.mixinhelpers.entity.entity_rendering.shadows.SubLevelEntityShadowRenderer;
import dev.ryanhcode.sable.mixinhelpers.camera.camera_rotation.EntitySubLevelRotationHelper;
import dev.ryanhcode.sable.mixinterface.EntityRenderStateExtension;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(LevelExtractor.class)
public abstract class LevelExtractorMixin {
    @ModifyReturnValue(method = "extractEntity", at = @At("RETURN"))
    private EntityRenderState sable$extractPlotTransform(final EntityRenderState state, final Entity entity, final float partialTick) {
        Vector3d local = null;
        Quaternionf rotation = null;
        if (Sable.HELPER.getContaining(entity) instanceof final ClientSubLevel subLevel) {
            final var pose = subLevel.renderPose(partialTick);
            local = pose.transformPosition(new Vector3d(state.x, state.y, state.z));
            rotation = pose.orientation().get(new Quaternionf());
        } else {
            if (Sable.HELPER.getTrackingSubLevel(entity) instanceof final ClientSubLevel tracking && !entity.isPassenger()) {
                final var previousLocal = tracking.lastPose().transformPositionInverse(new Vector3d(entity.xOld, entity.yOld, entity.zOld));
                final var currentLocal = tracking.logicalPose().transformPositionInverse(new Vector3d(entity.getX(), entity.getY(), entity.getZ()));
                local = tracking.renderPose(partialTick).transformPosition(previousLocal.lerp(currentLocal, partialTick));
            }
            if (entity instanceof final LivingEntity living && living.isSleeping() && living.getSleepingPos().isPresent()
                    && Sable.HELPER.getContaining(entity.level(), living.getSleepingPos().get()) instanceof final ClientSubLevel bed) {
                rotation = bed.renderPose(partialTick).orientation().get(new Quaternionf());
            }
        }

        double pivotY = 0;
        if (EntitySubLevelUtil.shouldKick(entity)) {
            final var rider = EntitySubLevelRotationHelper.getEntityOrientation(entity, level -> ((ClientSubLevel) level).renderPose(partialTick),
                    partialTick, EntitySubLevelRotationHelper.Type.ENTITY);
            if (rider != null) {
                final Vec3 eyeOffset = Sable.HELPER.getEyePositionInterpolated(entity, partialTick).subtract(entity.getEyePosition(partialTick));
                if (local == null) {
                    local = new Vector3d(state.x, state.y, state.z);
                }
                local.add(eyeOffset.x, eyeOffset.y, eyeOffset.z);
                final Quaternionf riderRotation = rider.get(new Quaternionf());
                rotation = rotation == null ? riderRotation : rotation.mul(riderRotation);
                pivotY = state.eyeHeight;
            }
        }
        if (local != null) {
            state.x = local.x;
            state.y = local.y;
            state.z = local.z;
        }
        final var extension = (EntityRenderStateExtension) state;
        extension.sable$setTransform(rotation, pivotY);
        if (state.shadowRadius > 0.0f) {
            final var dispatcher = Minecraft.getInstance().levelRenderer.entityRenderDispatcher();
            final float power = (float) ((1.0 - state.distanceToCameraSq / 256.0)
                    * ((EntityRendererAccessor) dispatcher.getRenderer(state)).sable$shadowStrength(state));
            extension.sable$setPlotShadow(power > 0.0f
                    ? SubLevelEntityShadowRenderer.extract(entity, power, partialTick, state.shadowRadius, state.x, state.y, state.z)
                    : List.of());
        } else {
            extension.sable$setPlotShadow(List.of());
        }
        return state;
    }
}
