package biocontainment.tests;

import static net.minecraft.commands.Commands.literal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.povstalec.sgjourney.api.transporter.Transporter;
import net.povstalec.sgjourney.common.data.TransporterNetwork;
import net.povstalec.sgjourney.common.block_entities.transporter.GoauldTransportRingsEntity;
import net.povstalec.sgjourney.common.sgjourney.TransporterInfo.Feedback;

@Mod("m1ringsprobe")
public final class RingsProbe {
    public RingsProbe() {
        NeoForge.EVENT_BUS.addListener(this::register);
    }

    private void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(literal("m1rings").requires(s -> s.hasPermission(4))
            .executes(ctx -> check(ctx.getSource().getLevel())));
    }

    private Transporter registerRing(TransporterNetwork network, ServerLevel level, int x) {
        var pos = new BlockPos(x, 220, 48);
        if (!(level.getBlockEntity(pos) instanceof GoauldTransportRingsEntity ring)) {
            throw new IllegalStateException("Missing fixture at "+pos+" in "+level.dimension());
        }
        // The fixture uses setblock, so it skips the registration normally done by the item.
        ring.addTransporterToNetwork();
        return network.getTransporter(ring.getID());
    }

    private int check(ServerLevel refuge) {
        var home = refuge.getServer().getLevel(ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.parse("lostcities:lostcity")));
        var network = TransporterNetwork.get(refuge);
        var source = registerRing(network, refuge, 48);
        var remote = registerRing(network, home, 48);
        var local = registerRing(network, refuge, 54);
        checkConnection(network, source, remote, false);
        checkConnection(network, remote, source, false);
        checkConnection(network, source, local, true);
        return 1;
    }
    private void checkConnection(TransporterNetwork network, Transporter source, Transporter target,
                                 boolean expectedConnection) {
        var feedback = network.createConnection(source, target);
        System.out.printf("M1_RINGS %s -> %s feedback=%s connected=%s/%s%n",
            source.getDimension().location(), target.getDimension().location(), feedback.feedback().name(),
            source.isConnected(), target.isConnected());
        if (source.isConnected() != expectedConnection || target.isConnected() != expectedConnection
                || feedback.feedback() != (expectedConnection ? Feedback.CONNECTION_ESTABLISHED_DIMENSIONAL
                    : Feedback.NONE)) {
            throw new IllegalStateException("Unexpected transport ring connection state");
        }
    }
}
