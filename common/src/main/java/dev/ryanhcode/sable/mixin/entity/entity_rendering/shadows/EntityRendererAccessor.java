package dev.ryanhcode.sable.mixin.entity.entity_rendering.shadows;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(EntityRenderer.class)
public interface EntityRendererAccessor {
    @Invoker("getShadowStrength")
    float sable$shadowStrength(EntityRenderState state);
}
