package ai.mcbi.gametest.mixin;

import java.util.List;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// No Fabric event fires for the messages the mod adds to chat, and the game keeps them only in this
// private field. Newest first.
@Mixin(ChatComponent.class)
public interface ChatMessagesAccessor {
  @Accessor("allMessages")
  List<GuiMessage> mcbi$messages();
}
