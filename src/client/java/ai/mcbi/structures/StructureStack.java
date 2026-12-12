package ai.mcbi.structures;

import ai.mcbi.Mcbi;
import ai.mcbi.config.Config;
import ai.mcbi.config.ConfigFile;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;

/**
 * The stack of structures touching the player's chunk, drawn in a corner of the screen. Single
 * player only: on a multiplayer server there is no world on this computer to read, so it is empty.
 */
public final class StructureStack implements HudElement {
  private static final Identifier ID =
      Identifier.fromNamespaceAndPath(Mcbi.MOD_ID, "structure_stack");
  private static final Identifier KEY_CATEGORY =
      Identifier.fromNamespaceAndPath(Mcbi.MOD_ID, "mcbi");

  /** CLAUDE.md: at most one scan a second in one chunk; the client ticks 20 times a second. */
  private static final int SCAN_INTERVAL_TICKS = 20;

  /** Chosen: two pixels from the screen's edge, as the chat box sits. */
  private static final int EDGE_MARGIN = 2;

  /** The game draws an item icon 16 pixels square. */
  private static final int ICON_SIZE = 16;

  /** Chosen: two pixels between lines, so icons never touch. */
  private static final int LINE_HEIGHT = ICON_SIZE + 2;

  /** Chosen: four pixels between an icon and its name. */
  private static final int ICON_GAP = 4;

  /** Sets the font's eight-pixel letters in the middle of the 16-pixel icon. */
  private static final int TEXT_TOP = 4;

  /** BOTTOM_MARGIN in the game's ChatComponent: the chat's distance from the screen's bottom. */
  private static final int CHAT_BOTTOM_MARGIN = 40;

  private static final int WHITE = 0xFFFFFFFF;

  private final Path configPath;
  private final StructureNames names;
  private final KeyMapping toggleKey;

  // Everything below is read and written on the client thread only.
  private Config config;
  private boolean isScanning;
  private Optional<ChunkPos> scannedChunk = Optional.empty();
  private int ticksSinceScan;
  private List<DrawnLine> lines = List.of();
  private int chatOffset;

  public StructureStack(Config config, Path configPath, StructureNames names) {
    this.config = config;
    this.configPath = configPath;
    this.names = names;
    this.toggleKey =
        new KeyMapping(
            "key.mcbi.toggle_structure_stack",
            InputConstants.KEY_J,
            KeyMapping.Category.register(KEY_CATEGORY));
  }

  public void register() {
    KeyMappingHelper.registerKeyMapping(toggleKey);
    ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, ID, this);
  }

  @Override
  public void extractRenderState(GuiGraphicsExtractor graphics) {
    if (lines.isEmpty()) {
      return;
    }
    final int stackHeight = lines.size() * LINE_HEIGHT;
    final int top =
        config.corner().isLower()
            ? graphics.guiHeight() - EDGE_MARGIN - chatOffset - stackHeight
            : EDGE_MARGIN;
    final Font font = Minecraft.getInstance().font;
    for (int i = 0; i < lines.size(); i++) {
      draw(graphics, font, lines.get(i), top + i * LINE_HEIGHT);
    }
  }

  /** A line ready to draw: its icon resolved and its width measured, so a frame only draws. */
  private record DrawnLine(String name, Optional<ItemStack> icon, int width) {}

  private void draw(GuiGraphicsExtractor graphics, Font font, DrawnLine line, int top) {
    final int left =
        config.corner().isLeft() ? EDGE_MARGIN : graphics.guiWidth() - EDGE_MARGIN - line.width();
    line.icon().ifPresent(icon -> graphics.item(icon, left, top));
    graphics.text(font, line.name(), left + ICON_SIZE + ICON_GAP, top + TEXT_TOP, WHITE, true);
  }

  private void tick(Minecraft minecraft) {
    while (toggleKey.consumeClick()) {
      toggle(minecraft);
    }
    final IntegratedServer server = minecraft.getSingleplayerServer();
    if (!config.isStructureStackShown() || server == null || minecraft.player == null) {
      clear();
      return;
    }
    chatOffset = minecraft.gui.hud.getChat().isChatFocused() ? chatHeight(minecraft) : 0;
    ticksSinceScan++;
    final ChunkPos chunk = minecraft.player.chunkPosition();
    final boolean isDue =
        !scannedChunk.equals(Optional.of(chunk)) || ticksSinceScan >= SCAN_INTERVAL_TICKS;
    if (isDue && !isScanning) {
      scan(minecraft, server, chunk);
    }
  }

  private void toggle(Minecraft minecraft) {
    config = new Config(config.corner(), !config.isStructureStackShown());
    ConfigFile.save(configPath, config);
    final String message =
        config.isStructureStackShown()
            ? "mcbi.structure_stack.shown"
            : "mcbi.structure_stack.hidden";
    minecraft.gui.hud.setOverlayMessage(Component.translatable(message), false);
  }

  private void clear() {
    lines = List.of();
    scannedChunk = Optional.empty();
    isScanning = false;
  }

  /** The integrated server's world is read on its own thread, and the result comes back here. */
  private void scan(Minecraft minecraft, IntegratedServer server, ChunkPos chunk) {
    isScanning = true;
    scannedChunk = Optional.of(chunk);
    ticksSinceScan = 0;
    final UUID playerId = minecraft.player.getUUID();
    server.execute(() -> {
      final ServerPlayer player = server.getPlayerList().getPlayer(playerId);
      final List<FoundStructure> found = player == null ? List.of() : StructureScan.around(player);
      minecraft.execute(() -> show(minecraft, found));
    });
  }

  private void show(Minecraft minecraft, List<FoundStructure> found) {
    isScanning = false;
    if (!config.isStructureStackShown() || !minecraft.hasSingleplayerServer()) {
      return;
    }
    lines =
        found.stream()
            .map(names::lineFor)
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

  /** How far the open chat reaches above the screen's bottom, as ChatComponent sizes it. */
  private static int chatHeight(Minecraft minecraft) {
    final double height =
        ChatComponent.getHeight(minecraft.options.chatHeightFocused().get())
            * minecraft.options.chatScale().get();
    return CHAT_BOTTOM_MARGIN + (int) Math.ceil(height);
  }
}
