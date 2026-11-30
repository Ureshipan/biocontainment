package biocontainment.mixin;

import biocontainment.Homeworld;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = com.infnexus.NexusManager.class, remap = false)
abstract class NexusManagerMixin {
    @Redirect(method = "summon", at = @At(value = "FIELD",
        target = "Lnet/minecraft/world/level/Level;OVERWORLD:Lnet/minecraft/resources/ResourceKey;"), require = 1)
    private static ResourceKey<Level> biocontainment$homeKey() {
        return Homeworld.KEY;
    }

    @Redirect(method = {"onServerTick", "tickRespawn", "onNexusDied", "updateBossBar"}, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/MinecraftServer;overworld()Lnet/minecraft/server/level/ServerLevel;"),
        require = 4, allow = 4)
    private static ServerLevel biocontainment$homeLevel(MinecraftServer server) {
        return Homeworld.get(server);
    }
}
