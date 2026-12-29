package ai.mcbi.gametest;

import ai.mcbi.gametest.mixin.ChatMessagesAccessor;
import ai.mcbi.port.ClientGameCalls;
import com.mojang.blaze3d.platform.InputConstants;
import java.net.URI;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

// The player in the open world: types commands into chat, reads chat and moves.
final class TestPlayer {
  // The client ticks 20 times a second; 30 s is OracleClient's own first paragraph timeout.
  private static final int CHAT_TIMEOUT_TICKS = 30 * 20;

  // Chosen: one second for chat, the structure stack's scan and the screen to settle.
  private static final int SETTLE_TICKS = 20;

  // Chosen: a minute for a slow CI runner to make and draw the chunks of a new place.
  private static final int MOVE_TIMEOUT_TICKS = 60 * 20;

  // The middle of a block.
  private static final double BLOCK_CENTER = 0.5;

  private final ClientGameTestContext context;
  private final TestServerContext server;

  TestPlayer(ClientGameTestContext context, TestServerContext server) {
    this.context = context;
    this.server = server;
  }

  // Opens chat, types the command with its slash and presses Enter. Chat holds only what comes
  // after it.
  void type(String command) {
    clearChat();
    context.getInput().pressKey(options -> options.keyChat);
    context.waitForScreen(ChatScreen.class);
    context.getInput().typeChars(command);
    context.getInput().pressKey(InputConstants.KEY_RETURN);
  }

  void clearChat() {
    context.runOnClient(client -> ClientGameCalls.chat().clearMessages(true));
  }

  // Opens chat and types without sending.
  void startTyping(String text) {
    context.getInput().pressKey(options -> options.keyChat);
    context.waitForScreen(ChatScreen.class);
    context.getInput().typeChars(text);
  }

  // Waits until chat holds exactly these lines, oldest first.
  void waitForChat(List<String> expected) {
    try {
      context.waitFor(client -> chatText().equals(expected), CHAT_TIMEOUT_TICKS);
    } catch (AssertionError error) {
      final List<String> shown = context.computeOnClient(client -> chatText());
      throw new AssertionError("Chat shows " + shown + " and not " + expected, error);
    }
  }

  // Waits until chat holds exactly as many lines as there are patterns, each matching its own,
  // oldest first.
  void waitForChatMatching(List<Pattern> expected) {
    try {
      context.waitFor(client -> matches(chatText(), expected), CHAT_TIMEOUT_TICKS);
    } catch (AssertionError error) {
      final List<String> shown = context.computeOnClient(client -> chatText());
      throw new AssertionError("Chat shows " + shown + " and not " + expected, error);
    }
  }

  // Waits until a line in chat matches, whatever else is there.
  void waitForLineMatching(Pattern expected) {
    try {
      context.waitFor(
          client -> chatText().stream().anyMatch(line -> expected.matcher(line).matches()),
          CHAT_TIMEOUT_TICKS);
    } catch (AssertionError error) {
      final List<String> shown = context.computeOnClient(client -> chatText());
      throw new AssertionError("Chat shows " + shown + " and no " + expected, error);
    }
  }

  // Chat holds no such line after a moment for one to come.
  void expectNoLineMatching(Pattern unexpected) {
    context.waitTicks(SETTLE_TICKS);
    final List<String> shown = context.computeOnClient(client -> chatText());
    if (shown.stream().anyMatch(line -> unexpected.matcher(line).matches())) {
      throw new AssertionError("Chat shows " + shown + ", with " + unexpected);
    }
  }

  private static boolean matches(List<String> lines, List<Pattern> expected) {
    if (lines.size() != expected.size()) {
      return false;
    }
    for (int i = 0; i < lines.size(); i++) {
      if (!expected.get(i).matcher(lines.get(i)).matches()) {
        return false;
      }
    }
    return true;
  }

  // The address the chat line with this text opens when clicked.
  URI linkIn(String line) {
    final Optional<ClickEvent> click =
        context.computeOnClient(client ->
            chat().stream()
                .filter(message -> message.getString().equals(line))
                .findFirst()
                .flatMap(message -> Optional.ofNullable(message.getStyle().getClickEvent())));
    if (click.orElse(null) instanceof ClickEvent.OpenUrl link) {
      return link.uri();
    }
    throw new AssertionError("No link in \"" + line + "\"");
  }

  BlockPos position() {
    return context.computeOnClient(client -> client.player.blockPosition());
  }

  // Puts the player on top of whatever stands at x and z, and waits until the place is drawn.
  void moveTo(int x, int z) {
    server.runOnServer(running -> {
      final ServerPlayer player = running.getPlayerList().getPlayers().getFirst();
      final ServerLevel level = player.level();
      // Makes the chunk, since the height of one that is not loaded reads as the world's lowest.
      level.getChunk(new BlockPos(x, 0, z));
      final int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
      player.teleportTo(x + BLOCK_CENTER, y, z + BLOCK_CENTER);
    });
    context.waitFor(
        client -> client.player.getBlockX() == x && client.player.getBlockZ() == z,
        MOVE_TIMEOUT_TICKS);
    waitForChunks();
  }

  // Waits until the chunks around the player have come and are drawn.
  void waitForChunks() {
    context.waitTicks(SETTLE_TICKS);
    context.waitFor(
        client ->
            client.getConnection().hasClientLoaded()
                && client.level.isLoaded(client.player.blockPosition())
                && client.levelRenderer.hasRenderedAllSections(),
        MOVE_TIMEOUT_TICKS);
  }

  // Looks at the middle of the block and right-clicks.
  void use(BlockPos block) {
    context.runOnClient(
        client -> client.player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(block)));
    context.getInput().pressKey(options -> options.keyUse);
  }

  // Runs with the server's own permissions, without its feedback in chat.
  void runAsServer(String command) {
    server.runOnServer(running ->
        running
            .getCommands()
            .performPrefixedCommand(
                running.createCommandSourceStack().withSuppressedOutput(), command));
  }

  void openInventory() {
    context.getInput().pressKey(options -> options.keyInventory);
    context.waitForScreen(InventoryScreen.class);
  }

  // As when the player picks an item up in their open inventory.
  void holdOnCursor(Item item) {
    server.runOnServer(running ->
        running
            .getPlayerList()
            .getPlayers()
            .getFirst()
            .containerMenu
            .setCarried(new ItemStack(item)));
  }

  Path takeScreenshot(String name) {
    context.waitTicks(SETTLE_TICKS);
    return context.takeScreenshot(name);
  }

  // Client thread only.
  private static List<String> chatText() {
    return chat().stream().map(Component::getString).toList();
  }

  // Oldest first. Client thread only.
  private static List<Component> chat() {
    return ((ChatMessagesAccessor) ClientGameCalls.chat())
        .mcbi$messages().reversed().stream().map(message -> message.content()).toList();
  }
}
