package dev.ryanhcode.sable.mixin.water_occlusion;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.math.LevelReusedVectors;
import dev.ryanhcode.sable.api.math.OrientedBoundingBox3d;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.JOMLConversion;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.LevelExtension;
import dev.ryanhcode.sable.platform.SablePlatform;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.entity_collision.SubLevelEntityCollision;
import dev.ryanhcode.sable.sublevel.water_occlusion.WaterOcclusionContainer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityFluidInteraction;
import net.minecraft.world.entity.EntityFluidInteraction.CurrentAccumulator;
import net.minecraft.world.entity.EntityFluidInteraction.Tracker;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityFluidInteraction.class)
public abstract class EntityFluidInteractionMixin {
    private static final String FABRIC_UPDATE = "update(Lnet/minecraft/world/entity/Entity;Z)Z";
    private static final String NEOFORGE_UPDATE = "update(Lnet/minecraft/world/entity/Entity;Ljava/util/function/Predicate;)Z";

    @Shadow protected abstract Tracker getOrCreateTrackerFor(Holder<Fluid> fluid);
    @Shadow protected abstract @Nullable CurrentAccumulator getCurrentAccumulatorFor(Holder<Fluid> fluid);

    @WrapOperation(method = {FABRIC_UPDATE, NEOFORGE_UPDATE}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getFluidInteractionBox()Lnet/minecraft/world/phys/AABB;"))
    private @Nullable AABB sable$excludeDryBody(final Entity entity, final Operation<AABB> original,
                                               @Share("interactionBox") final LocalRef<AABB> interactionBox) {
        final AABB box = original.call(entity);
        final WaterOcclusionContainer<?> container = WaterOcclusionContainer.getContainer(entity.level());
        if (box != null && container != null && (sable$isOccluded(entity, container, box.getCenter()) || sable$isOccluded(entity, container, entity.position()))) {
            return null;
        }
        interactionBox.set(box);
        return box;
    }

    @WrapOperation(method = {FABRIC_UPDATE, NEOFORGE_UPDATE}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/material/FluidState;getHeightForCamera(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)F"))
    private float sable$excludeDryEyes(final FluidState state, final BlockGetter level, final BlockPos pos, final Operation<Float> original,
                                       @Local(argsOnly = true) final Entity entity) {
        final WaterOcclusionContainer<?> container = WaterOcclusionContainer.getContainer(entity.level());
        return container != null && sable$isOccluded(entity, container, entity.getEyePosition()) ? Float.NEGATIVE_INFINITY : original.call(state, level, pos);
    }

    @Unique
    private static boolean sable$isOccluded(final Entity entity, final WaterOcclusionContainer<?> container, final Vec3 point) {
        final SubLevel plot = Sable.HELPER.getContaining(entity);
        return container.isOccluded(plot == null ? point : plot.logicalPose().transformPosition(point));
    }

    @ModifyReturnValue(method = {FABRIC_UPDATE, NEOFORGE_UPDATE}, at = @At("RETURN"))
    private boolean sable$includeSubLevelFluids(final boolean inWorldFluid, @Local(argsOnly = true) final Entity entity,
                                               @Share("interactionBox") final LocalRef<AABB> interactionBox) {
        final AABB box = interactionBox.get();
        if (box == null || Sable.HELPER.getContaining(entity) != null) {
            return inWorldFluid;
        }
        final Level level = entity.level();
        final BoundingBox3d worldBounds = new BoundingBox3d(box);
        final var plots = Sable.HELPER.getAllIntersecting(level, worldBounds).iterator();
        if (!plots.hasNext()) {
            return inWorldFluid;
        }

        final LevelReusedVectors sink = ((LevelExtension) level).sable$getJOMLSink();
        final BoundingBox3d localBounds = new BoundingBox3d();
        final Vector3d center = new Vector3d();
        final Vector3d size = worldBounds.size(new Vector3d());
        final Quaterniond localRotation = new Quaterniond();
        final Vector3d separation = new Vector3d();
        final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        final Vec3 eye = entity.getEyePosition();
        final WaterOcclusionContainer<?> occlusion = WaterOcclusionContainer.getContainer(level);
        final boolean eyesUnoccluded = occlusion == null || !occlusion.isOccluded(eye);
        boolean inFluid = inWorldFluid;
        while (plots.hasNext()) {
            final SubLevel plot = plots.next();
            final Pose3dc pose = plot.lastPose();
            worldBounds.transformInverse(pose, localBounds);
            final var plotBounds = plot.getPlot().getBoundingBox();
            final int minX = Math.max(Mth.floor(localBounds.minX), plotBounds.minX());
            final int minY = Math.max(Mth.floor(localBounds.minY), plotBounds.minY());
            final int minZ = Math.max(Mth.floor(localBounds.minZ), plotBounds.minZ());
            final int maxX = Math.min(Mth.ceil(localBounds.maxX) - 1, plotBounds.maxX());
            final int maxY = Math.min(Mth.ceil(localBounds.maxY) - 1, plotBounds.maxY());
            final int maxZ = Math.min(Mth.ceil(localBounds.maxZ) - 1, plotBounds.maxZ());
            final Vec3 localEye = pose.transformPositionInverse(eye);
            final OrientedBoundingBox3d entityBox = new OrientedBoundingBox3d(pose.transformPositionInverse(worldBounds.center(center)), size,
                    pose.orientation().conjugate(localRotation).rotateY(SubLevelEntityCollision.getHitBoxYaw(pose)), sink);
            final OrientedBoundingBox3d fluidBox = new OrientedBoundingBox3d(new Vector3d(), new Vector3d(1), JOMLConversion.QUAT_IDENTITY, sink);
            final double minEntityY = localBounds.minY;
            for (int x = minX; x <= maxX; x++) {
                for (int y = minY; y <= maxY; y++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        pos.set(x, y, z);
                        final FluidState fluid = level.getFluidState(pos);
                        if (fluid.isEmpty()) {
                            continue;
                        }
                        final double depth = y + fluid.getHeight(level, pos) - minEntityY;
                        if (depth < 0 || OrientedBoundingBox3d.sat(entityBox, fluidBoxAt(fluidBox, x, y, z), separation).lengthSquared() == 0) {
                            continue;
                        }
                        inFluid = true;
                        final Tracker tracker = this.getOrCreateTrackerFor(fluid.typeHolder());
                        tracker.height = Math.max(depth, tracker.height);
                        if (eyesUnoccluded && Mth.floor(localEye.x) == x && Mth.floor(localEye.z) == z && localEye.y >= y
                                && localEye.y <= y + fluid.getHeightForCamera(level, pos)) {
                            tracker.eyesInside = true;
                        }
                        if (Sable.HELPER.getTrackingSubLevel(entity) == null) {
                            ((EntityMovementExtension) entity).sable$setTrackingSubLevel(plot);
                        }
                        if (SablePlatform.INSTANCE.isPushedByFluid(entity, fluid)) {
                            final CurrentAccumulator current = this.getCurrentAccumulatorFor(fluid.typeHolder());
                            if (current != null) {
                                current.height = Math.max(tracker.height, current.height);
                                Vec3 movement = fluid.getFlow(level, pos);
                                if (current.height < 0.4) {
                                    movement = movement.scale(current.height);
                                }
                                current.accumulate(pose.transformNormal(movement));
                            }
                        }
                    }
                }
            }
        }
        return inFluid;
    }

    @Unique
    private static OrientedBoundingBox3d fluidBoxAt(final OrientedBoundingBox3d bounds, final int x, final int y, final int z) {
        bounds.getPosition().set(x + 0.5, y + 0.5, z + 0.5);
        return bounds;
    }
}
