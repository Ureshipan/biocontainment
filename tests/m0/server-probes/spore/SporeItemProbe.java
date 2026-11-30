package m0sporeprobe;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import static net.minecraft.commands.Commands.literal;

@Mod("m0sporeprobe")
public final class SporeItemProbe {
    private static final BlockPos BASE = new BlockPos(49, 117, 49);
    private static final ResourceLocation EGG = ResourceLocation.parse("spore:mound_spawnegg");
    private static final ResourceLocation MOUND = ResourceLocation.parse("spore:mound");

    public SporeItemProbe() {
        NeoForge.EVENT_BUS.addListener(this::register);
    }

    private void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(literal("m0sporeegg")
            .requires(source -> source.hasPermission(4))
            .executes(context -> check(context.getSource().getLevel())));
    }

    private static int check(ServerLevel level) {
        var type = BuiltInRegistries.ENTITY_TYPE.get(MOUND);
        var egg = BuiltInRegistries.ITEM.get(EGG);
        level.setBlockAndUpdate(BASE, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(BASE.above(), Blocks.AIR.defaultBlockState());
        var area = new AABB(BASE).inflate(2);
        int before = level.getEntities(type, area, entity -> true).size();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "M0SporeItem"));
        player.moveTo(49.5, 118, 47.5, 0, 0);
        var stack = new ItemStack(egg);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var hit = new BlockHitResult(Vec3.atCenterOf(BASE).add(0, .5, 0), Direction.UP, BASE, false);
        var result = egg.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        int after = level.getEntities(type, area, entity -> true).size();
        System.out.printf("M0_SPORE_EGG dimension=%s result=%s eggCount=%d mounds=%d->%d%n",
            level.dimension().location(), result, stack.getCount(), before, after);
        return after - before;
    }
}
