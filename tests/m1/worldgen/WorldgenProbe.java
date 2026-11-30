package biocontainment.tests;

import static net.minecraft.commands.Commands.literal;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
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
        event.getDispatcher().register(literal("m1mutation").requires(s -> s.hasPermission(4))
            .executes(ctx -> mutation(ctx.getSource().getLevel())));
        event.getDispatcher().register(literal("m1worldgen").requires(s -> s.hasPermission(4))
            .executes(ctx -> check(ctx.getSource().getLevel())));
    }

    private int mutation(ServerLevel level) {
        var registry = level.registryAccess().registryOrThrow(Registries.BLOCK);
        var infected = registry.get(ResourceLocation.parse("spore:infested_cobblestone"));
        var cdu = registry.get(ResourceLocation.parse("spore:cdu"));
        var infection = level.registryAccess().registryOrThrow(Registries.MOB_EFFECT)
            .getHolder(ResourceLocation.parse("spore:mycelium_ef")).orElseThrow();
        var pos = new BlockPos(49, 117, 49);
        level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        boolean write = level.setBlockAndUpdate(pos, infected.defaultBlockState());
        var observed = registry.getKey(level.getBlockState(pos).getBlock());
        boolean device = level.setBlockAndUpdate(pos, cdu.defaultBlockState());
        boolean vanilla = level.setBlockAndUpdate(pos, Blocks.MYCELIUM.defaultBlockState());
        var cow = EntityType.COW.create(level);
        boolean active = cow.addEffect(new MobEffectInstance(infection,200));
        boolean speed = cow.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,200));
        System.out.printf("M1_MUTATION dim=%s write=%s observed=%s cdu=%s vanillaMycelium=%s infection=%s speed=%s%n",
            level.dimension().location(), write, observed, device, vanilla, active, speed);
        return 1;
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
