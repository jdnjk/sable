package dev.ryanhcode.sable.mixin.entity.arrows_hit_blocks;

import com.llamalad7.mixinextras.sugar.Local;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.entity.EntitySubLevelUtil;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.mixinhelpers.CanFallAtleastHelper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fixes the delta movement that arrows get & the direction they face when they hit blocks
 */
@Mixin(AbstractArrow.class)
public abstract class AbstractArrowMixin extends Entity {

    @Shadow
    protected abstract boolean isInGround();

    public AbstractArrowMixin(final EntityType<?> entityType, final Level level) {
        super(entityType, level);
    }

    @Redirect(method = "onHitBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/projectile/arrow/AbstractArrow;setPos(Lnet/minecraft/world/phys/Vec3;)V"))
    private void sable$embedInPlot(final AbstractArrow arrow, final Vec3 vanillaPosition, @Local(argsOnly = true) final BlockHitResult hit) {
        final SubLevel plot = Sable.HELPER.getContaining(this.level(), hit.getBlockPos());
        if (plot == null) {
            arrow.setPos(vanillaPosition);
            return;
        }
        final Vec3 localPosition = plot.logicalPose().transformPositionInverse(this.position());
        final Vec3 localMotion = plot.logicalPose().transformNormalInverse(this.getDeltaMovement());
        if (plot instanceof final ServerSubLevel serverPlot && !this.isInGround()) {
            RigidBodyHandle.of(serverPlot).applyImpulseAtPoint(localPosition, localMotion.scale(serverPlot.getScale()));
        }
        final Vec3 setback = new Vec3(Math.signum(localMotion.x), Math.signum(localMotion.y), Math.signum(localMotion.z)).scale(0.05F);
        arrow.setPos(hit.getLocation().subtract(setback));
        this.setXRot((float) Math.toDegrees(Mth.atan2(localMotion.y, localMotion.horizontalDistance())));
        this.setYRot((float) Math.toDegrees(Mth.atan2(localMotion.x, localMotion.z)));
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
    }

    @Inject(method = "startFalling", at = @At("TAIL"))
    private void sable$startFalling(final CallbackInfo ci) {
        final SubLevel subLevel = Sable.HELPER.getContaining(this);
        
        if (subLevel != null) {
            EntitySubLevelUtil.kickEntity(subLevel, this);
        }
    }

    @Redirect(method = "shouldFall", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;noCollision(Lnet/minecraft/world/phys/AABB;)Z"))
    private boolean sable$noCollision(final Level level, final AABB aabb) {
        final boolean original = level.noCollision(this, aabb);

        if (!original) return false;

        return CanFallAtleastHelper.canFallAtleastWithSubLevels(level, aabb) == null;
    }
}
