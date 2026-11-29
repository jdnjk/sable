package dev.ryanhcode.sable.mixinterface.sublevel_render.vanilla;

import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public interface RenderSectionExtension {
    @Nullable Vec3 sable$getPlotCamera();

    void sable$setPlotCamera(Vec3 camera);
}
