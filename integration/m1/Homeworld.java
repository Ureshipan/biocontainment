package biocontainment;

import java.util.Objects;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.players.PlayerList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

public final class Homeworld {
    public static final ResourceKey<Level> KEY = ResourceKey.create(Registries.DIMENSION,
        ResourceLocation.parse("lostcities:lostcity"));

    private Homeworld() {}

    public static ServerLevel get(MinecraftServer server) {
        return Objects.requireNonNull(server.getLevel(KEY), "Missing Lost Cities homeworld");
    }

    public static void announce(PlayerList players, Component message, boolean overlay) {
        for (var player : get(players.getServer()).players()) player.sendSystemMessage(message, overlay);
    }
}
