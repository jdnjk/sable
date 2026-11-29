package dev.ryanhcode.sable.debug;

import com.mojang.blaze3d.platform.Window;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;

/** The movable sub-level handles use the same projection as the current world frame. */
public class SableClientGizmoHandler {
    private static final Direction.Axis[] AXES = Direction.Axis.values();
    private Vec3 mouseDir = Vec3.ZERO;
    private boolean enabled;
    private @Nullable GizmoSelection selection;

    public static Vec3 getRay(final Matrix4fc projection, final float x, final float y) {
        final Vector4f eye = projection.invert(new Matrix4f()).transform(new Vector4f(x, y, 1, 1));
        return new Vec3(eye.x, eye.y, eye.z).normalize();
    }

    public @Nullable GizmoSelection getSelection() {
        return this.selection;
    }

    public boolean isEnabled() {
        return this.enabled;
    }

    public void collect(final CameraRenderState camera, final float partialTick) {
        final Minecraft minecraft = Minecraft.getInstance();
        final var container = SubLevelContainer.getContainer(minecraft.level);
        if (container == null) {
            this.selection = null;
            return;
        }
        final Window window = minecraft.getWindow();
        final float x = (float) (minecraft.mouseHandler.xpos() / window.getScreenWidth() * 2 - 1);
        final float y = (float) (1 - minecraft.mouseHandler.ypos() / window.getScreenHeight() * 2);
        final var direction = camera.orientation.transform(getRay(camera.projectionMatrix, x, y).toVector3f());
        this.mouseDir = new Vec3(direction.x, direction.y, direction.z);
        final Vec3 rayEnd = camera.pos.add(this.mouseDir.scale(100));
        final GizmoSelection previous = this.selection;
        final var subLevels = container.getAllSubLevels();
        double nearest = Double.POSITIVE_INFINITY;
        GizmoSelection selected = null;
        for (final ClientSubLevel subLevel : subLevels) {
            final var position = subLevel.renderPose(partialTick).position();
            final Vec3 origin = new Vec3(position.x(), position.y(), position.z());
            Gizmos.cuboid(AABB.ofSize(origin, 0.2, 0.2, 0.2), GizmoStyle.fill(ARGB.colorFromFloat(0.4f, 1, 1, 1)));
            for (final Direction.Axis axis : AXES) {
                final var normal = Direction.get(Direction.AxisDirection.POSITIVE, axis).getUnitVec3i();
                final Vec3 axisDirection = new Vec3(normal.getX(), normal.getY(), normal.getZ());
                final AABB box = AABB.ofSize(origin.add(axisDirection.scale(0.125)), 0.08, 0.08, 0.08)
                        .expandTowards(axisDirection.scale(2));
                final boolean highlighted = previous != null && previous.subLevel().equals(subLevel.getUniqueId()) && previous.axis() == axis;
                final float brightness = highlighted ? 0.96f : 0.8f;
                Gizmos.cuboid(box, GizmoStyle.fill(ARGB.colorFromFloat(0.9f, brightness * Math.max(normal.getX(), 0.2f),
                        brightness * Math.max(normal.getY(), 0.2f), brightness * Math.max(normal.getZ(), 0.2f))));
                final var hit = box.inflate(0.1).clip(camera.pos, rayEnd);
                if (hit.isPresent()) {
                    final double distance = hit.get().distanceToSqr(camera.pos);
                    if (distance < nearest) {
                        nearest = distance;
                        selected = new GizmoSelection(subLevel.getUniqueId(), axis);
                    }
                }
            }
        }
        this.selection = selected;
    }

    public void start() {
        Minecraft.getInstance().gui.setScreen(new GizmoScreen());
        this.enabled = true;
    }

    public void stop() {
        final Minecraft minecraft = Minecraft.getInstance();
        this.enabled = false;
        this.selection = null;
        if (minecraft.gui.screen() instanceof GizmoScreen) {
            minecraft.gui.setScreen(null);
        }
    }

    public Vec3 getMouseDir() {
        return this.mouseDir;
    }
}
