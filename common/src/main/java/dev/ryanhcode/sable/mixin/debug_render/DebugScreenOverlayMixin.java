package dev.ryanhcode.sable.mixin.debug_render;

import dev.ryanhcode.sable.api.sublevel.ClientSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.render.SubLevelRenderer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.List;

@Mixin(DebugScreenOverlay.class)
public abstract class DebugScreenOverlayMixin {
    @ModifyArg(method = "extractRenderState", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/client/gui/components/DebugScreenOverlay;extractLines(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Ljava/util/List;ZI)V"), index = 1)
    private List<String> sable$addDebugInfo(final List<String> lines) {
        final ClientSubLevelContainer container = SubLevelContainer.getContainer(Minecraft.getInstance().level);
        if (container != null) {
            lines.add("");
            lines.add(ChatFormatting.UNDERLINE + "Sable");
            container.addDebugInfo(lines::add);
            SubLevelRenderer.get().addDebugInfo(lines::add);
        }
        return lines;
    }
}