package biocontainment.mixin;

import biocontainment.Homeworld;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = com.infnexus.NexusSavedData.class, remap = false)
abstract class NexusSavedDataMixin {
    @Redirect(method = {"get"}, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/MinecraftServer;overworld()Lnet/minecraft/server/level/ServerLevel;"),
        require = 1, allow = 1)
    private static ServerLevel biocontainment$homeLevel(MinecraftServer server) {
        return Homeworld.get(server);
    }
}
