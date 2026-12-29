package ai.mcbi.gametest;

import ai.mcbi.pictures.PictureFolder;
import ai.mcbi.pictures.SavedPicture;
import ai.mcbi.settings.ScreenTab;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

// Holds still in front of a nether portal for a picture, goes through and takes one of the portal
// on the other side, then asks a question and turns the backup on. No picture is taken while the
// player moves or with world history paused, and no request has one. A removed picture can be taken
// again.
public final class PortalPicturesGameTest implements FabricClientGameTest {
  // The size of the design's pictures.
  private static final int WINDOW_WIDTH = 960;
  private static final int WINDOW_HEIGHT = 720;
  // The shape of a portal picture, so that nothing of the window is cut away.
  private static final int VIEW_HEIGHT = 540;

  private static final Pattern ONE_LINK = Pattern.compile("1 link\\..*");
  private static final String WORLD_HISTORY = "mcbi.settings.journal";
  private static final String QUESTION = "how do I find ancient debris";

  // In blocks. A picture is taken from 3 to 12 blocks away, and the player reaches 4.5 in survival.
  private static final int VIEW_DISTANCE = 4;

  // Longer than the second between two searches and the 3 s to a picture, on a slow CI runner.
  private static final int PICTURE_TICKS = 10 * 20;
  // Chosen: 5 seconds, longer than a picture takes, a few sneaked steps to each side in turn.
  private static final int TIMES_MOVED = 10;
  private static final int SIDE_TICKS = 5;

  private static final String PAINTING = "minecraft:painting";
  private static final Pattern LOOK = PlayerText.exactly("mcbi.portal_picture.look");
  private static final Pattern STEP_BACK = PlayerText.exactly("mcbi.portal_picture.step_back");
  private static final Pattern HOLD_STILL_3 =
      PlayerText.exactly("mcbi.portal_picture.hold_still", "3");
  private static final Pattern HOLD_STILL_1 =
      PlayerText.exactly("mcbi.portal_picture.hold_still", "1");
  private static final Pattern TAKEN = PlayerText.exactly("mcbi.portal_picture.taken");
  // Chosen: as in BackupGameTest, long enough for a request after the backup's first.
  private static final int LATER_REQUEST_TICKS = 5 * 20;
  // Chosen: a few more than the one the game takes.
  private static final int MOUSE_TICKS = 5;
  // Chosen: two seconds to read which pictures there are.
  private static final int READ_TICKS = 2 * 20;
  // Chosen: a minute for a slow CI runner to make the Nether.
  private static final int TRIP_TIMEOUT_TICKS = 60 * 20;
  // As in BackupGameTest.
  private static final int SEND_TIMEOUT_TICKS = 90 * 20;

  // How a PNG file starts, as text and in Base64, and the pictures' folder.
  private static final List<String> SIGNS_OF_A_PICTURE =
      List.of("PNG\r\n", "iVBORw0KGgo", PictureFolder.NAME);

  // At two pixels to a GUI unit, where the Portals tab shows the picture of its first portal.
  private static final int FIRST_PICTURE_X = 140;
  private static final int FIRST_PICTURE_Y = 146;
  private static final int PICTURE_WIDTH = 104 * 2;
  private static final int PICTURE_HEIGHT = 58 * 2;

  // The area of a portal without a picture. No other part of the tab has its color.
  private static final int NO_PICTURE_COLOR = 0xFF111111;
  // Chosen: the text on how to take one covers about a twentieth of the area.
  private static final double TEXT_SHARE = 0.2;
  // Chosen: a picture can have a few pixels of that color.
  private static final double STRAY_SHARE = 0.01;

