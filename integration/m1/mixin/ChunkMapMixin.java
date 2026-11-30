package biocontainment.mixin;

import biocontainment.Homeworld;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ChunkMap.class, remap = false)
abstract class ChunkMapMixin {
    @Shadow @Final private ChunkGeneratorStructureState chunkGeneratorState;
    @Shadow @Final private ServerLevel level;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void biocontainment$filterStructureSets(CallbackInfo ci) {
        if (Homeworld.KEY.equals(level.dimension())) return;
        var available = chunkGeneratorState.possibleStructureSets();
        var allowed = available.stream().filter(set -> !set.unwrapKey()
            .map(key -> key.location().getNamespace().equals("spore")
                || key.location().toString().equals("biocontainment:landing")).orElse(false)).toList();
        if (allowed.size() != available.size()) {
            ((StructureStateAccess)(Object)chunkGeneratorState).biocontainment$setStructureSets(allowed);
        }
    }
}
