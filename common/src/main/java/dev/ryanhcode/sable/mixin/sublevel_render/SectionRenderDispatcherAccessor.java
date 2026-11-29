package dev.ryanhcode.sable.mixin.sublevel_render;

import net.minecraft.client.renderer.SectionBufferBuilderPool;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SectionRenderDispatcher.class)
public interface SectionRenderDispatcherAccessor {
    @Mutable
    @Accessor("bufferPool")
    void sable$setBufferPool(SectionBufferBuilderPool pool);
}
