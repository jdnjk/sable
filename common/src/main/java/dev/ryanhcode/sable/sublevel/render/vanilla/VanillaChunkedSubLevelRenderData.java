package dev.ryanhcode.sable.sublevel.render.vanilla;

import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import dev.ryanhcode.sable.sublevel.render.SubLevelRenderData;
import dev.ryanhcode.sable.sublevel.render.SubLevelRenderer;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;
import net.minecraft.client.PrioritizeChunkUpdates;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;

/** Stores only sections in loaded plot chunks. Meshes are owned by the render dispatcher. */
public final class VanillaChunkedSubLevelRenderData implements SubLevelRenderData {
    private final ClientSubLevel subLevel;
    private final Long2ObjectOpenHashMap<Section> sections = new Long2ObjectOpenHashMap<>();
    private final ReferenceLinkedOpenHashSet<Section> dirty = new ReferenceLinkedOpenHashSet<>();
    private boolean needsResize = true;

    public VanillaChunkedSubLevelRenderData(final ClientSubLevel subLevel) {
        this.subLevel = subLevel;
    }

    public void resize() {
        this.needsResize = true;
    }

    private static boolean inBounds(final BoundingBox3ic bounds, final int x, final int y, final int z) {
        return bounds != null && bounds.volume() > 0
                && x >= (bounds.minX() >> 4) && x <= (bounds.maxX() >> 4)
                && y >= (bounds.minY() >> 4) && y <= (bounds.maxY() >> 4)
                && z >= (bounds.minZ() >> 4) && z <= (bounds.maxZ() >> 4);
    }

    private void updateSections(final SectionRenderDispatcher dispatcher) {
        this.needsResize = false;
        final var plot = this.subLevel.getPlot();
        final var bounds = plot.getBoundingBox();
        final var iterator = this.sections.long2ObjectEntrySet().fastIterator();
        while (iterator.hasNext()) {
            final var entry = iterator.next();
            final long node = entry.getLongKey();
            final int x = SectionPos.x(node);
            final int y = SectionPos.y(node);
            final int z = SectionPos.z(node);
            if (!inBounds(bounds, x, y, z) || plot.getChunk(plot.toLocal(new ChunkPos(x, z))) == null) {
                final Section removed = entry.getValue();
                removed.renderer.reset();
                this.dirty.remove(removed);
                iterator.remove();
            }
        }

        if (bounds == null || bounds.volume() <= 0) {
            return;
        }
        for (final PlotChunkHolder holder : plot.getLoadedChunks()) {
            final ChunkPos pos = holder.getChunk().getPos();
            if (!inBounds(bounds, pos.x(), bounds.minY() >> 4, pos.z())) {
                continue;
            }
            for (int y = bounds.minY() >> 4; y <= bounds.maxY() >> 4; y++) {
                final long node = SectionPos.asLong(pos.x(), y, pos.z());
                if (!this.sections.containsKey(node)) {
                    final Section section = new Section(dispatcher.new RenderSection(-1, node));
                    this.sections.put(node, section);
                    this.dirty.add(section);
                }
            }
        }
    }

    @Override
    public void rebuild() {
        this.dirty.addAll(this.sections.values());
    }

    @Override
    public void compileSections(final PrioritizeChunkUpdates updates, final RenderRegionCache cache, final Vec3 cameraPosition) {
        if (this.needsResize) {
            this.updateSections(SubLevelRenderer.get().sectionDispatcher());
        }
        if (this.sections.isEmpty()) {
            return;
        }

        final Vec3 localCamera = this.subLevel.logicalPose().transformPositionInverse(cameraPosition);
        for (final Section section : this.sections.values()) {
            final var mesh = section.renderer;
            SubLevelRenderer.setSectionCamera(mesh, localCamera);
            if (this.dirty.contains(section)) {
                final BlockPos origin = mesh.getRenderOrigin();
                final boolean nearby = origin.distToCenterSqr(localCamera.x - 8, localCamera.y - 8, localCamera.z - 8) < 768;
                final boolean sync = updates == PrioritizeChunkUpdates.NEARBY && nearby
                        || updates != PrioritizeChunkUpdates.NONE && section.playerChanged;
                final var region = cache.createRegion(this.subLevel.getLevel(), mesh.getSectionNode());
                if (sync) {
                    mesh.compileSync(region);
                } else {
                    mesh.compileAsync(region);
                }
                section.playerChanged = false;
            } else if (mesh.hasTranslucentGeometry() && !mesh.transparencyResortingScheduled()) {
                final var pointOfView = net.minecraft.client.renderer.chunk.TranslucencyPointOfView.of(localCamera, mesh.getSectionNode());
                if (mesh.getSectionMesh().isDifferentPointOfView(pointOfView)) {
                    mesh.resortTransparency();
                }
            }
        }
        this.dirty.clear();
    }

    @Override
    public int getVisibleSectionCount() {
        return this.sections.size();
    }

    @Override
    public ClientSubLevel getSubLevel() {
        return this.subLevel;
    }

    @Override
    public boolean isSectionCompiled(final int x, final int y, final int z) {
        final Section section = this.sections.get(SectionPos.asLong(x, y, z));
        return section == null ? !inBounds(this.subLevel.getPlot().getBoundingBox(), x, y, z)
                : section.renderer.getSectionMesh() != CompiledSectionMesh.UNCOMPILED;
    }

    @Override
    public void setDirty(final int x, final int y, final int z, final boolean playerChanged) {
        final Section section = this.sections.get(SectionPos.asLong(x, y, z));
        if (section != null) {
            section.playerChanged |= playerChanged;
            this.dirty.add(section);
        } else if (inBounds(this.subLevel.getPlot().getBoundingBox(), x, y, z)) {
            this.needsResize = true;
        }
    }

    public Collection<Section> sections() {
        return this.sections.values();
    }

    @Override
    public void close() {
        for (final Section section : this.sections.values()) {
            section.renderer.reset();
        }
        this.sections.clear();
        this.dirty.clear();
        this.needsResize = true;
    }

    public static final class Section {
        public final SectionRenderDispatcher.RenderSection renderer;
        private boolean playerChanged;

        private Section(final SectionRenderDispatcher.RenderSection renderer) {
            this.renderer = renderer;
        }
    }
}
