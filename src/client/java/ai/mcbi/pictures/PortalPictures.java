package ai.mcbi.pictures;

import ai.mcbi.Mcbi;
import ai.mcbi.config.ConfigState;
import ai.mcbi.journal.JournalRecorder;
import ai.mcbi.journal.JournalStore;
import ai.mcbi.journal.OpenJournal;
import ai.mcbi.journal.Place;
import ai.mcbi.journal.PlayerMovedByServer;
import ai.mcbi.port.ClientGameCalls;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;

// Takes a small picture of each nether portal the player uses. Client thread only.
public final class PortalPictures {
  // The requirement's: at most one picture in this time.
  private static final Duration BETWEEN_PICTURES = Duration.ofSeconds(5);

  // Chosen: once a second, since a search reads many blocks. A sprinting player takes over a second
  // from 12 blocks away to 3.
  private static final Duration BETWEEN_SEARCHES = Duration.ofSeconds(1);

  // Chosen: the first chunks of a new place arrive within a second. Until then the game has nothing
  // left to draw.
  private static final Duration CHUNKS_START = Duration.ofSeconds(1);

  private final JournalStore store;
  private final ConfigState config;
  private final PictureSaver saver;

  // The connection of the world below, which is empty until its journal has been read.
  private Optional<ClientPacketListener> connection = Optional.empty();
  private Optional<World> world = Optional.empty();
  private List<PortalBox> nearby = List.of();
  // Whether the game has finished drawing the player's surroundings since the server last put them
  // somewhere. Before that, a picture would have holes.
  private boolean isDrawn;
  private long lastMoveNanos = System.nanoTime();
  // Taken in the next frame.
  private Optional<Request> request = Optional.empty();
  private long lastSearchNanos = System.nanoTime();
  private long lastPictureNanos = System.nanoTime() - BETWEEN_PICTURES.toNanos();

  public PortalPictures(JournalStore store, ConfigState config) {
    this.store = store;
    this.config = config;
    this.saver = new PictureSaver(store);
  }

  // After the recorder has registered, so that it opens a world's journal before this reads it.
  public void register(JournalRecorder recorder) {
    recorder.onPortalTrip(this::travelled);
    ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    PlayerMovedByServer.EVENT.register(this::movedByServer);
    WorldDrawn.EVENT.register(this::takeRequested);
  }

  private void tick(Minecraft minecraft) {
    clearRequest(minecraft);
    final Optional<ClientPacketListener> current =
        Optional.ofNullable(minecraft.getConnection())
            .filter(open -> config.current().isJournalEnabled());
    if (!current.equals(connection)) {
      connection = current;
      changeWorld(minecraft);
    }
    if (world.isPresent() && canTake(minecraft) && isDrawn(minecraft)) {
      search(minecraft.player, world.get().schedule());
      request = findDue(minecraft, world.get().schedule());
      // The outline of the block the player points at is not part of the world.
      if (request.isPresent()) {
        minecraft.gameRenderer.setRenderBlockOutline(false);
      }
    }
  }

  private void clearRequest(Minecraft minecraft) {
    if (request.isPresent()) {
      request = Optional.empty();
      minecraft.gameRenderer.setRenderBlockOutline(true);
    }
  }

  private void changeWorld(Minecraft minecraft) {
    world = Optional.empty();
    nearby = List.of();
    saver.dropAll();
    connection.ifPresent(joined ->
        store.read(
            open -> {
              final World read = read(open);
              minecraft.execute(() -> {
                if (connection.equals(Optional.of(joined))) {
                  world = Optional.of(read);
                }
              });
            },
            closed -> {}));
  }

  // Journal thread. A damaged file counts as no picture.
  private static World read(OpenJournal open) {
    List<SavedPicture> pictures = List.of();
    try {
      pictures =
          new PictureFolder(open.folder())
              .list().stream().filter(picture -> isWhole(picture.file())).toList();
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not list the portal pictures in {}", open.folder(), exception);
    }
    return new World(open.folder(), new PictureSchedule(open.journal().portalTrips(), pictures));
  }

