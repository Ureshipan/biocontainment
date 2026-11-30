package biocontainment.mixin;

import biocontainment.Homeworld;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Portal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Entity.class, remap = false)
abstract class HomePortalMixin {
    @Shadow public abstract Level level();

    @Inject(method = "setAsInsidePortal", at = @At("HEAD"), cancellable = true)
    private void biocontainment$checkHomePortal(Portal portal, BlockPos pos, CallbackInfo callback) {
        if ((portal == Blocks.NETHER_PORTAL || portal == Blocks.END_PORTAL)
                && Homeworld.KEY.equals(level().dimension())) {
            callback.cancel();
        }
    }
}
