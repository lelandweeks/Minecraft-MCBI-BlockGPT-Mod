package ai.mcbi.pictures;

import ai.mcbi.Mcbi;
import ai.mcbi.config.ConfigState;
import ai.mcbi.journal.JournalStore;
import ai.mcbi.journal.OpenJournal;
import ai.mcbi.journal.Place;
import ai.mcbi.journal.PlayerMovedByServer;
import ai.mcbi.port.ClientGameCalls;
import ai.mcbi.structures.CornerLine;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

// Takes a small picture of each nether portal the player holds still in front of. A portal keeps
// its picture until the player removes it. Client thread only.
public final class PortalPictures {
  // Chosen: once a second, since a search reads many blocks. A sprinting player takes over a second
  // from 12 blocks away to 3.
  private static final Duration BETWEEN_SEARCHES = Duration.ofSeconds(1);

  // Chosen: the first chunks of a new place arrive within a second. Until then the game has nothing
  // left to draw.
  private static final Duration CHUNKS_START = Duration.ofSeconds(1);

  // Chosen: in blocks a tick, far below a sneaking player's 0.06.
  private static final double STILL = 0.01;

  private static final String ICON = "minecraft:painting";

  private final JournalStore store;
  private final ConfigState config;
  private final PictureSaver saver;
  private final PictureCount count = new PictureCount();

  // The connection of the world below, which is empty until its journal has been read.
  private Optional<ClientPacketListener> connection = Optional.empty();
  private Optional<World> world = Optional.empty();
  private List<PortalBox> nearby = List.of();
  private Vec3 lastPosition = Vec3.ZERO;
  // Whether the game has finished drawing the player's surroundings since the server last put them
  // somewhere. Before that, a picture would have holes.
  private boolean isDrawn;
  private long lastMoveNanos = System.nanoTime();
  private long lastSearchNanos = System.nanoTime();
  // Taken in the next frame.
  private Optional<PortalBox> request = Optional.empty();
  // The portal whose picture was taken last.
  private Optional<PortalBox> taken = Optional.empty();
  private Optional<PictureHint> hint = Optional.empty();
  private List<CornerLine> lines = List.of();

  public PortalPictures(JournalStore store, ConfigState config) {
    this.store = store;
    this.config = config;
    this.saver = new PictureSaver(store);
  }

  // After the recorder has registered, so that it opens a world's journal before this reads it.
  public void register() {
    ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    PlayerMovedByServer.EVENT.register(this::movedByServer);
    WorldDrawn.EVENT.register(this::takeRequested);
  }

  // The line that says how to take a picture, for the structure stack's corner.
  public List<CornerLine> lines() {
    return lines;
  }

