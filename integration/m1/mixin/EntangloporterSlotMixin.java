package biocontainment.mixin;

import java.util.function.BiPredicate;
import biocontainment.Evacuation;
import mekanism.api.AutomationType;
import mekanism.common.inventory.slot.EntangloporterInventorySlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = EntangloporterInventorySlot.class, remap = false)
abstract class EntangloporterSlotMixin {
    // All endpoints reference the same slot. Also guard extraction of legacy frequency data.
    @ModifyArg(method = "<init>", at = @At(value = "INVOKE",
        target = "Lmekanism/common/inventory/slot/BasicInventorySlot;<init>(Ljava/util/function/BiPredicate;Ljava/util/function/BiPredicate;Ljava/util/function/Predicate;Lmekanism/api/IContentsListener;II)V"), index = 0)
    private static BiPredicate<ItemStack, AutomationType> biocontainment$extract(BiPredicate<ItemStack, AutomationType> original) {
        return (stack, automation) -> original.test(stack, automation) && !Evacuation.unsafeCargo(stack, 0);
    }

    @ModifyArg(method = "<init>", at = @At(value = "INVOKE",
        target = "Lmekanism/common/inventory/slot/BasicInventorySlot;<init>(Ljava/util/function/BiPredicate;Ljava/util/function/BiPredicate;Ljava/util/function/Predicate;Lmekanism/api/IContentsListener;II)V"), index = 1)
    private static BiPredicate<ItemStack, AutomationType> biocontainment$insert(BiPredicate<ItemStack, AutomationType> original) {
        return (stack, automation) -> original.test(stack, automation) && !Evacuation.unsafeCargo(stack, 0);
    }
}
