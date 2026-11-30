package biocontainment.tests;

import static net.minecraft.commands.Commands.literal;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.event.MekanismTeleportEvent;
import mekanism.common.content.gear.ModuleContainer;
import mekanism.common.registries.MekanismItems;
import mekanism.common.registries.MekanismModules;
import mekanism.common.tile.TileEntityQuantumEntangloporter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@Mod("m1frequencyprobe")
public final class FrequencyProbe {
    public FrequencyProbe() {
        NeoForge.EVENT_BUS.addListener(this::register);
    }

    private void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(literal("m1frequency").requires(s -> s.hasPermission(4))
            .executes(ctx -> check(ctx.getSource().getLevel())));
    }

    private int check(ServerLevel refuge) {
        var homeKey = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("lostcities:lostcity"));
        var home = refuge.getServer().getLevel(homeKey);
        var source = (TileEntityQuantumEntangloporter) home.getBlockEntity(new BlockPos(9,230,5));
        var target = (TileEntityQuantumEntangloporter) refuge.getBlockEntity(new BlockPos(9,280,5));
        var input = source.getFreq().getInventorySlots(null).getFirst();
        var output = target.getFreq().getInventorySlots(null).getFirst();
        if (!input.isEmpty() || input != output) throw new IllegalStateException("Expected one empty shared item slot");
        var egg = new ItemStack(refuge.registryAccess().registryOrThrow(Registries.ITEM)
            .get(ResourceLocation.parse("spore:mound_spawnegg")));
        var mode = AutomationType.EXTERNAL;
        var simulated = input.insertItem(egg, Action.SIMULATE, mode);
        var actual = input.insertItem(egg, Action.EXECUTE, mode);
        boolean empty = output.isEmpty();
        // Mimic an existing frequency stack serialized before quarantine was installed.
        input.setStack(egg);
        boolean legacy = output.extractItem(1, Action.EXECUTE, mode).isEmpty() && output.getStack().getCount() == 1;
        input.setEmpty();
        var remainder = input.insertItem(new ItemStack(Items.STONE,3), Action.EXECUTE, mode);
        var delivered = output.extractItem(3, Action.EXECUTE, mode);
        System.out.printf("M1_FREQUENCY simReject=%d actualReject=%d remoteEmpty=%s legacyHeld=%s stoneRemainder=%d stoneReceived=%d finalEmpty=%s%n",
            simulated.getCount(), actual.getCount(), empty, legacy, remainder.getCount(), delivered.getCount(), output.isEmpty());
        var suit = MekanismItems.MEKASUIT_BODYARMOR.asStack();
        if (ModuleContainer.EMPTY.addModule(refuge.registryAccess(), suit, MekanismModules.ENERGY_UNIT, 1) != 1) {
            throw new IllegalStateException("Could not install an energy unit");
        }
        var suitRemainder = input.insertItem(suit, Action.EXECUTE, mode);
        var extractedSuit = output.extractItem(1, Action.EXECUTE, mode);
        System.out.printf("M1_MODULE_SUIT accepted=%s deliveredUnchanged=%s%n",
            suitRemainder.isEmpty(), ItemStack.matches(suit, extractedSuit));
        for (var destination : java.util.List.of(homeKey, Level.NETHER, Level.OVERWORLD)) {
            var teleport = new MekanismTeleportEvent.Teleporter(EntityType.COW.create(refuge), BlockPos.ZERO, destination, 1000);
            System.out.printf("M1_MACHINE_EVENT destination=%s canceled=%s%n",destination.location(),NeoForge.EVENT_BUS.post(teleport).isCanceled());
        }
        return 1;
    }
}
