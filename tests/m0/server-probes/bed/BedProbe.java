package m0bedprobe;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.portal.DimensionTransition;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;

import static net.minecraft.commands.Commands.literal;

@Mod("m0bedprobe")
public final class BedProbe {
    private static final BlockPos HEAD = new BlockPos(12, 150, 12);
    private static final Direction FACING = Direction.NORTH;

    public BedProbe() {
        NeoForge.EVENT_BUS.addListener(this::register);
    }

    private void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(literal("m0beds")
            .requires(source -> source.hasPermission(4))
            .executes(context -> check(context.getSource().getLevel())));
    }

    private static int check(ServerLevel source) {
        var key = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("lostcities:lostcity"));
        ServerLevel city = source.getServer().getLevel(key);
        if (city == null) throw new IllegalStateException("M0 Lost Cities dimension missing");
        city.setBlockAndUpdate(HEAD.above(4), Blocks.STONE.defaultBlockState());
        source.setBlockAndUpdate(HEAD.above(4), Blocks.STONE.defaultBlockState());
        prepareBed(source, false);
        ProbePlayer control = player(source, "M0BedControl");
        sleep(control, "control");

        prepareBed(source, true);
        ProbePlayer traveler = player(source, "M0BedTravel");
        sleep(traveler, "outbound");
        prepareBed(city, true);
        sleep(player(city, "M0BedReturn"), "return");
        return 1;
    }

    private static ProbePlayer player(ServerLevel level, String name) {
        var player = new ProbePlayer(level, new GameProfile(UUID.randomUUID(), name));
        player.setPos(HEAD.getX() + 0.5, HEAD.getY(), HEAD.getZ() + 0.5);
        return player;
    }

    private static void prepareBed(ServerLevel level, boolean portal) {
        BlockPos foot = HEAD.relative(FACING.getOpposite());
        var base = portal ? Blocks.DIAMOND_BLOCK : Blocks.STONE;
        level.setBlockAndUpdate(HEAD.below(), base.defaultBlockState());
        level.setBlockAndUpdate(foot.below(), base.defaultBlockState());
        var bed = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, FACING);
        level.setBlockAndUpdate(foot, bed.setValue(BedBlock.PART, BedPart.FOOT));
        level.setBlockAndUpdate(HEAD, bed.setValue(BedBlock.PART, BedPart.HEAD));

        if (portal) {
            for (BlockPos pos : new BlockPos[] {
                    HEAD.north(), HEAD.east(), HEAD.west(), foot.south(), foot.east(), foot.west()
            }) {
                level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(pos, Blocks.SKELETON_SKULL.defaultBlockState());
            }
        }
    }

    private static void sleep(ProbePlayer traveler, String label) {
        var from = traveler.level().dimension().location();
        var event = new CanPlayerSleepEvent(traveler, HEAD, null);
        NeoForge.EVENT_BUS.post(event);
        String destination = traveler.transition == null ? "none" : traveler.transition.newLevel().dimension().location().toString();
        System.out.printf("M0_BED %s from=%s requested=%s problem=%s%n",
            label, from, destination, event.getProblem());
    }

    private static final class ProbePlayer extends FakePlayer {
        private DimensionTransition transition;

        private ProbePlayer(ServerLevel level, GameProfile profile) {
            super(level, profile);
        }

        @Override
        public Entity changeDimension(DimensionTransition transition) {
            this.transition = transition;
            return this;
        }
    }
}
