package biocontainment.mixin;

import biocontainment.Homeworld;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = com.infnexus.NexusEntity.class, remap = false)
abstract class NexusEntityMixin {
    @Redirect(method = "registerIfMissing", at = @At(value = "FIELD",
        target = "Lnet/minecraft/world/level/Level;OVERWORLD:Lnet/minecraft/resources/ResourceKey;"), require = 1)
    private ResourceKey<Level> biocontainment$homeKey() {
        return Homeworld.KEY;
    }

    @Redirect(method = {"die", "tick", "onPhaseUp"}, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/players/PlayerList;getPlayers()Ljava/util/List;"), require = 3)
    private List<ServerPlayer> biocontainment$Listeners(PlayerList list) {
        return Homeworld.get(list.getServer()).players();
    }

    @Redirect(method = {"playForAll"}, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/players/PlayerList;getPlayers()Ljava/util/List;"), require = 1)
    private static List<ServerPlayer> biocontainment$Audience(PlayerList list) {
        return Homeworld.get(list.getServer()).players();
    }

    @Redirect(method = {"broadcastDebug", "broadcastDebugRaw"}, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/players/PlayerList;broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"), require = 2)
    private static void biocontainment$announce(PlayerList list, Component message, boolean overlay) {
        Homeworld.announce(list, message, overlay);
    }
}
