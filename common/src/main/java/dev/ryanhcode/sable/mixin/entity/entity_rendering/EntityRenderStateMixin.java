package dev.ryanhcode.sable.mixin.entity.entity_rendering;

import dev.ryanhcode.sable.mixinterface.EntityRenderStateExtension;
import dev.ryanhcode.sable.mixinhelpers.entity.entity_rendering.shadows.SubLevelEntityShadowRenderer.ShadowVertex;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.List;

@Mixin(EntityRenderState.class)
public abstract class EntityRenderStateMixin implements EntityRenderStateExtension {
    @Unique private Quaternionf sable$orientation;
    @Unique private double sable$rotationPivotY;
    @Unique private List<ShadowVertex> sable$shadow = List.of();

    @Override
    public Quaternionf sable$getOrientation() {
        return this.sable$orientation;
    }

    @Override
    public double sable$getRotationPivotY() {
        return this.sable$rotationPivotY;
    }

    @Override
    public void sable$setTransform(final Quaternionf orientation, final double rotationPivotY) {
        this.sable$orientation = orientation;
        this.sable$rotationPivotY = rotationPivotY;
    }

    @Override
    public List<ShadowVertex> sable$getPlotShadow() {
        return this.sable$shadow;
    }

    @Override
    public void sable$setPlotShadow(final List<ShadowVertex> vertices) {
        this.sable$shadow = vertices;
    }
}
