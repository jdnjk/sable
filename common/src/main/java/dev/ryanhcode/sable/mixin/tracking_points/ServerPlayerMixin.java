package dev.ryanhcode.sable.mixin.tracking_points;

import dev.ryanhcode.sable.mixinterface.player_freezing.PlayerFreezeExtension;
import dev.ryanhcode.sable.sublevel.tracking_points.SubLevelTrackingPointSavedData;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {

    @Shadow public abstract ServerLevel level();

    @Unique private boolean sable$skipSavedVehicle;

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void sable$restoreLoginPoint(final ValueInput input, final CallbackInfo ci) {
        this.sable$skipSavedVehicle = false;
        input.read("LoginPoint", UUIDUtil.CODEC).ifPresent(id -> {
            final var point = SubLevelTrackingPointSavedData.getOrLoad(this.level()).take(id, true);
            if (point == null) {
                return;
            }
            final ServerPlayer self = (ServerPlayer) (Object) this;
            final var position = point.position();
            self.setPos(position.x(), position.y(), position.z());
            self.setOldPosAndRot();
            if (point.subLevelId() != null) {
                ((PlayerFreezeExtension) self).sable$freezeTo(point.subLevelId(), point.localAnchor().add(0.0, 0.2, 0.0));
            }
            this.sable$skipSavedVehicle = true;
        });
    }

    @Inject(method = "loadAndSpawnParentVehicle", at = @At("HEAD"), cancellable = true)
    private void sable$skipVehicleAtLoginPoint(final ValueInput input, final CallbackInfo ci) {
        if (this.sable$skipSavedVehicle) {
            this.sable$skipSavedVehicle = false;
            ci.cancel();
        }
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void sable$saveLoginPoint(final ValueOutput output, final CallbackInfo ci) {
        final SubLevelTrackingPointSavedData data = SubLevelTrackingPointSavedData.getOrLoad(this.level());
        final UUID loginPointUUID = data.generateTrackingPoint((ServerPlayer) (Object) this);
        if (loginPointUUID != null) {
            output.store("LoginPoint", UUIDUtil.CODEC, loginPointUUID);
        }
    }

}
