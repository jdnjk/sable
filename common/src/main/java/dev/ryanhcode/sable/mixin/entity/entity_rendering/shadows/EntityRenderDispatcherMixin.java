package dev.ryanhcode.sable.mixin.entity.entity_rendering.shadows;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.mixinterface.EntityRenderStateExtension;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
    @Unique private static final RenderType SABLE_SHADOW = RenderTypes.entityShadow(Identifier.withDefaultNamespace("textures/misc/shadow.png"));

    @Inject(method = "submit", at = @At("TAIL"))
    private void sable$submitPlotShadow(final EntityRenderState state, final CameraRenderState camera,
                                       final double x, final double y, final double z, final PoseStack stack,
                                       final SubmitNodeCollector collector, final CallbackInfo ci) {
        final var vertices = ((EntityRenderStateExtension) state).sable$getPlotShadow();
        if (vertices.isEmpty()) {
            return;
        }
        stack.pushPose();
        stack.translate(x, y, z);
        collector.submitCustomGeometry(stack, SABLE_SHADOW, (pose, consumer) -> {
            final Vector3f scratch = new Vector3f();
            for (final var vertex : vertices) {
                vertex.emit(pose, consumer, scratch);
            }
        });
        stack.popPose();
    }
}
