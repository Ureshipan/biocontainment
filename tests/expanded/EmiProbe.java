package biocontainment.qa;

import dev.emi.emi.api.EmiApi;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod("biocontainment_emi_probe")
public final class EmiProbe {
    private record Check(String recipe, String ingredient, long amount, String output) {}

    private static final List<Check> CHECKS = List.of(
        new Check("mekanism:mekasuit_helmet", "nuclearsq:control_board_3_sqc", 2, "mekanism:mekasuit_helmet"),
        new Check("mekaweapons:meka_gun", "nuclearsq:control_board_3_sqc", 2, "mekaweapons:meka_gun"),
        new Check("biocontainment:lithium_dust_from_sq_ingot", "nuclearsq:lithium_ingot_sqc", 1, "mekanism:dust_lithium"),
        new Check("biocontainment:pure_naquadah_from_raw", "sgjourney:raw_naquadah", 8, "sgjourney:pure_naquadah")
    );

    private int ticks;
    private boolean checked;

    public EmiProbe() {
        NeoForge.EVENT_BUS.addListener(this::tick);
    }

    private void tick(ClientTickEvent.Post event) {
        if (checked || Minecraft.getInstance().level == null || ++ticks % 20 != 0) return;
        var manager = EmiApi.getRecipeManager();
        if (manager.getRecipes().size() < 100) return;
        checked = true;
        for (Check check : CHECKS) {
            var id = ResourceLocation.parse(check.recipe());
            var recipe = manager.getRecipe(id);
            if (recipe == null) {
                recipe = manager.getRecipes().stream().filter(entry -> entry.getBackingRecipe() != null
                    && id.equals(entry.getBackingRecipe().id())).findFirst().orElse(null);
            }
            if (recipe == null) {
                System.out.printf("EMI_PROBE FAIL missing=%s%n", check.recipe());
                continue;
            }
            long amount = recipe.getInputs().stream().filter(input -> input.getEmiStacks().stream()
                .anyMatch(stack -> itemId(stack.getItemStack()).equals(check.ingredient())))
                .mapToLong(input -> input.getAmount()).sum();
            boolean output = recipe.getOutputs().stream()
                .anyMatch(stack -> itemId(stack.getItemStack()).equals(check.output()));
            System.out.printf("EMI_PROBE %s recipe=%s input=%s amount=%d output=%s tree=%s%n",
                amount == check.amount() && output ? "PASS" : "FAIL",
                check.recipe(), check.ingredient(), amount, output, recipe.supportsRecipeTree());
        }
    }

    private static String itemId(net.minecraft.world.item.ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }
}