  @Override
  public void runTest(ClientGameTestContext context) {
    try (StubSite site = StubSite.start();
        TestSingleplayerContext world = context.worldBuilder().create()) {
      final var player = new TestPlayer(context, world.getServer());
      player.waitForChunks();
      // A portal's sparks fly at random and could cross the grass that checkGrass reads.
      context.runOnClient(client -> client.options.particles().set(ParticleStatus.MINIMAL));
      SettingsPage.resizeWindow(context, WINDOW_WIDTH, VIEW_HEIGHT);
      final Path folder = MemoryLog.in(world.getWorldSave().getSaveDirectory()).folder();
      travel(context, player, folder);
      checkShowsOnlyTheWorld(picture(folder, "minecraft:overworld"));
      SettingsPage.resizeWindow(context, WINDOW_WIDTH, WINDOW_HEIGHT);
      useSite(context, player, site);
      showTab(context, player, "portal-pictures", 0);
      damage(picture(folder, "minecraft:the_nether"));
      showTab(context, player, "portal-pictures-damaged", 1);
      turnMemoryOffAndOn(context, player, folder);
      removePicture(context, player, folder);
    }
  }

  // Leaves the player in the Nether, with a picture of both portals.
  private static void travel(ClientGameTestContext context, TestPlayer player, Path folder) {
    player.runAsServer("give @a minecraft:diamond_sword");
    final BlockPos portal = player.position().north(VIEW_DISTANCE);
    buildPortal(player, portal);
    lookAt(context, player.position().south());
    DrawnStack.waitForLine(context, PAINTING, LOOK);
    player.takeScreenshot("portal-picture-look");
    lookAt(context, portal.above());
    moveWithoutPicture(context, folder);
    takePicture(context, player, "overworld");
    waitForPictures(context, folder, 1);
    DrawnStack.waitForNoLine(context, PAINTING);

    player.runAsServer("tp @a %d %d %d".formatted(portal.getX(), portal.getY(), portal.getZ()));
    context.waitFor(
        client -> client.level != null && client.level.dimension() == Level.NETHER,
        TRIP_TIMEOUT_TICKS);
    player.waitForChunks();
    DrawnStack.waitForLine(context, PAINTING, STEP_BACK);
    player.takeScreenshot("portal-picture-step-back");

    // The game builds the other portal along the same axis.
    final BlockPos arrival = player.position();
    clearView(player, arrival);
    final BlockPos view = arrival.south(VIEW_DISTANCE);
    player.runAsServer(
        "execute in minecraft:the_nether run tp @a %d %d %d"
            .formatted(view.getX(), view.getY(), view.getZ()));
    context.waitFor(client -> client.player.blockPosition().equals(view));
    lookAt(context, arrival.above());
    waitForPictures(context, folder, 2);
  }

  private static void moveWithoutPicture(ClientGameTestContext context, Path folder) {
    context.getInput().holdKey(options -> options.keyShift);
    for (int i = 0; i < TIMES_MOVED; i++) {
      context.getInput().holdKeyFor(options -> options.keyLeft, SIDE_TICKS);
      context.getInput().holdKeyFor(options -> options.keyRight, SIDE_TICKS);
      DrawnStack.waitForLine(context, PAINTING, HOLD_STILL_3);
    }
    context.getInput().releaseKey(options -> options.keyShift);
    if (!pictures(folder).isEmpty()) {
      throw new AssertionError("A picture was taken while the player moved");
    }
  }

  private static void takePicture(ClientGameTestContext context, TestPlayer player, String name) {
    DrawnStack.waitForLine(context, PAINTING, HOLD_STILL_1);
    context.takeScreenshot("portal-picture-hold-still-" + name);
    DrawnStack.waitForLine(context, PAINTING, TAKEN);
    context.takeScreenshot("portal-picture-taken-" + name);
  }

  // Two blocks wide and three high, from the block given to the east.
  static void buildPortal(TestPlayer player, BlockPos block) {
    fill(player, "overworld", block.offset(-1, -1, 0), block.offset(2, 3, 0), "obsidian");
    fill(player, "overworld", block, block.offset(1, 2, 0), "nether_portal[axis=x]");
  }

