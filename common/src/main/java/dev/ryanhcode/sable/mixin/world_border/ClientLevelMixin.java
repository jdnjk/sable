package dev.ryanhcode.sable.mixin.world_border;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.ryanhcode.sable.mixinterface.world_border.WorldBorderExtension;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.border.WorldBorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientLevel.class)
public class ClientLevelMixin {
    @ModifyReturnValue(method = "getWorldBorder", at = @At("RETURN"))
    private WorldBorder sable$associateWorldBorder(final WorldBorder border) {
        ((WorldBorderExtension) border).sable$setLevel((ClientLevel) (Object) this);
        return border;
    }
}
