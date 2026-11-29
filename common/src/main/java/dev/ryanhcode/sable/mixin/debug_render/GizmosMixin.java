package dev.ryanhcode.sable.mixin.debug_render;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.debug.SableDebugGeometry;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Gizmos.class)
public abstract class GizmosMixin {
    @Inject(method = "cuboid(Lnet/minecraft/core/BlockPos;FLnet/minecraft/gizmos/GizmoStyle;)Lnet/minecraft/gizmos/GizmoProperties;",
            at = @At("HEAD"), cancellable = true)
    private static void sable$plotCuboid(final BlockPos pos, final float padding, final GizmoStyle style,
                                         final CallbackInfoReturnable<GizmoProperties> cir) {
        final var plot = Sable.HELPER.getContainingClient(pos);
        if (plot != null) {
            cir.setReturnValue(SableDebugGeometry.cuboid(new AABB(pos).inflate(padding), style, plot.renderPose()::transformPosition));
        }
    }
}
