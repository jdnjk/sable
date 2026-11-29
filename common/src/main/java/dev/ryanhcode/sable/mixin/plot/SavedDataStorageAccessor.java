package dev.ryanhcode.sable.mixin.plot;

import net.minecraft.world.level.storage.SavedDataStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.nio.file.Path;

@Mixin(SavedDataStorage.class)
public interface SavedDataStorageAccessor {
    @Accessor("dataFolder")
    Path sable$getDataFolder();
}
