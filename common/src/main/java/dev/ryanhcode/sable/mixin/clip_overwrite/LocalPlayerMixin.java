package dev.ryanhcode.sable.mixin.clip_overwrite;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.mixinterface.clip_overwrite.LevelPoseProviderExtension;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Position;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
    @WrapMethod(method = "raycastHitResult")
    private HitResult sable$useRenderedPlots(final float partialTick, final Entity entity, final Operation<HitResult> original) {
        final var level = (LevelPoseProviderExtension) entity.level();
        level.sable$pushPoseSupplier(subLevel -> ((ClientSubLevel) subLevel).renderPose(partialTick));
        try {
            return original.call(partialTick, entity);
        } finally {
            level.sable$popPoseSupplier();
        }
    }

    @Redirect(method = "filterHitResult", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;closerThan(Lnet/minecraft/core/Position;D)Z"))
    private static boolean sable$checkHitDistance(final Vec3 hit, final Position from, final double range) {
        return Sable.HELPER.distanceSquaredWithSubLevels(Minecraft.getInstance().level, hit, new Vec3(from.x(), from.y(), from.z())) < range * range;
    }

    @Redirect(method = "pick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;distanceToSqr(Lnet/minecraft/world/phys/Vec3;)D"))
    private static double sable$hitDistance(final Vec3 hit, final Vec3 from) {
        return Sable.HELPER.distanceSquaredWithSubLevels(Minecraft.getInstance().level, hit, from);
    }

    @Redirect(method = "pick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getEyePosition(F)Lnet/minecraft/world/phys/Vec3;"))
    private static Vec3 sable$eyePosition(final Entity entity, final float partialTick) {
        return Sable.HELPER.getEyePositionInterpolated(entity, partialTick);
    }

    @Redirect(method = "raycastHitResult", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getEyePosition(F)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 sable$eyeInAttackRange(final Entity entity, final float partialTick) {
        return Sable.HELPER.getEyePositionInterpolated(entity, partialTick);
    }
}
