package biocontainment.mixin;

import mekanism.common.registration.impl.SoundEventRegistryObject;
import meranha.mekaweapons.client.BeamManager;
import meranha.mekaweapons.items.ItemMekaGun;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ItemMekaGun.class, remap = false)
public abstract class MekaGunMixin {
    // The pinned implementation uses the inverse side check before BeamManager.setBeam.
    @Redirect(method = "onUseTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;isClientSide()Z"), allow = 1)
    private boolean biocontainment$renderOnClient(Level level) {
        return !level.isClientSide();
    }

    @Redirect(method = "onUseTick", at = @At(value = "INVOKE", target =
            "Lmekanism/client/sound/SoundHandler;playSound(Lmekanism/common/registration/impl/SoundEventRegistryObject;)V"))
    private void biocontainment$playShot(SoundEventRegistryObject<?> sound, Level level,
            LivingEntity shooter, ItemStack stack, int elapsed) {
        if (!level.isClientSide()) {
            level.playSound(null, shooter.blockPosition(), sound.get(), shooter.getSoundSource(), 1, 1);
        }
    }

    @Inject(method = "releaseUsing", at = @At("HEAD"), cancellable = true)
    private void biocontainment$clearClientBeam(ItemStack stack, Level level, LivingEntity shooter,
            int elapsed, CallbackInfo callback) {
        if (level.isClientSide()) BeamManager.removeBeam(shooter.getUUID());
        callback.cancel();
    }
}
