package dev.ryanhcode.sable.mixin.plot;

import net.minecraft.util.filefix.FileFix;
import net.minecraft.util.filefix.access.FileRelation;
import net.minecraft.util.filefix.fixes.DimensionStorageFileFix;
import net.minecraft.util.filefix.operations.FileFixOperations;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Map;

@Mixin(DimensionStorageFileFix.class)
public abstract class DimensionStorageFileFixMixin {
    @Inject(method = "makeFixer", at = @At("HEAD"))
    private void sable$moveSubLevelStorage(final CallbackInfo ci) {
        final FileFix fix = (FileFix) (Object) this;
        final var dataFiles = List.of(
                FileFixOperations.move("sable_sub_level_force_load_tickets.dat", "sable/sable_sub_level_force_load_tickets.dat"),
                FileFixOperations.move("sable_sub_level_occupancy.dat", "sable/sable_sub_level_occupancy.dat"),
                FileFixOperations.move("sable_tracking_points.dat", "sable/sable_tracking_points.dat")
        );
        fix.addFileFixOperation(FileFixOperations.groupMove(Map.of(
                "data", "dimensions/minecraft/overworld/data",
                "DIM-1/data", "dimensions/minecraft/the_nether/data",
                "DIM1/data", "dimensions/minecraft/the_end/data"
        ), dataFiles));
        fix.addFileFixOperation(FileFixOperations.groupMove(Map.of(
                "", "dimensions/minecraft/overworld",
                "DIM-1", "dimensions/minecraft/the_nether",
                "DIM1", "dimensions/minecraft/the_end"
        ), List.of(FileFixOperations.moveSimple("sublevels"))));
        fix.addFileFixOperation(FileFixOperations.applyInFolders(FileRelation.DIMENSIONS_DATA, List.copyOf(dataFiles)));
    }
}
