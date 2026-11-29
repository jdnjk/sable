package dev.ryanhcode.sable.util;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3d;

public final class RainOcclusion {
    private RainOcclusion() {
    }

    public static int getHeight(final Level level, final int x, final int z, final int offset) {
        final var plots = Sable.HELPER.getAllIntersecting(level, new BoundingBox3d(x, level.getMinY(), z, x + 1, level.getMaxY() + 1, z + 1)).iterator();
        if (!plots.hasNext()) {
            return Integer.MIN_VALUE;
        }
        final LevelAccelerator accelerator = new LevelAccelerator(level);
        final BlockPos.MutableBlockPos blockPos = new BlockPos.MutableBlockPos();
        final Vector3d point = new Vector3d();
        final Vector3d localUp = new Vector3d();
        int maxHeight = Integer.MIN_VALUE;
        while (plots.hasNext()) {
            final SubLevel plot = plots.next();
            final var pose = plot.logicalPose();
            pose.transformPositionInverse(point.set(x + 0.5, plot.boundingBox().maxY(), z + 0.5));
            pose.transformNormalInverse(localUp.set(0, 1, 0));
            final double height = plot.boundingBox().maxY() - plot.boundingBox().minY();
            for (int step = 0; step < height; step++) {
                final BlockState state = accelerator.getBlockState(blockPos.set(point.x, point.y, point.z));
                if (state.isSolid() || !state.getFluidState().isEmpty()) {
                    pose.transformPosition(point);
                    maxHeight = (int) Math.max(maxHeight, point.y + offset);
                    break;
                }
                point.sub(localUp);
            }
        }
        return maxHeight;
    }
}
