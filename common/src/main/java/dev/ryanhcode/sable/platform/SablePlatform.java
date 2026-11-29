package dev.ryanhcode.sable.platform;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

@ApiStatus.Internal
public interface SablePlatform {
    SablePlatform INSTANCE = SablePlatformUtil.load(SablePlatform.class);

    /**
     * Checks if the specified level is a wrapped level from Create.
     *
     * @param level The level to check
     * @return If the level is wrapped
     */
    boolean isWrappedLevel(@Nullable final Level level);

    boolean isBlockstateLadder(BlockState state, Level level, BlockPos pos, LivingEntity entity);

    default boolean isPushedByFluid(final Entity entity, final FluidState state) {
        return entity.isPushedByFluid();
    }
}
