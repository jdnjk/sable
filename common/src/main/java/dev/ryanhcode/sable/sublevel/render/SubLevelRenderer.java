package dev.ryanhcode.sable.sublevel.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import dev.ryanhcode.sable.SableClient;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.compatibility.SableIrisCompat;
import dev.ryanhcode.sable.render.dynamic_shade.PlotFaceLighting;
import dev.ryanhcode.sable.render.sky_light_shadow.SableSkyLightShadows;
import dev.ryanhcode.sable.api.sublevel.ClientSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.mixinterface.sublevel_render.vanilla.RenderSectionExtension;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.render.vanilla.VanillaChunkedSubLevelRenderData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.PrioritizeChunkUpdates;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DynamicGpuData;
import net.minecraft.client.renderer.DynamicGpuDataStorageMapped;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.jetbrains.annotations.Nullable;
import dev.ryanhcode.sable.mixin.sublevel_render.SectionRenderDispatcherAccessor;
import net.minecraft.client.renderer.SectionBufferBuilderPool;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.oit.OitRenderPassProvider;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/** Owns plot terrain independently of the world renderer (including when Sodium replaces it). */
public final class SubLevelRenderer implements ResourceManagerReloadListener {
    private static final ChunkSectionLayer[] LAYERS = ChunkSectionLayer.values();
    private static final SubLevelRenderer INSTANCE = new SubLevelRenderer();
    private final EnumMap<ChunkSectionLayer, List<Draw>> draws = new EnumMap<>(ChunkSectionLayer.class);
    private final Map<RenderPipeline, RenderPipeline> plotPipelines = new IdentityHashMap<>();
    private final Vector3d scratchPosition = new Vector3d();
    private final Vector3f scratchNormal = new Vector3f();
    private final org.joml.Quaternionf rotation = new org.joml.Quaternionf();
    private SectionRenderDispatcher sectionDispatcher;
    // Kept for the client lifetime: compile tasks of a disposed dispatcher may still release into it
    private @Nullable SectionBufferBuilderPool ownBufferPool;
    private DynamicGpuDataStorageMapped<DynamicGpuData.ChunkSectionInfo> sectionUniforms;
    private DynamicGpuDataStorageMapped<PlotFaceLighting> plotLighting;
    private ClientSubLevelContainer container;
    private boolean compilerDirty;
    private int visibleSections;

    private SubLevelRenderer() {
        for (final ChunkSectionLayer layer : LAYERS) {
            this.draws.put(layer, new ArrayList<>());
        }
    }

    public static SubLevelRenderer get() {
        return INSTANCE;
    }

    private static SectionCompiler newCompiler(final Minecraft minecraft) {
        final var models = minecraft.getModelManager();
        return new SectionCompiler(minecraft.options.ambientOcclusion().get(), minecraft.options.cutoutLeaves().get(),
                models.getBlockStateModelSet(), models.getFluidStateModelSet(), minecraft.getBlockColors());
    }

    public SectionRenderDispatcher sectionDispatcher() {
        if (this.sectionDispatcher == null) {
            final Minecraft minecraft = Minecraft.getInstance();
            // Plot meshes do not belong to the vanilla section visibility graph.
            final RenderBuffers buffers = minecraft.gameRenderer.renderBuffers();
            this.sectionDispatcher = new SectionRenderDispatcher(Util.backgroundExecutor(), buffers, newCompiler(minecraft), section -> {});
            // Renderers such as Sodium replace the vanilla pool with one that never hands out buffers,
            // which would leave every plot compile task queued forever
            if (buffers.sectionBufferPool().getClass() != SectionBufferBuilderPool.class) {
                if (this.ownBufferPool == null) {
                    this.ownBufferPool = SectionBufferBuilderPool.allocate(Math.clamp(Runtime.getRuntime().availableProcessors() / 2, 1, 4));
                }
                ((SectionRenderDispatcherAccessor) this.sectionDispatcher).sable$setBufferPool(this.ownBufferPool);
            }
            this.compilerDirty = false;
        }
        return this.sectionDispatcher;
    }

    public static Vec3 sectionCamera(final SectionRenderDispatcher.RenderSection section, final Vec3 fallback) {
        final Vec3 local = ((RenderSectionExtension) section).sable$getPlotCamera();
        return local != null ? local : fallback;
    }

    public static void setSectionCamera(final SectionRenderDispatcher.RenderSection section, final Vec3 position) {
        ((RenderSectionExtension) section).sable$setPlotCamera(position);
    }

    public void invalidateGeometry() {
        this.compilerDirty = true;
    }

