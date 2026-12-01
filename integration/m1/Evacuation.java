package biocontainment;

import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import mekanism.common.registries.MekanismDataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.portal.DimensionTransition;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class Evacuation {
    private static final ResourceLocation CARRY_ON_DATA = ResourceLocation.parse("carryon:carry_on_data");
    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("evacuate")
            .executes(context -> {
                ServerPlayer player = context.getSource().getPlayerOrException();
                String reason = refusal(player);
                if (reason != null) {
                    context.getSource().sendFailure(Component.literal(reason));
                    return 0;
                }
                var refuge = player.server.overworld();
                return player.changeDimension(new DimensionTransition(refuge, player,
                    DimensionTransition.PLAY_PORTAL_SOUND)) == null ? 0 : 1;
            }));
    }

    private static String refusal(ServerPlayer player) {
        if (!Homeworld.KEY.equals(player.level().dimension())) return "Эвакуация доступна только на родине.";
        if (!player.isAlive() || player.isPassenger() || player.isVehicle()) return "Для эвакуации сойдите с транспорта.";
        if (player.getActiveEffects().stream().anyMatch(Evacuation::sporeEffect)) {
            return "Эвакуация отклонена. Обнаружен эффект Spore.";
        }
        if (player.containerMenu != player.inventoryMenu || !player.inventoryMenu.getCarried().isEmpty()) {
            return "Перед эвакуацией закройте меню и освободите курсор.";
        }
        if (hasCarryOnCargo(player)) {
            return "Поставьте переносимый блок или животное на землю перед эвакуацией.";
        }
        if (hasUnsafeInventory(player)) {
            return "Эвакуация отклонена. Оставьте заражённый или непроверяемый груз на родине.";
        }
        return null;
    }

    static boolean sporeEffect(MobEffectInstance effect) {
        return effect.getEffect().unwrapKey().map(key -> key.location().getNamespace().equals("spore")).orElse(false);
    }

    static boolean playerCargoUnsafe(ServerPlayer player) {
        return hasCarryOnCargo(player) || hasUnsafeInventory(player);
    }

    private static boolean hasUnsafeInventory(ServerPlayer player) {
        return unsafeContents(player.getInventory()) || unsafeContents(player.getEnderChestInventory())
            || unsafeContents(player.inventoryMenu.getCraftSlots())
            || unsafeCargo(player.containerMenu.getCarried(), 0);
    }

    private static boolean hasCarryOnCargo(ServerPlayer player) {
        var attachment = NeoForgeRegistries.ATTACHMENT_TYPES.get(CARRY_ON_DATA);
        if (attachment == null || !player.hasData(attachment)) return false;
        var attachments = player.serializeAttachments(player.registryAccess());
        if (attachments == null) return true;
        var carry = attachments.getCompound(CARRY_ON_DATA.toString());
        String type = carry.getString("type");
        return !type.isEmpty() && !type.equals("INVALID");
    }

    static boolean unsafeContents(Container container) {
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            if (unsafeCargo(container.getItem(slot), 0)) return true;
        }
        return false;
    }

    public static boolean unsafeCargo(ItemStack stack, int depth) {
        if (stack.isEmpty()) return false;
        if (depth >= 16 || stack.is(Quarantine.MATERIALS)) return true;
        if (BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals("spore")
                && (stack.getItem() instanceof BlockItem || stack.getItem() instanceof SpawnEggItem)) return true;
        if (stack.has(DataComponents.BLOCK_ENTITY_DATA) || stack.has(DataComponents.ENTITY_DATA)
                || stack.has(DataComponents.BUCKET_ENTITY_DATA) || stack.has(DataComponents.CUSTOM_DATA)) return true;
        // An opaque mod component may hold a portable machine inventory or a captured block.
        for (var entry : stack.getComponentsPatch().entrySet()) {
            if (entry.getKey() == MekanismDataComponents.ATTACHED_ENERGY.get()) continue;
            if (entry.getKey() == MekanismDataComponents.MODULE_CONTAINER.get()) {
                var modules = stack.get(MekanismDataComponents.MODULE_CONTAINER);
                if (modules != null) {
                    for (var module : modules.modules()) {
                        for (var config : module.getConfigs()) {
                            var value = config.get();
                            if (!(value instanceof Boolean || value instanceof Integer || value instanceof Enum<?>)) return true;
                        }
                    }
                }
                continue;
            }
            if (entry.getValue().isPresent() && !BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(entry.getKey())
                    .getNamespace().equals("minecraft")) return true;
        }
        var potion = stack.get(DataComponents.POTION_CONTENTS);
        if (potion != null) {
            for (var effect : potion.getAllEffects()) if (sporeEffect(effect)) return true;
        }
        var stew = stack.get(DataComponents.SUSPICIOUS_STEW_EFFECTS);
        if (stew != null && stew.effects().stream().anyMatch(entry -> entry.effect().unwrapKey()
                .map(key -> key.location().getNamespace().equals("spore")).orElse(false))) return true;
        var food = stack.get(DataComponents.FOOD);
        if (food != null && (food.effects().stream().anyMatch(entry -> sporeEffect(entry.effect()))
                || food.usingConvertsTo().map(result -> unsafeCargo(result, depth + 1)).orElse(false))) return true;
        var projectiles = stack.get(DataComponents.CHARGED_PROJECTILES);
        if (projectiles != null) {
            for (var projectile : projectiles.getItems()) if (unsafeCargo(projectile, depth + 1)) return true;
        }
        var contents = stack.get(DataComponents.CONTAINER);
        if (contents != null) {
            for (var child : contents.nonEmptyItems()) if (unsafeCargo(child, depth + 1)) return true;
        }
        var bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null) {
            for (var child : bundle.items()) if (unsafeCargo(child, depth + 1)) return true;
        }
        return false;
    }
}
