package ai.mcbi.portals;

import ai.mcbi.access.FeatureAccess;
import ai.mcbi.port.ClientGameCalls;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

// The line in chat when the player arrives at a nether portal the game made for the trip. Only
// single-player: a server does not say whether it made one.
public final class NewPortalLine {
  private final FeatureAccess access;

  // Read and written on the integrated server's thread only. A trip of this tick.
  private Optional<Trip> trip = Optional.empty();
  // Read and written on the client thread only. Where the player is arriving at a new portal.
  private Optional<ResourceKey<Level>> arrivingIn = Optional.empty();

  public NewPortalLine(FeatureAccess access) {
    this.access = access;
  }

  public void register() {
    PortalMade.EVENT.register(this::made);
    ServerTickEvents.END_SERVER_TICK.register(this::confirmTrip);
    ClientTickEvents.END_CLIENT_TICK.register(this::showOnceArrived);
    ClientPlayConnectionEvents.DISCONNECT.register(
        (connection, minecraft) -> arrivingIn = Optional.empty());
  }

  // The player on this computer, not a LAN guest.
  private void made(ServerLevel level, Entity entity) {
    if (entity instanceof ServerPlayer player
        && level.getServer().isSingleplayerOwner(player.nameAndId())) {
      trip = Optional.of(new Trip(player, level));
    }
  }

  // The game moves the player in the tick it makes the portal, unless a game rule keeps them out of
  // the Nether.
  private void confirmTrip(MinecraftServer server) {
    trip.filter(made -> made.player().level() == made.to())
        .map(made -> made.to().dimension())
        .ifPresent(dimension ->
            Minecraft.getInstance().execute(() -> arrivingIn = Optional.of(dimension)));
    trip = Optional.empty();
  }

  private void showOnceArrived(Minecraft minecraft) {
    if (arrivingIn.isEmpty()
        || minecraft.level == null
        || minecraft.level.dimension() != arrivingIn.get()
        || !minecraft.getConnection().hasClientLoaded()) {
      return;
    }
    arrivingIn = Optional.empty();
    if (access.isAllowed()) {
      ClientGameCalls.showInChat(Component.translatable("mcbi.new_portal"));
    }
  }

  private record Trip(ServerPlayer player, ServerLevel to) {}
}