    @Override
    public void onResourceManagerReload(final ResourceManager resources) {
        this.invalidateGeometry();
    }

    public void prepare(final ClientLevel level, final CameraRenderState camera, final PrioritizeChunkUpdates updates,
                        final GpuTextureView atlas, final float partialTick, final boolean improvedTransparency) {
        this.draws.values().forEach(List::clear);
        this.visibleSections = 0;
        final ClientSubLevelContainer active = SubLevelContainer.getContainer(level);
        if (active != this.container) {
            this.reset();
            this.container = active;
        }
        if (active == null || active.getAllSubLevels().isEmpty()) {
            return;
        }
        if (this.compilerDirty && this.sectionDispatcher != null) {
            this.sectionDispatcher.setCompiler(newCompiler(Minecraft.getInstance()));
            for (final ClientSubLevel subLevel : active.getAllSubLevels()) {
                subLevel.getRenderData().rebuild();
            }
            this.compilerDirty = false;
        }

        final SectionRenderDispatcher dispatcher = this.sectionDispatcher();
        dispatcher.setCameraPosition(camera.pos);
        final RenderRegionCache cache = new RenderRegionCache();
        for (final ClientSubLevel subLevel : active.getAllSubLevels()) {
            subLevel.getRenderData().compileSections(updates, cache, camera.pos);
        }
        dispatcher.lock();
        int maxIndices = 0;
        try {
            dispatcher.uploadTerrainBuffersToGpu();
            for (final ClientSubLevel subLevel : active.getAllSubLevels()) {
                final var bounds = subLevel.boundingBox();
                if (!camera.cullFrustum.isVisible(new AABB(bounds.minX(), bounds.minY(), bounds.minZ(), bounds.maxX(), bounds.maxY(), bounds.maxZ()))) {
                    continue;
                }
                maxIndices = Math.max(maxIndices, this.prepareSubLevel(subLevel, dispatcher, camera, atlas, partialTick));
            }
        } finally {
            dispatcher.unlock();
        }
        if (maxIndices != 0) {
            RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).requestIndexCount(maxIndices);
        }
        if (!improvedTransparency) {
            this.draws.get(ChunkSectionLayer.TRANSLUCENT).sort(Comparator.comparingDouble(Draw::distanceSquared).reversed());
        }
    }

    private int prepareSubLevel(final ClientSubLevel subLevel, final SectionRenderDispatcher dispatcher,
                                final CameraRenderState camera, final GpuTextureView atlas, final float partialTick) {
        final var pose = subLevel.renderPose(partialTick);
        final Vec3 world = camera.pos;
        final Vector3d local = pose.transformPositionInverse(this.scratchPosition.set(world.x, world.y, world.z));
        final int localX = Mth.floor(local.x), localY = Mth.floor(local.y), localZ = Mth.floor(local.z);
        final int worldX = camera.blockPos.getX(), worldY = camera.blockPos.getY(), worldZ = camera.blockPos.getZ();
        // The vanilla shader subtracts the world camera block and adds its fractional offset.
        // Offset integer origins to the local camera, and cancel the remaining fraction in the matrix.
        final Matrix4f transform = new Matrix4f(camera.viewRotationMatrix).rotate(pose.orientation().get(this.rotation))
                .scale((float) pose.scale().x(), (float) pose.scale().y(), (float) pose.scale().z())
                .translate((float) (localX - local.x - (worldX - world.x)), (float) (localY - local.y - (worldY - world.y)),
                        (float) (localZ - local.z - (worldZ - world.z)));
        GpuBufferSlice terrainUniform = null;
        GpuBufferSlice lightUniform = null;
        int maxIndices = 0;
        for (final var section : ((VanillaChunkedSubLevelRenderData) subLevel.getRenderData()).sections()) {
            final var renderer = section.renderer;
            final SectionMesh mesh = renderer.getSectionMesh();
            if (!mesh.hasRenderableLayers()) {
                continue;
            }
            GpuBufferSlice sectionUniform = null;
            final BlockPos origin = renderer.getRenderOrigin();
            for (final ChunkSectionLayer layer : LAYERS) {
                final SectionMesh.SectionDraw draw = mesh.getSectionDraw(layer);
                if (draw == null) {
                    continue;
                }
                final var buffers = dispatcher.getRenderSectionSlice(mesh, layer);
                if (buffers == null || draw.hasCustomIndexBuffer() && buffers.indexBuffer() == null) {
                    continue;
                }
                if (terrainUniform == null) {
                    terrainUniform = RenderSystem.getDynamicUniforms().writeTerrainTransform(transform, atlas.getWidth(0), atlas.getHeight(0));
                    if (this.plotLighting == null) {
                        this.plotLighting = new DynamicGpuDataStorageMapped<>("Sable plot face lighting", PlotFaceLighting.UNIFORM_SIZE,
                                GpuBuffer.USAGE_UNIFORM, 32);
                    }
                    lightUniform = this.plotLighting.writeData(PlotFaceLighting.rotated(((ClientLevel) subLevel.getLevel()).cardinalLighting(), this.rotation, this.scratchNormal));
                }
                if (sectionUniform == null) {
                    if (this.sectionUniforms == null) {
                        // Vanilla switches its section storage between uniforms and instance attributes.
                        // Keep our own ring so that an indirect world draw cannot invalidate these slices.
                        this.sectionUniforms = new DynamicGpuDataStorageMapped<>("Sable plot section uniforms",
                                DynamicGpuData.CHUNK_SECTION_UBO_SIZE, GpuBuffer.USAGE_UNIFORM, 128);
                    }
                    sectionUniform = this.sectionUniforms.writeData(new DynamicGpuData.ChunkSectionInfo(
                            origin.getX() - localX + worldX, origin.getY() - localY + worldY, origin.getZ() - localZ + worldZ, 1));
                    this.visibleSections++;
                }
                if (!draw.hasCustomIndexBuffer()) {
                    maxIndices = Math.max(maxIndices, draw.indexCount());
                }
                double distance = 0;
                if (layer.translucent()) {
                    final Vector3d center = pose.transformPosition(this.scratchPosition.set(origin.getX() + 8, origin.getY() + 8, origin.getZ() + 8));
                    distance = center.distanceSquared(world.x, world.y, world.z);
                }
                this.draws.get(layer).add(new Draw(terrainUniform, sectionUniform, lightUniform, buffers, draw, distance));
            }
        }
        return maxIndices;
    }

    public void drawGroup(final ChunkSectionLayerGroup group, final RenderPass pass, final GpuSampler sampler,
                          final GpuTextureView atlas, final boolean wireframe) {
        for (final ChunkSectionLayer layer : group.layers()) {
            this.drawLayer(layer, pass, sampler, atlas, wireframe ? RenderPipelines.WIREFRAME : layer.pipeline(false), true);
        }
    }

    public void drawOit(final GpuSampler sampler, final OitStage stage, final OitRenderPassProvider.Parameters params,
                        final GpuTextureView atlas) {
        if (this.draws.get(ChunkSectionLayer.TRANSLUCENT).isEmpty()) {
            return;
        }
        try (final RenderPass pass = OitRenderPassProvider.createRenderPass(stage, () -> "Sable plot terrain", params)) {
            this.drawLayer(ChunkSectionLayer.TRANSLUCENT, pass, sampler, atlas, RenderPipelines.OIT_TERRAIN.getPipeline(stage), stage == OitStage.ACCUMULATE);
        }
    }

    private void drawLayer(final ChunkSectionLayer layer, final RenderPass pass, final GpuSampler sampler,
                           final GpuTextureView atlas, final RenderPipeline pipeline, final boolean shaded) {
        final List<Draw> layerDraws = this.draws.get(layer);
        if (layerDraws.isEmpty()) {
            return;
        }
        final RenderPipeline plotPipeline = this.plotPipelines.computeIfAbsent(pipeline, source -> SableIrisCompat.inherit(source, plotPipeline(source, shaded)));
        final RenderPipeline lit = SableSkyLightShadows.INSTANCE.litPipeline(plotPipeline, pass);
        final RenderPipeline masked = layer.translucent() ? SableClient.WATER_OCCLUSION_RENDERER.maskedPipeline(lit, pass) : lit;
        pass.setPipeline(RenderSystem.getCompiledPipeline(masked));
        pass.setUniform("Sampler0", atlas, sampler);
        if (shaded) {
            pass.setUniform("Sampler2", Minecraft.getInstance().gameRenderer.lightmap(),
                    RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
        }
        this.submitLayer(layer, layerDraws, pass, shaded);
    }

    public int getVisibleSections() {
        return this.visibleSections;
    }

    public boolean hasShadowCasters() {
        return this.visibleSections != 0;
    }

    public void drawShadow(final RenderPass pass, final GpuTextureView atlas, final RenderPipeline solid,
                           final RenderPipeline cutout, final RenderPipeline translucent) {
        final GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        for (final ChunkSectionLayer layer : LAYERS) {
            final List<Draw> layerDraws = this.draws.get(layer);
            if (layerDraws.isEmpty()) {
                continue;
            }
            final RenderPipeline pipeline = switch (layer) {
                case SOLID -> solid;
                case CUTOUT -> cutout;
                case TRANSLUCENT -> translucent;
            };
            pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
            if (layer != ChunkSectionLayer.SOLID) {
                pass.setUniform("Sampler0", atlas, sampler);
            }
            this.submitLayer(layer, layerDraws, pass, false);
        }
    }

    private void submitLayer(final ChunkSectionLayer layer, final List<Draw> layerDraws, final RenderPass pass, final boolean shaded) {
        final var sequential = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        GpuBufferSlice lastTerrain = null;
        GpuBuffer lastVertex = null;
        GpuBuffer lastIndex = null;
        IndexType lastIndexType = null;
        for (final Draw draw : layerDraws) {
            if (draw.terrain != lastTerrain) {
                pass.setUniform("TerrainUniform", draw.terrain);
                if (shaded) {
                    pass.setUniform(PlotFaceLighting.UNIFORM, draw.lighting);
                }
                lastTerrain = draw.terrain;
            }
            pass.setUniform("ChunkSection", draw.section);
            final var buffers = draw.buffers;
            final var parameters = draw.parameters;
            if (buffers.vertexBuffer() != lastVertex) {
                lastVertex = buffers.vertexBuffer();
                pass.setVertexBuffer(0, lastVertex.slice());
            }
            final boolean custom = parameters.hasCustomIndexBuffer();
            final GpuBuffer index = custom ? buffers.indexBuffer() : sequential.getBuffer();
            final IndexType type = custom ? parameters.indexType() : sequential.type();
            if (index != lastIndex || type != lastIndexType) {
                pass.setIndexBuffer(index, type);
                lastIndex = index;
                lastIndexType = type;
            }
            final int firstIndex = custom ? (int) (buffers.indexBufferOffset() / type.bytes) : 0;
            final int baseVertex = (int) (buffers.vertexBufferOffset() / layer.vertexFormat().getVertexSize());
            pass.drawIndexed(parameters.indexCount(), 1, firstIndex, baseVertex, 0);
        }
    }

    private static RenderPipeline plotPipeline(final RenderPipeline source, final boolean shaded) {
        final RenderPipeline.Snippet state = new RenderPipeline.Snippet(source.getShaders(), Optional.of(source.getShaderDefines()),
                Optional.of(source.getBindGroupLayouts()), source.getColorTargetStates().toArray(ColorTargetState[]::new),
                source.getColorTargetStates().size(), Optional.ofNullable(source.getDepthStencilState()),
                Optional.of(source.getPolygonMode()), Optional.of(source.isCull()), source.getVertexFormatBindings().toArray(VertexFormat[]::new),
                Optional.of(source.getPrimitiveTopology()), source.pushConstantSize());
        final var builder = RenderPipeline.builder(state).withLocation(Sable.sablePath(source.getLocation().getPath() + "_plot"))
                .withVertexShader(Sable.sablePath("core/plot_terrain")).withShaderDefine("SABLE_PLOT");
        if (shaded) {
            builder.withBindGroupLayout(PlotFaceLighting.LAYOUT);
        }
        return builder.build();
    }

    public void endFrame() {
        this.draws.values().forEach(List::clear);
        if (this.sectionUniforms != null) {
            this.sectionUniforms.endFrame();
        }
        if (this.plotLighting != null) {
            this.plotLighting.endFrame();
        }
    }

    public void reset() {
        SableSkyLightShadows.INSTANCE.reset();
        this.draws.values().forEach(List::clear);
        if (this.container != null) {
            for (final ClientSubLevel subLevel : this.container.getAllSubLevels()) {
                subLevel.getRenderData().close();
            }
            this.container = null;
        }
        if (this.sectionDispatcher != null) {
            this.sectionDispatcher.dispose();
            this.sectionDispatcher = null;
        }
        if (this.sectionUniforms != null) {
            this.sectionUniforms.close();
            this.sectionUniforms = null;
        }
        if (this.plotLighting != null) {
            this.plotLighting.close();
            this.plotLighting = null;
        }
    }

    public void addDebugInfo(final Consumer<String> consumer) {
        consumer.accept("Sable terrain sections: " + this.visibleSections);
    }

    private record Draw(GpuBufferSlice terrain, GpuBufferSlice section, GpuBufferSlice lighting, SectionRenderDispatcher.RenderSectionBufferSlice buffers,
                        SectionMesh.SectionDraw parameters, double distanceSquared) {}
}
