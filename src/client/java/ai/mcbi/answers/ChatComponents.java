package ai.mcbi.answers;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public final class ChatComponents {
  private ChatComponents() {}

  public static MutableComponent toComponent(ChatText text) {
    return switch (text) {
      case ChatText.Translated translated ->
          Component.translatable(translated.key(), args(translated.args()));
      case ChatText.Plain plain -> Component.literal(plain.text());
      case ChatText.Note note -> toComponent(note.text()).withStyle(ChatFormatting.GRAY);
      case ChatText.GameName name ->
          Component.translatableWithFallback(name.key(), name.fallback());
    };
  }

  private static Object[] args(List<ChatText> args) {
    return args.stream().map(ChatComponents::toComponent).toArray();
  }
}
