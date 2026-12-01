package m0probe;

import com.mojang.authlib.GameProfile;
import com.sqc.nuclearsq.kit.MachineKits;
import com.sqc.nuclearsq.machine.big.BigCrafter;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.big.LoopTestBuild;
import com.sqc.nuclearsq.turbine.TurbineControllerBlockEntity;
import java.util.UUID;
import mekanism.api.RelativeSide;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.machine.TileEntityMetallurgicInfuser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import static net.minecraft.commands.Commands.literal;

@Mod("m0probe")
public final class ReactorProbe {
    private static final String PLAN = "primary";
    private static final int FILL = 900, WARM = 700, SAMPLE = 1200;
    private static final BlockPos ORIGIN = new BlockPos(0, 100, 0);
    private static final BlockPos LOAD = ORIGIN.offset(-9, 2, 7);
    private ServerLevel level;
    private LoopTestBuild.Result fixture;
    private long started, firstStored, firstBattery, gross, min, max;
    private boolean export;
    private int dry, maxHeat, minSteam = Integer.MAX_VALUE;
    private long firstWall;
    private BigMachineBlockEntity coalGenerator;
    private BlockPos coalLoad;
    private BigMachineBlockEntity partsAssembler;

    public ReactorProbe() {
        NeoForge.EVENT_BUS.addListener(this::register);
        NeoForge.EVENT_BUS.addListener(this::tick);
    }

