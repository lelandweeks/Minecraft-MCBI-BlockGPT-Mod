package ai.mcbi.structures;

import ai.mcbi.Mcbi;
import ai.mcbi.access.FeatureAccess;
import ai.mcbi.config.ConfigState;
import ai.mcbi.config.Corner;
import ai.mcbi.estimates.ServerEstimates;
import ai.mcbi.port.ClientGameCalls;
import ai.mcbi.port.Drawing;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;

public final class StructureStack {
  private static final Identifier ID =
      Identifier.fromNamespaceAndPath(Mcbi.MOD_ID, "structure_stack");

  // At most one scan a second within a chunk; the client ticks 20 times a second.
  private static final int SCAN_INTERVAL_TICKS = 20;

  // Chosen: two pixels from the edge, where the chat box sits.
  private static final int EDGE_MARGIN = 2;

  // BOTTOM_MARGIN in the game's ChatComponent, which is private.
  private static final int CHAT_BOTTOM_MARGIN = 40;

  private final ConfigState config;
  private final StructureNames names;
  private final FeatureAccess access;
  private final ServerEstimates estimates;
  private final List<Supplier<List<CornerLine>>> linesAbove;
  private final KeyMapping toggleKey;

  // Everything below is read and written on the client thread only.
  private boolean isScanning;
  private Optional<ChunkPos> scannedChunk = Optional.empty();
  private int ticksSinceScan;
  private List<CornerLine> structures = List.of();
  private Layout layout = new Layout(List.of(), 0);
  // Everything in the corner, top to bottom.
  private List<DrawnLine> lines = List.of();
  private int chatOffset;
  private boolean hasSaidLinkNeeded;

  public StructureStack(Sources sources, KeyMapping.Category keys) {
    this.config = sources.config();
    this.names = sources.names();
    this.access = sources.access();
    this.estimates = sources.estimates();
    this.linesAbove = sources.linesAbove();
    this.toggleKey =
        new KeyMapping("key.mcbi.toggle_structure_stack", InputConstants.UNKNOWN.getValue(), keys);
  }

  public void register() {
    ClientGameCalls.registerKey(toggleKey);
    ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    ClientGameCalls.drawBeforeChat(ID, this::draw);
  }

  private void draw(Drawing drawing) {
    int top =
        config.current().structureStackCorner().isLower()
            ? drawing.height() - EDGE_MARGIN - chatOffset - height(lines)
            : EDGE_MARGIN;
    final Font font = Minecraft.getInstance().font;
    for (DrawnLine line : lines) {
      draw(drawing, font, line, top);
      top += line.height();
    }
  }

  private void draw(Drawing drawing, Font font, DrawnLine line, int top) {
    final int left =
        config.current().structureStackCorner().isLeft()
            ? EDGE_MARGIN
            : drawing.width() - EDGE_MARGIN - line.width();
    line.icon().ifPresent(icon -> drawing.item(icon, left, top));
    for (int i = 0; i < line.rows().size(); i++) {
      final int rowTop = top + DrawnLine.TEXT_TOP + i * DrawnLine.ROW_HEIGHT;
      drawing.text(
          font, line.rows().get(i), left + DrawnLine.TEXT_LEFT, rowTop, line.color(), true);
    }
  }

  private static int height(List<DrawnLine> lines) {
    return lines.stream().mapToInt(DrawnLine::height).sum();
  }

  private void tick(Minecraft minecraft) {
    chatOffset = ClientGameCalls.chat().isChatFocused() ? chatHeight(minecraft) : 0;
    updateStructures(minecraft);
    layOut(minecraft);
  }

  // The lines above the structures show without them too.
  private void layOut(Minecraft minecraft) {
    final Stream<CornerLine> above = linesAbove.stream().flatMap(source -> source.get().stream());
    final var wanted =
        new Layout(Stream.concat(above, structures.stream()).toList(), maxWidth(minecraft));
    if (!wanted.equals(layout)) {
      layout = wanted;
      lines =
          wanted.lines().stream()
              .map(line -> DrawnLine.of(minecraft.font, line, wanted.maxWidth()))
              .toList();
    }
  }

  // In a lower corner, a line ends before the hotbar.
  private int maxWidth(Minecraft minecraft) {
    final Corner corner = config.current().structureStackCorner();
    if (minecraft.player == null || !corner.isLower()) {
      return minecraft.getWindow().getGuiScaledWidth() - 2 * EDGE_MARGIN;
    }
    return HotbarSpace.width(minecraft, minecraft.player, corner.isLeft()) - 2 * EDGE_MARGIN;
  }

  private void updateStructures(Minecraft minecraft) {
    while (toggleKey.consumeClick()) {
      toggle(minecraft);
    }
    final IntegratedServer server = minecraft.getSingleplayerServer();
    final boolean hasSource = server != null || estimates.canEstimate();
    if (!config.current().isStructureStackShown() || !hasSource || minecraft.player == null) {
      clear();
      return;
    }
    if (!access.isAllowed()) {
      clear();
      sayLinkNeededOnce(minecraft);
      return;
    }
    ticksSinceScan++;
    final ChunkPos chunk = minecraft.player.chunkPosition();
    final boolean isDue =
        !scannedChunk.equals(Optional.of(chunk)) || ticksSinceScan >= SCAN_INTERVAL_TICKS;
    if (isDue && !isScanning) {
      isScanning = true;
      scannedChunk = Optional.of(chunk);
      ticksSinceScan = 0;
      if (server == null) {
        estimate(minecraft, chunk);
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
    structures = List.of();
    scannedChunk = Optional.empty();
    isScanning = false;
  }

  private void estimate(Minecraft minecraft, ChunkPos chunk) {
    final ClientLevel level = minecraft.level;
    estimates.estimate(
        level, chunk, keys -> showEstimates(minecraft, new EstimatedChunk(level, chunk), keys));
  }

  private record EstimatedChunk(ClientLevel level, ChunkPos position) {
    boolean isAround(Minecraft minecraft) {
      return minecraft.level == level
          && minecraft.player != null
          && minecraft.player.chunkPosition().equals(position);
    }
  }

  private void showEstimates(Minecraft minecraft, EstimatedChunk chunk, Set<String> keys) {
    isScanning = false;
    if (config.current().isStructureStackShown()
        && estimates.canEstimate()
        && chunk.isAround(minecraft)) {
      show(keys.stream().map(names::lineOfGroup));
    }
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
    show(found.stream().map(names::lineFor));
  }

  private void show(Stream<StructureLine> found) {
    structures =
        found
            .distinct()
            .sorted(Comparator.comparing(StructureLine::name))
            .map(StructureStack::cornerLine)
            .toList();
  }

  private static CornerLine cornerLine(StructureLine line) {
    return new CornerLine(
        List.of(line.name()), line.itemId().flatMap(CornerLine::icon), CornerLine.WHITE);
  }

  // Mirrors how ChatComponent sizes the open chat.
  private static int chatHeight(Minecraft minecraft) {
    final double height =
        ChatComponent.getHeight(minecraft.options.chatHeightFocused().get())
            * minecraft.options.chatScale().get();
    return CHAT_BOTTOM_MARGIN + (int) Math.ceil(height);
  }

  // What the lines were last wrapped for.
  private record Layout(List<CornerLine> lines, int maxWidth) {}

  // linesAbove are read every tick, so each gives lines it has already worked out.
  public record Sources(
      ConfigState config,
      StructureNames names,
      FeatureAccess access,
      ServerEstimates estimates,
      List<Supplier<List<CornerLine>>> linesAbove) {}
}
