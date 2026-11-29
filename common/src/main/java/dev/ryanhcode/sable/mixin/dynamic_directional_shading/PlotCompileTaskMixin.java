package dev.ryanhcode.sable.mixin.dynamic_directional_shading;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.ryanhcode.sable.render.dynamic_shade.SableDynamicDirectionalShading;
import dev.ryanhcode.sable.sublevel.render.SubLevelRenderer;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection.SectionTask.SectionTaskResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;


@Mixin(targets = "net.minecraft.client.renderer.chunk.SectionRenderDispatcher$RenderSection$CompileTask")
public abstract class PlotCompileTaskMixin {
    @Shadow(remap = false) @Final private SectionRenderDispatcher.RenderSection this$1;

    @WrapMethod(method = "doTask")
    private SectionTaskResult sable$compilePlot(final SectionBufferBuilderPack buffers, final Operation<SectionTaskResult> original) {
        if (!SableDynamicDirectionalShading.isEnabled() || SubLevelRenderer.sectionCamera(this.this$1, null) == null) {
            return original.call(buffers);
        }
        SableDynamicDirectionalShading.beginPlotCompile();
        try {
            return original.call(buffers);
        } finally {
            SableDynamicDirectionalShading.endPlotCompile();
        }
    }
}
