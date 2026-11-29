package dev.ryanhcode.sable.mixin.plot;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.SableCommonEvents;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hooks into setBlockState to notify plots & plot chunk holders of block changes.
 */
@Mixin(LevelChunk.class)
public class LevelChunkMixin {

    @Shadow
    @Final
    private Level level;

    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void sable$postSetBlockState(final BlockPos pos, final BlockState state, final int flags,
                                         final CallbackInfoReturnable<BlockState> cir) {
        if (cir.getReturnValue() != null) {
            final SubLevel subLevel = Sable.HELPER.getContaining(this.level, pos);
            if (subLevel != null) {
                subLevel.getPlot().onBlockChange(pos, state);
            }
        }
    }

    @WrapOperation(method = "setBlockState", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/LevelChunkSection;setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState sable$setBlockState(final LevelChunkSection instance, final int x, final int y, final int z,
                                          final BlockState newState, final Operation<BlockState> original,
                                          @Local(argsOnly = true) final BlockPos pos) {
        final BlockState oldState = original.call(instance, x, y, z, newState);

        if (this.level instanceof final ServerLevel serverLevel && oldState != newState) {
            SableCommonEvents.handleBlockChange(serverLevel, (LevelChunk) (Object) this, pos.getX(), pos.getY(), pos.getZ(), oldState, newState);
        }

        return oldState;
    }


}
