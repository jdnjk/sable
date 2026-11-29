package dev.ryanhcode.sable.mixin.respawn_point;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.JOMLConversion;
import dev.ryanhcode.sable.mixinterface.player_freezing.PlayerFreezeExtension;
import dev.ryanhcode.sable.mixinterface.respawn_point.ServerPlayerRespawnExtension;
import dev.ryanhcode.sable.network.packets.tcp.ClientboundFreezePlayerPacket;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.tracking_points.SubLevelTrackingPointSavedData;
import it.unimi.dsi.fastutil.Pair;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;
import java.util.UUID;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin implements ServerPlayerRespawnExtension {
    @Shadow @Final private MinecraftServer server;
    @Shadow public ServerGamePacketListenerImpl connection;
    @Shadow private ServerPlayer.@Nullable RespawnConfig respawnConfig;
    @Unique private @Nullable UUID sable$respawnPoint;
    @Unique private @Nullable Pair<UUID, Vector3d> sable$queuedFreeze;

    @Shadow
    private static Optional<ServerPlayer.RespawnPosAngle> findRespawnAndUseSpawnBlock(final ServerLevel level, final ServerPlayer.RespawnConfig config, final boolean consume) {
        throw new AssertionError();
    }

    @Override
    public @Nullable UUID sable$getRespawnPoint() {
        return this.sable$respawnPoint;
    }

    @Inject(method = "setRespawnPosition", at = @At("HEAD"))
    private void sable$setRespawnPoint(final ServerPlayer.@Nullable RespawnConfig config, final boolean showMessage, final CallbackInfo ci) {
        if (this.sable$respawnPoint != null && this.respawnConfig != null) {
            final ServerLevel previous = this.server.getLevel(this.respawnConfig.respawnData().dimension());
            if (previous != null) {
                SubLevelTrackingPointSavedData.getOrLoad(previous).removeTrackingPoint(this.sable$respawnPoint);
            }
            this.sable$respawnPoint = null;
        }
        if (config != null) {
            final var respawn = config.respawnData();
            final ServerLevel level = this.server.getLevel(respawn.dimension());
            if (level != null && Sable.HELPER.getContaining(level, respawn.pos()) instanceof final ServerSubLevel plot) {
                this.sable$respawnPoint = SubLevelTrackingPointSavedData.getOrLoad(level).generateTrackingPoint(Vec3.atCenterOf(respawn.pos()), plot);
            }
        }
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void sable$saveRespawnPoint(final ValueOutput output, final CallbackInfo ci) {
        output.storeNullable("RespawnPoint", UUIDUtil.CODEC, this.sable$respawnPoint);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void sable$readRespawnPoint(final ValueInput input, final CallbackInfo ci) {
        this.sable$respawnPoint = input.read("RespawnPoint", UUIDUtil.CODEC).orElse(null);
    }

    @Inject(method = "copyRespawnPosition", at = @At("HEAD"), cancellable = true)
    private void sable$copyRespawnPoint(final ServerPlayer oldPlayer, final CallbackInfo ci) {
        this.respawnConfig = oldPlayer.getRespawnConfig();
        this.sable$respawnPoint = ((ServerPlayerRespawnExtension) oldPlayer).sable$getRespawnPoint();
        ci.cancel();
    }

    @Override
    public void sable$takeQueuedFreezeFrom(final ServerPlayer oldPlayer) {
        final Pair<UUID, Vector3d> queuedFreeze = ((ServerPlayerRespawnExtension) oldPlayer).sable$getQueuedFreeze();
        if (queuedFreeze != null) {
            ((PlayerFreezeExtension) this).sable$freezeTo(queuedFreeze.first(), queuedFreeze.second());
            this.connection.send(new ClientboundCustomPayloadPacket(new ClientboundFreezePlayerPacket(queuedFreeze.first(), queuedFreeze.second())));
        }
    }

    @Override
    public @Nullable Pair<UUID, Vector3d> sable$getQueuedFreeze() {
        return this.sable$queuedFreeze;
    }

    @Redirect(method = "findRespawnPositionAndUseSpawnBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;findRespawnAndUseSpawnBlock(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer$RespawnConfig;Z)Ljava/util/Optional;"))
    private Optional<ServerPlayer.RespawnPosAngle> sable$findRespawnPoint(final ServerLevel level, final ServerPlayer.RespawnConfig config, final boolean consume) {
        this.sable$queuedFreeze = null;
        if (this.sable$respawnPoint == null) {
            return findRespawnAndUseSpawnBlock(level, config, consume);
        }
        final var point = SubLevelTrackingPointSavedData.getOrLoad(level).take(this.sable$respawnPoint, false);
        if (point == null) {
            this.sable$respawnPoint = null;
            return Optional.empty();
        }
        if (point.subLevelId() != null) {
            this.sable$queuedFreeze = Pair.of(point.subLevelId(), point.localAnchor());
        }
        return Optional.of(new ServerPlayer.RespawnPosAngle(JOMLConversion.toMojang(point.position()), config.respawnData().yaw(), config.respawnData().pitch()));
    }
}
