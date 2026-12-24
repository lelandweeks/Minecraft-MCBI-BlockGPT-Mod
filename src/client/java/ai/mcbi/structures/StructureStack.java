package ai.mcbi.structures;

import ai.mcbi.Mcbi;
import ai.mcbi.access.FeatureAccess;
import ai.mcbi.config.ConfigState;
import ai.mcbi.guesses.ServerGuesses;
import ai.mcbi.port.ClientGameCalls;
import ai.mcbi.port.Drawing;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;

public final class StructureStack {
  private static final Identifier ID =
      Identifier.fromNamespaceAndPath(Mcbi.MOD_ID, "structure_stack");

  // At most one scan a second within a chunk; the client ticks 20 times a second.
  private static final int SCAN_INTERVAL_TICKS = 20;

  // Chosen: two pixels from the edge, where the chat box sits.
  private static final int EDGE_MARGIN = 2;

  // The game draws item icons 16 pixels square.
  private static final int ICON_SIZE = 16;

  // Chosen: two pixels between lines so icons never touch.
  private static final int LINE_HEIGHT = ICON_SIZE + 2;

  // Chosen: room between an icon and its name.
  private static final int ICON_GAP = 4;

  // Centers the font's 8-pixel letters on the 16-pixel icon.
  private static final int TEXT_TOP = 4;

  // BOTTOM_MARGIN in the game's ChatComponent, which is private.
  private static final int CHAT_BOTTOM_MARGIN = 40;

  private static final int WHITE = 0xFFFFFFFF;

  private final ConfigState config;
  private final StructureNames names;
  private final FeatureAccess access;
  private final ServerGuesses guesses;
  private final KeyMapping toggleKey;

  // Everything below is read and written on the client thread only.
  private boolean isScanning;
  private Optional<ChunkPos> scannedChunk = Optional.empty();
  private int ticksSinceScan;
  private List<DrawnLine> lines = List.of();
  private int chatOffset;
  private boolean hasSaidLinkNeeded;

  public StructureStack(
      ConfigState config,
      StructureNames names,
      FeatureAccess access,
      ServerGuesses guesses,
      KeyMapping.Category keys) {
    this.config = config;
    this.names = names;
    this.access = access;
    this.guesses = guesses;
    this.toggleKey =
        new KeyMapping("key.mcbi.toggle_structure_stack", InputConstants.UNKNOWN.getValue(), keys);
  }

  public void register() {
    ClientGameCalls.registerKey(toggleKey);
    ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    ClientGameCalls.drawBeforeChat(ID, this::draw);
  }

  private void draw(Drawing drawing) {
    if (lines.isEmpty()) {
      return;
    }
    final int stackHeight = lines.size() * LINE_HEIGHT;
    final int top =
        config.current().structureStackCorner().isLower()
            ? drawing.height() - EDGE_MARGIN - chatOffset - stackHeight
            : EDGE_MARGIN;
    final Font font = Minecraft.getInstance().font;
    for (int i = 0; i < lines.size(); i++) {
      draw(drawing, font, lines.get(i), top + i * LINE_HEIGHT);
    }
  }

  // Icon and width resolved ahead of time, so a frame only draws.
  private record DrawnLine(String name, Optional<ItemStack> icon, int width) {}

  private void draw(Drawing drawing, Font font, DrawnLine line, int top) {
    final int left =
        config.current().structureStackCorner().isLeft()
            ? EDGE_MARGIN
            : drawing.width() - EDGE_MARGIN - line.width();
    line.icon().ifPresent(icon -> drawing.item(icon, left, top));
    drawing.text(font, line.name(), left + ICON_SIZE + ICON_GAP, top + TEXT_TOP, WHITE, true);
  }

  private void tick(Minecraft minecraft) {
    while (toggleKey.consumeClick()) {
      toggle(minecraft);
    }
    final IntegratedServer server = minecraft.getSingleplayerServer();
    final boolean hasSource = server != null || guesses.canGuess();
    if (!config.current().isStructureStackShown() || !hasSource || minecraft.player == null) {
      clear();
      return;
    }
    if (!access.isAllowed()) {
      clear();
      sayLinkNeededOnce(minecraft);
      return;
    }
    chatOffset = ClientGameCalls.chat().isChatFocused() ? chatHeight(minecraft) : 0;
    ticksSinceScan++;
    final ChunkPos chunk = minecraft.player.chunkPosition();
    final boolean isDue =
        !scannedChunk.equals(Optional.of(chunk)) || ticksSinceScan >= SCAN_INTERVAL_TICKS;
    if (isDue && !isScanning) {
      isScanning = true;
      scannedChunk = Optional.of(chunk);
      ticksSinceScan = 0;
      if (server == null) {
        guess(minecraft, chunk);
      } else {
        scan(minecraft, server);
      }
    }
  }

