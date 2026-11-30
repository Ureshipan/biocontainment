package biocontainment.tests;

import static net.minecraft.commands.Commands.literal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@Mod("m1worldgenprobe")
public final class WorldgenProbe {
    public WorldgenProbe() {
        NeoForge.EVENT_BUS.addListener(this::register);
    }

    private void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(literal("m1worldgen").requires(s -> s.hasPermission(4))
            .executes(ctx -> check(ctx.getSource().getLevel())));
    }

    private int check(ServerLevel level) {
        var sets = level.getChunkSource().getGeneratorState().possibleStructureSets();
        long spore = sets.stream().filter(s -> s.unwrapKey().orElseThrow().location().getNamespace().equals("spore")).count();
        var feature = level.registryAccess().registryOrThrow(Registries.PLACED_FEATURE)
            .get(ResourceLocation.parse("spore:ground_fungal_foliage"));
        var generator = level.getChunkSource().getGenerator();
        var random = RandomSource.create(211248);
        var base = new BlockPos(80, 196, 80);
        // Flat, lit substrate gives the native patch multiple opportunities.
        for (int x = -10; x <= 10; x++) for (int z = -10; z <= 10; z++) {
            level.setBlockAndUpdate(base.offset(x,0,z), Blocks.MYCELIUM.defaultBlockState());
        }
        int placed = 0;
        for (int i = 0; i < 16; i++) {
            if (feature.place(level, generator, random, base.above())) placed++;
        }
        System.out.printf("M1_WORLDGEN dim=%s sets=%d spore=%d foliage=%d/16%n",
            level.dimension().location(), sets.size(), spore, placed);
        return 1;
    }
}
