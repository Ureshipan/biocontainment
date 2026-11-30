package biocontainment.mixin;

import biocontainment.Homeworld;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = com.infnexus.ModEvents.class, remap = false)
abstract class ModEventsMixin {
    @Redirect(method = "onLivingDeath", at = @At(value = "FIELD",
        target = "Lnet/minecraft/world/level/Level;OVERWORLD:Lnet/minecraft/resources/ResourceKey;"), require = 1)
    private static ResourceKey<Level> biocontainment$homeKey() {
        return Homeworld.KEY;
    }
}
