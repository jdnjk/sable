package dev.ryanhcode.sable.mixinhelpers.loaded_chunk_debug;

import dev.ryanhcode.sable.mixinterface.loaded_chunk_debug.DebugChunkProviderAttachments;
import dev.ryanhcode.sable.mixinterface.loaded_chunk_debug.DebugLevelChunkExtension;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.ApiStatus;

@ApiStatus.Internal
public final class SableChunkDebugRenderer {
    private SableChunkDebugRenderer() {}

    public static void emitGizmos(final double cameraY) {
        final Minecraft minecraft = Minecraft.getInstance();
        final var level = minecraft.level;
        final var entity = minecraft.getCameraEntity();
        if (level == null || entity == null) {
            return;
        }
        final long time = System.currentTimeMillis();
        final int bottom = level.getMinY();
        final int top = level.getMaxY() + 1;
        final var attachments = (DebugChunkProviderAttachments) level.getChunkSource();
        for (final LevelChunk chunk : attachments.sable$loadedChunks()) {
            final var pos = chunk.getPos();
            final float age = Mth.clamp(time - ((DebugLevelChunkExtension) chunk).sable$getLastUpdate(), 0, 1000) / 1000.0f;
            final double offset = (1 - age) / 10;
            final int color = ARGB.colorFromFloat(1, 1 - age, age, 0);
            ring(pos.getMinBlockX(), bottom + Math.copySign(offset, cameraY - bottom), pos.getMinBlockZ(), color);
            ring(pos.getMinBlockX(), top + Math.copySign(offset, cameraY - top), pos.getMinBlockZ(), color);
        }
        final var pos = entity.chunkPosition();
        for (int x = pos.getMinBlockX(); x <= pos.getMinBlockX() + 16; x += 16) {
            for (int z = pos.getMinBlockZ(); z <= pos.getMinBlockZ() + 16; z += 16) {
                Gizmos.line(new Vec3(x, bottom, z), new Vec3(x, top, z), ARGB.color(255, 255, 255, 0), 1);
            }
        }
        for (int y = bottom; y <= top; y += 16) {
            ring(pos.getMinBlockX(), y, pos.getMinBlockZ(), ARGB.color(255, 0, 0, 255));
        }
    }

    private static void ring(final int x, final double y, final int z, final int color) {
        Gizmos.rect(new Vec3(x, y, z), new Vec3(x + 16, y, z), new Vec3(x + 16, y, z + 16), new Vec3(x, y, z + 16),
                GizmoStyle.stroke(color, 1));
    }
}