package biocontainment;

import mekanism.api.event.MekanismTeleportEvent;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.InteractionResult;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.povstalec.sgjourney.common.events.custom.StargateEvent;
import net.povstalec.sgjourney.common.events.custom.TransporterEvent;

@Mod("biocontainment")
public final class Quarantine {
    private static final TagKey<EntityType<?>> CARRIERS = TagKey.create(Registries.ENTITY_TYPE,
        ResourceLocation.parse("biocontainment:infectious_carriers"));
    static final TagKey<Item> MATERIALS = TagKey.create(Registries.ITEM,
        ResourceLocation.parse("biocontainment:infectious_materials"));

    public Quarantine(IEventBus modBus) {
        modBus.addListener(DevicePower::register);
        NeoForge.EVENT_BUS.addListener(this::beforeTravel);
        NeoForge.EVENT_BUS.addListener(this::beforeMachineTeleport);
        NeoForge.EVENT_BUS.addListener(this::beforeRingConnection);
        NeoForge.EVENT_BUS.addListener(Evacuation::register);
        NeoForge.EVENT_BUS.addListener(this::beforeJoin);
        NeoForge.EVENT_BUS.addListener(this::beforeEffect);
        NeoForge.EVENT_BUS.addListener(this::beforeConversion);
        NeoForge.EVENT_BUS.addListener(this::beforeUse);
    }

    private void beforeRingConnection(TransporterEvent.Connect event) {
        if (Homeworld.KEY.equals(event.getTransporter().getDimension())
                != Homeworld.KEY.equals(event.getConnectedTransporter().getDimension())) {
            event.setCanceled(true);
        }
    }

    private void beforeMachineTeleport(MekanismTeleportEvent.GlobalTeleport event) {
        if (event.isTransDimensional() && (Homeworld.KEY.equals(event.getTargetDimension())
                || Homeworld.KEY.equals(event.getEntity().level().dimension()))) {
            event.setCanceled(true);
        }
    }

    private void beforeTravel(StargateEvent.WormholeTravel event) {
        // A passenger moved with its vehicle can still occur in the gate's tick snapshot.
        if (event.getTraveler().isRemoved()) {
            event.setCanceled(true);
            return;
        }
        if (!Homeworld.KEY.equals(event.getDestinationStargate().getDimension())
                && event.getTraveler().getSelfAndPassengers().anyMatch(Quarantine::infectious)) {
            event.setCanceled(true);
        }
    }

    private void beforeJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || Homeworld.KEY.equals(event.getLevel().dimension())) return;
        Entity entity = event.getEntity();
        if (entity.getType().is(CARRIERS)) {
            event.setCanceled(true);
        } else if (entity instanceof LivingEntity living) {
            // Saved effects are restored from NBT without firing MobEffectEvent.Applicable.
            var infections = living.getActiveEffects().stream().filter(Evacuation::sporeEffect)
                .map(effect -> effect.getEffect()).toList();
            infections.forEach(living::removeEffect);
        }
    }

    private void beforeEffect(MobEffectEvent.Applicable event) {
        if (!Homeworld.KEY.equals(event.getEntity().level().dimension())
                && Evacuation.sporeEffect(event.getEffectInstance())) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    private void beforeConversion(LivingConversionEvent.Pre event) {
        if (!Homeworld.KEY.equals(event.getEntity().level().dimension()) && event.getOutcome().is(CARRIERS)) {
            event.setCanceled(true);
        }
    }

    private void beforeUse(PlayerInteractEvent.RightClickBlock event) {
        if (!Homeworld.KEY.equals(event.getLevel().dimension()) && event.getItemStack().is(MATERIALS)) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
        }
    }

    private static boolean infectious(Entity entity) {
        if (entity.getType().is(CARRIERS)) return true;
        if (entity instanceof ItemEntity item) return Evacuation.unsafeCargo(item.getItem(), 0);
        if (entity instanceof Container container && Evacuation.unsafeContents(container)) return true;
        if (entity instanceof ServerPlayer player && Evacuation.playerCargoUnsafe(player)) return true;
        if (entity instanceof LivingEntity living) {
            if (living.getActiveEffects().stream().anyMatch(Evacuation::sporeEffect)) return true;
            for (var stack : living.getAllSlots()) if (Evacuation.unsafeCargo(stack, 0)) return true;
        }
        return false;
    }
}
