package biocontainment.mixin;

import biocontainment.Homeworld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = LevelChunk.class, remap = false)
abstract class LevelChunkMixin {
    @Shadow @Final private Level level;
    @Unique private static final TagKey<Block> BIOCONTAINMENT_INFECTIOUS_BLOCKS =
        TagKey.create(Registries.BLOCK, ResourceLocation.parse("biocontainment:infectious_blocks"));

    @Inject(method = "setBlockState", at = @At("HEAD"), cancellable = true)
    private void biocontainment$beforeWrite(BlockPos pos, BlockState state, boolean moving,
                                           CallbackInfoReturnable<BlockState> result) {
        if (!level.isClientSide() && !Homeworld.KEY.equals(level.dimension())
                && state.is(BIOCONTAINMENT_INFECTIOUS_BLOCKS) && !state.is(Blocks.MYCELIUM)) {
            result.setReturnValue(null);
        }
    }
}
