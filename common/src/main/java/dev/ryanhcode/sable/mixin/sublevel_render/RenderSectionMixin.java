package dev.ryanhcode.sable.mixin.sublevel_render;

import dev.ryanhcode.sable.mixinterface.sublevel_render.vanilla.RenderSectionExtension;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(SectionRenderDispatcher.RenderSection.class)
public abstract class RenderSectionMixin implements RenderSectionExtension {
    @Unique private volatile Vec3 sable$plotCamera;

    @Override
    public Vec3 sable$getPlotCamera() {
        return this.sable$plotCamera;
    }

    @Override
    public void sable$setPlotCamera(final Vec3 camera) {
        this.sable$plotCamera = camera;
    }
}