  private static boolean isWhole(Path file) {
    final Optional<NativeImage> image = PictureReader.read(file);
    image.ifPresent(NativeImage::close);
    return image.isPresent();
  }

  private void travelled(Place from, Place to) {
    world.ifPresent(open ->
        open.schedule()
            .travelled(from, to, Instant.now())
            .ifPresent(entered -> saver.saveHeld(entered, from)));
  }

  // The camera shows the world as the player sees it, with no screen open and the interface shown.
  // Through a spyglass, it shows only a part of what PortalView expects.
  private static boolean canTake(Minecraft minecraft) {
    return minecraft.player != null
        && minecraft.player.isAlive()
        && minecraft.getCameraEntity() == minecraft.player
        && minecraft.options.getCameraType().isFirstPerson()
        && !minecraft.player.isScoping()
        && ClientGameCalls.screen().isEmpty()
        && !ClientGameCalls.isInterfaceHidden()
        && !ClientGameCalls.isOverlayShown();
  }

  private void movedByServer() {
    isDrawn = false;
    lastMoveNanos = System.nanoTime();
  }

  private boolean isDrawn(Minecraft minecraft) {
    if (!isDrawn && System.nanoTime() - lastMoveNanos >= CHUNKS_START.toNanos()) {
      isDrawn = minecraft.levelRenderer.hasRenderedAllSections();
    }
    return isDrawn;
  }

  private void search(LocalPlayer player, PictureSchedule schedule) {
    final long now = System.nanoTime();
    if (now - lastSearchNanos < BETWEEN_SEARCHES.toNanos()) {
      return;
    }
    lastSearchNanos = now;
    nearby = NearbyPortals.find(player.level(), player.blockPosition(), PortalView.FARTHEST);
    final String dimension = player.level().dimension().identifier().toString();
    schedule.leave(dimension, nearby).forEach(saver::drop);
  }

  private Optional<Request> findDue(Minecraft minecraft, PictureSchedule schedule) {
    if (System.nanoTime() - lastPictureNanos < BETWEEN_PICTURES.toNanos()) {
      return Optional.empty();
    }
    final String dimension = minecraft.player.level().dimension().identifier().toString();
    for (PortalBox portal : nearby) {
      final Optional<PictureSchedule.Due> due =
          portal.dimension().equals(dimension) && PictureFolder.hasPortals(dimension)
              ? schedule.due(portal, Instant.now())
              : Optional.empty();
      if (due.isPresent() && PortalView.isSeen(minecraft, minecraft.player, portal)) {
        return Optional.of(new Request(portal, due.get()));
      }
    }
    return Optional.empty();
  }

  private void takeRequested() {
    final Minecraft minecraft = Minecraft.getInstance();
    if (request.isEmpty() || world.isEmpty() || !canTake(minecraft)) {
      return;
    }
    final Request taken = request.get();
    clearRequest(minecraft);
    lastPictureNanos = System.nanoTime();
    final Instant now = Instant.now();
    final var shot = new PictureSaver.Shot(world.get().folder(), taken.portal(), now);
    final PictureSchedule schedule = world.get().schedule();
    switch (taken.due()) {
      case PictureSchedule.Due.OnArrival arrival -> {
        schedule.saved(arrival.position(), now);
        take(image -> saver.save(shot, image, arrival.position()));
      }
      case PictureSchedule.Due.OnApproach approach -> {
        schedule.held(taken.portal(), now);
        take(image -> saver.hold(shot, image));
      }
    }
  }

  private static void take(Consumer<NativeImage> whenTaken) {
    final RenderTarget window = ClientGameCalls.mainRenderTarget();
    Screenshot.takeScreenshot(
        window, PictureSize.shrinkFactor(window.width, window.height), whenTaken);
  }

  private record World(Path folder, PictureSchedule schedule) {}

  private record Request(PortalBox portal, PictureSchedule.Due due) {}
}
