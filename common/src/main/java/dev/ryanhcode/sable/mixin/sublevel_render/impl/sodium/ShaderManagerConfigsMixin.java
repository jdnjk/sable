package dev.ryanhcode.sable.mixin.sublevel_render.impl.sodium;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import dev.ryanhcode.sable.render.compat.sodium.SodiumShaderPatcher;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Patches Sodium's terrain shader sources as the resource-loaded shader set hands them to the pipeline compiler.
 */
@Mixin(ShaderManager.Configs.class)
public abstract class ShaderManagerConfigsMixin {

    @ModifyReturnValue(method = "getShader", at = @At("RETURN"))
    private String sable$patchSodiumTerrain(final String source, final Identifier id, final ShaderType type) {
        return SodiumShaderPatcher.patch(id, type, source);
    }
}
