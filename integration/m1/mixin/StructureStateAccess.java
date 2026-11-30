package biocontainment.mixin;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = ChunkGeneratorStructureState.class, remap = false)
interface StructureStateAccess {
    @Mutable
    @Accessor("possibleStructureSets")
    void biocontainment$setStructureSets(List<Holder<StructureSet>> sets);
}
