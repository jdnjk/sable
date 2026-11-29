package dev.ryanhcode.sable.mixin.entity.entity_leashing;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(Leashable.class)
public interface LeashableMixin {

    @Inject(method = "leashDistanceTo", at = @At("HEAD"), cancellable = true)
    private void sable$distanceToHolder(final Entity holder, final CallbackInfoReturnable<Double> cir) {
        final Entity entity = (Entity) this;
        if (Sable.HELPER.getContaining(holder) != Sable.HELPER.getContaining(entity)) {
            final Vec3 a = Sable.HELPER.projectOutOfSubLevel(entity.level(), entity.getBoundingBox().getCenter());
            final Vec3 b = Sable.HELPER.projectOutOfSubLevel(holder.level(), holder.getBoundingBox().getCenter());
            cir.setReturnValue(a.distanceTo(b));
        }
    }

    @ModifyExpressionValue(method = "computeElasticInteraction", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;add(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;", ordinal = 0))
    private static Vec3 sable$projectLeashedAttachment(final Vec3 position, @Local(argsOnly = true, ordinal = 0) final Entity leashed) {
        return Sable.HELPER.projectOutOfSubLevel(leashed.level(), position);
    }

    @ModifyExpressionValue(method = "computeElasticInteraction", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;add(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;", ordinal = 1))
    private static Vec3 sable$projectHolderAttachment(final Vec3 position, @Local(argsOnly = true, ordinal = 1) final Entity holder) {
        return Sable.HELPER.projectOutOfSubLevel(holder.level(), position);
    }

    @WrapOperation(method = "getHolderMovement", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getKnownMovement()Lnet/minecraft/world/phys/Vec3;"))
    private static Vec3 sable$holderMotion(final Entity entity, final Operation<Vec3> original) {
        return sable$projectMotion(entity, original.call(entity));
    }

    @WrapOperation(method = "checkElasticInteractions", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getKnownMovement()Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 sable$leashedMotion(final Entity entity, final Operation<Vec3> original) {
        return sable$projectMotion(entity, original.call(entity));
    }

    @Unique
    private static Vec3 sable$projectMotion(final Entity entity, final Vec3 motion) {
        final SubLevel plot = Sable.HELPER.getContaining(entity);
        return plot == null ? motion : plot.logicalPose().transformNormal(motion);
    }

    @WrapOperation(method = "checkElasticInteractions", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;addDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private void sable$applyLeashForce(final Entity entity, final Vec3 force, final Operation<Void> original) {
        final SubLevel plot = Sable.HELPER.getContaining(entity);
        original.call(entity, plot == null ? force : plot.logicalPose().transformNormalInverse(force));
    }
}
