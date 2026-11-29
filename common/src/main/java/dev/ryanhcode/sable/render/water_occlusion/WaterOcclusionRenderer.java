package dev.ryanhcode.sable.render.water_occlusion;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.compatibility.SableIrisCompat;
import dev.ryanhcode.sable.render.region.SimpleCulledRenderRegion;
import dev.ryanhcode.sable.sublevel.water_occlusion.WaterOcclusionContainer;
import foundry.veil.api.client.render.framebuffer.AdvancedFbo;
import foundry.veil.impl.client.render.vertex.MeshRenderTypeDraw;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/** Draws water-exclusion volumes into two reverse-Z depth textures. */
@ApiStatus.Internal
public class WaterOcclusionRenderer {
    private static final String CLOSE_SAMPLER = "SableCloseSampler";
    private static final String FAR_SAMPLER = "SableFarSampler";
    private static final BindGroupLayout MASK_LAYOUT = BindGroupLayout.builder()
            .withUniform(CLOSE_SAMPLER, UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform(FAR_SAMPLER, UniformType.COMBINED_IMAGE_SAMPLER).build();
    private static final RenderPipeline CLOSE = volumePipeline(true);
    private static final RenderPipeline FAR = volumePipeline(false);
    private static boolean enabled;

    private final Set<SimpleCulledRenderRegion> regions = new ObjectOpenHashSet<>();
    private final Map<RenderPipeline, RenderPipeline> maskedPipelines = new IdentityHashMap<>();
    private final Map<RenderPipeline, RenderPipeline> sodiumPipelines = new IdentityHashMap<>();
    private AdvancedFbo closeBuffer;
    private AdvancedFbo farBuffer;
    private Level level;

    public static boolean isEnabled() {
        return enabled;
    }

    public static void setIsEnabled(final boolean enabled) {
        WaterOcclusionRenderer.enabled = enabled;
    }

    @Nullable
    public SimpleCulledRenderRegion addRegion(final Collection<BlockPos> blocks) {
        if (blocks.isEmpty()) {
            return null;
        }
        final SimpleCulledRenderRegion region = new WaterOcclusionRenderRegion(blocks);
        this.regions.add(region);
        return region;
    }

    public void removeRegion(final SimpleCulledRenderRegion region) {
        if (region != null && this.regions.remove(region)) {
            region.free();
        }
    }

    public void prepare(final CameraRenderState camera, final float partialTick) {
        final var container = WaterOcclusionContainer.getContainer(this.level);
        if (!enabled || this.regions.isEmpty() || container == null) {
            this.freeFramebuffers();
            return;
        }
        final var target = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        if (this.closeBuffer == null || this.closeBuffer.getWidth() != target.width || this.closeBuffer.getHeight() != target.height) {
            this.freeFramebuffers();
            this.closeBuffer = AdvancedFbo.withSize(target.width, target.height).setDepthTextureBuffer().build(true);
            this.farBuffer = AdvancedFbo.withSize(target.width, target.height).setDepthTextureBuffer().build(true);
        }
        for (final SimpleCulledRenderRegion region : this.regions) {
            region.prepare(camera, partialTick);
        }
        this.drawMask(this.closeBuffer, CLOSE, "Sable water entry", container.isOccluded(camera.pos) ? 1.0 : 0.0);
        this.drawMask(this.farBuffer, FAR, "Sable water exit", 0.0);
    }

    private void drawMask(final AdvancedFbo fbo, final RenderPipeline pipeline, final String label, final double clear) {
        try (final RenderPass pass = fbo.createRenderPass(label, null, clear)) {
            RenderSystem.bindDefaultUniforms(pass);
            pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
            for (final SimpleCulledRenderRegion region : this.regions) {
                region.draw(pass);
            }
        }
    }

    private boolean bindMask(final RenderPass pass) {
        if (this.closeBuffer == null || SableIrisCompat.isShaderPackInUse()) {
            return false;
        }
        final var sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        pass.setUniform(CLOSE_SAMPLER, this.closeBuffer.getDepthTextureView(), sampler);
        pass.setUniform(FAR_SAMPLER, this.farBuffer.getDepthTextureView(), sampler);
        return true;
    }

    /**
     * Derives a Sodium terrain pipeline that keeps Sodium's shaders, with the {@code SABLE_WATER_MASK} discard that
     * {@code SodiumShaderPatcher} adds to them enabled.
     */
    public RenderPipeline sodiumMaskedPipeline(final RenderPipeline original, final RenderPass pass) {
        if (!this.bindMask(pass)) {
            return original;
        }
        return this.sodiumPipelines.computeIfAbsent(original, pipeline -> RenderPipeline.builder(MeshRenderTypeDraw.copyState(pipeline))
                .withLocation(Sable.sablePath("pipeline/water_mask/sodium/" + pipeline.getLocation().getPath()))
                .withShaderDefine("SABLE_WATER_MASK")
                .withBindGroupLayout(MASK_LAYOUT)
                .build());
    }

    public RenderPipeline maskedPipeline(final RenderPipeline original, final RenderPass pass) {
        if (!this.bindMask(pass)) {
            return original;
        }
        return this.maskedPipelines.computeIfAbsent(original, pipeline -> RenderPipeline.builder(MeshRenderTypeDraw.copyState(pipeline))
                .withLocation(Sable.sablePath("pipeline/water_mask/" + pipeline.getLocation().getPath()))
                .withBindGroupLayout(MASK_LAYOUT)
                .withFragmentShader(Sable.sablePath("core/occluded_terrain"))
                .build());
    }

    private static RenderPipeline volumePipeline(final boolean close) {
        final var shader = Sable.sablePath("core/water_volume");
        final var pipeline = RenderPipeline.builder()
                .withLocation(Sable.sablePath(close ? "pipeline/water_entry" : "pipeline/water_exit"))
                .withVertexShader(shader).withFragmentShader(shader)
                .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
                .withVertexBinding(0, DefaultVertexFormat.POSITION).withPrimitiveTopology(PrimitiveTopology.QUADS)
                .withCull(false).withDepthStencilState(DepthStencilState.DEFAULT);
        if (close) {
            pipeline.withShaderDefine("SABLE_WATER_VOLUME_CLOSE");
        }
        return pipeline.build();
    }

    private void freeFramebuffers() {
        if (this.closeBuffer != null) {
            this.closeBuffer.free();
            this.farBuffer.free();
            this.closeBuffer = null;
            this.farBuffer = null;
        }
    }

    public void update() {
        final var current = Minecraft.getInstance().level;
        if (current != this.level) {
            this.level = current;
            this.regions.forEach(SimpleCulledRenderRegion::free);
            this.regions.clear();
            this.freeFramebuffers();
        }
    }
}
