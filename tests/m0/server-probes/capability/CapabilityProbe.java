package m0feprobe;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.StreamSupport;
import com.mojang.authlib.GameProfile;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.common.recipe.MekanismRecipeType;
import mekanism.common.tile.machine.TileEntityCrusher;
import mekanism.common.tile.machine.TileEntityEnrichmentChamber;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.povstalec.sgjourney.common.block_entities.tech.CrystallizerEntity;
import net.povstalec.sgjourney.common.blocks.stargate.ClassicStargateBaseBlock;
import net.povstalec.sgjourney.common.blocks.stargate.ClassicStargateBlock;
import net.povstalec.sgjourney.common.blockstates.Orientation;
import net.povstalec.sgjourney.common.blockstates.StargatePart;
import net.povstalec.sgjourney.common.block_entities.tech.NaquadahLiquidizerEntity;

import static net.minecraft.commands.Commands.literal;

@Mod("m0feprobe")
public final class CapabilityProbe {
    public CapabilityProbe() {
        NeoForge.EVENT_BUS.addListener(this::register);
    }

    private void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(literal("m4outbreak")
            .requires(source -> source.hasPermission(4))
            .executes(context -> reportNearbyBiomass(context.getSource().getLevel(),
                    BlockPos.containing(context.getSource().getPosition()))));
        event.getDispatcher().register(literal("m3assemblegate")
            .requires(source -> source.hasPermission(4))
            .executes(context -> assembleClassicGate(context.getSource().getLevel(),
                    BlockPos.containing(context.getSource().getPosition()))));
        event.getDispatcher().register(literal("m3sgcrystal")
            .requires(source -> source.hasPermission(4))
            .then(literal("load").executes(context -> checkSgCrystalLine(context.getSource().getLevel(),
                    BlockPos.containing(context.getSource().getPosition()), true)))
            .then(literal("report").executes(context -> checkSgCrystalLine(context.getSource().getLevel(),
                    BlockPos.containing(context.getSource().getPosition()), false))));
        event.getDispatcher().register(literal("m3enrich")
            .requires(source -> source.hasPermission(4))
            .then(literal("seven").executes(context -> checkNaquadahEnrichment(context.getSource().getLevel(),
                    BlockPos.containing(context.getSource().getPosition()), 7)))
            .then(literal("one").executes(context -> checkNaquadahEnrichment(context.getSource().getLevel(),
                    BlockPos.containing(context.getSource().getPosition()), 1)))
            .then(literal("report").executes(context -> checkNaquadahEnrichment(context.getSource().getLevel(),
                    BlockPos.containing(context.getSource().getPosition()), 0))));
        event.getDispatcher().register(literal("m3crystalbase")
            .requires(source -> source.hasPermission(4))
            .executes(context -> checkCrystalBase(context.getSource().getLevel(),
                    BlockPos.containing(context.getSource().getPosition()))));
        event.getDispatcher().register(literal("m3findnaquadah")
            .requires(source -> source.hasPermission(4))
            .executes(context -> findNaquadah(context.getSource().getLevel(),
                    BlockPos.containing(context.getSource().getPosition()))));
        event.getDispatcher().register(literal("m3ores")
            .requires(source -> source.hasPermission(4))
            .executes(context -> reportOreFeatures(context.getSource().getLevel())));
        event.getDispatcher().register(literal("m3crusher")
            .requires(source -> source.hasPermission(4))
            .then(literal("load").executes(context -> checkCrusher(context.getSource().getLevel(),
                    BlockPos.containing(context.getSource().getPosition()), true)))
            .then(literal("report").executes(context -> checkCrusher(context.getSource().getLevel(),
                    BlockPos.containing(context.getSource().getPosition()), false))));
        event.getDispatcher().register(literal("m3lithium")
            .requires(source -> source.hasPermission(4))
            .executes(context -> checkLithium(context.getSource().getLevel())));
        event.getDispatcher().register(literal("m3weaponrecipes")
            .requires(source -> source.hasPermission(4))
            .executes(context -> checkWeaponRecipes(context.getSource().getLevel())));
        event.getDispatcher().register(literal("m3gearrecipes")
            .requires(source -> source.hasPermission(4))
            .executes(context -> checkGearRecipes(context.getSource().getLevel())));
        event.getDispatcher().register(literal("m2bowlimb")
            .requires(source -> source.hasPermission(4))
            .executes(context -> craft(context.getSource().getLevel(), 1, 2,
                    List.of("minecraft:string", "minecraft:glass_pane"), "mekaweapons:bow_limb").isEmpty() ? 0 : 1));
        event.getDispatcher().register(literal("m2cdufe")
            .requires(source -> source.hasPermission(4))
            .executes(context -> verifyCdu(requireEnergy(context.getSource().getLevel(),
                    BlockPos.containing(context.getSource().getPosition())))));
        event.getDispatcher().register(literal("m0capabilities")
            .requires(source -> source.hasPermission(4))
            .executes(context -> {
                try {
                    return run(context.getSource().getLevel());
                } catch (RuntimeException error) {
                    System.out.println("M0_FE_FIXTURE_ERROR " + error);
                    return 0;
                }
            }));
    }

    private static int run(ServerLevel level) {
        IEnergyStorage cube = requireEnergy(level, new BlockPos(8, 280, 5));
        IEnergyStorage dhd = requireEnergy(level, new BlockPos(9, 280, 5));
        verify("Mekanism_cube", cube, 12000);
        verify("Stargate_DHD", dhd, 12000);

        String pearl = "minecraft:ender_pearl", gold = "minecraft:gold_ingot";
        String diamond = "minecraft:diamond", alloy = "mekanism:alloy_atomic";
        String core = "mekanism:teleportation_core", ingot = "mekanism:ingot_refined_obsidian";
        String circuit = "mekanism:ultimate_control_circuit";
        ItemStack producedCore = craft(level, List.of(pearl, alloy, pearl, gold, diamond, gold, pearl, alloy, pearl), core);
        if (!producedCore.isEmpty()) {
            craft(level, List.of(ingot, circuit, ingot, alloy, core, alloy, ingot, circuit, ingot),
                "mekanism:quantum_entangloporter");
        }
        return 1;
    }

    private static IEnergyStorage requireEnergy(ServerLevel level, BlockPos pos) {
        IEnergyStorage found = Capabilities.EnergyStorage.BLOCK.getCapability(level, pos, null, null, Direction.WEST);
        if (found == null) throw new IllegalStateException("M0 capability missing at " + pos);
        return found;
    }

    private static int verifyCdu(IEnergyStorage storage) {
        int initial = storage.getEnergyStored();
        int predicted = storage.receiveEnergy(Integer.MAX_VALUE, true);
        int afterSimulation = storage.getEnergyStored();
        int actual = storage.receiveEnergy(Integer.MAX_VALUE, false);
        int afterReceive = storage.getEnergyStored();
        int negative = storage.receiveEnergy(-1, false);
        int simulatedExtract = storage.extractEnergy(Integer.MAX_VALUE, true);
        int actualExtract = storage.extractEnergy(Integer.MAX_VALUE, false);
        int end = storage.getEnergyStored();
        boolean pass = initial == 0 && predicted > 0 && predicted == storage.getMaxEnergyStored()
            && afterSimulation == initial && actual == predicted && afterReceive == actual
            && negative == 0 && simulatedExtract == 0 && actualExtract == 0 && end == actual;
        System.out.printf("M2_CDU_FE %s initial=%d simIn=%d afterSim=%d received=%d afterIn=%d negative=%d simOut=%d out=%d end=%d%n",
            pass ? "PASS" : "FAIL", initial, predicted, afterSimulation, actual, afterReceive,
            negative, simulatedExtract, actualExtract, end);
        return pass ? 1 : 0;
    }

    private static void verify(String name, IEnergyStorage storage, int amount) {
        int initial = storage.getEnergyStored();
        int predictedReceive = storage.receiveEnergy(amount, true);
        int afterSimReceive = storage.getEnergyStored();
        int received = storage.receiveEnergy(amount, false);
        int afterReceive = storage.getEnergyStored();
        int predictedExtract = storage.extractEnergy(amount, true);
        int afterSimExtract = storage.getEnergyStored();
        int extracted = storage.extractEnergy(amount, false);
        int end = storage.getEnergyStored();

        boolean pass = predictedReceive == amount && predictedReceive == received
            && afterSimReceive == initial && afterReceive == initial + received
            && predictedExtract == (storage.canExtract() ? amount : 0) && predictedExtract == extracted
            && afterSimExtract == afterReceive && end == afterReceive - extracted;
        System.out.printf("M0_FE %s %s initial=%d simIn=%d afterSimIn=%d in=%d afterIn=%d simOut=%d afterSimOut=%d out=%d end=%d%n",
            name, pass ? "PASS" : "FAIL", initial, predictedReceive, afterSimReceive, received,
            afterReceive, predictedExtract, afterSimExtract, extracted, end);
    }

    private static int checkGearRecipes(ServerLevel level) {
        String board = "nuclearsq:control_board_3_sqc";
        String sheet = "mekanism:hdpe_sheet";
        String circuit = "mekanism:ultimate_control_circuit";
        String cell = "mekanism:basic_induction_cell";
        var armor = java.util.Map.of(
            "mekasuit_helmet", "netherite_helmet",
            "mekasuit_bodyarmor", "netherite_chestplate",
            "mekasuit_pants", "netherite_leggings",
            "mekasuit_boots", "netherite_boots");
        int crafted = 0;
        for (String id : armor.keySet().stream().sorted().toList()) {
            var ingredients = List.of(sheet, circuit, sheet, sheet, "minecraft:" + armor.get(id), sheet, board, cell, board);
            if (!craft(level, ingredients, "mekanism:" + id).isEmpty()) crafted++;
        }
        var station = List.of(sheet, "minecraft:chest", sheet, circuit, "mekanism:steel_casing", circuit, sheet, board, sheet);
        if (!craft(level, station, "mekanism:modification_station").isEmpty()) crafted++;
        return crafted;
    }

    private static int reportOreFeatures(ServerLevel level) {
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        var features = level.registryAccess().registryOrThrow(Registries.PLACED_FEATURE);
        for (String id : List.of("nuclearsq:ore_lithium", "sgjourney:ore_naquadah",
                "sgjourney:ore_naquadah_extra",
                "sgjourney:ore_naquadah_nether")) {
            var feature = features.get(ResourceLocation.parse(id));
            if (feature == null) {
                System.out.printf("M3_ORES feature=%s missing%n", id);
                continue;
            }
            long overworld = StreamSupport.stream(biomes.getTagOrEmpty(BiomeTags.IS_OVERWORLD).spliterator(), false)
                    .filter(biome -> biome.value().getGenerationSettings().hasFeature(feature)).count();
            long nether = StreamSupport.stream(biomes.getTagOrEmpty(BiomeTags.IS_NETHER).spliterator(), false)
                    .filter(biome -> biome.value().getGenerationSettings().hasFeature(feature)).count();
            System.out.printf("M3_ORES feature=%s overworld=%d nether=%d%n", id, overworld, nether);
        }
        return 1;
    }

    private static int findNaquadah(ServerLevel level, BlockPos origin) {
        var chunk = level.getChunkSource().getChunkNow(origin.getX() >> 4, origin.getZ() >> 4);
        if (chunk == null) throw new IllegalStateException("Expected a loaded chunk at " + origin);
        ChunkPos position = chunk.getPos();
        var stoneOre = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("sgjourney:naquadah_ore"));
        var deepslateOre = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("sgjourney:deepslate_naquadah_ore"));
        for (BlockPos block : BlockPos.betweenClosed(position.getMinBlockX(), -32, position.getMinBlockZ(),
                position.getMaxBlockX(), 64, position.getMaxBlockZ())) {
            var state = chunk.getBlockState(block);
            if (state.is(stoneOre) || state.is(deepslateOre)) {
                System.out.printf("M3_NAQUADAH ore=%s position=%d %d %d%n",
                        BuiltInRegistries.BLOCK.getKey(state.getBlock()), block.getX(), block.getY(), block.getZ());
                return 1;
            }
        }
        System.out.printf("M3_NAQUADAH ore=none chunk=%s%n", position);
        return 0;
    }

    private static int reportNearbyBiomass(ServerLevel level, BlockPos center) {
        var biomass = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("spore:biomass_block"));
        var rooted = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("spore:rooted_biomass"));
        int count = 0;
        for (var pos : BlockPos.betweenClosed(center.getX() - 12, level.getMinBuildHeight(), center.getZ() - 12,
                center.getX() + 12, level.getMaxBuildHeight() - 1, center.getZ() + 12)) {
            if (!level.isLoaded(pos)) continue;
            var state = level.getBlockState(pos);
            if (state.is(biomass) || state.is(rooted)) count++;
        }
        System.out.printf("M4_OUTBREAK biomass=%d x=%d z=%d%n", count, center.getX(), center.getZ());
        return count;
    }

    private static int assembleClassicGate(ServerLevel level, BlockPos pos) {
        var gate = (ClassicStargateBlock) BuiltInRegistries.BLOCK.get(ResourceLocation.parse("sgjourney:classic_stargate"));
        var base = (ClassicStargateBaseBlock) BuiltInRegistries.BLOCK.get(ResourceLocation.parse("sgjourney:classic_stargate_base_block"));
        var ring = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("sgjourney:classic_stargate_ring_block"));
        var chevron = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("sgjourney:classic_stargate_chevron_block"));
        var chevrons = Set.of(StargatePart.LEFT, StargatePart.LEFT3_ABOVE, StargatePart.LEFT3_ABOVE4,
                StargatePart.LEFT2_ABOVE6, StargatePart.ABOVE6, StargatePart.RIGHT2_ABOVE6,
                StargatePart.RIGHT3_ABOVE4, StargatePart.RIGHT3_ABOVE, StargatePart.RIGHT);
        var facing = Direction.NORTH;
        var state = base.defaultBlockState().setValue(ClassicStargateBaseBlock.FACING, facing);
        int rings = 0;
        int locks = 0;
        for (var part : gate.getParts()) {
            var target = part.getRingPos(pos, facing, Orientation.REGULAR);
            if (!level.isLoaded(target) || !level.isEmptyBlock(target)) {
                throw new IllegalStateException("Expected empty, loaded fixture position at " + target);
            }
        }
        for (var part : gate.getParts()) {
            var target = part.getRingPos(pos, facing, Orientation.REGULAR);
            if (part == StargatePart.BASE) {
                level.setBlockAndUpdate(target, state);
            } else if (chevrons.contains(part)) {
                level.setBlockAndUpdate(target, chevron.defaultBlockState());
                locks++;
            } else {
                level.setBlockAndUpdate(target, ring.defaultBlockState());
                rings++;
            }
        }
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "M3GateBuilder"));
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), facing, pos, false);
        var result = base.useItemOn(ItemStack.EMPTY, state, level, pos, player, InteractionHand.MAIN_HAND, hit);
        System.out.printf("M3_GATE result=%s formed=%s rings=%d chevrons=%d%n",
                result, level.getBlockState(pos).is(gate), rings, locks);
        return level.getBlockState(pos).is(gate) ? 1 : 0;
    }

    private static int checkSgCrystalLine(ServerLevel level, BlockPos pos, boolean load) {
        if (!(level.getBlockEntity(pos.above()) instanceof NaquadahLiquidizerEntity liquidizer)
                || !(level.getBlockEntity(pos) instanceof CrystallizerEntity crystallizer)) {
            throw new IllegalStateException("Expected a Liquidizer directly above a Crystallizer");
        }
        if (load) {
            var raw = BuiltInRegistries.ITEM.get(ResourceLocation.parse("sgjourney:raw_naquadah"));
            var base = BuiltInRegistries.ITEM.get(ResourceLocation.parse("sgjourney:crystal_base"));
            liquidizer.itemInputHandler.setStackInSlot(0, new ItemStack(raw));
            liquidizer.fluidItemInputHandler.setStackInSlot(0, new ItemStack(Items.LAVA_BUCKET));
            crystallizer.crystalBaseHandler.setStackInSlot(0, new ItemStack(base));
            crystallizer.primaryIngredientHandler.setStackInSlot(0, new ItemStack(Items.REDSTONE, 3));
            crystallizer.secondaryIngredientHandler.setStackInSlot(0, new ItemStack(Items.GLOWSTONE_DUST, 3));
        }
        int liquidizerFe = requireEnergy(level, pos.above()).getEnergyStored();
        int crystallizerFe = requireEnergy(level, pos).getEnergyStored();
        System.out.printf("M3_SG_CRYSTAL raw=%s lava=%d liquidOut=%d liquidIn=%d base=%s output=%s liquidizerFE=%d crystallizerFE=%d%n",
                liquidizer.itemInputHandler.getStackInSlot(0), liquidizer.getInputFluidStack().getAmount(),
                liquidizer.getOutputFluidStack().getAmount(), crystallizer.getFluidStack().getAmount(),
                crystallizer.crystalBaseHandler.getStackInSlot(0), crystallizer.outputHandler.getStackInSlot(0),
                liquidizerFe, crystallizerFe);
        return 1;
    }

    private static int checkNaquadahEnrichment(ServerLevel level, BlockPos pos, int count) {
        if (!(level.getBlockEntity(pos) instanceof TileEntityEnrichmentChamber chamber)) {
            throw new IllegalStateException("Expected an Enrichment Chamber at " + pos);
        }
        var slots = chamber.getInventorySlots(null);
        var input = slots.get(0);
        var output = slots.get(1);
        if (count > 0) {
            var raw = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("sgjourney:raw_naquadah")), count);
            if (!input.insertItem(raw, Action.EXECUTE, AutomationType.MANUAL).isEmpty()) {
                throw new IllegalStateException("Enrichment Chamber rejected the raw naquadah");
            }
        }
        System.out.printf("M3_ENRICH input=%s output=%s joules=%d%n",
                input.getStack(), output.getStack(), chamber.getEnergyContainer().getEnergy());
        return 1;
    }

    private static int checkCrystalBase(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof TileEntityEnrichmentChamber chamber)) {
            throw new IllegalStateException("Expected an Enrichment Chamber at " + pos);
        }
        var pure = chamber.getInventorySlots(null).get(1).getStack().copy();
        var diamond = new ItemStack(Items.DIAMOND);
        var empty = ItemStack.EMPTY;
        var input = CraftingInput.of(3, 3, List.of(
                empty, diamond, empty,
                diamond, pure, diamond,
                empty, diamond, empty));
        return craft(level, input, "sgjourney:crystal_base", 1).isEmpty() ? 0 : 1;
    }

    private static int checkCrusher(ServerLevel level, BlockPos pos, boolean load) {
        if (!(level.getBlockEntity(pos) instanceof TileEntityCrusher crusher)) {
            throw new IllegalStateException("Expected a Crusher at " + pos);
        }
        var slots = crusher.getInventorySlots(null);
        var input = slots.get(0);
        var output = slots.get(1);
        if (load) {
            if (!input.isEmpty() || !output.isEmpty()) throw new IllegalStateException("Expected empty Crusher slots");
            var ingot = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("nuclearsq:lithium_ingot_sqc")));
            if (!input.insertItem(ingot, Action.EXECUTE, AutomationType.MANUAL).isEmpty()) {
                throw new IllegalStateException("Crusher rejected the SQ ingot");
            }
        }
        System.out.printf("M3_CRUSHER input=%s output=%s joules=%d%n",
            input.getStack(), output.getStack(), crusher.getEnergyContainer().getEnergy());
        return 1;
    }

    private static int checkLithium(ServerLevel level) {
        var ingot = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("nuclearsq:lithium_ingot_sqc")));
        var input = new SingleRecipeInput(ingot);
        var recipe = level.getRecipeManager().getRecipeFor(MekanismRecipeType.CRUSHING.getRecipeType(), input, level)
            .orElseThrow(() -> new IllegalStateException("Missing SQ lithium crushing recipe"));
        var result = recipe.value().assemble(input, level.registryAccess());
        String dust = BuiltInRegistries.ITEM.getKey(result.getItem()).toString();
        if (!recipe.id().toString().equals("biocontainment:lithium_dust_from_sq_ingot")
                || !dust.equals("mekanism:dust_lithium") || result.getCount() != 1) {
            throw new IllegalStateException("Unexpected lithium crushing result " + recipe.id() + " " + result);
        }
        System.out.printf("M3_LITHIUM PASS recipe=%s output=%s count=%d%n", recipe.id(), dust, result.getCount());

        String tablet = "mekanism:energy_tablet";
        String cell = "mekanism:basic_induction_cell";
        if (craft(level, List.of(dust, tablet, dust, tablet, "mekanism:basic_energy_cube", tablet, dust, tablet, dust), cell).isEmpty()) return 0;

        String circuit = "mekanism:ultimate_control_circuit";
        String sheet = "mekanism:hdpe_sheet";
        String board = "nuclearsq:control_board_3_sqc";
        return craft(level, List.of(circuit, "mekanism:configurator", circuit, sheet,
            "mekanism:atomic_disassembler", sheet, board, cell, board), "mekanism:meka_tool").isEmpty() ? 0 : 1;
    }

    private static int checkWeaponRecipes(ServerLevel level) {
        String board = "nuclearsq:control_board_3_sqc";
        String sheet = "mekanism:hdpe_sheet";
        String circuit = "mekanism:ultimate_control_circuit";
        String cell = "mekanism:basic_induction_cell";
        String laser = "mekanism:laser_amplifier";
        String fiber = "mekaweapons:fiber_optic_glass";
        String limb = "mekaweapons:bow_limb";
        String base = "mekanism:module_base";
        String bronze = "mekanism:nugget_bronze";
        String tin = "mekanism:ingot_tin";
        String infused = "mekanism:alloy_infused";
        String atomic = "mekanism:alloy_atomic";
        String reinforced = "mekanism:alloy_reinforced";
        String tablet = "mekanism:energy_tablet";
        String dissipation = "mekanism:module_laser_dissipation_unit";
        String guard = "mekanism_extra_modules:phase_guard_unit";
        String obsidian = "minecraft:obsidian";
        String totem = "minecraft:totem_of_undying";

        craft(level, List.of(fiber, "mekanism:laser", fiber, laser, circuit, laser, board, cell, board), "mekaweapons:meka_gun");
        craft(level, List.of(board, "mekaweapons:bow_riser", board, sheet, cell, sheet, limb, limb, limb), "mekaweapons:meka_bow");
        craft(level, List.of(board, "mekaweapons:katana_blade", board, sheet, circuit, sheet, "minecraft:air", cell, "minecraft:air"), "mekaweapons:meka_tana");
        craft(level, 3, 3, List.of(bronze, tin, bronze, tin, sheet, tin, bronze, tin, bronze), base, 2);
        craft(level, List.of(infused, cell, infused, infused, base, infused, sheet, sheet, sheet), "mekanism:module_energy_unit");
        craft(level, List.of(infused, laser, infused, infused, base, infused, sheet, sheet, sheet), dissipation);
        craft(level, List.of(reinforced, circuit, reinforced, tablet, dissipation, tablet, reinforced, circuit, reinforced), guard);
        craft(level, List.of(obsidian, circuit, obsidian, atomic, guard, atomic, obsidian, circuit, obsidian), "mekanism_extra_modules:chaos_anchor_unit");
        craft(level, List.of(totem, circuit, totem, atomic, guard, atomic, totem, circuit, totem), "mekanism_extra_modules:emergency_revival_unit");
        return 1;
    }

    private static ItemStack craft(ServerLevel level, List<String> ids, String wanted) {
        return craft(level, 3, 3, ids, wanted);
    }

    private static ItemStack craft(ServerLevel level, int width, int height, List<String> ids, String wanted) {
        return craft(level, width, height, ids, wanted, 1);
    }

    private static ItemStack craft(ServerLevel level, int width, int height, List<String> ids, String wanted, int count) {
        var items = new ArrayList<ItemStack>();
        for (String id : ids) {
            items.add(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id))));
        }
        return craft(level, CraftingInput.of(width, height, items), wanted, count);
    }

    private static ItemStack craft(ServerLevel level, CraftingInput input, String wanted, int count) {
        var match = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
        ItemStack output = match.map(holder -> holder.value().assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
        String outputId = BuiltInRegistries.ITEM.getKey(output.getItem()).toString();
        System.out.printf("M0_CRAFT %s recipe=%s output=%s count=%d%n",
            wanted.equals(outputId) && output.getCount() == count ? "PASS" : "FAIL",
            match.map(holder -> holder.id().toString()).orElse("<none>"),
            outputId, output.getCount());
        return output;
    }
}
