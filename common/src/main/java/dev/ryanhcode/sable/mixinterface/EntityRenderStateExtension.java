package dev.ryanhcode.sable.mixinterface;

import dev.ryanhcode.sable.mixinhelpers.entity.entity_rendering.shadows.SubLevelEntityShadowRenderer.ShadowVertex;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import java.util.List;

public interface EntityRenderStateExtension {
    @Nullable Quaternionf sable$getOrientation();

    double sable$getRotationPivotY();

    void sable$setTransform(Quaternionf orientation, double rotationPivotY);

    List<ShadowVertex> sable$getPlotShadow();

    void sable$setPlotShadow(List<ShadowVertex> vertices);
}
