package dev.ryanhcode.sable.mixin.sublevel_render;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.SableClient;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.render.sky_light_shadow.SableSkyLightShadows;
import dev.ryanhcode.sable.sublevel.render.SubLevelRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.oit.OitRenderPassProvider;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Applied after Sodium, which overwrites isSectionCompiledAndVisible
@Mixin(value = LevelRenderer.class, priority = 1002)
public abstract class LevelRendererMixin {
    @Shadow @Final private GameRenderer gameRenderer;
    @Shadow @Final private TextureManager textureManager;
    @Shadow @Final private OptionsRenderState optionsRenderState;
    @Shadow @Final private LevelRenderState levelRenderState;

    @Shadow public abstract Gizmos.TemporaryCollection collectPerFrameRenderThreadGizmos();

    @Inject(method = "render", at = @At("HEAD"))
    private void sable$prepareTerrain(final GraphicsResourceAllocator resources, final boolean renderOutline,
                                      final CameraRenderState camera, final GpuBufferSlice fog, final Vector4f fogColor,
                                      final boolean renderSky, final boolean consistentDepth, final CallbackInfo ci) {
        SableClient.WATER_OCCLUSION_RENDERER.prepare(camera, this.levelRenderState.worldPartialTicks);
        final var atlas = this.textureManager.getTexture(TextureAtlas.LOCATION_BLOCKS).getTextureView();
        final var terrain = SubLevelRenderer.get();
        terrain.prepare(Minecraft.getInstance().level, camera, this.optionsRenderState.prioritizeChunkUpdates, atlas,
                this.levelRenderState.worldPartialTicks, this.gameRenderer.useImprovedTransparency());
        SableSkyLightShadows.INSTANCE.prepare(terrain, camera, atlas);
        if (SableClient.GIZMO_HANDLER.isEnabled()) {
            try (final var ignored = this.collectPerFrameRenderThreadGizmos()) {
                SableClient.GIZMO_HANDLER.collect(camera, this.levelRenderState.worldPartialTicks);
            }
        }
    }

    @WrapOperation(method = {"executeSolid", "executeClassicTransparency"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;renderGroup(Lnet/minecraft/client/renderer/chunk/ChunkSectionLayerGroup;Lcom/mojang/renderpearl/api/commands/RenderPass;Lcom/mojang/renderpearl/api/textures/GpuSampler;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Z)V"))
    private void sable$drawTerrain(final ChunkSectionsToRender sections, final ChunkSectionLayerGroup group, final RenderPass pass,
                                   final GpuSampler sampler, final GpuTextureView atlas, final boolean wireframe, final Operation<Void> original) {
        original.call(sections, group, pass, sampler, atlas, wireframe);
        SubLevelRenderer.get().drawGroup(group, pass, sampler, atlas, wireframe);
    }

    @WrapOperation(method = "executeOit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;renderOit(Lcom/mojang/renderpearl/api/textures/GpuSampler;Lnet/minecraft/client/renderer/oit/OitStage;Lnet/minecraft/client/renderer/oit/OitRenderPassProvider$Parameters;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Lcom/mojang/renderpearl/api/textures/GpuTextureView;)V"))
    private void sable$drawTranslucentTerrain(final ChunkSectionsToRender sections, final GpuSampler sampler, final OitStage stage,
                                              final OitRenderPassProvider.Parameters params, final GpuTextureView atlas,
                                              final GpuTextureView lightmap, final Operation<Void> original) {
        original.call(sections, sampler, stage, params, atlas, lightmap);
        SubLevelRenderer.get().drawOit(sampler, stage, params, atlas);
    }

    @WrapOperation(method = {"submitBlockEntities", "submitBlockOutline", "submitBlockDestroyAnimation"}, at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(DDD)V"))
    private void sable$placePlotBlock(final PoseStack stack, final double x, final double y, final double z,
                                      final Operation<Void> original, @Local final BlockPos pos) {
        final var level = Minecraft.getInstance().level;
        if (level == null || !(Sable.HELPER.getContaining(level, pos) instanceof final ClientSubLevel subLevel)) {
            original.call(stack, x, y, z);
            return;
        }
        final var pose = subLevel.renderPose(this.levelRenderState.worldPartialTicks);
        final Vec3 camera = this.levelRenderState.cameraRenderState.pos;
        final Vec3 world = pose.transformPosition(Vec3.atLowerCornerOf(pos));
        original.call(stack, world.x - camera.x, world.y - camera.y, world.z - camera.z);
        stack.rotate(pose.orientation().get(new org.joml.Quaternionf()));
        stack.scale((float) pose.scale().x(), (float) pose.scale().y(), (float) pose.scale().z());
    }

    @Inject(method = "isSectionCompiledAndVisible", at = @At("HEAD"), cancellable = true)
    private void sable$isPlotSectionCompiled(final BlockPos pos, final long fadeDuration, final CallbackInfoReturnable<Boolean> cir) {
        final var level = Minecraft.getInstance().level;
        if (level != null && Sable.HELPER.getContaining(level, pos) instanceof final ClientSubLevel subLevel) {
            cir.setReturnValue(subLevel.getRenderData().isSectionCompiled(SectionPos.blockToSectionCoord(pos.getX()),
                    SectionPos.blockToSectionCoord(pos.getY()), SectionPos.blockToSectionCoord(pos.getZ())));
        }
    }

    @Inject(method = "endFrame", at = @At("TAIL"))
    private void sable$endFrame(final CallbackInfo ci) {
        SubLevelRenderer.get().endFrame();
    }

    @Inject(method = {"resetLevelRenderData", "close"}, at = @At("HEAD"))
    private void sable$releaseTerrain(final CallbackInfo ci) {
        SubLevelRenderer.get().reset();
    }
}