  private void toggle(Minecraft minecraft) {
    if (!access.isAllowed()) {
      ClientGameCalls.showOverlay(Component.translatable("mcbi.access.not_allowed"));
      return;
    }
    final boolean hasSaved =
        config.change(
            config.current().withStructureStackShown(!config.current().isStructureStackShown()));
    if (!hasSaved) {
      ClientGameCalls.showInChat(
          Component.translatable("mcbi.settings.save_failed").withStyle(ChatFormatting.RED));
    }
    final String message =
        config.current().isStructureStackShown()
            ? "mcbi.structure_stack.shown"
            : "mcbi.structure_stack.hidden";
    ClientGameCalls.showOverlay(Component.translatable(message));
  }

  // Once per game session, so a refused stack does not fill chat.
  private void sayLinkNeededOnce(Minecraft minecraft) {
    if (hasSaidLinkNeeded) {
      return;
    }
    hasSaidLinkNeeded = true;
    ClientGameCalls.showInChat(
        Component.translatable("mcbi.access.not_allowed").withStyle(ChatFormatting.RED));
  }

  private void clear() {
    lines = List.of();
    scannedChunk = Optional.empty();
    isScanning = false;
  }

  private void guess(Minecraft minecraft, ChunkPos chunk) {
    final ClientLevel level = minecraft.level;
    guesses.guess(
        level, chunk, keys -> showGuesses(minecraft, new GuessedChunk(level, chunk), keys));
  }

  private record GuessedChunk(ClientLevel level, ChunkPos position) {
    boolean isAround(Minecraft minecraft) {
      return minecraft.level == level
          && minecraft.player != null
          && minecraft.player.chunkPosition().equals(position);
    }
  }

  private void showGuesses(Minecraft minecraft, GuessedChunk chunk, Set<String> keys) {
    isScanning = false;
    if (config.current().isStructureStackShown()
        && guesses.canGuess()
        && chunk.isAround(minecraft)) {
      show(minecraft, keys.stream().map(names::lineOfGroup).map(StructureStack::guessed));
    }
  }

  private static StructureLine guessed(StructureLine line) {
    final Component name = Component.translatable("mcbi.structure_stack.guess", line.name());
    return new StructureLine(name.getString(), line.itemId());
  }

  private void scan(Minecraft minecraft, IntegratedServer server) {
    final UUID playerId = minecraft.player.getUUID();
    server.execute(() -> {
      final ServerPlayer player = server.getPlayerList().getPlayer(playerId);
      final List<FoundStructure> found = player == null ? List.of() : StructureScan.around(player);
      minecraft.execute(() -> showFound(minecraft, found));
    });
  }

  private void showFound(Minecraft minecraft, List<FoundStructure> found) {
    isScanning = false;
    if (!config.current().isStructureStackShown() || !minecraft.hasSingleplayerServer()) {
      return;
    }
    show(minecraft, found.stream().map(names::lineFor));
  }

  private void show(Minecraft minecraft, Stream<StructureLine> found) {
    lines =
        found
            .distinct()
            .sorted(Comparator.comparing(StructureLine::name))
            .map(line -> drawn(minecraft.font, line))
            .toList();
  }

  private static DrawnLine drawn(Font font, StructureLine line) {
    final Optional<ItemStack> icon =
        line.itemId()
            .flatMap(id -> BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)))
            .map(ItemStack::new);
    return new DrawnLine(line.name(), icon, ICON_SIZE + ICON_GAP + font.width(line.name()));
  }

  // Mirrors how ChatComponent sizes the open chat.
  private static int chatHeight(Minecraft minecraft) {
    final double height =
        ChatComponent.getHeight(minecraft.options.chatHeightFocused().get())
            * minecraft.options.chatScale().get();
    return CHAT_BOTTOM_MARGIN + (int) Math.ceil(height);
  }
}