  // whenRemoved runs on the client thread, also for files that could not be deleted.
  public void remove(List<SavedPicture> pictures, Runnable whenRemoved) {
    store.run(() -> {
      final List<Place> removed = new ArrayList<>();
      for (SavedPicture picture : pictures) {
        try {
          Files.deleteIfExists(picture.file());
          removed.add(picture.position());
        } catch (IOException exception) {
          Mcbi.LOGGER.warn("Could not delete the portal picture {}", picture.file(), exception);
        }
      }
      Minecraft.getInstance()
          .execute(() -> {
            world.ifPresent(open -> open.pictured().removeAll(removed));
            whenRemoved.run();
          });
    });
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
    if (world.isEmpty() || !canTake(minecraft) || !isDrawn(minecraft)) {
      count.stop();
      show(Optional.empty());
      return;
    }
    final LocalPlayer player = minecraft.player;
    search(player);
    if (taken.isPresent() && !isInRange(player, taken.get())) {
      taken = Optional.empty();
      count.stop();
    }
    final boolean isStill = player.position().distanceTo(lastPosition) < STILL;
    lastPosition = player.position();
    show(count.tick(findPortal(minecraft, player), isStill));
    request = count.due();
    // The outline of the block the player points at is not part of the world.
    if (request.isPresent()) {
      minecraft.gameRenderer.setRenderBlockOutline(false);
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
    taken = Optional.empty();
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
    final List<Place> pictured = new ArrayList<>();
    try {
      for (SavedPicture picture : new PictureFolder(open.folder()).list()) {
        if (isWhole(picture.file())) {
          pictured.add(picture.position());
        }
      }
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not list the portal pictures in {}", open.folder(), exception);
    }
    return new World(open.folder(), pictured);
  }

  private static boolean isWhole(Path file) {
    final Optional<NativeImage> image = PictureReader.read(file);
    image.ifPresent(NativeImage::close);
    return image.isPresent();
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

  private void search(LocalPlayer player) {
    final long now = System.nanoTime();
    if (now - lastSearchNanos >= BETWEEN_SEARCHES.toNanos()) {
      lastSearchNanos = now;
      nearby = NearbyPortals.find(player.level(), player.blockPosition(), PortalView.FARTHEST);
    }
  }

  // Of the portals without a picture, the one the player looks at, or else the nearest.
  private Optional<PictureCount.Seen> findPortal(Minecraft minecraft, LocalPlayer player) {
    final List<Place> pictured = world.orElseThrow().pictured();
    return nearby.stream()
        .filter(portal -> isInRange(player, portal) && PictureFolder.hasPortals(portal.dimension()))
        .filter(portal -> pictured.stream().noneMatch(portal::touches))
        .map(portal -> new PictureCount.Seen(portal, PortalView.sight(minecraft, player, portal)))
        .min(
            Comparator.comparing((PictureCount.Seen seen) -> seen.sight() != PortalSight.LOOKED_AT)
                .thenComparing(seen -> PortalView.distance(player, seen.portal())));
  }

  // After a trip, the portals found last can still be those of the dimension the player left.
  private static boolean isInRange(LocalPlayer player, PortalBox portal) {
    return portal.dimension().equals(player.level().dimension().identifier().toString())
        && PortalView.distance(player, portal) <= PortalView.FARTHEST;
  }

  private void show(Optional<PictureHint> changed) {
    if (!changed.equals(hint)) {
      hint = changed;
      lines = changed.map(PortalPictures::line).stream().toList();
    }
  }

  private static CornerLine line(PictureHint hint) {
    final Component text =
        switch (hint) {
          case PictureHint.LookAtIt look -> Component.translatable("mcbi.portal_picture.look");
          case PictureHint.StepBack step -> Component.translatable("mcbi.portal_picture.step_back");
          case PictureHint.HoldStill hold ->
              Component.translatable("mcbi.portal_picture.hold_still", hold.seconds());
          case PictureHint.Taken done -> Component.translatable("mcbi.portal_picture.taken");
        };
    final boolean isWaiting =
        hint instanceof PictureHint.LookAtIt || hint instanceof PictureHint.StepBack;
    return new CornerLine(
        List.of(text.getString()),
        CornerLine.icon(ICON),
        isWaiting ? CornerLine.GRAY : CornerLine.WHITE);
  }

  private void takeRequested() {
    final Minecraft minecraft = Minecraft.getInstance();
    if (request.isEmpty() || world.isEmpty() || !canTake(minecraft)) {
      return;
    }
    final PortalBox portal = request.get();
    clearRequest(minecraft);
    world.get().pictured().add(portal.middle());
    taken = Optional.of(portal);
    count.taken();
    final var shot = new PictureSaver.Shot(world.get().folder(), portal, Instant.now());
    final RenderTarget window = ClientGameCalls.mainRenderTarget();
    Screenshot.takeScreenshot(
        window,
        PictureSize.shrinkFactor(window.width, window.height),
        image -> saver.save(shot, image));
  }

  // pictured holds where in its portal each picture belongs.
  private record World(Path folder, List<Place> pictured) {}
}
