package dev.ryanhcode.sable.debug;

import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.function.UnaryOperator;

public final class SableDebugGeometry {
    private static final int[][] FACES = {{1, 3, 7, 5}, {0, 4, 6, 2}, {0, 2, 3, 1}, {4, 5, 7, 6}, {2, 6, 7, 3}, {0, 1, 5, 4}};

    private SableDebugGeometry() {}

    public static GizmoProperties cuboid(final AABB bounds, final GizmoStyle style, final UnaryOperator<Vec3> transform) {
        final Vec3[] corners = new Vec3[8];
        for (int i = 0; i < corners.length; i++) {
            corners[i] = transform.apply(new Vec3((i & 1) == 0 ? bounds.minX : bounds.maxX,
                    (i & 2) == 0 ? bounds.minY : bounds.maxY, (i & 4) == 0 ? bounds.minZ : bounds.maxZ));
        }
        return Gizmos.addGizmo((primitives, alpha) -> {
            if (style.hasFill()) {
                final int color = style.multipliedFill(alpha);
                for (final int[] face : FACES) {
                    primitives.addQuad(corners[face[0]], corners[face[1]], corners[face[2]], corners[face[3]], color);
                }
            }
            if (style.hasStroke()) {
                final int color = style.multipliedStroke(alpha);
                for (int i = 0; i < corners.length; i++) {
                    for (int axis = 1; axis <= 4; axis <<= 1) {
                        if ((i & axis) == 0) {
                            primitives.addLine(corners[i], corners[i | axis], color, style.strokeWidth());
                        }
                    }
                }
            }
        });
    }
}