  // A tunnel, so that no lava runs in.
  private static void clearView(TestPlayer player, BlockPos arrival) {
    final BlockPos end = arrival.south(VIEW_DISTANCE + 1);
    fill(player, "the_nether", arrival.offset(-3, -1, 2), end.offset(3, 4, 0), "netherrack");
    fill(player, "the_nether", arrival.offset(-2, 0, 1), end.offset(2, 3, 0), "air");
  }

  private static void fill(
      TestPlayer player, String dimension, BlockPos from, BlockPos to, String block) {
    player.runAsServer(
        "execute in minecraft:%s run fill %d %d %d %d %d %d minecraft:%s"
            .formatted(
                dimension,
                from.getX(),
                from.getY(),
                from.getZ(),
                to.getX(),
                to.getY(),
                to.getZ(),
                block));
  }

  static void lookAt(ClientGameTestContext context, BlockPos block) {
    context.runOnClient(
        client -> client.player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(block)));
  }

  // Sends a question and the backup, and looks for a picture in everything the stub got.
  private static void useSite(ClientGameTestContext context, TestPlayer player, StubSite site) {
    TestAccount.signIn(player);
    player.type("/mcbi " + QUESTION);
    player.waitForLineMatching(Pattern.compile(Pattern.quote(StubAnswers.THIRD_PARAGRAPH)));
    SettingsPage.change(context, player, "mcbi.settings.world_history", "mcbi.settings.off");
    context.waitFor(
        client ->
            site.syncedLines().stream()
                .anyMatch(line -> MemoryLog.type(line).equals("portal_trip")),
        SEND_TIMEOUT_TICKS);
    context.waitTicks(LATER_REQUEST_TICKS);
    for (String request : site.requests()) {
      if (SIGNS_OF_A_PICTURE.stream().anyMatch(request::contains)) {
        throw new AssertionError("A request has a portal picture: " + request);
      }
    }
    TestAccount.signOut(player);
  }

  // The portal stands on grass in front of the sky, so all along the bottom is grass. The player's
  // sword or the hotbar would show there.
  private static void checkShowsOnlyTheWorld(Path overworld) {
    final BufferedImage image = readImage(overworld);
    for (int x = 0; x < image.getWidth(); x++) {
      checkGrass(image, x, image.getHeight() - 1);
    }
    checkPortal(image, image.getWidth() / 2, image.getHeight() / 2);
  }

  private static void checkGrass(BufferedImage image, int x, int y) {
    final var color = new Color(image.getRGB(x, y));
    if (color.getGreen() <= color.getRed() || color.getGreen() <= color.getBlue()) {
      throw new AssertionError(color + " at " + x + ", " + y + " is not grass");
    }
  }

  private static void checkPortal(BufferedImage image, int x, int y) {
    final var color = new Color(image.getRGB(x, y));
    if (color.getBlue() <= color.getGreen() || color.getRed() <= color.getGreen()) {
      throw new AssertionError(color + " at " + x + ", " + y + " is not a portal");
    }
  }

  // Deletes the pictures and lets the mod read that none is left while the player looks away, so
  // the portal in front of them has none when world history is turned off again.
  private static void turnMemoryOffAndOn(
      ClientGameTestContext context, TestPlayer player, Path folder) {
    final BlockPos portal = player.position().north(VIEW_DISTANCE).above();
    SettingsPage.change(context, player, WORLD_HISTORY, "mcbi.settings.on");
    pictures(folder).forEach(picture -> delete(picture.file()));
    lookAt(context, player.position().south());
    SettingsPage.change(context, player, WORLD_HISTORY, "mcbi.settings.paused");
    context.waitTicks(READ_TICKS);
    SettingsPage.change(context, player, WORLD_HISTORY, "mcbi.settings.on");
    lookAt(context, portal);
    context.waitTicks(PICTURE_TICKS);
    if (!pictures(folder).isEmpty()) {
      throw new AssertionError("A picture was saved with world history paused");
    }
    SettingsPage.change(context, player, WORLD_HISTORY, "mcbi.settings.paused");
    waitForPictures(context, folder, 1);
  }

  private static void removePicture(ClientGameTestContext context, TestPlayer player, Path folder) {
    final BlockPos portal = player.position().north(VIEW_DISTANCE).above();
    final SettingsPage page = SettingsPage.open(context, player);
    page.openTab(ScreenTab.PORTALS);
    page.waitForText(ONE_LINK);
    page.pressAlone("mcbi.portals.remove_picture");
    waitForPictures(context, folder, 0);
    page.done();
    // The mouse was moved to the tab, and the game turns the player for that a tick later.
    context.waitTicks(MOUSE_TICKS);
    lookAt(context, portal);
    takePicture(context, player, "again");
    waitForPictures(context, folder, 1);
  }

  private static void showTab(
      ClientGameTestContext context, TestPlayer player, String name, int withoutPicture) {
    final SettingsPage page = SettingsPage.open(context, player);
    page.openTab(ScreenTab.PORTALS);
    page.waitForText(ONE_LINK);
    final BufferedImage screenshot = readImage(player.takeScreenshot(name));
    checkPortal(
        screenshot, FIRST_PICTURE_X + PICTURE_WIDTH / 2, FIRST_PICTURE_Y + PICTURE_HEIGHT / 2);
    checkGrass(screenshot, FIRST_PICTURE_X, FIRST_PICTURE_Y + PICTURE_HEIGHT - 1);
    final long pixels = count(screenshot, NO_PICTURE_COLOR);
    final int area = PICTURE_WIDTH * PICTURE_HEIGHT;
    final boolean isTextShown =
        pixels < withoutPicture * area && pixels > withoutPicture * area * (1 - TEXT_SHARE);
    final boolean isAsExpected = withoutPicture == 0 ? pixels < area * STRAY_SHARE : isTextShown;
    if (!isAsExpected) {
      throw new AssertionError(
          pixels + " pixels are empty, not those of " + withoutPicture + " without a picture");
    }
    page.done();
  }

  private static long count(BufferedImage image, int color) {
    return IntStream.range(0, image.getWidth() * image.getHeight())
        .filter(i -> image.getRGB(i % image.getWidth(), i / image.getWidth()) == color)
        .count();
  }

  private static BufferedImage readImage(Path file) {
    try {
      return ImageIO.read(file.toFile());
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not read " + file, exception);
    }
  }

  private static void delete(Path picture) {
    try {
      Files.delete(picture);
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not delete the picture", exception);
    }
  }

  private static void damage(Path picture) {
    try {
      Files.writeString(picture, "not a picture");
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not damage the picture", exception);
    }
  }

  static void waitForPictures(ClientGameTestContext context, Path folder, int count) {
    try {
      context.waitFor(client -> countPictures(folder) == count, PICTURE_TICKS);
    } catch (AssertionError error) {
      throw new AssertionError("There are " + pictures(folder) + " and not " + count, error);
    }
  }

  // Only by name, since the mod can delete a file while this looks.
  private static long countPictures(Path folder) {
    final Path pictures = folder.resolve(PictureFolder.NAME);
    if (Files.notExists(pictures)) {
      return 0;
    }
    try (Stream<Path> files = Files.list(pictures)) {
      return files.filter(file -> file.toString().endsWith(".png")).count();
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not list the pictures", exception);
    }
  }

  private static Path picture(Path folder, String dimension) {
    return pictures(folder).stream()
        .filter(picture -> picture.position().dimension().equals(dimension))
        .findFirst()
        .orElseThrow()
        .file();
  }

  private static List<SavedPicture> pictures(Path folder) {
    try {
      return new PictureFolder(folder).list();
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not list the pictures", exception);
    }
  }
}
