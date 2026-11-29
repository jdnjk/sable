package dev.ryanhcode.sable.render.dynamic_shade;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.UniformType;
import net.minecraft.client.renderer.DynamicGpuDataStorage;
import net.minecraft.world.level.CardinalLighting;
import org.joml.Quaternionfc;
import org.joml.Vector3f;

import java.nio.ByteBuffer;

public record PlotFaceLighting(float down, float up, float north, float south, float west, float east) implements DynamicGpuDataStorage.DynamicGpuData {
    public static final String UNIFORM = "SablePlotFaceLighting";
    public static final int UNIFORM_SIZE = 32;
    public static final BindGroupLayout LAYOUT = BindGroupLayout.builder().withUniform(UNIFORM, UniformType.UNIFORM_BUFFER).build();

    public static PlotFaceLighting rotated(final CardinalLighting light, final Quaternionfc rotation, final Vector3f scratch) {
        rotation.transform(1, 0, 0, scratch);
        final float east = brightness(light, scratch.x, scratch.y, scratch.z);
        final float west = brightness(light, -scratch.x, -scratch.y, -scratch.z);
        rotation.transform(0, 1, 0, scratch);
        final float up = brightness(light, scratch.x, scratch.y, scratch.z);
        final float down = brightness(light, -scratch.x, -scratch.y, -scratch.z);
        rotation.transform(0, 0, 1, scratch);
        final float south = brightness(light, scratch.x, scratch.y, scratch.z);
        final float north = brightness(light, -scratch.x, -scratch.y, -scratch.z);
        return new PlotFaceLighting(down, up, north, south, west, east);
    }

    private static float brightness(final CardinalLighting light, final float x, final float y, final float z) {
        return x * x * (x < 0.0f ? light.west() : light.east())
                + y * y * Math.abs(y) * (y < 0.0f ? light.down() : light.up())
                + z * z * (z < 0.0f ? light.north() : light.south());
    }

    @Override
    public void write(final ByteBuffer buffer) {
        Std140Builder.intoBuffer(buffer).putVec4(1.0f, this.down, this.up, this.north).putVec4(this.south, this.west, this.east, 1.0f);
    }
}
