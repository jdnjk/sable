package dev.ryanhcode.sable.mixin.debug_render;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.debug.SableDebugGeometry;
import dev.ryanhcode.sable.network.client.ClientSableInterpolationState;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.debug.EntityHitboxDebugRenderer;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityHitboxDebugRenderer.class)
public abstract class EntityHitboxDebugRendererMixin {
    @Shadow @Final private Minecraft minecraft;

    @Inject(method = "emitGizmos", at = @At("TAIL"))
    private void sable$plotBounds(final CallbackInfo ci) {
        final var plots = SubLevelContainer.getContainer(this.minecraft.level);
        if (plots == null) {
            return;
        }
        for (final ClientSubLevel plot : plots.getAllSubLevels()) {
            final var bounds = plot.boundingBox();
            Gizmos.cuboid(new AABB(bounds.minX(), bounds.minY(), bounds.minZ(), bounds.maxX(), bounds.maxY(), bounds.maxZ()),
                    GizmoStyle.stroke(ARGB.colorFromFloat(0.7f, 0.5f, 0.5f, 0.5f)));
            final var pose = plot.renderPose();
            final var local = plot.getPlot().getBoundingBox();
            if (local != null && local.volume() > 0) {
                SableDebugGeometry.cuboid(new AABB(local.minX(), local.minY(), local.minZ(), local.maxX() + 1.0, local.maxY() + 1.0, local.maxZ() + 1.0),
                        GizmoStyle.stroke(ARGB.colorFromFloat(1, 0.9f, 0.5f, 0.5f)), pose::transformPosition);
            }
            final var pivot = pose.rotationPoint();
            SableDebugGeometry.cuboid(AABB.ofSize(new Vec3(pivot.x(), pivot.y(), pivot.z()), 0.25, 0.25, 0.25),
                    GizmoStyle.stroke(ARGB.colorFromFloat(1, 0.7f, 0.7f, 0.5f)), pose::transformPosition);
            if (ClientSableInterpolationState.RENDER_INTERPOLATION_BOUNDS) {
                for (final var snapshot : plot.getInterpolator().buffer) {
                    final var center = snapshot.pose().position();
                    Gizmos.cuboid(AABB.ofSize(new Vec3(center.x(), center.y(), center.z()), bounds.maxX() - bounds.minX(),
                            bounds.maxY() - bounds.minY(), bounds.maxZ() - bounds.minZ()), GizmoStyle.stroke(0x8000ffff));
                }
            }
        }
    }
}