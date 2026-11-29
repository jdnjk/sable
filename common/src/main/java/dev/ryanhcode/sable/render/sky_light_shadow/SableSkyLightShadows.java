package dev.ryanhcode.sable.render.sky_light_shadow;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.compatibility.SableIrisCompat;
import dev.ryanhcode.sable.sublevel.render.SubLevelRenderer;
import foundry.veil.api.client.render.framebuffer.AdvancedFbo;
import foundry.veil.impl.client.render.vertex.MeshRenderTypeDraw;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;

import java.util.IdentityHashMap;
import java.util.Map;

/** A top-down depth pass of plot geometry; the main view samples it when computing skylight. */
public final class SableSkyLightShadows {
    public static final SableSkyLightShadows INSTANCE = new SableSkyLightShadows();
    private static final int RESOLUTION = 1024;
    private static final float RADIUS = 128.0f;
    private static final String SHADOW_PROJECTION = "SableShadowProjection";
    private static final String SHADOW_SAMPLER = "SableShadowSampler";
    private static final BindGroupLayout SHADOW_LAYOUT = BindGroupLayout.builder()
            .withUniform(SHADOW_PROJECTION, UniformType.UNIFORM_BUFFER)
            .withUniform(SHADOW_SAMPLER, UniformType.COMBINED_IMAGE_SAMPLER).build();
    private static final RenderPipeline SOLID = depthPipeline(ChunkSectionLayer.SOLID, 0);
    private static final RenderPipeline CUTOUT = depthPipeline(ChunkSectionLayer.CUTOUT, 0.5f);
    private static final RenderPipeline TRANSLUCENT = depthPipeline(ChunkSectionLayer.TRANSLUCENT, 0.1f);
    private static volatile boolean enabled;

    private final Map<RenderPipeline, RenderPipeline> litPipelines = new IdentityHashMap<>();
    private final Map<RenderPipeline, RenderPipeline> sodiumPipelines = new IdentityHashMap<>();
    private AdvancedFbo shadowMap;
    private GpuBufferSlice shadowProjection;

    private SableSkyLightShadows() {}

    public static boolean isEnabled() {
        return enabled;
    }

    public static void setIsEnabled(final boolean enabled) {
        SableSkyLightShadows.enabled = enabled;
    }

    public void prepare(final SubLevelRenderer terrain, final CameraRenderState camera, final GpuTextureView atlas) {
        this.shadowProjection = null;
        if (!enabled || !terrain.hasShadowCasters()) {
            if (!enabled) {
                this.reset();
            }
            return;
        }
        if (this.shadowMap == null) {
            this.shadowMap = AdvancedFbo.withSize(RESOLUTION, RESOLUTION).setDepthTextureBuffer().build(true);
        }
        final Matrix4f projection = new Matrix4f().setOrtho(-RADIUS, RADIUS, -RADIUS, RADIUS, RADIUS * 2, 0.5f, true)
                .rotateX((float) (Math.PI / 2)).translate(0, -RADIUS, 0)
                .mul(new Matrix4f(camera.viewRotationMatrix).invert());
        final var device = RenderSystem.getDevice();
        final var alignment = device.getDeviceInfo().limits().minUniformOffsetAlignment();
        try (final MemoryStack stack = MemoryStack.stackPush()) {
            final var data = Std140Builder.onStack(stack, RenderSystem.PROJECTION_MATRIX_UBO_SIZE).putMat4f(projection).get();
            this.shadowProjection = device.createCommandEncoder().transientMemory().uploadGpu(data, alignment, GpuBuffer.USAGE_UNIFORM);
        }
        try (final RenderPass pass = this.shadowMap.createRenderPass("Sable skylight shadows", null, 0.0)) {
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("Projection", this.shadowProjection);
            terrain.drawShadow(pass, atlas, SOLID, CUTOUT, TRANSLUCENT);
        }
    }

    private boolean bindShadow(final RenderPipeline pipeline, final RenderPass pass) {
        if (this.shadowProjection == null || pipeline.getShaderDefines().flags().contains("OIT_ALPHA_ONLY") || SableIrisCompat.isShaderPackInUse()) {
            return false;
        }
        pass.setUniform(SHADOW_PROJECTION, this.shadowProjection);
        pass.setUniform(SHADOW_SAMPLER, this.shadowMap.getDepthTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
        return true;
    }

    /**
     * Derives a Sodium terrain pipeline that keeps Sodium's shaders, with the {@code SABLE_SKY_SHADOW} code that
     * {@code SodiumShaderPatcher} adds to them enabled.
     */
    public RenderPipeline sodiumLitPipeline(final RenderPipeline pipeline, final RenderPass pass) {
        if (!this.bindShadow(pipeline, pass)) {
            return pipeline;
        }
        return this.sodiumPipelines.computeIfAbsent(pipeline, source -> RenderPipeline.builder(MeshRenderTypeDraw.copyState(source))
                .withLocation(Sable.sablePath("pipeline/skylight/sodium/" + source.getLocation().getPath()))
                .withShaderDefine("SABLE_SKY_SHADOW")
                .withBindGroupLayout(SHADOW_LAYOUT)
                .build());
    }

    public RenderPipeline litPipeline(final RenderPipeline pipeline, final RenderPass pass) {
        if (!this.bindShadow(pipeline, pass)) {
            return pipeline;
        }
        return this.litPipelines.computeIfAbsent(pipeline, source -> RenderPipeline.builder(MeshRenderTypeDraw.copyState(source))
                .withLocation(Sable.sablePath("pipeline/skylight/" + source.getLocation().getPath()))
                .withVertexShader(Sable.sablePath("core/plot_terrain"))
                .withShaderDefine("SABLE_SKY_SHADOW")
                .withBindGroupLayout(SHADOW_LAYOUT)
                .build());
    }

    private static RenderPipeline depthPipeline(final ChunkSectionLayer layer, final float alphaCutout) {
        final var builder = RenderPipeline.builder().withLocation(Sable.sablePath("pipeline/shadow/" + layer.label()))
                .withVertexShader(Sable.sablePath("core/plot_terrain"))
                .withFragmentShader(Sable.sablePath("core/plot_shadow"))
                .withShaderDefine("SABLE_SHADOW_MAP")
                .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                .withBindGroupLayout(BindGroupLayouts.GLOBALS)
                .withBindGroupLayout(BindGroupLayouts.TERRAIN_INFO)
                .withBindGroupLayout(BindGroupLayouts.CHUNK_SECTION)
                .withVertexBinding(0, layer.vertexFormat()).withPrimitiveTopology(PrimitiveTopology.QUADS)
                .withDepthStencilState(DepthStencilState.DEFAULT).withCull(false);
        if (alphaCutout != 0) {
            builder.withShaderDefine("ALPHA_CUTOUT", alphaCutout).withBindGroupLayout(BindGroupLayouts.SAMPLER0);
        }
        return builder.build();
    }

    public void reset() {
        this.shadowProjection = null;
        if (this.shadowMap != null) {
            this.shadowMap.free();
            this.shadowMap = null;
        }
    }
}
