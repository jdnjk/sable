package dev.ryanhcode.sable.mixin.command;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.ryanhcode.sable.command.data_accessor.SubLevelDataAccessor;
import net.minecraft.server.commands.ArgProvider;
import net.minecraft.server.commands.data.DataAccessor;
import net.minecraft.server.commands.data.DataCommands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(DataCommands.class)
public class DataCommandsMixin {

    @ModifyExpressionValue(method = "<clinit>", at = @At(value = "INVOKE",
            target = "Ljava/util/List;of(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/List;"))
    private static List<ArgProvider.Factory<DataAccessor>> sable$allProviders(
            final List<ArgProvider.Factory<DataAccessor>> original) {
        final var providers = new java.util.ArrayList<>(original);
        providers.add(SubLevelDataAccessor.PROVIDER);
        return List.copyOf(providers);
    }
}
