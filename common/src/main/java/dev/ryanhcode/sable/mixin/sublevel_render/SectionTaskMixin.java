package dev.ryanhcode.sable.mixin.sublevel_render;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.ryanhcode.sable.sublevel.render.SubLevelRenderer;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = {
        "net.minecraft.client.renderer.chunk.SectionRenderDispatcher$RenderSection$CompileTask",
        "net.minecraft.client.renderer.chunk.SectionRenderDispatcher$RenderSection$ResortTransparencyTask"
})
public abstract class SectionTaskMixin {
    @Shadow(remap = false) @Final private SectionRenderDispatcher.RenderSection this$1;

    @ModifyExpressionValue(method = "doTask", at = @At(value = "INVOKE",
            target = "Ljava/util/concurrent/atomic/AtomicReference;get()Ljava/lang/Object;"))
    private Object sable$projectCamera(final Object camera) {
        return SubLevelRenderer.sectionCamera(this.this$1, (Vec3) camera);
    }
}
