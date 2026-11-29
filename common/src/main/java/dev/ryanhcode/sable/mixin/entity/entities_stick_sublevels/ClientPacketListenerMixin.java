package dev.ryanhcode.sable.mixin.entity.entities_stick_sublevels;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.mixinterface.entity.entities_stick_sublevels.EntityStickExtension;
import dev.ryanhcode.sable.mixinterface.entity.entities_stick_sublevels.packet_mixin.PacketActuallyInSubLevelExtension;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.PositionPath;
import net.minecraft.world.entity.PositionStep;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Set;
import java.util.function.UnaryOperator;

@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
    @Shadow private ClientLevel level;

    @WrapOperation(method = "handleTeleportEntity", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;setValuesFromPositionPacket(Lnet/minecraft/world/entity/PositionMoveRotation;Ljava/util/Set;Lnet/minecraft/world/entity/Entity;Z)Z"))
    private boolean sable$teleport(final PositionMoveRotation change, final Set<Relative> relatives, final Entity entity, final boolean interpolate,
                                  final Operation<Boolean> original, @Local(argsOnly = true) final ClientboundTeleportEntityPacket packet) {
        final var absolute = PositionMoveRotation.calculateAbsolute(PositionMoveRotation.of(entity), change, relatives);
        final boolean inside = sable$isInside(packet);
        final PositionPath path = this.sable$plotPath(entity, PositionPath.of(absolute.position()), inside);
        if (path == null) {
            entity.setDeltaMovement(absolute.deltaMovement());
            entity.moveOrInterpolateTo(absolute.yRot(), absolute.xRot());
            return true;
        }
        if (path.endPosition().equals(absolute.position())) {
            return original.call(change, relatives, entity, interpolate);
        }
        final var projected = new PositionMoveRotation(path.endPosition(), absolute.deltaMovement(), absolute.yRot(), absolute.xRot());
        return original.call(projected, Set.of(), entity, interpolate);
    }

    @WrapOperation(method = "handleMoveEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;moveOrInterpolateTo(Lnet/minecraft/world/entity/PositionPath;FF)V"))
    private void sable$moveWithRotation(final Entity entity, final PositionPath path, final float yaw, final float pitch,
                                         final Operation<Void> original, @Local(argsOnly = true) final ClientboundMoveEntityPacket packet) {
        final PositionPath projected = this.sable$plotPath(entity, path, sable$isInside(packet));
        if (projected != null) {
            original.call(entity, projected, yaw, pitch);
        } else {
            entity.moveOrInterpolateTo(yaw, pitch);
        }
    }

    @WrapOperation(method = "handleMoveEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;moveOrInterpolateTo(Lnet/minecraft/world/entity/PositionPath;)V"))
    private void sable$move(final Entity entity, final PositionPath path, final Operation<Void> original,
                            @Local(argsOnly = true) final ClientboundMoveEntityPacket packet) {
        final PositionPath projected = this.sable$plotPath(entity, path, sable$isInside(packet));
        if (projected != null) {
            original.call(entity, projected);
        }
    }

    @WrapOperation(method = "handleEntityPositionSync", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;moveOrInterpolateTo(Lnet/minecraft/world/entity/PositionPath;FF)V"))
    private void sable$sync(final Entity entity, final PositionPath path, final float yaw, final float pitch,
                            final Operation<Void> original, @Local(argsOnly = true) final ClientboundEntityPositionSyncPacket packet) {
        final PositionPath projected = this.sable$plotPath(entity, path, sable$isInside(packet));
        if (projected != null) {
            original.call(entity, projected, yaw, pitch);
        } else {
            entity.moveOrInterpolateTo(yaw, pitch);
        }
    }

    @WrapOperation(method = "handleEntityPositionSync", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;snapTo(Lnet/minecraft/world/phys/Vec3;FF)V"))
    private void sable$snap(final Entity entity, final Vec3 pos, final float yaw, final float pitch,
                            final Operation<Void> original, @Local(argsOnly = true) final ClientboundEntityPositionSyncPacket packet) {
        final PositionPath projected = this.sable$plotPath(entity, packet.position(), sable$isInside(packet));
        if (projected != null) {
            original.call(entity, projected.endPosition(), yaw, pitch);
        } else {
            entity.moveOrInterpolateTo(yaw, pitch);
        }
    }

    @Unique
    private static boolean sable$isInside(final Object packet) {
        return packet instanceof final PacketActuallyInSubLevelExtension extension && extension.sable$isActuallyInSubLevel();
    }

    @Unique
    private PositionPath sable$plotPath(final Entity entity, final PositionPath path, final boolean inside) {
        final Vec3 target = path.endPosition();
        final var plot = Sable.HELPER.getContaining(this.level, target);
        final EntityStickExtension extension = (EntityStickExtension) entity;
        if (!inside) {
            if (plot != null) {
                if (!(entity instanceof LivingEntity)) {
                    return sable$transformPath(path, plot.logicalPose()::transformPosition);
                }
                final Vec3 oldLocal = extension.sable$getPlotPosition();
                if (oldLocal == null) {
                    extension.sable$setPlotPosition(plot.logicalPose().transformPositionInverse(entity.position()));
                } else {
                    final var previous = Sable.HELPER.getContaining(this.level, oldLocal);
                    if (previous != null && plot != previous) {
                        extension.sable$setPlotPosition(plot.logicalPose().transformPositionInverse(previous.logicalPose().transformPosition(oldLocal)));
                    }
                }
                extension.sable$plotLerpTo(target, Math.max(1, entity.getType().updateInterval()));
                return null;
            }
            final var container = SubLevelContainer.getContainer(this.level);
            if (container != null && container.inBounds(BlockPos.containing(target))) {
                return null;
            }
        }
        final var previous = Sable.HELPER.getContaining(this.level, entity.position());
        if (inside && plot != null && previous != plot) {
            final Vec3 world = previous == null ? entity.position() : previous.logicalPose().transformPosition(entity.position());
            entity.setPos(plot.logicalPose().transformPositionInverse(world));
            entity.setOldPosAndRot();
        } else if (previous != null && plot == null) {
            entity.setPos(previous.logicalPose().transformPosition(entity.position()));
            entity.setOldPosAndRot();
        }
        extension.sable$setPlotPosition(null);
        return path;
    }

    @Unique
    private static PositionPath sable$transformPath(final PositionPath path, final UnaryOperator<Vec3> transform) {
        if (path instanceof final PositionPath.Stepped stepped) {
            return PositionPath.stepped(stepped.steps().stream().map(step -> new PositionStep(transform.apply(step.position()), step.tickOffset())).toList());
        }
        return PositionPath.of(transform.apply(path.endPosition()));
    }
}