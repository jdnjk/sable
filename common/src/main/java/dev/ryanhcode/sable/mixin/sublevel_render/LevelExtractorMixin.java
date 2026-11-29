package dev.ryanhcode.sable.mixin.sublevel_render;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.ClientSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.render.SubLevelRenderer;
import dev.ryanhcode.sable.sublevel.render.vanilla.VanillaChunkedSubLevelRenderData;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.BlockDestructionProgress;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.SortedSet;

@Mixin(LevelExtractor.class)
public abstract class LevelExtractorMixin {
    @Shadow private ClientLevel level;
    @Shadow @Final private LevelRenderer levelRenderer;
    @Shadow @Final private LevelRenderState levelRenderState;

    @Inject(method = "allChanged", at = @At("TAIL"))
    private void sable$invalidatePlotMeshes(final CallbackInfo ci) {
        SubLevelRenderer.get().invalidateGeometry();
    }

    @Inject(method = "setSectionDirty(IIIZ)V", at = @At("HEAD"), cancellable = true)
    private void sable$dirtyPlotSection(final int x, final int y, final int z, final boolean playerChanged, final CallbackInfo ci) {
        if (this.level != null && Sable.HELPER.getContaining(this.level, x, z) instanceof final ClientSubLevel subLevel) {
            subLevel.getRenderData().setDirty(x, y, z, playerChanged);
            ci.cancel();
        }
    }

    @Inject(method = "extract", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/renderer/extract/LevelExtractor;extractVisibleBlockEntities(Lnet/minecraft/client/Camera;FLnet/minecraft/client/renderer/state/level/LevelRenderState;)V"))
    private void sable$extractPlotBlockEntities(final DeltaTracker time, final Camera camera, final float partialTick, final CallbackInfo ci) {
        final ClientSubLevelContainer container = SubLevelContainer.getContainer(this.level);
        if (container == null || container.getAllSubLevels().isEmpty()) {
            return;
        }
        final var output = this.levelRenderState.blockEntityRenderStates;
        output.removeIf(state -> Sable.HELPER.getContaining(this.level, state.blockPos) != null);
        final var dispatcher = this.levelRenderer.blockEntityRenderDispatcher();
        final Vec3 cameraPosition = camera.position();
        final PoseStack crumblingPose = new PoseStack();
        final Quaternionf rotation = new Quaternionf();
        try {
            for (final ClientSubLevel subLevel : container.getAllSubLevels()) {
                final var pose = subLevel.renderPose(partialTick);
                dispatcher.prepare(pose.transformPositionInverse(cameraPosition));
                for (final var section : ((VanillaChunkedSubLevelRenderData) subLevel.getRenderData()).sections()) {
                    for (final BlockEntity entity : section.renderer.getSectionMesh().getRenderableBlockEntities()) {
                        final var renderer = dispatcher.getRenderer(entity);
                        if (renderer == null || entity.isRemoved()) {
                            continue;
                        }
                        final BlockPos pos = entity.getBlockPos();
                        final SortedSet<BlockDestructionProgress> progress = this.level.destructionProgress().get(pos.asLong());
                        ModelFeatureRenderer.CrumblingOverlay overlay = null;
                        if (progress != null && !progress.isEmpty()) {
                            final Vec3 world = pose.transformPosition(Vec3.atLowerCornerOf(pos));
                            crumblingPose.pushPose();
                            crumblingPose.translate(world.x - cameraPosition.x, world.y - cameraPosition.y, world.z - cameraPosition.z);
                            crumblingPose.rotate(pose.orientation().get(rotation));
                            crumblingPose.scale((float) pose.scale().x(), (float) pose.scale().y(), (float) pose.scale().z());
                            overlay = new ModelFeatureRenderer.CrumblingOverlay(progress.last().getProgress(), crumblingPose.last());
                            crumblingPose.popPose();
                        }
                        final BlockEntityRenderState state = dispatcher.tryExtractRenderState(entity, partialTick, overlay, renderer.shouldRenderOffScreen());
                        if (state != null) {
                            output.add(state);
                        }
                    }
                }
            }
        } finally {
            dispatcher.prepare(cameraPosition);
        }
    }

    @WrapOperation(method = "extractBlockDestroyAnimation", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;distToCenterSqr(DDD)D"))
    private double sable$plotBreakingDistance(final BlockPos position, final double x, final double y, final double z,
                                               final Operation<Double> original) {
        if (Sable.HELPER.getContaining(this.level, position) instanceof final ClientSubLevel subLevel) {
            final Vec3 center = subLevel.renderPose(this.levelRenderState.worldPartialTicks).transformPosition(Vec3.atCenterOf(position));
            return center.distanceToSqr(x, y, z);
        }
        return original.call(position, x, y, z);
    }
}
