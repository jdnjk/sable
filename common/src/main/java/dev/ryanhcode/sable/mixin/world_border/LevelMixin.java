package dev.ryanhcode.sable.mixin.world_border;

import dev.ryanhcode.sable.mixinterface.world_border.WorldBorderExtension;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.border.WorldBorder;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ServerLevel.class)
public class LevelMixin {
    @ModifyReturnValue(method = "getWorldBorder", at = @At("RETURN"))
    private WorldBorder sable$associateWorldBorder(final WorldBorder border) {
        ((WorldBorderExtension) border).sable$setLevel((Level) (Object) this);
        return border;
    }

}
