package dev.ryanhcode.sable.mixin.camera.camera_rotation;

import net.minecraft.client.renderer.DebugCrosshairRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(DebugCrosshairRenderer.class)
public abstract class DebugCrosshairRendererMixin {
    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Lorg/joml/Matrix4fStack;rotateX(F)Lorg/joml/Matrix4f;"))
    private Matrix4f sable$viewRotation(final Matrix4fStack stack, final float pitch, final CameraRenderState camera) {
        return stack.mul(camera.viewRotationMatrix).rotateY((float) Math.PI);
    }

    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Lorg/joml/Matrix4fStack;rotateY(F)Lorg/joml/Matrix4f;"))
    private Matrix4f sable$useViewInsteadOfYaw(final Matrix4fStack stack, final float yaw) {
        return stack;
    }
}
