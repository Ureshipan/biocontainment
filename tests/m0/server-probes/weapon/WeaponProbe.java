package m0weaponprobe;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.energy.IEnergyContainer;
import mekanism.common.item.gear.ItemMekaSuitArmor;
import mekanism.common.tile.TileEntityEnergyCube;
import mekanism.common.util.StorageUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import static net.minecraft.commands.Commands.literal;

@Mod("m0weaponprobe")
public final class WeaponProbe {
    public WeaponProbe() {
        NeoForge.EVENT_BUS.addListener(this::register);
    }

    private void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(literal("m2chargearmor")
            .requires(source -> source.hasPermission(4))
            .then(literal("prepare").executes(context -> checkCharging(context.getSource().getLevel(),
                    BlockPos.containing(context.getSource().getPosition()), true)))
            .then(literal("measure").executes(context -> checkCharging(context.getSource().getLevel(),
                    BlockPos.containing(context.getSource().getPosition()), false))));
        event.getDispatcher().register(literal("m0weapon")
            .requires(source -> source.hasPermission(4))
            .executes(context -> check(context.getSource().getLevel())));
        event.getDispatcher().register(literal("m0armor")
            .requires(source -> source.hasPermission(4))
            .executes(context -> checkArmor(context.getSource().getLevel())));
    }

    private static int check(ServerLevel level) {
        AABB targetArea = new AABB(8, 280, 10, 9, 283, 11);
        Zombie target = level.getEntitiesOfClass(Zombie.class, targetArea,
            zombie -> zombie.getTags().contains("m0_weapon_target")).stream().findFirst().orElseThrow();

        FakePlayer shooter = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "M0WeaponProbe"));
        shooter.moveTo(8.5, 280, 6.5, 0, 0);

        ItemStack weapon = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("mekaweapons:meka_gun")));
        shooter.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        IEnergyContainer energy = StorageUtils.getEnergyContainer(weapon, 0);
        if (energy == null) throw new IllegalStateException("M0 weapon energy container missing");
        fire(level, shooter, weapon, target, energy, "empty");

        energy.insert(10_000_000L, Action.EXECUTE, AutomationType.MANUAL);
        fire(level, shooter, weapon, target, energy, "charged");
        return 1;
    }

    private static void fire(ServerLevel level, FakePlayer shooter, ItemStack weapon, Zombie target,
                             IEnergyContainer energy, String caseName) {
        long initial = energy.getEnergy();
        float health = target.getHealth();
        String thrown = "none";
        try {
            weapon.getItem().onUseTick(level, shooter, weapon, 72000);
        } catch (RuntimeException | LinkageError error) {
            thrown = error.getClass().getName() + ": " + error.getMessage();
        }
        System.out.printf("M0_WEAPON %s joules=%d->%d health=%f->%f exception=%s%n",
            caseName, initial, energy.getEnergy(), health, target.getHealth(), thrown);
    }

    private static int checkCharging(ServerLevel level, BlockPos pos, boolean prepare) {
        if (!(level.getBlockEntity(pos) instanceof TileEntityEnergyCube cube)) {
            throw new IllegalStateException("Expected Mekanism energy cube at " + pos);
        }
        var chargeSlot = cube.getInventorySlots(null).get(1);
        if (prepare) {
            if (!chargeSlot.isEmpty()) throw new IllegalStateException("Expected an empty charge slot");
            ItemStack armor = new ItemStack(BuiltInRegistries.ITEM.get(
                ResourceLocation.parse("mekanism:mekasuit_bodyarmor")));
            if (!chargeSlot.insertItem(armor, Action.EXECUTE, AutomationType.MANUAL).isEmpty()) {
                throw new IllegalStateException("The charge slot rejected the chestplate");
            }
        }
        IEnergyContainer energy = StorageUtils.getEnergyContainer(chargeSlot.getStack(), 0);
        if (energy == null) throw new IllegalStateException("Expected a chargeable chestplate");
        System.out.printf("M2_ARMOR_CHARGE %s cubeJ=%d armorJ=%d%n",
            prepare ? "before" : "after", cube.getEnergyContainer().getEnergy(), energy.getEnergy());
        return 1;
    }

    private static int checkArmor(ServerLevel level) {
        FakePlayer defender = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "M0ArmorProbe"));
        ItemStack chestplate = new ItemStack(BuiltInRegistries.ITEM.get(
            ResourceLocation.parse("mekanism:mekasuit_bodyarmor")));
        defender.setItemSlot(EquipmentSlot.CHEST, chestplate);
        IEnergyContainer energy = StorageUtils.getEnergyContainer(chestplate, 0);
        if (energy == null) throw new IllegalStateException("M0 armor energy container missing");

        reportArmorHit(level, defender, energy, "empty", 1);
        energy.insert(1, Action.EXECUTE, AutomationType.MANUAL);
        reportArmorHit(level, defender, energy, "one_joule", 1);
        energy.insert(1_000_000L, Action.EXECUTE, AutomationType.MANUAL);
        for (int hit = 1; hit <= 3; hit++) {
            reportArmorHit(level, defender, energy, "charged", hit);
        }
        return 1;
    }

    private static void reportArmorHit(ServerLevel level, FakePlayer defender, IEnergyContainer energy,
                                       String caseName, int hit) {
        long initial = energy.getEnergy();
        float fraction = ItemMekaSuitArmor.getDamageAbsorbed(defender, level.damageSources().arrow(null, null), 10);
        System.out.printf("M0_ARMOR %s hit=%d damage=10.0 absorbed=%f joules=%d->%d%n",
            caseName, hit, fraction * 10, initial, energy.getEnergy());
    }
}
