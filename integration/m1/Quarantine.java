package biocontainment;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.InteractionResult;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.povstalec.sgjourney.common.events.custom.StargateEvent;

@Mod("biocontainment")
public final class Quarantine {
    private static final ResourceLocation HOME = ResourceLocation.parse("lostcities:lostcity");
    private static final TagKey<EntityType<?>> CARRIERS = TagKey.create(Registries.ENTITY_TYPE,
        ResourceLocation.parse("biocontainment:infectious_carriers"));
    private static final TagKey<Item> MATERIALS = TagKey.create(Registries.ITEM,
        ResourceLocation.parse("biocontainment:infectious_materials"));

    public Quarantine() {
        NeoForge.EVENT_BUS.addListener(this::beforeTravel);
        NeoForge.EVENT_BUS.addListener(this::beforeJoin);
        NeoForge.EVENT_BUS.addListener(this::beforeUse);
    }

    private void beforeTravel(StargateEvent.WormholeTravel event) {
        // A passenger moved with its vehicle can still occur in the gate's tick snapshot.
        if (event.getTraveler().isRemoved()) {
            event.setCanceled(true);
            return;
        }
        if (!HOME.equals(event.getDestinationStargate().getDimension().location())
                && event.getTraveler().getSelfAndPassengers().anyMatch(Quarantine::infectious)) {
            event.setCanceled(true);
        }
    }

    private void beforeJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && !HOME.equals(event.getLevel().dimension().location())
                && event.getEntity().getType().is(CARRIERS)) {
            event.setCanceled(true);
        }
    }

    private void beforeUse(PlayerInteractEvent.RightClickBlock event) {
        if (!HOME.equals(event.getLevel().dimension().location()) && event.getItemStack().is(MATERIALS)) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
        }
    }

    private static boolean infectious(Entity entity) {
        return entity.getType().is(CARRIERS)
            || entity instanceof ItemEntity item && item.getItem().is(MATERIALS);
    }
}
