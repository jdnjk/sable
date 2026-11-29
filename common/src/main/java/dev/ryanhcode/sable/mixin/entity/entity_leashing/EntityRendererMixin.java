package dev.ryanhcode.sable.mixin.entity.entity_leashing;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public class EntityRendererMixin {

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void sable$transformLeashes(final Entity entity, final EntityRenderState state, final float partialTick, final CallbackInfo ci) {
        if (state.leashStates == null || !(entity instanceof Leashable leashable)) {
            return;
        }
        final Entity holder = leashable.getLeashHolder();
        if (holder == null) {
            return;
        }
        final ClientSubLevel leashedPlot = (ClientSubLevel) Sable.HELPER.getContaining(entity);
        final ClientSubLevel holderPlot = (ClientSubLevel) Sable.HELPER.getContaining(holder);
        if (holderPlot == leashedPlot) {
            return;
        }
        for (final EntityRenderState.LeashState leash : state.leashStates) {
            if (holderPlot != null) {
                leash.end = holderPlot.renderPose().transformPosition(leash.end);
            }
            if (leashedPlot != null) {
                leash.end = leashedPlot.renderPose().transformPositionInverse(leash.end);
            }
        }
    }
}
