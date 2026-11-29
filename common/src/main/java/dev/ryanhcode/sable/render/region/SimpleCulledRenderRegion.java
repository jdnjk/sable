package dev.ryanhcode.sable.render.region;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import foundry.veil.api.client.render.vertex.VertexArray;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.ApiStatus;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3i;

import java.util.Collection;

@ApiStatus.Internal
public abstract class SimpleCulledRenderRegion {
    private Collection<BlockPos> unbuiltData;
    private VertexArray buffer;
    private GpuBufferSlice transform;
    private Vec3 origin;

    public SimpleCulledRenderRegion(final Collection<BlockPos> blocks) {
        this.unbuiltData = blocks;
    }

    public void prepare(final CameraRenderState camera, final float partialTick) {
        if (this.buffer == null) {
            this.build();
        }

        final Minecraft client = Minecraft.getInstance();
        final SubLevel subLevel = Sable.HELPER.getContaining(client.level, this.origin);

        Vec3 globalOrigin = this.origin;
        final Matrix4f modelView = new Matrix4f(camera.viewRotationMatrix);
        if (subLevel instanceof final ClientSubLevel clientSubLevel) {
            final Pose3dc renderPose = clientSubLevel.renderPose(partialTick);
            globalOrigin = renderPose.transformPosition(globalOrigin);
            modelView.translate((float) (globalOrigin.x - camera.pos.x), (float) (globalOrigin.y - camera.pos.y),
                    (float) (globalOrigin.z - camera.pos.z));
            modelView.rotate(renderPose.orientation().get(new Quaternionf()));
            modelView.scale((float) renderPose.scale().x(), (float) renderPose.scale().y(), (float) renderPose.scale().z());
        } else {
            modelView.translate((float) (globalOrigin.x - camera.pos.x), (float) (globalOrigin.y - camera.pos.y),
                    (float) (globalOrigin.z - camera.pos.z));
        }
        this.transform = RenderSystem.getDynamicUniforms().writeTransform(modelView);
    }

    public void draw(final RenderPass pass) {
        pass.setUniform("DynamicTransforms", this.transform);
        this.buffer.draw(pass);
    }

    public void build() {
        final BlockPos firstBlock = this.unbuiltData.stream().findFirst().orElseThrow();
        final Vector3i minBlock = new Vector3i(firstBlock.getX(), firstBlock.getY(), firstBlock.getZ());
        final Vector3i maxBlock = new Vector3i(firstBlock.getX(), firstBlock.getY(), firstBlock.getZ());
        final Vector3i currentBlock = new Vector3i();

        for (final BlockPos block : this.unbuiltData) {
            currentBlock.set(block.getX(), block.getY(), block.getZ());
            minBlock.min(currentBlock);
            maxBlock.max(currentBlock);
        }

        int gridSize = maxBlock.x() - minBlock.x() + 1;
        gridSize = Math.max(gridSize, maxBlock.y() - minBlock.y() + 1);
        gridSize = Math.max(gridSize, maxBlock.z() - minBlock.z() + 1);

        final BlockPos originBlock = new BlockPos(minBlock.x(), minBlock.y(), minBlock.z());
        this.origin = Vec3.atLowerCornerOf(originBlock);

        final SimpleCulledRenderRegionBuilder builder = this.createMeshBuilder(gridSize);

        for (final BlockPos blockPos : this.unbuiltData) {
            builder.add(blockPos.getX() - originBlock.getX(), blockPos.getY() - originBlock.getY(), blockPos.getZ() - originBlock.getZ());
        }

        builder.buildNoGreedy();

        try (final ByteBufferBuilder bytes = new ByteBufferBuilder(1024)) {
            final BufferBuilder vertices = new BufferBuilder(bytes, PrimitiveTopology.QUADS, this.getVertexFormat());
            builder.render(new Matrix4f(), vertices);
            this.buffer = VertexArray.create();
            this.buffer.upload(vertices.buildOrThrow(), VertexArray.DrawUsage.STATIC);
        }
        this.unbuiltData = null;
    }

    public Vec3 getOrigin() {
        return this.origin;
    }

    public abstract SimpleCulledRenderRegionBuilder createMeshBuilder(int gridSize);

    public abstract VertexFormat getVertexFormat();

    public void free() {
        if (this.buffer != null) {
            this.buffer.close();
        }
    }
}