    private void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(literal("m0reactor")
            .requires(source -> source.hasPermission(4))
            .executes(context -> build(context.getSource().getLevel(), false))
            .then(literal("export").executes(context -> build(context.getSource().getLevel(), true))));
        event.getDispatcher().register(literal("m3board")
            .requires(source -> source.hasPermission(4))
            .then(literal("place").executes(context -> placePartsAssembler(context.getSource().getLevel())))
            .then(literal("plates").executes(context -> loadParts(0)))
            .then(literal("one").executes(context -> loadParts(1)))
            .then(literal("two").executes(context -> loadParts(2)))
            .then(literal("three").executes(context -> loadParts(3)))
            .then(literal("power").executes(context -> powerParts()))
            .then(literal("report").executes(context -> reportParts())));
        event.getDispatcher().register(literal("m0coal")
            .requires(source -> source.hasPermission(4))
            .executes(context -> placeCoalGenerator(context.getSource().getLevel()))
            .then(literal("report").executes(context -> reportCoalGenerator(context.getSource().getLevel())))
            .then(literal("infuser").executes(context -> connectInfuser(context.getSource().getLevel())))
            .then(literal("steel").executes(context -> startSteel(context.getSource().getLevel())))
            .then(literal("product").executes(context -> reportInfuser(context.getSource().getLevel()))));
    }

    private int placePartsAssembler(ServerLevel testLevel) {
        BlockPos target = new BlockPos(8, 220, 8);
        var player = new FakePlayer(testLevel, new GameProfile(UUID.randomUUID(), "M3PartsProbe"));
        player.moveTo(8.5, 220, 12.5, 180, 0);
        var machine = BigMachine.SMALL_PARTS_ASSEMBLER;
        var placement = MachineKits.placement(MachineKits.def(machine.id), target, player.getDirection());
        var blocked = MachineKits.blocked(testLevel, placement, player);
        if (!blocked.isEmpty()) throw new IllegalStateException("Parts fixture obstructed at " + blocked.getFirst());

        var kit = partsItem("nuclearsq:small_parts_assembler_kit_sqc", 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, kit);
        var hit = new BlockHitResult(Vec3.atCenterOf(target), Direction.UP, target, false);
        var result = kit.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        if (!(testLevel.getBlockEntity(placement.anchor()) instanceof BigMachineBlockEntity assembler)) {
            throw new IllegalStateException("No machine at " + placement.anchor() + " after " + result);
        }
        partsAssembler = assembler;
        assembler.setEnabled(true);
        System.out.printf("M3_PARTS placed result=%s kit=%d pos=%s capacity=%d%n",
            result, kit.getCount(), placement.anchor(), assembler.energy().getMaxEnergyStored());
        return 1;
    }

    private int loadParts(int step) {
        var items = partsAssembler.items();
        if (step == 0) {
            items.setStackInSlot(0, partsItem("minecraft:iron_ingot", 30));
            return 1;
        }
        String needed = step == 1 ? "nuclearsq:reactor_plate_sqc" : "nuclearsq:control_board_" + (step - 1) + "_sqc";
        int count = step == 1 ? 4 : 1;
        ItemStack result = items.getStackInSlot(BigCrafter.SMALL_OUT);
        if (!BuiltInRegistries.ITEM.getKey(result.getItem()).equals(ResourceLocation.parse(needed))
                || result.getCount() != count) {
            throw new IllegalStateException("Expected " + count + " " + needed + " before step " + step);
        }
        items.setStackInSlot(0, items.extractItem(BigCrafter.SMALL_OUT, count, false));
        String circuit = switch (step) {
            case 1 -> "mekanism:basic_control_circuit";
            case 2 -> "mekanism:elite_control_circuit";
            case 3 -> "mekanism:ultimate_control_circuit";
            default -> throw new IllegalArgumentException("Invalid board step " + step);
        };
        items.setStackInSlot(1, partsItem(circuit, 4));
        if (step == 1) items.setStackInSlot(2, partsItem("minecraft:redstone", 30));
        return 1;
    }

    private int powerParts() {
        var storage = partsAssembler.energy();
        storage.setStored(storage.getMaxEnergyStored());
        return 1;
    }

    private int reportParts() {
        ItemStack out = partsAssembler.items().getStackInSlot(BigCrafter.SMALL_OUT);
        System.out.printf("M3_PARTS output=%s count=%d status=%d fe=%d drained=%d%n",
            BuiltInRegistries.ITEM.getKey(out.getItem()), out.getCount(), partsAssembler.crafter().status(),
            partsAssembler.energy().getEnergyStored(), partsAssembler.energy().drainedTotal());
        return out.getCount();
    }

    private static ItemStack partsItem(String id, int count) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)), count);
    }

    private int placeCoalGenerator(ServerLevel testLevel) {
        BlockPos target = new BlockPos(55, 152, 55);
        var player = new FakePlayer(testLevel, new GameProfile(UUID.randomUUID(), "M0CoalStarter"));
        player.moveTo(55.5, 152, 59.5, 180, 0);
        var machine = BigMachine.COAL_GENERATOR;
        var placement = MachineKits.placement(MachineKits.def(machine.id), target, player.getDirection());
        var blocked = MachineKits.blocked(testLevel, placement, player);
        if (!blocked.isEmpty()) {
            BlockPos first = blocked.getFirst();
            System.out.printf("M0_COAL blocked=%d first=%s loaded=%s state=%s%n", blocked.size(), first,
                testLevel.isLoaded(first), testLevel.getBlockState(first));
            return 0;
        }

        var kit = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("nuclearsq:coal_generator_kit_sqc")));
        player.setItemInHand(InteractionHand.MAIN_HAND, kit);
        var hit = new BlockHitResult(Vec3.atCenterOf(target), Direction.UP, target, false);
        var result = kit.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        System.out.printf("M0_COAL kitResult=%s kitCount=%d%n", result, kit.getCount());
        if (!(testLevel.getBlockEntity(placement.anchor()) instanceof BigMachineBlockEntity generator)) return 0;
        coalGenerator = generator;
        var port = machine.port("energy_out");
        BlockPos output = machine.structure.world(placement.anchor(), placement.rot(), port.x(), port.y(), port.z());
        var footprint = placement.footprint();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos neighbor = output.relative(side);
            if (!footprint.contains(neighbor) && testLevel.isEmptyBlock(neighbor)) {
                coalLoad = neighbor;
                break;
            }
        }
        if (coalLoad == null) return 0;
        var server = testLevel.getServer();
        String coordinates = coalLoad.getX() + " " + coalLoad.getY() + " " + coalLoad.getZ();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(testLevel),
            "setblock " + coordinates
                + " mekanism:ultimate_energy_cube{component_config:{config0:[I;1,1,1,1,1,1],eject0:0b}}");
        var remainder = generator.itemsAt("item_in").insertItem(0, new ItemStack(Items.COAL, 2), false);
        System.out.printf("M0_COAL fuelInserted=%d%n", 2 - remainder.getCount());
        return reportCoalGenerator(testLevel);
    }

    private int reportCoalGenerator(ServerLevel testLevel) {
        if (coalGenerator == null || coalLoad == null || coalGenerator.getLevel() != testLevel) return 0;
        var load = Capabilities.EnergyStorage.BLOCK.getCapability(testLevel, coalLoad, null, null, Direction.DOWN);
        if (load == null) return 0;
        System.out.printf("M0_COAL gametime=%d formed=%s running=%s outFE=%d loadFE=%d%n",
            testLevel.getGameTime(), coalGenerator.isFormed(), coalGenerator.isRunning(), coalGenerator.lastOut(),
            load.getEnergyStored());
        return 1;
    }

    private int connectInfuser(ServerLevel testLevel) {
        if (coalGenerator == null || coalLoad == null || coalGenerator.getLevel() != testLevel) return 0;
        var infuser = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("mekanism:metallurgic_infuser"));
        testLevel.setBlockAndUpdate(coalLoad, infuser.defaultBlockState());
        if (!(testLevel.getBlockEntity(coalLoad) instanceof TileEntityMetallurgicInfuser tile)) return 0;
        var energyConfig = tile.configComponent.getConfig(TransmissionType.ENERGY);
        for (RelativeSide side : RelativeSide.values()) energyConfig.setDataType(DataType.INPUT, side);
        testLevel.invalidateCapabilities(coalLoad);
        var slots = tile.getInventorySlots(null);
        slots.get(0).setStack(new ItemStack(Items.COAL, 2));
        slots.get(1).setStack(new ItemStack(Items.IRON_INGOT, 2));
        return reportInfuser(testLevel);
    }

    private int startSteel(ServerLevel testLevel) {
        if (coalLoad == null || !(testLevel.getBlockEntity(coalLoad) instanceof TileEntityMetallurgicInfuser tile)) return 0;
        var slots = tile.getInventorySlots(null);
        ItemStack enrichedIron = slots.get(2).getStack().copy();
        var expected = BuiltInRegistries.ITEM.get(ResourceLocation.parse("mekanism:enriched_iron"));
        if (!enrichedIron.is(expected) || !slots.get(1).isEmpty()) return 0;
        slots.get(2).setEmpty();
        slots.get(0).setStack(new ItemStack(Items.COAL, enrichedIron.getCount()));
        slots.get(1).setStack(enrichedIron);
        return reportInfuser(testLevel);
    }

    private int reportInfuser(ServerLevel testLevel) {
        if (coalLoad == null || !(testLevel.getBlockEntity(coalLoad) instanceof TileEntityMetallurgicInfuser tile)) return 0;
        var slots = tile.getInventorySlots(null);
        System.out.printf("M0_COAL_INFUSER energyJ=%d catalyst=%s input=%s output=%s%n",
            tile.getEnergyContainer().getEnergy(), slots.get(0).getStack(), slots.get(1).getStack(), slots.get(2).getStack());
        return 1;
    }

    private int build(ServerLevel testLevel, boolean externalLoad) {
        if (fixture != null) return 0;
        level = testLevel;
        export = externalLoad;
        BlockPos[] bounds = LoopTestBuild.bounds(PLAN, ORIGIN);
        ChunkPos first = new ChunkPos(bounds[0].offset(-2, 0, -2));
        ChunkPos last = new ChunkPos(bounds[1].offset(2, 0, 2));
        for (int x = first.x; x <= last.x; x++) {
            for (int z = first.z; z <= last.z; z++) level.setChunkForced(x, z, true);
        }
        fixture = LoopTestBuild.build(level, ORIGIN, PLAN);
        started = level.getGameTime();
        min = Long.MAX_VALUE;
        System.out.println("M0_REACTOR_BUILT " + fixture.message() + " forced="
            + ((last.x - first.x + 1) * (last.z - first.z + 1)));
        return 1;
    }

    private BigMachineBlockEntity machine(String key) {
        return (BigMachineBlockEntity) level.getBlockEntity(fixture.anchors().get(key));
    }

    private long stored(TurbineControllerBlockEntity turbine) {
        long sum = turbine.energy().getEnergyStored();
        for (BlockPos anchor : fixture.anchors().values()) {
            if (level.getBlockEntity(anchor) instanceof BigMachineBlockEntity machine && machine.energy() != null) {
                sum += machine.energy().getEnergyStored();
            }
        }
        return sum;
    }

    private int loadEnergy() {
        var energy = Capabilities.EnergyStorage.BLOCK.getCapability(level, LOAD, null, null, Direction.DOWN);
        if (energy == null) throw new IllegalStateException("M0 export meter missing");
        return energy.getEnergyStored();
    }

    private void connectLoad() {
        if (!level.isEmptyBlock(LOAD)) throw new IllegalStateException("M0 export load would replace a fixture block");
        var server = level.getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(level),
            "setblock -9 102 7 mekanism:ultimate_energy_cube{component_config:{config0:[I;1,1,1,1,1,1],eject0:0b}}");
        System.out.println("M0_REACTOR_EXPORT connectedFE=" + loadEnergy());
    }

    private void tick(ServerTickEvent.Post event) {
        if (fixture == null || !event.getServer().tickRateManager().runsNormally()) return;
        long age = level.getGameTime() - started;
        if (age <= 0 || age > FILL + WARM + SAMPLE) return;
        BigMachineBlockEntity drive = machine("drive");
        BigMachineBlockEntity battery = machine("akku");
        TurbineControllerBlockEntity turbine = (TurbineControllerBlockEntity) level.getBlockEntity(fixture.anchors().get("tur"));
        if (age == FILL) {
            System.out.println("M0_REACTOR_FILL formed=" + drive.isFormed()
                + " coldWater=" + drive.tank("primary_cold_in").getFluidAmount()
                + " battery=" + battery.battery().store().getEnergyStored()
                + " turbineFormed=" + turbine.isFormed());
            for (int i = 0; i < drive.shafts().length; i++) drive.setShaftLocked(i, true);
            drive.setRodTarget(BigMachineBlockEntity.ROD_MAX);
        }
        if (age == FILL + WARM) {
            if (export) connectLoad();
            firstStored = stored(turbine);
            firstBattery = battery.battery().store().getEnergyStored();
            firstWall = System.nanoTime();
            System.out.println("M0_REACTOR_SAMPLE_START totalFE=" + firstStored + " batteryFE=" + firstBattery
                + " turbineFE=" + turbine.energy().getEnergyStored()
                + " turbineSteam=" + turbine.steam().getFluidAmount() + " reactorPower=" + drive.reactorPower());
        } else if (age > FILL + WARM) {
            gross += turbine.lastFe();
            min = Math.min(min, turbine.lastFe());
            max = Math.max(max, turbine.lastFe());
            minSteam = Math.min(minSteam, turbine.lastMb());
            maxHeat = Math.max(maxHeat, drive.core().heatPercent());
            if (drive.vesselDry()) dry++;
        }
        if (age == FILL + WARM + SAMPLE) {
            long allEnd = stored(turbine), batteryEnd = battery.battery().store().getEnergyStored();
            int exported = export ? loadEnergy() : 0;
            System.out.println("M0_REACTOR_SAMPLE_END ticks=" + SAMPLE + " totalFE=" + allEnd
                + " batteryFE=" + batteryEnd + " turbineFE=" + turbine.energy().getEnergyStored()
                + " grossFE=" + gross + " minGross=" + min + " maxGross=" + max + " minSteam=" + minSteam
                + " netStorageFE=" + (allEnd - firstStored) + " batteryDeltaFE=" + (batteryEnd - firstBattery)
                + " exportedFE=" + exported + " netWithExportFE=" + (allEnd - firstStored + exported)
                + " dryTicks=" + dry + " maxHeatPct=" + maxHeat + " reactorPower=" + drive.reactorPower()
                + " measuredSPT=" + (System.nanoTime() - firstWall) / 1e9 / SAMPLE);
            drive.scram();
        }
    }
}
