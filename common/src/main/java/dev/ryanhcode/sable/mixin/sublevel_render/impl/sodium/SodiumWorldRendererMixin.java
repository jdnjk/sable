package dev.ryanhcode.sable.mixin.sublevel_render.impl.sodium;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.ryanhcode.sable.sublevel.render.SubLevelRenderer;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SodiumWorldRenderer.class, remap = false)
public abstract class SodiumWorldRendererMixin {
    @Shadow private ClientLevel level;

    @Inject(method = "scheduleRebuildForChunk", at = @At("HEAD"))
    private void sable$dirtyPlotSection(final int x, final int y, final int z, final boolean playerChanged, final CallbackInfo ci) {
        if (this.level != null && Sable.HELPER.getContaining(this.level, x, z) instanceof final ClientSubLevel subLevel) {
            subLevel.getRenderData().setDirty(x, y, z, playerChanged);
        }
    }

    /**
     * @reason Account for sub-level sections in the debug screen's visible chunk count
     */
    @ModifyReturnValue(method = "getVisibleChunkCount", at = @At("RETURN"))
    private int sable$countPlotSections(final int original) {
        return original + SubLevelRenderer.get().getVisibleSections();
    }
}
