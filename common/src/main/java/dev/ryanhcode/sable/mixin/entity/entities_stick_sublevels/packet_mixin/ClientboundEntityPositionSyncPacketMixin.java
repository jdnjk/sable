package dev.ryanhcode.sable.mixin.entity.entities_stick_sublevels.packet_mixin;

import dev.ryanhcode.sable.mixinterface.entity.entities_stick_sublevels.packet_mixin.PacketActuallyInSubLevelExtension;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientboundEntityPositionSyncPacket.class)
public abstract class ClientboundEntityPositionSyncPacketMixin implements PacketActuallyInSubLevelExtension {
    @Shadow @Final @Mutable private static StreamCodec<FriendlyByteBuf, ClientboundEntityPositionSyncPacket> STREAM_CODEC;
    @Unique private boolean sable$actuallyInSubLevel;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void sable$extendPositionCodec(final CallbackInfo ci) {
        final var codec = STREAM_CODEC;
        STREAM_CODEC = StreamCodec.of((buf, packet) -> {
            codec.encode(buf, packet);
            buf.writeBoolean(((PacketActuallyInSubLevelExtension) (Object) packet).sable$isActuallyInSubLevel());
        }, buf -> {
            final var packet = codec.decode(buf);
            ((PacketActuallyInSubLevelExtension) (Object) packet).sable$setActuallyInSubLevel(buf.readBoolean());
            return packet;
        });
    }

    @Override
    public void sable$setActuallyInSubLevel(final boolean inside) {
        this.sable$actuallyInSubLevel = inside;
    }

    @Override
    public boolean sable$isActuallyInSubLevel() {
        return this.sable$actuallyInSubLevel;
    }
}
